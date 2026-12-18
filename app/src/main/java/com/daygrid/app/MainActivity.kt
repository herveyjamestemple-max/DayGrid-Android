package com.daygrid.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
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
            val animationsEnabled by settingsRepo.animationEnabled
                .collectAsStateWithLifecycle(initialValue = true)

            // Nullable onboarding state: null = still loading (show brand splash).
            var onboardingCompleted by remember { mutableStateOf<Boolean?>(null) }
            LaunchedEffect(Unit) {
                settingsRepo.onboardingCompleted.collect { onboardingCompleted = it }
            }

            // Persisted language -> per-app locales (recreates activity once
            // per change; guarded by comparing against the current value).
            // IMPORTANT: no "en" placeholder here — using
            // collectAsStateWithLifecycle(initialValue = "en") races on
            // recreate: the placeholder fires setApplicationLocales(en)
            // before DataStore emits the stored value, undoing the user's
            // Filipino/Cebuano choice (verified on emulator, cycle 4).
            var language by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(Unit) {
                settingsRepo.language.collect { language = it }
            }
            LaunchedEffect(language) {
                val current = language ?: return@LaunchedEffect
                val tags = when (current) {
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
            val resolvedDark = darkTheme ?: androidx.compose.foundation.isSystemInDarkTheme()

            // Edge-to-edge: keep the system bars transparent and flip icon
            // appearance to match the ACTUAL in-app theme (which can differ
            // from the system setting when the user forces light/dark).
            androidx.compose.runtime.SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !resolvedDark
                    isAppearanceLightNavigationBars = !resolvedDark
                }
                window.statusBarColor = android.graphics.Color.TRANSPARENT
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
            }

            DayGridTheme(darkTheme = resolvedDark) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        OfflineBanner()
                        Box(modifier = Modifier.weight(1f)) {
                    when (onboardingCompleted) {
                        null -> BrandSplash(animate = animationsEnabled)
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
                        true -> DayGridNavigation(
                            factory = viewModelFactory,
                            animateTransitions = animationsEnabled
                        )
                    }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Automatic offline-mode banner (2.0): appears only while the device has no
 * validated internet, reassures that local work continues, and disappears
 * on reconnect. Polite live region; never blocks interaction.
 */
@Composable
private fun OfflineBanner() {
    val online by com.daygrid.app.network.ConnectivityMonitor.isOnline
        .collectAsStateWithLifecycle()
    AnimatedVisibility(
        visible = !online,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { liveRegion = LiveRegionMode.Polite }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "⚠",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = stringResource(R.string.offline_message),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

/**
 * Branded entry state shown only while preferences load (typically a few
 * hundred ms — the Android 12+ system splash covers process start, this
 * composable covers the DataStore read so there is no white flash).
 * Grid-mark tile + wordmark + tagline; gentle fade/scale entrance unless
 * the user disabled animations in Settings.
 */
@Composable
private fun BrandSplash(animate: Boolean) {
    val progress = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(animate) {
        if (animate) progress.animateTo(1f, tween(350))
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = progress.value
                val s = 0.92f + 0.08f * progress.value
                scaleX = s
                scaleY = s
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(104.dp)
                .background(
                    MaterialTheme.colorScheme.primary,
                    RoundedCornerShape(26.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = null,
                tint = Color.Unspecified,
                modifier = Modifier.size(80.dp)
            )
        }
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                ) { append("Day") }
                withStyle(
                    SpanStyle(
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                ) { append("Grid") }
            },
            style = MaterialTheme.typography.headlineLarge
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.splash_tagline),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
