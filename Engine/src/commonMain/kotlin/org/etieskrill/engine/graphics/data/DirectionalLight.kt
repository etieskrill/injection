package org.etieskrill.engine.graphics.data

import net.bifreus.kml.Vec3
import net.bifreus.kml.Vec3c
import org.etieskrill.engine.graphics.shader.UniformMappable
import org.etieskrill.engine.graphics.shader.UniformMapper

data class DirectionalLight(
    val direction: Vec3c,

    val ambient: Vec3c = Vec3(1f),
    val diffuse: Vec3c = Vec3(1f),
    val specular: Vec3c = Vec3(1f),
) : UniformMappable {

    @Suppress("KotlinConstantConditions")
    override fun map(mapper: UniformMapper): Boolean = mapper.run {
        map("direction", direction)
        map("ambient", ambient)
        map("diffuse", diffuse)
        map("specular", specular)
        true
    }

}
