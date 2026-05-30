package com.example.downloader

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.TimeUnit

sealed class DownloadResult {
    data class Success(val fileUri: Uri?, val fileName: String) : DownloadResult()
    data class Error(val message: String) : DownloadResult()
}

object MediaDownloader {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun downloadMedia(
        context: Context,
        url: String,
        fileName: String,
        mimeType: String,
        isAudio: Boolean,
        onProgress: (percent: Int, bytesWritten: Long, totalBytes: Long, speedBps: Double) -> Unit
    ): DownloadResult = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36")
                .header("Accept", "*/*")
                .header("Accept-Language", "es-ES,es;q=0.9,en;q=0.8")
                .build()
            val response = client.newCall(request).execute()

            if (!response.isSuccessful) {
                return@withContext DownloadResult.Error("El servidor respondió con código de error ${response.code}")
            }

            val body = response.body ?: return@withContext DownloadResult.Error("No se recibió contenido del servidor")
            val totalBytes = body.contentLength()
            val inputStream: InputStream = body.byteStream()

            val contentResolver = context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val relativePath = if (isAudio) {
                        "${Environment.DIRECTORY_MUSIC}/Descargador"
                    } else {
                        "${Environment.DIRECTORY_MOVIES}/Descargador"
                    }
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }

            val collectionUri = if (isAudio) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                }
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }
            }

            val uri = contentResolver.insert(collectionUri, contentValues)
                ?: return@withContext DownloadResult.Error("No se pudo registrar la descarga en el almacenamiento local")

            var outputStream: OutputStream? = null
            try {
                outputStream = contentResolver.openOutputStream(uri)
                    ?: throw Exception("No se pudo abrir el canal de escritura")

                val buffer = ByteArray(8192)
                var bytesWritten = 0L
                var bytesRead: Int
                val startTimeMillis = System.currentTimeMillis()
                
                while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                    outputStream.write(buffer, 0, bytesRead)
                    bytesWritten += bytesRead
                    
                    val timeElapsed = (System.currentTimeMillis() - startTimeMillis).coerceAtLeast(1)
                    val speedBps = (bytesWritten * 1000.0) / timeElapsed // bytes per second
                    val progress = if (totalBytes > 0) ((bytesWritten * 100).div(totalBytes)).toInt() else 0
                    
                    withContext(Dispatchers.Main) {
                        onProgress(progress, bytesWritten, totalBytes, speedBps)
                    }
                }
                
                outputStream.flush()
                
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    contentResolver.update(uri, contentValues, null, null)
                }
                
                return@withContext DownloadResult.Success(uri, fileName)
                
            } catch (e: Exception) {
                contentResolver.delete(uri, null, null)
                return@withContext DownloadResult.Error(e.localizedMessage ?: "Error al guardar el archivo")
            } finally {
                outputStream?.close()
                inputStream.close()
            }

        } catch (e: Exception) {
            return@withContext DownloadResult.Error(e.localizedMessage ?: "Error de red al procesar la descarga")
        }
    }
}
