package com.grayguava.legato.ui.share

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.ui.components.FloatingDialog
import com.grayguava.legato.ui.components.LocalIosAlert
import com.grayguava.legato.ui.components.PillSegmented
import com.grayguava.legato.ui.components.SheetButton
import com.grayguava.legato.ui.components.SheetTone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A picture of a few lines of a song to share: the lines large on a dark
 * card washed with the cover's colour, and nothing else above them; at the
 * foot the song on the left, a thin rule, and the app's mark on the right.
 * As a post it's 4:5; as a story it's 9:16, the size Instagram and WhatsApp
 * stories take.
 */
public object LyricCard {
    public const val WIDTH: Int = 1080
    public const val HEIGHT: Int = 1350
    public const val STORY_HEIGHT: Int = 1920
    public const val MAX_LINES: Int = 6

    public fun height(story: Boolean): Int = if (story) STORY_HEIGHT else HEIGHT

    public fun draw(cover: Bitmap?, lines: List<String>, title: String, artist: String, story: Boolean = false): Bitmap {
        val w = WIDTH.toFloat()
        val h = height(story).toFloat()
        val out = Bitmap.createBitmap(WIDTH, height(story), Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val image = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val square = cover?.let(ShareCard::centerSquare)
        // No cover to wash from: stay neutral charcoal, never an invented colour.
        val tone = square?.let(::averageColour) ?: Color.rgb(38, 38, 40)

        // The background: the cover's colour at the top, deepening to near black.
        paint.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(shade(tone, 0.55f), shade(tone, 0.28f), Color.rgb(14, 12, 14)), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, paint)
        // A soft glow of the colour from the top corner, so it isn't a flat fill.
        paint.shader = RadialGradient(w * 0.15f, 0f, w * 0.9f, Color.argb(70, Color.red(tone), Color.green(tone), Color.blue(tone)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        val margin = w * 0.075f
        val ink = Color.WHITE
        val soft = Color.argb(185, 255, 255, 255)

        // At the foot: the cover, the song, a thin rule, and the mark on the right.
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = w * 0.036f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = soft; textSize = w * 0.03f }
        val thumb = w * 0.115f
        val markH = w * 0.072f
        val markRight = w - margin
        val markW = ShareCard.markWidth(markH)
        val dividerW = w * 0.0022f
        val dividerX = markRight - markW - w * 0.045f
        // The mark centred in its space, divider to the card's right edge: the
        // same space on each side of it.
        val markCentreX = (dividerX + dividerW + w) / 2f
        // The cover sits on the margin, and the song is written across it.
        val thumbRect = RectF(margin, h - margin - thumb, margin + thumb, h - margin)
        val titleBaseline = thumbRect.top + thumb * 0.46f
        val artistBaseline = thumbRect.top + thumb * 0.86f
        val dividerTop = titleBaseline - titlePaint.textSize * 0.95f
        val dividerBottom = artistBaseline + artistPaint.textSize * 0.28f
        // Centred on the rule beside it, not the baselines: optically level with the border.
        val markCentreY = (dividerTop + dividerBottom) / 2f
        if (square != null) {
            c.save()
            c.clipPath(Path().apply { addRoundRect(thumbRect, thumb * 0.16f, thumb * 0.16f, Path.Direction.CW) })
            c.drawBitmap(square, null, thumbRect, image)
            c.restore()
        }
        val textX = if (square != null) thumbRect.right + w * 0.035f else margin
        val textMax = dividerX - w * 0.035f - textX
        c.drawText(TextUtils.ellipsize(title, titlePaint, textMax, TextUtils.TruncateAt.END).toString(), textX, titleBaseline, titlePaint)
        c.drawText(TextUtils.ellipsize(artist, artistPaint, textMax, TextUtils.TruncateAt.END).toString(), textX, artistBaseline, artistPaint)
        // The rule between the song and the mark.
        paint.color = Color.argb(90, 255, 255, 255)
        c.drawRect(dividerX, dividerTop, dividerX + dividerW, dividerBottom, paint)
        // The app's mark, on its own: the name would be noise here.
        ShareCard.drawMark(c, markCentreX + markW / 2f, markCentreY, markH, Color.argb(235, 255, 255, 255))

        // The lines, as large as fits, each its own paragraph so a wrapped line still reads as one.
        val area = RectF(margin, margin, w - margin, titleBaseline - titlePaint.textSize * 1.5f)
        val linePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        var size = w * 0.078f
        var layouts: List<StaticLayout>
        var gap: Float
        while (true) {
            linePaint.textSize = size
            gap = size * 0.42f
            layouts = lines.map { line ->
                StaticLayout.Builder.obtain(line, 0, line.length, linePaint, area.width().toInt())
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(0f, 1.04f)
                    .build()
            }
            val total = layouts.sumOf { it.height } + gap * (layouts.size - 1)
            if (total <= area.height() || size < w * 0.035f) break
            size *= 0.93f
        }
        // A post starts the lines at the top; a story, with height to spare, centres them.
        val total = layouts.sumOf { it.height } + gap * (layouts.size - 1)
        var y = if (story) area.top + ((area.height() - total) / 2f).coerceAtLeast(0f) else area.top
        for (layout in layouts) {
            c.save()
            c.translate(area.left, y)
            layout.draw(c)
            c.restore()
            y += layout.height + gap
        }
        return out
    }

    /** The cover's overall colour, from a tiny copy of it. */
    internal fun averageColour(b: Bitmap): Int {
        val tiny = Bitmap.createScaledBitmap(b, 8, 8, true)
        var r = 0; var g = 0; var bl = 0
        for (x in 0 until 8) for (y in 0 until 8) {
            val p = tiny.getPixel(x, y)
            r += Color.red(p); g += Color.green(p); bl += Color.blue(p)
        }
        return Color.rgb(r / 64, g / 64, bl / 64)
    }

    private fun shade(colour: Int, by: Float): Int =
        Color.rgb((Color.red(colour) * by).toInt().coerceIn(0, 255), (Color.green(colour) * by).toInt().coerceIn(0, 255), (Color.blue(colour) * by).toInt().coerceIn(0, 255))
}

/**
 * Shares lines of a song as a lyric card, in the app's own popup: the card as
 * it will look, a Story/Card switch, and Save, Share and Close. The lines are
 * picked on the lyrics page before this opens. Only the picture goes out, no
 * text with it.
 */
@Composable
public fun LyricCardPopup(song: Song, lines: List<String>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var story by remember { mutableStateOf(false) }
    // This song's cover, and whether looking for it is over; the card waits
    // for it, so it never goes out with another song's picture.
    var cover by remember(song.videoId) { mutableStateOf<Bitmap?>(null) }
    var coverDone by remember(song.videoId) { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(song.videoId, song.thumbnailUrl) {
        cover = null
        coverDone = false
        cover = kotlinx.coroutines.withTimeoutOrNull(8_000) { runCatching { ShareCard.loadImage(context, song.thumbnailUrl, 720) }.getOrNull() }
        coverDone = true
    }
    LaunchedEffect(lines, story, cover, coverDone) {
        preview = if (lines.isEmpty() || !coverDone) null else withContext(Dispatchers.Default) { LyricCard.draw(cover, lines, song.title, song.artist, story) }
    }
    val fileName = "Legato-lyrics-${song.videoId}${if (story) "-story" else ""}.png"
    FloatingDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share lyrics") },
        text = {
            // An alert doesn't scroll; a tall story on a short screen gets its own.
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                Column(
                    Modifier.heightIn(max = maxHeight).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "The lines you picked, laid out on a card with the cover.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    PillSegmented(
                        listOf(true, false), story, { if (it) "Story" else "Card" }, { story = it },
                        Modifier.padding(top = 12.dp),
                    )
                    // The card as it will look.
                    Box(Modifier.fillMaxWidth().padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                        val p = preview
                        // Follow the picture that's actually drawn, so a switch never letterboxes it.
                        val ratio = p?.let { it.width.toFloat() / it.height } ?: (LyricCard.WIDTH / LyricCard.height(story).toFloat())
                        val frame = Modifier.width(160.dp).aspectRatio(ratio).clip(RoundedCornerShape(18.dp))
                        if (p != null) {
                            Image(p.asImageBitmap(), "Lyric card", frame, contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                        } else {
                            Box(frame.background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.FormatQuote, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    // Pills, not the alert's text actions: the dialog's own row is Close.
                    CompositionLocalProvider(LocalIosAlert provides false) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SheetButton(
                                "Save",
                                icon = Icons.Rounded.Download,
                                outlined = true,
                                enabled = preview != null,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val card = preview ?: return@SheetButton
                                    scope.launch {
                                        val saved = runCatching { ShareCard.saveImage(context, card, fileName) }.isSuccess
                                        if (saved) com.grayguava.legato.base.Pills.done("Saved to Pictures/Legato", context) else com.grayguava.legato.base.Pills.error("Couldn't save the card", context)
                                    }
                                },
                            )
                            SheetButton(
                                "Share",
                                icon = Icons.Rounded.IosShare,
                                tone = SheetTone.Primary,
                                outlined = true,
                                enabled = preview != null,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val card = preview ?: return@SheetButton
                                    // The picture alone: apps that take text as well would paste the lines under it.
                                    scope.launch { ShareCard.sendImage(context, card, fileName, text = null, label = song.title) }
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { SheetButton("Close", onClick = onDismiss, closes = true) },
    )
}
