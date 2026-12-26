package com.grayguava.legato.ui.player

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import com.grayguava.legato.ui.components.PlayerMorph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.runtime.withFrameNanos
import kotlin.math.abs

/** The player's three pages. */
internal enum class Pane { COVER, LYRICS, QUEUE }

/**
 * The one clock for switching between the cover page and the lists, and between
 * the lists themselves. [cover] is 0 on the cover page, 1 on the lists;
 * [list] is 0 on the lyrics, 1 on the queue. Every layer (cover page fade,
 * list fade and rise, the flying cover, the travelling title, the backdrop
 * dim) is a pure function of these two values plus the rects frozen by
 * [snapshot], so a tap, a swipe scrub and a mid-flight reversal all move the
 * same scene along the same path — there is no second value to re-sync.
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

    /** True while the flying cover is drawn over the scene. Sole writer of [PlayerMorph.flying]. */
    var morphActive by mutableStateOf(false)
        private set

    /** True while a finger is scrubbing [cover]. */
    var dragging by mutableStateOf(false)
        private set

    /** Where the big and small covers sit, frozen when a transition starts. */
    var bigRect by mutableStateOf<Rect?>(null)
        private set
    var smallRect by mutableStateOf<Rect?>(null)
        private set

    /** The art frozen for the flight, so a song change mid-flight lands on the old cover. */
    var morphBigUrl by mutableStateOf<String?>(null)
        private set
    var morphSmallUrl by mutableStateOf<String?>(null)
        private set

    /** Pixels of swipe that carry [cover] from one end to the other. */
    var travel by mutableFloatStateOf(1f)
        private set

    /** Where the header's small cover last sat at rest, for a swipe before it is laid out again. */
    var lastSmall: Rect? = null

    val hasSnapshot: Boolean get() = bigRect != null && smallRect != null
    val listAtRest: Boolean get() = list <= 0.001f || list >= 0.999f

    private var coverJob: Job? = null
    private var listJob: Job? = null
    private var coverGen = 0
    private var listGen = 0
    private var coverVelocity = 0f
    private var listVelocity = 0f

    fun snapshot(big: Rect?, small: Rect?, bigUrl: String?, smallUrl: String?) {
        bigRect = big
        smallRect = small
        morphBigUrl = bigUrl
        morphSmallUrl = smallUrl
    }

    fun clearSnapshot() = snapshot(null, null, null, null)

    /** The finger took the cover: freeze this transition's endpoints and travel. */
    fun beginDrag(travelPx: Float, big: Rect?, small: Rect?, bigUrl: String?, smallUrl: String?, morphEligible: Boolean) {
        cancelCover()
        dragging = true
        travel = travelPx.coerceAtLeast(1f)
        if (morphEligible) snapshot(big, small, bigUrl, smallUrl) else clearSnapshot()
        refreshMorph()
    }

    /** The finger is carrying the cover: [value] is how far toward the lists. */
    fun scrubCover(value: Float) {
        cancelCover()
        cover = value.coerceIn(0f, 1f)
        refreshMorph()
    }

    /** Ends any cover flight at once on [value] (a swipe that turned into a dismiss). */
    fun resetCover(value: Float) {
        cancelCover()
        cover = value.coerceIn(0f, 1f)
        dragging = false
        coverVelocity = 0f
        refreshMorph()
    }

    /**
     * Animates [cover] to [target] (0 or 1), continuing at [velocity]
     * (progress per second; null keeps the interrupted flight's velocity).
     * With [morph] and a snapshot, the flying cover draws the flight;
     * [reduce] snaps — the reduced-motion path.
     */
    fun animateCoverTo(target: Float, morph: Boolean, reduce: Boolean, velocity: Float? = null) {
        cancelCover()
        dragging = false
        if (!morph || !hasSnapshot) clearSnapshot()
        val gen = coverGen
        if (reduce) {
            cover = target
            coverVelocity = 0f
            morphActive = false
            PlayerMorph.flying = false
            return
        }
        val dist = abs(target - cover)
        if (dist < 0.001f) {
            cover = target
            coverVelocity = 0f
            morphActive = false
            PlayerMorph.flying = false
            return
        }
        val dur = (FULL_MS * dist).toInt().coerceAtLeast(MIN_MS)
        val job = scope.launch {
            try {
                if (morph && velocity == null) {
                    withFrameNanos { }
                    withFrameNanos { }
                    if (gen != coverGen) return@launch
                }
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
                morphActive = false
                PlayerMorph.flying = false
            }
        }
        coverJob = job
        refreshMorph()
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
    fun backdropDim(): Float {
        val t = cover.coerceIn(0f, 1f)
        val s = t * t * (3f - 2f * t)
        return 0.235f * s * (1f - list.coerceIn(0f, 1f))
    }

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

    /** The flying cover draws while a flight runs, or while the finger holds it off the ends. */
    private fun refreshMorph() {
        morphActive = hasSnapshot && (coverJob?.isActive == true || (dragging && cover > 0.001f))
        PlayerMorph.flying = morphActive
    }

    private companion object {
        const val FULL_MS = 440
        const val MIN_MS = 120
        val EASE = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    }
}
