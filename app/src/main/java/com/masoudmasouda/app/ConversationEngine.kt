package com.masoudmasouda.app

import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor

/**
 * معمارية محادثة مستوحاة من دراسة مشروع XiaoZhi مفتوح المصدر (MIT):
 * آلة حالات صارمة للمحادثة، سجل أدوات محلي على نمط MCP،
 * ومقاطعة الكلام (barge-in) مع إلغاء الصدى.
 * الفرق: كل شيء هنا محلي في الهاتف، بلا سحابة وبلا API.
 */

enum class ConversationState {
    IDLE, LISTENING, THINKING, SPEAKING, MONITORING, HIDING, ERROR
}

/** آلة حالات بانتقالات مسموحة فقط، ومستمعين لتغير الحالة. */
class ConversationStateMachine {
    var state: ConversationState = ConversationState.IDLE
        private set

    private val listeners = mutableListOf<(ConversationState, ConversationState) -> Unit>()

    private val allowed: Map<ConversationState, Set<ConversationState>> = mapOf(
        ConversationState.IDLE to setOf(
            ConversationState.LISTENING, ConversationState.THINKING,
            ConversationState.MONITORING, ConversationState.HIDING, ConversationState.ERROR
        ),
        ConversationState.LISTENING to setOf(
            ConversationState.THINKING, ConversationState.IDLE, ConversationState.ERROR
        ),
        // المقاطعة: المستخدم يقدر يهدر والروبوت يفكر ولا يهدر، نرجعو للاستماع
        ConversationState.THINKING to setOf(
            ConversationState.SPEAKING, ConversationState.LISTENING,
            ConversationState.IDLE, ConversationState.ERROR
        ),
        ConversationState.SPEAKING to setOf(
            ConversationState.LISTENING, ConversationState.IDLE, ConversationState.ERROR
        ),
        ConversationState.MONITORING to setOf(ConversationState.IDLE, ConversationState.ERROR),
        ConversationState.HIDING to setOf(ConversationState.IDLE, ConversationState.LISTENING),
        ConversationState.ERROR to setOf(ConversationState.IDLE)
    )

    fun addListener(listener: (ConversationState, ConversationState) -> Unit) {
        listeners += listener
    }

    /** يرجع true إذا الانتقال مسموح وتم، false إذا مرفوض وبقات الحالة كما هي. */
    fun transitionTo(next: ConversationState): Boolean {
        if (next == state) return true
        if (next !in (allowed[state] ?: emptySet())) return false
        val old = state
        state = next
        listeners.forEach { it(old, next) }
        return true
    }

    fun reset() {
        val old = state
        state = ConversationState.IDLE
        if (old != ConversationState.IDLE) listeners.forEach { it(old, state) }
    }
}

/**
 * سجل أدوات محلي على نمط MCP في XiaoZhi:
 * كل قدرة (تذكير، مصباح، فتح تطبيق...) تتسجل باسم ووصف،
 * والنموذج المحلي يختار الأداة بالاسم. الأدوات الحساسة userOnly
 * ما يقدرش النموذج يناديها وحدو، لازم فعل صريح من المستخدم.
 */
data class LocalTool(
    val name: String,               // نمط module.action مثل reminder.create
    val descriptionAr: String,      // وصف يفهمو النموذج المحلي
    val userOnly: Boolean = false,  // حساس: إرسال/شراء/حذف
    val run: (Map<String, String>) -> String
)

class LocalToolRegistry {
    private val tools = linkedMapOf<String, LocalTool>()

    fun register(tool: LocalTool) {
        tools[tool.name] = tool
    }

    /** قائمة الأدوات المتاحة للنموذج (بلا الحساسة). */
    fun listForModel(): List<LocalTool> = tools.values.filter { !it.userOnly }

    fun call(name: String, args: Map<String, String>, fromUser: Boolean): String {
        val tool = tools[name] ?: return "أداة غير موجودة: $name"
        if (tool.userOnly && !fromUser) return "هذه الأداة تحتاج تأكيد المستخدم"
        return runCatching { tool.run(args) }.getOrElse { "فشل تنفيذ الأداة: ${it.message}" }
    }
}

/**
 * إلغاء الصدى وكتم الضجيج من نظام أندرويد نفسه،
 * باش الروبوت ما يسمعش صوتو ويقدر المستخدم يقاطعو وهو يهدر.
 * تتفعل على جلسة الصوت تاع الميكروفون كي تبدا خدمة الاستماع الحقيقية.
 */
object EchoCancellation {
    fun attach(audioSessionId: Int): List<Any> {
        val effects = mutableListOf<Any>()
        if (AcousticEchoCanceler.isAvailable()) {
            AcousticEchoCanceler.create(audioSessionId)?.apply {
                enabled = true
                effects += this
            }
        }
        if (NoiseSuppressor.isAvailable()) {
            NoiseSuppressor.create(audioSessionId)?.apply {
                enabled = true
                effects += this
            }
        }
        return effects
    }
}

/**
 * واجهة كلمة التنبيه: في XiaoZhi كلمة التنبيه محلية وتخدم بلا نت.
 * هنا العقد فقط؛ التنفيذ يجي مع نموذج كلمة تنبيه صغير محلي
 * (مسعود / مسعودة) وما يتبعث حتى صوت قبل ما تتقال الكلمة.
 */
interface WakeWordEngine {
    val phrases: List<String>
    fun start(onWake: (String) -> Unit)
    fun stop()
}

/** إعدادات كلمة التنبيه (من ملف جيميني الأول، مجمعة في المشروع). */
data class WakeWordSettings(
    val enabled: Boolean = false,
    val wakeMasoudEnabled: Boolean = true,
    val wakeMasoudaEnabled: Boolean = true,
    val sensitivityThreshold: Float = 0.25f,
    val keywordsScore: Float = 1.5f
)
