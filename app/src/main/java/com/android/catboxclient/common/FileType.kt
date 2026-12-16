package com.android.catboxclient.common

import java.util.Locale

/** 依副檔名分類，決定清單上顯示的圖示 */
enum class FileType {
    IMAGE, VIDEO, AUDIO, PDF, TEXT, APK, OTHER;

    companion object {
        fun fromFileName(fileName: String): FileType =
            when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
                "png", "jpg", "jpeg", "gif", "webp", "bmp", "heic", "heif", "avif", "svg" -> IMAGE
                "mp4", "mkv", "webm", "mov", "avi", "m4v", "3gp", "flv", "wmv" -> VIDEO
                "mp3", "m4a", "aac", "wav", "flac", "ogg", "oga", "opus", "wma", "amr" -> AUDIO
                "pdf" -> PDF
                "txt", "md", "log", "csv", "json", "xml", "html", "htm" -> TEXT
                "apk", "apks", "xapk", "apkm" -> APK
                else -> OTHER
            }
    }
}