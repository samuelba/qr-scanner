package dev.samuelba.apps.core.barcode

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import dev.samuelba.apps.core.domain.codec.CodeImageExporter
import dev.samuelba.apps.core.domain.codec.ExportRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import javax.inject.Inject

internal class AndroidCodeImageExporter @Inject constructor(
    @ApplicationContext private val context: Context,
) : CodeImageExporter {

    override suspend fun saveToGallery(request: ExportRequest): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = CodeBitmapRenderer.render(request)
            val fileName = "${sanitize(request.fileName)}.png"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) saveScoped(bitmap, fileName) else saveLegacy(bitmap, fileName)
        }
    }

    override suspend fun exportForSharing(request: ExportRequest): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val directory = File(context.cacheDir, EXPORT_DIRECTORY).apply { mkdirs() }
            val file = File(directory, "${sanitize(request.fileName)}.png")
            file.outputStream().use { CodeBitmapRenderer.render(request).writePng(it) }
            FileProvider.getUriForFile(context, "${context.packageName}$AUTHORITY_SUFFIX", file).toString()
        }
    }

    private fun saveScoped(bitmap: Bitmap, fileName: String): String {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$ALBUM")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = checkNotNull(resolver.insert(collection, values)) { "Could not create the picture" }
        try {
            checkNotNull(resolver.openOutputStream(uri)) { "Could not open the picture" }.use { bitmap.writePng(it) }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            throw error
        }
        return uri.toString()
    }

    @Suppress("DEPRECATION")
    private fun saveLegacy(bitmap: Bitmap, fileName: String): String {
        val pictures = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val directory = File(pictures, ALBUM).apply { mkdirs() }
        val file = File(directory, fileName)
        file.outputStream().use { bitmap.writePng(it) }
        MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("image/png"), null)
        return file.toURI().toString()
    }

    private fun Bitmap.writePng(stream: OutputStream) {
        check(compress(Bitmap.CompressFormat.PNG, 100, stream)) { "Could not write the picture" }
    }

    private fun sanitize(name: String): String =
        name.replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_').take(60).ifEmpty { "qr-code" }

    private companion object {
        const val ALBUM = "QR Scanner"
        const val EXPORT_DIRECTORY = "exports"
        const val AUTHORITY_SUFFIX = ".qrscanner.fileprovider"
    }
}
