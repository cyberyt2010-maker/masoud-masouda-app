package com.masoudmasouda.app

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * إعدادات شاملة لكل شيء في التطبيق، محفوظة محلياً في الهاتف.
 * أسماء النماذج التقنية مخفية عن المستخدم كما اتفقنا.
 */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("masoud_settings", Context.MODE_PRIVATE)

    fun extra(key: String, default: Boolean = false): Boolean =
        prefs.getBoolean(key, default)
    fun setExtra(key: String, value: Boolean) =
        prefs.edit().putBoolean(key, value).apply()
    fun extraText(key: String, default: String = ""): String =
        prefs.getString(key, default) ?: default
    fun setExtraText(key: String, value: String) =
        prefs.edit().putString(key, value).apply()

    var wakeWordEnabled: Boolean
        get() = prefs.getBoolean("wake_enabled", false)
        set(v) = prefs.edit().putBoolean("wake_enabled", v).apply()
    var wakeMasoud: Boolean
        get() = prefs.getBoolean("wake_masoud", true)
        set(v) = prefs.edit().putBoolean("wake_masoud", v).apply()
    var wakeMasouda: Boolean
        get() = prefs.getBoolean("wake_masouda", true)
        set(v) = prefs.edit().putBoolean("wake_masouda", v).apply()
    var wakeSensitivity: Float
        get() = prefs.getFloat("wake_sensitivity", 0.25f)
        set(v) = prefs.edit().putFloat("wake_sensitivity", v).apply()

    var handsFreeEnabled: Boolean
        get() = prefs.getBoolean("hands_free", true)
        set(v) = prefs.edit().putBoolean("hands_free", v).apply()
    var voicePitchMasoud: Float
        get() = prefs.getFloat("pitch_masoud", 0.85f)
        set(v) = prefs.edit().putFloat("pitch_masoud", v).apply()
    var voicePitchMasouda: Float
        get() = prefs.getFloat("pitch_masouda", 1.25f)
        set(v) = prefs.edit().putFloat("pitch_masouda", v).apply()
    var voiceSpeed: Float
        get() = prefs.getFloat("voice_speed", 1.0f)
        set(v) = prefs.edit().putFloat("voice_speed", v).apply()
    var replyDialect: String
        get() = prefs.getString("dialect", "لهجة المستخدم") ?: "لهجة المستخدم"
        set(v) = prefs.edit().putString("dialect", v).apply()

    var animationStrength: Float
        get() = prefs.getFloat("anim_strength", 1.0f)
        set(v) = prefs.edit().putFloat("anim_strength", v).apply()
    var tiltEnabled: Boolean
        get() = prefs.getBoolean("tilt", true)
        set(v) = prefs.edit().putBoolean("tilt", v).apply()
    var proactiveEnabled: Boolean
        get() = prefs.getBoolean("proactive", true)
        set(v) = prefs.edit().putBoolean("proactive", v).apply()
    var deskModeAutoNight: Boolean
        get() = prefs.getBoolean("desk_night", false)
        set(v) = prefs.edit().putBoolean("desk_night", v).apply()

    var cameraOnRequestOnly: Boolean
        get() = prefs.getBoolean("camera_request", true)
        set(v) = prefs.edit().putBoolean("camera_request", v).apply()
    var micIndicator: Boolean
        get() = prefs.getBoolean("mic_indicator", true)
        set(v) = prefs.edit().putBoolean("mic_indicator", v).apply()
    var memoryLockEnabled: Boolean
        get() = prefs.getBoolean("memory_lock", false)
        set(v) = prefs.edit().putBoolean("memory_lock", v).apply()
    var secretChatNoSave: Boolean
        get() = prefs.getBoolean("secret_no_save", false)
        set(v) = prefs.edit().putBoolean("secret_no_save", v).apply()
    var guestMode: Boolean
        get() = prefs.getBoolean("guest", false)
        set(v) = prefs.edit().putBoolean("guest", v).apply()
    var childMode: Boolean
        get() = prefs.getBoolean("child", false)
        set(v) = prefs.edit().putBoolean("child", v).apply()

    var activeModelTier: String
        get() = prefs.getString("model_tier", "light") ?: "light"
        set(v) = prefs.edit().putString("model_tier", v).apply()
    var wifiOnlyDownload: Boolean
        get() = prefs.getBoolean("wifi_only", true)
        set(v) = prefs.edit().putBoolean("wifi_only", v).apply()
    var batterySaverReduce: Boolean
        get() = prefs.getBoolean("battery_reduce", true)
        set(v) = prefs.edit().putBoolean("battery_reduce", v).apply()

    var remindersEnabled: Boolean
        get() = prefs.getBoolean("reminders", true)
        set(v) = prefs.edit().putBoolean("reminders", v).apply()
    var monitoringEnabled: Boolean
        get() = prefs.getBoolean("monitoring", false)
        set(v) = prefs.edit().putBoolean("monitoring", v).apply()
    var hiddenBrowserEnabled: Boolean
        get() = prefs.getBoolean("browser", true)
        set(v) = prefs.edit().putBoolean("browser", v).apply()
    var vipControlEnabled: Boolean
        get() = prefs.getBoolean("vip", false)
        set(v) = prefs.edit().putBoolean("vip", v).apply()
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SettingSlider(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label)
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
fun SettingsDialog(
    settings: AppSettings,
    onOpenDeskMode: () -> Unit,
    onOpenDownloads: () -> Unit,
    onDismiss: () -> Unit
) {
    var wake by remember { mutableStateOf(settings.wakeWordEnabled) }
    var wakeM by remember { mutableStateOf(settings.wakeMasoud) }
    var wakeF by remember { mutableStateOf(settings.wakeMasouda) }
    var sensitivity by remember { mutableFloatStateOf(settings.wakeSensitivity) }
    var handsFree by remember { mutableStateOf(settings.handsFreeEnabled) }
    var pitchM by remember { mutableFloatStateOf(settings.voicePitchMasoud) }
    var pitchF by remember { mutableFloatStateOf(settings.voicePitchMasouda) }
    var speed by remember { mutableFloatStateOf(settings.voiceSpeed) }
    var anim by remember { mutableFloatStateOf(settings.animationStrength) }
    var tilt by remember { mutableStateOf(settings.tiltEnabled) }
    var proactive by remember { mutableStateOf(settings.proactiveEnabled) }
    var deskNight by remember { mutableStateOf(settings.deskModeAutoNight) }
    var cameraReq by remember { mutableStateOf(settings.cameraOnRequestOnly) }
    var micInd by remember { mutableStateOf(settings.micIndicator) }
    var memLock by remember { mutableStateOf(settings.memoryLockEnabled) }
    var secret by remember { mutableStateOf(settings.secretChatNoSave) }
    var guest by remember { mutableStateOf(settings.guestMode) }
    var child by remember { mutableStateOf(settings.childMode) }
    var wifiOnly by remember { mutableStateOf(settings.wifiOnlyDownload) }
    var battery by remember { mutableStateOf(settings.batterySaverReduce) }
    var reminders by remember { mutableStateOf(settings.remindersEnabled) }
    var monitoring by remember { mutableStateOf(settings.monitoringEnabled) }
    var browser by remember { mutableStateOf(settings.hiddenBrowserEnabled) }
    var vip by remember { mutableStateOf(settings.vipControlEnabled) }
    var tier by remember { mutableStateOf(settings.activeModelTier) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("الإعدادات") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("كلمة التنبيه والصوت")
                SettingSwitch("تفعيل كلمة التنبيه", wake) { wake = it; settings.wakeWordEnabled = it }
                SettingSwitch("تنبيه مسعود", wakeM) { wakeM = it; settings.wakeMasoud = it }
                SettingSwitch("تنبيه مسعودة", wakeF) { wakeF = it; settings.wakeMasouda = it }
                SettingSlider("حساسية كلمة التنبيه", sensitivity, 0.05f..0.8f) {
                    sensitivity = it; settings.wakeSensitivity = it
                }
                SettingSwitch("محادثة بلا يدين", handsFree) {
                    handsFree = it; settings.handsFreeEnabled = it
                }
                SettingSlider("حدة صوت مسعود", pitchM, 0.5f..1.5f) {
                    pitchM = it; settings.voicePitchMasoud = it
                }
                SettingSlider("حدة صوت مسعودة", pitchF, 0.5f..1.8f) {
                    pitchF = it; settings.voicePitchMasouda = it
                }
                SettingSlider("سرعة النطق", speed, 0.6f..1.6f) {
                    speed = it; settings.voiceSpeed = it
                }

                Spacer(Modifier.height(12.dp))
                Text("الوجه والتفاعل")
                SettingSlider("قوة الحركة", anim, 0f..1.5f) {
                    anim = it; settings.animationStrength = it
                }
                SettingSwitch("ميلان الوجه مع الهاتف", tilt) {
                    tilt = it; settings.tiltEnabled = it
                }
                SettingSwitch("سلوك استباقي ونعاس", proactive) {
                    proactive = it; settings.proactiveEnabled = it
                }
                SettingSwitch("وضع مكتبي ليلي تلقائي", deskNight) {
                    deskNight = it; settings.deskModeAutoNight = it
                }
                OutlinedButton(onClick = onOpenDeskMode) { Text("فتح الوضع المكتبي") }

                Spacer(Modifier.height(12.dp))
                Text("الخصوصية والذاكرة")
                SettingSwitch("الكاميرا عند الطلب فقط", cameraReq) {
                    cameraReq = it; settings.cameraOnRequestOnly = it
                }
                SettingSwitch("مؤشر الميكروفون والكاميرا", micInd) {
                    micInd = it; settings.micIndicator = it
                }
                SettingSwitch("قفل الذاكرة بالبصمة", memLock) {
                    memLock = it; settings.memoryLockEnabled = it
                }
                SettingSwitch("محادثة سرية بلا حفظ", secret) {
                    secret = it; settings.secretChatNoSave = it
                }
                SettingSwitch("وضع الضيف", guest) { guest = it; settings.guestMode = it }
                SettingSwitch("وضع الأطفال", child) { child = it; settings.childMode = it }

                Spacer(Modifier.height(12.dp))
                Text("النموذج والتحميل")
                Row {
                    listOf("light" to "خفيف", "balanced" to "متوازن", "strong" to "قوي")
                        .forEach { (id, label) ->
                            if (tier == id) {
                                Button(onClick = { tier = id; settings.activeModelTier = id }) {
                                    Text(label)
                                }
                            } else {
                                OutlinedButton(onClick = {
                                    tier = id; settings.activeModelTier = id
                                }) { Text(label) }
                            }
                        }
                }
                SettingSwitch("التحميل بالواي فاي فقط", wifiOnly) {
                    wifiOnly = it; settings.wifiOnlyDownload = it
                }
                SettingSwitch("تقليل الاستهلاك مع موفر البطارية", battery) {
                    battery = it; settings.batterySaverReduce = it
                }
                OutlinedButton(onClick = onOpenDownloads) { Text("صفحة التحميل والحزم") }

                Spacer(Modifier.height(12.dp))
                Text("الخدمات")
                SettingSwitch("التذكيرات والمنظم", reminders) {
                    reminders = it; settings.remindersEnabled = it
                }
                SettingSwitch("المراقبة بالصور المؤرخة", monitoring) {
                    monitoring = it; settings.monitoringEnabled = it
                }
                SettingSwitch("بحث الإنترنت عند الحاجة", browser) {
                    browser = it; settings.hiddenBrowserEnabled = it
                }
                SettingSwitch("تحكم VIP في الهاتف", vip) {
                    vip = it; settings.vipControlEnabled = it
                }

                Spacer(Modifier.height(12.dp))
                Text("الخطط والإحالة والمعلومات القانونية تظهر هنا عند تفعيلها، وكل بياناتك تبقى في هاتفك.")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("تم") }
        }
    )
}

