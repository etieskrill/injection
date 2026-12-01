package org.etieskrill.engine.graphics.shader

import io.github.etieskrill.injection.extension.shader.AbstractShader
import io.github.etieskrill.injection.extension.shader.BufferAccessor
import io.github.etieskrill.injection.extension.shader.StorageBuffer
import io.github.etieskrill.injection.extension.shader.Texture
import io.github.etieskrill.injection.extension.shader.Texture2D
import io.github.etieskrill.injection.extension.shader.Texture2DArray
import io.github.etieskrill.injection.extension.shader.Texture2DArrayShadow
import io.github.etieskrill.injection.extension.shader.Texture2DShadow
import io.github.etieskrill.injection.extension.shader.TextureCubeMap
import io.github.etieskrill.injection.extension.shader.TextureCubeMapArray
import io.github.etieskrill.injection.extension.shader.TextureCubeMapArrayShadow
import io.github.etieskrill.injection.extension.shader.TextureCubeMapShadow
import io.github.oshai.kotlinlogging.KotlinLogging
import net.bifreus.kml.Mat2
import net.bifreus.kml.Mat2c
import net.bifreus.kml.Mat3
import net.bifreus.kml.Mat3c
import net.bifreus.kml.Mat4
import net.bifreus.kml.Mat4c
import net.bifreus.kml.Vec2
import net.bifreus.kml.Vec2c
import net.bifreus.kml.Vec2i
import net.bifreus.kml.Vec2ic
import net.bifreus.kml.Vec3
import net.bifreus.kml.Vec3c
import net.bifreus.kml.Vec4
import net.bifreus.kml.Vec4c
import org.etieskrill.engine.common.Disposable
import org.etieskrill.engine.graphics.GraphicsContext
import org.etieskrill.engine.graphics.buffer.StorageBufferObject
import org.etieskrill.engine.graphics.framebuffer.DirectionalShadowMap
import org.etieskrill.engine.graphics.framebuffer.PointShadowMap
import org.etieskrill.engine.graphics.framebuffer.PointShadowMapArray
import org.etieskrill.engine.graphics.texture.ArrayTexture2D
import org.etieskrill.engine.util.resourceExists
import kotlin.reflect.KClass

private val logger = KotlinLogging.logger {}

abstract class Shader protected constructor(
    internal val shaderFiles: List<String>,
    internal val strictUniformDetection: Boolean = true
) : AbstractShader {

    internal val uniforms = mutableMapOf<String, Uniform>()
    internal val uniformArrays = mutableMapOf<String, ArrayUniform>()
    internal val storageBuffers = mutableMapOf<String, StorageBufferBinding>()
    internal var version: Long = 0L

    init {
        shaderFiles.forEach { require(resourceExists(it)) { "Shader file '$it' does not exist" } }
    }

    override fun setUniform(name: String, value: Any) {
        val uniform = uniforms[name]
            ?: if (!strictUniformDetection) return
            else error("Failed to find uniform by name: $name in shader ${this::class.simpleName ?: this::class}")
        if (
            value::class != uniform.type.clazz && value::class != uniform.type.constClass
            && uniform.type == UniformType.STRUCT && !value::class.hasSupertype<UniformMappable>()
        ) {
            logger.warn { "Tried setting uniform ${uniform.name} of type ${uniform.type} to incompatible value of type ${value::class.simpleName}" }
            return
        }

//        if (uniform.value == value) return //FIXME idiot idiot idiot you have to use a proxy/in-place settable object anyway

        uniform.value = value
        uniform.version++
    }

    override fun setTexture(name: String, texture: Texture) {
        val uniform = uniforms[name]!! //TODO strict uniforms
//        if (uniform.value == texture) return //FIXME store the version of the last set, and compare with new one instead or short circuit
        if (texture::class != uniform.type.clazz && texture::class != uniform.type.constClass) {
            logger.warn { "Tried setting texture ${uniform.name} of type ${uniform.type} to incompatible value of type ${texture::class.simpleName}" }
            return
        }

        uniform.value = texture
        uniform.version++
    }

    override fun addUniform(name: String, type: KClass<*>) {
        val uniformType = UniformType.from(type)
        if (uniformType == null) {
            logger.warn { "Failed to add uniform $name; type ${type.simpleName} is not a valid uniform type" }
            return
        }
        uniforms[name] = Uniform(name, uniformType)
        version++
    }

    override fun setUniformArray(name: String, value: Array<Any>) {
        val uniform = uniformArrays[name]
            ?: if (!strictUniformDetection) return
            else error("Failed to find uniform array by name: $name in shader ${this::class.simpleName ?: this::class}")
        if (value.isEmpty()
            || (value[0]::class != uniform.elementType.clazz && value[0]::class != uniform.elementType.constClass
                    && uniform.elementType == UniformType.STRUCT && !value[0]::class.hasSupertype<UniformMappable>())
        ) {
            logger.warn { "Tried setting uniform array ${uniform.name} with element type ${uniform.elementType} to incompatible value of type ${value[0]::class.simpleName}" }
            return
        }

//        if (uniform.value.contentEquals(value)) return

        uniform.value = value
        uniform.version++
    }

    override fun setUniformArray(name: String, index: Int, value: Any) {
        val uniform = uniformArrays[name]
            ?: if (!strictUniformDetection) return
            else error("Failed to find uniform array by name: $name in shader ${this::class.simpleName ?: this::class}")
        if (index + 1 > uniform.size) {
            logger.warn { "Tried setting uniform array element at index $index when array only has ${uniform.size} elements" }
            return
        }
        if (
            value::class != uniform.elementType.clazz && value::class != uniform.elementType.constClass
            && uniform.elementType == UniformType.STRUCT && !value::class.hasSupertype<UniformMappable>()
        ) {
            logger.warn { "Tried setting uniform array element ${uniform.name}[$index] with type ${uniform.elementType} to incompatible value of type ${value::class.simpleName}" }
            return
        }

//        if (uniform.value?.get(index) == value) return

        uniform.value?.set(index, value)
        uniform.version++
    }

    override fun addUniformArray(name: String, size: Int, type: KClass<*>) {
        val uniformType = UniformType.from(type)
        if (uniformType == null) {
            logger.warn { "Failed to add uniform array $name; element type ${type.simpleName} is not a valid uniform type" }
            return
        }
        uniformArrays[name] = ArrayUniform(name, uniformType, size)
        version++
    }

    override fun setStorageBuffer(blockName: String, buffer: StorageBuffer<*>) {
        val storageBuffer = storageBuffers[blockName]
            ?: if (!strictUniformDetection) return
            else error("Failed to find storage buffer by name: $blockName in shader ${this::class.simpleName ?: this::class}")

        if (storageBuffer.value == buffer) return

        storageBuffer.value = buffer
        storageBuffer.version++
    }

    override fun addStorageBuffer(blockName: String, layout: BufferAccessor<*>) {
        storageBuffers[blockName] = StorageBufferBinding(blockName)
        version++
    }

}

internal expect class ShaderInstance : Disposable {
    val descriptor: Shader
    val context: GraphicsContext

    override fun dispose()
}

enum class ShaderType { VERTEX, GEOMETRY, FRAGMENT, COMPOSITE }

internal data class ShaderFile(
    val name: String,
    val type: ShaderType,
    val source: String
)

enum class UniformType(val glslName: String?, val clazz: KClass<*>, val constClass: KClass<*>? = null) {
    // @formatter:off
    INT("int", Int::class),
    FLOAT("float", Float::class),
    DOUBLE("double", Double::class),
    BOOL("bool", Boolean::class),
    VEC2("vec2", Vec2::class, Vec2c::class), //TODO these really need to check for assignability instead
    VEC2I("vec2i", Vec2i::class, Vec2ic::class),
    VEC3("vec3", Vec3::class, Vec3c::class),
    VEC4("vec4", Vec4::class, Vec4c::class),
    MAT2("mat2", Mat2::class, Mat2c::class),
    MAT3("mat3", Mat3::class, Mat3c::class),
    MAT4("mat4", Mat4::class, Mat4c::class),
    TEXTURE_2D("sampler2D", Texture2D::class, org.etieskrill.engine.graphics.texture.Texture2D::class),
    TEXTURE_2D_ARRAY("sampler2DArray", Texture2DArray::class, ArrayTexture2D::class),
    TEXTURE_2D_SHADOW("sampler2DShadow", Texture2DShadow::class, DirectionalShadowMap::class),
    TEXTURE_2D_ARRAY_SHADOW("sampler2DArrayShadow", Texture2DArrayShadow::class),
    TEXTURE_CUBE_MAP("samplerCube", TextureCubeMap::class, org.etieskrill.engine.graphics.texture.TextureCubeMap::class),
    TEXTURE_CUBE_MAP_ARRAY("samplerCubeArray", TextureCubeMapArray::class, org.etieskrill.engine.graphics.texture.TextureCubeMapArray::class),
    TEXTURE_CUBE_MAP_SHADOW("samplerCubeShadow", TextureCubeMapShadow::class, PointShadowMap::class),
    TEXTURE_CUBE_MAP_ARRAY_SHADOW("samplerCubeArrayShadow", TextureCubeMapArrayShadow::class, PointShadowMapArray::class),
    STRUCT(null, UniformMappable::class);
    // @formatter:on

    companion object {
        //TODO assignable instead of match?
        fun from(klass: KClass<*>): UniformType? = when {
            klass.hasSupertype<UniformMappable>() -> STRUCT
            else -> entries.find { klass == it.clazz || klass == it.constClass }
        }
    }
}

private inline fun <reified T> KClass<*>.hasSupertype() = hasSupertype(T::class)
private fun KClass<*>.hasSupertype(type: KClass<*>): Boolean {
    if (this == type) return true
    return supertypes.any { (it.classifier as? KClass<*>)?.hasSupertype(type) == true }
}

fun main() {
}

internal data class Uniform(
    val name: String,
    val type: UniformType
) {
    var value: Any? = null
    var version: Long = 0L
}

internal data class ArrayUniform(
    val name: String,
    val elementType: UniformType,
    val size: Int
) {
    var value: Array<Any>? = null
    var version: Long = 0L
}

internal data class StorageBufferBinding(
    val blockName: String
) {
    var value: StorageBuffer<*>? = null
    var version: Long = 0L
}
