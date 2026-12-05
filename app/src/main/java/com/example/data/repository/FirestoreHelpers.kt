package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

internal fun requireAuthenticatedUid(auth: FirebaseAuth?, expectedUserId: String? = null): String {
    val uid = auth?.currentUser?.uid
        ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
    if (expectedUserId != null) {
        check(uid == expectedUserId) { "Sesi pengguna berubah; menolak akses lintas pengguna." }
    }
    return uid
}

internal suspend fun Task<Void>.awaitWrite(
    isOnline: Boolean,
    operationType: OperationType,
    path: String,
) {
    addOnFailureListener { err ->
        handleFirestoreError(err, operationType, path)
    }
    if (isOnline) {
        // Wait briefly for server ACK / fast permission-denied error; if network is flaky,
        // Firestore's persistent local cache has already applied the mutation optimistically.
        withTimeoutOrNull(3500L) {
            await()
        }
    }
}

internal suspend fun Query.getOfflineAware(): QuerySnapshot {
    return try {
        get(Source.DEFAULT).await()
    } catch (_: Exception) {
        get(Source.CACHE).await()
    }
}

internal inline fun <reified T : Any> observeUserCollection(
    auth: FirebaseAuth?,
    userId: String,
    path: String,
    crossinline queryProvider: () -> Query,
    crossinline transform: (List<T>) -> List<T> = { it },
): Flow<List<T>> = flow {
    if (userId.isBlank() || auth?.currentUser?.uid != userId) {
        emit(emptyList())
        return@flow
    }
    emitAll(
        queryProvider()
            .snapshots()
            .map { snapshot ->
                val items = snapshot.toObjects(
                    T::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                transform(items)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
    )
}

internal suspend inline fun <T> safeFirestoreWrite(
    operationType: OperationType,
    pathProvider: () -> String,
    crossinline block: suspend () -> T,
): Result<T> {
    return try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val path = try {
            pathProvider()
        } catch (_: Exception) {
            "unknown"
        }
        handleFirestoreError(e, operationType, path)
        Result.failure(e)
    }
}
