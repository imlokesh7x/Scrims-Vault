package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.cloud.FirebaseSafety
import com.google.firebase.FirebaseOptions
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirebaseSafetyTest {

    @Test
    fun `firebase options resolve from google-services resources`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val options = FirebaseOptions.fromResource(context)
        assertNotNull("Expected FirebaseOptions.fromResource(context) to be non-null", options)
        assertTrue(
            "Expected FirebaseSafety.ensureInitialized(context) to succeed, lastDiag=${FirebaseSafety.lastDiagnosticMessage}",
            FirebaseSafety.ensureInitialized(context)
        )
    }
}
