package com.android.catboxclient.common

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Subject
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.FilePresent
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.ui.graphics.vector.ImageVector

internal val FileType.icon: ImageVector
    get() = when (this) {
        FileType.IMAGE -> Icons.Default.Image
        FileType.VIDEO -> Icons.Default.Movie
        FileType.AUDIO -> Icons.Default.MusicNote
        FileType.PDF -> Icons.Default.PictureAsPdf
        FileType.TEXT -> Icons.AutoMirrored.Filled.Subject
        FileType.APK -> Icons.Default.Android
        FileType.OTHER -> Icons.Default.FilePresent
    }