package com.lanlan3292.material3.extension.demo

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MusicOff
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.TextField
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.rememberSliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.lanlan3292.material3.extension.ExpressiveIntensitySlider
import com.lanlan3292.material3.extension.ExpandableCard
import com.lanlan3292.material3.extension.HoldConfirmButton

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val isDarkTheme = androidx.compose.foundation.isSystemInDarkTheme()
            val context = LocalContext.current
            val dynamicColorAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            val systemPalette = remember {
                if (!dynamicColorAvailable) {
                    emptyList()
                } else {
                    val groups = listOf(
                        "system_accent1",
                        "system_accent2",
                        "system_accent3",
                        "system_neutral1",
                        "system_neutral2",
                    )
                    val tones = listOf(0, 10, 50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000)
                    groups.flatMap { group ->
                        tones.mapNotNull { tone ->
                            val name = "${group}_$tone"
                            val resourceId = context.resources.getIdentifier(name, "color", "android")
                            if (resourceId == 0) {
                                null
                            } else {
                                name to Color(context.resources.getColor(resourceId, context.theme))
                            }
                        }
                    }
                }
            }
            var useSystemDynamicColor by remember { mutableStateOf(false) }
            var isColorPaletteExpanded by remember { mutableStateOf(false) }
            var trackHeightText by remember { mutableStateOf("40") }
            var particleCountText by remember { mutableStateOf("22") }
            var segmentCountText by remember { mutableStateOf("0") }
            var isRtl by remember { mutableStateOf(false) }
            var holdDurationText by remember { mutableStateOf("500") }
            var holdConfirmEnabled by remember { mutableStateOf(true) }
            var keyboardRequiresHold by remember { mutableStateOf(false) }
            var holdConfirmCount by remember { mutableIntStateOf(0) }
            var insetIconStyle by remember { mutableIntStateOf(0) }
            var iconMenuExpanded by remember { mutableStateOf(false) }
            val trackHeight = trackHeightText.toIntOrNull()?.coerceIn(12, 100) ?: 40
            val particleCount = particleCountText.toIntOrNull()?.coerceIn(0, 100) ?: 22
            val segmentCount = segmentCountText.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val sliderSteps = if (segmentCount > 0) (segmentCount - 1).coerceAtLeast(0) else 0
            val holdDuration = holdDurationText.toLongOrNull()?.takeIf { it > 0L }
            MaterialTheme(
                colorScheme = when {
                    useSystemDynamicColor && dynamicColorAvailable && isDarkTheme ->
                        androidx.compose.material3.dynamicDarkColorScheme(context)
                    useSystemDynamicColor && dynamicColorAvailable ->
                        androidx.compose.material3.dynamicLightColorScheme(context)
                    isDarkTheme -> androidx.compose.material3.darkColorScheme()
                    else -> androidx.compose.material3.lightColorScheme()
                },
            ) {
                key(sliderSteps) {
                    val sliderState = rememberSliderState(value = .50f, steps = sliderSteps)
                    val interactionSource = remember { MutableInteractionSource() }
                    val boltIcon = rememberVectorPainter(Icons.Filled.Bolt)
                    val musicIcon = rememberVectorPainter(Icons.Filled.MusicNote)
                    val musicOffIcon = rememberVectorPainter(Icons.Filled.MusicOff)
                    val showInsetIcon = insetIconStyle != 0
                    val officialInsetIcons = insetIconStyle == 2
                    val sliderValue = sliderState.value
                    CompositionLocalProvider(
                        LocalLayoutDirection provides
                            if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    ) {
                    Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        Button(onClick = { isRtl = !isRtl }) {
                            Text(if (isRtl) "Layout direction: RTL" else "Layout direction: LTR")
                        }
                        Text("${(sliderValue)}", style = MaterialTheme.typography.displaySmall)
                        TextField(
                            value = trackHeightText,
                            onValueChange = { trackHeightText = it.filter(Char::isDigit) },
                            label = { Text("Track height (dp)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                        )
                        TextField(
                            value = particleCountText,
                            onValueChange = { particleCountText = it.filter(Char::isDigit) },
                            label = { Text("Particle count (0-100)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                        )
                        TextField(
                            value = segmentCountText,
                            onValueChange = { segmentCountText = it.filter(Char::isDigit) },
                            label = { Text("Segments") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                        )
                        Box {
                            Button(onClick = { iconMenuExpanded = true }) {
                                Text(
                                    when (insetIconStyle) {
                                        1 -> "Inset icon: Lightning"
                                        2 -> "Inset icon: Official sample"
                                        else -> "Inset icon: Off"
                                    }
                                )
                            }
                            DropdownMenu(
                                expanded = iconMenuExpanded,
                                onDismissRequest = { iconMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Off") },
                                    onClick = {
                                        insetIconStyle = 0
                                        iconMenuExpanded = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Lightning") },
                                    onClick = {
                                        insetIconStyle = 1
                                        iconMenuExpanded = false
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Official sample") },
                                    onClick = {
                                        insetIconStyle = 2
                                        iconMenuExpanded = false
                                    }
                                )
                            }
                        }
                        Text("Expressive Intensity Slider", style = MaterialTheme.typography.titleMedium)
                        ExpressiveIntensitySlider(
                            sliderValue,
                            { sliderState.value = it },
                            steps = sliderSteps,
                            trackHeight = trackHeight.dp,
                            particleCount = particleCount,
                            insetIcon = if (showInsetIcon && !officialInsetIcons) boltIcon else if (officialInsetIcons) musicIcon else null,
                            insetEndIcon = if (officialInsetIcons) musicOffIcon else null,
                            isDarkTheme = isDarkTheme,
                        )
                        Text("Standard Slider", style = MaterialTheme.typography.titleMedium)
                        Slider(
            state = sliderState,
            onValueChange = { sliderState.value = it },
            interactionSource = interactionSource,
            onValueChangeFinished = {
                // launch some business logic update with the state you hold
                // viewModel.updateSelectedSliderValue(sliderPosition)
            },
            track = { state ->
                val colors = SliderDefaults.colors()
                val iconSize = 20.dp
                val iconPadding = 10.dp
                val thumbTrackGapSize = 6.dp
                SliderDefaults.Track(
                    sliderState = state,
                    modifier = Modifier
                        .height(trackHeight.dp)
                        .then(
                            if (showInsetIcon) {
                                Modifier.drawWithContent {
                                    drawContent()
                                    val iconSizePx = iconSize.toPx()
                                    val paddingPx = iconPadding.toPx()
                                    val gapPx = thumbTrackGapSize.toPx()
                                    val yOffset = size.height / 2f - iconSizePx / 2f
                                    val thumbWidthPx = 4.dp.toPx()
                                    val thumbCenter =
                                        thumbWidthPx / 2f +
                                            (size.width - thumbWidthPx) * state.coercedValueAsFraction
                                    val thumbLeft = thumbCenter - thumbWidthPx / 2f
                                    val thumbRight = thumbCenter + thumbWidthPx / 2f
                                    fun drawIcon(painter: androidx.compose.ui.graphics.painter.Painter, x: Float, color: androidx.compose.ui.graphics.Color) {
                                        translate(x, yOffset) {
                                            with(painter) {
                                                draw(
                                                    Size(iconSizePx, iconSizePx),
                                                    colorFilter = ColorFilter.tint(color)
                                                )
                                            }
                                        }
                                    }

                                    if (officialInsetIcons) {
                                        val activeEnd = thumbLeft - gapPx
                                        val inactiveStart = thumbRight + gapPx
                                        if (iconSizePx < activeEnd - paddingPx * 2f) {
                                            drawIcon(musicIcon, paddingPx, colors.activeTickColor)
                                            drawIcon(musicOffIcon, activeEnd - paddingPx - iconSizePx, colors.activeTickColor)
                                        }
                                        if (iconSizePx < size.width - inactiveStart - paddingPx * 2f) {
                                            drawIcon(musicIcon, inactiveStart + paddingPx, colors.inactiveTickColor)
                                            drawIcon(musicOffIcon, size.width - paddingPx - iconSizePx, colors.inactiveTickColor)
                                        }
                                    } else {
                                        val overlapsThumb =
                                            paddingPx + iconSizePx > thumbLeft - gapPx &&
                                                paddingPx <= thumbRight + gapPx
                                        val iconColor =
                                            if (overlapsThumb) colors.inactiveTickColor
                                            else colors.activeTickColor
                                        val desiredX =
                                            if (overlapsThumb) thumbRight + gapPx + paddingPx
                                            else paddingPx
                                        val x = desiredX.coerceAtMost(
                                            (size.width - iconSizePx - paddingPx).coerceAtLeast(paddingPx)
                                        )
                                        drawIcon(boltIcon, x, iconColor)
                                        }
                                }
                            } else {
                                Modifier
                            }
                        ),
                    trackCornerSize = 12.dp,
                    drawStopIndicator = null,
                    thumbTrackGapSize = thumbTrackGapSize,
                )
            },
                        )
                        Text("Hold-to-confirm button", style = MaterialTheme.typography.titleMedium)
                        TextField(
                            value = holdDurationText,
                            onValueChange = { holdDurationText = it.filter(Char::isDigit) },
                            label = { Text("Hold duration (ms)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            isError = holdDuration == null,
                            supportingText = {
                                if (holdDuration == null) Text("Enter a duration greater than 0 ms")
                            },
                        )
                        HoldConfirmButton(
                            onConfirm = { holdConfirmCount++ },
                            holdDurationMillis = holdDuration ?: 500L,
                            keyboardRequiresHold = keyboardRequiresHold,
                            enabled = holdConfirmEnabled && holdDuration != null,
                            modifier = Modifier.fillMaxWidth(),
                            contentDescription = "Hold to confirm action",
                            confirmActionLabel = "Confirm action",
                        ) {
                            Text("Hold to confirm")
                        }
                        Text("Confirmed: $holdConfirmCount times")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Keyboard requires long press", modifier = Modifier.weight(1f))
                            Switch(
                                checked = keyboardRequiresHold,
                                onCheckedChange = { keyboardRequiresHold = it },
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Enable hold-to-confirm", modifier = Modifier.weight(1f))
                            Switch(
                                checked = holdConfirmEnabled,
                                onCheckedChange = { holdConfirmEnabled = it },
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Use system dynamic color",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                if (!dynamicColorAvailable) {
                                    Text(
                                        "Available on Android 12 and later",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                            Switch(
                                checked = useSystemDynamicColor,
                                onCheckedChange = { useSystemDynamicColor = it },
                                enabled = dynamicColorAvailable,
                                modifier = Modifier.semantics {
                                    contentDescription = "Use system dynamic color"
                                },
                            )
                        }
                        ExpandableCard(
                            title = "Material You",
                            expanded = isColorPaletteExpanded,
                            onExpandedChange = { isColorPaletteExpanded = it },
                        ) {
                            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                                Text("System dynamic colors are available on Android 12 and later.")
                            } else if (systemPalette.isEmpty()) {
                                Text("No readable Material You color resources are available on this device.")
                            } else {
                                systemPalette.chunked(2).forEach { rowColors ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        rowColors.forEach { (name, color) ->
                                            val textColor =
                                                if (color.luminance() > 0.5f) Color.Black else Color.White
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(72.dp)
                                                    .background(color)
                                                    .padding(8.dp),
                                            ) {
                                                Text(
                                                    name,
                                                    modifier = Modifier.align(Alignment.TopStart),
                                                    color = textColor,
                                                )
                                                val colorValue = "#${
                                                    (color.toArgb() and 0xFFFFFF)
                                                        .toString(16)
                                                        .uppercase()
                                                        .padStart(6, '0')
                                                }"
                                                Text(
                                                    colorValue,
                                                    modifier = Modifier.align(Alignment.BottomEnd),
                                                    color = textColor,
                                                )
                                            }
                                        }
                                        if (rowColors.size == 1) {
                                            Box(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}
}
