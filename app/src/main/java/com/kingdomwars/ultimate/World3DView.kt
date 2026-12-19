package com.kingdomwars.ultimate

import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.view.MotionEvent
import kotlin.math.cos
import kotlin.math.sin
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/** First playable 3D presentation layer: stylized terrain, settlement, troops and an animated tank. */
class World3DView(context: Context) : GLSurfaceView(context) {
    private val worldRenderer = WorldRenderer()
    private var gameEngine: GameEngine? = null

    fun attachGameEngine(engine: GameEngine) {
        gameEngine = engine
        refreshGameState()
    }

    fun refreshGameState() {
        val engine = gameEngine ?: return
        val snapshot = synchronized(engine) {
            engine.units.map { UnitRenderSnapshot(it.id, it.owner, it.type, it.x, it.y, it.hp) }
        }
        queueEvent { worldRenderer.setUnits(snapshot) }
    }
    private var lastX = 0f
    private var lastY = 0f
    private var pinchDistance = 0f

    init {
        setEGLContextClientVersion(2)
        setRenderer(worldRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        isFocusable = true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { lastX = event.x; lastY = event.y; return true }
            MotionEvent.ACTION_POINTER_DOWN -> { if (event.pointerCount >= 2) pinchDistance = pointerDistance(event); return true }
            MotionEvent.ACTION_POINTER_UP -> { pinchDistance = 0f; return true }
            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount >= 2) {
                    val distance = pointerDistance(event)
                    if (pinchDistance > 0f) worldRenderer.zoom(pinchDistance - distance)
                    pinchDistance = distance
                    return true
                }
                val dx = event.x - lastX
                val dy = event.y - lastY
                worldRenderer.orbit(dx * 0.45f, dy * 0.25f)
                lastX = event.x; lastY = event.y
                return true
            }
            MotionEvent.ACTION_UP -> { pinchDistance = 0f; return true }
        }
        return true
    }

    private fun pointerDistance(event: MotionEvent): Float {
        if (event.pointerCount < 2) return 0f
        val dx = event.getX(0) - event.getX(1)
        val dy = event.getY(0) - event.getY(1)
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }
}

private data class UnitRenderSnapshot(val id: Long, val owner: Int, val type: GameEngine.UnitType, val x: Int, val y: Int, val hp: Int)

private class WorldRenderer : GLSurfaceView.Renderer {
    private var liveUnits: List<UnitRenderSnapshot> = emptyList()
    private val focusX = -44f
    private val focusZ = -44f
    fun setUnits(snapshot: List<UnitRenderSnapshot>) { liveUnits = snapshot }
    private var program = 0
    private var positionHandle = 0
    private var colorHandle = 0
    private var mvpHandle = 0
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)
    private var angle = -38f
    private var elevation = 34f
    private var cameraRadius = 52f
    private var startTime = 0L
    private lateinit var cube: FloatBuffer

    fun orbit(dx: Float, dy: Float) {
        angle += dx
        elevation = (elevation + dy).coerceIn(15f, 68f)
    }

    fun zoom(delta: Float) {
        cameraRadius = (cameraRadius + delta * 0.10f).coerceIn(18f, 112f)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.035f, 0.055f, 0.075f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        val vertex = """
            uniform mat4 uMvp;
            attribute vec3 aPosition;
            void main(){ gl_Position = uMvp * vec4(aPosition,1.0); }
        """.trimIndent()
        val fragment = """
            precision mediump float;
            uniform vec4 uColor;
            void main(){ gl_FragColor = uColor; }
        """.trimIndent()
        val vs = compile(GLES20.GL_VERTEX_SHADER, vertex)
        val fs = compile(GLES20.GL_FRAGMENT_SHADER, fragment)
        program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs); GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        colorHandle = GLES20.glGetUniformLocation(program, "uColor")
        mvpHandle = GLES20.glGetUniformLocation(program, "uMvp")
        cube = ByteBuffer.allocateDirect(CUBE.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        cube.put(CUBE).position(0)
        startTime = System.nanoTime()
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source); GLES20.glCompileShader(shader)
        return shader
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        Matrix.perspectiveM(projection, 0, 43f, width.toFloat() / height.coerceAtLeast(1), 0.1f, 260f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glUseProgram(program)
        val rad = Math.toRadians(angle.toDouble())
        val elev = Math.toRadians(elevation.toDouble())
        val radius = cameraRadius
        val eyeX = (sin(rad) * cos(elev) * radius).toFloat()
        val eyeY = (sin(elev) * radius + 2.5).toFloat()
        val eyeZ = (cos(rad) * cos(elev) * radius).toFloat()
        Matrix.setLookAtM(view, 0, eyeX + focusX, eyeY, eyeZ + focusZ, focusX, 0f, focusZ, 0f, 1f, 0f)

        // Broad sculpted battlefield floor and modular terrain.
        box(0f, -0.32f, 0f, 128f, 0.55f, 128f, 0.20f, 0.34f, 0.22f)
        // Large traversable continental field: broad biome patches make zooming out meaningful.
        for (gx in -48..48 step 16) for (gz in -48..48 step 16) {
            val seed = kotlin.math.abs(gx * 31 + gz * 17) % 100
            val col = when { seed < 18 -> floatArrayOf(0.17f,0.29f,0.19f); seed < 31 -> floatArrayOf(0.38f,0.34f,0.22f); seed < 43 -> floatArrayOf(0.27f,0.31f,0.34f); else -> floatArrayOf(0.22f,0.36f,0.22f) }
            box(gx.toFloat(), -0.005f, gz.toFloat(), 15.8f, 0.025f, 15.8f, col[0], col[1], col[2])
        }
        for (x in -5..5) for (z in -5..5) {
            if ((x + z) % 3 == 0) box(x * 1.8f, 0.005f, z * 1.8f, 1.72f, 0.035f, 1.72f, 0.24f, 0.39f, 0.24f)
        }
        // River ribbon, sandy banks and a timber bridge.
        box(-5.2f, -0.02f, 0f, 1.25f, 0.08f, 22f, 0.10f, 0.34f, 0.54f)
        box(-6.0f, 0.015f, 0f, 0.38f, 0.035f, 22f, 0.48f, 0.40f, 0.25f)
        box(-4.4f, 0.015f, 0f, 0.38f, 0.035f, 22f, 0.48f, 0.40f, 0.25f)
        for (i in -2..2) {
            box(-5.2f, 0.18f, i * 0.42f, 1.9f, 0.16f, 0.34f, 0.40f, 0.27f, 0.16f)
        }
        // Winding dirt road connecting the settlement and forward positions.
        for (i in 0..11) {
            val z = -13f + i * 1.65f
            val x = if (i < 6) 1.0f else 1.0f + (i - 5) * 0.65f
            box(x, 0.035f, z, 2.3f, 0.045f, 1.55f, 0.42f, 0.34f, 0.23f)
            box(x, 0.064f, z, 0.10f, 0.012f, 0.55f, 0.68f, 0.57f, 0.38f)
        }
        for (i in 0..5) {
            val x = 4.7f + (i % 2) * 1.25f
            val z = -5.5f + i * 2.1f
            pyramid(x, 0.1f, z, 2.5f, 2.2f + (i % 3) * 0.6f, 0.20f, 0.28f, 0.22f)
        }
        // Conifer forest.
        for (i in 0..13) {
            val x = -8.0f + (i % 4) * 1.05f
            val z = -7.0f + (i / 4) * 1.15f
            tree(x, z, 0.8f + (i % 3) * 0.12f)
        }
        // Fortified town: walls, towers, keep and warm roofs.
        box(2.3f, 0.48f, 1.2f, 5.4f, 0.95f, 0.22f, 0.55f, 0.58f, 0.56f)
        box(2.3f, 0.48f, 5.1f, 5.4f, 0.95f, 0.22f, 0.55f, 0.58f, 0.56f)
        box(-0.3f, 0.48f, 3.15f, 0.22f, 0.95f, 3.9f, 0.55f, 0.58f, 0.56f)
        box(4.9f, 0.48f, 3.15f, 0.22f, 0.95f, 3.9f, 0.55f, 0.58f, 0.56f)
        for (p in arrayOf(floatArrayOf(-0.3f,1.2f), floatArrayOf(4.9f,1.2f), floatArrayOf(-0.3f,5.1f), floatArrayOf(4.9f,5.1f))) {
            box(p[0], 0.9f, p[1], 0.72f, 1.8f, 0.72f, 0.63f, 0.62f, 0.55f)
            pyramid(p[0], 1.82f, p[1], 0.9f, 0.85f, 0.48f, 0.18f, 0.13f)
        }
        box(2.2f, 0.75f, 3.0f, 1.8f, 1.5f, 1.55f, 0.67f, 0.62f, 0.51f)
        pyramid(2.2f, 1.5f, 3.0f, 2.0f, 1.1f, 0.42f, 0.16f, 0.12f)
        box(3.8f, 0.45f, 2.0f, 0.85f, 0.9f, 0.8f, 0.72f, 0.66f, 0.55f)
        pyramid(3.8f, 0.9f, 2.0f, 0.95f, 0.65f, 0.46f, 0.19f, 0.13f)

        val t = (System.nanoTime() - startTime) / 1_000_000_000f
        // Moving tank with animated tracks, hull and independently rotating turret.
        val tankX = -2.7f + sin(t * 0.42f) * 1.1f
        box(tankX, 0.36f, -1.7f, 2.0f, 0.55f, 1.15f, 0.26f, 0.31f, 0.28f)
        box(tankX, 0.18f, -2.28f, 2.15f, 0.28f, 0.28f, 0.12f, 0.14f, 0.13f)
        box(tankX, 0.18f, -1.12f, 2.15f, 0.28f, 0.28f, 0.12f, 0.14f, 0.13f)
        box(tankX, 0.76f, -1.7f, 1.0f, 0.35f, 0.85f, 0.34f, 0.39f, 0.33f, t * 0.38f)
        box(tankX, 0.78f, -2.25f, 0.18f, 0.18f, 1.15f, 0.19f, 0.22f, 0.19f, t * 0.38f)

        // Marching infantry squad with a subtle alternating gait.
        for (i in 0..3) {
            val sx = 0.4f + i * 0.62f
            val phase = t * 5f + i * 0.8f
            soldier(sx, -2.8f + sin(t * 0.35f) * 0.25f, phase)
        }
        // Forward command post with sandbag perimeter and radio mast.
        box(-7.0f, 0.32f, 4.0f, 1.7f, 0.64f, 1.45f, 0.40f, 0.39f, 0.30f)
        pyramid(-7.0f, 0.64f, 4.0f, 1.8f, 0.75f, 0.30f, 0.24f, 0.16f)
        for (i in 0..5) {
            val a = i * 0.42f
            box(-8.1f + a, 0.16f, 2.95f, 0.34f, 0.30f, 0.34f, 0.48f, 0.40f, 0.27f)
            box(-8.1f + a, 0.16f, 5.05f, 0.34f, 0.30f, 0.34f, 0.48f, 0.40f, 0.27f)
        }
        box(-6.2f, 1.45f, 4.0f, 0.08f, 2.1f, 0.08f, 0.20f, 0.22f, 0.20f)
        box(-6.2f, 2.35f, 4.0f, 0.65f, 0.34f, 0.05f, 0.72f, 0.16f, 0.12f)
        // Artillery battery and armored support vehicle.
        artillery(-3.8f, -5.2f)
        armoredVehicle(6.7f, -3.2f, t)
        // Air support: a patrol fighter and a transport helicopter circling above the battlefield.
        fighterAircraft(-12.0f + sin(t * 0.18f) * 2.0f, -10.0f + cos(t * 0.18f) * 2.0f, t)
        helicopter(12.0f + cos(t * 0.14f) * 1.8f, -7.0f + sin(t * 0.14f) * 1.8f, t)
        // Render live units from the strategy simulation.
        liveUnits.forEach { unit ->
            val wx = unit.x - 64f
            val wz = unit.y - 64f
            val c = when (unit.owner) {
                0 -> floatArrayOf(0.20f, 0.48f, 0.86f)
                1 -> floatArrayOf(0.82f, 0.24f, 0.20f)
                2 -> floatArrayOf(0.88f, 0.72f, 0.20f)
                else -> floatArrayOf(0.28f, 0.68f, 0.38f)
            }
            val heavy = unit.type == GameEngine.UnitType.TANK ||
                unit.type == GameEngine.UnitType.APC ||
                unit.type == GameEngine.UnitType.WARSHIP ||
                unit.type == GameEngine.UnitType.SUBMARINE
            val airborne = unit.type == GameEngine.UnitType.HELICOPTER ||
                unit.type == GameEngine.UnitType.FIGHTER ||
                unit.type == GameEngine.UnitType.BOMBER
            val y = if (airborne) 4.2f else 0.28f
            box(wx, y, wz, if (heavy) 1.25f else 0.62f, 0.42f,
                if (heavy) 1.65f else 0.72f, c[0], c[1], c[2])
            if (heavy) box(wx, y + 0.30f, wz, 0.58f, 0.22f, 0.72f,
                c[0] * 0.82f, c[1] * 0.82f, c[2] * 0.82f)
            else sphere(wx, y + 0.34f, wz, 0.16f, 0.16f, 0.16f, 0.72f, 0.58f, 0.42f)
        }

        // Defensive trench line with firing bays.
        box(7.0f, 0.12f, 5.7f, 8.5f, 0.24f, 0.65f, 0.28f, 0.25f, 0.19f)
        for (i in 0..5) {
            box(3.2f + i * 1.45f, 0.28f, 5.7f, 0.72f, 0.30f, 0.92f, 0.43f, 0.37f, 0.25f)
        }
    }

    private fun artillery(x: Float, z: Float) {
        box(x, 0.24f, z, 1.25f, 0.35f, 0.85f, 0.25f, 0.29f, 0.24f)
        sphere(x - 0.45f, 0.22f, z + 0.48f, 0.22f, 0.22f, 0.10f, 0.10f, 0.12f, 0.11f)
        sphere(x + 0.45f, 0.22f, z + 0.48f, 0.22f, 0.22f, 0.10f, 0.10f, 0.12f, 0.11f)
        box(x, 0.55f, z - 0.12f, 0.55f, 0.25f, 0.55f, 0.32f, 0.36f, 0.29f)
        box(x, 0.72f, z - 0.72f, 0.18f, 0.18f, 1.35f, 0.18f, 0.21f, 0.18f)
        box(x - 0.62f, 0.18f, z - 0.12f, 0.12f, 0.30f, 1.25f, 0.18f, 0.20f, 0.17f)
        box(x + 0.62f, 0.18f, z - 0.12f, 0.12f, 0.30f, 1.25f, 0.18f, 0.20f, 0.17f)
    }

    private fun armoredVehicle(x: Float, z: Float, time: Float) {
        box(x, 0.38f, z, 2.25f, 0.62f, 1.30f, 0.28f, 0.34f, 0.27f)
        box(x, 0.72f, z, 1.25f, 0.32f, 0.95f, 0.35f, 0.40f, 0.31f)
        for (side in listOf(-1f, 1f)) {
            box(x, 0.18f, z + side * 0.68f, 2.05f, 0.28f, 0.18f, 0.11f, 0.13f, 0.12f)
            for (wheel in -2..2) {
                sphere(x + wheel * 0.36f, 0.19f, z + side * 0.79f, 0.16f, 0.16f, 0.10f, 0.08f, 0.10f, 0.09f)
            }
        }
        box(x, 0.82f, z - 0.72f, 0.14f, 0.14f, 0.82f, 0.16f, 0.19f, 0.16f, sin(time * 0.3f) * 4f)
    }

    /** Stylized fixed-wing aircraft with swept wings, tailplanes, cockpit and twin engines. */
    private fun fighterAircraft(x: Float, z: Float, time: Float) {
        val y = 7.2f + sin(time * 0.7f) * 0.18f
        val yaw = 18f + sin(time * 0.18f) * 8f
        box(x, y, z, 0.42f, 0.38f, 3.2f, 0.34f, 0.39f, 0.43f, yaw)
        box(x, y + 0.04f, z - 0.1f, 3.9f, 0.12f, 1.15f, 0.25f, 0.30f, 0.35f, yaw)
        box(x, y + 0.02f, z + 1.25f, 1.55f, 0.10f, 0.52f, 0.27f, 0.32f, 0.37f, yaw)
        box(x, y + 0.24f, z - 0.25f, 0.30f, 0.25f, 0.72f, 0.16f, 0.22f, 0.28f, yaw)
        box(x, y + 0.30f, z - 0.18f, 0.24f, 0.10f, 0.55f, 0.12f, 0.18f, 0.24f, yaw)
        for (side in listOf(-1f, 1f)) {
            box(x + side * 0.72f, y - 0.02f, z + 0.05f, 0.32f, 0.30f, 0.82f, 0.19f, 0.23f, 0.27f, yaw)
        }
    }

    /** Compact utility helicopter with tail boom, skids and animated main rotor. */
    private fun helicopter(x: Float, z: Float, time: Float) {
        val y = 5.2f + sin(time * 1.1f) * 0.12f
        val rotorAngle = time * 720f
        box(x, y, z, 1.65f, 0.72f, 1.05f, 0.31f, 0.36f, 0.29f)
        box(x, y + 0.05f, z - 0.42f, 1.12f, 0.42f, 0.38f, 0.22f, 0.29f, 0.25f)
        box(x, y + 0.12f, z + 1.12f, 0.18f, 0.18f, 2.1f, 0.25f, 0.30f, 0.25f)
        box(x, y + 0.20f, z + 2.10f, 0.72f, 0.12f, 0.25f, 0.25f, 0.30f, 0.25f)
        box(x, y + 0.22f, z + 2.08f, 0.12f, 0.68f, 0.22f, 0.25f, 0.30f, 0.25f)
        box(x, y + 0.48f, z, 2.8f, 0.07f, 0.12f, 0.12f, 0.15f, 0.13f, rotorAngle)
        box(x, y + 0.48f, z, 0.12f, 0.07f, 2.8f, 0.12f, 0.15f, 0.13f, rotorAngle)
        for (side in listOf(-1f, 1f)) {
            box(x + side * 0.52f, y - 0.52f, z + 0.08f, 0.10f, 0.10f, 1.45f, 0.10f, 0.13f, 0.11f)
            box(x + side * 0.52f, y - 0.32f, z, 0.10f, 0.42f, 0.10f, 0.10f, 0.13f, 0.11f)
        }
    }

    private fun soldier(x: Float, z: Float, phase: Float) {
        box(x, 0.45f, z, 0.28f, 0.68f, 0.22f, 0.24f, 0.31f, 0.25f)
        // Rounded head and helmet soften the toy-like silhouette without becoming photorealistic.
        sphere(x, 0.91f, z, 0.145f, 0.16f, 0.145f, 0.72f, 0.56f, 0.39f)
        sphere(x, 1.035f, z, 0.155f, 0.075f, 0.155f, 0.22f, 0.29f, 0.23f)
        box(x, 0.92f, z - 0.145f, 0.16f, 0.045f, 0.045f, 0.18f, 0.24f, 0.19f)
        box(x, 0.12f, z - 0.09f + sin(phase) * 0.08f, 0.13f, 0.35f, 0.14f, 0.16f, 0.19f, 0.17f)
        box(x, 0.12f, z + 0.09f - sin(phase) * 0.08f, 0.13f, 0.35f, 0.14f, 0.16f, 0.19f, 0.17f)
        box(x + 0.19f, 0.48f, z - 0.12f, 0.13f, 0.48f, 0.13f, 0.28f, 0.34f, 0.27f, sin(phase) * 0.22f)
        box(x - 0.19f, 0.48f, z + 0.12f, 0.13f, 0.48f, 0.13f, 0.28f, 0.34f, 0.27f, -sin(phase) * 0.22f)
    }

    /** Smooth low-poly sphere used for helmets, heads, wheels and rounded props. */
    private fun sphere(x: Float, y: Float, z: Float, rx: Float, ry: Float, rz: Float,
                       r: Float, g: Float, b: Float) {
        val vertices = ArrayList<Float>(900)
        val rings = 8
        val segments = 12
        fun point(v: Float, u: Float) {
            vertices.add(x + rx * cos(v) * cos(u))
            vertices.add(y + ry * sin(v))
            vertices.add(z + rz * cos(v) * sin(u))
        }
        for (i in 0 until rings) {
            val v0 = (-Math.PI / 2.0 + Math.PI * i / rings).toFloat()
            val v1 = (-Math.PI / 2.0 + Math.PI * (i + 1) / rings).toFloat()
            for (j in 0 until segments) {
                val u0 = (2.0 * Math.PI * j / segments).toFloat()
                val u1 = (2.0 * Math.PI * (j + 1) / segments).toFloat()
                point(v0, u0); point(v1, u0); point(v1, u1)
                point(v0, u0); point(v1, u1); point(v0, u1)
            }
        }
        drawMesh(vertices.toFloatArray(), r, g, b)
    }

    private fun drawMesh(vertices: FloatArray, r: Float, g: Float, b: Float) {
        val buffer = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer()
        buffer.put(vertices).position(0)
        Matrix.setIdentityM(model, 0)
        Matrix.multiplyMM(mvp, 0, view, 0, model, 0)
        val finalMvp = FloatArray(16)
        Matrix.multiplyMM(finalMvp, 0, projection, 0, mvp, 0)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, finalMvp, 0)
        GLES20.glUniform4f(colorHandle, r, g, b, 1f)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 12, buffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertices.size / 3)
        GLES20.glDisableVertexAttribArray(positionHandle)
    }

    private fun tree(x: Float, z: Float, s: Float) {
        box(x, 0.45f * s, z, 0.18f * s, 0.9f * s, 0.18f * s, 0.30f, 0.20f, 0.13f)
        pyramid(x, 0.75f * s, z, 1.05f * s, 1.45f * s, 0.12f, 0.32f, 0.20f)
    }

    private fun pyramid(x: Float, y: Float, z: Float, width: Float, height: Float, r: Float, g: Float, b: Float) {
        // A stepped, low-poly peak built from a tapered block.
        box(x, y + height * 0.25f, z, width, height * 0.5f, width, r, g, b)
        box(x, y + height * 0.62f, z, width * 0.62f, height * 0.28f, width * 0.62f, r * 0.9f, g * 0.9f, b * 0.9f)
    }

    private fun box(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float,
                    r: Float, g: Float, b: Float, rotation: Float = 0f) {
        Matrix.setIdentityM(model, 0)
        Matrix.translateM(model, 0, x, y, z)
        if (rotation != 0f) Matrix.rotateM(model, 0, rotation, 0f, 1f, 0f)
        Matrix.scaleM(model, 0, sx, sy, sz)
        Matrix.multiplyMM(mvp, 0, view, 0, model, 0)
        val finalMvp = FloatArray(16)
        Matrix.multiplyMM(finalMvp, 0, projection, 0, mvp, 0)
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, finalMvp, 0)
        GLES20.glUniform4f(colorHandle, r, g, b, 1f)
        cube.position(0)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 12, cube)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 36)
        GLES20.glDisableVertexAttribArray(positionHandle)
    }

    companion object {
        private val CUBE = floatArrayOf(
            -0.5f,-0.5f,0.5f, 0.5f,-0.5f,0.5f, 0.5f,0.5f,0.5f, -0.5f,-0.5f,0.5f, 0.5f,0.5f,0.5f, -0.5f,0.5f,0.5f,
            0.5f,-0.5f,-0.5f, -0.5f,-0.5f,-0.5f, -0.5f,0.5f,-0.5f, 0.5f,-0.5f,-0.5f, -0.5f,0.5f,-0.5f, 0.5f,0.5f,-0.5f,
            -0.5f,-0.5f,-0.5f, -0.5f,-0.5f,0.5f, -0.5f,0.5f,0.5f, -0.5f,-0.5f,-0.5f, -0.5f,0.5f,0.5f, -0.5f,0.5f,-0.5f,
            0.5f,-0.5f,0.5f, 0.5f,-0.5f,-0.5f, 0.5f,0.5f,-0.5f, 0.5f,-0.5f,0.5f, 0.5f,0.5f,-0.5f, 0.5f,0.5f,0.5f,
            -0.5f,0.5f,0.5f, 0.5f,0.5f,0.5f, 0.5f,0.5f,-0.5f, -0.5f,0.5f,0.5f, 0.5f,0.5f,-0.5f, -0.5f,0.5f,-0.5f,
            -0.5f,-0.5f,-0.5f, 0.5f,-0.5f,-0.5f, 0.5f,-0.5f,0.5f, -0.5f,-0.5f,-0.5f, 0.5f,-0.5f,0.5f, -0.5f,-0.5f,0.5f
        )
    }
}
