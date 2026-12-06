package org.etieskrill.engine.graphics.buffer

import io.github.etieskrill.injection.extension.shader.Buffer
import io.github.etieskrill.injection.extension.shader.BufferAccessor
import org.etieskrill.engine.buffer.ByteBuffer
import org.etieskrill.engine.common.Disposable
import org.etieskrill.engine.graphics.GraphicsContext
import io.github.etieskrill.injection.extension.shader.ByteBuffer as DslByteBuffer

enum class BufferType { ARRAY, ELEMENT_ARRAY, STORAGE }
enum class BufferAccessFrequency { STATIC, STREAM, DYNAMIC }
enum class BufferAccessType { DRAW, READ, COPY }

open class BufferObject<T>(
    override val accessor: BufferAccessor<T>,
    val numElements: Int, //TODO when set by setData(elements: Collection<T>) this should return elements.size() instead of total buffer size

    val type: BufferType = BufferType.ARRAY,
    val accessFrequency: BufferAccessFrequency = BufferAccessFrequency.STATIC,
    val accessType: BufferAccessType = BufferAccessType.DRAW,
) : Buffer<T> {

    init {
        checkBufferObject()
    }

    open val byteSize: Int get() = accessor.elementByteSize * numElements

    /**
     * The CPU-side byte buffer backing this buffer object. Used for getting and setting data.
     * > **Important:** getting this property does **not** read the data from the GPU, use
     * [BufferObjectInstance.getData] for that instead.
     */
    //TODO add flag to retain buffer upon load, and use new buffer for each set by default
    override val buffer: ByteBuffer = ByteBuffer(byteSize.toLong())

    internal var clearVersion = 0L
    internal var version = 0L

    override fun setData(elements: Collection<T>) {
        check(elements.size <= numElements) {
            "Buffer overflow: tried to insert ${elements.size} elements into buffer of size $numElements"
        }
        accessor.map(elements, this)
        version++
    }

    override fun setData(data: DslByteBuffer) = setData(data as ByteBuffer, offset = 0)

    /**
     * Sets `this` buffer's data at [offset] to the values provided in [data].
     *
     * @param offset offset to the start of the buffer
     * @param data   the data to set in the buffer
     */
    fun setData(data: ByteBuffer, offset: Int = 0) {
        check(data.remaining <= byteSize - offset) { "Data buffer size exceeds capacity of BufferObject" }

        buffer.put(data, offset.toLong())
        version++
    }

    /**
     * Fills `this` buffer with zeroes.
     */
    fun clear() = clearVersion++

}

/**
 * Platform specific checks of buffer configuration.
 */
internal expect fun BufferObject<*>.checkBufferObject()

internal expect open class BufferObjectInstance<T> : Disposable {
    open val descriptor: BufferObject<T>
    val context: GraphicsContext

    internal var version: Long
    internal var clearVersion: Long

    /**
     * Returns a byte buffer containing the data in the buffer object. On the first call to this method (or getting
     * [BufferObject.buffer]), a new buffer sized to this buffer object is created, after which point this same object
     * is always returned.
     *
     * Writing to the buffer does not affect the [BufferObject]. Instead, [setData] can be used to write to the object.
     *
     * @return a buffer containing the buffer object's data
     */
    fun getData(): ByteBuffer
    open fun setData(buffer: ByteBuffer)

    override fun dispose()
}
