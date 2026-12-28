package com.example.data.cloud

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Defensive Firebase bootstrap helpers that:
 * 1. Read FirebaseOptions directly via the official FirebaseOptions.fromResource API
 * 2. Initialize FirebaseApp explicitly if an OEM optimizer skipped FirebaseInitProvider
 * 3. Never crash the app on launch if `app/google-services.json` wasn't bundled in an APK build
 */
object FirebaseSafety {

    private const val TAG = "FirebaseSafety"

    @Volatile
    var lastDiagnosticMessage: String? = null
        private set

    fun hasGoogleServicesConfig(context: Context): Boolean {
        val appCtx = context.applicationContext ?: context
        return runCatching {
            FirebaseOptions.fromResource(appCtx) != null
        }.getOrDefault(false)
    }

    fun ensureInitialized(context: Context): Boolean {
        val appCtx = context.applicationContext ?: context
        return runCatching {
            if (FirebaseApp.getApps(appCtx).isNotEmpty()) {
                lastDiagnosticMessage = null
                true
            } else {
                val options = FirebaseOptions.fromResource(appCtx)
                if (options == null) {
                    val msg = "This APK was built without app/google-services.json. " +
                        "Export the APK directly from AI Studio, or include app/google-services.json in your GitHub repo and rebuild."
                    lastDiagnosticMessage = msg
                    Log.w(TAG, msg)
                    false
                } else {
                    val initialized = FirebaseApp.initializeApp(appCtx, options) != null
                    lastDiagnosticMessage = if (initialized) null else "FirebaseApp.initializeApp returned null."
                    initialized
                }
            }
        }.onFailure { e ->
            lastDiagnosticMessage = "Firebase init error: ${e.localizedMessage ?: e.javaClass.simpleName}"
            Log.e(TAG, "Firebase initialization failed; falling back to local mode", e)
        }.getOrDefault(false)
    }

    fun safeAuth(context: Context): FirebaseAuth? {
        if (!ensureInitialized(context)) return null
        return runCatching { Firebase.auth }
            .onSuccess { lastDiagnosticMessage = null }
            .onFailure { e ->
                lastDiagnosticMessage = "Google Sign-In unavailable: ${e.localizedMessage ?: e.javaClass.simpleName}"
                Log.e(TAG, "Firebase.auth unavailable", e)
            }
            .getOrNull()
    }

    fun safeFirestore(context: Context, databaseId: String): FirebaseFirestore? {
        if (!ensureInitialized(context)) return null
        return runCatching {
            FirebaseFirestore.getInstance(databaseId)
        }.onFailure { e ->
            lastDiagnosticMessage = "Cloud database unavailable: ${e.localizedMessage ?: e.javaClass.simpleName}"
            Log.e(TAG, "FirebaseFirestore.getInstance($databaseId) unavailable", e)
        }.getOrNull()
    }
}
