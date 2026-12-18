package com.daygrid.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Regression coverage for the 1.1.0 Priority-1 fix: language selection and
 * onboarding completion must persist across repository instances (i.e. the
 * DataStore file), so relaunching never re-asks for language or onboarding.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsRepositoryTest {

    @Test
    fun languageAndOnboarding_persistAcrossInstances() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Fresh repository: defaults (English, onboarding not completed).
        val first = SettingsRepository(context)
        assertEquals("en", first.language.first())
        assertFalse(first.onboardingCompleted.first())

        // Simulate onboarding finish with Filipino selected.
        SettingsRepository(context).setLanguage("fil")
        SettingsRepository(context).setOnboardingCompleted(true)
        SettingsRepository(context).setTheme(2)

        // Simulate relaunch: brand-new instance reads the same file.
        val relaunched = SettingsRepository(context)
        assertEquals("fil", relaunched.language.first())
        assertTrue(relaunched.onboardingCompleted.first())
        assertEquals(2, relaunched.theme.first())
    }

    @Test
    fun aiContextSharing_defaultsOff_andCanBeDisabledAgain() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Privacy requirement: context sharing is opt-in, OFF by default.
        val fresh = SettingsRepository(context)
        assertFalse(fresh.aiContextEnabled.first())

        SettingsRepository(context).setAiContextEnabled(true)
        assertTrue(SettingsRepository(context).aiContextEnabled.first())

        // The user can disable sharing at any time.
        SettingsRepository(context).setAiContextEnabled(false)
        assertFalse(SettingsRepository(context).aiContextEnabled.first())
    }
}
