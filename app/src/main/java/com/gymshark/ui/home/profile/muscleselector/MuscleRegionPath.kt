package com.gymshark.ui.home.profile.muscleselector

import android.graphics.Path
import com.gymshark.domain.models.MuscleRegion

data class MuscleSelectorAsset(
    val width: Float,
    val height: Float,
    val originX: Float,
    val originY: Float,
    val bodyPaths: List<Path>,
    val regions: List<MuscleRegionPath>
)

data class MuscleRegionPath(
    val nodeName: String,
    val group: MuscleRegion,
    val path: Path,
    val detailPath: Path?
)
