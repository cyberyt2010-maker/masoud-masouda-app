package com.masoudmasouda.app

import androidx.compose.ui.graphics.Color

enum class CharacterType(
    val displayName: String,
    val bgColor: Color,
    val primaryGlow: Color,
    val secondaryGlow: Color,
    val textColor: Color
) {
    MASOUD(
        displayName = "مسعود",
        bgColor = Color(0xFF000000),
        primaryGlow = Color(0xFF00E5FF),
        secondaryGlow = Color(0xFF2979FF),
        textColor = Color(0xFFFFFFFF)
    ),
    MASOUDA(
        displayName = "مسعودة",
        bgColor = Color(0xFFFFFFFF),
        primaryGlow = Color(0xFFFF2E93),
        secondaryGlow = Color(0xFFFF77B7),
        textColor = Color(0xFF1A1A1A)
    )
}

enum class RobotEmotion(val labelAr: String) {
    CALM("هدوء"),
    LISTENING("استماع"),
    THINKING("تفكير"),
    SPEAKING("كلام"),
    HAPPY("فرح"),
    LAUGHING("ضحك"),
    SAD("حزن"),
    ANGRY("غضب"),
    SHY("خجل"),
    SLEEPY("نعاس"),
    SURPRISED("دهشة"),
    DIZZY("دوخة"),
    MONITORING("مراقبة"),
    HIDING("اختباء"),
    DANCE("رقص"),
    CURIOUS("فضول"),
    OOPS("أوبس"),
    EXCITED("تحمس")
}

enum class RobotAccessory(val labelAr: String) {
    NONE("بدون"),
    GUARD_CAP("قبعة المراقبة")
}

// نظام توليد 40 نسخة مختلفة لكل حالة مع منع تكرار آخر 10 نسخ
class VariationGenerator {
    private val recentHistory = mutableMapOf<RobotEmotion, ArrayDeque<Int>>()

    fun nextVariation(emotion: RobotEmotion): Int {
        val history = recentHistory.getOrPut(emotion) { ArrayDeque() }
        val candidates = (0 until 40).filter { it !in history }
        val chosen = if (candidates.isNotEmpty()) candidates.random() else (0 until 40).random()
        history.addLast(chosen)
        if (history.size > 10) history.removeFirst()
        return chosen
    }
}

data class ModelComponent(
    val id: String,
    val url: String,
    val fileName: String,
    val expectedSha256: String? = null,
    val expectedBytes: Long = 0L
)

data class ModelBundle(
    val tierId: String,
    val uiTitle: String, // بدون ذكر أسماء النماذج التقنية
    val planBadge: String,
    val capabilityNote: String,
    val storageNotice: String,
    val components: List<ModelComponent>
)

object ModelCatalog {
    // الروابط المباشرة المدمجة في البريف (للمطور فقط ولا تظهر في الواجهة)
    val bundles = listOf(
        ModelBundle(
            tierId = "light",
            uiTitle = "الحزمة الخفيفة",
            planBadge = "مجانية",
            capabilityNote = "مناسب للمهام الخفيفة واليومية، هدرة وأسئلة عامة وتذكيرات وترجمة أساسية ومساعدة بسيطة. أسرع وأخف على الهاتف والبطارية، بصح أضعف في التحليل الطويل والصور والمهام المعقدة.",
            storageNotice = "لازم تتوفر مساحة فارغة لا تقل عن 1.2GB لتحميل الملف وتشغيله.",
            components = listOf(
                ModelComponent(
                    id = "core_light",
                    url = "https://huggingface.co/lotapa/gemma3-1b-it-int4.litertlm/resolve/main/gemma3-1b-it-int4.litertlm",
                    fileName = "core_light.litertlm",
                    expectedBytes = 584417280L
                )
            )
        ),
        ModelBundle(
            tierId = "balanced",
            uiTitle = "الحزمة المتوازنة",
            planBadge = "Pro (تجريبي)",
            capabilityNote = "مناسب لمعظم الاستعمال اليومي والدراسة والترجمة والبحث والملفات وفهم الصور والمشاهد. توازن بين القوة والسرعة والبطارية، ويحتاج هاتفا متوسطا أو قويا ومساحة أكبر.",
            storageNotice = "التحميل على الجهاز والاستعمال محليا يعطي خصوصية أكبر وبياناتك تبقى محفوظة عندك، ويعمل بلا إنترنت بعد التحميل.",
            components = listOf(
                ModelComponent(
                    id = "core_balanced",
                    url = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm",
                    fileName = "core_balanced.litertlm",
                    expectedBytes = 2481831936L
                )
            )
        ),
        ModelBundle(
            tierId = "strong",
            uiTitle = "الحزمة القوية",
            planBadge = "Ultra (تجريبي)",
            capabilityNote = "مناسب للمهام الثقيلة والتحليل العميق والدراسة الصعبة والملفات الكبيرة وفهم الصور والمشاهد المعقدة. أقوى جودة، بصح أثقل على الهاتف والبطارية والحرارة ويحتاج مساحة وهاتفا قويا أو الاستعمال السحابي.",
            storageNotice = "التحميل على الجهاز والاستعمال محليا يعطي خصوصية أكبر وبياناتك تبقى محفوظة عندك، ويعمل بلا إنترنت بعد التحميل.",
            components = listOf(
                ModelComponent(
                    id = "core_strong",
                    url = "https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/resolve/main/gemma-4-E4B-it.litertlm",
                    fileName = "core_strong.litertlm",
                    expectedBytes = 3486040064L
                )
            )
        )
    )
}

data class MonitoringPhoto(
    val id: String,
    val dateText: String,
    val timeText: String,
    val summary: String
)
