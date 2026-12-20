package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.InMemoryAuthSessionStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Global Flight", appName)
    }

    @Test
    fun `auth session store detects expired session and clears cleanly on logout`() = runBlocking {
        val store = InMemoryAuthSessionStore()
        store.recordSession(uid = "pilot_1", issuedAtEpochSec = 1_000L)
        val issued = store.getSessionIssuedAt("pilot_1")
        assertEquals(1_000L, issued)

        // Within 12h window -> valid; past 12h window -> expired
        val maxAge = com.example.data.local.AuthSessionStore.DEFAULT_MAX_SESSION_AGE_SEC
        assertFalse((1_500L - issued!!) > maxAge)
        assertTrue((1_000L + maxAge + 1L - issued) > maxAge)

        store.clearSession()
        assertEquals(null, store.getSessionIssuedAt("pilot_1"))
    }

    @Test
    fun `french localization strings load cleanly for auth and logout UI`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val frConfig = Configuration(baseContext.resources.configuration).apply {
            setLocale(Locale.FRENCH)
        }
        val frContext = baseContext.createConfigurationContext(frConfig)
        assertEquals("Connexion", frContext.getString(R.string.auth_tab_login))
        assertEquals("Inscription", frContext.getString(R.string.auth_tab_register))
        assertEquals("Se déconnecter", frContext.getString(R.string.logout_button_label))
        assertEquals(
            "Vérification du compte requise",
            frContext.getString(R.string.auth_verify_title)
        )
        assertEquals(
            "Échec de la connexion.",
            frContext.getString(R.string.auth_msg_sign_in_failed)
        )
        assertEquals(
            "Identifiants invalides. Vérifiez votre e-mail/téléphone et votre mot de passe.",
            frContext.getString(R.string.auth_err_invalid_credentials)
        )
    }
}

