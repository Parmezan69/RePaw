package com.gymshark.ui.home.onboarding

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.*
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import com.google.android.material.button.MaterialButton
import com.gymshark.R
import kotlin.math.max
import kotlin.math.min

class CoachMarkTourOverlayView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {
    data class State(
        val target: View, val title: String, val body: String,
        val index: Int, val total: Int, val previousEnabled: Boolean,
        val nextLabel: String, val onPrevious: () -> Unit,
        val onNext: () -> Unit, val onSkip: () -> Unit
    )

    private var state: State? = null
    private val targetRect = RectF()
    private val hiddenSiblings = mutableMapOf<View, Int>()
    private val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(196, 0, 0, 0) }
    private val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.dp.toFloat()
        color = color(R.color.repaw_primary)
    }
    private fun text(size: Float, textColor: Int, bold: Boolean = false) = TextView(context).apply {
        textSize = size
        setTextColor(color(textColor))
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }
    private val counterView = text(14f, R.color.repaw_primary, true)
    private val titleView = text(20f, R.color.repaw_text, true)
    private val bodyView = text(16f, R.color.repaw_text_secondary).apply { setLineSpacing(2.dp.toFloat(), 1f) }
    private fun action(primary: Boolean) = MaterialButton(context).apply {
        minimumHeight = if (primary) 56.dp else 48.dp
        minHeight = minimumHeight
        insetTop = 0
        insetBottom = 0
        textSize = 16f
        setAllCaps(false)
        setPadding(16.dp, 12.dp, 16.dp, 12.dp)
        cornerRadius = 16.dp
        backgroundTintList = ColorStateList.valueOf(color(if (primary) R.color.repaw_primary else R.color.repaw_primary_container))
        setTextColor(color(if (primary) R.color.repaw_on_primary else R.color.repaw_primary))
    }
    private val previousButton = action(false).apply {
        setText(R.string.tour_previous)
        setOnClickListener { dispatchAction { it.onPrevious() } }
    }
    private val skipButton = action(false).apply {
        setText(R.string.tour_skip)
        setOnClickListener { dispatchAction { it.onSkip() } }
    }
    private val nextButton = action(true).apply { setOnClickListener { dispatchAction { it.onNext() } } }

    private fun dispatchAction(action: (State) -> Unit) {
        val current = state ?: return
        if (!current.target.isAttachedToWindow) return
        state = null
        nextButton.isEnabled = false
        previousButton.isEnabled = false
        skipButton.isEnabled = false
        action(current)
    }
    private val bubbleView = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(20.dp, 20.dp, 20.dp, 20.dp)
        addView(counterView)
        addView(titleView, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8.dp })
        addView(bodyView, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8.dp })
        addView(nextButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 20.dp })
        addView(previousButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8.dp })
        addView(skipButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8.dp })
    }
    private val bubbleScroll = NestedScrollView(context).apply {
        isFillViewport = false
        clipToPadding = false
        background = GradientDrawable().apply {
            cornerRadius = 20.dp.toFloat()
            setColor(color(R.color.repaw_surface))
            setStroke(1.dp, color(R.color.repaw_outline))
        }
        clipToOutline = true
        elevation = 8.dp.toFloat()
        addView(bubbleView)
    }
    val backBlocker = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() = Unit
    }
    private val scrollListener = ViewTreeObserver.OnScrollChangedListener { updateTargetAndBubble() }

    init {
        setWillNotDraw(false)
        isClickable = true
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        ViewCompat.setAccessibilityHeading(titleView, true)
        ViewCompat.setElevation(this, 80.dp.toFloat())
        addView(bubbleScroll)
    }

    fun render(nextState: State) {
        val changed = state?.index != nextState.index
        state = nextState
        nextButton.isEnabled = true
        skipButton.isEnabled = true
        counterView.text = context.getString(R.string.tour_step_counter, nextState.index + 1, nextState.total)
        titleView.text = nextState.title
        bodyView.text = nextState.body
        previousButton.isEnabled = nextState.previousEnabled
        previousButton.alpha = if (nextState.previousEnabled) 1f else 0.45f
        nextButton.text = nextState.nextLabel
        ViewCompat.setAccessibilityPaneTitle(this, nextState.title)
        if (changed) bubbleScroll.scrollTo(0, 0)
        post {
            if (state !== nextState || !isAttachedToWindow) return@post
            nextState.target.requestRectangleOnScreen(
                Rect(0, 0, nextState.target.width, min(nextState.target.height, 120.dp)), true
            )
            updateTargetAndBubble()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        (parent as? ViewGroup)?.let { group ->
            for (index in 0 until group.childCount) {
                val child = group.getChildAt(index)
                if (child !== this) {
                    hiddenSiblings[child] = child.importantForAccessibility
                    child.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                }
            }
        }
        viewTreeObserver.addOnScrollChangedListener(scrollListener)
        post { updateTargetAndBubble() }
    }

    override fun onDetachedFromWindow() {
        if (viewTreeObserver.isAlive) viewTreeObserver.removeOnScrollChangedListener(scrollListener)
        hiddenSiblings.forEach { (view, value) -> view.importantForAccessibility = value }
        hiddenSiblings.clear()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateTargetAndBubble()
    }

    override fun onDraw(canvas: Canvas) {
        val checkpoint = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)
        if (!targetRect.isEmpty) canvas.drawRoundRect(targetRect, 20.dp.toFloat(), 20.dp.toFloat(), clearPaint)
        canvas.restoreToCount(checkpoint)
        if (!targetRect.isEmpty) canvas.drawRoundRect(targetRect, 20.dp.toFloat(), 20.dp.toFloat(), ringPaint)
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
        val visible = Rect()
        val origin = IntArray(2)
        getLocationOnScreen(origin)
        if (target.getGlobalVisibleRect(visible)) {
            targetRect.set(
                (visible.left - origin[0] - 8.dp).coerceAtLeast(0).toFloat(),
                (visible.top - origin[1] - 8.dp).coerceAtLeast(0).toFloat(),
                (visible.right - origin[0] + 8.dp).coerceAtMost(width).toFloat(),
                (visible.bottom - origin[1] + 8.dp).coerceAtMost(height).toFloat()
            )
        } else targetRect.setEmpty()
        positionBubble()
        invalidate()
    }

    private fun positionBubble() {
        val bars = ViewCompat.getRootWindowInsets(this)?.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
        )
        val safeTop = max(16.dp, (bars?.top ?: 0) + 16.dp)
        val safeBottom = height - (bars?.bottom ?: 0) - 16.dp
        val bubbleWidth = min(400.dp, width - 32.dp).coerceAtLeast(1)
        val available = (safeBottom - safeTop).coerceAtLeast(1)
        bubbleScroll.measure(
            MeasureSpec.makeMeasureSpec(bubbleWidth, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(available, MeasureSpec.AT_MOST)
        )
        val bubbleHeight = bubbleScroll.measuredHeight
        val below = targetRect.bottom.toInt() + 12.dp
        val above = targetRect.top.toInt() - 12.dp - bubbleHeight
        val top = when {
            !targetRect.isEmpty && below + bubbleHeight <= safeBottom -> max(safeTop, below)
            !targetRect.isEmpty && above >= safeTop -> above
            else -> safeTop
        }
        val left = ((width - bubbleWidth) / 2).coerceAtLeast(0)
        val current = bubbleScroll.layoutParams as? LayoutParams
        if (current?.width != bubbleWidth || current.height != bubbleHeight || current.leftMargin != left || current.topMargin != top) {
            bubbleScroll.layoutParams = LayoutParams(bubbleWidth, bubbleHeight).apply {
                leftMargin = left
                topMargin = top
            }
        }
    }

    private fun color(id: Int) = ContextCompat.getColor(context, id)
    private val Int.dp: Int get() = (this * resources.displayMetrics.density).toInt()
}
