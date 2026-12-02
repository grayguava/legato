package com.grayguava.legato.ui.moods

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * The artwork on a mood tile: one flat colour and one pale outline emblem,
 * drawn rather than fetched, so the row paints at once and survives offline.
 *
 * Adapted from BitChord's `TopPicksShelf.kt` (`MoodStyle`, `MoodArt`,
 * `drawEmblem`), GPL-3.0 — see THIRD_PARTY_NOTICES.md. The emblem shapes are
 * Apple Music's designs as BitChord redrew them; every shape lives in the
 * branches below so swapping one is a change in this file alone.
 */
internal enum class MoodArt {
    /** Energize. */
    BOLT,
    /** Chill. */
    STONES,
    /** Sad. */
    SPIRAL,
    /** Feel good. */
    STAR,
    /** Focus. */
    RINGS,
    /** Romance. */
    HEART,
    /** Workout. */
    PULSE,
    /** Gaming. */
    SQUARES,
    /** Party. */
    CONFETTI,
    /** Sleep. */
    EYE,
    /** Commute. */
    ROAD,
}

internal class MoodStyle(val background: Color, val stroke: Color, val periodMs: Int)

internal fun MoodArt.style(): MoodStyle = when (this) {
    MoodArt.BOLT -> MoodStyle(Color(0xFF1EBD38), Color(0xFFE2F6A2), 3_000)
    MoodArt.STONES -> MoodStyle(Color(0xFF31AFF3), Color(0xFFB4E9FF), 5_600)
    MoodArt.SPIRAL -> MoodStyle(Color(0xFF253AB2), Color(0xFF6CC4FF), 3_700)
    MoodArt.STAR -> MoodStyle(Color(0xFFF2A900), Color(0xFFFFE8A0), 4_000)
    MoodArt.RINGS -> MoodStyle(Color(0xFFF28400), Color(0xFFFFD6A4), 3_600)
    MoodArt.HEART -> MoodStyle(Color(0xFFF34CA0), Color(0xFFFFB8DC), 1_700)
    MoodArt.PULSE -> MoodStyle(Color(0xFF8DB014), Color(0xFFEFFFA8), 2_000)
    MoodArt.SQUARES -> MoodStyle(Color(0xFF239A2A), Color(0xFFB8FFB0), 6_000)
    MoodArt.CONFETTI -> MoodStyle(Color(0xFFC2287A), Color(0xFFFFC0E0), 3_000)
    MoodArt.EYE -> MoodStyle(Color(0xFF26266E), Color(0xFFC2C6FF), 4_500)
    MoodArt.ROAD -> MoodStyle(Color(0xFF17855F), Color(0xFFA8EFD0), 2_400)
}

/**
 * Where in its loop an emblem is drawn when it holds still: its start, where
 * nearly every one is whole, but for the pulse, which is only part-way drawn
 * there.
 */
internal fun MoodArt.stillPhase(): Float = if (this == MoodArt.PULSE) 0.55f else 0f

/** The emblem's square, in card pixels; [x] and [y] take shares of its side. */
internal class MoodFrame(val left: Float, val top: Float, val side: Float) {
    fun x(f: Float) = left + side * f
    fun y(f: Float) = top + side * f
    fun at(x: Float, y: Float) = Offset(x(x), y(y))
    val center get() = Offset(x(0.5f), y(0.5f))
}

private val TAU = 2f * PI.toFloat()

/**
 * One tile's drawing state, kept across frames: the fixed outline is built
 * once per tile size instead of on every frame (the spiral alone is 320
 * points and a path measure), along with the stroke. [scratch] is for the
 * parts that genuinely change frame to frame.
 */
internal class EmblemCache {
    private var builtFor = Size.Unspecified
    private val outline = Path()
    val scratch = Path()
    val segment = Path()
    val measure = PathMeasure()
    var length = 0f
        private set
    private var strokeWidth = -1f
    private var strokeStyle = Stroke()

    /** The mood's fixed outline at [size], built by [build] the first time. */
    fun outline(size: Size, measured: Boolean = false, build: (Path) -> Unit): Path {
        if (size != builtFor) {
            outline.reset()
            build(outline)
            if (measured) {
                measure.setPath(outline, false)
                length = measure.length
            }
            builtFor = size
        }
        return outline
    }

    fun stroke(width: Float): Stroke {
        if (width != strokeWidth) {
            strokeWidth = width
            strokeStyle = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)
        }
        return strokeStyle
    }
}

internal fun DrawScope.drawMoodEmblem(
    art: MoodArt,
    f: MoodFrame,
    phase: Float,
    color: Color,
    stroke: Stroke,
    cache: EmblemCache,
) {
    val side = f.side
    val path = cache.scratch
    val segment = cache.segment
    when (art) {
        MoodArt.BOLT -> {
            val boltPath = cache.outline(size) { bolt(it, f) }
            // Every loop the bolt flickers: an echo jumps out to either side
            // of it and fades, like a strobe.
            val t = (phase - 0.28f) / 0.26f
            val flash = if (t in 0f..1f) sin(PI.toFloat() * t) else 0f
            if (flash > 0f) {
                translate(left = side * 0.07f * flash) { drawPath(boltPath, color.copy(alpha = 0.55f * flash), style = stroke) }
                translate(left = -side * 0.05f * flash) { drawPath(boltPath, color.copy(alpha = 0.35f * flash), style = stroke) }
            }
            drawPath(boltPath, color, style = stroke)
        }
        MoodArt.STONES -> {
            // Three stones, balanced and swaying a little out of step.
            val stones = listOf(
                Triple(0.17f, 0.44f, 0.18f),
                Triple(0.38f, 0.68f, 0.28f),
                Triple(0.66f, 0.84f, 0.36f),
            )
            stones.forEachIndexed { index, (cy, width, height) ->
                val sway = wave(phase, index * 0.22f)
                val center = Offset(f.x(0.5f + 0.015f * sway), f.y(cy))
                rotate(degrees = 4f * sway, pivot = center) {
                    drawOval(
                        color = color,
                        topLeft = Offset(center.x - side * width / 2f, center.y - side * height / 2f),
                        size = Size(side * width, side * height),
                        style = stroke,
                    )
                }
            }
        }
        MoodArt.SPIRAL -> {
            cache.outline(size, measured = true) { spiral(it, f) }
            val length = cache.length
            // Whole, then unwinding from the top, then drawn back in.
            val from: Float
            val to: Float
            when {
                phase < 0.35f -> { from = 0f; to = length }
                phase < 0.8f -> { from = length * easeInOut((phase - 0.35f) / 0.45f); to = length }
                else -> { from = 0f; to = length * easeInOut((phase - 0.8f) / 0.2f) }
            }
            segment.reset()
            if (to > from) cache.measure.getSegment(from, to, segment, true)
            drawPath(segment, color, style = stroke)
        }
        MoodArt.STAR -> {
            val starPath = cache.outline(size) { star(it, f) }
            val pulse = 0.9f + 0.1f * (0.5f + 0.5f * cos(TAU * phase))
            withTransform({
                rotate(8f * wave(phase, 0f), f.center)
                scale(pulse, pulse, f.center)
            }) { drawPath(starPath, color, style = stroke) }
        }
        MoodArt.RINGS -> {
            // Rings drawn in toward the centre: each one shrinks, the innermost
            // fades away and a new one fades in at the edge.
            for (i in 0 until 4) {
                val share = (i + 1 - phase) / 4
                drawCircle(color.copy(alpha = edgeFade(share)), radius = side * 0.5f * share, center = f.center, style = stroke)
            }
        }
        MoodArt.HEART -> {
            val heartPath = cache.outline(size) { heart(it, f) }
            // Lub-dub: two quick swells, then rest.
            fun bump(at: Float): Float {
                val d = (phase - at) / 0.06f
                return exp(-d * d)
            }
            val beat = 1f + 0.07f * (bump(0.15f) + 0.7f * bump(0.38f))
            scale(beat, beat, f.center) { drawPath(heartPath, color, style = stroke) }
        }
        MoodArt.PULSE -> {
            // A heartbeat trace, a bright pulse running along it.
            val trace = cache.outline(size, measured = true) { out ->
                listOf(0f to 0.55f, 0.28f to 0.55f, 0.36f to 0.42f, 0.44f to 0.76f, 0.52f to 0.18f, 0.6f to 0.84f, 0.67f to 0.55f, 1f to 0.55f)
                    .forEachIndexed { index, (x, y) -> if (index == 0) out.moveTo(f.x(x), f.y(y)) else out.lineTo(f.x(x), f.y(y)) }
            }
            drawPath(trace, color.copy(alpha = 0.3f), style = stroke)
            val length = cache.length
            val head = phase * 1.4f * length
            segment.reset()
            cache.measure.getSegment((head - 0.45f * length).coerceAtLeast(0f), head.coerceAtMost(length), segment, true)
            drawPath(segment, color, style = stroke)
        }
        MoodArt.SQUARES -> {
            // Squares inside squares, turning against each other.
            listOf(0.9f, 0.62f, 0.34f).forEachIndexed { index, square ->
                val turn = (if (index % 2 == 0) 1f else -1f) * phase * 90f
                rotate(turn, f.center) {
                    drawRect(
                        color,
                        topLeft = f.at(0.5f - square / 2f, 0.5f - square / 2f),
                        size = Size(side * square, side * square),
                        style = stroke,
                    )
                }
            }
        }
        MoodArt.CONFETTI -> {
            // Confetti stars, spinning and popping.
            listOf(
                Triple(0.24f, 0.24f, 0.14f), Triple(0.72f, 0.18f, 0.11f), Triple(0.52f, 0.5f, 0.17f),
                Triple(0.2f, 0.72f, 0.1f), Triple(0.8f, 0.66f, 0.13f), Triple(0.56f, 0.88f, 0.08f),
            ).forEachIndexed { index, (x, y, r) ->
                val pop = 0.85f + 0.15f * wave(phase, index / 6f)
                val spin = (if (index % 2 == 0) 1f else -1f) * phase * 360f
                fivePointStar(path, f.at(x, y), side * r)
                withTransform({
                    rotate(spin, f.at(x, y))
                    scale(pop, pop, f.at(x, y))
                }) { drawPath(path, color, style = stroke) }
            }
        }
        MoodArt.EYE -> {
            // A closed eye, breathing.
            val breath = 1f + 0.04f * wave(phase, 0f)
            scale(breath, breath, f.center) {
                path.reset()
                path.arcTo(Rect(f.x(0.12f), f.y(0.2f), f.x(0.88f), f.y(0.66f)), 10f, 160f, true)
                drawPath(path, color, style = stroke)
                for (k in 0 until 5) {
                    val angle = (30f + k * 30f) * PI.toFloat() / 180f
                    val base = Offset(f.x(0.5f + 0.38f * cos(angle)), f.y(0.43f + 0.23f * sin(angle)))
                    val tip = Offset(base.x + side * 0.08f * cos(angle), base.y + side * 0.1f * sin(angle))
                    drawLine(color, base, tip, stroke.width, StrokeCap.Round)
                }
            }
        }
        MoodArt.ROAD -> {
            // A road to the horizon, its centre line rushing toward you.
            drawLine(color, f.at(0.06f, 0.95f), f.at(0.44f, 0.14f), stroke.width, StrokeCap.Round)
            drawLine(color, f.at(0.94f, 0.95f), f.at(0.56f, 0.14f), stroke.width, StrokeCap.Round)
            drawLine(color, f.at(0.15f, 0.14f), f.at(0.85f, 0.14f), stroke.width, StrokeCap.Round)
            for (k in 0 until 5) {
                val u = (k / 5f + phase) % 1f
                val y0 = 0.18f + 0.77f * u * u
                val y1 = (y0 + 0.02f + 0.08f * u).coerceAtMost(0.95f)
                drawLine(color.copy(alpha = edgeFade(u)), f.at(0.5f, y0), f.at(0.5f, y1), stroke.width, StrokeCap.Round)
            }
        }
    }
}

/** Fades a ring in at the outer edge and out at the centre. */
private fun edgeFade(share: Float): Float = when {
    share > 0.85f -> (1f - share) / 0.15f
    share < 0.15f -> share / 0.15f
    else -> 1f
}.coerceIn(0f, 1f)

private fun easeInOut(t: Float): Float = 0.5f - 0.5f * cos(PI.toFloat() * t.coerceIn(0f, 1f))

private fun wave(phase: Float, offset: Float): Float = sin(TAU * (phase + offset))

/** Apple's slanted bolt, corner by corner off their artwork. */
private fun bolt(path: Path, f: MoodFrame) {
    val points = listOf(
        0.486f to 0.123f, 0.886f to 0.123f, 0.532f to 0.509f, 0.877f to 0.509f,
        0.114f to 0.895f, 0.409f to 0.614f, 0.105f to 0.614f,
    )
    path.reset()
    points.forEachIndexed { index, (x, y) ->
        if (index == 0) path.moveTo(f.x(x), f.y(y)) else path.lineTo(f.x(x), f.y(y))
    }
    path.close()
}

/** Four points joined by inward curves. */
private fun star(path: Path, f: MoodFrame) {
    path.reset()
    path.moveTo(f.x(0.5f), f.y(0.06f))
    path.quadraticTo(f.x(0.56f), f.y(0.44f), f.x(0.94f), f.y(0.5f))
    path.quadraticTo(f.x(0.56f), f.y(0.56f), f.x(0.5f), f.y(0.94f))
    path.quadraticTo(f.x(0.44f), f.y(0.56f), f.x(0.06f), f.y(0.5f))
    path.quadraticTo(f.x(0.44f), f.y(0.44f), f.x(0.5f), f.y(0.06f))
    path.close()
}

private fun fivePointStar(path: Path, center: Offset, r: Float) {
    path.reset()
    for (i in 0 until 10) {
        val radius = if (i % 2 == 0) r else r * 0.45f
        val angle = i * PI.toFloat() / 5f - PI.toFloat() / 2f
        val x = center.x + radius * cos(angle)
        val y = center.y + radius * sin(angle)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
}

/** Two round lobes and straight sides down to a point. */
private fun heart(path: Path, f: MoodFrame) {
    val r = 0.24f
    path.reset()
    path.moveTo(f.x(0.5f), f.y(0.92f))
    path.lineTo(f.x(0.28f - r * 0.707f), f.y(0.30f + r * 0.707f))
    path.arcTo(Rect(f.x(0.28f - r), f.y(0.30f - r), f.x(0.28f + r), f.y(0.30f + r)), 135f, 195f, false)
    path.arcTo(Rect(f.x(0.72f - r), f.y(0.30f - r), f.x(0.72f + r), f.y(0.30f + r)), 210f, 195f, false)
    path.close()
}

/** A coil that narrows as it falls, like Apple's Feeling Blue twister. */
private fun spiral(path: Path, f: MoodFrame) {
    val turns = 5.5f
    val steps = 320
    path.reset()
    for (k in 0..steps) {
        val t = k.toFloat() / steps
        val angle = PI.toFloat() + t * turns * TAU
        val rx = 0.38f * (1f - 0.72f * t)
        val ry = 0.075f * (1f - 0.55f * t)
        val x = f.x(0.5f + rx * cos(angle))
        val y = f.y(0.10f + 0.78f * t + ry * sin(angle))
        if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
}
