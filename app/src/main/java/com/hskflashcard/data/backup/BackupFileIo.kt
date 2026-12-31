package com.hskflashcard.data.backup

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BackupFileTooLargeException(val maxBytes: Long) :
    IOException("File exceeds maximum allowed size of $maxBytes bytes")

object BackupFileIo {
    private const val BUFFER_SIZE = 8192

    suspend fun writeText(
        context: Context,
        uri: Uri,
        content: String,
    ) = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val outputStream = try {
            resolver.openOutputStream(uri, "wt")
        } catch (_: IllegalArgumentException) {
            resolver.openOutputStream(uri)
        } catch (_: UnsupportedOperationException) {
            resolver.openOutputStream(uri)
        } ?: throw IOException("Cannot open output stream for backup file")

        outputStream.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
            stream.flush()
        }
    }

    suspend fun readTextWithLimit(
        context: Context,
        uri: Uri,
        maxBytes: Long = BackupManager.MAX_BACKUP_FILE_BYTES,
    ): String = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        try {
            resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.length > maxBytes) {
                    throw BackupFileTooLargeException(maxBytes)
                }
            }
        } catch (e: BackupFileTooLargeException) {
            throw e
        } catch (_: SecurityException) {
            // Fall through to stream check when provider restricts descriptor inspection.
        } catch (_: IOException) {
            // Fall through to stream check when provider does not expose a file descriptor length.
        }

        val inputStream = resolver.openInputStream(uri)
            ?: throw IOException("Cannot open input stream for backup file")

        inputStream.use { stream ->
            readStreamWithLimit(stream, maxBytes)
        }
    }

    internal fun readStreamWithLimit(
        inputStream: InputStream,
        maxBytes: Long,
    ): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        var totalRead = 0L

        while (true) {
            val read = inputStream.read(buffer)
            if (read == -1) break
            totalRead += read
            if (totalRead > maxBytes) {
                throw BackupFileTooLargeException(maxBytes)
            }
            output.write(buffer, 0, read)
        }

        return String(output.toByteArray(), Charsets.UTF_8)
    }
}
