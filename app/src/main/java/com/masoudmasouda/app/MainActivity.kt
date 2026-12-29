package com.masoudmasouda.app

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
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
    var showTestPanel by remember { mutableStateOf(false) }
    var showDownloadSheet by remember { mutableStateOf(false) }
    var showMonitoringGallery by remember { mutableStateOf(false) }
    var selectedPhoto by remember { mutableStateOf<MonitoringPhoto?>(null) }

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
                    .coerceIn(-45f, 45f)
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
                    modifier = Modifier.clip(CircleShape).background(Color.Gray.copy(alpha = 0.22f))
                ) { Icon(Icons.Default.SwapHoriz, contentDescription = "تبديل الشخصية", tint = activeCharacter.primaryGlow) }

                IconButton(
                    onClick = { isSplitScreen = !isSplitScreen },
                    modifier = Modifier.clip(CircleShape).background(Color.Gray.copy(alpha = 0.22f))
                ) { Icon(Icons.Default.Splitscreen, contentDescription = "شاشة مقسومة", tint = activeCharacter.primaryGlow) }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = { showMonitoringGallery = true },
                    modifier = Modifier.clip(CircleShape).background(Color.Gray.copy(alpha = 0.22f))
                ) { Icon(Icons.Default.PhotoCamera, contentDescription = "صور المراقبة", tint = activeCharacter.primaryGlow) }

                IconButton(
                    onClick = { showDownloadSheet = true },
                    modifier = Modifier.clip(CircleShape).background(Color.Gray.copy(alpha = 0.22f))
                ) { Icon(Icons.Default.Download, contentDescription = "الحزم", tint = activeCharacter.primaryGlow) }

                IconButton(
                    onClick = { showTestPanel = !showTestPanel },
                    modifier = Modifier.clip(CircleShape).background(Color.Gray.copy(alpha = 0.22f))
                ) { Icon(Icons.Default.Tune, contentDescription = "اختبار الحالات", tint = activeCharacter.primaryGlow) }
            }
        }

        // 3. شريط اختبار الـ 14 حالة + القبعة
        if (showTestPanel) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 86.dp)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(vertical = 8.dp)
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = accessory == RobotAccessory.GUARD_CAP,
                            onClick = {
                                accessory = if (accessory == RobotAccessory.NONE) RobotAccessory.GUARD_CAP else RobotAccessory.NONE
                            },
                            label = { Text("قبعة") }
                        )
                    }
                    items(RobotEmotion.entries) { state ->
                        FilterChip(
                            selected = emotion == state,
                            onClick = {
                                emotion = state
                                variationSeed = variationGen.nextVariation(state)
                            },
                            label = { Text(state.labelAr) }
                        )
                    }
                }
            }
        }

        // 4. زر الكيبورد الصغير بالأسفل (صوتي أولاً)
        if (!showKeyboardBar) {
            SmallFloatingActionButton(
                onClick = { showKeyboardBar = true },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp),
                containerColor = Color.Gray.copy(alpha = 0.28f),
                contentColor = activeCharacter.primaryGlow
            ) {
                Icon(Icons.Default.Keyboard, contentDescription = "كتابة")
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
                        emotion = RobotEmotion.THINKING
                        keyboardInput = ""
                        scope.launch {
                            delay(1500)
                            emotion = RobotEmotion.SPEAKING
                            delay(2000)
                            emotion = RobotEmotion.CALM
                        }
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

                                    if (dlState.activeTierId == bundle.tierId) {
                                        LinearProgressIndicator(
                                            progress = { dlState.progress },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text("${dlState.statusMessage} (${dlState.downloadedMb}MB / ${dlState.totalMb}MB)", color = Color.White)
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { scope.launch { downloadManager.downloadBundle(bundle) } }) {
                                            Text(if (dlState.isPaused && dlState.activeTierId == bundle.tierId) "استكمال" else "تحميل الحزمة")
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
}
