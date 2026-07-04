package com.gymshark.ui.home.profile.muscleselector

import android.content.Context
import android.graphics.Path
import android.util.Xml
import androidx.core.graphics.PathParser
import com.gymshark.R
import org.xmlpull.v1.XmlPullParser

class MuscleRegionPathFactory(
    private val context: Context
) {
    private val cache = mutableMapOf<MuscleViewSide, MuscleSelectorAsset>()

    fun load(side: MuscleViewSide): MuscleSelectorAsset =
        cache.getOrPut(side) {
            parse(
                when (side) {
                    MuscleViewSide.FRONT -> R.raw.muscle_selector_front
                    MuscleViewSide.BACK -> R.raw.muscle_selector_back
                }
            )
    }

    private fun parse(rawResId: Int): MuscleSelectorAsset {
        val parser = Xml.newPullParser()
        val bodyPaths = mutableListOf<Path>()
        val regions = mutableListOf<MuscleRegionPath>()
        var width = DEFAULT_WIDTH
        var height = DEFAULT_HEIGHT
        var originX = 0f
        var originY = DEFAULT_HEIGHT * 0.5f

        context.resources.openRawResource(rawResId).bufferedReader().use { reader ->
            parser.setInput(reader)
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType != XmlPullParser.START_TAG) continue

                when (parser.name) {
                    "muscleSelectorAsset" -> {
                        width = parser.floatAttr("viewportWidth") ?: DEFAULT_WIDTH
                        height = parser.floatAttr("viewportHeight") ?: DEFAULT_HEIGHT
                        originX = parser.floatAttr("originX") ?: 0f
                        originY = parser.floatAttr("originY") ?: height * 0.5f
                    }

                    "bodyPath" -> {
                        parser.stringAttr("pathData")?.toPath()?.let(bodyPaths::add)
                    }

                    "region" -> {
                        val nodeName = parser.stringAttr("nodeName") ?: continue
                        val region = MuscleNodeMapper.regionForNode(nodeName) ?: continue
                        val path = parser.stringAttr("pathData")?.toPath() ?: continue
                        val detail = parser.stringAttr("detailData")?.toPath()
                        regions += MuscleRegionPath(
                            nodeName = nodeName,
                            group = region,
                            path = path,
                            detailPath = detail
                        )
                    }
                }
            }
        }

        return MuscleSelectorAsset(
            width = width,
            height = height,
            originX = originX,
            originY = originY,
            bodyPaths = bodyPaths,
            regions = regions
        )
    }

    private fun XmlPullParser.stringAttr(name: String): String? =
        getAttributeValue(null, name)

    private fun XmlPullParser.floatAttr(name: String): Float? =
        stringAttr(name)?.toFloatOrNull()

    private fun String.toPath(): Path? =
        runCatching { PathParser.createPathFromPathData(this) }.getOrNull()

    private companion object {
        const val DEFAULT_WIDTH = 286f
        const val DEFAULT_HEIGHT = 640f
    }
}
