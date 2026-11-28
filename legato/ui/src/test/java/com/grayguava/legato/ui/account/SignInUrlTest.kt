package com.grayguava.legato.ui.account

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SignInUrlTest {

    @Test fun signingInAsksGoogleForASilentOne() {
        val url = signInUrl(addAccount = false)
        assertTrue(url.startsWith("https://accounts.google.com/ServiceLogin?"))
        assertTrue(url.contains("passive=true"))
    }

    @Test fun addingAnAccountOpensTheAccountChooser() {
        val url = signInUrl(addAccount = true)
        assertTrue(url.startsWith("https://accounts.google.com/AddSession?"))
        assertFalse(url.contains("passive=true"))
    }
}
