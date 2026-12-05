package com.example
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import com.google.firebase.FirebaseApp

@RunWith(RobolectricTestRunner::class)
class FirebaseInitTest {
    @Test
    fun testInit() {
        val app = RuntimeEnvironment.getApplication() as ShadowShieldApplication
        app.onCreate()
        assertNotNull(FirebaseApp.getInstance())
    }
}
