package com.daygrid.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.daygrid.app.data.SettingsRepository
import com.daygrid.app.ui.DayGridViewModelFactory
import com.daygrid.app.ui.navigation.DayGridNavigation
import com.daygrid.app.ui.onboarding.OnboardingScreen
import com.daygrid.app.ui.theme.DayGridTheme
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private val settingsRepo by lazy { SettingsRepository(this) }
    private val viewModelFactory by lazy { DayGridViewModelFactory(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            val themeSetting by settingsRepo.theme.collectAsStateWithLifecycle(initialValue = 0)
            val language by settingsRepo.language.collectAsStateWithLifecycle(initialValue = "en")
            val animationsEnabled by settingsRepo.animationEnabled
                .collectAsStateWithLifecycle(initialValue = true)

            // Nullable onboarding state: null = still loading (show brand splash).
            var onboardingCompleted by remember { mutableStateOf<Boolean?>(null) }
            LaunchedEffect(Unit) {
                settingsRepo.onboardingCompleted.collect { onboardingCompleted = it }
            }

            // Persisted language -> per-app locales (recreates activity once
            // per change; guarded by comparing against the current value).
            LaunchedEffect(language) {
                val tags = when (language) {
                    "fil" -> "fil"
                    "ceb" -> "ceb"
                    else -> "en"
                }
                val target = LocaleListCompat.forLanguageTags(tags)
                if (AppCompatDelegate.getApplicationLocales() != target) {
                    AppCompatDelegate.setApplicationLocales(target)
                }
            }

            val darkTheme: Boolean? = when (themeSetting) {
                1 -> false
                2 -> true
                else -> null // system
            }

            DayGridTheme(darkTheme = darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    when (onboardingCompleted) {
                        null -> BrandSplash()
                        false -> {
                            val scope = rememberCoroutineScope()
                            OnboardingScreen(
                                animateTransitions = animationsEnabled,
                                onFinished = { tag ->
                                    scope.launch {
                                        settingsRepo.setLanguage(tag)
                                        settingsRepo.setOnboardingCompleted(true)
                                    }
                                }
                            )
                        }
                        true -> DayGridNavigation(factory = viewModelFactory)
                    }
                }
            }
        }
    }
}

@Composable
private fun BrandSplash() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(24.dp))
        CircularProgressIndicator()
    }
}
