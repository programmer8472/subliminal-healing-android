package com.example.subliminalhealing.ui

import android.util.Log
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.subliminalhealing.R
import java.util.Locale
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun CrossfadeVisualizerScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val screenHeightDp = configuration.screenHeightDp

    // compute dynamic sizes
    val canvasHeight = (screenHeightDp * 0.25f).coerceAtLeast(160f).dp

    // Resource discovery (same approach as MixerScreen)
    val rawFields = remember {
        try {
            val found = R.raw::class.java.fields.mapNotNull { f ->
                try {
                    val name = f.name
                    val id = f.getInt(null)
                    name to id
                } catch (e: Exception) {
                    Log.w("CrossfadeVisualizer", "Error reading R.raw field: ${e.message}")
                    null
                }
            }
            found
        } catch (e: Exception) {
            Log.e("CrossfadeVisualizer", "Failed to reflect R.raw: ${e.message}")
            emptyList<Pair<String, Int>>()
        }
    }

    fun pretty(name: String, prefix: String): String {
        return name.removePrefix(prefix).trimStart('_').replace('_', ' ').split(' ').joinToString(" ") { part ->
            part.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
        }
    }

    val treatItems = rawFields.filter { it.first.startsWith("affirm_") }.map { (n, id) -> pretty(n, "affirm_") to id }
    val bgItems = rawFields.filter { it.first.startsWith("bg_") }.map { (n, id) -> pretty(n, "bg_") to id }

    var selectedTreat by remember { mutableStateOf(if (treatItems.isNotEmpty()) 0 else -1) }
    var selectedBg by remember { mutableStateOf(if (bgItems.isNotEmpty()) 0 else -1) }

    // discrete fade duration options (seconds)
    val fadeOptions = listOf(3, 5, 10, 15, 30, 60)
    var fadeIndex by remember { mutableStateOf(1) } // default -> 5s
    var startTreatment by remember { mutableStateOf(80f) } // 0..100
    var startBackground by remember { mutableStateOf(20f) } // 0..100
    var endTreatment by remember { mutableStateOf(20f) } // 0..100
    var endBackground by remember { mutableStateOf(80f) } // 0..100
    var fadeAfter by remember { mutableStateOf(10f) } // seconds when fade begins
    var running by remember { mutableStateOf(false) }

    // SessionManager for playing audio
    val sessionManager = remember { SessionManager(context) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // top row: dropdowns for Treatment and Background - evenly spaced and larger
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Treatment", color = Color(0xFF00C853), style = MaterialTheme.typography.titleLarge)
                if (treatItems.isNotEmpty()) {
                    var expanded by remember { mutableStateOf(false) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = treatItems.getOrNull(selectedTreat)?.first ?: "Select",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { expanded = true }
                        )
                        Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = "Open", tint = Color(0xFF94A3B8))
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            treatItems.forEachIndexed { idx, pair ->
                                DropdownMenuItem(text = { Text(pair.first) }, onClick = {
                                    selectedTreat = idx
                                    expanded = false
                                })
                            }
                        }
                    }
                } else {
                    Text("No treatments", color = Color.Gray)
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text("Background", color = Color(0xFF2196F3), style = MaterialTheme.typography.titleLarge)
                if (bgItems.isNotEmpty()) {
                    var expandedBg by remember { mutableStateOf(false) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = bgItems.getOrNull(selectedBg)?.first ?: "Select",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { expandedBg = true }
                        )
                        Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = "Open", tint = Color(0xFF94A3B8))
                        DropdownMenu(expanded = expandedBg, onDismissRequest = { expandedBg = false }) {
                            bgItems.forEachIndexed { idx, pair ->
                                DropdownMenuItem(text = { Text(pair.first) }, onClick = {
                                    selectedBg = idx
                                    expandedBg = false
                                })
                            }
                        }
                    }
                } else {
                    Text("No backgrounds", color = Color.Gray)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Graph area - fixed height based on screen size (~1/4)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(canvasHeight)
                .background(Color(0xFF0A0A0A), RoundedCornerShape(8.dp))
                .padding(12.dp)
        ) {
            CrossfadeCanvas(
                modifier = Modifier.fillMaxSize(),
                startTreatment = startTreatment / 100f,
                startBackground = startBackground / 100f,
                endTreatment = endTreatment / 100f,
                endBackground = endBackground / 100f,
                fadeAfter = fadeAfter,
                fadeDuration = fadeOptions[fadeIndex].toFloat()
            )
        }

        Spacer(Modifier.height(12.dp))

        // Fade Duration slider (discrete)
        Text("Fade Duration: ${fadeOptions[fadeIndex]} min")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Slider(
                value = fadeIndex.toFloat(),
                valueRange = 0f..(fadeOptions.size - 1).toFloat(),
                onValueChange = { fadeIndex = it.roundToInt().coerceIn(0, fadeOptions.size - 1) },
                modifier = Modifier.fillMaxWidth(),
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White
                )
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            fadeOptions.forEachIndexed { idx, v ->
                Text(text = v.toString(), color = if (idx == fadeIndex) Color.White else Color.Gray)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Labels row (compact, fixed height)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
        ) {
            Text("Start Volume", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Text("Fade After", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Text("End Volume", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        }

        Spacer(modifier = Modifier.height(4.dp))

        // --- SLIDER AREA: fill all remaining space ---
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
        ) {
            VerticalVolumeControl(
                leftValue = startTreatment,
                rightValue = startBackground,
                onLeftChange = { startTreatment = it },
                onRightChange = { startBackground = it },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            VerticalFadeAfterControl(
                value = fadeAfter,
                onChange = { fadeAfter = it },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            VerticalVolumeControl(
                leftValue = endTreatment,
                rightValue = endBackground,
                onLeftChange = { endTreatment = it },
                onRightChange = { endBackground = it },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
        // --- END SLIDER AREA ---

        Spacer(modifier = Modifier.height(8.dp))

        // Animated Start/Stop button: animate color and scale when running
        val targetColor = if (running) Color(0xFF10B981) else Color(0xFFEF4444)
        val animatedColor by animateColorAsState(targetColor, animationSpec = tween(durationMillis = 450))
        val pulseState: State<Float> = if (running) {
            val it = rememberInfiniteTransition()
            it.animateFloat(
                initialValue = 1f,
                targetValue = 1.04f,
                animationSpec = infiniteRepeatable(animation = tween(800, easing = FastOutSlowInEasing), repeatMode = RepeatMode.Reverse)
            )
        } else {
            remember { mutableStateOf(1f) }
        }
        val pulse by pulseState

        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = {
                // reset to defaults
                fadeIndex = 1
                startTreatment = 80f
                startBackground = 20f
                endTreatment = 20f
                endBackground = 80f
                fadeAfter = 10f
            }, modifier = Modifier.weight(1f).height(88.dp)) {
                Text("Reset", style = MaterialTheme.typography.titleLarge)
            }
            Button(
                onClick = {
                    if (!running) {
                        // build SessionConfig from controls
                        val cfg = SessionConfig(
                            initialAffVolume = startTreatment / 100f,
                            initialBgVolume = startBackground / 100f,
                            endAffVolume = endTreatment / 100f,
                            endBgVolume = endBackground / 100f,
                            startAfterRepetitions = 0,
                            crossfadeDurationMillis = (fadeOptions[fadeIndex] * 1000L),
                            sessionDurationMillis = Long.MAX_VALUE / 4 // effectively run until stop
                        )
                        val affId = treatItems.getOrNull(selectedTreat)?.second
                        val bgId = bgItems.getOrNull(selectedBg)?.second
                        sessionManager.startSession(cfg, affId, bgId)
                    } else {
                        sessionManager.stopSession()
                    }
                    running = !running
                },
                modifier = Modifier
                    .weight(1f)
                    .height(88.dp)
                    .graphicsLayer { scaleX = pulse; scaleY = pulse },
                colors = ButtonDefaults.buttonColors(containerColor = animatedColor)
            ) {
                Text(if (!running) "Start" else "Stop", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun VerticalVolumeControl(
    leftValue: Float,
    rightValue: Float,
    onLeftChange: (Float) -> Unit,
    onRightChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            RotatedSlider(
                value = leftValue,
                onValueChange = onLeftChange,
                color = Color(0xFF00C853),
                valueRange = 0f..100f,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                trackWidth = 64.dp
            )
            Text("T ${leftValue.roundToInt()}", style = MaterialTheme.typography.labelSmall)
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            RotatedSlider(
                value = rightValue,
                onValueChange = onRightChange,
                color = Color(0xFF2196F3),
                valueRange = 0f..100f,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                trackWidth = 64.dp
            )
            Text("B ${rightValue.roundToInt()}", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun VerticalFadeAfterControl(
    value: Float,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        RotatedSlider(
            value = value,
            onValueChange = onChange,
            color = Color.White,
            valueRange = 0f..60f,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            trackWidth = 64.dp
        )
        Text("${value.roundToInt()}m", style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun RotatedSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    color: Color,
    valueRange: ClosedFloatingPointRange<Float> = 0f..100f,
    modifier: Modifier = Modifier,
    trackWidth: androidx.compose.ui.unit.Dp = 48.dp
) {
    val totalSteps = (valueRange.endInclusive.toInt() - valueRange.start.toInt()).coerceAtLeast(1)
    val steps = (totalSteps - 1).coerceAtLeast(0)

    // The key is BoxWithConstraints to measure vertical space
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val sliderWidth = this.maxHeight // Map parent HEIGHT to slider WIDTH
        val sliderHeight = trackWidth // Use trackWidth for the slider's visual thickness

        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = Modifier
                .width(sliderWidth) // Force width to fill vertical space
                .height(sliderHeight)
                .graphicsLayer {
                    rotationZ = 270f
                    transformOrigin = TransformOrigin.Center
                },
            colors = SliderDefaults.colors(
                thumbColor = color,
                activeTrackColor = color,
                inactiveTrackColor = Color(0xFF102230)
            )
        )
    }
}

@Composable
private fun CrossfadeCanvas(
    modifier: Modifier = Modifier,
    startTreatment: Float,
    startBackground: Float,
    endTreatment: Float,
    endBackground: Float,
    fadeAfter: Float,
    fadeDuration: Float
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val paddingX = 12f
        val left = paddingX
        val right = w - paddingX
        val plotWidth = right - left

        // timeline for drawing: visualize a 0..120s span for clarity
        val totalTime = 120f
        val fadeStart = (fadeAfter / totalTime) * plotWidth + left
        val fadeEnd = ((fadeAfter + fadeDuration) / totalTime).coerceAtMost(1f) * plotWidth + left
        val tCenter = (fadeStart + fadeEnd) / 2f
        val transitionWidth = max(8f, fadeEnd - fadeStart)

        // exaggeration factors for visual clarity
        val exaggeration = (60f / fadeDuration).coerceIn(0.7f, 3.5f)
        val strokeBase = 4f * exaggeration

        // axes grid (subtle)
        val gridPaintColor = Color(0xFF1E1E1E)
        val rows = 4
        for (i in 0..rows) {
            val y = i * (h / rows)
            drawLine(gridPaintColor, Offset(left, y), Offset(right, y), alpha = 0.6f)
        }

        fun amplitudeAtX(x: Float, startAmp: Float, endAmp: Float): Float {
            val normalized = ((x - tCenter) / max(1f, transitionWidth))
            val steep = 3.0f * exaggeration
            val s = (1.0f / (1.0 + exp((-normalized * steep).toDouble()))).toFloat()
            return (startAmp + (endAmp - startAmp) * s).coerceIn(0f, 1f)
        }

        val pathT = Path()
        val pathB = Path()
        val steps = 180
        for (i in 0..steps) {
            val px = left + (i / steps.toFloat()) * plotWidth
            val ampT = amplitudeAtX(px, startTreatment, endTreatment)
            val ampB = amplitudeAtX(px, startBackground, endBackground)
            val yT = h - (ampT * h * 0.9f)
            val yB = h - (ampB * h * 0.9f)
            if (i == 0) {
                pathT.moveTo(px, yT)
                pathB.moveTo(px, yB)
            } else {
                pathT.lineTo(px, yT)
                pathB.lineTo(px, yB)
            }
        }

        drawPath(path = pathT, color = Color(0xFF00C853).copy(alpha = 0.06f))
        drawPath(path = pathB, color = Color(0xFF2196F3).copy(alpha = 0.06f))

        drawPath(path = pathT, color = Color(0xFF00C853), style = Stroke(width = strokeBase, cap = StrokeCap.Round))
        drawPath(path = pathB, color = Color(0xFF2196F3), style = Stroke(width = strokeBase, cap = StrokeCap.Round))

        val highlightHalf = transitionWidth * 0.9f
        val highlightLeft = (tCenter - highlightHalf).coerceAtLeast(left)
        val highlightRight = (tCenter + highlightHalf).coerceAtMost(right)

        val highlightPathT = Path()
        val highlightPathB = Path()
        var firstT = true
        var firstB = true
        for (i in 0..steps) {
            val px = left + (i / steps.toFloat()) * plotWidth
            if (px in highlightLeft..highlightRight) {
                val ampT = amplitudeAtX(px, startTreatment, endTreatment)
                val ampB = amplitudeAtX(px, startBackground, endBackground)
                val yT = h - (ampT * h * 0.9f)
                val yB = h - (ampB * h * 0.9f)
                if (firstT) {
                    highlightPathT.moveTo(px, yT); firstT = false
                } else highlightPathT.lineTo(px, yT)
                if (firstB) {
                    highlightPathB.moveTo(px, yB); firstB = false
                } else highlightPathB.lineTo(px, yB)
            }
        }
        if (!firstT) {
            drawPath(highlightPathT, color = Color(0xFF00C853), style = Stroke(width = strokeBase * 2.2f, cap = StrokeCap.Round), alpha = 0.95f)
        }
        if (!firstB) {
            drawPath(highlightPathB, color = Color(0xFF2196F3), style = Stroke(width = strokeBase * 2.2f, cap = StrokeCap.Round), alpha = 0.95f)
        }

        drawLine(Color.White.copy(alpha = 0.12f), Offset(fadeStart, 0f), Offset(fadeStart, h), strokeWidth = 1.2f)
        drawLine(Color.White.copy(alpha = 0.12f), Offset(fadeEnd.coerceAtMost(right), 0f), Offset(fadeEnd.coerceAtMost(right), h), strokeWidth = 1.2f)
    }
}

@Preview(showBackground = true)
@Composable
fun CrossfadeVisualizerPreview() {
    Surface(color = Color(0xFF070707)) {
        CrossfadeVisualizerScreen()
    }
}