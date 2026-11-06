package com.gymshark.ui.home.profile.muscleselector

import android.content.res.AssetManager
import com.gymshark.domain.models.MuscleRegion
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** Loader for the bundled, uncompressed atlas: identity nodes, float positions/normals,
 * unsigned-short triangle indices. Rejects incompatible replacements explicitly. */
internal object AnatomyMesh {
    data class Part(val region: MuscleRegion?, val first: Int, val count: Int)
    data class Model(val vertices: FloatBuffer, val parts: List<Part>)

    fun regionFor(group: String): MuscleRegion? = when (group) {
        "Chest" -> MuscleRegion.CHEST
        "Lats", "Upper back", "Lower back", "Trapezius", "Spinal extensors", "Teres major" -> MuscleRegion.BACK
        "Deltoids", "Rotator cuff" -> MuscleRegion.SHOULDERS
        "Biceps" -> MuscleRegion.BICEPS
        "Triceps" -> MuscleRegion.TRICEPS
        "Forearms" -> MuscleRegion.FOREARMS
        "Abdominals" -> MuscleRegion.ABS
        "Obliques" -> MuscleRegion.OBLIQUES
        "Glutes" -> MuscleRegion.GLUTES
        "Quadriceps" -> MuscleRegion.QUADS
        "Hamstrings" -> MuscleRegion.HAMSTRINGS
        "Calves" -> MuscleRegion.CALVES
        else -> null // Context anatomy is visible but never selects an unrelated group.
    }

    fun load(assets: AssetManager): Model {
        val bytes = assets.open("models/muscle_selector.glb").use { it.readBytes() }
        val bin = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        require(bin.getInt(0) == 0x46546c67 && bin.getInt(4) == 2)
        val jsonLength = bin.getInt(12)
        val json = JSONObject(String(bytes, 20, jsonLength, Charsets.UTF_8))
        val binaryStart = 20 + jsonLength + 8
        val accessors = json.getJSONArray("accessors")
        val views = json.getJSONArray("bufferViews")
        val nodes = json.getJSONArray("nodes")
        val meshes = json.getJSONArray("meshes")
        fun offset(accessor: JSONObject): Int = binaryStart +
            views.getJSONObject(accessor.getInt("bufferView")).optInt("byteOffset") + accessor.optInt("byteOffset")
        fun floatAt(index: Int, vertex: Int, component: Int): Float {
            val accessor = accessors.getJSONObject(index)
            require(accessor.getInt("componentType") == 5126)
            val stride = views.getJSONObject(accessor.getInt("bufferView")).optInt("byteStride", 12)
            return bin.getFloat(offset(accessor) + vertex * stride + component * 4)
        }
        val groups = linkedMapOf<MuscleRegion?, MutableList<Float>>()
        val min = FloatArray(3) { Float.POSITIVE_INFINITY }
        val max = FloatArray(3) { Float.NEGATIVE_INFINITY }
        for (n in 0 until nodes.length()) {
            val node = nodes.getJSONObject(n)
            require(listOf("matrix", "translation", "rotation", "scale", "children").none { node.has(it) })
            if (!node.has("mesh")) continue
            val region = regionFor(node.optJSONObject("extras")?.optString("group").orEmpty())
            val target = groups.getOrPut(region) { ArrayList() }
            val primitives = meshes.getJSONObject(node.getInt("mesh")).getJSONArray("primitives")
            for (p in 0 until primitives.length()) {
                val primitive = primitives.getJSONObject(p)
                require(primitive.optInt("mode", 4) == 4)
                val attrs = primitive.getJSONObject("attributes")
                val position = attrs.getInt("POSITION")
                val normal = attrs.getInt("NORMAL")
                val indices = accessors.getJSONObject(primitive.getInt("indices"))
                require(indices.getInt("componentType") == 5123)
                for (i in 0 until indices.getInt("count")) {
                    val vertex = bin.getShort(offset(indices) + i * 2).toInt() and 0xffff
                    for (axis in 0..2) {
                        val v = floatAt(position, vertex, axis)
                        target.add(v)
                        min[axis] = minOf(min[axis], v)
                        max[axis] = maxOf(max[axis], v)
                    }
                    for (axis in 0..2) target.add(floatAt(normal, vertex, axis))
                }
            }
        }
        val center = FloatArray(3) { (min[it] + max[it]) / 2f }
        val scale = 1.8f / (max[1] - min[1])
        val count = groups.values.sumOf { it.size }
        val vertices = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        val parts = mutableListOf<Part>()
        groups.forEach { (region, data) ->
            val first = vertices.position() / 6
            data.forEachIndexed { index, value ->
                val axis = index % 6
                vertices.put(if (axis < 3) (value - center[axis]) * scale else value)
            }
            parts += Part(region, first, data.size / 6)
        }
        vertices.position(0)
        return Model(vertices, parts)
    }
}
