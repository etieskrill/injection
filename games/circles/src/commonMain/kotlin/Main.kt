package io.github.etieskrill.games.circles

import net.bifreus.kml.Vec2
import net.bifreus.kml.Vec2i
import net.bifreus.kml.Vec3
import net.bifreus.kml.Vec3c
import net.bifreus.kml.Vec4
import org.etieskrill.engine.application.App
import org.etieskrill.engine.entity.component.Drawable
import org.etieskrill.engine.entity.component.Transform
import org.etieskrill.engine.graphics.buffer.StorageBufferObject
import org.etieskrill.engine.graphics.camera.OrthographicCamera
import org.etieskrill.engine.graphics.camera.PerspectiveCamera
import org.etieskrill.engine.graphics.framebuffer.FrameBuffer
import org.etieskrill.engine.graphics.framebuffer.FrameBufferAttachmentType.COLOUR0
import org.etieskrill.engine.graphics.model.box
import org.etieskrill.engine.graphics.model.model
import org.etieskrill.engine.graphics.model.plane
import org.etieskrill.engine.graphics.model.sphere
import org.etieskrill.engine.graphics.pipeline.PostPassPipeline
import org.etieskrill.engine.graphics.shader.Shader
import org.etieskrill.engine.graphics.shader.impl.BlitShader
import org.etieskrill.engine.graphics.shader.impl.SolidShader
import org.etieskrill.engine.graphics.texture.Texture2D
import org.etieskrill.engine.graphics.texture.TextureFormat
import org.etieskrill.engine.graphics.texture.TextureMinFilter
import org.etieskrill.engine.graphics.texture.TextureType
import org.etieskrill.engine.scene.Batch
import org.etieskrill.engine.scene.Node
import org.etieskrill.engine.scene.Scene
import org.etieskrill.engine.scene.container.Container
import org.etieskrill.engine.scene.container.Stack
import org.etieskrill.engine.scene.container.VBox
import org.etieskrill.engine.scene.element.Button
import org.etieskrill.engine.scene.element.InputField
import org.etieskrill.engine.scene.element.InputMode
import org.etieskrill.engine.scene.element.Label
import org.etieskrill.engine.scene.element.TextField
import org.etieskrill.engine.window.Window
import org.etieskrill.engine.window.WindowMode
import org.etieskrill.engine.window.WindowSize
import kotlin.math.sqrt

fun main() {
    Main().run()
}

var visRecharge = 1.5f

class Main : App(
    Window(
        title = "Circles",
        size = WindowSize.FHD,
        mode = WindowMode.BORDERLESS
    )
) {

    val sdfBuffer = StorageBufferObject(100, SDFShader.SDFVertexAccessor)
    val sdfColourBuffer = Texture2D(
        Vec2i(800),
        type = TextureType.DIFFUSE,
        format = TextureFormat.RGBA,
        minFilter = TextureMinFilter.LINEAR //FIXME should mipmaps be rebuilt for every frame if enabled on a render target / any texture that changes dynamically?
    )
    val sdfFrameBuffer = FrameBuffer(Vec2i(800), mapOf(COLOUR0 to sdfColourBuffer))
    val pipeline = PostPassPipeline(SDFShader(), sdfFrameBuffer)

    val screenPipeline = PostPassPipeline(BlitShader(), window.screenBuffer, opaque = false)

    val primRuneFire = EmitterRune(
        "fire", 10f, mapOf(VisType("fire", Vec4(1f, 0.5f, 0f, 1f)) to 1f)
    ) { pos, dir, placedOn ->
        placedOn.getComponent<Heatable>()?.apply {
            energy += 100
            return@EmitterRune
        }

        placedOn.getComponent<Environment>()
            ?.apply { //FIXME no idea if this is agreeable with env entity/entities
                addHeatEnergy(pos, 100f)
                return@EmitterRune
            }
    }
    val auxRuneGebo = AuxiliaryRune("gebo")
    val auxRuneNauthiz = AuxiliaryRune("nauthiz")
    val heatingCircle = Circle(
        placedOn = entitySystem.createEntity {}, visCapacity = 100f,
        streamUpkeepAbsolute = 1f, streamUpkeepRelative = 0.2f,
        focalRune = primRuneFire, runes = List(6) { null }, numRings = 3,
        auxRunes = listOf(
            listOf(
                listOf(), listOf(auxRuneNauthiz), listOf(), listOf(auxRuneNauthiz), listOf(), listOf(auxRuneNauthiz)
            ),
            listOf(
                listOf(auxRuneGebo, auxRuneGebo),
                listOf(),
                listOf(auxRuneGebo, auxRuneGebo),
                listOf(),
                listOf(auxRuneGebo, auxRuneGebo),
                listOf()
            ),
            listOf()
        )
    )

    val camera = PerspectiveCamera(window.size)
        .apply { orbit = true; orbitDistance = 5f; setRotation(-45f, 45f, 0f) }
//               orbit = true, orbitDistance = 5f, rotation = Vec3(-45f, 45f, 0f).eulerDeg

    val shader = SolidShader()

    init {
        entitySystem.createEntity {
            +Transform()
            +heatingCircle
        }

        entitySystem.addServices(
            CircleService(object : VisEnvironment {
                override fun requestVis(id: Int, type: VisType, position: Vec3c, strength: Float, max: Float) = Unit
                override fun getVis(id: Int, type: VisType) = visRecharge
                override fun update(delta: Float) = Unit
            }),
            HeatService(object : Environment {
                override fun getTemperature(position: Vec3c) = 10f
                override fun addHeatEnergy(position: Vec3c, energy: Float) = Unit
                override fun update(delta: Float) = Unit
            }),
//            DeferredRenderService(renderer, window.screenBuffer, camera)
        )

        entitySystem.createEntity {
            +Transform()
            +Drawable(model("environment") {
                val d = sqrt(2f) / 2f
                sphere(radius = 1f, numPoints = 100, transform = Transform(position = Vec3(d, 0f, d)))
                box(Vec3(0f), Vec3(1f), Transform(position = Vec3(-1f, 0f, -1f)))
                plane(a = Vec2(-3f), b = Vec2(3f))
            }, shader.shader as Shader)
        }

//        window.cursorInputs += CursorCameraController(camera)
//        window.cursor.disable()

        window.scene = Scene(
            Batch(window.screenBuffer, renderer, textRenderer, pacer),
            Stack(
                VBox(
                    TextField().apply { size = Vec2(400, 800); scaleMode = Node.ScaleMode.FIXED },
                    Button(Label("Apply")) {
                    }
                ).apply {
                    alignment = Node.Alignment.CENTER_RIGHT
                    margin = Vec4(10f)
                },
                VBox(
                    Button(Label("Reset")) {
                        heatingCircle.storedVis.clear()
                        heatingCircle.focalRune?.storedVis?.clear()
                        heatingCircle.runes.forEach { it?.storedVis?.clear() }
                    },
                    Label("Vis recharge rate:"),
                    InputField(InputMode.FLOAT).apply {
                        text = visRecharge.toString()
                        textChanged = TextChanged@ { visRecharge = text.toFloatOrNull() ?: return@TextChanged }
                    }
                ).apply {
                    alignment = Node.Alignment.CENTER_LEFT
                    margin = Vec4(10f)
                }
            ),
            OrthographicCamera(window.size)
        )
    }

    override fun loop(delta: Double) {
        shader.viewPosition = camera.viewPosition
    }

    override fun render() {
        sdfFrameBuffer.clear()
        renderCircle(heatingCircle, Vec2(0f), 0.5f, renderer)

        screenPipeline.shader.apply {
            sprite = sdfColourBuffer
            useSpriteColour = true
            position = (window.size.toFloat() / 2f) - Vec2(250f)
            size = Vec2(500f)
            windowSize = window.size.toFloat()
        }
        renderer.render(screenPipeline)
    }

}
