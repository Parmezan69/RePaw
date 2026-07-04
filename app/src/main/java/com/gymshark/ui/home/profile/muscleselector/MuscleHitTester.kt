package com.gymshark.ui.home.profile.muscleselector

import android.graphics.Matrix
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Region
import com.gymshark.domain.models.MuscleRegion

class MuscleHitTester {
    private val hitRegions = mutableListOf<HitRegion>()

    fun rebuild(
        regions: List<MuscleRegionPath>,
        transform: Matrix,
        width: Int,
        height: Int
    ) {
        hitRegions.clear()
        regions.forEach { regionPath ->
            val screenPath = Path(regionPath.path)
            screenPath.transform(transform)
            val bounds = RectF()
            screenPath.computeBounds(bounds, true)
            val clip = Region(0, 0, width, height)
            val region = Region()
            region.setPath(
                screenPath,
                Region(
                    Rect(
                        bounds.left.toInt() - HIT_SLOP,
                        bounds.top.toInt() - HIT_SLOP,
                        bounds.right.toInt() + HIT_SLOP,
                        bounds.bottom.toInt() + HIT_SLOP
                    )
                )
            )
            region.op(clip, Region.Op.INTERSECT)
            hitRegions += HitRegion(regionPath.group, region)
        }
    }

    fun hit(x: Int, y: Int): MuscleRegion? =
        hitRegions.asReversed().firstOrNull { it.region.contains(x, y) }?.group

    private data class HitRegion(
        val group: MuscleRegion,
        val region: Region
    )

    private companion object {
        const val HIT_SLOP = 2
    }
}
