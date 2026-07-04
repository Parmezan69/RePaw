package com.gymshark.ui.home.profile.muscleselector

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.animation.DecelerateInterpolator
import com.gymshark.R
import com.gymshark.domain.models.MuscleRegion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Asset-backed 2.5D fallback for the training plan muscle picker.
 * Keep its public API stable so a future GLB/Filament renderer can replace the internals.
 */
class MuscleSelectorBodyView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var onMuscleClick: ((String) -> Unit)? = null
    var onSideChanged: ((MuscleViewSide) -> Unit)? = null

    private val pathFactory = MuscleRegionPathFactory(context)
    private val hitTester = MuscleHitTester()
    private val scaleDetector = ScaleGestureDetector(context, ScaleListener())
    private val gestureDetector = GestureDetector(context, TapListener())

    private val viewportPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val availableRegions = linkedSetOf<MuscleRegion>()
    private val selectedRegions = linkedSetOf<MuscleRegion>()

    private val bodyEdge = Color.rgb(56, 72, 88)
    private val regionStroke = Color.rgb(83, 104, 124)
    private val detailStroke = Color.rgb(47, 64, 80)
    private val selectedFill = Color.argb(136, 255, 54, 46)
    private val selectedStroke = Color.rgb(255, 62, 54)

    private var side = MuscleViewSide.FRONT
    private var yawDegrees = 0f
    private var zoom = 1f
    private var panX = 0f
    private var panY = 0f
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false
    private var suppressNextTap = false
    private var yawAnimator: ValueAnimator? = null

    init {
        isClickable = true
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    fun setAvailableMuscles(muscles: List<String>) {
        availableRegions.clear()
        availableRegions += muscles.mapNotNull(MuscleRegion::fromStorageName)
        invalidate()
    }

    fun setSelectedMuscles(muscles: Set<String>) {
        selectedRegions.clear()
        selectedRegions += muscles.mapNotNull(MuscleRegion::fromStorageName)
        invalidate()
    }

    fun showFront() = animateYawTo(MuscleViewSide.FRONT)

    fun showBack() = animateYawTo(MuscleViewSide.BACK)

    fun resetCamera() {
        yawAnimator?.cancel()
        yawDegrees = 0f
        zoom = 1f
        panX = 0f
        panY = 0f
        updateSideFromYaw()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawViewport(canvas)

        updateSideFromYaw()
        val profileScale = profileScaleForYaw()
        val dominantSide = side
        val farSide = dominantSide.opposite()
        val dominantAsset = pathFactory.load(dominantSide)
        val farAsset = pathFactory.load(farSide)
        val depthOffset = depthOffsetForYaw()
        val dominantTransform = modelMatrix(dominantAsset, depthOffset * 0.18f)
        val farTransform = modelMatrix(farAsset, -depthOffset * 0.72f)
        val visibleRegions = dominantAsset.regions.filter { it.group in availableRegions }
        hitTester.rebuild(
            regions = if (profileScale >= MIN_PICK_PROFILE_SCALE) visibleRegions else emptyList(),
            transform = dominantTransform,
            width = width,
            height = height
        )

        val farAlpha = farSideAlpha()
        if (farAlpha > 0.02f) {
            canvas.save()
            canvas.concat(farTransform)
            drawBody(canvas, farAsset, farAlpha)
            canvas.restore()
        }

        canvas.save()
        canvas.concat(dominantTransform)
        drawBody(canvas, dominantAsset, 1f)
        drawRegionBoundaries(canvas, visibleRegions, 1f)
        drawSelectedRegions(canvas, visibleRegions, 1f)
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                lastX = event.x
                lastY = event.y
                dragging = false
            }

            MotionEvent.ACTION_MOVE -> {
                if (!scaleDetector.isInProgress && event.pointerCount == 1) {
                    val dx = event.x - lastX
                    val dy = event.y - lastY
                    if (abs(event.x - downX) > TAP_SLOP || abs(event.y - downY) > TAP_SLOP) {
                        dragging = true
                    }
                    if (abs(dx) >= abs(dy) * ROTATE_DOMINANCE) {
                        yawAnimator?.cancel()
                        yawDegrees = normalizeDegrees(yawDegrees - dx * ROTATION_SENSITIVITY)
                        updateSideFromYaw()
                    } else if (zoom > PAN_ZOOM_THRESHOLD) {
                        panY += dy
                        clampPan()
                    }
                    lastX = event.x
                    lastY = event.y
                    invalidate()
                }
            }

            MotionEvent.ACTION_UP -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                if (suppressNextTap) {
                    suppressNextTap = false
                } else if (!dragging && !scaleDetector.isInProgress) {
                    hitTester.hit(event.x.toInt(), event.y.toInt())?.let { region ->
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onMuscleClick?.invoke(region.storageName)
                    }
                }
            }

            MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        return true
    }

    private fun animateYawTo(target: MuscleViewSide) {
        yawAnimator?.cancel()
        val targetYaw = nearestYawFor(target)
        yawAnimator = ValueAnimator.ofFloat(yawDegrees, targetYaw).apply {
            duration = 220L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                yawDegrees = normalizeDegrees(it.animatedValue as Float)
                updateSideFromYaw()
                invalidate()
            }
            start()
        }
    }

    private fun modelMatrix(asset: MuscleSelectorAsset, depthOffsetX: Float): Matrix {
        val scale = min(width / asset.width, height / asset.height) * zoom
        val profileScale = profileScaleForYaw()
        return Matrix().apply {
            postTranslate(-asset.originX, -asset.originY)
            postScale(scale * profileScale, scale)
            postTranslate(width * 0.5f + panX + depthOffsetX.dp(), height * 0.51f + panY)
        }
    }

    private fun drawViewport(canvas: Canvas) {
        viewportPaint.shader = RadialGradient(
            width * 0.5f,
            height * 0.42f,
            min(width, height) * 0.72f,
            intArrayOf(Color.rgb(20, 25, 34), Color.rgb(7, 8, 13)),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), 20f.dp(), 20f.dp(), viewportPaint)
        viewportPaint.shader = null
    }

    private fun drawBody(canvas: Canvas, asset: MuscleSelectorAsset, alphaScale: Float) {
        fillPaint.shader = LinearGradient(
            0f,
            0f,
            asset.width,
            asset.height,
            Color.rgb(24, 31, 41),
            Color.rgb(10, 14, 20),
            Shader.TileMode.CLAMP
        )
        fillPaint.alpha = (232 * alphaScale).toInt().coerceIn(0, 255)
        strokePaint.color = bodyEdge
        strokePaint.strokeWidth = 1.35f
        strokePaint.alpha = (215 * alphaScale).toInt().coerceIn(0, 255)
        asset.bodyPaths.forEach { path ->
            canvas.drawPath(path, fillPaint)
            canvas.drawPath(path, strokePaint)
        }
        fillPaint.shader = null
        fillPaint.alpha = 255
        strokePaint.alpha = 255
    }

    private fun drawRegionBoundaries(canvas: Canvas, regions: List<MuscleRegionPath>, alphaScale: Float) {
        regions.forEach { regionPath ->
            if (regionPath.group in selectedRegions) return@forEach

            fillPaint.clearShadowLayer()
            strokePaint.color = regionStroke
            strokePaint.strokeWidth = 0.85f
            strokePaint.alpha = (64 * alphaScale).toInt().coerceIn(0, 255)
            canvas.drawPath(regionPath.path, strokePaint)

            regionPath.detailPath?.let { detailPath ->
                strokePaint.color = detailStroke
                strokePaint.strokeWidth = 0.55f
                strokePaint.alpha = (42 * alphaScale).toInt().coerceIn(0, 255)
                canvas.drawPath(detailPath, strokePaint)
            }
            strokePaint.alpha = 255
        }
    }

    private fun drawSelectedRegions(canvas: Canvas, regions: List<MuscleRegionPath>, alphaScale: Float) {
        regions.forEach { regionPath ->
            if (regionPath.group !in selectedRegions) return@forEach

            fillPaint.setShadowLayer(10f, 0f, 0f, Color.argb(52, 255, 45, 40))
            fillPaint.color = selectedFill
            fillPaint.alpha = (255 * alphaScale).toInt().coerceIn(0, 255)
            canvas.drawPath(regionPath.path, fillPaint)

            strokePaint.color = selectedStroke
            strokePaint.strokeWidth = 2.4f
            strokePaint.alpha = (255 * alphaScale).toInt().coerceIn(0, 255)
            canvas.drawPath(regionPath.path, strokePaint)

            regionPath.detailPath?.let { detailPath ->
                strokePaint.color = Color.argb(142, 255, 132, 126)
                strokePaint.strokeWidth = 0.85f
                strokePaint.alpha = (185 * alphaScale).toInt().coerceIn(0, 255)
                canvas.drawPath(detailPath, strokePaint)
            }
            fillPaint.clearShadowLayer()
            fillPaint.alpha = 255
            strokePaint.alpha = 255
        }
    }

    private inner class ScaleListener : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            zoom = (zoom * detector.scaleFactor).coerceIn(MIN_ZOOM, MAX_ZOOM)
            clampPan()
            invalidate()
            return true
        }
    }

    private inner class TapListener : GestureDetector.SimpleOnGestureListener() {
        override fun onDoubleTap(e: MotionEvent): Boolean {
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            suppressNextTap = true
            resetCamera()
            return true
        }
    }

    private fun updateSideFromYaw() {
        val normalized = normalizeDegrees(yawDegrees)
        val newSide = if (normalized in 90f..270f) MuscleViewSide.BACK else MuscleViewSide.FRONT
        if (side != newSide) {
            side = newSide
            onSideChanged?.invoke(newSide)
        }
    }

    private fun nearestYawFor(target: MuscleViewSide): Float {
        val targetDegrees = if (target == MuscleViewSide.FRONT) 0f else 180f
        return yawDegrees + shortestDelta(yawDegrees, targetDegrees)
    }

    private fun shortestDelta(from: Float, to: Float): Float {
        val normalizedFrom = normalizeDegrees(from)
        return ((to - normalizedFrom + 540f) % 360f) - 180f
    }

    private fun profileScaleForYaw(): Float {
        val radians = normalizeDegrees(yawDegrees) / 180f * PI.toFloat()
        return MIN_PROFILE_SCALE + (1f - MIN_PROFILE_SCALE) * abs(cos(radians))
    }

    private fun farSideAlpha(): Float {
        val radians = normalizeDegrees(yawDegrees) / 180f * PI.toFloat()
        val sideAmount = 1f - abs(cos(radians))
        return (sideAmount * FAR_SIDE_MAX_ALPHA).coerceIn(0f, FAR_SIDE_MAX_ALPHA)
    }

    private fun depthOffsetForYaw(): Float {
        val radians = normalizeDegrees(yawDegrees) / 180f * PI.toFloat()
        return sin(radians) * BODY_DEPTH_OFFSET
    }

    private fun clampPan() {
        val panRange = MAX_PAN * ((zoom - 1f) / (MAX_ZOOM - 1f)).coerceIn(0f, 1f)
        panX = panX.coerceIn(-panRange, panRange)
        panY = panY.coerceIn(-panRange, panRange)
    }

    private fun normalizeDegrees(value: Float): Float =
        ((value % 360f) + 360f) % 360f

    private fun Float.dp(): Float = this * resources.displayMetrics.density

    private fun MuscleViewSide.opposite(): MuscleViewSide =
        if (this == MuscleViewSide.FRONT) MuscleViewSide.BACK else MuscleViewSide.FRONT

    companion object {
        private const val TAP_SLOP = 8f
        private const val MIN_ZOOM = 0.88f
        private const val MAX_ZOOM = 1.9f
        private const val MAX_PAN = 180f
        private const val MIN_PROFILE_SCALE = 0.34f
        private const val MIN_PICK_PROFILE_SCALE = 0.48f
        private const val PAN_ZOOM_THRESHOLD = 1.04f
        private const val ROTATE_DOMINANCE = 0.75f
        private const val ROTATION_SENSITIVITY = 0.58f
        private const val BODY_DEPTH_OFFSET = 22f
        private const val FAR_SIDE_MAX_ALPHA = 0.24f

        fun isMappedMuscle(name: String): Boolean = MuscleRegion.isMapped(name)
    }
}
