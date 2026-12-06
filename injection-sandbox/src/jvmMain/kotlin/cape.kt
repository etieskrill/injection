import net.bifreus.kml.Vec3
import org.etieskrill.engine.application.App
import org.etieskrill.engine.entity.Entity
import org.etieskrill.engine.entity.component.Transform
import org.etieskrill.engine.entity.service.Service
import org.etieskrill.engine.graphics.camera.Camera
import org.etieskrill.engine.graphics.camera.PerspectiveCamera
import org.etieskrill.engine.graphics.data.DirectionalLight
import org.etieskrill.engine.graphics.model.model
import org.etieskrill.engine.graphics.model.sphere
import org.etieskrill.engine.graphics.renderer.Renderer
import org.etieskrill.engine.graphics.shader.impl.StaticShader
import org.etieskrill.engine.input.controller.CursorCameraController
import org.etieskrill.engine.input.controller.KeyCameraController
import org.etieskrill.engine.time.LoopPacer
import org.etieskrill.engine.window.Window
import org.etieskrill.engine.window.WindowMode
import org.etieskrill.engine.window.WindowSize
import org.lwjgl.stb.STBPerlin.stb_perlin_noise3
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min

const val height = 20
const val width = 8

data class ClothPoint(
    val position: Vec3,
    val fixed: Boolean,
    var up: ClothPoint? = null,
    var left: ClothPoint? = null,
    var down: ClothPoint? = null,
    var right: ClothPoint? = null,
    val prevPosition: Vec3 = Vec3(position),
    val initialPosition: Vec3 = Vec3(position)
)

data class ClothCollider(val points: List<ClothPoint>)

class ClothPhysicsService(val pacer: LoopPacer) : Service {
    override fun canProcess(entity: Entity) = entity.hasComponents<ClothCollider>()

    override fun process(targetEntity: Entity, entities: List<Entity>, delta: Double) {
        val points = targetEntity.getComponent<ClothCollider>()!!.points

        for (point in points) {
            if (point.fixed) continue

            val gravity = Vec3(0f, -10f, 0f)

            val noise = stb_perlin_noise3(
                pacer.timerTimeSeconds.toFloat() + point.position.x,
                pacer.timerTimeSeconds.toFloat() + point.position.y,
                0f, 0, 0, 0
            )
            val windAmp = 2 * (stb_perlin_noise3(
                5f * pacer.timerTimeSeconds.toFloat() + point.position.x,
                5f * pacer.timerTimeSeconds.toFloat() + point.position.y,
                0f, 0, 0, 0
            ) + 1f)
            val windStr = (noise + 1f) / 2f
            val dir = noise / 2f
            val wind = Vec3(0.5f + dir, 0f, 0.5f + (1f - dir)).normalize() * (windStr * windAmp * windAmp)

            val newPosition = point.position + (point.position - point.prevPosition) * 0.99f +
                    (gravity + wind) * (delta.toFloat() * delta.toFloat())
            point.prevPosition(point.position)
            point.position(newPosition)
        }

        repeat(8) {
            update(points, delta.toFloat())
        }
    }

    fun update(points: List<ClothPoint>, delta: Float) {
        for (point in points) {
            point.apply {
                up?.constrainMesh(delta, position)
                left?.constrainMesh(delta, position)
                down?.constrainMesh(delta, position)
                right?.constrainMesh(delta, position)
            }
            if (point.fixed) point.position(point.initialPosition)
        }
    }

    fun ClothPoint.constrainMesh(delta: Float, otherPosition: Vec3) {
        val normal = position - otherPosition
        val distance = normal.length - (1f / (height / 2f))

        if (distance < 0f) return

        var force = 1000f * (exp(distance) - 1) * delta * delta / 2f //haha magic constant goes brrr
        force = min(force, 1f)
        position(position - normal.normalize() * force)
        otherPosition(otherPosition + normal.normalize() * force)
    }
}

class ClothRenderService(val renderer: Renderer, val camera: Camera) : Service {
    val pointModel = model("clothPoint") { sphere(0.01f, 20) }
    val shader = StaticShader()

    override fun canProcess(entity: Entity) = entity.hasComponents<ClothCollider>()

    override fun process(targetEntity: Entity, entities: List<Entity>, delta: Double) {
        val transform = targetEntity.getComponent<Transform>()!!
        val clothCollider = targetEntity.getComponent<ClothCollider>()!!

        val pointTransform = Transform()
        for (point in clothCollider.points) {
            pointTransform.set(transform)
            pointTransform.position += point.position

            shader.setUniform("globalLights", arrayOf(
                DirectionalLight(
                    -Vec3.ONE,
                    Vec3(0.05f),
                    Vec3.ONE,
                    Vec3.ONE,
                )
            ))

            TODO("cloth rendering")
//            renderer.render(pointTransform, pointModel, shader, camera)
        }
    }
}

object Cape : App(
    Window(
        size = WindowSize.LARGEST_FIT,
    mode = WindowMode.BORDERLESS
    )
) {
    init {
        val points = mutableListOf<MutableList<ClothPoint>>()
        for (y in 0..height) {
            for (x in 0..width) {
                val position = Vec3((x - (width / 2f)) / (height / 2f), y / (height / 2f) - 1f, 0f)
                val point = ClothPoint(position, y == height && (abs(x.toFloat() - width / 2f) > 2f))
                points.getOrNull(y)?.add(point)
                    ?: points.add(mutableListOf(point))
            }
        }
        for (y in 0..height) {
            for (x in 0..width) {
                points[y][x].apply {
                    up = if (y > 0) points[y - 1][x] else null
                    left = if (x > 0) points[y][x - 1] else null
                    down = if (y > 0) points[y - 1][x] else null
                    right = if (x > 0) points[y][x - 1] else null
                }
            }
        }

        entitySystem.createEntity {
            +Transform()
            +ClothCollider(points.flatten())
        }

        val camera = PerspectiveCamera(window.size).apply {
            orbit = true
            orbitDistance = 3f
        }
        entitySystem.addServices(ClothPhysicsService(pacer), ClothRenderService(renderer, camera))

        //TODO
        // - find cloak model, potentially rigged
        // - map to points / adjust points if not convenient
        // - profit
        // - find out about standards for cloak rigs, if any

        window.keyInputs += KeyCameraController(camera)
        window.cursorInputs += CursorCameraController(camera)
        window.cursor.disable()
    }

    override fun loop(delta: Double) {}
}

fun main() = Cape.run()
