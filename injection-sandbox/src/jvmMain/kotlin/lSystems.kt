import io.github.etieskrill.injection.extension.shader.dsl.ColourRenderTarget
import io.github.etieskrill.injection.extension.shader.dsl.ShaderBuilder
import io.github.etieskrill.injection.extension.shader.dsl.VertexData
import io.github.etieskrill.injection.extension.shader.mat4
import io.github.etieskrill.injection.extension.shader.vec4
import net.bifreus.kml.Vec2
import net.bifreus.kml.Vec2c
import net.bifreus.kml.Vec2i
import net.bifreus.kml.Vec3
import net.bifreus.kml.Vec4
import net.bifreus.kml.deg
import org.etieskrill.engine.application.App
import org.etieskrill.engine.graphics.buffer.BufferObject
import org.etieskrill.engine.graphics.buffer.VertexArrayAccessor
import org.etieskrill.engine.graphics.buffer.VertexArrayObject
import org.etieskrill.engine.graphics.camera.OrthographicCamera
import org.etieskrill.engine.graphics.framebuffer.FrameBuffer
import org.etieskrill.engine.graphics.pipeline.CullingMode
import org.etieskrill.engine.graphics.pipeline.Pipeline
import org.etieskrill.engine.graphics.pipeline.PipelineConfig
import org.etieskrill.engine.graphics.pipeline.PrimitiveType.*
import org.etieskrill.engine.graphics.shader.Shader
import org.etieskrill.engine.input.Key
import org.etieskrill.engine.input.bindKey
import org.etieskrill.engine.input.inputs
import org.etieskrill.engine.scene.Batch
import org.etieskrill.engine.scene.Node
import org.etieskrill.engine.scene.Scene
import org.etieskrill.engine.scene.container.Container
import org.etieskrill.engine.scene.element.Label
import org.etieskrill.engine.window.Window
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.text.iterator

val alphabet = listOf(
    'X', //noop
    'F', //draw and move forward
    '+', //turn left
    '-', //turn right
    '[', //push position and rotation to stack
    ']' //pop position and rotation from stack
)

val rules = mapOf(
    "X" to "F+[[X]-X]-F[-FX]+X",
    "F" to "FF"
)

val start = "-X"

val step = 1f
val angle = Math.toRadians(25.0).toFloat()

fun iterateLSystem(start: String, rules: Map<String, String>, numIterations: Int): String {
    if (numIterations <= 0) return start

    var output = start
    repeat(numIterations) {
        output = buildString {
            for (c in output) {
                if (c.toString() in rules) {
                    append(rules[c.toString()]!!)
                } else {
                    append(c)
                }
            }
        }
    }

    return output
}

fun lSystemToLines(lSystem: String): List<Pair<Vec2c, Vec2c>> {
    val stack = mutableListOf<Pair<Vec2c, Float>>()

    val position = Vec2()
    var rotation = (-90f).deg
    val lines = mutableListOf<Pair<Vec2c, Vec2c>>()
    for (step in lSystem) {
        when (step) {
            'F' -> lines += position.copy() to position(position + Vec2(3f * cos(rotation), 3f * sin(rotation))).copy()

            '+' -> rotation -= 20f.deg
            '-' -> rotation += 20f.deg
            '[' -> stack += position.copy() to rotation
            ']' -> {
                val (pos, rot) = stack.removeLast()
                position(pos); rotation = rot
            }
        }
    }

    return lines
}

class Vertex(val position: Vec2c)
object VertexAccessor : VertexArrayAccessor<Vertex>() {
    override fun registerFields() {
        addField<Vec2c> { vertex, buffer -> buffer += vertex.position }
    }
}

class DirectLineShader : ShaderBuilder<Vertex, VertexData, ColourRenderTarget>(
    object : Shader(listOf("shaders/DirectLine.glsl"), false) {}
) {
    //TODO primitive mode should be bound to shader & maybe fallback of element count if no vao present
    var colour by uniform<vec4>()
    var combined by uniform<mat4>()

    override fun program() {
        vertex {
            val pos = combined * vec4(it.position, 0, 1)
            pos.z = 0f // tf?
            VertexData(pos)
        }
        fragment { ColourRenderTarget(colour) }
    }
}

class LSystemDemo : App(Window(size = Vec2i(1000))) {
    val vao = VertexArrayObject(
        VertexAccessor,
        BufferObject(VertexAccessor, 1000000),
        null,
    )
    val pipeline = Pipeline(
        vao,
        PipelineConfig(
            primitiveType = LINES,
            cullingMode = CullingMode.NONE,
            lineWidth = 2f,
        ),
        DirectLineShader().apply {
            colour = Vec4(1f, 0f, 0f, 1f)
            combined = OrthographicCamera(window.size).combined
        },
        window.screenBuffer //buffer
    )

    var points: List<Vertex> = emptyList()
    var minPoint: Vec2 = Vec2()
    var maxPoint: Vec2 = Vec2()
    var size: Int = 0

    var iterations: Int = 1
        set(value) {
            if (value < 1) {
                println("Number of iterations must be greater than zero")
                return
            }

            val lSystem = iterateLSystem(start, rules, value)
                .replace("X", "")
            val lines = lSystemToLines(lSystem)

            points = lines.flatMap { listOf(Vertex(it.first), Vertex(it.second)) }
            minPoint = Vec2(points.minBy { it.position.x }.position.x, points.minBy { it.position.y }.position.y)
            maxPoint = Vec2(points.maxBy { it.position.x }.position.x, points.maxBy { it.position.y }.position.y)
            size = ceil((maxPoint - minPoint).abs.max() * 1.2).toInt()

            TODO("the clearening does not work fsr")
            vao.vertexBuffer.clear()
            points.let { linePoints -> vao.vertices = linePoints }

            label.text = "Iterations: $value"

            field = value
        }

    val label = Label("Iterations: $iterations")

    init {
        iterations = 1

        window.keyInputs += inputs(
            bindKey(Key.SPACE) { iterations++ },
            bindKey(Key.R) { iterations = 1 }
        )

        window.scene = Scene(
            Batch(window.screenBuffer, renderer, textRenderer),
            Container(label.apply { margin = Vec4(10) }),
            OrthographicCamera(window.size)
        )
    }

    override fun loop(delta: Double) {
        pipeline.shader.combined = OrthographicCamera(window.size).apply {
            val centre = (maxPoint + minPoint) / 2f
            position = Vec3(centre.x, centre.y, 0f)
            viewportSize = Vec2i(size)
        }.combined
    }

    override fun render() {
        renderer.render(pipeline)
    }
}

fun main() = LSystemDemo().run()
