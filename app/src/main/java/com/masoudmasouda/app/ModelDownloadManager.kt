package com.masoudmasouda.app

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

data class DownloadUiState(
    val activeTierId: String? = null,
    val progress: Float = 0f,
    val downloadedMb: Long = 0L,
    val totalMb: Long = 0L,
    val isDownloading: Boolean = false,
    val isPaused: Boolean = false,
    val isReady: Boolean = false,
    val statusMessage: String = "جاهز للتحميل"
)

class ModelDownloadManager(private val context: Context) {
    private val client = OkHttpClient()
    private val _state = MutableStateFlow(DownloadUiState())
    val state: StateFlow<DownloadUiState> = _state

    @Volatile
    private var pauseRequested = false

    fun pause() {
        pauseRequested = true
        _state.value = _state.value.copy(isPaused = true, isDownloading = false, statusMessage = "تم الإيقاف المؤقت")
    }

    fun deleteBundle(bundle: ModelBundle) {
        val dir = File(context.filesDir, "models/${bundle.tierId}")
        if (dir.exists()) dir.deleteRecursively()
        _state.value = DownloadUiState(statusMessage = "تم حذف الحزمة بنجاح")
    }

    suspend fun downloadBundle(bundle: ModelBundle) = withContext(Dispatchers.IO) {
        pauseRequested = false
        val dir = File(context.filesDir, "models/${bundle.tierId}").apply { mkdirs() }
        _state.value = DownloadUiState(
            activeTierId = bundle.tierId,
            isDownloading = true,
            statusMessage = "جارٍ تجهيز الحزمة..."
        )

        try {
            for (component in bundle.components) {
                val targetFile = File(dir, component.fileName)
                val existingBytes = if (targetFile.exists()) targetFile.length() else 0L

                val requestBuilder = Request.Builder().url(component.url)
                if (existingBytes > 0L) {
                    requestBuilder.addHeader("Range", "bytes=$existingBytes-")
                }

                client.newCall(requestBuilder.build()).execute().use { response ->
                    if (response.code == 401 || response.code == 403) {
                        _state.value = _state.value.copy(
                            isDownloading = false,
                            statusMessage = "المصدر يتطلب تصريح وصول من الخادم. يرجى ربط CDN المشروع."
                        )
                        return@withContext
                    }
                    if (!response.isSuccessful && response.code != 206 && response.code != 416) {
                        _state.value = _state.value.copy(
                            isDownloading = false,
                            statusMessage = "تعذر الاتصال بالخادم (رمز ${response.code})"
                        )
                        return@withContext
                    }

                    val body = response.body ?: return@withContext
                    val totalBytes = existingBytes + body.contentLength().coerceAtLeast(0L)
                    var downloaded = existingBytes

                    FileOutputStream(targetFile, existingBytes > 0L).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        val input = body.byteStream()
                        while (coroutineContext.isActive) {
                            if (pauseRequested) return@withContext
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val pct = if (totalBytes > 0) (downloaded.toFloat() / totalBytes) else 0f
                            _state.value = _state.value.copy(
                                progress = pct.coerceIn(0f, 1f),
                                downloadedMb = downloaded / (1024 * 1024),
                                totalMb = totalBytes / (1024 * 1024),
                                statusMessage = "جارٍ التحميل..."
                            )
                        }
                    }

                    // فحص البصمة SHA-256 إن وجدت
                    component.expectedSha256?.let { expected ->
                        _state.value = _state.value.copy(statusMessage = "جارٍ فحص سلامة الملف...")
                        if (!verifySha256(targetFile, expected)) {
                            targetFile.delete()
                            _state.value = _state.value.copy(
                                isDownloading = false,
                                isReady = false,
                                statusMessage = "فشل فحص السلامة، يرجى إعادة المحاولة."
                            )
                            return@withContext
                        }
                    }
                }
            }

            _state.value = _state.value.copy(
                progress = 1f,
                isDownloading = false,
                isReady = true,
                statusMessage = "الحزمة مكتملة وجاهزة للتشغيل محلياً"
            )
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                isDownloading = false,
                statusMessage = "انقطع الاتصال، يمكنك الاستكمال لاحقاً."
            )
        }
    }

    private fun verifySha256(file: File, expectedHex: String): Boolean {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            var r: Int
            while (input.read(buf).also { r = it } != -1) {
                digest.update(buf, 0, r)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        return actual.equals(expectedHex, ignoreCase = true)
    }
}
