package com.example.media

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

object ShareHelper {

    fun shareMediaFile(context: Context, file: File, mimeType: String, title: String) {
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Created with Samar Editz • CREATE • EDIT • TRANSFORM")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun getExportCacheSizeMb(context: Context): String {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) return "0.0 MB"
        val bytes = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val mb = bytes / (1024.0 * 1024.0)
        return String.format("%.1f MB", mb)
    }

    fun clearExportCache(context: Context): Int {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) return 0
        var deleted = 0
        dir.listFiles()?.forEach {
            if (it.delete()) deleted++
        }
        return deleted
    }
}
