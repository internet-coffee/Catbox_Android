package com.android.catboxclient

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri

private const val CLIP_LABEL = "URL"

/** 複製文字到剪貼簿 */
fun Context.copyToClipboard(text: String) {
    val clipboard = getSystemService(ClipboardManager::class.java)
    clipboard.setPrimaryClip(ClipData.newPlainText(CLIP_LABEL, text))
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        Toast.makeText(this, R.string.toast_copied, Toast.LENGTH_SHORT).show()
    }
}

fun Context.openInBrowser(url: String) {
    try {
        CustomTabsIntent.Builder().build().launchUrl(this, url.toUri())
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(this, R.string.error_open_link, Toast.LENGTH_SHORT).show()
    }
}

fun Context.shareText(text: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    startActivity(Intent.createChooser(sendIntent, getString(R.string.action_share)))
}