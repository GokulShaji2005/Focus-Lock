package com.example.focuslock2o.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.example.focuslock2o.data.model.AppInfo
import com.example.focuslock2o.data.preferences.PreferenceManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow

class AppRepository(private val context: Context, private val preferenceManager: PreferenceManager) {

    fun getAppsWithLockStatus(): Flow<List<AppInfo>> {
        val installedAppsFlow = flow {
            val packageManager = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val apps = packageManager.queryIntentActivities(intent, 0)

            val appList = apps.map {
                AppInfo(
                    appName = it.loadLabel(packageManager).toString(),
                    packageName = it.activityInfo.packageName,
                    icon = it.loadIcon(packageManager),
                    isLocked = false
                )
            }.distinctBy { it.packageName }
                .sortedBy { it.appName.lowercase() }
            
            emit(appList)
        }

        return combine(installedAppsFlow, preferenceManager.lockedApps) { installedApps, lockedPackageNames ->
            installedApps.map { app ->
                app.copy(isLocked = lockedPackageNames.contains(app.packageName))
            }
        }
    }

    suspend fun toggleAppLock(packageName: String) {
        preferenceManager.toggleAppLock(packageName)
    }
}
