package com.grayguava.legato.ui.player

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/** The player's three pages. */
internal enum class Pane { COVER, LYRICS, QUEUE }

/**
 * The one clock for switching between the cover page and the lists, and between
 * the lists themselves: [cover] is 0 on the cover page, 1 on the lists;
 * [list] is 0 on the lyrics, 1 on the queue. Every layer is a pure function
 * of these two values — the cover page and the lists crossfade (with a short
 * rise), the status line lifts away, the backdrop dim eases in — so a tap, a
 * swipe scrub and a mid-flight reversal all move the same scene along the
 * same path. There is no flying cover to compose or measure.
 *
 * Progress is plain state written synchronously by drags and by the
 * animation loop alike, so a finger scrub never waits on a coroutine.
 * Retargeting cancels the running loop and animates from the current value
 * at the current velocity: reversals cannot jump.
 */
internal class PaneTransitionController(
    private val scope: CoroutineScope,
    initialCover: Float = 0f,
    initialList: Float = 0f,
) {
    var cover by mutableFloatStateOf(initialCover.coerceIn(0f, 1f))
        private set
    var list by mutableFloatStateOf(initialList.coerceIn(0f, 1f))
        private set

    /** True while a finger is scrubbing [cover]. */
    var dragging by mutableStateOf(false)
        private set

    private var coverJob: Job? = null
    private var listJob: Job? = null
    private var coverGen = 0
    private var listGen = 0
    private var coverVelocity = 0f
    private var listVelocity = 0f

    /** The finger took the cover: stop any running flight where it is. */
    fun beginDrag() {
        cancelCover()
        dragging = true
    }

    /** The finger is carrying the cover: [value] is how far toward the lists. */
    fun scrubCover(value: Float) {
        cancelCover()
        cover = value.coerceIn(0f, 1f)
    }

    /** Ends any cover flight at once on [value] (a swipe that turned into a dismiss). */
    fun resetCover(value: Float) {
        cancelCover()
        cover = value.coerceIn(0f, 1f)
        dragging = false
        coverVelocity = 0f
    }

    /**
     * Animates [cover] to [target] (0 or 1), continuing at [velocity]
     * (progress per second; null keeps the interrupted flight's velocity).
     * [reduce] snaps — the reduced-motion path.
     */
    fun animateCoverTo(target: Float, reduce: Boolean, velocity: Float? = null) {
        cancelCover()
        dragging = false
        val gen = coverGen
        if (reduce) {
            cover = target
            coverVelocity = 0f
            return
        }
        val dist = abs(target - cover)
        if (dist < 0.001f) {
            cover = target
            coverVelocity = 0f
            return
        }
        val dur = (FULL_MS * dist).toInt().coerceAtLeast(MIN_MS)
        val job = scope.launch {
            try {
                animate(cover, target, velocity ?: coverVelocity, tween(dur, easing = EASE)) { v, vel ->
                    cover = v
                    coverVelocity = vel
                }
            } catch (e: CancellationException) {
                return@launch
            }
            if (gen == coverGen) {
                coverJob = null
                coverVelocity = 0f
            }
        }
        coverJob = job
    }

    fun snapList(value: Float) {
        cancelList()
        list = value.coerceIn(0f, 1f)
        listVelocity = 0f
    }

    /** Animates [list] to [target] (0 lyrics, 1 queue) on the shared spring. */
    fun animateListTo(target: Float, reduce: Boolean) {
        cancelList()
        val gen = listGen
        if (reduce) {
            list = target
            listVelocity = 0f
            return
        }
        val job = scope.launch {
            try {
                animate(list, target, listVelocity, spring(dampingRatio = 1f, stiffness = 320f, visibilityThreshold = 0.001f)) { v, vel ->
                    list = v
                    listVelocity = vel
                }
            } catch (e: CancellationException) {
                return@launch
            }
            if (gen == listGen) {
                listJob = null
                listVelocity = 0f
            }
        }
        listJob = job
    }

    /**
     * The lyrics backdrop dim as a share of black: full only in the lyrics
     * proper, easing out as the cover comes back or the queue takes over.
     * Read at draw time, so the backdrop never recomposes per frame.
     */
    fun backdropDim(): Float = 0.235f * s01(cover) * (1f - list.coerceIn(0f, 1f))

    /** Smoothstep on [0, 1]: zero slope at both ends, so fades start and land without a pop. */
    private fun s01(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    /** Cover page (and the backdrop's square art) alpha: gone by progress 0.8. */
    fun coverAlpha(): Float = 1f - s01(cover / 0.8f)

    /** Lists alpha: starts at progress 0.2, full at 1. */
    fun listsAlpha(): Float = s01((cover - 0.2f) / 0.8f)

    /** Status line alpha: gone by progress 0.45. */
    fun statusAlpha(): Float = 1f - s01(cover / 0.45f)

    private fun cancelCover() {
        coverGen++
        coverJob?.cancel()
        coverJob = null
    }

    private fun cancelList() {
        listGen++
        listJob?.cancel()
        listJob = null
    }

    private companion object {
        const val FULL_MS = 380
        const val MIN_MS = 120
        val EASE = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    }
}
