package com.masoudmasouda.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

/**
 * المنظم والتذكيرات والأدوات (ملف جيميني الخامس، مجمع في المشروع):
 * تذكير ومنبه ومؤقت ومهام، أدوات حساسة بتأكيد صريح،
 * وإشعارات صحيحة مع قيود أندرويد الحديثة وتراجع آمن.
 */

enum class PlannerKind { REMINDER, ALARM, TIMER }

data class PlannerItem(
    val id: String = UUID.randomUUID().toString(),
    val kind: PlannerKind,
    val title: String,
    val triggerAtMillis: Long,
    val speakAloud: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

data class TaskItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class ToolResult(
    val ok: Boolean,
    val message: String,
    val needsConfirmation: Boolean = false
)

class PlannerEngine(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("masoud_planner", Context.MODE_PRIVATE)
    private val alarmManager =
        appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    init { ensureChannel() }

    fun executeTool(
        name: String,
        args: Map<String, String> = emptyMap(),
        fromModel: Boolean = true,
        userConfirmed: Boolean = false
    ): ToolResult {
        val sensitive = name in setOf("task.clear_all", "planner.clear_all", "reminder.delete")
        if (sensitive && fromModel && !userConfirmed) {
            return ToolResult(false, "هذا الفعل حساس ويحتاج تأكيدك الصريح.", true)
        }
        return when (name) {
            "reminder.create", "alarm.set" -> {
                val title = args["title"]?.trim().orEmpty()
                    .ifEmpty { if (name == "alarm.set") "منبه" else "" }
                if (title.isEmpty()) return ToolResult(false, "العنوان فارغ.")
                val trigger = resolveTrigger(args)
                    ?: return ToolResult(false, "الوقت غير واضح.")
                val kind = if (name == "alarm.set") PlannerKind.ALARM else PlannerKind.REMINDER
                val item = create(kind, title, trigger)
                ToolResult(true, "تم: ${item.title} في ${formatTime(item.triggerAtMillis)}")
            }
            "timer.start" -> {
                val minutes = args["minutes"]?.toLongOrNull()
                    ?: return ToolResult(false, "مدة المؤقت غير واضحة.")
                val item = create(
                    PlannerKind.TIMER,
                    args["title"]?.trim().orEmpty().ifEmpty { "انتهى المؤقت" },
                    System.currentTimeMillis() + minutes * 60_000L
                )
                ToolResult(true, "بدأ المؤقت: ${item.title}")
            }
            "reminder.list" -> {
                val items = listItems()
                if (items.isEmpty()) ToolResult(true, "لا توجد تذكيرات قادمة.")
                else ToolResult(true, items.joinToString("\n") {
                    "- ${it.title} في ${formatTime(it.triggerAtMillis)}"
                })
            }
            "reminder.delete" -> {
                val id = args["id"] ?: return ToolResult(false, "المعرف مفقود.")
                if (deleteItem(id)) ToolResult(true, "تم الحذف.")
                else ToolResult(false, "لم أجد هذا التذكير.")
            }
            "task.add" -> {
                val title = args["title"]?.trim().orEmpty()
                if (title.isEmpty()) return ToolResult(false, "عنوان المهمة فارغ.")
                ToolResult(true, "أضفت المهمة: ${addTask(title).title}")
            }
            "task.toggle" -> {
                val id = args["id"] ?: return ToolResult(false, "المعرف مفقود.")
                val task = toggleTask(id) ?: return ToolResult(false, "لم أجد هذه المهمة.")
                ToolResult(true, if (task.done) "أنجزت: ${task.title}" else "أعدت فتح: ${task.title}")
            }
            "task.list" -> {
                val tasks = listTasks()
                if (tasks.isEmpty()) ToolResult(true, "قائمة المهام فارغة.")
                else ToolResult(true, tasks.joinToString("\n") {
                    "${if (it.done) "تم" else "باقي"}: ${it.title}"
                })
            }
            "task.clear_all" -> { saveTasks(emptyList()); ToolResult(true, "تم حذف كل المهام.") }
            "planner.clear_all" -> {
                loadItems().forEach { cancel(it) }
                saveItems(emptyList())
                ToolResult(true, "تم إلغاء كل التذكيرات والمنبهات.")
            }
            else -> ToolResult(false, "أداة غير معروفة: $name")
        }
    }

    fun create(kind: PlannerKind, title: String, triggerAtMillis: Long): PlannerItem {
        val item = PlannerItem(kind = kind, title = title, triggerAtMillis = triggerAtMillis)
        saveItems(loadItems() + item)
        schedule(item)
        return item
    }

    fun listItems(): List<PlannerItem> = loadItems()
        .filter { it.triggerAtMillis >= System.currentTimeMillis() - 60_000L }
        .sortedBy { it.triggerAtMillis }

    fun deleteItem(id: String): Boolean {
        val target = loadItems().firstOrNull { it.id == id } ?: return false
        cancel(target)
        saveItems(loadItems().filter { it.id != id })
        return true
    }

    fun addTask(title: String): TaskItem {
        val task = TaskItem(title = title.trim())
        saveTasks(loadTasks() + task)
        return task
    }

    fun listTasks(): List<TaskItem> =
        loadTasks().sortedWith(compareBy<TaskItem> { it.done }.thenBy { it.createdAt })

    fun toggleTask(id: String): TaskItem? {
        val tasks = loadTasks().toMutableList()
        val index = tasks.indexOfFirst { it.id == id }
        if (index < 0) return null
        tasks[index] = tasks[index].copy(done = !tasks[index].done)
        saveTasks(tasks)
        return tasks[index]
    }

    private fun canExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    private fun schedule(item: PlannerItem) {
        val pending = pendingIntent(item)
        try {
            if (canExact()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, item.triggerAtMillis, pending
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, item.triggerAtMillis, pending
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, item.triggerAtMillis, pending
            )
        }
    }

    private fun cancel(item: PlannerItem) = alarmManager.cancel(pendingIntent(item))

    private fun pendingIntent(item: PlannerItem): PendingIntent {
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ACTION_FIRE
            putExtra(EXTRA_ID, item.id)
            putExtra(EXTRA_TITLE, item.title)
            putExtra(EXTRA_SPEAK, item.speakAloud)
        }
        return PendingIntent.getBroadcast(
            appContext, item.id.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID, "تذكيرات مسعود ومسعودة",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { enableVibration(true) }
        )
    }

    private fun resolveTrigger(args: Map<String, String>): Long? {
        args["minutesFromNow"]?.toLongOrNull()?.let {
            return System.currentTimeMillis() + it * 60_000L
        }
        args["time"]?.let { raw ->
            val parts = raw.trim().split(":")
            if (parts.size == 2) {
                val hour = parts[0].toIntOrNull() ?: return null
                val minute = parts[1].toIntOrNull() ?: return null
                var target = LocalDateTime.now()
                    .withHour(hour).withMinute(minute).withSecond(0).withNano(0)
                if (target.isBefore(LocalDateTime.now())) target = target.plusDays(1)
                return target.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }
        }
        return args["triggerAtMillis"]?.toLongOrNull()
    }

    private fun formatTime(millis: Long): String =
        LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(millis), ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))

    private fun loadItems(): List<PlannerItem> {
        val raw = prefs.getString("planner_items", null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    add(PlannerItem(
                        id = o.getString("id"),
                        kind = runCatching { PlannerKind.valueOf(o.getString("kind")) }
                            .getOrDefault(PlannerKind.REMINDER),
                        title = o.getString("title"),
                        triggerAtMillis = o.getLong("triggerAtMillis"),
                        speakAloud = o.optBoolean("speakAloud", true),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    ))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveItems(items: List<PlannerItem>) {
        val array = JSONArray().apply {
            items.forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id); put("kind", item.kind.name)
                    put("title", item.title); put("triggerAtMillis", item.triggerAtMillis)
                    put("speakAloud", item.speakAloud); put("createdAt", item.createdAt)
                })
            }
        }
        prefs.edit().putString("planner_items", array.toString()).apply()
    }

    private fun loadTasks(): List<TaskItem> {
        val raw = prefs.getString("task_items", null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val o = array.getJSONObject(i)
                    add(TaskItem(
                        id = o.getString("id"), title = o.getString("title"),
                        done = o.optBoolean("done", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    ))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveTasks(tasks: List<TaskItem>) {
        val array = JSONArray().apply {
            tasks.forEach { task ->
                put(JSONObject().apply {
                    put("id", task.id); put("title", task.title)
                    put("done", task.done); put("createdAt", task.createdAt)
                })
            }
        }
        prefs.edit().putString("task_items", array.toString()).apply()
    }

    companion object {
        const val CHANNEL_ID = "masoud_reminders"
        const val ACTION_FIRE = "com.masoudmasouda.app.action.PLANNER_FIRE"
        const val EXTRA_ID = "extra_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_SPEAK = "extra_speak"
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != PlannerEngine.ACTION_FIRE) return
        val id = intent.getStringExtra(PlannerEngine.EXTRA_ID) ?: return
        val title = intent.getStringExtra(PlannerEngine.EXTRA_TITLE) ?: "تذكير"
        val speak = intent.getBooleanExtra(PlannerEngine.EXTRA_SPEAK, true)

        val notification = NotificationCompat.Builder(context, PlannerEngine.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("تذكير من مسعود ومسعودة")
            .setContentText(title)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(id.hashCode(), notification)
        }

        if (speak) {
            val pending = goAsync()
            var tts: TextToSpeech? = null
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale("ar")
                    tts?.speak("تذكير: $title", TextToSpeech.QUEUE_FLUSH, null, id)
                }
                pending.finish()
            }
        }
    }
}
