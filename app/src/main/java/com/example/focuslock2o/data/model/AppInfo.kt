package com.example.focuslock2o.data.model

import android.graphics.drawable.Drawable

data class AppInfo(
    val appName: String,
    val packageName: String,
    val icon: Drawable? = null,
    val isLocked: Boolean = false
)
