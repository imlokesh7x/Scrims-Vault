package com.example.data.cloud

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Defensive Firebase bootstrap helpers so the app never crashes on startup
 * if `app/google-services.json` is omitted or Firebase fails to auto-initialize.
 */
object FirebaseSafety {

    private const val TAG = "FirebaseSafety"

    fun hasGoogleServicesConfig(context: Context): Boolean {
        val appIdRes = context.resources.getIdentifier("google_app_id", "string", context.packageName)
        if (appIdRes == 0) return false
        return runCatching { context.getString(appIdRes).isNotBlank() }.getOrDefault(false)
    }

    fun ensureInitialized(context: Context): Boolean {
        val appCtx = context.applicationContext ?: context
        return runCatching {
            if (FirebaseApp.getApps(appCtx).isNotEmpty()) {
                true
            } else if (!hasGoogleServicesConfig(appCtx)) {
                Log.w(TAG, "google_app_id missing; running in offline/local-only mode")
                false
            } else {
                FirebaseApp.initializeApp(appCtx) != null
            }
        }.onFailure { e ->
            Log.e(TAG, "Firebase initialization failed; falling back to local mode", e)
        }.getOrDefault(false)
    }

    fun safeAuth(context: Context): FirebaseAuth? {
        if (!ensureInitialized(context)) return null
        return runCatching { Firebase.auth }
            .onFailure { e -> Log.e(TAG, "Firebase.auth unavailable", e) }
            .getOrNull()
    }

    fun safeFirestore(context: Context, databaseId: String): FirebaseFirestore? {
        if (!ensureInitialized(context)) return null
        return runCatching {
            FirebaseFirestore.getInstance(databaseId)
        }.onFailure { e ->
            Log.e(TAG, "FirebaseFirestore.getInstance($databaseId) unavailable", e)
        }.getOrNull()
    }
}
