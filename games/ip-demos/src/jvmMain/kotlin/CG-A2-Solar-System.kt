import io.github.etieskrill.injection.extension.shader.dsl.ColourRenderTarget
import io.github.etieskrill.injection.extension.shader.dsl.ShaderBuilder
import io.github.etieskrill.injection.extension.shader.dsl.ShaderVertexData
import io.github.etieskrill.injection.extension.shader.mat4
import io.github.etieskrill.injection.extension.shader.vec3
import io.github.etieskrill.injection.extension.shader.vec4
import net.bifreus.kml.Vec2ic
import net.bifreus.kml.Vec3
import net.bifreus.kml.Vec3c
import net.bifreus.kml.Vec4
import org.etieskrill.engine.application.App
import org.etieskrill.engine.entity.Entity
import org.etieskrill.engine.entity.component.Drawable
import org.etieskrill.engine.entity.component.Transform
import org.etieskrill.engine.entity.service.impl.RenderService
import org.etieskrill.engine.graphics.buffer.BufferObject
import org.etieskrill.engine.graphics.buffer.VertexArrayAccessor
import org.etieskrill.engine.graphics.buffer.VertexArrayObject
import org.etieskrill.engine.graphics.camera.Camera
import org.etieskrill.engine.graphics.camera.PerspectiveCamera
import org.etieskrill.engine.graphics.framebuffer.FrameBuffer
import org.etieskrill.engine.graphics.model.Skybox
import org.etieskrill.engine.graphics.model.SkyboxMaterial
import org.etieskrill.engine.graphics.model.model
import org.etieskrill.engine.graphics.model.sphere
import org.etieskrill.engine.graphics.pipeline.Pipeline
import org.etieskrill.engine.graphics.pipeline.PipelineConfig
import org.etieskrill.engine.graphics.pipeline.PrimitiveType
import org.etieskrill.engine.graphics.renderer.Renderer
import org.etieskrill.engine.graphics.shader.Shader
import org.etieskrill.engine.graphics.shader.impl.SingleColourShader
import org.etieskrill.engine.graphics.texture.TextureCubeMap
import org.etieskrill.engine.graphics.texture.TextureType
import org.etieskrill.engine.input.controller.CursorCameraController
import org.etieskrill.engine.util.FixedArrayDeque
import org.etieskrill.engine.window.Window
import org.etieskrill.engine.window.WindowSize
import kotlin.math.cos
import kotlin.math.sin

fun main() {
    `CG-A2-Solar-System`().run()
}

class `CG-A2-Solar-System` : App(
    Window(
        size = WindowSize.SVGA
    )
) {
    init {
        val shader = SingleColourShader()
        shader.setUniform("colour", Vec4(1f, 1f, 0f, 1f))

        val sphereModel = model("sphere") { sphere(0.1f, 400) }

        val sun = Planet(
            size = 15f,
            colour = Vec4(1f, 1f, 0f, 1f),
            rotationSpeed = 10f,
            orbitDistance = 0f,
            orbitSpeed = 0f
        )
        val vole = Planet(
            size = 4f,
            colour = Vec4(1f, 0.318f, 0f, 1f),
            rotationSpeed = 50f,
            orbitDistance = 3f,
            orbitSpeed = 0.5f,
            parent = sun
        )
        val io = Planet(
            size = 1f,
            colour = Vec4(0.2f, 0f, 1f, 1f),
            rotationSpeed = 100f,
            orbitDistance = 1f,
            orbitSpeed = 2f,
            parent = vole
        )
        val callisto = Planet(
            size = 2f,
            colour = Vec4(0f, 0.5f, 1f, 1f),
            rotationSpeed = 25f,
            orbitDistance = 6f,
            orbitSpeed = 0.2f,
            parent = sun
        )
        val planets = listOf(sun, vole, io, callisto)

        for (planet in planets) {
            entitySystem.createEntity {
                +Transform()
                +Drawable(sphereModel, shader).apply { isWireframeEnabled = true }
                +planet
            }
        }

        val camera = PerspectiveCamera(window.size).apply {
            orbit = true
            orbitDistance = 15f
            setRotation(-30f, 0f, 0f)
        }

        entitySystem.addService(PlanetService(window.screenBuffer, renderer, camera, window.size).apply {
            skybox = SkyboxMaterial(
                "cubemap_space",
                TextureCubeMap.createFromFile("textures/cubemaps/space", TextureType.DIFFUSE)
            )
            blur = false
        })

        window.cursorInputs += CursorCameraController(camera)

        window.cursor.disable()
    }

    override fun loop(delta: Double) {}
}

data class Planet(
    val size: Float,
    val colour: Vec4,
    val rotationSpeed: Float,
    val orbitDistance: Float,
    val orbitSpeed: Float,
    //TODO orbital inclination etc.

    val parent: Planet? = null,

    var rotation: Float = 0f,
    var orbitAngle: Float = 0f,

    internal val previousPositions: FixedArrayDeque<Vec3c> = FixedArrayDeque(1000),
    internal val trailVAO: VertexArrayObject<Vec3c> = VertexArrayObject(
        Vec3cAccessor,
        BufferObject(Vec3cAccessor, 1000),
        null
    ),
    internal var trailPipeline: Pipeline<TrailShader>? = null
)

private object Vec3cAccessor : VertexArrayAccessor<Vec3c>() {
    override fun registerFields() {
        addField<Vec3c> { vec3, buffer -> buffer += vec3 }
    }
}

open class PlanetService(screenBuffer: FrameBuffer, renderer: Renderer, camera: Camera, windowSize: Vec2ic) :
    RenderService(screenBuffer, renderer, camera, windowSize) {

    private val trailShader = TrailShader()

    override fun canProcess(entity: Entity): Boolean {
        return super.canProcess(entity) && entity.hasComponents<Planet>()
    }

    override fun process(targetEntity: Entity, entities: List<Entity>, delta: Double) {
        if (targetEntity.getComponent<Boolean>() == false) return

        val drawable = targetEntity.getComponent<Drawable>()!!
        if (!drawable.isVisible) return

        val transform = targetEntity.getComponent<Transform>()!!

        val planet = targetEntity.getComponent<Planet>()!!
        planet.rotation += planet.rotationSpeed * delta.toFloat()

        transform.scale(planet.size)
        transform.rotation.apply { eulerAnglesYXZ = Vec3(0f, planet.rotation, 0f) }

        planet.orbitAngle += planet.orbitSpeed * delta.toFloat()
        var orbitPosition = Vec3(cos(planet.orbitAngle), 0f, sin(planet.orbitAngle)) * planet.orbitDistance

        var parent = planet.parent
        while (parent != null) {
            orbitPosition += Vec3(
                cos(parent.orbitAngle) * parent.orbitDistance,
                0f,
                sin(parent.orbitAngle) * parent.orbitDistance
            )
            parent = parent.parent
        }
        transform.position = orbitPosition

        if (!planet.previousPositions.isFull) planet.previousPositions.fill(orbitPosition)
        planet.previousPositions += orbitPosition
        planet.trailVAO.vertices = planet.previousPositions

        if (planet.trailPipeline == null) {
            planet.trailPipeline = Pipeline(
                planet.trailVAO,
                PipelineConfig(
                    primitiveType = PrimitiveType.LINE_STRIP,
                    lineWidth = planet.size.let { x -> -2 / (x + 1) + 3 }
                ),
                trailShader,
                postEffectsFrameBuffer
            )
        }

        trailShader.colour = planet.colour
        trailShader.combined = _camera.combined

        _renderer.render(planet.trailPipeline!!)

        val pipeline = Pipeline(
            drawable.model.rootNode.children.flatMap { it.meshes }[0].vao,
            PipelineConfig(),
            getConfiguredShader(targetEntity, drawable).apply {
                setUniform("colour", planet.colour)
            },
            postEffectsFrameBuffer
        )

        _renderer.render(pipeline)
    }

}

class TrailShader : ShaderBuilder<TrailShader.VertexAttributes, TrailShader.Vertex, ColourRenderTarget>(
    object : Shader(listOf("Trail.glsl")) {}
) {
    data class VertexAttributes(val position: vec3)
    data class Vertex(override val position: vec4) : ShaderVertexData

    var colour by uniform<vec4>()

    var combined by uniform<mat4>()

    override fun program() {
        vertex { Vertex(combined * vec4(it.position, 1.0)) }
        fragment { ColourRenderTarget(colour) }
    }
}
