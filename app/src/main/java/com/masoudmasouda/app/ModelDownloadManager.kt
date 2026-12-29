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

    fun existingBytes(bundle: ModelBundle): Long {
        val dir = File(context.filesDir, "models/${bundle.tierId}")
        return bundle.components.sumOf { c -> File(dir, c.fileName).let { if (it.exists()) it.length() else 0L } }
    }

    fun isBundleComplete(bundle: ModelBundle): Boolean {
        val dir = File(context.filesDir, "models/${bundle.tierId}")
        return bundle.components.all { c ->
            val f = File(dir, c.fileName)
            f.exists() && c.expectedBytes > 0 && f.length() >= c.expectedBytes
        }
    }

    fun activeTierId(): String? =
        context.getSharedPreferences("masoud_billing", Context.MODE_PRIVATE)
            .getString("active_chat_tier", null)

    fun setActiveTier(bundle: ModelBundle): Boolean {
        if (!isBundleComplete(bundle)) return false
        context.getSharedPreferences("masoud_billing", Context.MODE_PRIVATE)
            .edit().putString("active_chat_tier", bundle.tierId).apply()
        _state.value = _state.value.copy(
            activeTierId = bundle.tierId, isReady = true,
            statusMessage = "تم اختيار الحزمة وهي النشطة الآن"
        )
        return true
    }

    fun deleteBundle(bundle: ModelBundle) {
        val dir = File(context.filesDir, "models/${bundle.tierId}")
        if (dir.exists()) dir.deleteRecursively()
        _state.value = DownloadUiState(statusMessage = "تم حذف الحزمة بنجاح")
    }

    suspend fun downloadBundle(bundle: ModelBundle, attempt: Int = 0): Unit = withContext(Dispatchers.IO) {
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

                    if (response.code == 416) {
                        // الملف مكتمل أصلاً على الجهاز
                        _state.value = _state.value.copy(progress = 1f, downloadedMb = existingBytes / (1024 * 1024), totalMb = existingBytes / (1024 * 1024))
                        return@use
                    }
                    val body = response.body ?: return@withContext
                    val append = existingBytes > 0L && response.code == 206
                    val totalBytes = if (component.expectedBytes > 0) component.expectedBytes else (if (append) existingBytes else 0L) + body.contentLength().coerceAtLeast(0L)
                    var downloaded = if (append) existingBytes else 0L

                    FileOutputStream(targetFile, append).use { output ->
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

            // اختيار تلقائي: الحزمة المكتملة تولي هي النشطة بلا زر إضافي
            setActiveTier(bundle)
            _state.value = _state.value.copy(
                progress = 1f,
                isDownloading = false,
                isReady = true,
                statusMessage = "الحزمة مكتملة وجاهزة للتشغيل محلياً"
            )
        } catch (e: Exception) {
            if (attempt < 5 && !pauseRequested) {
                _state.value = _state.value.copy(statusMessage = "انقطع الاتصال، إعادة محاولة تلقائية مع حفظ التقدم...")
                kotlinx.coroutines.delay(3000L * (attempt + 1))
                downloadBundle(bundle, attempt + 1)
            } else {
                _state.value = _state.value.copy(
                    isDownloading = false,
                    isPaused = true,
                    statusMessage = "انقطع الاتصال، التقدم محفوظ ويمكنك الاستكمال."
                )
            }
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
