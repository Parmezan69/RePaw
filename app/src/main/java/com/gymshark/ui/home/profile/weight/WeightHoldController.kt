package com.gymshark.ui.home.profile.weight

import android.annotation.SuppressLint
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.hypot

/** A bounded, cancellable repeat gesture. Does not read MotionEvent pressure. */
class WeightHoldController(private val view: View, private val scope: CoroutineScope, private val step: () -> Unit) {
    private var job: Job? = null
    private var active = false
    private var repeating = false
    private var x = 0f
    private var y = 0f
    private var pointer = -1
    private val slop = ViewConfiguration.get(view.context).scaledTouchSlop
    private val attachListener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) = Unit
        override fun onViewDetachedFromWindow(v: View) = stop()
    }

    @SuppressLint("ClickableViewAccessibility")
    private val touchListener = View.OnTouchListener { _, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!view.isEnabled) return@OnTouchListener false
                stop()
                active = true; repeating = false
                pointer = event.getPointerId(0); x = event.x; y = event.y
                view.isPressed = true
                val start = SystemClock.uptimeMillis()
                job = scope.launch {
                    delay(WeightHoldTiming.START_DELAY)
                    if (!active) return@launch
                    repeating = true
                    view.parent?.requestDisallowInterceptTouchEvent(true)
                    while (isActive && active && view.isEnabled) {
                        step()
                        delay(WeightHoldTiming.intervalMillis(SystemClock.uptimeMillis() - start))
                    }
                }
                true
            }
            MotionEvent.ACTION_MOVE -> {
                val i = event.findPointerIndex(pointer)
                if (i < 0 || (!repeating && hypot(event.getX(i)-x,event.getY(i)-y) > slop) ||
                    event.getX(i) !in 0f..view.width.toFloat() || event.getY(i) !in 0f..view.height.toFloat()) stop()
                true
            }
            MotionEvent.ACTION_UP -> {
                val click = active && !repeating
                stop()
                if (click) view.performClick()
                true
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_OUTSIDE -> { stop(); true }
            else -> false
        }
    }

    init {
        view.isClickable = true; view.isFocusable = true
        view.setOnClickListener { if (view.isEnabled) step() }
        view.setOnTouchListener(touchListener)
        view.addOnAttachStateChangeListener(attachListener)
    }

    fun stop() {
        active = false; repeating = false; pointer = -1
        job?.cancel(); job = null
        view.isPressed = false
        view.parent?.requestDisallowInterceptTouchEvent(false)
    }
    fun detach() {
        stop()
        view.setOnTouchListener(null); view.setOnClickListener(null)
        view.removeOnAttachStateChangeListener(attachListener)
    }
}
