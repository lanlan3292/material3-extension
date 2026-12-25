package com.lanlan3292.material3.extension

import android.animation.ValueAnimator
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInSine
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.hoverable
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

private enum class HoldButtonPhase {
    Idle,
    Holding,
    Completed,
    Releasing,
}

private class PointerPressFilteringInteractionSource : MutableInteractionSource {
    private val emittedInteractions = MutableSharedFlow<Interaction>(extraBufferCapacity = 8)
    private val suppressedPresses = mutableSetOf<PressInteraction.Press>()
    private val suppressedFocuses = mutableSetOf<FocusInteraction.Focus>()
    private val forwardedFocuses = mutableSetOf<FocusInteraction.Focus>()
    var allowKeyboardPresses: Boolean = false
    var suppressFocusInteractions: Boolean = false

    override val interactions: Flow<Interaction> = emittedInteractions

    override suspend fun emit(interaction: Interaction) {
        if (shouldEmit(interaction)) emittedInteractions.emit(interaction)
    }

    override fun tryEmit(interaction: Interaction): Boolean =
        if (shouldEmit(interaction)) emittedInteractions.tryEmit(interaction) else true

    private fun shouldEmit(interaction: Interaction): Boolean = when (interaction) {
        is HoverInteraction.Enter, is HoverInteraction.Exit -> false
        is FocusInteraction.Focus -> {
            if (suppressFocusInteractions) {
                suppressedFocuses += interaction
                false
            } else {
                forwardedFocuses += interaction
                true
            }
        }
        is FocusInteraction.Unfocus -> when {
            suppressedFocuses.remove(interaction.focus) -> false
            forwardedFocuses.remove(interaction.focus) -> true
            else -> false
        }
        is PressInteraction.Press -> {
            if (allowKeyboardPresses) {
                true
            } else {
                suppressedPresses += interaction
                false
            }
        }
        is PressInteraction.Release -> !suppressedPresses.remove(interaction.press)
        is PressInteraction.Cancel -> !suppressedPresses.remove(interaction.press)
        else -> true
    }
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

private fun holdElapsedFraction(progress: Float, easing: Easing): Float {
    var lowerBound = 0f
    var upperBound = 1f
    repeat(20) {
        val midpoint = (lowerBound + upperBound) / 2f
        if (easing.transform(midpoint) < progress) {
            lowerBound = midpoint
        } else {
            upperBound = midpoint
        }
    }
    return (lowerBound + upperBound) / 2f
}

/** A Material 3 button that confirms after being continuously held. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HoldConfirmButton(
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    holdDurationMillis: Long = 500L,
    keyboardRequiresHold: Boolean = false,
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
    val buttonInteractionSource = remember { PointerPressFilteringInteractionSource() }
    buttonInteractionSource.suppressFocusInteractions = keyboardRequiresHold
    val hoverInteractionSource = remember { MutableInteractionSource() }
    val isHovered by hoverInteractionSource.collectIsHoveredAsState()
    var phase by remember { mutableStateOf(HoldButtonPhase.Idle) }
    var keyboardHolding by remember { mutableStateOf(false) }
    var pointerPressed by remember { mutableStateOf(false) }
    var buttonHasFocus by remember { mutableStateOf(false) }
    val currentOnConfirm by rememberUpdatedState(onConfirm)
    val currentEnabled by rememberUpdatedState(enabled)
    val shouldScale = isHovered || pointerPressed || (keyboardRequiresHold && buttonHasFocus)
    val focusScale by animateFloatAsState(
        targetValue = if (shouldScale) 1.04f else 1f,
        animationSpec =
            if (ValueAnimator.areAnimatorsEnabled()) {
                tween(durationMillis = 220)
            } else {
                snap()
            },
        label = "holdConfirmFocusScale",
    )

    LaunchedEffect(enabled) {
        if (!enabled) {
            keyboardHolding = false
            buttonInteractionSource.allowKeyboardPresses = false
            pointerPressed = false
            phase = HoldButtonPhase.Idle
            progress.snapTo(0f)
        }
    }

    LaunchedEffect(phase, holdDurationMillis) {
        when (phase) {
            HoldButtonPhase.Holding -> {
                val easing = holdProgressEasing(holdDurationMillis)
                val startingProgress = progress.value.coerceIn(0f, 1f)
                val startingElapsedMillis =
                    holdElapsedFraction(startingProgress, easing).toDouble() * holdDurationMillis
                val startTimeNanos = withFrameNanos { it }
                var elapsedMillis = startingElapsedMillis
                while (elapsedMillis < holdDurationMillis.toDouble() && phase == HoldButtonPhase.Holding) {
                    val frameTimeNanos = withFrameNanos { it }
                    val newlyElapsedMillis =
                        ((frameTimeNanos - startTimeNanos) / 1_000_000.0).coerceAtLeast(0.0)
                    elapsedMillis = startingElapsedMillis + newlyElapsedMillis
                    val fraction = (elapsedMillis / holdDurationMillis).toFloat().coerceIn(0f, 1f)
                    progress.snapTo(easing.transform(fraction))
                }
                if (phase == HoldButtonPhase.Holding && currentEnabled) {
                    progress.snapTo(1f)
                    phase = HoldButtonPhase.Completed
                    currentOnConfirm()
                }
            }

            HoldButtonPhase.Releasing -> {
                delay(200L)
                val fadeStartProgress = progress.value
                val fadeStartNanos = withFrameNanos { it }
                val fadeDurationNanos = 200_000_000L
                while (phase == HoldButtonPhase.Releasing) {
                    val frameTimeNanos = withFrameNanos { it }
                    val fadeFraction =
                        ((frameTimeNanos - fadeStartNanos).toFloat() / fadeDurationNanos).coerceIn(0f, 1f)
                    progress.snapTo(fadeStartProgress * (1f - EaseInSine.transform(fadeFraction)))
                    if (fadeFraction >= 1f) break
                }
                if (phase == HoldButtonPhase.Releasing) phase = HoldButtonPhase.Idle
            }

            HoldButtonPhase.Idle -> progress.snapTo(0f)
            HoldButtonPhase.Completed -> Unit
        }
    }

    val layoutDirection = LocalLayoutDirection.current
    val interactionModifier = Modifier
        .hoverable(interactionSource = hoverInteractionSource, enabled = enabled)
        .onFocusChanged { focusState ->
            buttonHasFocus = focusState.isFocused
            if (!focusState.isFocused && keyboardHolding) {
                keyboardHolding = false
                buttonInteractionSource.allowKeyboardPresses = false
                if (
                    keyboardRequiresHold &&
                    (phase == HoldButtonPhase.Holding || phase == HoldButtonPhase.Completed)
                ) {
                    phase = HoldButtonPhase.Releasing
                }
            }
        }
        .onPreviewKeyEvent { event ->
            val isConfirmKey =
                event.key == Key.Spacebar ||
                    event.key == Key.Enter ||
                    event.key == Key.NumPadEnter ||
                    event.key == Key.DirectionCenter

            if (!enabled || !isConfirmKey) {
                false
            } else {
                when (event.type) {
                    KeyEventType.KeyDown -> {
                        if (!keyboardHolding) {
                            keyboardHolding = true
                            buttonInteractionSource.allowKeyboardPresses = !keyboardRequiresHold
                            if (keyboardRequiresHold) {
                                if (phase == HoldButtonPhase.Idle) phase = HoldButtonPhase.Holding
                            } else {
                                currentOnConfirm()
                            }
                        }
                        keyboardRequiresHold
                    }

                    KeyEventType.KeyUp -> {
                        if (keyboardHolding) {
                            keyboardHolding = false
                            buttonInteractionSource.allowKeyboardPresses = false
                            if (
                                keyboardRequiresHold &&
                                (phase == HoldButtonPhase.Holding || phase == HoldButtonPhase.Completed)
                            ) {
                                phase = HoldButtonPhase.Releasing
                            }
                        }
                        keyboardRequiresHold
                    }

                    else -> false
                }
            }
        }
        .pointerInput(enabled, holdDurationMillis) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                pointerPressed = true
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
                    pointerPressed = false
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
            onClick(label = confirmActionLabel) {
                if (enabled) {
                    onConfirm()
                    true
                } else {
                    false
                }
            }
        }

    Button(
        onClick = {},
        modifier = modifier
            .graphicsLayer {
                scaleX = focusScale
                scaleY = focusScale
            }
            .then(interactionModifier),
        enabled = enabled,
        shape = shape,
        colors = colors,
        elevation = elevation,
        border = border,
        contentPadding = contentPadding,
        interactionSource = buttonInteractionSource,
        content = content,
    )
}
