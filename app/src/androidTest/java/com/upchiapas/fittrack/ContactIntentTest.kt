package com.upchiapas.fittrack

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.upchiapas.fittrack.features.contact.domain.CONTACT_ADDRESS
import com.upchiapas.fittrack.features.contact.presentation.contactMailIntent
import com.upchiapas.fittrack.features.contact.presentation.openContactEmail
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ContactIntentTest {
    @Test fun independentMailIntentIncludesOnlyRecipientAndSubject() {
        val intent = contactMailIntent()
        assertEquals(Intent.ACTION_SENDTO, intent.action)
        assertEquals("mailto", intent.data?.scheme)
        val raw = intent.data?.encodedSchemeSpecificPart.orEmpty()
        assertEquals(CONTACT_ADDRESS, raw.substringBefore("?"))
        assertEquals("subject=Contacto - FitTrack", Uri.decode(raw.substringAfter("?")))
        assertNull(intent.extras)
    }

    @Test fun unavailableEmailApplicationReturnsFallback() {
        assertFalse(openContactEmail { throw ActivityNotFoundException() })
    }
}
