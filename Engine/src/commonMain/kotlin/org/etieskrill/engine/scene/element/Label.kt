package org.etieskrill.engine.scene.element

import net.bifreus.kml.Vec4
import org.etieskrill.engine.graphics.text.Font
import org.etieskrill.engine.scene.Batch
import org.etieskrill.engine.scene.Node
import org.etieskrill.engine.scene.Node.ScaleMode.*
import kotlin.math.max

open class Label(
    text: String? = null,
    val font: Font = Font.getDefault()
) : Node<Label>() {

    var text: String? = text
        set(value) {
            if (field != value) invalidate()
            field = value
        }

    init {
        this.text = text
    }

    override fun computeFixedSizes() {
        if (!shouldFormat()) return

        when (scaleMode) {
            FIXED -> {
                formattedSize = size
                computedFixedSize = true
            }

            CONTENT -> {
                if (text == null) {
                    formattedSize(0)
                    computedFixedSize = true
                }

                var maxWidth = 0f
                var width = 0f
                var height = font.lineHeight.toFloat() + font.descent

                text?.let { font.getGlyphs(it) }?.forEach { glyph ->
                    width += glyph.advance.x
                    when (glyph.character) {
                        '\n' -> {
                            height += font.lineHeight
                            maxWidth = max(maxWidth, width)
                            width = 0f
                        }
                    }
                    maxWidth = max(maxWidth, width)
                }

                maxWidth += margin.z + margin.w
                height += margin.x + margin.w

                formattedSize(maxWidth, height) //TODO figure out or compute actual font line height and add toggle here
                computedFixedSize = true
            }

            GROW -> TODO("ScaleMode.GROW for Label")
        }
    }

    override fun render(batch: Batch) {
        text?.let { batch.renderText(it, font, absolutePosition) }
    }

}
