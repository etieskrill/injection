package org.etieskrill.engine.graphics.buffer

import org.etieskrill.engine.buffer.ByteBuffer
import org.etieskrill.engine.common.Disposable
import org.etieskrill.engine.graphics.GraphicsContext
import org.etieskrill.engine.graphics.gl.BufferCreationException
import org.etieskrill.engine.graphics.gl.GLUtils
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL15C
import org.lwjgl.opengl.GL30C
import org.lwjgl.opengl.GL43C

internal actual class StorageBufferObjectInstance<T>(
    actual override val descriptor: StorageBufferObject<T>,
    context: GraphicsContext
) : BufferObjectInstance<T>(descriptor, context), Disposable {

    private val indexBuffer = BufferUtils.createIntBuffer(4)

    init {
        context.withContext {
            descriptor.apply {
                bind(false)
                GL15C.glBufferData(
                    type.gl,
                    4L * Int.SIZE_BYTES + byteSize.toLong(),
                    toGLUsage(accessFrequency, accessType)
                )

                GLUtils.checkErrorThrowing("Failed to create buffer object of type ${type.name} with size of $byteSize") {
                    BufferCreationException(it)
                }
            }
        }
    }

    override fun init() { //looks weird, but this solves an initialisation order problem; descriptor is apparently not available in buffer object instance
    }

    actual override fun setData(buffer: ByteBuffer): Unit = context.withContext {
        val numElements = buffer.remaining / descriptor.accessor.elementByteSize
        check(numElements <= descriptor.numElements) {
            "Buffer overflow: tried to insert $numElements into buffer of size ${descriptor.numElements}"
        }
        check(buffer.remaining % descriptor.accessor.elementByteSize == 0L) {
            "Buffer contents do not align with element byte boundaries"
        }

        indexBuffer.rewind().put(numElements.toInt()).put(0).put(0).put(0)

        //FIXME clearing the buffer does not account for size and padding in beginning
        bind(false)
        GL15C.glBufferSubData(GL43C.GL_SHADER_STORAGE_BUFFER, 0L, indexBuffer.flip())
        GL15C.glBufferSubData(GL43C.GL_SHADER_STORAGE_BUFFER, 4L * Int.SIZE_BYTES, descriptor.buffer.buffer.flip())
    }

    //TODO check if bindings other than zero are retrievable from shader object at runtime
    fun bind(binding: Int) = context.withContext {
        if (context.storageBufferBindings[binding] != this) {
            GL30C.glBindBufferBase(GL43C.GL_SHADER_STORAGE_BUFFER, binding, id)
            context.storageBufferBindings[binding] = this
        }

        syncBuffer()
    }

    fun unbind(binding: Int) = context.withContext {
        if (context.storageBufferBindings[binding] != null) {
            GL30C.glBindBufferBase(GL43C.GL_SHADER_STORAGE_BUFFER, binding, 0)
            context.storageBufferBindings.remove(binding)
        }
    }

}
