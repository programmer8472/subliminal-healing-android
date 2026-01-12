package com.example.subliminalhealing.ui

import android.media.MediaPlayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.subliminalhealing.R
import android.util.Log
import java.util.Locale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalDensity

@Composable
fun MeditationMixerScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    // Resource discovery
    val rawFields = remember {
        try {
            val found = R.raw::class.java.fields.mapNotNull { f ->
                try {
                    val name = f.name
                    val id = f.getInt(null)
                    name to id
                } catch (e: Exception) {
                    Log.w("MixerScreen", "Error reading R.raw field: ${e.message}")
                    null
                }
            }
            found
        } catch (e: Exception) {
            Log.e("MixerScreen", "Failed to reflect R.raw: ${e.message}")
            emptyList<Pair<String, Int>>()
        }
    }

    fun pretty(name: String, prefix: String): String {
        return name.removePrefix(prefix).trimStart('_').replace('_', ' ').split(' ').joinToString(" ") { part ->
            part.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
        }
    }

    val affirmItems = rawFields.filter { it.first.startsWith("affirm_") }.map { (n, id) -> pretty(n, "affirm_") to id }
    val bgItems = rawFields.filter { it.first.startsWith("bg_") }.map { (n, id) -> pretty(n, "bg_") to id }

    // State (same as previous MixerScreen)
    val selectedAffirm = remember { mutableStateOf(if (affirmItems.isNotEmpty()) 0 else -1) }
    val selectedBg = remember { mutableStateOf(if (bgItems.isNotEmpty()) 0 else -1) }
    val volAffirm = remember { mutableStateOf(0.8f) }
    val volBg = remember { mutableStateOf(0.2f) }
    val playing = remember { mutableStateOf(false) }

    val startAff = remember { mutableStateOf(volAffirm.value) }
    val startBg = remember { mutableStateOf(volBg.value) }
    val endAff = remember { mutableStateOf(volAffirm.value) }
    val endBg = remember { mutableStateOf(volBg.value) }

    val fadeStartMinutes = remember { mutableStateOf(103f) }
    val fadeDurationMinutes = remember { mutableStateOf(65f) }
    val sessionHours = remember { mutableStateOf(8f) }

    val affirmPlayer = remember { mutableStateOf<MediaPlayer?>(null) }
    val bgPlayer = remember { mutableStateOf<MediaPlayer?>(null) }

    val elapsedMillis = remember { mutableStateOf(0L) }
    // Previewing state: "start" | "end" | null
    val previewing = remember { mutableStateOf<String?>(null) }

    fun stopPreview() {
        // only stop if we're in preview mode
        if (previewing.value != null) {
            affirmPlayer.value?.run { stop(); release() }
            bgPlayer.value?.run { stop(); release() }
            affirmPlayer.value = null
            bgPlayer.value = null
            previewing.value = null
        }
    }

    fun startPreview(mode: String) {
        if (playing.value) return // don't preview while session playing
        stopPreview()
        val affVol = if (mode == "start") startAff.value else endAff.value
        val bgVol = if (mode == "start") startBg.value else endBg.value
        if (selectedAffirm.value >= 0) {
            val id = affirmItems[selectedAffirm.value].second
            val mp = MediaPlayer.create(context, id)
            mp?.isLooping = true
            mp?.setVolume(affVol.coerceIn(0f, 1f), affVol.coerceIn(0f, 1f))
            affirmPlayer.value = mp
            mp?.start()
        }
        if (selectedBg.value >= 0) {
            val id = bgItems[selectedBg.value].second
            val mp = MediaPlayer.create(context, id)
            mp?.isLooping = true
            mp?.setVolume(bgVol.coerceIn(0f, 1f), bgVol.coerceIn(0f, 1f))
            bgPlayer.value = mp
            mp?.start()
        }
        previewing.value = mode
    }

    // Crossfade loop (time based)
    LaunchedEffect(key1 = playing.value) {
        if (playing.value) {
            // ensure players start at Start volumes
            affirmPlayer.value?.setVolume(startAff.value, startAff.value)
            bgPlayer.value?.setVolume(startBg.value, startBg.value)

            while (playing.value) {
                delay(1000)
                elapsedMillis.value += 1000L

                val totalMsF = (sessionHours.value * 3600_000f).coerceAtLeast(1f)
                val fsMsInput = (fadeStartMinutes.value * 60_000f).coerceAtLeast(0f)
                val fsMs = fsMsInput.coerceIn(0f, totalMsF)
                val feMsUnclamped = fsMs + (fadeDurationMinutes.value * 60_000f)
                val feMs = feMsUnclamped.coerceIn(fsMs, totalMsF)

                val elapsedF = elapsedMillis.value.toFloat()

                val currentAff: Float = when {
                    elapsedF <= fsMs -> startAff.value
                    elapsedF >= feMs -> endAff.value
                    else -> {
                        val denom = (feMs - fsMs).coerceAtLeast(1f)
                        val t = ((elapsedF - fsMs) / denom).coerceIn(0f, 1f)
                        startAff.value + (endAff.value - startAff.value) * t
                    }
                }

                val currentBg: Float = when {
                    elapsedF <= fsMs -> startBg.value
                    elapsedF >= feMs -> endBg.value
                    else -> {
                        val denom = (feMs - fsMs).coerceAtLeast(1f)
                        val t = ((elapsedF - fsMs) / denom).coerceIn(0f, 1f)
                        startBg.value + (endBg.value - startBg.value) * t
                    }
                }

                affirmPlayer.value?.setVolume(currentAff.coerceIn(0f, 1f), currentAff.coerceIn(0f, 1f))
                bgPlayer.value?.setVolume(currentBg.coerceIn(0f, 1f), currentBg.coerceIn(0f, 1f))

                val totalMs = totalMsF.toLong()
                if (elapsedMillis.value >= totalMs) {
                    affirmPlayer.value?.setVolume(endAff.value.coerceIn(0f, 1f), endAff.value.coerceIn(0f, 1f))
                    bgPlayer.value?.setVolume(endBg.value.coerceIn(0f, 1f), endBg.value.coerceIn(0f, 1f))
                    elapsedMillis.value = totalMs
                    playing.value = false
                }
            }
        }
    }

    Scaffold(
        bottomBar = {
            BottomActionButton(onReset = {
                // reset volumes and timings to defaults
                startAff.value = 0.8f
                startBg.value = 0.2f
                endAff.value = 0.0f
                endBg.value = 1.0f
                fadeStartMinutes.value = 103f
                fadeDurationMinutes.value = 65f
                sessionHours.value = 8f
            }, onBegin = {
                // start session similar to Play logic
                // stop any preview before beginning a session
                stopPreview()
                if (!playing.value) {
                    if (selectedAffirm.value >= 0) {
                        val id = affirmItems[selectedAffirm.value].second
                        val mp = MediaPlayer.create(context, id)
                        mp?.isLooping = true
                        mp?.setVolume(startAff.value, startAff.value)
                        affirmPlayer.value = mp
                        mp?.start()
                    }
                    if (selectedBg.value >= 0) {
                        val id = bgItems[selectedBg.value].second
                        val mp = MediaPlayer.create(context, id)
                        mp?.isLooping = true
                        mp?.setVolume(startBg.value, startBg.value)
                        bgPlayer.value = mp
                        mp?.start()
                    }
                    playing.value = true
                    elapsedMillis.value = 0L
                } else {
                    affirmPlayer.value?.pause()
                    bgPlayer.value?.pause()
                    playing.value = false
                }
            })
        },
        containerColor = Color(0xFF071029)
    ) { padding ->
        Column(
            modifier = modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 18.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column {
                    Text("Daily Mixer", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text("Create your focus flow", style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
                }
                // small overflow dot (visual only)
                Box(modifier = Modifier.size(36.dp).background(Color(0xFF0E1824), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                    Text("⋯", color = Color(0xFF94A3B8))
                }
            }

            // Affirmation card (compact)
            SoundControlCard(
                label = "AFFIRMATION",
                title = if (affirmItems.isNotEmpty()) affirmItems[selectedAffirm.value].first else "No affirmation",
                options = affirmItems,
                selectedIndex = selectedAffirm.value,
                onOptionSelected = { idx -> selectedAffirm.value = idx },
                icon = Icons.Default.Face,
                color = Color(0xFF3B82F6),
                value = volAffirm.value,
                onValueChange = { v -> volAffirm.value = v; affirmPlayer.value?.setVolume(v, v) }
            )

            // Background card
            SoundControlCard(
                label = "BACKGROUND",
                title = if (bgItems.isNotEmpty()) bgItems[selectedBg.value].first else "No background",
                options = bgItems,
                selectedIndex = selectedBg.value,
                onOptionSelected = { idx -> selectedBg.value = idx },
                icon = Icons.Default.Face,
                color = Color(0xFF10B981),
                value = volBg.value,
                onValueChange = { v -> volBg.value = v; bgPlayer.value?.setVolume(v, v) }
            )

            // Remove Set Start / End buttons (we'll display start/end labels below the timeline to match mock)

            // Save / Preview controls: small buttons so user can snapshot or preview start/end volumes
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = { startAff.value = volAffirm.value; startBg.value = volBg.value }) { Text("Save Start", color = Color(0xFF94A3B8)) }
                TextButton(onClick = { if (previewing.value == "start") stopPreview() else startPreview("start") }) { Text(if (previewing.value == "start") "Stop Preview" else "Start Preview", color = Color(0xFF94A3B8)) }
                Spacer(modifier = Modifier.size(6.dp))
                TextButton(onClick = { endAff.value = volAffirm.value; endBg.value = volBg.value }) { Text("Save End", color = Color(0xFF94A3B8)) }
                TextButton(onClick = { if (previewing.value == "end") stopPreview() else startPreview("end") }) { Text(if (previewing.value == "end") "Stop Preview" else "Start Preview", color = Color(0xFF94A3B8)) }
            }

            FlowGraphCard(
                startAff = startAff.value,
                endAff = endAff.value,
                startBg = startBg.value,
                endBg = endBg.value,
                fadeStartMin = fadeStartMinutes.value,
                fadeLengthMin = fadeDurationMinutes.value,
                sessionHours = sessionHours.value,
                progress = (elapsedMillis.value.toFloat() / (sessionHours.value * 3600_000f)).coerceIn(0f, 1f),
                onFadeStartMinChange = { nv -> fadeStartMinutes.value = nv },
                onFadeLengthMinChange = { nl -> fadeDurationMinutes.value = nl }
            )

            // Pill stat cards (compact)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                PillStat(title = "FADE START", value = "${fadeStartMinutes.value.toInt()} min", modifier = Modifier.weight(1f))
                PillStat(title = "FADE LENGTH", value = "${fadeDurationMinutes.value.toInt()} min", modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun SoundControlCard(
    label: String,
    title: String,
    icon: ImageVector,
    color: Color,
    value: Float,
    onValueChange: (Float) -> Unit,
    // optional dropdown options: pair(displayName, resourceId)
    options: List<Pair<String, Int>>? = null,
    selectedIndex: Int = -1,
    onOptionSelected: ((Int) -> Unit)? = null
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1A26)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(color.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = color)
                }
                Spacer(Modifier.size(12.dp))
                Column {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFF94A3B8))
                    // If options provided, show a simple dropdown selector for the title
                    if (options != null && onOptionSelected != null && options.isNotEmpty()) {
                        var expanded by remember { mutableStateOf(false) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (selectedIndex in options.indices) options[selectedIndex].first else title,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                modifier = Modifier.clickable { expanded = true }
                            )
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Open",
                                tint = Color(0xFF94A3B8)
                            )
                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                options.forEachIndexed { idx, pair ->
                                    DropdownMenuItem(text = { Text(pair.first) }, onClick = {
                                        onOptionSelected(idx)
                                        expanded = false
                                    })
                                }
                            }
                        }
                    } else {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White)
                    }
                }
            }
            Spacer(Modifier.size(10.dp))
            // Slim slider
            Slider(
                value = value,
                onValueChange = onValueChange,
                colors = SliderDefaults.colors(thumbColor = color, activeTrackColor = color, inactiveTrackColor = Color(0xFF102230)),
                modifier = Modifier.fillMaxWidth().height(20.dp)
            )
        }
    }
}

@Composable
fun FlowGraphCard(
    startAff: Float,
    endAff: Float,
    startBg: Float,
    endBg: Float,
    fadeStartMin: Float,
    fadeLengthMin: Float,
    sessionHours: Float,
    progress: Float,
    onFadeStartMinChange: (Float) -> Unit = {},
    onFadeLengthMinChange: (Float) -> Unit = {}
) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF0B1726)), shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Session Flow", color = Color.White, style = MaterialTheme.typography.titleMedium)
                Text("${sessionHours.toInt()} HR TOTAL", color = Color(0xFF94A3B8), style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.size(8.dp))
            // timeline drawing
            TimelineView(
                modifier = Modifier.fillMaxWidth().height(140.dp),
                startAff = startAff,
                endAff = endAff,
                startBg = startBg,
                endBg = endBg,
                fadeStartMin = fadeStartMin,
                fadeLengthMin = fadeLengthMin,
                sessionHours = sessionHours,
                progress = progress,
                onFadeStartMinChange = onFadeStartMinChange,
                onFadeLengthMinChange = onFadeLengthMinChange
            )
            Spacer(Modifier.size(8.dp))
            // Start / Fade / End labels as in mock (visual only)
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column(horizontalAlignment = Alignment.Start) {
                    Text("START", color = Color(0xFF94A3B8))
                    Text("HIGH\nFOCUS", color = Color(0xFF3B82F6), style = MaterialTheme.typography.titleSmall)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("FADE BEGINS", color = Color(0xFF94A3B8))
                    Text("${fadeStartMin.toInt()}M", color = Color.White)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("END", color = Color(0xFF94A3B8))
                    Text("DEEP\nSLEEP", color = Color(0xFF10B981), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
fun PillStat(title: String, value: String, modifier: Modifier = Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF0B1726)), shape = RoundedCornerShape(12.dp), modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp), horizontalAlignment = Alignment.Start) {
            Text(title, color = Color(0xFF94A3B8), style = MaterialTheme.typography.labelSmall)
            Text(value, color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun BottomActionButton(onReset: () -> Unit, onBegin: () -> Unit) {
    BottomAppBar(containerColor = Color(0xFF071029)) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onReset) { Text("Reset", color = Color(0xFF94A3B8)) }
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Button(onClick = onBegin, modifier = Modifier.height(56.dp).padding(horizontal = 8.dp), colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color.White)) {
                    Text("Begin Session", color = Color.Black)
                }
            }
            Spacer(modifier = Modifier.size(8.dp))
        }
    }
}

@Composable
fun TimelineView(
    modifier: Modifier = Modifier,
    startAff: Float,
    endAff: Float,
    startBg: Float,
    endBg: Float,
    fadeStartMin: Float,
    fadeLengthMin: Float,
    sessionHours: Float,
    progress: Float,
    onFadeStartMinChange: (Float) -> Unit = {},
    onFadeLengthMinChange: (Float) -> Unit = {}
) {
    // We'll measure the composable size and use a pointerInput on the box to handle drag gestures
    var sizePx = remember { mutableStateOf(IntSize(0, 0)) }
    val totalMinutes = (sessionHours * 60f).coerceAtLeast(0.01f)

    Box(modifier = modifier
        .onSizeChanged { sizePx.value = it }
        .pointerInput(fadeStartMin, fadeLengthMin, sessionHours) {
            detectDragGestures(
                onDragStart = { offset ->
                    // no-op; we'll handle in onDrag
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    val w = sizePx.value.width.toFloat().coerceAtLeast(1f)
                    val x = (change.position.x + dragAmount.x).coerceIn(0f, w)
                    val fs = fadeStartMin
                    val fe = fadeStartMin + fadeLengthMin
                    // compute positions
                    val fsX = (fs / totalMinutes) * w
                    val feX = (fe / totalMinutes) * w
                    val distToStart = kotlin.math.abs(x - fsX)
                    val distToEnd = kotlin.math.abs(x - feX)
                    val which = if (distToStart < distToEnd) "start" else "end"
                    val newMin = (x / w) * totalMinutes
                    if (which == "start") {
                        // clamp so start <= end
                        val clampedStart = newMin.coerceIn(0f, (fadeStartMin + fadeLengthMin))
                        val newLength = (fadeStartMin + fadeLengthMin) - clampedStart
                        onFadeStartMinChange(clampedStart)
                        onFadeLengthMinChange(newLength)
                    } else {
                        // end handle
                        val clampedEnd = newMin.coerceIn(fadeStartMin, totalMinutes)
                        val newLength = clampedEnd - fadeStartMin
                        onFadeLengthMinChange(newLength)
                    }
                }
            )
        }
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(with(LocalDensity.current) { (sizePx.value.height).toDp() }).padding(6.dp)) {
            val w = size.width
            val h = size.height
            val totalMs = (sessionHours * 3600_000f).coerceAtLeast(1f)
            val fsMs = (fadeStartMin * 60_000f).coerceAtLeast(0f)
            val feMs = fsMs + (fadeLengthMin * 60_000f)
            val fsX = (fsMs / totalMs) * w
            val feX = (feMs / totalMs).coerceAtMost(w)

            fun affAt(x: Float): Float {
                return when {
                    x <= fsX -> startAff
                    x >= feX -> endAff
                    else -> {
                        val t = ((x - fsX) / (feX - fsX)).coerceIn(0f, 1f)
                        startAff + (endAff - startAff) * t
                    }
                }
            }
            fun bgAt(x: Float): Float {
                return when {
                    x <= fsX -> startBg
                    x >= feX -> endBg
                    else -> {
                        val t = ((x - fsX) / (feX - fsX)).coerceIn(0f, 1f)
                        startBg + (endBg - startBg) * t
                    }
                }
            }

            // baseline subtle
            drawLine(Color(0xFF0F2633), Offset(0f, h / 2f), Offset(w, h / 2f), strokeWidth = 2f)

            val steps = 120
            var prevAff = Offset(0f, h * (1f - affAt(0f)))
            var prevBg = Offset(0f, h * (1f - bgAt(0f)))
            for (i in 1..steps) {
                val x = (i.toFloat() / steps) * w
                val aY = h * (1f - affAt(x))
                val bY = h * (1f - bgAt(x))
                val curAff = Offset(x, aY)
                val curBg = Offset(x, bY)
                // affirmation in blue, background in green
                drawLine(Color(0xFF3B82F6), prevAff, curAff, strokeWidth = 4f, cap = StrokeCap.Round)
                drawLine(Color(0xFF10B981), prevBg, curBg, strokeWidth = 4f, cap = StrokeCap.Round)
                prevAff = curAff
                prevBg = curBg
            }

            // draw draggable handles
            val handleRadius = 8f
            drawCircle(Color(0xFF3B82F6), radius = handleRadius, center = Offset(fsX, h / 2f))
            drawCircle(Color(0xFF10B981), radius = handleRadius, center = Offset(feX, h / 2f))

            val cx = (progress.coerceIn(0f, 1f)) * w
            drawLine(Color(0xFF94A3B8), Offset(cx, 0f), Offset(cx, h), strokeWidth = 2f)
        }
    }
}

@Preview(showBackground = true)
@Composable
fun MixerPreview() {
    MeditationMixerScreen()
}
