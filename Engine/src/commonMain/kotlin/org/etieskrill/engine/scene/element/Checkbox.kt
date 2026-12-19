package org.etieskrill.engine.scene.element

import net.bifreus.kml.Vec2
import net.bifreus.kml.Vec4
import org.etieskrill.engine.graphics.text.Font
import org.etieskrill.engine.graphics.texture.Texture2D
import org.etieskrill.engine.graphics.texture.TextureType
import org.etieskrill.engine.input.Key
import org.etieskrill.engine.input.KeyEvent
import org.etieskrill.engine.input.KeyEventAction
import org.etieskrill.engine.scene.Batch
import org.etieskrill.engine.scene.Node

class Checkbox(
    var ticked: Boolean = false,
    var enabled: Boolean = true,
    var action: (Boolean) -> Unit
) : Node<Checkbox>() {

    companion object {
        private val sprite =
            Texture2D.createFromFile("textures/icons/tick-mark-flipped.png", TextureType.DIFFUSE)
    }

    init {
        colour = Vec4(0.1f)
        size = Vec2(Font.DEFAULT_FONT_SIZE.toFloat())
        scaleMode = ScaleMode.FIXED
    }

    override fun computeFixedSizes() {
        //TODO("invalidate() must invalidate entire node tree due to now content-aware scaling")
        if (!shouldFormat) return

        when (scaleMode) {
            ScaleMode.FIXED -> {
                formattedSize(size)
                computedFixedSize = true
            }

            ScaleMode.CONTENT -> {
                formattedSize(sprite.size)
                computedFixedSize = true
            }

            ScaleMode.GROW -> computedFixedSize = false
        }
    }

    override fun render(batch: Batch) {
        if (colour.w != 0f) batch.renderBox(absolutePosition, formattedSize, colour)
        if (ticked) batch.blit(sprite, absolutePosition, formattedSize, 0f)
    }

    override fun handleHit(event: KeyEvent, posX: Double, posY: Double): Boolean {
        if (!enabled || !doesHit(posX, posY)) return false
        if (event.action == KeyEventAction.RELEASE
            && event.key == Key.LEFT_MOUSE
        ) {
            ticked = !ticked
            this.action(ticked)
            return true
        }
        return false
    }

    //TODO handle hover

}
