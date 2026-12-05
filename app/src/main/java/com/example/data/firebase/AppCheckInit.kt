package com.example.data.firebase

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val APPCHECK_STORE_PREFIX = "com.google.firebase.appcheck.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val INJECTED_PREFS_NAME = "dhanpro_appcheck_injected_store"
private const val INJECTED_TOKEN_KEY = "injected_debug_token"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

object AppCheckInitStatus {
    @Volatile
    var providerLabel: String = "Belum diinisialisasi"
        internal set

    @Volatile
    var initError: String? = null
        internal set

    @Volatile
    var tokenReady: Boolean = false
        internal set

    @Volatile
    var lastTokenError: String? = null
        internal set
}

private fun formatExceptionDiagnostic(ex: Throwable): String = buildString {
    append(ex.javaClass.simpleName)
    val msg = ex.message?.trim()
    if (!msg.isNullOrEmpty()) {
        append(": ")
        append(msg.take(180))
    }
    val cause = ex.cause
    if (cause != null && cause !== ex) {
        val causeMsg = cause.message?.trim()
        if (!causeMsg.isNullOrEmpty() && causeMsg != msg) {
            append(" | cause: ")
            append(cause.javaClass.simpleName)
            append(": ")
            append(causeMsg.take(120))
        }
    }
}

private fun warmUpAndRecordAppCheckToken() {
    runCatching {
        FirebaseAppCheck.getInstance().getAppCheckToken(false)
            .addOnSuccessListener { result ->
                AppCheckInitStatus.tokenReady = result.token.isNotBlank()
                AppCheckInitStatus.lastTokenError = null
                Log.d(TAG, "Initial App Check token fetched (${AppCheckInitStatus.providerLabel}).")
            }
            .addOnFailureListener { ex ->
                AppCheckInitStatus.tokenReady = false
                val diag = formatExceptionDiagnostic(ex)
                if (AppCheckInitStatus.lastTokenError == null || !"too many attempts".equals(ex.message?.trim(), ignoreCase = true)) {
                    AppCheckInitStatus.lastTokenError = diag
                }
                Log.e(TAG, "Initial App Check token failed (${AppCheckInitStatus.providerLabel}): $diag", ex)
            }
    }.onFailure { ex ->
        AppCheckInitStatus.tokenReady = false
        AppCheckInitStatus.lastTokenError = formatExceptionDiagnostic(ex)
        Log.e(TAG, "Failed to request initial App Check token", ex)
    }
}

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val recaptchaResId = context.resources.getIdentifier(
            RECAPTCHA_SITE_KEY_RES,
            "string",
            context.packageName
        )
        val recaptchaSiteKey = if (recaptchaResId != 0) {
            runCatching { context.getString(recaptchaResId) }.getOrNull()?.takeIf { it.isNotBlank() }
        } else {
            null
        }

        if (BuildConfig.DEBUG) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val debugStorePrefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            val injectedPrefs = context.getSharedPreferences(
                INJECTED_PREFS_NAME,
                Context.MODE_PRIVATE
            )
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            val injectedToken = injectedPrefs.getString(INJECTED_TOKEN_KEY, null)

            when {
                !debugToken.isNullOrEmpty() -> {
                    // Synchronous commit() ensures the debug token is persisted before factory init.
                    debugStorePrefs.edit()
                        .putString(DEBUG_SECRET_KEY, debugToken)
                        .commit()
                    injectedPrefs.edit()
                        .putString(INJECTED_TOKEN_KEY, debugToken)
                        .commit()
                    Log.d(TAG, "App Check debug secret configured successfully.")
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance()
                    )
                    AppCheckInitStatus.providerLabel = "Debug(Intent)"
                    AppCheckInitStatus.initError = null
                    Log.d(TAG, "DebugAppCheckProviderFactory installed.")
                    warmUpAndRecordAppCheckToken()
                }
                !injectedToken.isNullOrEmpty() -> {
                    if (debugStorePrefs.getString(DEBUG_SECRET_KEY, null) != injectedToken) {
                        debugStorePrefs.edit()
                            .putString(DEBUG_SECRET_KEY, injectedToken)
                            .commit()
                    }
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance()
                    )
                    AppCheckInitStatus.providerLabel = "Debug(StoredIntent)"
                    AppCheckInitStatus.initError = null
                    Log.d(TAG, "DebugAppCheckProviderFactory installed from stored injected secret.")
                    warmUpAndRecordAppCheckToken()
                }
                recaptchaSiteKey != null -> {
                    // Clear any unregistered UUID & cached token generated by older debug installs.
                    if (debugStorePrefs.contains(DEBUG_SECRET_KEY)) {
                        debugStorePrefs.edit().remove(DEBUG_SECRET_KEY).commit()
                        context.getSharedPreferences("$APPCHECK_STORE_PREFIX$persistenceKey", Context.MODE_PRIVATE)
                            .edit().clear().commit()
                    }
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(recaptchaSiteKey)
                    )
                    AppCheckInitStatus.providerLabel = "RecaptchaEnterprise(${recaptchaSiteKey.take(8)}…)"
                    AppCheckInitStatus.initError = null
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed (physical debug APK).")
                    warmUpAndRecordAppCheckToken()
                }
                else -> {
                    Log.w(TAG, "No debug token or recaptcha_site_key found; installing DebugAppCheckProviderFactory.")
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        DebugAppCheckProviderFactory.getInstance()
                    )
                    AppCheckInitStatus.providerLabel = "Debug(FallbackNoKey)"
                    AppCheckInitStatus.initError = null
                    warmUpAndRecordAppCheckToken()
                }
            }
        } else {
            if (recaptchaSiteKey != null) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(recaptchaSiteKey)
                )
                AppCheckInitStatus.providerLabel = "RecaptchaEnterprise(${recaptchaSiteKey.take(8)}…)"
                AppCheckInitStatus.initError = null
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                warmUpAndRecordAppCheckToken()
            } else {
                AppCheckInitStatus.providerLabel = "MissingRecaptchaKey"
                AppCheckInitStatus.initError = "recaptcha_site_key tidak ditemukan"
                Log.e(TAG, "recaptcha_site_key string resource not found or blank in package.")
            }
        }
    } catch (e: Exception) {
        AppCheckInitStatus.providerLabel = "InitFailed"
        AppCheckInitStatus.initError = formatExceptionDiagnostic(e)
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
