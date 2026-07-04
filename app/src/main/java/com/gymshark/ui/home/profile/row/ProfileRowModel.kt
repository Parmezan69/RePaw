package com.gymshark.ui.home.profile.row

import androidx.annotation.DrawableRes

data class ProfileRowModel(
    val title: String,
    val value: String,
    @DrawableRes val iconRes: Int? = null,
    val enabled: Boolean = true
)
