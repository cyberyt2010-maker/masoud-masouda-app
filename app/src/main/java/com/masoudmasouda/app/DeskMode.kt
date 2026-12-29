package com.masoudmasouda.app

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * الوضع المكتبي (ملف جيميني الثالث، مجمع في المشروع):
 * ساعة ليلية بعيون نعسانة، مؤقت تركيز 25/5، تدرج حسب وقت اليوم،
 * وحالات رقص/فضول/أوبس/تحمس على وجهنا الحالي. مؤثرات صوتية فقط، بلا موسيقى.
 */

enum class DeskMode { NIGHT_CLOCK, FOCUS_25_5 }
enum class FocusPhase { READY, FOCUS, BREAK, DONE }

fun dayGradient(hour: Int): List<Color> = when (hour) {
    in 5..7 -> listOf(Color(0xFF1A2340), Color(0xFFFF9E64))
    in 8..16 -> listOf(Color(0xFF0B1E3A), Color(0xFF00D2FF))
    in 17..19 -> listOf(Color(0xFF2A1540), Color(0xFFFF6B9D))
    else -> listOf(Color(0xFF000000), Color(0xFF101A33))
}

@Composable
fun DeskModeScreen(
    character: CharacterType,
    modifier: Modifier = Modifier,
    onSpeakAnnouncement: (String) -> Unit = {}
) {
    var mode by remember { mutableStateOf(DeskMode.NIGHT_CLOCK) }
    var emotion by remember { mutableStateOf(RobotEmotion.SLEEPY) }
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(1000)
        }
    }
    val tone = remember { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 55) }
    DisposableEffect(Unit) { onDispose { tone.release() } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(dayGradient(now.hour)))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = {
                    mode = DeskMode.NIGHT_CLOCK
                    emotion = RobotEmotion.SLEEPY
                }) { Text("ساعة ليلية") }
                OutlinedButton(onClick = { mode = DeskMode.FOCUS_25_5 }) {
                    Text("تركيز 25/5")
                }
            }
            Spacer(Modifier.height(16.dp))
            if (mode == DeskMode.NIGHT_CLOCK) {
                Text(
                    now.format(DateTimeFormatter.ofPattern("HH:mm")),
                    color = Color.White, fontSize = 72.sp, fontWeight = FontWeight.Light
                )
            }
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                RobotFaceCanvas(
                    character = character,
                    emotion = emotion,
                    variationSeed = 0,
                    accessory = RobotAccessory.NONE,
                    tiltDegrees = 0f,
                    audioLevel = 0.1f,
                    onPetOrTickle = { emotion = RobotEmotion.EXCITED }
                )
            }
            if (mode == DeskMode.FOCUS_25_5) {
                FocusTimer25_5 { phase ->
                    when (phase) {
                        FocusPhase.FOCUS -> {
                            emotion = RobotEmotion.CURIOUS
                            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 180)
                            onSpeakAnnouncement("بدأ وقت التركيز، خمسة وعشرون دقيقة.")
                        }
                        FocusPhase.BREAK -> {
                            emotion = RobotEmotion.DANCE
                            tone.startTone(ToneGenerator.TONE_PROP_ACK, 220)
                            onSpeakAnnouncement("انتهى التركيز، خذ استراحة خمس دقائق.")
                        }
                        FocusPhase.DONE -> {
                            emotion = RobotEmotion.EXCITED
                            tone.startTone(ToneGenerator.TONE_PROP_ACK, 320)
                            onSpeakAnnouncement("أحسنت، أكملت جلسة التركيز.")
                        }
                        FocusPhase.READY -> emotion = RobotEmotion.CALM
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        RobotEmotion.DANCE to "رقص",
                        RobotEmotion.CURIOUS to "فضول",
                        RobotEmotion.OOPS to "أوبس",
                        RobotEmotion.EXCITED to "تحمس"
                    ).forEach { (e, label) ->
                        OutlinedButton(onClick = {
                            emotion = e
                            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
                        }) { Text(label) }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusTimer25_5(onPhaseChanged: (FocusPhase) -> Unit) {
    var phase by remember { mutableStateOf(FocusPhase.READY) }
    var remainingSeconds by remember { mutableIntStateOf(25 * 60) }
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(running, phase) {
        if (!running) return@LaunchedEffect
        while (running && remainingSeconds > 0) {
            delay(1000)
            remainingSeconds--
        }
        if (running && remainingSeconds == 0) {
            when (phase) {
                FocusPhase.FOCUS -> {
                    phase = FocusPhase.BREAK
                    remainingSeconds = 5 * 60
                    onPhaseChanged(FocusPhase.BREAK)
                }
                FocusPhase.BREAK -> {
                    phase = FocusPhase.DONE
                    running = false
                    onPhaseChanged(FocusPhase.DONE)
                }
                else -> running = false
            }
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            when (phase) {
                FocusPhase.FOCUS -> "تركيز"
                FocusPhase.BREAK -> "استراحة"
                FocusPhase.DONE -> "انتهى"
                FocusPhase.READY -> "جاهز"
            },
            color = Color.White, fontSize = 20.sp
        )
        Text(
            "%02d:%02d".format(remainingSeconds / 60, remainingSeconds % 60),
            color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.Light
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = {
                if (phase == FocusPhase.READY || phase == FocusPhase.DONE) {
                    phase = FocusPhase.FOCUS
                    remainingSeconds = 25 * 60
                    onPhaseChanged(FocusPhase.FOCUS)
                }
                running = !running
            }) { Text(if (running) "إيقاف مؤقت" else "بدء") }
            OutlinedButton(onClick = {
                running = false
                phase = FocusPhase.READY
                remainingSeconds = 25 * 60
                onPhaseChanged(FocusPhase.READY)
            }) { Text("تصفير") }
        }
    }
}
