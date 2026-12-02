package com.oakhollow.rpg.graphics

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.oakhollow.rpg.core.GameConfig
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Lightweight OpenGL ES 2.0 3D engine component engineered for Android 8.1 (API 27+) and 1 GB RAM.
 * Renders pre-allocated 3D cube & monolith primitives for environmental world objects
 * (houses, ruin pillars, boulders, glowing cavern crystals, barrels, camp tents, shrines)
 * synchronized to the 480x270 game camera with zero per-frame heap allocations.
 */
class GlCubeInstance {
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 0f
    var scaleX: Float = 16f
    var scaleY: Float = 16f
    var scaleZ: Float = 12f
    var r: Float = 1f
    var g: Float = 1f
    var b: Float = 1f
    var a: Float = 1f
    var spinZDeg: Float = 0f
    var tiltDeg: Float = 0f
}

class GlRenderSnapshot {
    val cubes = Array(MAX_GL_CUBES) { GlCubeInstance() }
    var count: Int = 0
    var active: Boolean = false
    var camX: Float = 0f
    var camY: Float = 0f
    var brightness: Float = 1f

    fun clear() {
        count = 0
    }

    fun pushCube(
        x: Float,
        y: Float,
        z: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        colorRgb: Int,
        alpha: Float = 1f,
        spinZDeg: Float = 0f,
        tiltDeg: Float = 0f
    ) {
        if (count >= MAX_GL_CUBES) return
        val c = cubes[count++]
        c.x = x
        c.y = y
        c.z = z
        c.scaleX = sx
        c.scaleY = sy
        c.scaleZ = sz
        c.r = Color.red(colorRgb) / 255f
        c.g = Color.green(colorRgb) / 255f
        c.b = Color.blue(colorRgb) / 255f
        c.a = alpha
        c.spinZDeg = spinZDeg
        c.tiltDeg = tiltDeg
    }

    companion object {
        const val MAX_GL_CUBES = 110
    }
}

class GlCubeRenderer : GLSurfaceView.Renderer {

    private val snapshotLock = Any()
    private val stagingSnapshot = GlRenderSnapshot()
    private val activeSnapshot = GlRenderSnapshot()

    private var programId: Int = 0
    private var aPositionLoc: Int = -1
    private var aShadeLoc: Int = -1
    private var uMvpLoc: Int = -1
    private var uColorLoc: Int = -1

    private var surfaceW: Int = 1
    private var surfaceH: Int = 1

    private val projMatrix = FloatArray(16)
    private val tiltMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    // Unit cube centered horizontally on X/Y (-0.5..+0.5) with base at Z=0 and top at Z=1.
    // 36 vertices * 4 floats (x, y, z, bakedFaceShade) = 576 bytes total.
    private val cubeBuffer: FloatBuffer = createUnitCubeBuffer()

    fun submitStaging(fillBlock: (GlRenderSnapshot) -> Unit) {
        stagingSnapshot.clear()
        fillBlock(stagingSnapshot)
        synchronized(snapshotLock) {
            activeSnapshot.active = stagingSnapshot.active
            activeSnapshot.camX = stagingSnapshot.camX
            activeSnapshot.camY = stagingSnapshot.camY
            activeSnapshot.brightness = stagingSnapshot.brightness
            activeSnapshot.count = stagingSnapshot.count
            for (i in 0 until stagingSnapshot.count) {
                val src = stagingSnapshot.cubes[i]
                val dst = activeSnapshot.cubes[i]
                dst.x = src.x
                dst.y = src.y
                dst.z = src.z
                dst.scaleX = src.scaleX
                dst.scaleY = src.scaleY
                dst.scaleZ = src.scaleZ
                dst.r = src.r
                dst.g = src.g
                dst.b = src.b
                dst.a = src.a
                dst.spinZDeg = src.spinZDeg
                dst.tiltDeg = src.tiltDeg
            }
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClearDepthf(1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        programId = buildShaderProgram()
        aPositionLoc = GLES20.glGetAttribLocation(programId, "aPosition")
        aShadeLoc = GLES20.glGetAttribLocation(programId, "aShade")
        uMvpLoc = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
        uColorLoc = GLES20.glGetUniformLocation(programId, "uColor")

        // Column-major oblique 3D tilt matrix:
        //   x' = x + z * 0.14
        //   y' = y - z * 0.72
        //   z' = z + y * 0.22  (ensures southern objects sit cleanly in front of northern ones)
        Matrix.setIdentityM(tiltMatrix, 0)
        tiltMatrix[8] = 0.14f    // m[0,2]: X shift from Z height
        tiltMatrix[9] = -0.72f   // m[1,2]: Y shift upward from Z height
        tiltMatrix[6] = 0.22f    // m[2,1]: Z depth boost from Y position
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceW = width.coerceAtLeast(1)
        surfaceH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, surfaceW, surfaceH)
    }

    override fun onDrawFrame(gl: GL10?) {
        val drawCount: Int
        val isActive: Boolean
        val camX: Float
        val camY: Float
        val bright: Float

        synchronized(snapshotLock) {
            isActive = activeSnapshot.active
            drawCount = activeSnapshot.count
            camX = activeSnapshot.camX
            camY = activeSnapshot.camY
            bright = activeSnapshot.brightness

            GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

            if (!isActive || drawCount <= 0 || programId == 0) {
                return
            }

            // Clip out top HUD strip (top 54/270 of screen) so 3D environmental cubes never cover HUD plaques
            val hudHeightPx = ((54f / GameConfig.VIRTUAL_HEIGHT) * surfaceH).toInt().coerceIn(0, surfaceH)
            GLES20.glEnable(GLES20.GL_SCISSOR_TEST)
            GLES20.glScissor(0, 0, surfaceW, (surfaceH - hudHeightPx).coerceAtLeast(1))

            Matrix.orthoM(
                projMatrix,
                0,
                camX,
                camX + GameConfig.VIRTUAL_WIDTH.toFloat(),
                camY + GameConfig.VIRTUAL_HEIGHT.toFloat(),
                camY,
                -450f,
                450f
            )
            Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, tiltMatrix, 0)

            GLES20.glUseProgram(programId)
            cubeBuffer.position(0)
            GLES20.glEnableVertexAttribArray(aPositionLoc)
            GLES20.glVertexAttribPointer(aPositionLoc, 3, GLES20.GL_FLOAT, false, 16, cubeBuffer)

            cubeBuffer.position(3)
            GLES20.glEnableVertexAttribArray(aShadeLoc)
            GLES20.glVertexAttribPointer(aShadeLoc, 1, GLES20.GL_FLOAT, false, 16, cubeBuffer)

            for (i in 0 until drawCount) {
                val c = activeSnapshot.cubes[i]
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, c.x, c.y, c.z)
                if (c.spinZDeg != 0f) {
                    Matrix.rotateM(modelMatrix, 0, c.spinZDeg, 0f, 0f, 1f)
                }
                if (c.tiltDeg != 0f) {
                    Matrix.rotateM(modelMatrix, 0, c.tiltDeg, 1f, 0.35f, 0f)
                }
                Matrix.scaleM(modelMatrix, 0, c.scaleX, c.scaleY, c.scaleZ)
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

                GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
                GLES20.glUniform4f(uColorLoc, c.r * bright, c.g * bright, c.b * bright, c.a)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
            }

            GLES20.glDisableVertexAttribArray(aPositionLoc)
            GLES20.glDisableVertexAttribArray(aShadeLoc)
            GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
        }
    }

    private fun buildShaderProgram(): Int {
        val vsSrc = """
            uniform mat4 uMvpMatrix;
            attribute vec3 aPosition;
            attribute float aShade;
            varying float vShade;
            void main() {
                vShade = aShade;
                gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
            }
        """.trimIndent()

        val fsSrc = """
            precision mediump float;
            uniform vec4 uColor;
            varying float vShade;
            void main() {
                gl_FragColor = vec4(uColor.rgb * vShade, uColor.a);
            }
        """.trimIndent()

        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vsSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fsSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        return prog
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        return shader
    }

    private fun createUnitCubeBuffer(): FloatBuffer {
        val v = floatArrayOf(
            // Top face (+Z = 1.0), shade 1.00
            -0.5f, -0.5f, 1f, 1.00f,   0.5f, -0.5f, 1f, 1.00f,   0.5f,  0.5f, 1f, 1.00f,
            -0.5f, -0.5f, 1f, 1.00f,   0.5f,  0.5f, 1f, 1.00f,  -0.5f,  0.5f, 1f, 1.00f,
            // South / Front face (+Y = 0.5), shade 0.84
            -0.5f,  0.5f, 0f, 0.84f,   0.5f,  0.5f, 0f, 0.84f,   0.5f,  0.5f, 1f, 0.84f,
            -0.5f,  0.5f, 0f, 0.84f,   0.5f,  0.5f, 1f, 0.84f,  -0.5f,  0.5f, 1f, 0.84f,
            // West / Left face (-X = -0.5), shade 0.68
            -0.5f, -0.5f, 0f, 0.68f,  -0.5f,  0.5f, 0f, 0.68f,  -0.5f,  0.5f, 1f, 0.68f,
            -0.5f, -0.5f, 0f, 0.68f,  -0.5f,  0.5f, 1f, 0.68f,  -0.5f, -0.5f, 1f, 0.68f,
            // East / Right face (+X = 0.5), shade 0.74
             0.5f, -0.5f, 0f, 0.74f,   0.5f,  0.5f, 1f, 0.74f,   0.5f,  0.5f, 0f, 0.74f,
             0.5f, -0.5f, 0f, 0.74f,   0.5f, -0.5f, 1f, 0.74f,   0.5f,  0.5f, 1f, 0.74f,
            // North / Back face (-Y = -0.5), shade 0.56
            -0.5f, -0.5f, 0f, 0.56f,   0.5f, -0.5f, 1f, 0.56f,   0.5f, -0.5f, 0f, 0.56f,
            -0.5f, -0.5f, 0f, 0.56f,  -0.5f, -0.5f, 1f, 0.56f,   0.5f, -0.5f, 1f, 0.56f,
            // Bottom face (Z = 0.0), shade 0.44
            -0.5f, -0.5f, 0f, 0.44f,   0.5f,  0.5f, 0f, 0.44f,   0.5f, -0.5f, 0f, 0.44f,
            -0.5f, -0.5f, 0f, 0.44f,  -0.5f,  0.5f, 0f, 0.44f,   0.5f,  0.5f, 0f, 0.44f
        )
        return ByteBuffer.allocateDirect(v.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(v)
                position(0)
            }
    }
}

/**
 * Translucent OpenGL ES 2.0 SurfaceView rendering environmental 3D cubes
 * directly over the playfield while leaving touch & HUD input unobstructed.
 */
class GlEnvironmentSurfaceView(context: Context) : GLSurfaceView(context) {

    val renderer = GlCubeRenderer()

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        holder.setFormat(PixelFormat.TRANSLUCENT)
        setZOrderMediaOverlay(true)
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY
        isFocusable = false
        isClickable = false
    }
}
