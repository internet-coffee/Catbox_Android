package com.android.catboxclient.update

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log

private const val TAG = "AppVersion"

fun Context.appVersionName(): String? = try {
    val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(packageName, 0)
    }
    info.versionName
} catch (e: PackageManager.NameNotFoundException) {
    Log.w(TAG, "Could not read the app's own package info", e)
    null
}