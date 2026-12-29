package com.masoudmasouda.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * شاشة إعدادات كاملة بهوية الشخصية: تدرج نيون، بطاقات زجاجية،
 * أيقونات ووصف قصير لكل خيار، وكل خدمات المشروع حرفياً.
 */

private val Ink = Color(0xFF070B14)
private val CardBg = Color(0xFF111A2B)
private val Line = Color(0xFF22314D)
private val Muted = Color(0xFF9DB2CE)

@Composable
fun SettingsScreen(
    character: CharacterType,
    settings: AppSettings,
    onOpenDeskMode: () -> Unit,
    onOpenDownloads: () -> Unit,
    onClose: () -> Unit
) {
    val accent = character.primaryGlow
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Ink, Color(0xFF0B1424), Ink)))
    ) {
        // رأس بهوية الشخصية
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(accent.copy(alpha = 0.28f), Color.Transparent)
                    )
                )
                .padding(top = 44.dp, start = 20.dp, end = 20.dp, bottom = 18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, Line, CircleShape)
                ) {
                    Icon(Icons.Default.ArrowBack, "رجوع", tint = Color.White)
                }
                Spacer(Modifier.size(14.dp))
                Column {
                    Text("الإعدادات", color = Color.White, fontSize = 28.sp,
                        fontWeight = FontWeight.Bold)
                    Text(
                        "كل شيء في مكان واحد، وبياناتك تبقى في هاتفك",
                        color = Muted, fontSize = 13.sp
                    )
                }
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier.size(14.dp).clip(CircleShape)
                        .background(accent)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Section("الصوت وكلمة التنبيه", Icons.Default.Mic, accent) {
                Toggle(settings, "wake_enabled", "كلمة التنبيه",
                    "يفق بكلمة مسعود أو مسعودة بلا لمس الهاتف", accent)
                Toggle(settings, "wake_masoud", "تنبيه مسعود", "كل شخصية تفيق بكلمتها", accent, true)
                Toggle(settings, "wake_masouda", "تنبيه مسعودة", "كل شخصية تفيق بكلمتها", accent, true)
                SliderRow(settings, "wake_sensitivity", "حساسية التنبيه",
                    "أقل تعني سماعاً أسرع وإنذارات أكثر", 0.05f..0.8f, accent)
                Toggle(settings, "hands_free", "محادثة بلا يدين",
                    "يسمع ويرجع يسمع وحدو بعد كل رد", accent, true)
                Toggle(settings, "barge_in", "المقاطعة بالكلام",
                    "تهدر وهو يهدر فيسكت ويسمعك", accent, true)
                SliderRow(settings, "pitch_masoud", "حدة صوت مسعود", "", 0.5f..1.5f, accent)
                SliderRow(settings, "pitch_masouda", "حدة صوت مسعودة", "", 0.5f..1.8f, accent)
                SliderRow(settings, "voice_speed", "سرعة النطق", "", 0.6f..1.6f, accent)
            }

            Section("الشخصية والوجه", Icons.Default.Face, accent) {
                ChoiceRow(settings, "default_character", "الشخصية الافتراضية",
                    listOf("masoud" to "مسعود", "masouda" to "مسعودة", "last" to "آخر وحدة"), accent)
                Toggle(settings, "split_default", "شاشة مقسومة افتراضياً",
                    "مسعود ومسعودة معاً نصفين", accent)
                SliderRow(settings, "anim_strength", "قوة الحركة",
                    "رمش ونظرة وتنفس وتفاعلات", 0f..1.5f, accent)
                Toggle(settings, "tilt", "ميلان الوجه مع الهاتف",
                    "الوجه يبقى مستقيماً والشاشة لا تدور", accent, true)
                Toggle(settings, "proactive", "سلوك استباقي",
                    "نعاس وفضول وردود فعل من تلقاء نفسه", accent, true)
                Toggle(settings, "tickle_reactions", "تفاعلات اللمس",
                    "ضحك عند الدغدغة وغضب عند التكرار", accent, true)
                Toggle(settings, "sfx_enabled", "مؤثرات صوتية",
                    "أصوات خفيفة فقط، بلا موسيقى أبداً", accent, true)
                Toggle(settings, "vibration", "اهتزاز التفاعل", "", accent, true)
            }

            Section("اللغة واللهجة", Icons.Default.Translate, accent) {
                ChoiceRow(settings, "dialect", "الرد باللهجة",
                    listOf("user" to "لهجتك", "fusha" to "فصحى"), accent)
                Toggle(settings, "translate_en_fr", "ترجمة إنجليزية وفرنسية",
                    "فهم وترجمة عند الطلب", accent, true)
                Toggle(settings, "study_help", "مساعدة الدراسة", "", accent, true)
                Toggle(settings, "file_help", "مساعدة الملفات", "", accent, true)
            }

            Section("الخصوصية والذاكرة", Icons.Default.Lock, accent) {
                Toggle(settings, "camera_request", "الكاميرا عند الطلب فقط",
                    "لا تصوير في الخلفية أبداً", accent, true)
                Toggle(settings, "mic_indicator", "مؤشر الميكروفون والكاميرا",
                    "تعرف دائماً متى يسمع أو يرى", accent, true)
                Toggle(settings, "memory_lock", "قفل الذاكرة بالبصمة", "", accent)
                Toggle(settings, "secret_no_save", "محادثة سرية بلا حفظ", "", accent)
                Toggle(settings, "separate_memories", "ذاكرة منفصلة لكل شخصية",
                    "سر مسعود لا يعرفه مسعودة والعكس", accent, true)
                Toggle(settings, "guest", "وضع الضيف", "بلا ذاكرة وبلا أسرار", accent)
                Toggle(settings, "child", "وضع الأطفال", "ردود آمنة وبسيطة", accent)
                ActionRow("نسيان اليوم", "يمسح ذاكرة اليوم فقط", accent) {}
                ActionRow("تصدير الذاكرة", "نسخة مشفرة برمز QR", accent) {}
                ActionRow("حذف كل الذاكرة", "لا يمكن التراجع", Color(0xFFFF6B6B)) {}
            }

            Section("النموذج والتحميل", Icons.Default.Psychology, accent) {
                ChoiceRow(settings, "model_tier", "نموذج الدردشة",
                    listOf("light" to "خفيف", "balanced" to "متوازن", "strong" to "قوي"), accent)
                Toggle(settings, "wifi_only", "التحميل بالواي فاي فقط",
                    "يحمي بيانات الهاتف", accent, true)
                Toggle(settings, "auto_resume_download", "استكمال التحميل تلقائياً",
                    "يكمل من حيث وقف مع فحص سلامة الملف", accent, true)
                Toggle(settings, "cloud_fallback", "بديل سحابي عند الحاجة",
                    "للهواتف الضعيفة، بحدود واضحة", accent)
                ActionRow("صفحة التحميل والحزم", "حجم كل حزمة قبل التحميل", accent, onOpenDownloads)
            }

            Section("الخدمات اليومية", Icons.Default.Notifications, accent) {
                Toggle(settings, "reminders", "التذكيرات والمنظم", "", accent, true)
                Toggle(settings, "alarms_timers", "منبهات ومؤقتات", "", accent, true)
                Toggle(settings, "monitoring", "المراقبة بالصور المؤرخة",
                    "بإذنك فقط، مع تاريخ ووقت كل صورة", accent)
                Toggle(settings, "browser", "بحث الإنترنت عند الحاجة",
                    "يجلب الجواب بلا إظهار مصدره التقني", accent, true)
                Toggle(settings, "open_apps", "فتح التطبيقات والمصباح", "", accent, true)
                Toggle(settings, "floating_bubble", "فقاعة عائمة",
                    "هدر معه فوق أي تطبيق", accent)
                Toggle(settings, "vip", "تحكم VIP في الهاتف",
                    "أوامر صوتية مع تأكيد قبل أي فعل حساس", accent)
            }

            Section("الوضع المكتبي", Icons.Default.DarkMode, accent) {
                Toggle(settings, "desk_night", "ساعة ليلية تلقائية",
                    "عيون نعسانة تطل في الليل", accent)
                Toggle(settings, "focus_timer", "مؤقت تركيز 25/5",
                    "تنبيهات منطوقة لبداية ونهاية كل مرحلة", accent, true)
                ActionRow("فتح الوضع المكتبي الآن", "ساعة وتركيز وحالات وجه", accent, onOpenDeskMode)
            }

            Section("التخصيص", Icons.Default.Palette, accent) {
                Toggle(settings, "rename_character", "تغيير اسم الشخصية", "ميزة Pro", accent)
                Toggle(settings, "custom_colors", "ألوان وخلفيات خاصة", "ميزة Pro", accent)
                Toggle(settings, "accessories", "إكسسوارات الوجه", "ميزة Pro", accent)
                Toggle(settings, "app_icon_choices", "اسم وأيقونة التطبيق", "ميزة Pro", accent)
            }

            Section("الحساب والخطط", Icons.Default.Person, accent) {
                ActionRow("تسجيل الدخول", "بريد أو رمز تحقق، لاحقاً", accent) {}
                ChoiceRow(settings, "plan", "الخطة",
                    listOf("free" to "مجانية", "pro" to "Pro", "ultra" to "Ultra"), accent)
                Toggle(settings, "marketing_consent", "رسائل تسويقية",
                    "موافقة منفصلة، تقدر تطفيها أي وقت", accent)
                ActionRow("الإحالة والنقاط", "35 نقطة لك ولصديقك", accent) {}
                ActionRow("استعادة المشتريات", "", accent) {}
            }

            Section("البطارية والأداء", Icons.Default.BatterySaver, accent) {
                Toggle(settings, "battery_reduce", "تقليل الاستهلاك مع موفر البطارية",
                    "يخفف الاستماع والحركة", accent, true)
                Toggle(settings, "reduce_heat", "تقليل الحرارة",
                    "يخفض الجودة عند سخونة الهاتف", accent, true)
            }

            Section("الأمان والمعلومات", Icons.Default.Security, accent) {
                ActionRow("أذونات الكاميرا والميكروفون", "تطلب عند أول دخول", accent) {}
                ActionRow("الخصوصية والقانوني", "معلومات النماذج والتراخيص", accent) {}
                ActionRow("عن مسعود ومسعودة", "رفيقك المحلي بلا سحابة", accent) {}
                ActionRow("إعادة ضبط الإعدادات", "يرجع كل شيء للافتراضي", Color(0xFFFF6B6B)) {}
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Section(
    title: String, icon: ImageVector, accent: Color,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(CardBg)
            .border(1.dp, Line, RoundedCornerShape(22.dp))
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.size(12.dp))
            Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun Toggle(
    settings: AppSettings, key: String, label: String, desc: String,
    accent: Color, default: Boolean = false
) {
    var checked by remember { mutableStateOf(settings.extra(key, default)) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = Color.White, fontSize = 15.sp)
            if (desc.isNotBlank()) Text(desc, color = Muted, fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = { checked = it; settings.setExtra(key, it) },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = accent,
                uncheckedThumbColor = Muted,
                uncheckedTrackColor = Line
            )
        )
    }
}

@Composable
private fun SliderRow(
    settings: AppSettings, key: String, label: String, desc: String,
    range: ClosedFloatingPointRange<Float>, accent: Color
) {
    var value by remember {
        mutableFloatStateOf(
            settings.extraText(key).toFloatOrNull() ?: range.start +
                (range.endInclusive - range.start) / 3f
        )
    }
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        Row {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, color = Color.White, fontSize = 15.sp)
                if (desc.isNotBlank()) Text(desc, color = Muted, fontSize = 12.sp)
            }
            Text("%.2f".format(value), color = accent, fontSize = 13.sp)
        }
        Slider(
            value = value,
            onValueChange = { value = it; settings.setExtraText(key, it.toString()) },
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent, activeTrackColor = accent,
                inactiveTrackColor = Line
            )
        )
    }
}

@Composable
private fun ChoiceRow(
    settings: AppSettings, key: String, label: String,
    options: List<Pair<String, String>>, accent: Color
) {
    var selected by remember {
        mutableStateOf(settings.extraText(key, options.first().first))
    }
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        Text(label, color = Color.White, fontSize = 15.sp)
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(Ink).border(1.dp, Line, RoundedCornerShape(14.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { (id, text) ->
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(11.dp))
                        .background(if (selected == id) accent else Color.Transparent)
                        .clickable {
                            selected = id
                            settings.setExtraText(key, id)
                        }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text,
                        color = if (selected == id) Color.Black else Muted,
                        fontSize = 14.sp,
                        fontWeight = if (selected == id) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionRow(
    label: String, desc: String, accent: Color, onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }.padding(vertical = 10.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = Color.White, fontSize = 15.sp)
            if (desc.isNotBlank()) Text(desc, color = Muted, fontSize = 12.sp)
        }
        Text("›", color = accent, fontSize = 22.sp)
    }
}
