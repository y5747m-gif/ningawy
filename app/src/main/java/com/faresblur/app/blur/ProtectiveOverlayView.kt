package com.faresblur.app.blur

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View

/**
 * The protective layer itself.
 *
 * It is *not* a static decorative overlay: when a blurred snapshot of the
 * offending frame is available (MediaProjection active) the view paints that
 * real blurred frame full-bleed, then a scrim, then the shield badge and the
 * explanation. When no snapshot exists (no capture consent, FLAG_SECURE app) it
 * falls back to an opaque block page — the honest maximum for that environment.
 */
class ProtectiveOverlayView(context: Context) : View(context) {

    private val snapshotPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }
    private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }
    private val actionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }

    private val shieldPath = Path()
    private val shieldRect = RectF()
    private val destinationRect = Rect()

    private var snapshot: Bitmap? = null
    private var intensity: BlurIntensity = BlurIntensity.of(72)
    private var title: String = ""
    private var body: String = ""
    private var actionLabel: String = ""
    private var blockPage: Boolean = false

    var onActionTapped: (() -> Unit)? = null

    init {
        setBackgroundColor(Color.TRANSPARENT)
        isClickable = true
        isFocusable = false
        scrimPaint.color = Color.argb(0xF0, 0x05, 0x08, 0x0E)
        accentPaint.color = Color.parseColor("#27A8FF")
        accentPaint.strokeWidth = dp(2f)
        fillPaint.color = Color.argb(0x2E, 0x08, 0x78, 0xFF)
        titlePaint.color = Color.parseColor("#F5F7FC")
        bodyPaint.color = Color.parseColor("#929CAB")
        actionPaint.color = Color.parseColor("#27A8FF")
    }

    fun bind(
        blurredSnapshot: Bitmap?,
        intensity: BlurIntensity,
        title: String,
        body: String,
        actionLabel: String,
        blockPage: Boolean,
        onAction: (() -> Unit)?,
    ) {
        this.snapshot?.let { previous ->
            if (previous !== blurredSnapshot && !previous.isRecycled) previous.recycle()
        }
        this.snapshot = blurredSnapshot
        this.intensity = intensity
        this.title = title
        this.body = body
        this.actionLabel = actionLabel
        this.blockPage = blockPage
        this.onActionTapped = onAction
        invalidate()
    }

    fun releaseSnapshot() {
        snapshot?.let { if (!it.isRecycled) it.recycle() }
        snapshot = null
    }

    override fun onDraw(canvas: Canvas) {
        val width = width.toFloat()
        val height = height.toFloat()
        if (width <= 0f || height <= 0f) return

        // 1) real blurred frame (when the capture pipeline could provide one)
        val image = snapshot
        if (image != null && !image.isRecycled && !blockPage) {
            destinationRect.set(0, 0, width.toInt(), height.toInt())
            canvas.drawBitmap(image, null, destinationRect, snapshotPaint)
        }

        // 2) scrim: opaque in block-page mode, intensity-driven otherwise
        val alpha = if (blockPage) 0xF2 else intensity.scrimAlpha
        scrimPaint.color = Color.argb(alpha, 0x06, 0x09, 0x12)
        canvas.drawRect(0f, 0f, width, height, scrimPaint)

        // 3) shield badge
        val cx = width / 2f
        val badgeSize = dp(72f)
        val badgeTop = height / 2f - badgeSize * 1.15f
        shieldRect.set(cx - badgeSize / 2f, badgeTop, cx + badgeSize / 2f, badgeTop + badgeSize)
        canvas.drawCircle(shieldRect.centerX(), shieldRect.centerY(), badgeSize * 0.62f, fillPaint)

        shieldPath.reset()
        val left = shieldRect.left + badgeSize * 0.26f
        val right = shieldRect.right - badgeSize * 0.26f
        val top = shieldRect.top + badgeSize * 0.20f
        val bottom = shieldRect.bottom - badgeSize * 0.16f
        shieldPath.moveTo(cx, top)
        shieldPath.lineTo(right, top + badgeSize * 0.14f)
        shieldPath.lineTo(right, (top + bottom) / 2f)
        shieldPath.quadTo(right, bottom - badgeSize * 0.06f, cx, bottom)
        shieldPath.quadTo(left, bottom - badgeSize * 0.06f, left, (top + bottom) / 2f)
        shieldPath.lineTo(left, top + badgeSize * 0.14f)
        shieldPath.close()
        canvas.drawPath(shieldPath, accentPaint)

        // inner check mark
        val check = Path()
        check.moveTo(cx - badgeSize * 0.16f, shieldRect.centerY() + badgeSize * 0.02f)
        check.lineTo(cx - badgeSize * 0.03f, shieldRect.centerY() + badgeSize * 0.15f)
        check.lineTo(cx + badgeSize * 0.19f, shieldRect.centerY() - badgeSize * 0.12f)
        canvas.drawPath(check, accentPaint)

        // 4) copy
        titlePaint.textSize = dp(21f)
        bodyPaint.textSize = dp(14f)
        actionPaint.textSize = dp(14f)

        val titleY = shieldRect.bottom + dp(34f)
        canvas.drawText(title, cx, titleY, titlePaint)
        drawWrapped(canvas, body, cx, titleY + dp(26f), width - dp(72f), bodyPaint, dp(20f))

        if (actionLabel.isNotBlank()) {
            val actionY = height - dp(96f)
            val pillWidth = dp(196f)
            val pillHeight = dp(46f)
            val pill = RectF(cx - pillWidth / 2f, actionY - pillHeight / 2f, cx + pillWidth / 2f, actionY + pillHeight / 2f)
            canvas.drawRoundRect(pill, pillHeight / 2f, pillHeight / 2f, fillPaint)
            accentPaint.color = Color.parseColor("#3A4A63")
            canvas.drawRoundRect(pill, pillHeight / 2f, pillHeight / 2f, accentPaint)
            accentPaint.color = Color.parseColor("#27A8FF")
            canvas.drawText(actionLabel, cx, actionY + dp(5f), actionPaint)
        }
    }

    private fun drawWrapped(canvas: Canvas, text: String, cx: Float, startY: Float, maxWidth: Float, paint: Paint, lineHeight: Float) {
        if (text.isBlank()) return
        var y = startY
        for (line in wrap(text, paint, maxWidth)) {
            canvas.drawText(line, cx, y, paint)
            y += lineHeight
        }
    }

    private fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
        val words = text.split(' ')
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) lines += current.toString()
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) lines += current.toString()
        return lines
    }

    private fun dp(value: Float): Float = value * resources.displayMetrics.density
}
