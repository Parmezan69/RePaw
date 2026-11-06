package com.gymshark.ui.home.profile.muscleselector

import android.content.Context
import android.graphics.Color
import android.opengl.GLES20.*
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Parcelable
import android.os.Parcel
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat.AccessibilityActionCompat
import com.gymshark.R
import com.gymshark.domain.models.MuscleRegion
import java.nio.ByteBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs

/** One offline atlas, shared by every training group. No WebView, remote content or render loop. */
class MuscleAtlasView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    GLSurfaceView(context, attrs) {
    var onRegionTapped: ((MuscleRegion) -> Unit)? = null
    var onModelReady: ((Boolean) -> Unit)? = null
    @Volatile var modelReady = false
        private set
    @Volatile var yaw = 0f
        private set
    @Volatile private var pitch = 0f
    @Volatile private var selected = emptySet<MuscleRegion>()
    private val atlasRenderer = AtlasRenderer()
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false
    private val slop = ViewConfiguration.get(context).scaledTouchSlop

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        preserveEGLContextOnPause = true
        setRenderer(atlasRenderer)
        renderMode = RENDERMODE_WHEN_DIRTY
        isFocusable = true
        contentDescription = context.getString(R.string.atlas_accessibility)
        ViewCompat.replaceAccessibilityAction(this, AccessibilityActionCompat.ACTION_SCROLL_FORWARD,
            context.getString(R.string.atlas_rotate_right)) { _, _ -> face(yaw + 45f); true }
        ViewCompat.replaceAccessibilityAction(this, AccessibilityActionCompat.ACTION_SCROLL_BACKWARD,
            context.getString(R.string.atlas_rotate_left)) { _, _ -> face(yaw - 45f); true }
    }

    fun highlight(regions: Set<MuscleRegion>) {
        selected = regions.toSet()
        contentDescription = context.getString(R.string.atlas_accessibility) + ". " +
            regions.joinToString { it.displayName }
        requestRender()
    }

    fun face(degrees: Float) {
        yaw = degrees % 360f
        pitch = 0f
        requestRender()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x; downY = event.y
                lastX = event.x; lastY = event.y
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - downX
                val dy = event.y - downY
                if (!dragging && abs(dx) > slop && abs(dx) > abs(dy)) {
                    dragging = true
                    parent.requestDisallowInterceptTouchEvent(true)
                }
                if (dragging) {
                    yaw = (yaw + (event.x - lastX) * 0.65f) % 360f
                    pitch = (pitch + (event.y - lastY) * 0.25f).coerceIn(-20f, 20f)
                    requestRender()
                }
                lastX = event.x; lastY = event.y
            }
            MotionEvent.ACTION_UP -> {
                parent.requestDisallowInterceptTouchEvent(false)
                if (!dragging && abs(event.x - downX) < slop && abs(event.y - downY) < slop) {
                    val x = event.x.toInt(); val y = event.y.toInt()
                    queueEvent { atlasRenderer.pick(x, y) }
                    requestRender()
                    performClick()
                }
                dragging = false
            }
            MotionEvent.ACTION_CANCEL -> {
                dragging = false
                parent.requestDisallowInterceptTouchEvent(false)
            }
        }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); return true }

    override fun onSaveInstanceState(): Parcelable = SavedState(super.onSaveInstanceState()).also {
        it.yaw = yaw; it.pitch = pitch
    }
    override fun onRestoreInstanceState(state: Parcelable?) {
        if (state !is SavedState) { super.onRestoreInstanceState(state); return }
        super.onRestoreInstanceState(state.superState)
        yaw = state.yaw; pitch = state.pitch
        requestRender()
    }
    private class SavedState : BaseSavedState {
        var yaw = 0f
        var pitch = 0f
        constructor(state: Parcelable?) : super(state)
        constructor(parcel: Parcel) : super(parcel) { yaw = parcel.readFloat(); pitch = parcel.readFloat() }
        override fun writeToParcel(out: Parcel, flags: Int) {
            super.writeToParcel(out, flags); out.writeFloat(yaw); out.writeFloat(pitch)
        }
        companion object {
            @JvmField val CREATOR = object : Parcelable.Creator<SavedState> {
                override fun createFromParcel(source: Parcel) = SavedState(source)
                override fun newArray(size: Int): Array<SavedState?> = arrayOfNulls(size)
            }
        }
    }

    private inner class AtlasRenderer : Renderer {
        private var program = 0
        private var buffer = 0
        private var parts = emptyList<AnatomyMesh.Part>()
        private var viewWidth = 1
        private var viewHeight = 1
        private val rotation = FloatArray(16)
        private val projection = FloatArray(16)
        private val mvp = FloatArray(16)
        private var mvpLocation = 0
        private var rotationLocation = 0
        private var colorLocation = 0
        private var pickLocation = 0
        private val background = rgb(ContextCompat.getColor(context, R.color.repaw_surface_soft))
        private val accent = rgb(ContextCompat.getColor(context, R.color.repaw_primary))
        private val body = rgb(ContextCompat.getColor(context, R.color.atlas_body))

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            modelReady = false
            runCatching {
                program = glCreateProgram()
                fun shader(type: Int, source: String): Int {
                    val id = glCreateShader(type)
                    glShaderSource(id, source); glCompileShader(id)
                    val compiled = IntArray(1)
                    glGetShaderiv(id, GL_COMPILE_STATUS, compiled, 0)
                    check(compiled[0] != 0) { glGetShaderInfoLog(id) }
                    return id
                }
                val vertex = shader(GL_VERTEX_SHADER, VERTEX)
                val fragment = shader(GL_FRAGMENT_SHADER, FRAGMENT)
                glAttachShader(program, vertex); glAttachShader(program, fragment)
                glBindAttribLocation(program, 0, "aPosition")
                glBindAttribLocation(program, 1, "aNormal")
                glLinkProgram(program)
                val linked = IntArray(1)
                glGetProgramiv(program, GL_LINK_STATUS, linked, 0)
                check(linked[0] != 0) { glGetProgramInfoLog(program) }
                glDeleteShader(vertex); glDeleteShader(fragment)
                mvpLocation = glGetUniformLocation(program, "uMvp")
                rotationLocation = glGetUniformLocation(program, "uRotation")
                colorLocation = glGetUniformLocation(program, "uColor")
                pickLocation = glGetUniformLocation(program, "uPick")
                val model = AnatomyMesh.load(context.assets)
                parts = model.parts
                val buffers = IntArray(1)
                glGenBuffers(1, buffers, 0); buffer = buffers[0]
                glBindBuffer(GL_ARRAY_BUFFER, buffer)
                glBufferData(GL_ARRAY_BUFFER, model.vertices.capacity() * 4, model.vertices, GL_STATIC_DRAW)
                glEnable(GL_DEPTH_TEST)
                modelReady = true
            }.onFailure { android.util.Log.e("MuscleAtlas", "Cannot load bundled anatomy", it) }
            post { onModelReady?.invoke(modelReady) }
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            viewWidth = width; viewHeight = height
            glViewport(0, 0, width, height)
        }

        override fun onDrawFrame(gl: GL10?) { draw(false) }

        private fun draw(picking: Boolean) {
            if (picking) glClearColor(0f, 0f, 0f, 1f)
            else glClearColor(background[0], background[1], background[2], 1f)
            glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
            if (!modelReady) return
            val ratio = viewWidth.toFloat() / viewHeight.coerceAtLeast(1)
            // A stable framing for both portrait phones and wide tablet cards.
            val halfHeight = maxOf(1.05f, 0.58f / ratio)
            Matrix.orthoM(projection, 0, -halfHeight * ratio, halfHeight * ratio,
                -halfHeight, halfHeight, -4f, 4f)
            Matrix.setIdentityM(rotation, 0)
            Matrix.rotateM(rotation, 0, pitch, 1f, 0f, 0f)
            Matrix.rotateM(rotation, 0, yaw, 0f, 1f, 0f)
            Matrix.multiplyMM(mvp, 0, projection, 0, rotation, 0)
            glUseProgram(program)
            glUniformMatrix4fv(mvpLocation, 1, false, mvp, 0)
            glUniformMatrix4fv(rotationLocation, 1, false, rotation, 0)
            glUniform1f(pickLocation, if (picking) 1f else 0f)
            glBindBuffer(GL_ARRAY_BUFFER, buffer)
            glEnableVertexAttribArray(0); glEnableVertexAttribArray(1)
            glVertexAttribPointer(0, 3, GL_FLOAT, false, 24, 0)
            glVertexAttribPointer(1, 3, GL_FLOAT, false, 24, 12)
            if (picking) glDisable(GL_DITHER) else glEnable(GL_DITHER)
            parts.forEach { part ->
                val id = part.region?.let { it.ordinal + 1 } ?: 0
                val color = if (picking) floatArrayOf(id / 255f, 0f, 0f)
                    else if (part.region in selected) accent else body
                glUniform3fv(colorLocation, 1, color, 0)
                glDrawArrays(GL_TRIANGLES, part.first, part.count)
            }
        }

        fun pick(x: Int, y: Int) {
            if (!modelReady) return
            draw(true)
            val pixel = ByteBuffer.allocateDirect(4)
            glReadPixels(x.coerceIn(0, viewWidth - 1), (viewHeight - 1 - y).coerceIn(0, viewHeight - 1),
                1, 1, GL_RGBA, GL_UNSIGNED_BYTE, pixel)
            val id = pixel.get(0).toInt() and 0xff
            val region = MuscleRegion.entries.getOrNull(id - 1)
            if (region != null) post { onRegionTapped?.invoke(region) }
            // Restore the normal frame before the surface is presented.
            draw(false)
        }
    }

    companion object {
        private fun rgb(color: Int) = floatArrayOf(Color.red(color) / 255f, Color.green(color) / 255f, Color.blue(color) / 255f)
        private const val VERTEX = """
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            uniform mat4 uMvp;
            uniform mat4 uRotation;
            varying vec3 vNormal;
            void main() {
                gl_Position = uMvp * vec4(aPosition, 1.0);
                vNormal = mat3(uRotation) * aNormal;
            }
        """
        private const val FRAGMENT = """
            precision mediump float;
            uniform vec3 uColor;
            uniform float uPick;
            varying vec3 vNormal;
            void main() {
                if (uPick > 0.5) { gl_FragColor = vec4(uColor, 1.0); return; }
                vec3 n = normalize(vNormal);
                float key = max(dot(n, normalize(vec3(-0.5, 0.8, 1.0))), 0.0);
                float fill = max(dot(n, normalize(vec3(0.7, 0.2, 0.5))), 0.0);
                float rim = pow(1.0 - abs(n.z), 3.0);
                vec3 color = uColor * (0.46 + key * 0.46 + fill * 0.14) + vec3(rim * 0.055);
                gl_FragColor = vec4(color, 1.0);
            }
        """
    }
}
