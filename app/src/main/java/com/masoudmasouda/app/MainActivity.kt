package com.masoudmasouda.app

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import java.util.Locale
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.sqrt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val downloadManager = ModelDownloadManager(this)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    MasoudMasoudaApp(this, downloadManager)
                }
            }
        }
    }
}

@Composable
fun MasoudMasoudaApp(context: Context, downloadManager: ModelDownloadManager) {
    val scope = rememberCoroutineScope()
    val variationGen = remember { VariationGenerator() }

    var activeCharacter by remember { mutableStateOf(CharacterType.MASOUD) }
    var isSplitScreen by remember { mutableStateOf(false) }
    var emotion by remember { mutableStateOf(RobotEmotion.CALM) }
    var variationSeed by remember { mutableIntStateOf(0) }
    var accessory by remember { mutableStateOf(RobotAccessory.NONE) }
    var tiltDegrees by remember { mutableFloatStateOf(0f) }
    var tickleCount by remember { mutableIntStateOf(0) }
    var showKeyboardBar by remember { mutableStateOf(false) }
    var keyboardInput by remember { mutableStateOf("") }
    var showDownloadSheet by remember { mutableStateOf(false) }
    var showMonitoringGallery by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showDeskMode by remember { mutableStateOf(false) }
    val appSettings = remember { AppSettings(context) }
    var selectedPhoto by remember { mutableStateOf<MonitoringPhoto?>(null) }
    var replyText by remember { mutableStateOf("") }
    val brain = remember { LocalBrain(context) }
    val conversation = remember { ConversationStateMachine() }
    // أول دخول للتطبيق: طلب إذن الكاميرا والميكروفون مباشرة
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { /* الرفض ما يوقفش التطبيق: الكتابة تبقى خدامة */ }
    LaunchedEffect(Unit) {
        permissionLauncher.launch(
            arrayOf(
                android.Manifest.permission.CAMERA,
                android.Manifest.permission.RECORD_AUDIO
            )
        )
    }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale("ar")
                tts = engine
            }
        }
        onDispose { engine?.shutdown() }
    }
    fun speak(text: String) {
        tts?.setPitch(if (activeCharacter == CharacterType.MASOUD) 0.85f else 1.25f)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "masoud-reply")
    }
    fun askBrain(text: String) {
        if (text.isBlank()) return
        val detected = detectEmotionFromText(text)
        conversation.transitionTo(ConversationState.THINKING)
        emotion = RobotEmotion.THINKING
        variationSeed = variationGen.nextVariation(RobotEmotion.THINKING)
        replyText = "هممم..."
        scope.launch {
            val answer = brain.reply(text, activeCharacter)
            replyText = answer
            emotion = if (detected == RobotEmotion.THINKING || detected == RobotEmotion.LISTENING) RobotEmotion.SPEAKING else detected
            variationSeed = variationGen.nextVariation(emotion)
            conversation.transitionTo(ConversationState.SPEAKING)
            speak(answer)
            delay(4000)
            conversation.transitionTo(ConversationState.IDLE)
            emotion = RobotEmotion.CALM
        }
    }
    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) askBrain(spoken)
        }
    }

    val monitoringPhotos = remember {
        mutableStateListOf(
            MonitoringPhoto("1", "07/12", "23:55:08", "حركة أمام المكتب"),
            MonitoringPhoto("2", "07/12", "23:54:53", "دخول للغرفة"),
            MonitoringPhoto("3", "07/12", "23:54:38", "لقطة مراقبة")
        )
    }

    // حساسات الحركة والدوران والهز (دوخة عند الهز)
    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val x = e.values[0]
                val y = e.values[1]
                val z = e.values[2]
                tiltDegrees = Math.toDegrees(atan2(x.toDouble(), y.toDouble())).toFloat()
                    .coerceIn(-90f, 90f)
                val gForce = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
                if (gForce > 2.4f && emotion != RobotEmotion.DIZZY) {
                    emotion = RobotEmotion.DIZZY
                    variationSeed = variationGen.nextVariation(RobotEmotion.DIZZY)
                }
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm.unregisterListener(listener) }
    }

    // تدرج الدغدغة: مرة تضحك، وتكرارها يغضب ثم مصالحة تلقائية
    fun handlePetOrTickle() {
        tickleCount++
        if (tickleCount <= 2) {
            emotion = RobotEmotion.LAUGHING
            variationSeed = variationGen.nextVariation(RobotEmotion.LAUGHING)
        } else {
            emotion = RobotEmotion.ANGRY
            variationSeed = variationGen.nextVariation(RobotEmotion.ANGRY)
            scope.launch {
                delay(3500)
                tickleCount = 0
                emotion = RobotEmotion.CALM
            }
        }
    }

    // حياة الوجه: رمش طبيعي + نظرة تتجول + تنفس
    var blinkClosed by remember { mutableStateOf(false) }
    var gazeX by remember { mutableFloatStateOf(0f) }
    var gazeY by remember { mutableFloatStateOf(0f) }
    var breathOffset by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val scheduler = BlinkScheduler()
        while (true) {
            delay(scheduler.nextDelayMs())
            blinkClosed = true; delay(scheduler.closedMs); blinkClosed = false
            if (scheduler.isDoubleBlink()) {
                delay(scheduler.doubleGapMs)
                blinkClosed = true; delay(scheduler.closedMs); blinkClosed = false
            }
        }
    }
    LaunchedEffect(Unit) {
        val wanderer = GazeWanderer()
        while (true) {
            delay(wanderer.restMs())
            val (tx, ty) = wanderer.nextTarget()
            gazeX = tx; gazeY = ty
        }
    }
    LaunchedEffect(emotion) {
        val amp = Breathing.amplitudePx(emotion)
        val half = Breathing.periodMs(emotion) / 2
        while (true) {
            breathOffset = -amp / 2; delay(half)
            breathOffset = amp / 2; delay(half)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. الوجه التفاعلي (فردي أو شاشة مقسومة)
        if (!isSplitScreen) {
            RobotFaceCanvas(
                character = activeCharacter,
                emotion = emotion,
                variationSeed = variationSeed,
                accessory = accessory,
                tiltDegrees = tiltDegrees,
                audioLevel = if (emotion == RobotEmotion.SPEAKING || emotion == RobotEmotion.LISTENING) 0.7f else 0.1f,
                modifier = Modifier
                    .offset(x = (gazeX * 14).dp, y = (gazeY * 8 + breathOffset).dp)
                    .graphicsLayer(scaleY = if (blinkClosed) 0.92f else 1f),
                onPetOrTickle = { handlePetOrTickle() }
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                RobotFaceCanvas(
                    character = CharacterType.MASOUD,
                    emotion = emotion,
                    variationSeed = variationSeed,
                    accessory = accessory,
                    tiltDegrees = tiltDegrees,
                    audioLevel = 0.5f,
                    modifier = Modifier.weight(1f),
                    onPetOrTickle = { handlePetOrTickle() }
                )
                RobotFaceCanvas(
                    character = CharacterType.MASOUDA,
                    emotion = if (emotion == RobotEmotion.SPEAKING) RobotEmotion.LISTENING else emotion,
                    variationSeed = variationSeed,
                    accessory = accessory,
                    tiltDegrees = tiltDegrees,
                    audioLevel = 0.2f,
                    modifier = Modifier.weight(1f),
                    onPetOrTickle = { handlePetOrTickle() }
                )
            }
        }

        // 2. أزرار علوية شفافة وخفيفة لا تكسر بساطة الوجه
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = 36.dp, start = 16.dp, end = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = {
                        activeCharacter = if (activeCharacter == CharacterType.MASOUD) CharacterType.MASOUDA else CharacterType.MASOUD
                    },
                    modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.10f))
                ) { Icon(Icons.Default.SwapHoriz, contentDescription = "تبديل الشخصية", tint = activeCharacter.primaryGlow) }

                IconButton(
                    onClick = { isSplitScreen = !isSplitScreen },
                    modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.10f))
                ) { Icon(Icons.Default.Splitscreen, contentDescription = "شاشة مقسومة", tint = activeCharacter.primaryGlow) }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = { showMonitoringGallery = true },
                    modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.10f))
                ) { Icon(Icons.Default.PhotoCamera, contentDescription = "صور المراقبة", tint = activeCharacter.primaryGlow) }

                IconButton(
                    onClick = { showDownloadSheet = true },
                    modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.10f))
                ) { Icon(Icons.Default.Download, contentDescription = "الحزم", tint = activeCharacter.primaryGlow) }

                IconButton(
                    onClick = { showSettings = true },
                    modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.10f))
                ) { Icon(Icons.Default.Settings, contentDescription = "الإعدادات", tint = activeCharacter.primaryGlow) }

            }
        }

        // فقاعة الرد النصي
        if (replyText.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 96.dp, start = 24.dp, end = 24.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF111A2B).copy(alpha = 0.88f))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) { Text(replyText, color = Color.White) }
        }

        // 4. زر الكيبورد الصغير بالأسفل (صوتي أولاً)
        if (!showKeyboardBar) {
            Row(
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = {
                        // مقاطعة: المستخدم يهدر، الروبوت يسكت ويسمع
                        tts?.stop()
                        conversation.transitionTo(ConversationState.LISTENING)
                        emotion = RobotEmotion.LISTENING
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-DZ")
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "اهدر، راني نسمع فيك")
                        }
                        try { speechLauncher.launch(intent) } catch (e: Exception) {
                            replyText = "خدمة التعرف على الصوت ما هيش متوفرة في هاد الهاتف، اكتبلي بالكيبورد."
                        }
                    },
                    containerColor = Color(0xFF111A2B),
                    contentColor = activeCharacter.primaryGlow
                ) { Icon(Icons.Default.Mic, contentDescription = "كلام") }
                SmallFloatingActionButton(
                    onClick = { showKeyboardBar = true },
                    containerColor = Color(0xFF111A2B),
                    contentColor = activeCharacter.primaryGlow
                ) { Icon(Icons.Default.Keyboard, contentDescription = "كتابة") }
            }
        } else {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF1E1E1E))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextField(
                    value = keyboardInput,
                    onValueChange = { keyboardInput = it },
                    placeholder = { Text("اكتب رسالة...") },
                    modifier = Modifier.weight(1f),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    )
                )
                IconButton(onClick = {
                    if (keyboardInput.isNotBlank()) {
                        val text = keyboardInput
                        keyboardInput = ""
                        askBrain(text)
                    }
                    showKeyboardBar = false
                }) {
                    Icon(Icons.Default.Send, contentDescription = "إرسال", tint = activeCharacter.primaryGlow)
                }
            }
        }

        // 5. شاشة صور المراقبة (مطابقة للقطة 00:00 و 01:28 في الفيديو)
        if (showMonitoringGallery) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF121212))
                    .padding(top = 36.dp, start = 16.dp, end = 16.dp)
            ) {
                if (selectedPhoto == null) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("صور المراقبة", style = MaterialTheme.typography.titleLarge, color = Color.White)
                            IconButton(onClick = { showMonitoringGallery = false }) {
                                Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = Color.White)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(monitoringPhotos, key = { it.id }) { photo ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color(0xFF1E2429))
                                        .clickable { selectedPhoto = photo }
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        IconButton(onClick = { monitoringPhotos.remove(photo) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "حذف", tint = Color(0xFFB0BEC5))
                                        }
                                        IconButton(onClick = { selectedPhoto = photo }) {
                                            Icon(Icons.Default.ZoomIn, contentDescription = "عرض", tint = Color(0xFF00E5FF))
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(photo.dateText, color = Color.White)
                                        Text(photo.timeText, color = Color(0xFFB0BEC5))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${selectedPhoto!!.timeText} ${selectedPhoto!!.dateText}", color = Color.White)
                            IconButton(onClick = { selectedPhoto = null }) {
                                Icon(Icons.Default.Close, contentDescription = "رجوع", tint = Color.White)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(vertical = 24.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0xFF263238)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("معاينة اللقطة: ${selectedPhoto!!.summary}", color = Color.White)
                        }
                    }
                }
            }
        }

        // 6. نافذة مدير تحميل الحزم (بلا كشف أسماء النماذج التقنية)
        if (showDownloadSheet) {
            val dlState by downloadManager.state.collectAsState()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF121212))
                    .padding(top = 36.dp, start = 16.dp, end = 16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("إدارة الحزم والخطط (تجريبي)", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        IconButton(onClick = { showDownloadSheet = false }) {
                            Icon(Icons.Default.Close, contentDescription = "إغلاق", tint = Color.White)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(ModelCatalog.bundles) { bundle ->
                            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1E2429))) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(bundle.uiTitle, style = MaterialTheme.typography.titleMedium, color = Color.White)
                                        Text(bundle.planBadge, color = Color(0xFF00E5FF))
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(bundle.capabilityNote, style = MaterialTheme.typography.bodySmall, color = Color(0xFFCFD8DC))
                                    Spacer(Modifier.height(6.dp))
                                    Text(bundle.storageNotice, style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFCA28))
                                    Spacer(Modifier.height(10.dp))

                                    val savedMb = downloadManager.existingBytes(bundle) / (1024 * 1024)
                                    val totalMb = bundle.components.sumOf { it.expectedBytes } / (1024 * 1024)
                                    if (dlState.activeTierId != bundle.tierId && savedMb > 0) {
                                        Text("تقدم محفوظ: ${savedMb}MB / ${totalMb}MB — الاستكمال يكمل من هنا", color = Color(0xFF80CBC4))
                                        Spacer(Modifier.height(4.dp))
                                    }
                                    if (dlState.activeTierId == bundle.tierId) {
                                        LinearProgressIndicator(
                                            progress = { dlState.progress },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text("${dlState.statusMessage} (${dlState.downloadedMb}MB / ${dlState.totalMb}MB)", color = Color.White)
                                    }

                                    val bundleComplete = downloadManager.isBundleComplete(bundle)
                                    val isActiveBundle = downloadManager.activeTierId() == bundle.tierId
                                    if (bundleComplete) {
                                        Text(if (isActiveBundle) "الحزمة مكتملة وهي النشطة ✓" else "الحزمة مكتملة ✓ اختارها باش تولي النشطة", color = Color(0xFF69F0AE))
                                        Spacer(Modifier.height(6.dp))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (bundleComplete && !isActiveBundle) {
                                            Button(onClick = { downloadManager.setActiveTier(bundle) }) {
                                                Text("اختارها")
                                            }
                                        }
                                        Button(onClick = { scope.launch { downloadManager.downloadBundle(bundle) } }) {
                                            Text(if (bundleComplete) "إعادة فحص" else if (savedMb > 0) "استكمال التحميل" else "تحميل الحزمة")
                                        }
                                        if (dlState.isDownloading && dlState.activeTierId == bundle.tierId) {
                                            OutlinedButton(onClick = { downloadManager.pause() }) { Text("إيقاف") }
                                        }
                                        TextButton(onClick = { downloadManager.deleteBundle(bundle) }) { Text("حذف") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsScreen(
            character = activeCharacter,
            settings = appSettings,
            onOpenDeskMode = { showSettings = false; showDeskMode = true },
            onOpenDownloads = { showSettings = false; showDownloadSheet = true },
            onClose = { showSettings = false }
        )
    }
    if (showDeskMode) {
        Box(modifier = Modifier.fillMaxSize()) {
            DeskModeScreen(
                character = activeCharacter,
                onSpeakAnnouncement = { speak(it) }
            )
            IconButton(
                onClick = { showDeskMode = false },
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
                    .clip(CircleShape).background(Color.Gray.copy(alpha = 0.35f))
            ) { Icon(Icons.Default.Close, contentDescription = "إغلاق الوضع المكتبي", tint = Color.White) }
        }
    }
}

// الحالة المزاجية تلقائية من فهم الكلام، بلا خانات اختيار
fun detectEmotionFromText(text: String): RobotEmotion {
    val t = text.lowercase()
    fun has(vararg words: String) = words.any { t.contains(it) }
    return when {
        has("اختبئ", "اختبي", "تخبى", "hide") -> RobotEmotion.HIDING
        has("راقب", "مراقبة", "monitor") -> RobotEmotion.MONITORING
        has("ههه", "ضحك", "نكتة", "مضحك", "lol") -> RobotEmotion.LAUGHING
        has("غاضب", "زعفان", "معصب", "angry") -> RobotEmotion.ANGRY
        has("حزين", "زعلان", "بكيت", "sad") -> RobotEmotion.SAD
        has("خجل", "حشمان", "shy") -> RobotEmotion.SHY
        has("نعسان", "نوم", "تعبان", "sleep") -> RobotEmotion.SLEEPY
        has("واو", "مفاجأة", "wow") -> RobotEmotion.SURPRISED
        has("فرحان", "سعيد", "مبروك", "رائع", "happy") -> RobotEmotion.HAPPY
        has("؟", "?", "علاش", "كيفاش", "واش", "لماذا", "كيف") -> RobotEmotion.THINKING
        else -> RobotEmotion.LISTENING
    }
}
