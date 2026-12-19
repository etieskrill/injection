package org.etieskrill.engine.scene.container

import net.bifreus.kml.Vec4
import org.etieskrill.engine.input.KeyEvent
import org.etieskrill.engine.scene.Batch
import org.etieskrill.engine.scene.Node
import org.etieskrill.engine.scene.getPreferredNodePosition

/**
 * A node with a single child.
 */
open class Container(child: Node<*>? = null) : Node<Container>() {

    var child: Node<*>? = child
        set(value) {
            invalidate()
            value?.parent = this
            field = value
        }

    private val highlightColour = Vec4(0.5f, 0.5f, 0.5f, 0.33f)

    init {
        this.child = child //setter is not called on property initialisation
    }

    override fun update(delta: Double) {
        child?.update(delta)
    }

    override fun computeFixedSizes() {
        if (!shouldFormat) return

        child?.let { child ->
            child.computeFixedSizes()

            when (scaleMode) {
                ScaleMode.FIXED -> {
                    computedFixedSize = true
                    formattedSize = size
                }

                ScaleMode.CONTENT -> {
                    if (child.scaleMode == ScaleMode.GROW
                        || !child.computedFixedSize
                    ) {
                        computedFixedSize = false
                        return
                    }

                    formattedSize(child.formattedSize)
                    computedFixedSize = true
                }

                ScaleMode.GROW -> computedFixedSize = false
            }
        }
    }

    override fun layout() {
        if (!shouldFormat()) return

        child?.run {
            if (scaleMode == ScaleMode.GROW) {
                formattedSize = this@Container.formattedSize
                computedFixedSize = true
            }
            layout()
            position = getPreferredNodePosition(
                this@Container.formattedSize,
                this
            )
        }
    }

    override fun render(batch: Batch) {
        if (renderedColour.w != 0f) {
            batch.renderBackground(
                absolutePosition, formattedSize, renderedColour,
                2f, if (focused) highlightColour else Vec4(0f)
            )
        }

        child?.render(batch)
    }

    override fun handleHit(event: KeyEvent, posX: Double, posY: Double) = when {
        !doesHit(posX, posY) -> false
        child == null -> false
        else -> child!!.handleHit(event, posX, posY)
    }

    override fun handleKey(event: KeyEvent) =
        child?.handleKey(event) ?: false

    override fun handleHover(posX: Double, posY: Double) = when {
        !doesHit(posX, posY) -> false
        child == null -> false
        else -> child!!.handleHover(posX, posY)
    }

    override fun handleDrag(deltaX: Double, deltaY: Double, posX: Double, posY: Double) = when {
        !doesHit(posX, posY) -> false
        child == null -> false
        else -> child!!.handleDrag(deltaX, deltaY, posX, posY)
    }

}