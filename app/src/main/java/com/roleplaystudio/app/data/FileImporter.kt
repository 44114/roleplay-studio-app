package com.roleplaystudio.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.roleplaystudio.app.SettingFile
import com.roleplaystudio.app.domain.Validation
import com.roleplaystudio.app.domain.ValidationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/** Reads user-picked .md/.txt documents without requesting storage permission. */
class FileImporter(private val context: Context) {
    suspend fun read(uris: List<Uri>): List<SettingFile> = withContext(Dispatchers.IO) {
        uris.mapIndexed { index, uri ->
            val name = displayName(uri) ?: "setting-${index + 1}.txt"
            Validation.validatePickedFileName(name)
            val bytes = try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    readLimited(input, MAX_PICKED_BYTES, name)
                } ?: throw IOException("Empty stream")
            } catch (validation: ValidationException) {
                throw validation
            } catch (_: Throwable) {
                throw ValidationException(I18n.t("无法读取文件「{name}」，请确认它是文本文件。", "name" to name))
            }
            val content = String(bytes, Charsets.UTF_8)
            Validation.validatePickedFile(name, content)
        }
    }

    private fun displayName(uri: Uri): String? = try {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) cursor.getString(index) else null
            } else {
                null
            }
        }
    } catch (_: Throwable) {
        null
    }

    private fun readLimited(input: InputStream, maxBytes: Int, name: String): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16_384)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) {
                throw ValidationException(
                    I18n.t(
                        "设定文件「{name}」过大，单个文件最多 {max} 个字符。",
                        "name" to name,
                        "max" to com.roleplaystudio.app.MAX_FILE_CHARS,
                    ),
                )
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    companion object {
        private const val MAX_PICKED_BYTES = 2_500_000
    }
}
