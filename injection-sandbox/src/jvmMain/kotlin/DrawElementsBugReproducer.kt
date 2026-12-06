import net.bifreus.kml.Quat
import net.bifreus.kml.Vec3
import net.bifreus.kml.Vec4
import net.bifreus.kml.deg
import org.etieskrill.engine.application.App
import org.etieskrill.engine.graphics.camera.PerspectiveCamera
import org.etieskrill.engine.graphics.model.box
import org.etieskrill.engine.graphics.model.model
import org.etieskrill.engine.graphics.pipeline.Pipeline
import org.etieskrill.engine.graphics.pipeline.PipelineConfig
import org.etieskrill.engine.graphics.shader.impl.SingleColourShader

fun main() = DrawElementsBugReproducer.run()

object DrawElementsBugReproducer : App() {
    val camera = PerspectiveCamera(window.size).apply {
        orbit = true
        orbitDistance = 5f
    }

    val model = model("model") {
        box(Vec3(-1f), Vec3(1f))
    }

    val pipeline = Pipeline(
        model.rootNode.children.flatMap { it.meshes }[0].vao,
        PipelineConfig(),
        SingleColourShader(),
        window.screenBuffer
    )

    override fun loop(delta: Double) {
        camera.rotation = Quat().rotateAssign(x = 30f.deg, y = pacer.timeElapsedTotalSeconds.deg)

        pipeline.shader.setUniform("model", model.rootNode.children[0].getGlobalTransform().matrix)
        pipeline.shader.setUniform("combined", camera.combined)
        pipeline.shader.setUniform("colour", Vec4(1f, 0f, 0f, 1f))

        renderer.render(pipeline)
    }
}
