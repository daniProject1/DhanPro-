package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.ui.components.BentoCard
import com.example.ui.components.DhanProAmbientBackground
import com.example.ui.components.DhanProFooter
import com.example.ui.components.DhanProWelcomeNoticeCard
import com.example.ui.components.SectionEyebrow
import com.example.ui.components.ThemeToggleIconButton
import com.example.ui.components.dhanProGlassBorderBrush
import com.example.ui.components.dhanProGlassContainerColor
import com.example.ui.theme.LocalDhanProColors
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun resolveDefaultWebClientId(context: Context): String? {
    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    if (resId == 0) return null
    return runCatching { context.getString(resId) }.getOrNull()?.takeIf { it.isNotBlank() }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
    isOnline: Boolean = true,
) {
    if (FirebaseApp.getApps(context).isEmpty()) {
        onUnauthenticated()
        return
    }
    // Cached Firebase Auth session works offline too.
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    if (!isOnline) {
        onUnauthenticated()
        return
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
    isOnline: Boolean = true,
) {
    if (FirebaseApp.getApps(context).isEmpty()) {
        onAuthError("Konfigurasi Firebase belum tersedia pada build ini. Gunakan Mode Offline untuk memakai seluruh aplikasi secara lokal.")
        return
    }
    if (!isOnline) {
        onAuthError("Perangkat sedang offline. Sambungkan internet untuk login Google, atau pilih Mode Offline (Penyimpanan Lokal).")
        return
    }
    val clientId = resolveDefaultWebClientId(context) ?: run {
        onAuthError("Konfigurasi Google Sign-In tidak ditemukan. Gunakan Mode Offline untuk memakai aplikasi secara lokal.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val activity = context.findActivity()
                ?: run {
                    onAuthError("Activity tidak tersedia untuk masuk.")
                    return@launch
                }
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Tipe kredensial tidak dikenali.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            val detail = (e.errorMessage?.toString() ?: e.message).orEmpty()
            val lower = detail.lowercase()
            if (
                "10:" in lower ||
                "28444" in lower ||
                "developer" in lower ||
                "whitelisted" in lower ||
                "reauth" in lower ||
                "sha" in lower ||
                "failed" in lower
            ) {
                onAuthError(
                    "Login Google gagal ($detail). Pastikan keystore SHA-1 APK sama dengan Firebase OAuth, atau gunakan Mode Offline."
                )
            } else {
                onAuthCancelled()
            }
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No Google credentials found: ${e.message}", e)
            onAuthError("Akun Google belum ditemukan di perangkat ini. Pastikan Anda sudah login Google di setelan perangkat atau gunakan Mode Offline.")
        } catch (e: GetCredentialException) {
            Log.e("Auth", "CredentialManager error during sign-in", e)
            val msg = (e.errorMessage?.toString() ?: e.message).orEmpty()
            val friendly = when {
                msg.contains("network", ignoreCase = true) ->
                    "Koneksi internet tidak stabil saat menghubungi Google Sign-In. Coba lagi atau gunakan Mode Offline."
                msg.contains("developer", ignoreCase = true) ||
                    msg.contains("10:", ignoreCase = true) ||
                    msg.contains("28444", ignoreCase = true) ||
                    msg.contains("whitelisted", ignoreCase = true) ->
                    "Konfigurasi SHA-1 / OAuth APK tidak cocok dengan Firebase ($msg). Anda tetap bisa memakai Mode Offline."
                msg.isNotBlank() ->
                    "Gagal masuk dengan Google ($msg). Anda dapat mencoba lagi atau gunakan Mode Offline."
                else -> "Gagal masuk dengan Google. Coba lagi atau gunakan Mode Offline."
            }
            onAuthError(friendly)
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            val raw = e.localizedMessage.orEmpty()
            val friendly = if (raw.contains("network", ignoreCase = true)) {
                "Gagal terhubung ke server Google. Periksa koneksi Anda atau gunakan Mode Offline."
            } else {
                raw.ifBlank { "Gagal masuk dengan Google." }
            }
            onAuthError(friendly)
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                runCatching { Firebase.auth.signOut() }
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun AuthScreen(
    isOnline: Boolean,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onAuthSuccess: () -> Unit,
    onEnterOfflineMode: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val semantic = LocalDhanProColors.current
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope,
            isOnline = isOnline,
        )
    }

    val dotColor = semantic.border

    DhanProAmbientBackground(isDark = isDarkTheme) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Cached architectural dot grid atmosphere (zero per-frame recalculation)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val step = 28.dp.toPx()
                        val radius = 1.2.dp.toPx()
                        val color = dotColor.copy(alpha = 0.55f)
                        val canvasWidth = size.width
                        val canvasHeight = size.height
                        val offsets = buildList {
                            var x = step * 0.5f
                            while (x < canvasWidth) {
                                var y = step * 0.5f
                                while (y < canvasHeight) {
                                    add(Offset(x, y))
                                    y += step
                                }
                                x += step
                            }
                        }
                        onDrawBehind {
                            for (offset in offsets) {
                                drawCircle(
                                    color = color,
                                    radius = radius,
                                    center = offset,
                                )
                            }
                        }
                    },
            )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar row with brand mark + theme switcher
            Row(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.dhanpro_icon_1796390682026),
                        contentDescription = "Logo DhanPro",
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                    Column {
                        Text(
                            text = "DhanPro",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Personal Studio",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.mutedText,
                        )
                    }
                }
                ThemeToggleIconButton(
                    isDark = isDarkTheme,
                    onToggle = onToggleTheme,
                )
            }

            Spacer(Modifier.height(32.dp))

            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // Editorial Headline Block
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionEyebrow(
                        text = "100% Ruang Kerja Privat",
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Fokus belajar, peta ide, dan rencana hidup dalam satu kanvas rapi.",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Disusun terstruktur tanpa gangguan. Semua folder roadmap, mind map, catatan, jadwal, dan pohon harapan tersinkron aman ke akun pribadi Anda.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = semantic.mutedText,
                    )
                }

                // Opening Welcome Notice: DhanPro = DhanProductivity
                DhanProWelcomeNoticeCard()

                // Editorial Index Card (numbered architectural rows instead of icon-box slop)
                BentoCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentBarColor = MaterialTheme.colorScheme.primary,
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        CapabilityIndexRow(
                            index = "01",
                            title = "Kanvas Roadmap & Mind Map Terisolasi",
                            detail = "Folder terpisah per modul agar proyek dan materi belajar tetap tertata.",
                        )
                        HorizontalDivider(
                            color = semantic.border,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                        CapabilityIndexRow(
                            index = "02",
                            title = "Asisten Gemini ke Notes & Roadmap",
                            detail = "Rapikan catatan mentah dan ubah balasan AI langsung menjadi peta belajar.",
                        )
                        HorizontalDivider(
                            color = semantic.border,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                        CapabilityIndexRow(
                            index = "03",
                            title = "Jadwal, Kalender & Pohon Harapan",
                            detail = "Lacak menit fokus harian, milestone target, dan pencapaian hidup.",
                        )
                    }
                }

                if (!isOnline) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = semantic.warningContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudOff,
                                contentDescription = "Offline",
                                tint = semantic.warning,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Perangkat sedang offline. Anda dapat langsung membuka seluruh aplikasi menggunakan Mode Offline (Lokal).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                if (errorMessage != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
                    ) {
                        Text(
                            text = errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                Button(
                    onClick = {
                        errorMessage = null
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isLoading = false
                                errorMessage = "Proses login Google dibatalkan atau belum selesai. Pastikan SHA-1 keystore cocok & akun Google aktif, atau gunakan Mode Offline."
                            },
                            isOnline = isOnline,
                        )
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("google_sign_in_button"),
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text("Menghubungkan Akun...")
                    } else {
                        Text(
                            text = "Masuk dengan Google",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                OutlinedButton(
                    onClick = onEnterOfflineMode,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = dhanProGlassContainerColor(alpha = if (isDarkTheme) 0.65f else 0.72f),
                    ),
                    border = BorderStroke(1.dp, dhanProGlassBorderBrush()),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("offline_mode_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Buka Mode Offline (Penyimpanan Lokal)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                Spacer(Modifier.height(8.dp))
                DhanProFooter()
            }
        }
    }
    }
}

@Composable
private fun CapabilityIndexRow(
    index: String,
    title: String,
    detail: String,
) {
    val semantic = LocalDhanProColors.current
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = index,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = semantic.mutedText,
            )
        }
    }
}
