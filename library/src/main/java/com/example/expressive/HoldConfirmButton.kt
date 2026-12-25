package com.lanlan3292.material3.extension

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInSine
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private enum class HoldButtonPhase {
    Idle,
    Holding,
    Completed,
    Releasing,
}

private fun holdProgressEasing(holdDurationMillis: Long): Easing {
    val easingStrength = (1f - holdDurationMillis / 1000f).coerceIn(0f, 1f)
    if (easingStrength == 0f) return LinearEasing

    return Easing { fraction ->
        val remaining = 1f - fraction
        val easeOut = 1f - remaining * remaining * remaining
        fraction + (easeOut - fraction) * easingStrength
    }
}

/** A Material 3 button that confirms after being continuously held. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HoldConfirmButton(
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    holdDurationMillis: Long = 500L,
    enabled: Boolean = true,
    contentDescription: String? = null,
    confirmActionLabel: String = "Confirm",
    progressColor: Color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f),
    shape: Shape = ButtonDefaults.shape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    elevation: ButtonElevation? = ButtonDefaults.buttonElevation(),
    border: androidx.compose.foundation.BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    require(holdDurationMillis > 0L) { "holdDurationMillis must be positive" }

    val progress = remember { Animatable(0f) }
    var phase by remember { mutableStateOf(HoldButtonPhase.Idle) }
    val currentOnConfirm by rememberUpdatedState(onConfirm)
    val currentEnabled by rememberUpdatedState(enabled)

    LaunchedEffect(enabled) {
        if (!enabled) {
            phase = HoldButtonPhase.Idle
            progress.snapTo(0f)
        }
    }

    LaunchedEffect(phase, holdDurationMillis) {
        when (phase) {
            HoldButtonPhase.Holding -> {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = holdDurationMillis.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                        easing = holdProgressEasing(holdDurationMillis),
                    ),
                )
                if (phase == HoldButtonPhase.Holding && currentEnabled) {
                    phase = HoldButtonPhase.Completed
                    currentOnConfirm()
                }
            }

            HoldButtonPhase.Releasing -> {
                delay(200L)
                progress.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 200, easing = EaseInSine),
                )
                if (phase == HoldButtonPhase.Releasing) phase = HoldButtonPhase.Idle
            }

            HoldButtonPhase.Idle -> progress.snapTo(0f)
            HoldButtonPhase.Completed -> Unit
        }
    }

    val layoutDirection = LocalLayoutDirection.current
    val interactionModifier = Modifier
        .pointerInput(enabled, holdDurationMillis) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                phase = HoldButtonPhase.Holding
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break

                        val position = change.position
                        if (
                            position.x < 0f || position.x > size.width ||
                            position.y < 0f || position.y > size.height
                        ) {
                            break
                        }
                    }
                } finally {
                    if (
                        currentEnabled &&
                        (phase == HoldButtonPhase.Holding || phase == HoldButtonPhase.Completed)
                    ) {
                        phase = HoldButtonPhase.Releasing
                    }
                }
            }
        }
        .clip(shape)
        .drawWithContent {
            drawContent()
            val fraction = progress.value.coerceIn(0f, 1f)
            if (fraction > 0f) {
                val fillWidth = size.width * fraction
                val left = if (layoutDirection == LayoutDirection.Rtl) size.width - fillWidth else 0f
                drawRect(
                    color = progressColor,
                    topLeft = Offset(left, 0f),
                    size = Size(fillWidth, size.height),
                )
            }
        }
        .semantics {
            role = Role.Button
            if (contentDescription != null) this.contentDescription = contentDescription
            progressBarRangeInfo = ProgressBarRangeInfo(progress.value, 0f..1f)
            onClick(label = confirmActionLabel) {
                if (enabled) {
                    onConfirm()
                    true
                } else {
                    false
                }
            }
        }

    CompositionLocalProvider(LocalRippleConfiguration provides null) {
        Button(
            onClick = {},
            modifier = modifier.then(interactionModifier),
            enabled = enabled,
            shape = shape,
            colors = colors,
            elevation = elevation,
            border = border,
            contentPadding = contentPadding,
            content = content,
        )
    }
}
