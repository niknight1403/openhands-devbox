package dev.openhands.devbox.ui

import android.animation.ValueAnimator
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Night = Color(0xFF090F21)
private val Ion = Color(0xFF55E6FF)
private val Violet = Color(0xFFA491FF)
private val Jade = Color(0xFF55D6A4)

private data class Ring(val radius: Float, val tilt: Float, val twist: Float, val color: Color, val speed: Float)
private val Rings = listOf(
    Ring(.34f, .52f, -.15f, Ion, 1f),
    Ring(.37f, 1.12f, .66f, Violet, -.72f),
    Ring(.30f, .87f, -.81f, Jade, .52f),
)

private data class OrbitalPoint(val point: Offset, val depth: Float)

private fun project(ring: Ring, theta: Float, scale: Float, center: Offset): OrbitalPoint {
    val dx = ring.radius * cos(theta)
    val wave = ring.radius * sin(theta)
    val dy = wave * cos(ring.tilt)
    val dz = wave * sin(ring.tilt)
    val perspective = 1f / (1f - dz * .64f)
    val x = dx * cos(ring.twist) - dy * sin(ring.twist)
    val y = dx * sin(ring.twist) + dy * cos(ring.twist)
    return OrbitalPoint(center + Offset(x, y) * (scale * perspective), dz)
}

/** A symbolic orbital schematic, not telemetry; live state is only shown by the caption. */
@Composable
internal fun DotOrbit(
    headline: String,
    liveLabel: String,
    legend: String,
    modifier: Modifier = Modifier,
) {
    var paused by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var systemAllowsMotion by remember { mutableStateOf(ValueAnimator.areAnimatorsEnabled()) }
    DisposableEffect(context) {
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                systemAllowsMotion = ValueAnimator.areAnimatorsEnabled() && runCatching {
                    Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
                }.getOrDefault(false)
            }
        }
        runCatching {
            resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
            observer.onChange(false)
        }
        onDispose { runCatching { resolver.unregisterContentObserver(observer) } }
    }
    var phase by remember { mutableFloatStateOf(.1f) }
    LaunchedEffect(owner, paused, systemAllowsMotion) {
        if (!paused && systemAllowsMotion) owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var previous = 0L
            while (true) withFrameNanos { now ->
                if (previous != 0L) {
                    val advance = (now - previous).coerceIn(0L, 50_000_000L) / 1_000_000_000f
                    phase = (phase + advance * .55f) % (2 * PI * 100).toFloat()
                }
                previous = now
            }
        }
    }

    Card(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(headline, style = MaterialTheme.typography.titleLarge)
            Text(liveLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary)
            Canvas(Modifier.fillMaxWidth().height(166.dp)) {
                val angle = phase // State is read in draw; no whole-screen recomposition per frame.
                val center = this.center
                val scale = minOf(size.width, size.height) * 1.15f
                drawRect(Brush.radialGradient(listOf(Color(0xFF20254A), Night), center, size.width * .61f))
                for (i in 0 until 36) {
                    val x = ((i * 43 + 11) % 97) / 97f * size.width
                    val y = ((i * 29 + 7) % 79) / 79f * size.height
                    drawCircle(Ion.copy(alpha = if (i % 7 == 0) .35f else .14f), if (i % 7 == 0) 1.7.dp.toPx() else .8.dp.toPx(), Offset(x, y))
                }
                val tau = (2 * PI).toFloat()
                Rings.forEach { ring ->
                    val path = Path()
                    for (i in 0..64) {
                        val point = project(ring, tau * i / 64f, scale, center).point
                        if (i == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
                    }
                    drawPath(path, ring.color.copy(alpha = .14f), style = Stroke(width = 3.5.dp.toPx()))
                    drawPath(path, ring.color.copy(alpha = .52f), style = Stroke(width = 1.dp.toPx()))
                }
                val nodes = Rings.mapIndexed { i, ring ->
                    ring to project(ring, angle * ring.speed + i * tau / 3, scale, center)
                }.sortedBy { it.second.depth }
                fun node(ring: Ring, p: OrbitalPoint) {
                    val radius = 4.5.dp.toPx() * (1f + p.depth)
                    val glow = Brush.radialGradient(listOf(ring.color.copy(alpha = .65f), ring.color.copy(alpha = 0f)), p.point, radius * 2.7f)
                    drawCircle(glow, radius * 2.7f, p.point)
                    drawCircle(ring.color, radius, p.point)
                    drawCircle(Color.White.copy(alpha = .9f), radius * .28f, p.point - Offset(radius * .22f, radius * .25f))
                }
                nodes.filter { it.second.depth < 0f }.forEach { (ring, p) -> node(ring, p) }
                val core = scale * .16f
                drawCircle(Brush.radialGradient(listOf(Ion.copy(alpha = .44f), Ion.copy(alpha = 0f)), center, core * 1.8f), core * 1.8f, center)
                drawCircle(Brush.radialGradient(listOf(Color(0xFFD8FBFF), Ion, Color(0xFF5458D0), Color(0xFF25284D)),
                    center - Offset(core * .32f, core * .37f), core * 1.4f), core, center)
                drawCircle(Ion.copy(alpha = .63f), core, center, style = Stroke(width = 1.3.dp.toPx()))
                nodes.filter { it.second.depth >= 0f }.forEach { (ring, p) -> node(ring, p) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(legend, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (systemAllowsMotion) TextButton(onClick = { paused = !paused }) {
                    Text(if (paused) "Bewegen" else "Pausieren")
                } else Text("Statisch", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
