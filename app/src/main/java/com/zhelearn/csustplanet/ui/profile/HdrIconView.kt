package com.zhelearn.csustplanet.ui.profile

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.Build
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import kotlin.math.min

/** Draw directly to the hardware canvas so the HDR bitmap keeps its gain map. */
internal class HdrIconView(context: Context, private val sdr: Bitmap, private val hdr: Bitmap) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val iconClip = Path()
    private val interpolator = AccelerateDecelerateInterpolator()
    private var progress = 0f
    private val canShowHdr = Build.VERSION.SDK_INT >= 34 && hdr.hasGainmap()
    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 4200
        repeatCount = ValueAnimator.INFINITE
        addUpdateListener { progress = it.animatedValue as Float; invalidate() }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (canShowHdr && ValueAnimator.areAnimatorsEnabled()) animator.start()
    }

    override fun onDetachedFromWindow() {
        animator.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val side = min(width, height).toFloat()
        if (side <= 0f) return
        val left = (width - side) / 2f
        val top = (height - side) / 2f
        val bounds = RectF(left, top, left + side, top + side)
        paint.alpha = 255
        canvas.drawBitmap(sdr, null, bounds, paint)
        if (!canShowHdr) return

        // The original HDR frame has a black background; constrain it to the icon silhouette.
        iconClip.reset()
        val icon = RectF(left + side * 0.134f, top + side * 0.134f, left + side * 0.866f, top + side * 0.866f)
        iconClip.addRoundRect(icon, side * 0.12f, side * 0.12f, Path.Direction.CW)
        val save = canvas.save()
        canvas.clipPath(iconClip)
        if (!ValueAnimator.areAnimatorsEnabled()) {
            canvas.drawBitmap(hdr, null, bounds, paint)
        } else {
            // A set of narrow clipped strips gives the band soft edges without an offscreen layer.
            canvas.rotate(-32f, bounds.centerX(), bounds.centerY())
            val travel = interpolator.getInterpolation((progress * 4200f / 3800f).coerceIn(0f, 1f))
            val center = left - side * 0.8f + travel * side * 2.6f
            val stripWidth = side * 0.6f
            val bands = 24
            for (i in 0 until bands) {
                val fraction = (i + 0.5f) / bands
                val alpha = min(1f, min(fraction / 0.25f, (1f - fraction) / 0.25f))
                paint.alpha = (alpha * 255).toInt().coerceIn(0, 255)
                val band = canvas.save()
                val start = center - stripWidth / 2f + stripWidth * i / bands
                canvas.clipRect(start, top - side * 2f, start + stripWidth / bands + 0.5f, top + side * 3f)
                canvas.rotate(32f, bounds.centerX(), bounds.centerY())
                canvas.drawBitmap(hdr, null, bounds, paint)
                canvas.restoreToCount(band)
            }
        }
        canvas.restoreToCount(save)
        paint.alpha = 255
    }
}
