package com.masoudmasouda.app

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

/**
 * منسق المحادثة بلا يدين (ملف جيميني الثاني، مجمع في المشروع):
 * يسمع -> VAD -> نص محلي -> نموذج محلي متدفق -> نطق جملة جملة -> يسمع مجدداً.
 * الواجهات نظيفة: STT الحقيقي يحتاج نموذج اللهجة ومحرك Sherpa،
 * والنطق حالياً من أندرويد، والتوليد المتدفق من النموذج المحلي.
 */

interface VoiceLoopHost {
    fun onStateChanged(state: ConversationState)
    fun onFinalTranscript(text: String)
    fun onAssistantSentence(sentence: String)
    fun onError(message: String)
}

interface LocalSpeechToText {
    suspend fun transcribe(pcm16: ShortArray, sampleRate: Int): String
}

interface LocalStreamingLlm {
    fun generateStreaming(prompt: String, character: CharacterType): Flow<String>
}

interface LocalSentenceTts {
    suspend fun speakSentence(sentence: String, character: CharacterType)
    fun stop()
}

data class HandsFreeConfig(
    val sampleRate: Int = 16000,
    val silenceEndMs: Long = 1250,
    val idleTimeoutMs: Long = 12000,
    val maxUtteranceMs: Long = 30000,
    val minSpeechMs: Long = 250,
    val autoRelisten: Boolean = true
)

class HandsFreeVoiceLoop(
    private val host: VoiceLoopHost,
    private val stt: LocalSpeechToText,
    private val llm: LocalStreamingLlm,
    private val tts: LocalSentenceTts,
    private val config: HandsFreeConfig = HandsFreeConfig()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loopJob: Job? = null
    private var turnJob: Job? = null

    @Volatile private var activeCharacter: CharacterType = CharacterType.MASOUD

    fun startConversation(character: CharacterType) {
        activeCharacter = character
        if (loopJob?.isActive == true) {
            interruptAndListen()
            return
        }
        loopJob = scope.launch { runLoop() }
    }

    fun interruptAndListen() {
        tts.stop()
        turnJob?.cancel()
        if (loopJob?.isActive != true) loopJob = scope.launch { runLoop() }
    }

    fun stopConversation() {
        tts.stop()
        turnJob?.cancel()
        loopJob?.cancel()
        loopJob = null
        setState(ConversationState.IDLE)
    }

    private suspend fun runLoop() {
        try {
            while (scope.isActive) {
                setState(ConversationState.LISTENING)
                val audio = recordUtteranceWithVad() ?: break

                setState(ConversationState.THINKING)
                val transcript = runCatching {
                    stt.transcribe(audio, config.sampleRate).trim()
                }.getOrDefault("")
                if (transcript.isBlank()) {
                    if (!config.autoRelisten) break else continue
                }
                withContext(Dispatchers.Main) { host.onFinalTranscript(transcript) }

                setState(ConversationState.SPEAKING)
                turnJob = scope.launch { generateAndSpeak(transcript) }
                try {
                    turnJob?.join()
                } catch (_: CancellationException) {
                    // مقاطعة: نرجع للاستماع مباشرة
                }
                if (!config.autoRelisten) break
            }
        } catch (_: CancellationException) {
            // إيقاف مقصود
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                host.onError("خطأ في المحادثة الصوتية: ${e.localizedMessage}")
            }
            setState(ConversationState.ERROR)
        } finally {
            setState(ConversationState.IDLE)
        }
    }

    private suspend fun generateAndSpeak(prompt: String) {
        val sentenceQueue = Channel<String>(Channel.UNLIMITED)
        val speakerJob = scope.launch {
            for (sentence in sentenceQueue) {
                if (!isActive) break
                withContext(Dispatchers.Main) { host.onAssistantSentence(sentence) }
                try {
                    tts.speakSentence(sentence, activeCharacter)
                } catch (_: CancellationException) {
                    break
                }
            }
        }
        val buffer = StringBuilder()
        try {
            llm.generateStreaming(prompt, activeCharacter).collect { chunk ->
                buffer.append(chunk)
                extractCompleteSentences(buffer).forEach { sentenceQueue.trySend(it) }
            }
            val tail = buffer.toString().trim()
            if (tail.isNotEmpty()) sentenceQueue.trySend(tail)
        } finally {
            sentenceQueue.close()
        }
        speakerJob.join()
    }

    private fun extractCompleteSentences(buffer: StringBuilder): List<String> {
        val result = mutableListOf<String>()
        var start = 0
        for (i in buffer.indices) {
            val c = buffer[i]
            if (c == '.' || c == '؟' || c == '?' || c == '!' || c == '\n') {
                val sentence = buffer.substring(start, i + 1).trim()
                if (sentence.length > 1) result.add(sentence)
                start = i + 1
            }
        }
        if (start > 0) buffer.delete(0, start)
        return result
    }

    @SuppressLint("MissingPermission")
    private suspend fun recordUtteranceWithVad(): ShortArray? {
        val minBuffer = AudioRecord.getMinBufferSize(
            config.sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            config.sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBuffer * 2, config.sampleRate)
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            withContext(Dispatchers.Main) { host.onError("تعذر تهيئة الميكروفون.") }
            return null
        }
        val effects = EchoCancellation.attach(recorder.audioSessionId)
        val frame = ShortArray(config.sampleRate / 50)
        val collected = mutableListOf<Short>()
        var noiseFloor = 300.0
        var speechStarted = false
        var speechStartTime = 0L
        var lastSpeechTime = System.currentTimeMillis()
        val listenStart = System.currentTimeMillis()

        recorder.startRecording()
        try {
            while (scope.isActive) {
                val read = recorder.read(frame, 0, frame.size)
                if (read <= 0) {
                    delay(10)
                    continue
                }
                val rms = rms(frame, read)
                val threshold = maxOf(noiseFloor * 2.2, noiseFloor + 250.0)
                val isSpeech = rms > threshold
                val now = System.currentTimeMillis()

                if (!speechStarted) {
                    noiseFloor = noiseFloor * 0.95 + rms * 0.05
                    if (isSpeech) {
                        speechStarted = true
                        speechStartTime = now
                        lastSpeechTime = now
                    } else if (now - listenStart > config.idleTimeoutMs) {
                        return null
                    }
                }
                if (speechStarted) {
                    for (i in 0 until read) collected.add(frame[i])
                    if (isSpeech) lastSpeechTime = now
                    val speechDuration = now - speechStartTime
                    if (speechDuration >= config.minSpeechMs &&
                        now - lastSpeechTime >= config.silenceEndMs
                    ) break
                    if (speechDuration > config.maxUtteranceMs) break
                }
            }
        } finally {
            runCatching { recorder.stop() }
            effects.forEach { runCatching { (it as? android.media.audiofx.AudioEffect)?.release() } }
            recorder.release()
        }
        if (collected.isEmpty()) return null
        return ShortArray(collected.size) { collected[it] }
    }

    private fun rms(frame: ShortArray, count: Int): Double {
        var sum = 0.0
        for (i in 0 until count) {
            val v = frame[i].toDouble()
            sum += v * v
        }
        return sqrt(sum / maxOf(count, 1))
    }

    private fun setState(state: ConversationState) {
        scope.launch(Dispatchers.Main) { host.onStateChanged(state) }
    }
}
