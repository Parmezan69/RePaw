package com.gymshark.ui.home.profile

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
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
import androidx.core.content.ContextCompat
import com.gymshark.R
import com.gymshark.domain.models.MuscleRegion
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

class MuscleSelector3DView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var onMuscleClick: ((String) -> Unit)? = null

    private val availableRegions = linkedSetOf<MuscleRegion>()
    private val selectedRegions = linkedSetOf<MuscleRegion>()
    private val projectedRegions = mutableListOf<ProjectedRegion>()
    private val regions = buildRegions()
    private val scaleDetector = ScaleGestureDetector(context, ScaleListener())
    private val gestureDetector = GestureDetector(context, TapListener())

    private val surfacePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }

    private val selectedColor = Color.rgb(255, 58, 48)
    private val selectedFillColor = Color.argb(64, 255, 58, 48)
    private val mutedLineColor = Color.rgb(73, 90, 105)
    private val mutedFillColor = Color.rgb(26, 30, 40)
    private val bodyLineColor = Color.rgb(48, 62, 76)
    private val textColor = ContextCompat.getColor(context, R.color.textSecondary)
    private val activeTextColor = ContextCompat.getColor(context, R.color.textPrimary)

    private var rotationY = 0f
    private var rotationX = 8f
    private var zoom = 1f
    private var lastX = 0f
    private var lastY = 0f
    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private var suppressNextTap = false
    private var resetAnimator: ValueAnimator? = null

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

    fun resetCamera() {
        animateCamera(targetRotationY = 0f, targetRotationX = 8f, targetZoom = 1f)
    }

    fun showBack() {
        animateCamera(targetRotationY = 180f, targetRotationX = 8f, targetZoom = zoom)
    }

    fun showFront() {
        animateCamera(targetRotationY = 0f, targetRotationX = 8f, targetZoom = zoom)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        projectedRegions.clear()

        drawViewportSurface(canvas)

        val transformed = regions
            .filter { it.region in availableRegions }
            .map { it.toProjected(width.toFloat(), height.toFloat(), rotationX, rotationY, zoom) }
            .sortedBy { it.depth }

        drawSkeleton(canvas, transformed)
        transformed.forEach { drawRegion(canvas, it) }
        drawInteractionHint(canvas)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true)
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                resetAnimator?.cancel()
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
                    rotationY = normalizeRotation(rotationY + dx * ROTATION_SPEED)
                    rotationX = (rotationX + dy * ROTATION_SPEED).coerceIn(-28f, 28f)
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
                    pickRegion(event.x, event.y)?.let { region ->
                        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onMuscleClick?.invoke(region.storageName)
                    }
                }
            }

            MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }

    private fun drawViewportSurface(canvas: Canvas) {
        surfacePaint.shader = RadialGradient(
            width * 0.5f,
            height * 0.46f,
            min(width, height) * 0.55f,
            intArrayOf(Color.rgb(21, 25, 34), Color.rgb(10, 10, 16)),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(
            RectF(0f, 0f, width.toFloat(), height.toFloat()),
            20f.dp(),
            20f.dp(),
            surfacePaint
        )
        surfacePaint.shader = null
    }

    private fun drawSkeleton(canvas: Canvas, projected: List<ProjectedRegion>) {
        val points = projected.associate { it.source.region to it.center }
        linePaint.color = bodyLineColor
        linePaint.strokeWidth = 1.4f.dp()
        linePaint.alpha = 185

        fun connect(a: MuscleRegion, b: MuscleRegion) {
            val from = points[a] ?: return
            val to = points[b] ?: return
            canvas.drawLine(from.x, from.y, to.x, to.y, linePaint)
        }

        connect(MuscleRegion.SHOULDERS, MuscleRegion.CHEST)
        connect(MuscleRegion.CHEST, MuscleRegion.ABS)
        connect(MuscleRegion.ABS, MuscleRegion.QUADS)
        connect(MuscleRegion.BACK, MuscleRegion.GLUTES)
        connect(MuscleRegion.BICEPS, MuscleRegion.FOREARMS)
        connect(MuscleRegion.TRICEPS, MuscleRegion.FOREARMS)
        connect(MuscleRegion.QUADS, MuscleRegion.CALVES)
        connect(MuscleRegion.HAMSTRINGS, MuscleRegion.CALVES)
        linePaint.alpha = 255
    }

    private fun drawRegion(canvas: Canvas, item: ProjectedRegion) {
        val selected = item.source.region in selectedRegions
        val visibleAlpha = (0.45f + item.visibility * 0.55f).coerceIn(0.2f, 1f)
        val path = item.path

        surfacePaint.color = if (selected) selectedFillColor else mutedFillColor
        surfacePaint.alpha = if (selected) 150 else (72 * visibleAlpha).toInt()
        canvas.drawPath(path, surfacePaint)

        linePaint.color = if (selected) selectedColor else mutedLineColor
        linePaint.strokeWidth = if (selected) 2.7f.dp() else 1.35f.dp()
        linePaint.alpha = if (selected) 255 else (170 * visibleAlpha).toInt()
        canvas.drawPath(path, linePaint)

        drawWireDetails(canvas, item, selected, visibleAlpha)
        if (selected || item.source.labelAlwaysVisible) {
            drawLabel(canvas, item, selected, visibleAlpha)
        }

        linePaint.alpha = 255
        surfacePaint.alpha = 255
        projectedRegions += item
    }

    private fun drawWireDetails(canvas: Canvas, item: ProjectedRegion, selected: Boolean, visibleAlpha: Float) {
        linePaint.color = if (selected) selectedColor else bodyLineColor
        linePaint.strokeWidth = if (selected) 1.2f.dp() else 0.8f.dp()
        linePaint.alpha = if (selected) 170 else (120 * visibleAlpha).toInt()

        val c = item.center
        val rx = item.radiusX
        val ry = item.radiusY
        canvas.drawLine(c.x - rx * 0.7f, c.y, c.x + rx * 0.7f, c.y, linePaint)
        canvas.drawLine(c.x, c.y - ry * 0.7f, c.x, c.y + ry * 0.7f, linePaint)
        canvas.drawOval(
            RectF(c.x - rx * 0.5f, c.y - ry * 0.22f, c.x + rx * 0.5f, c.y + ry * 0.22f),
            linePaint
        )
    }

    private fun drawLabel(canvas: Canvas, item: ProjectedRegion, selected: Boolean, visibleAlpha: Float) {
        textPaint.textSize = 10.5f.dp()
        textPaint.color = if (selected) activeTextColor else textColor
        textPaint.alpha = if (selected) 255 else (150 * visibleAlpha).toInt()
        val y = item.center.y + item.radiusY + 13f.dp()
        canvas.drawText(item.source.region.displayName, item.center.x, y, textPaint)
        textPaint.alpha = 255
    }

    private fun drawInteractionHint(canvas: Canvas) {
        hintPaint.textSize = 10.5f.dp()
        hintPaint.color = textColor
        hintPaint.alpha = 135
        canvas.drawText("Drag to rotate  /  Pinch to zoom  /  Double tap to reset", width * 0.5f, height - 16f.dp(), hintPaint)
        hintPaint.alpha = 255
    }

    private fun pickRegion(x: Float, y: Float): MuscleRegion? {
        return projectedRegions
            .asReversed()
            .filter { it.source.region in availableRegions }
            .minByOrNull { distance(x, y, it.center.x, it.center.y) / max(1f, it.pickRadius) }
            ?.takeIf { distance(x, y, it.center.x, it.center.y) <= it.pickRadius }
            ?.source
            ?.region
    }

    private fun animateCamera(targetRotationY: Float, targetRotationX: Float, targetZoom: Float) {
        val startY = rotationY
        val startX = rotationX
        val startZoom = zoom
        resetAnimator?.cancel()
        resetAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 240L
            interpolator = DecelerateInterpolator()
            addUpdateListener { animator ->
                val t = animator.animatedValue as Float
                rotationY = lerpAngle(startY, targetRotationY, t)
                rotationX = lerp(startX, targetRotationX, t)
                zoom = lerp(startZoom, targetZoom, t)
                invalidate()
            }
            start()
        }
    }

    private inner class ScaleListener : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            zoom = (zoom * detector.scaleFactor).coerceIn(MIN_ZOOM, MAX_ZOOM)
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

    private fun MuscleSource.toProjected(
        viewWidth: Float,
        viewHeight: Float,
        rotationX: Float,
        rotationY: Float,
        zoom: Float
    ): ProjectedRegion {
        val centerPoint = project(center, viewWidth, viewHeight, rotationX, rotationY, zoom)
        val rightPoint = project(Vec3(center.x + radius.x, center.y, center.z), viewWidth, viewHeight, rotationX, rotationY, zoom)
        val bottomPoint = project(Vec3(center.x, center.y - radius.y, center.z), viewWidth, viewHeight, rotationX, rotationY, zoom)
        val depthPoint = rotate(center, rotationX, rotationY)
        val normalPoint = rotate(Vec3(normal.x, normal.y, normal.z), rotationX, rotationY)
        val visibility = ((normalPoint.z + 1f) * 0.5f).coerceIn(0f, 1f)
        val radiusX = max(14f.dp(), abs(rightPoint.x - centerPoint.x))
        val radiusY = max(12f.dp(), abs(bottomPoint.y - centerPoint.y))
        val path = roundedDiamond(centerPoint, radiusX, radiusY, skew = depthPoint.x * 0.06f)

        return ProjectedRegion(
            source = this,
            center = centerPoint,
            radiusX = radiusX,
            radiusY = radiusY,
            depth = depthPoint.z,
            visibility = visibility,
            pickRadius = max(radiusX, radiusY) * 1.08f,
            path = path
        )
    }

    private fun project(point: Vec3, viewWidth: Float, viewHeight: Float, rotationX: Float, rotationY: Float, zoom: Float): Vec2 {
        val rotated = rotate(point, rotationX, rotationY)
        val perspective = CAMERA_DISTANCE / (CAMERA_DISTANCE - rotated.z)
        val scale = min(viewWidth, viewHeight) * 0.43f * zoom * perspective
        return Vec2(
            x = viewWidth * 0.5f + rotated.x * scale,
            y = viewHeight * 0.51f - rotated.y * scale
        )
    }

    private fun Float.dp(): Float = this * resources.displayMetrics.density

    companion object {
        private const val ROTATION_SPEED = 0.45f
        private const val TAP_SLOP = 8f
        private const val MIN_ZOOM = 0.78f
        private const val MAX_ZOOM = 1.75f
        private const val CAMERA_DISTANCE = 5.2f

        fun isMappedMuscle(name: String): Boolean = MuscleRegion.isMapped(name)
    }
}

private data class MuscleSource(
    val region: MuscleRegion,
    val center: Vec3,
    val radius: Vec3,
    val normal: Vec3,
    val labelAlwaysVisible: Boolean = false
)

private data class ProjectedRegion(
    val source: MuscleSource,
    val center: Vec2,
    val radiusX: Float,
    val radiusY: Float,
    val depth: Float,
    val visibility: Float,
    val pickRadius: Float,
    val path: Path
)

private data class Vec3(val x: Float, val y: Float, val z: Float)
private data class Vec2(val x: Float, val y: Float)

private fun buildRegions(): List<MuscleSource> = listOf(
    MuscleSource(MuscleRegion.CHEST, Vec3(0f, 0.64f, 0.27f), Vec3(0.34f, 0.18f, 0.1f), Vec3(0f, 0f, 1f), true),
    MuscleSource(MuscleRegion.BACK, Vec3(0f, 0.56f, -0.29f), Vec3(0.38f, 0.36f, 0.1f), Vec3(0f, 0f, -1f), true),
    MuscleSource(MuscleRegion.SHOULDERS, Vec3(-0.43f, 0.82f, 0.02f), Vec3(0.16f, 0.14f, 0.14f), Vec3(-0.35f, 0f, 0.65f)),
    MuscleSource(MuscleRegion.SHOULDERS, Vec3(0.43f, 0.82f, 0.02f), Vec3(0.16f, 0.14f, 0.14f), Vec3(0.35f, 0f, 0.65f)),
    MuscleSource(MuscleRegion.BICEPS, Vec3(-0.58f, 0.43f, 0.18f), Vec3(0.09f, 0.26f, 0.08f), Vec3(-0.2f, 0f, 1f)),
    MuscleSource(MuscleRegion.BICEPS, Vec3(0.58f, 0.43f, 0.18f), Vec3(0.09f, 0.26f, 0.08f), Vec3(0.2f, 0f, 1f)),
    MuscleSource(MuscleRegion.TRICEPS, Vec3(-0.58f, 0.43f, -0.18f), Vec3(0.09f, 0.26f, 0.08f), Vec3(-0.2f, 0f, -1f)),
    MuscleSource(MuscleRegion.TRICEPS, Vec3(0.58f, 0.43f, -0.18f), Vec3(0.09f, 0.26f, 0.08f), Vec3(0.2f, 0f, -1f)),
    MuscleSource(MuscleRegion.FOREARMS, Vec3(-0.67f, 0.05f, 0.02f), Vec3(0.08f, 0.27f, 0.07f), Vec3(-0.35f, 0f, 0.2f)),
    MuscleSource(MuscleRegion.FOREARMS, Vec3(0.67f, 0.05f, 0.02f), Vec3(0.08f, 0.27f, 0.07f), Vec3(0.35f, 0f, 0.2f)),
    MuscleSource(MuscleRegion.ABS, Vec3(0f, 0.23f, 0.28f), Vec3(0.22f, 0.28f, 0.08f), Vec3(0f, 0f, 1f), true),
    MuscleSource(MuscleRegion.OBLIQUES, Vec3(-0.27f, 0.22f, 0.18f), Vec3(0.1f, 0.26f, 0.08f), Vec3(-0.35f, 0f, 0.8f)),
    MuscleSource(MuscleRegion.OBLIQUES, Vec3(0.27f, 0.22f, 0.18f), Vec3(0.1f, 0.26f, 0.08f), Vec3(0.35f, 0f, 0.8f)),
    MuscleSource(MuscleRegion.GLUTES, Vec3(-0.17f, -0.14f, -0.26f), Vec3(0.18f, 0.16f, 0.1f), Vec3(-0.2f, 0f, -1f), true),
    MuscleSource(MuscleRegion.GLUTES, Vec3(0.17f, -0.14f, -0.26f), Vec3(0.18f, 0.16f, 0.1f), Vec3(0.2f, 0f, -1f), true),
    MuscleSource(MuscleRegion.QUADS, Vec3(-0.16f, -0.52f, 0.16f), Vec3(0.13f, 0.38f, 0.1f), Vec3(0f, 0f, 1f)),
    MuscleSource(MuscleRegion.QUADS, Vec3(0.16f, -0.52f, 0.16f), Vec3(0.13f, 0.38f, 0.1f), Vec3(0f, 0f, 1f)),
    MuscleSource(MuscleRegion.HAMSTRINGS, Vec3(-0.16f, -0.52f, -0.16f), Vec3(0.13f, 0.38f, 0.1f), Vec3(0f, 0f, -1f)),
    MuscleSource(MuscleRegion.HAMSTRINGS, Vec3(0.16f, -0.52f, -0.16f), Vec3(0.13f, 0.38f, 0.1f), Vec3(0f, 0f, -1f)),
    MuscleSource(MuscleRegion.CALVES, Vec3(-0.16f, -1.04f, -0.02f), Vec3(0.1f, 0.29f, 0.09f), Vec3(0f, 0f, -0.2f)),
    MuscleSource(MuscleRegion.CALVES, Vec3(0.16f, -1.04f, -0.02f), Vec3(0.1f, 0.29f, 0.09f), Vec3(0f, 0f, -0.2f))
)

private fun rotate(point: Vec3, rotationX: Float, rotationY: Float): Vec3 {
    val ry = Math.toRadians(rotationY.toDouble())
    val rx = Math.toRadians(rotationX.toDouble())
    val cosY = cos(ry).toFloat()
    val sinY = sin(ry).toFloat()
    val cosX = cos(rx).toFloat()
    val sinX = sin(rx).toFloat()

    val x1 = point.x * cosY + point.z * sinY
    val z1 = -point.x * sinY + point.z * cosY
    val y2 = point.y * cosX - z1 * sinX
    val z2 = point.y * sinX + z1 * cosX
    return Vec3(x1, y2, z2)
}

private fun roundedDiamond(center: Vec2, radiusX: Float, radiusY: Float, skew: Float): Path =
    Path().apply {
        moveTo(center.x, center.y - radiusY)
        cubicTo(center.x + radiusX * 0.65f + skew, center.y - radiusY, center.x + radiusX + skew, center.y - radiusY * 0.45f, center.x + radiusX + skew, center.y)
        cubicTo(center.x + radiusX + skew, center.y + radiusY * 0.45f, center.x + radiusX * 0.65f + skew, center.y + radiusY, center.x, center.y + radiusY)
        cubicTo(center.x - radiusX * 0.65f + skew, center.y + radiusY, center.x - radiusX + skew, center.y + radiusY * 0.45f, center.x - radiusX + skew, center.y)
        cubicTo(center.x - radiusX + skew, center.y - radiusY * 0.45f, center.x - radiusX * 0.65f + skew, center.y - radiusY, center.x, center.y - radiusY)
        close()
    }

private fun normalizeRotation(value: Float): Float {
    var result = value % 360f
    if (result < -180f) result += 360f
    if (result > 180f) result -= 360f
    return result
}

private fun lerp(start: Float, end: Float, t: Float): Float = start + (end - start) * t

private fun lerpAngle(start: Float, end: Float, t: Float): Float {
    var diff = (end - start) % 360f
    if (diff > 180f) diff -= 360f
    if (diff < -180f) diff += 360f
    return normalizeRotation(start + diff * t)
}

private fun distance(x1: Float, y1: Float, x2: Float, y2: Float): Float {
    val dx = x1 - x2
    val dy = y1 - y2
    return sqrt(dx * dx + dy * dy)
}
