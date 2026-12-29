package com.masoudmasouda.app

import kotlin.math.sqrt
import kotlin.random.Random

/**
 * حياة الوجه والتفاعلات، مستخرجة من دراسة أنظمة XiaoZhi وXIAO Robot Lab
 * وai-assistant-android، ومكتوبة من جديد لمسعود/مسعودة:
 * رمش طبيعي عشوائي، نظرة تتجول، تنفس، كشف كلام VAD مع مقاطعة،
 * وسلوك استباقي هادئ عند الخمول.
 */

/** رمش طبيعي: فترات عشوائية، وأحياناً رمشة مزدوجة. */
class BlinkScheduler(private val random: Random = Random.Default) {
    /** مدة الانتظار قبل الرمشة الجاية بالميلي ثانية. */
    fun nextDelayMs(): Long = random.nextLong(1800, 5200)
    fun isDoubleBlink(): Boolean = random.nextFloat() < 0.18f
    val closedMs: Long = 130
    val doubleGapMs: Long = 160
}

/** نظرة تتجول بهدوء مع وقفات حقيقية، ترجع للوسط أغلب الوقت. */
class GazeWanderer(private val random: Random = Random.Default) {
    var x: Float = 0f; private set
    var y: Float = 0f; private set

    fun nextTarget(): Pair<Float, Float> {
        x = if (random.nextFloat() < 0.45f) 0f else random.nextFloat() * 2f - 1f
        y = if (random.nextFloat() < 0.6f) 0f else (random.nextFloat() * 2f - 1f) * 0.5f
        return x to y
    }

    fun restMs(): Long = random.nextLong(1400, 4200)
}

/** تنفس الوجه: صعود ونزول خفيف، أسرع مع الحماس وأبطأ مع النعاس. */
object Breathing {
    fun amplitudePx(emotion: RobotEmotion): Float = when (emotion) {
        RobotEmotion.HAPPY, RobotEmotion.LAUGHING -> 13f
        RobotEmotion.SLEEPY, RobotEmotion.CALM -> 6f
        RobotEmotion.SPEAKING, RobotEmotion.LISTENING -> 8f
        else -> 9f
    }

    fun periodMs(emotion: RobotEmotion): Long = when (emotion) {
        RobotEmotion.HAPPY, RobotEmotion.LAUGHING -> 1600
        RobotEmotion.SLEEPY -> 4200
        else -> 2800
    }
}

enum class VadEvent { NONE, SPEECH_START, SPEECH_END, BARGE_IN }

/**
 * كشف بداية ونهاية الكلام من مستوى الصوت، بعتبة تتأقلم مع ضجيج المكان.
 * إذا هدر المستخدم والروبوت يهدر، الحدث BARGE_IN للمقاطعة.
 */
class AdaptiveVad(
    private val silenceEndMs: Int = 1250,
    private val minSpeechRms: Double = 900.0
) {
    private var noiseFloor: Double = 300.0
    private var speaking = false
    private var silenceAccumMs = 0

    fun reset() {
        speaking = false
        silenceAccumMs = 0
    }

    fun processFrame(pcm16: ByteArray, frameMs: Int, ttsPlaying: Boolean): VadEvent {
        val rms = rmsPcm16(pcm16)
        val threshold = maxOf(minSpeechRms, noiseFloor * 3.0)
        if (rms < threshold && !speaking) {
            // تأقلم بطيء مع ضجيج الخلفية
            noiseFloor = noiseFloor * 0.97 + rms * 0.03
        }
        return if (rms >= threshold) {
            silenceAccumMs = 0
            when {
                ttsPlaying -> VadEvent.BARGE_IN
                !speaking -> { speaking = true; VadEvent.SPEECH_START }
                else -> VadEvent.NONE
            }
        } else if (speaking) {
            silenceAccumMs += frameMs
            if (silenceAccumMs >= silenceEndMs) {
                speaking = false
                silenceAccumMs = 0
                VadEvent.SPEECH_END
            } else VadEvent.NONE
        } else VadEvent.NONE
    }

    companion object {
        fun rmsPcm16(pcm: ByteArray): Double {
            if (pcm.size < 2) return 0.0
            var sum = 0.0
            var i = 0
            while (i + 1 < pcm.size) {
                val sample = (pcm[i].toInt() and 0xFF) or (pcm[i + 1].toInt() shl 8)
                sum += sample.toDouble() * sample
                i += 2
            }
            return sqrt(sum / (pcm.size / 2))
        }
    }
}

/** سلوك استباقي هادئ: نعاس بعد خمول طويل، وحساسية لوقت اليوم. */
object ProactiveIdle {
    const val SLEEPY_AFTER_MS: Long = 3 * 60 * 1000

    fun emotionForIdle(idleMs: Long, hourOfDay: Int): RobotEmotion = when {
        idleMs >= SLEEPY_AFTER_MS -> RobotEmotion.SLEEPY
        hourOfDay in 0..5 -> RobotEmotion.SLEEPY
        else -> RobotEmotion.CALM
    }
}
