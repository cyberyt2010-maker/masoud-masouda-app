package com.masoudmasouda.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * الكاميرا عند الطلب والمراقبة (ملف جيميني السادس، مجمع في المشروع):
 * لا تصوير خلفي، مؤشر واضح، صور محلية فقط لا تخرج للإنترنت،
 * وفهم مشهد محلي عبر واجهة نظيفة حتى يتوفر النموذج البصري.
 */

interface LocalSceneAnalyzer {
    suspend fun describeScene(bitmap: Bitmap, userQuestion: String?): String
}

object PlaceholderSceneAnalyzer : LocalSceneAnalyzer {
    override suspend fun describeScene(bitmap: Bitmap, userQuestion: String?): String =
        "تم التقاط الصورة محلياً (${bitmap.width}×${bitmap.height}). " +
            "فهم المشهد بالنموذج المحلي غير مفعل بعد حتى تتوفر حزمة النموذج البصري."
}

data class MonitorSnap(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val takenAtMillis: Long = System.currentTimeMillis(),
    val summary: String = ""
) {
    fun formattedDateTime(): String =
        LocalDateTime.ofInstant(
            java.time.Instant.ofEpochMilli(takenAtMillis), ZoneId.systemDefault()
        ).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
}

class MonitorSnapStore(context: Context) {
    private val dir: File = File(context.filesDir, "monitor_snaps").apply { mkdirs() }
    private val indexFile: File = File(dir, "index.json")

    fun saveBitmap(bitmap: Bitmap, summary: String): MonitorSnap {
        val snap = MonitorSnap(
            fileName = "snap_${System.currentTimeMillis()}.jpg",
            summary = summary
        )
        FileOutputStream(File(dir, snap.fileName)).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        persist(listOf(snap) + listSnaps())
        return snap
    }

    fun listSnaps(): List<MonitorSnap> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(indexFile.readText())
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    add(MonitorSnap(
                        id = o.getString("id"),
                        fileName = o.getString("fileName"),
                        takenAtMillis = o.getLong("takenAtMillis"),
                        summary = o.optString("summary", "")
                    ))
                }
            }.filter { File(dir, it.fileName).exists() }
        }.getOrDefault(emptyList())
    }

    fun loadBitmap(snap: MonitorSnap): Bitmap? {
        val file = File(dir, snap.fileName)
        return if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
    }

    fun deleteSnap(id: String): Boolean {
        val items = listSnaps()
        val target = items.firstOrNull { it.id == id } ?: return false
        File(dir, target.fileName).delete()
        persist(items.filter { it.id != id })
        return true
    }

    fun deleteAllSnaps(): Int {
        val items = listSnaps()
        items.forEach { File(dir, it.fileName).delete() }
        persist(emptyList())
        return items.size
    }

    private fun persist(items: List<MonitorSnap>) {
        val array = JSONArray().apply {
            items.forEach { snap ->
                put(JSONObject().apply {
                    put("id", snap.id); put("fileName", snap.fileName)
                    put("takenAtMillis", snap.takenAtMillis); put("summary", snap.summary)
                })
            }
        }
        indexFile.writeText(array.toString())
    }
}
