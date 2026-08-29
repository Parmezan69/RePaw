package com.gymshark.ui.home.onboarding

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
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import com.google.android.material.button.MaterialButton
import com.gymshark.R
import kotlin.math.max
import kotlin.math.min

class CoachMarkTourOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    data class State(
        val target: View,
        val title: String,
        val body: String,
        val index: Int,
        val total: Int,
        val previousEnabled: Boolean,
        val nextLabel: String,
        val onPrevious: () -> Unit,
        val onNext: () -> Unit,
        val onSkip: () -> Unit
    )

    private val targetRect = RectF()
    private val targetPadding = 8.dp
    private val bubbleGap = 12.dp
    private val screenMargin = 16.dp
    private val bottomChromeClearance = 112.dp
    private val spotlightRadius = 22.dp.toFloat()

    private var state: State? = null

    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(196, 0, 0, 0)
    }
    private val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.dp.toFloat()
        color = ContextCompat.getColor(context, R.color.trainingAction)
    }

    private val counterView = TextView(context).apply {
        setTextColor(ContextCompat.getColor(context, R.color.trainingAction))
        textSize = 11f
        setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private val titleView = TextView(context).apply {
        setTextColor(ContextCompat.getColor(context, R.color.textPrimary))
        textSize = 17f
        setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private val bodyView = TextView(context).apply {
        setTextColor(ContextCompat.getColor(context, R.color.textSecondary))
        textSize = 14f
        setLineSpacing(2.dp.toFloat(), 1f)
    }

    private val previousButton = MaterialButton(context).apply {
        text = context.getString(R.string.tour_previous)
        minHeight = 0
        minimumHeight = 0
        insetTop = 0
        insetBottom = 0
        setAllCaps(false)
        setPadding(12.dp, 0, 12.dp, 0)
        setTextColor(ContextCompat.getColor(context, R.color.trainingAction))
        background = GradientDrawable().apply {
            cornerRadius = 18.dp.toFloat()
            setColor(Color.TRANSPARENT)
            setStroke(1.dp, ContextCompat.getColor(context, R.color.trainingAction))
        }
        setOnClickListener { state?.onPrevious?.invoke() }
    }

    private val skipButton = MaterialButton(context).apply {
        text = context.getString(R.string.tour_skip)
        minHeight = 0
        minimumHeight = 0
        insetTop = 0
        insetBottom = 0
        setAllCaps(false)
        setPadding(10.dp, 0, 10.dp, 0)
        setTextColor(ContextCompat.getColor(context, R.color.textSecondary))
        background = GradientDrawable().apply {
            cornerRadius = 18.dp.toFloat()
            setColor(Color.TRANSPARENT)
        }
        setOnClickListener { state?.onSkip?.invoke() }
    }

    private val nextButton = MaterialButton(context).apply {
        minHeight = 0
        minimumHeight = 0
        insetTop = 0
        insetBottom = 0
        setAllCaps(false)
        setPadding(16.dp, 0, 16.dp, 0)
        setTextColor(ContextCompat.getColor(context, R.color.trainingOnAction))
        background = GradientDrawable().apply {
            cornerRadius = 18.dp.toFloat()
            setColor(ContextCompat.getColor(context, R.color.trainingAction))
        }
        setOnClickListener { state?.onNext?.invoke() }
    }

    private val bubbleView = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(16.dp, 14.dp, 16.dp, 14.dp)
        background = GradientDrawable().apply {
            cornerRadius = 18.dp.toFloat()
            setColor(ContextCompat.getColor(context, R.color.surfaceCard))
            setStroke(1.dp, ContextCompat.getColor(context, R.color.strokeSubtle))
        }
        elevation = 12.dp.toFloat()
        addView(counterView)
        addView(
            titleView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 6.dp
            }
        )
        addView(
            bodyView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 6.dp
            }
        )
        addView(
            LinearLayout(context).apply {
                gravity = Gravity.END
                orientation = LinearLayout.HORIZONTAL
                addView(previousButton, LinearLayout.LayoutParams(98.dp, 40.dp))
                addView(
                    skipButton,
                    LinearLayout.LayoutParams(82.dp, 40.dp).apply {
                        marginStart = 8.dp
                    }
                )
                addView(
                    nextButton,
                    LinearLayout.LayoutParams(98.dp, 40.dp).apply {
                        marginStart = 8.dp
                    }
                )
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 14.dp
            }
        )
    }

    val backBlocker = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() = Unit
    }

    init {
        setWillNotDraw(false)
        isClickable = true
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        ViewCompat.setElevation(this, 80.dp.toFloat())
        addView(bubbleView)
    }

    fun render(nextState: State) {
        state = nextState
        counterView.text = context.getString(
            R.string.tour_step_counter,
            nextState.index + 1,
            nextState.total
        )
        titleView.text = nextState.title
        bodyView.text = nextState.body
        previousButton.isEnabled = nextState.previousEnabled
        previousButton.alpha = if (nextState.previousEnabled) 1f else 0.45f
        nextButton.text = nextState.nextLabel
        post { updateTargetAndBubble() }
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

    override fun onTouchEvent(event: MotionEvent): Boolean = true

    fun removeFromParent() {
        state = null
        backBlocker.remove()
        (parent as? ViewGroup)?.removeView(this)
    }

    private fun updateTargetAndBubble() {
        if (width == 0 || height == 0) return
        val target = state?.target ?: return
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

        val bubbleWidth = min(342.dp, maxBubbleWidth)
        bubbleView.measure(
            MeasureSpec.makeMeasureSpec(bubbleWidth, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        )
        val bubbleHeight = bubbleView.measuredHeight
        val belowTop = targetRect.bottom.toInt() + bubbleGap
        val aboveTop = targetRect.top.toInt() - bubbleGap - bubbleHeight
        val usableBottom = (height - screenMargin - bottomChromeClearance).coerceAtLeast(screenMargin)
        val top = when {
            belowTop + bubbleHeight <= usableBottom -> belowTop
            aboveTop >= screenMargin -> aboveTop
            else -> usableBottom - bubbleHeight
        }.coerceAtLeast(screenMargin)
        val left = (targetRect.centerX().toInt() - bubbleWidth / 2)
            .coerceIn(screenMargin, max(screenMargin, width - screenMargin - bubbleWidth))

        bubbleView.layoutParams = LayoutParams(bubbleWidth, LayoutParams.WRAP_CONTENT).apply {
            leftMargin = left
            topMargin = top
        }
    }

    private val Int.dp: Int
        get() = (this * resources.displayMetrics.density).toInt()
}
