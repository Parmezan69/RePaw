package com.gymshark.ui.home

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import com.google.android.material.button.MaterialButton
import com.gymshark.R
import kotlin.math.max
import kotlin.math.min

class CoachMarkOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    private val targetRect = RectF()
    private val targetPadding = 8.dp
    private val bubbleGap = 12.dp
    private val screenMargin = 16.dp
    private val spotlightRadius = 22.dp.toFloat()

    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(190, 0, 0, 0)
    }
    private val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.dp.toFloat()
        color = ContextCompat.getColor(context, R.color.trainingAction)
    }

    private val messageView = TextView(context).apply {
        setTextColor(ContextCompat.getColor(context, R.color.textPrimary))
        textSize = 15f
        setLineSpacing(2.dp.toFloat(), 1f)
        gravity = Gravity.START
    }

    private val dismissButton = MaterialButton(context).apply {
        text = context.getString(R.string.home_coach_mark_dismiss)
        minHeight = 0
        minimumHeight = 0
        insetTop = 0
        insetBottom = 0
        setPadding(16.dp, 0, 16.dp, 0)
        setTextColor(ContextCompat.getColor(context, R.color.trainingOnAction))
        background = GradientDrawable().apply {
            cornerRadius = 18.dp.toFloat()
            setColor(ContextCompat.getColor(context, R.color.trainingAction))
        }
        setOnClickListener { dismiss() }
    }

    private val bubbleView = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(16.dp, 14.dp, 16.dp, 14.dp)
        background = GradientDrawable().apply {
            cornerRadius = 18.dp.toFloat()
            setColor(ContextCompat.getColor(context, R.color.surfaceCard))
            setStroke(1.dp, ContextCompat.getColor(context, R.color.strokeSubtle))
        }
        elevation = 10.dp.toFloat()
        addView(
            messageView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )
        addView(
            dismissButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                40.dp
            ).apply {
                topMargin = 12.dp
                gravity = Gravity.END
            }
        )
    }

    private var targetView: View? = null
    private var onDismissed: (() -> Unit)? = null

    init {
        setWillNotDraw(false)
        isClickable = true
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        ViewCompat.setElevation(this, 40.dp.toFloat())
        addView(bubbleView)
    }

    fun bind(
        target: View,
        message: String,
        onDismissed: () -> Unit
    ) {
        targetView = target
        this.onDismissed = onDismissed
        messageView.text = message
        updateTargetAndBubble()
    }

    fun removeWithoutDismissCallback() {
        onDismissed = null
        removeFromParent()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        post { updateTargetAndBubble() }
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        updateTargetAndBubble()
    }

    override fun onDraw(canvas: Canvas) {
        val checkpoint = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)
        if (!targetRect.isEmpty) {
            canvas.drawRoundRect(targetRect, spotlightRadius, spotlightRadius, clearPaint)
        }
        canvas.restoreToCount(checkpoint)

        if (!targetRect.isEmpty) {
            canvas.drawRoundRect(targetRect, spotlightRadius, spotlightRadius, ringPaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            val tappedTarget = targetRect.contains(event.x, event.y)
            dismiss(performTargetClick = tappedTarget)
        }
        return true
    }

    fun dismiss(performTargetClick: Boolean = false) {
        val target = targetView
        val callback = onDismissed
        onDismissed = null
        targetView = null
        removeFromParent()
        callback?.invoke()
        if (performTargetClick) {
            target?.post { target.performClick() }
        }
    }

    private fun updateTargetAndBubble() {
        if (width == 0 || height == 0) return
        val target = targetView ?: return
        if (!target.isAttachedToWindow || target.width == 0 || target.height == 0) return

        val overlayLocation = IntArray(2)
        val targetLocation = IntArray(2)
        getLocationOnScreen(overlayLocation)
        target.getLocationOnScreen(targetLocation)

        targetRect.set(
            (targetLocation[0] - overlayLocation[0] - targetPadding).toFloat(),
            (targetLocation[1] - overlayLocation[1] - targetPadding).toFloat(),
            (targetLocation[0] - overlayLocation[0] + target.width + targetPadding).toFloat(),
            (targetLocation[1] - overlayLocation[1] + target.height + targetPadding).toFloat()
        )
        targetRect.left = max(0f, targetRect.left)
        targetRect.top = max(0f, targetRect.top)
        targetRect.right = min(width.toFloat(), targetRect.right)
        targetRect.bottom = min(height.toFloat(), targetRect.bottom)

        positionBubble()
        invalidate()
    }

    private fun positionBubble() {
        val maxBubbleWidth = width - screenMargin * 2
        if (maxBubbleWidth <= 0) return

        val bubbleWidth = min(320.dp, maxBubbleWidth)
        bubbleView.measure(
            MeasureSpec.makeMeasureSpec(bubbleWidth, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        )
        val bubbleHeight = bubbleView.measuredHeight
        val belowTop = targetRect.bottom.toInt() + bubbleGap
        val aboveTop = targetRect.top.toInt() - bubbleGap - bubbleHeight
        val top = when {
            belowTop + bubbleHeight <= height - screenMargin -> belowTop
            aboveTop >= screenMargin -> aboveTop
            else -> height - screenMargin - bubbleHeight
        }.coerceAtLeast(screenMargin)
        val left = (targetRect.centerX().toInt() - bubbleWidth / 2)
            .coerceIn(screenMargin, max(screenMargin, width - screenMargin - bubbleWidth))

        bubbleView.layoutParams = LayoutParams(bubbleWidth, LayoutParams.WRAP_CONTENT).apply {
            leftMargin = left
            topMargin = top
        }
    }

    private fun removeFromParent() {
        (parent as? ViewGroup)?.removeView(this)
    }

    private val Int.dp: Int
        get() = (this * resources.displayMetrics.density).toInt()
}
