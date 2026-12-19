package org.etieskrill.engine.scene.element

import net.bifreus.kml.Vec4
import org.etieskrill.engine.input.KeyEvent
import org.etieskrill.engine.input.Key
import org.etieskrill.engine.input.KeyEventAction
import org.etieskrill.engine.scene.Node
import org.etieskrill.engine.scene.container.Container

typealias SimpleAction = suspend () -> Unit

/**
 * A node with a single child, which runs an action when hit.
 * <p>
 * This intercepts the event, i.e. the hit is not propagated to the child.
 */
class Button(
    child: Node<*> = Label("<no content>"),
    private var enabled: Boolean = true,
    var action: SimpleAction = {}
) : Container(child) {

    init {
        colour = Vec4(0.8f, 0.8f, 0.8f, 0.2f)

        if (child is Label && child.margin == Vec4.ZERO) {
            child.margin = Vec4(0.2f * child.font.pixelSize.y).apply { x = 0f }
        }

        if (enabled) enable()
        else disable()
    }

    override fun handleHit(event: KeyEvent, posX: Double, posY: Double): Boolean {
        if (!enabled || !doesHit(posX, posY)) return false
        if (event.key == Key.LEFT_MOUSE && event.action == KeyEventAction.RELEASE) {
            requestFocus()
            ui { action() }
            return true
        }
        return false
    }

    override fun handleKey(event: KeyEvent): Boolean {
        if (!enabled || !focused) return false
        if (event.key == Key.ENTER && event.action == KeyEventAction.RELEASE) {
            requestFocus()
            ui { action() }
            return true
        }
        return false
    }

    fun enable() {
        enabled = true
        renderedColour(colour)
        child?.let { renderedColour(colour) }
    }

    fun disable() {
        enabled = false
        renderedColour(colour * 0.75f)
        child?.let { renderedColour(colour * 0.75f) }
    }

}
