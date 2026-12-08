package io.github.etieskrill.games.circles

import net.bifreus.kml.Vec2
import net.bifreus.kml.Vec2c
import net.bifreus.kml.Vec4
import net.bifreus.kml.Vec4c
import net.bifreus.kml.deg
import net.bifreus.kml.lerp
import org.etieskrill.engine.graphics.renderer.Renderer
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

fun Main.renderCircle(
    circle: Circle,
    position: Vec2c,
    size: Float,
    renderer: Renderer,
    colourOverride: Vec4c? = null
) {
    if (colourOverride != null) TODO()

    val sdfs = mutableListOf<SDFShader.SDFVertex>()
    renderCircleSlot(circle, position, size, sdfs)

    sdfBuffer.setData(sdfs)

    pipeline.shader.apply {
        sdfLayers = sdfBuffer
        combined = camera.combined
        aspect = camera.aspectRatio
    }

    renderer.render(pipeline)
}

const val MRS = 0.3f

private fun renderCircleSlot(
    rune: CircleSlot,
    position: Vec2c,
    size: Float,
    sdfs: MutableList<SDFShader.SDFVertex>
) {
    when (rune) {
        is PrimaryRune, is ReceptacleRune, is StreamRune -> {
            val colour = rune.storedVis.maxByOrNull { it.value }?.key?.colour?.let { Vec4(it) } ?: Vec4(1f)
            colour.w *= lerp(0.2f, 1f, (rune.storedVis.maxByOrNull { it.value }?.value ?: 0f) / rune.visCapacity)

            //TODO draw rune
            // - add rune atlas
            drawTriangle(position, 0f, (1f - MRS) * size, 0.15f, colour, sdfs)
        }

        is Circle -> {
            val colour = rune.storedVis.maxByOrNull { it.value }?.key?.colour?.let { Vec4(it) } ?: Vec4(1f)
            colour.w *= lerp(0.2f, 1f, (rune.storedVis.maxByOrNull { it.value }?.value ?: 0f) / rune.visCapacity)

            for (i in 0..rune.numRings) {
                drawCircle(position, size * (1 + MRS * i), 0.005f, colour, sdfs)
            }

            for (ringIndex in 0..<rune.numRings) {
                val runeAngleStep = 360 / max(1, rune.runes.size)
                for ((runeIndex, runeAngle) in (0..<360 step runeAngleStep).withIndex()) {
                    if (ringIndex == 0) {
                        val angle = runeAngle.deg
                        val pos = Vec2(cos(angle), sin(angle)) * (size * (1f + MRS / 2f)) + position //TODO determine ring pos
                        drawCircle(pos, MRS * size, 0.02f, colour, sdfs, true)
                        rune.runes[runeIndex]?.let { renderCircleSlot(it, pos, MRS * size, sdfs) }
                    }

                    val auxRunes = rune.auxRunes.getOrNull(ringIndex)?.getOrNull(runeIndex) ?: continue
                    val auxRuneAngleStep = runeAngleStep / (1 + auxRunes.size)
                    for ((auxRuneIndex, auxRuneAngle) in (0..<runeAngleStep step auxRuneAngleStep).withIndex()) {
                        val angle = (runeAngle + (runeAngleStep / (1f + auxRunes.size)) + auxRuneAngle).deg
                        val pos = Vec2(cos(angle), sin(angle)) * (size * (1f + MRS * (0.5f + ringIndex))) + position
                        auxRunes.getOrNull(auxRuneIndex) ?: continue //TODO draw aux rune with rotation
                        drawTriangle(pos, 0f, (MRS / 3f) * size, 0.005f, colour, sdfs)
                    }
                }
            }

            rune.focalRune?.let { renderCircleSlot(it, position, size, sdfs) }
        }
    }
}

private fun drawCircle(
    position: Vec2c,
    size: Float,
    thickness: Float,
    colour: Vec4c,
    sdfs: MutableList<SDFShader.SDFVertex>,
    opaque: Boolean = false
) {
    if (opaque) {
        sdfs += SDFShader.SDFVertex(
            position = position, rotation = 0f, size = size, thickness = thickness, glowStrength = 0f,
            colour = Vec4.ONE,
            shapeType = SDFShader.SHAPE_CIRCLE, styleType = SDFShader.STYLE_FILLED, layerType = SDFShader.LAYER_SUB,
            blendStrength = 0f,
        )
    }
    sdfs += SDFShader.SDFVertex(
        position = position, rotation = 0f, size = size, thickness = thickness, glowStrength = 0.015f, colour = colour,
        shapeType = SDFShader.SHAPE_CIRCLE, styleType = SDFShader.STYLE_LINE, layerType = SDFShader.LAYER_ADD,
        blendStrength = 0f,
    )
}

private fun drawTriangle(
    position: Vec2c,
    rotation: Float,
    size: Float,
    thickness: Float,
    colour: Vec4c,
    sdfs: MutableList<SDFShader.SDFVertex>
) {
    sdfs += SDFShader.SDFVertex(
        position = position, rotation = rotation, size = size, thickness = thickness, glowStrength = 0.015f,
        colour = colour,
        shapeType = SDFShader.SHAPE_TRIANGLE, styleType = SDFShader.STYLE_LINE, layerType = SDFShader.LAYER_ADD,
        blendStrength = 0f
    )
}
