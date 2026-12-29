package com.opensung.sketch

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Saving, sharing and Opensung Notes hand-off for finished sketches. */
object SketchExport {

    private const val NOTES_PACKAGE = "com.neddy.nnotes"
    private const val NOTES_ACTION = "com.neddy.nnotes.action.NEW_NOTE"
    private val NOTES_PACKAGES = listOf(NOTES_PACKAGE, "$NOTES_PACKAGE.debug")

    /** Save a PNG into Pictures/Opensung Sketch through MediaStore. Returns the display name. */
    fun save(context: Context, bitmap: Bitmap): String? {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val name = "opensung-sketch-$stamp.png"
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Opensung Sketch")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri: Uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return try {
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: return null
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            name
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }

    private fun writeCache(context: Context, bitmap: Bitmap): File? = try {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "opensung-sketch-share.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        file
    } catch (t: Throwable) {
        null
    }

    private fun uriFor(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.files", file)

    /** Save to cache and open the Android share sheet. */
    fun share(context: Context, bitmap: Bitmap): Boolean {
        val file = writeCache(context, bitmap) ?: return false
        val uri = uriFor(context, file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newUri(context.contentResolver, "Opensung sketch", uri)
        }
        return try {
            context.startActivity(Intent.createChooser(send, "Share sketch"))
            true
        } catch (t: Throwable) {
            false
        }
    }

    fun notesInstalled(context: Context): String? {
        val pm = context.packageManager
        for (pkg in NOTES_PACKAGES) {
            if (runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess) return pkg
        }
        val probe = Intent(NOTES_ACTION)
        val match = runCatching { pm.queryIntentActivities(probe, 0) }.getOrDefault(emptyList())
            .firstOrNull { it.activityInfo?.packageName?.startsWith(NOTES_PACKAGE) == true }
        return match?.activityInfo?.packageName
    }

    /** Hand the finished sketch to Opensung Notes as the first page of a new note. */
    fun sendToNotes(context: Context, bitmap: Bitmap): Boolean {
        val pkg = notesInstalled(context) ?: return false
        val file = writeCache(context, bitmap) ?: return false
        val uri = uriFor(context, file)
        val intent = Intent(NOTES_ACTION).setPackage(pkg).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(context.contentResolver, "Opensung sketch", uri)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (t: Throwable) {
            val send = Intent(Intent.ACTION_SEND).setPackage(pkg).setType("image/png").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newUri(context.contentResolver, "Opensung sketch", uri)
            }
            runCatching { context.startActivity(send) }.isSuccess
        }
    }
}
