package com.gymshark.ui.home.profile

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.TextViewCompat
import com.gymshark.R
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Seven real accessible day controls around a decorative loop; 4+3 at large font. */
class TrainingRhythmLayout @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : ViewGroup(context,attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val d get() = resources.displayMetrics.density
    private var grid = false
    private var cell = 0
    private var rowHeight = 0
    private var summaryHeight = 0
    init { setWillNotDraw(false) }
    override fun onFinishInflate() {
        super.onFinishInflate()
        for (i in 0 until min(7,childCount)) {
            (getChildAt(i) as? TextView)?.apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP,14f)
                maxLines = 1
                TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(this, 10, 14, 1, TypedValue.COMPLEX_UNIT_SP)
                setPadding((4*d).toInt(),(8*d).toInt(),(4*d).toInt(),(8*d).toInt())
                clipToOutline = true
                accessibilityTraversalAfter = if (i == 0) R.id.rhythmSummary else getChildAt(i-1).id
            }
        }
    }
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        grid = resources.configuration.fontScale > 1.3f || w < 270*d
        cell = if (grid) ((w-24*d)/4).toInt() else (56*d).toInt()
        rowHeight = 0
        for (i in 0 until min(7,childCount)) {
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(cell,MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec((if (grid) 76*d else 56*d).toInt(),MeasureSpec.EXACTLY))
            rowHeight = maxOf(rowHeight,getChildAt(i).measuredHeight)
        }
        if (childCount > 7) {
            getChildAt(7).measure(MeasureSpec.makeMeasureSpec(if(grid) w else min(w,(140*d).toInt()),MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED))
            summaryHeight = getChildAt(7).measuredHeight
        }
        val height = if(grid) summaryHeight + rowHeight*2 + (24*d).toInt() else min(w,(360*d).toInt())
        setMeasuredDimension(w,resolveSize(height,heightMeasureSpec))
    }
    override fun onLayout(changed: Boolean,l: Int,t: Int,r: Int,b: Int) {
        val w = r-l; val h=b-t
        if (grid) {
            if (childCount > 7) getChildAt(7).layout(0,0,w,summaryHeight)
            for(i in 0 until min(7,childCount)) {
                val row=i/4; val col=i%4
                val count=if(row==0)4 else 3
                val start=(w-(cell*count+(count-1)*8*d))/2
                val x=(start+col*(cell+8*d)).toInt(); val y=summaryHeight+(12*d).toInt()+row*(rowHeight+(8*d).toInt())
                getChildAt(i).layout(x,y,x+cell,y+rowHeight)
            }
        } else {
            val radius=min(w,h)/2f-cell/2f-12*d
            for(i in 0 until min(7,childCount)) {
                val a=Math.toRadians(-90.0+i*360.0/7)
                val x=(w/2f+cos(a)*radius-cell/2).toInt(); val y=(h/2f+sin(a)*radius-cell/2).toInt()
                getChildAt(i).layout(x,y,x+cell,y+cell)
            }
            if(childCount>7) {
                val summary=getChildAt(7)
                summary.layout((w-summary.measuredWidth)/2,(h-summaryHeight)/2,(w+summary.measuredWidth)/2,(h+summaryHeight)/2)
            }
        }
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if(!grid) {
            paint.color=ContextCompat.getColor(context,R.color.repaw_outline); paint.strokeWidth=2*d
            canvas.drawCircle(width/2f,height/2f,min(width,height)/2f-cell/2f-12*d,paint)
        }
    }
    override fun generateDefaultLayoutParams() = LayoutParams(LayoutParams.WRAP_CONTENT,LayoutParams.WRAP_CONTENT)
    override fun generateLayoutParams(attrs: AttributeSet) = LayoutParams(context,attrs)
    override fun onDetachedFromWindow() {
        for(i in 0 until childCount) getChildAt(i).animate().cancel()
        super.onDetachedFromWindow()
    }
}
