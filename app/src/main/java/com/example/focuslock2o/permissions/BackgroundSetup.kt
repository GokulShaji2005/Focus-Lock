package com.example.focuslock2o.permissions

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * Extra settings some phone brands need before a background app can show the block screen.
 * Android can't report whether they are on, so the app can only explain them.
 */
object BackgroundSetup {

    private val xiaomi = listOf(
        "Under Other permissions, allow \"Display pop-up windows while running in the background\".",
        "Turn on Autostart.",
        "Set Battery saver to \"No restrictions\"."
    )
    private val vivo = listOf(
        "Allow pop-up windows while running in the background.",
        "Turn on Autostart.",
        "Allow high background power use."
    )
    private val oppo = listOf(
        "Allow auto launch.",
        "Allow background activity in the battery settings."
    )
    private val huawei = listOf(
        "Under App launch, manage Focus Lock manually and turn on all three switches."
    )
    private val other = listOf(
        "Check that \"Display over other apps\" is allowed.",
        "Set the battery setting to \"Unrestricted\"."
    )

    private fun brandSteps(manufacturer: String): List<String>? = when (manufacturer.lowercase()) {
        "xiaomi", "redmi", "poco" -> xiaomi
        "vivo", "iqoo" -> vivo
        "oppo", "realme", "oneplus" -> oppo
        "huawei", "honor" -> huawei
        else -> null
    }

    /** True for brands known to need more than Android's own permissions. */
    fun isNeeded(manufacturer: String): Boolean = brandSteps(manufacturer) != null

    fun steps(manufacturer: String): List<String> = brandSteps(manufacturer) ?: other

    /** Opens the closest settings page the phone has for these steps. */
    fun openSettings(context: Context, manufacturer: String) {
        val appDetails = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
        // Xiaomi's "Other permissions" page isn't part of Android, so it may be missing.
        val xiaomiPermissions = Intent("miui.intent.action.APP_PERM_EDITOR")
            .setClassName(
                "com.miui.securitycenter",
                "com.miui.permcenter.permissions.PermissionsEditorActivity"
            )
            .putExtra("extra_pkgname", context.packageName)

        val opened = brandSteps(manufacturer) === xiaomi &&
            runCatching { context.startActivity(xiaomiPermissions) }.isSuccess
        if (!opened) context.startActivity(appDetails)
    }
}
