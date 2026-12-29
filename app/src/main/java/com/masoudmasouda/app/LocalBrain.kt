package com.masoudmasouda.app

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.File

// تشغيل النموذج المنزل محليا على الهاتف
class LocalBrain(private val context: Context) {
    private var engine: Engine? = null
    private var loadedPath: String? = null
    private val mutex = Mutex()

    fun downloadedModelFile(): File? {
        // أقوى حزمة مكتملة التحميل أولا
        for (bundle in ModelCatalog.bundles.reversed()) {
            val dir = File(context.filesDir, "models/${bundle.tierId}")
            for (c in bundle.components) {
                val f = File(dir, c.fileName)
                if (f.exists() && c.expectedBytes > 0 && f.length() >= c.expectedBytes) return f
            }
        }
        return null
    }

    suspend fun reply(userText: String, character: CharacterType): String {
        mutex.lock()
        try {
        val model: File = downloadedModelFile()
            ?: return "ما نزلتش الحزمة بعد. اضغط زر التحميل من فوق ونزل الحزمة الخفيفة، وبعدها نهدر معاك."
        return withContext(Dispatchers.Default) {
            try {
                if (engine == null || loadedPath != model.absolutePath) {
                    engine?.close()
                    engine = Engine(
                        EngineConfig(
                            modelPath = model.absolutePath,
                            backend = Backend.CPU(),
                            cacheDir = context.cacheDir.path
                        )
                    ).also { it.initialize() }
                    loadedPath = model.absolutePath
                }
                val name = if (character == CharacterType.MASOUD) "مسعود" else "مسعودة"
                val config = ConversationConfig(
                    systemInstruction = Contents.of(
                        "أنت $name، روبوت صديق ومساعد يعيش في هاتف المستخدم. افهم لهجة المستخدم ورد بنفس لهجته. ردودك قصيرة وطبيعية كيما الهدرة. لا تذكر اسم أي نموذج أو متصفح أو طريقة صنعك؛ إذا سئلت قل إنك ما تعرفش. لا تدعي أنك إنسان."
                    ),
                    samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.8)
                )
                val sb = StringBuilder()
                engine!!.createConversation(config).use { conversation ->
                    conversation.sendMessageAsync(userText).collect { chunk -> sb.append(chunk.toString()) }
                }
                sb.toString().trim().ifBlank { "هممم، ما لقيتش واش نقول. عاود قولي." }
            } catch (e: Exception) {
                engine = null; loadedPath = null
                "صرا مشكل في تشغيل الحزمة على هاد الهاتف: ${e.message ?: e.javaClass.simpleName}. جرب تعاود، وإذا بقى المشكل قولي."
            }
        }
        } finally { mutex.unlock() }
    }
}
