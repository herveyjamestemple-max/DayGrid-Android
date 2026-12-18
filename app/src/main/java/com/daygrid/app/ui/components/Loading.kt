package com.daygrid.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Shared motion tokens (2.0 design system): one easing/duration language. */
object DayGridMotion {
    val standardEasing = FastOutSlowInEasing
    const val SCREEN_MS = 300
    const val ELEMENT_MS = 220
    const val SHIMMER_MS = 1200
}

/**
 * Shimmering placeholder block matching real component shapes.
 * When [animate] is false (reduced-motion preference) it renders a static
 * low-alpha block instead of animating.
 */
@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    animate: Boolean = true
) {
    val alpha = if (animate) {
        val transition = rememberInfiniteTransition(label = "skeleton")
        val value by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.75f,
            animationSpec = infiniteRepeatable(
                animation = tween(DayGridMotion.SHIMMER_MS, easing = DayGridMotion.standardEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "skeleton-alpha"
        )
        value
    } else {
        0.5f
    }
    Box(
        modifier = modifier.background(
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha),
            RoundedCornerShape(12.dp)
        )
    )
}

/** Card-shaped skeleton matching DayGridCard geometry. */
@Composable
fun CardSkeleton(height: androidx.compose.ui.unit.Dp = 72.dp, animate: Boolean = true) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        SkeletonBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
            animate = animate
        )
    }
}

/** Vertical list of card skeletons (dashboard/lists initial loading). */
@Composable
fun ListSkeleton(count: Int = 4, animate: Boolean = true, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = "Loading" },
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        repeat(count) { CardSkeleton(animate = animate) }
    }
}

/** Inline spinner + label for short operations (backup/restore/AI states). */
@Composable
fun InlineLoading(label: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.semantics { contentDescription = label },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Typing indicator for the AI assistant: three dots with staggered pulse. */
@Composable
fun TypingIndicator(modifier: Modifier = Modifier, animate: Boolean = true) {
    val transition = rememberInfiniteTransition(label = "typing")
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { index ->
            val alpha by transition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(600, delayMillis = index * 180, easing = DayGridMotion.standardEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "typing-dot-$index"
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        MaterialTheme.colorScheme.primary.copy(alpha = if (animate) alpha else 0.7f),
                        RoundedCornerShape(4.dp)
                    )
            )
        }
    }
}
