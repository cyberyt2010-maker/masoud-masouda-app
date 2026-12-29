package com.masoudmasouda.app

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RobotFaceCanvas(
    character: CharacterType,
    emotion: RobotEmotion,
    variationSeed: Int,
    accessory: RobotAccessory,
    tiltDegrees: Float, // من حساس الدوران ليبقى الوجه مستقيماً
    audioLevel: Float,  // 0f..1f لنبض القوسين والفم
    modifier: Modifier = Modifier,
    onPetOrTickle: () -> Unit,
    onDragOffset: (Offset) -> Unit = {}
) {
    // 1. رمش تلقائي عشوائي
    var isBlinking by remember { mutableStateOf(false) }
    LaunchedEffect(emotion) {
        while (true) {
            delay((2400L..5200L).random())
            if (emotion != RobotEmotion.SLEEPY && emotion != RobotEmotion.HIDING) {
                isBlinking = true
                delay(120)
                isBlinking = false
            }
        }
    }

    // 2. تنفس وحركة مستمرة (60fps)
    val infiniteTransition = rememberInfiniteTransition(label = "robot_loop")
    val breathPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2800, easing = LinearEasing)),
        label = "breath"
    )
    val shakePhase by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(55, easing = LinearEasing), RepeatMode.Reverse),
        label = "shake"
    )
    val scanProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scan"
    )

    // 3. اللون المتوهج حسب الحالة (أحمر/برتقالي ناري للغضب والمراقبة كما في الفيديو)
    val targetGlowColor = when (emotion) {
        RobotEmotion.ANGRY -> Color(0xFFFF5722)
        RobotEmotion.MONITORING -> Color(0xFFFF6D00)
        RobotEmotion.SHY -> if (character == CharacterType.MASOUD) Color(0xFF64B5F6) else Color(0xFFFF80AB)
        RobotEmotion.HAPPY, RobotEmotion.LAUGHING -> character.primaryGlow
        else -> character.primaryGlow
    }
    val glowColor by animateColorAsState(targetGlowColor, tween(320), label = "glowColor")

    // 4. تحولات أبعاد العين (مربع مستدير -> كبسولة -> هلال -> غاضب)
    val targetEyeHeightScale = when {
        isBlinking -> 0.08f
        emotion == RobotEmotion.THINKING -> 0.42f
        emotion == RobotEmotion.SLEEPY -> 0.22f
        emotion == RobotEmotion.SURPRISED -> 1.18f
        emotion == RobotEmotion.ANGRY -> 0.68f
        else -> 1.0f
    }
    val eyeHeightScale by animateFloatAsState(
        targetValue = targetEyeHeightScale,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 380f),
        label = "eyeHeight"
    )

    // إزاحة الاختباء لطرف الشاشة
    val hideOffsetX by animateFloatAsState(
        targetValue = if (emotion == RobotEmotion.HIDING) 0.42f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 220f),
        label = "hideX"
    )

    // إزاحة اللمس والسحب
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    val animatedDragX by animateFloatAsState(dragOffset.x, spring(0.5f, 250f), label = "dragX")
    val animatedDragY by animateFloatAsState(dragOffset.y, spring(0.5f, 250f), label = "dragY")

    // تنويع خفيف من الـ 40 نسخة لكل حالة
    val variationTilt = remember(variationSeed, emotion) {
        ((variationSeed % 9) - 4) * 1.4f
    }
    val variationLookX = remember(variationSeed, emotion) {
        if (emotion == RobotEmotion.THINKING || emotion == RobotEmotion.CALM) {
            ((variationSeed % 7) - 3) * 8f
        } else 0f
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onPetOrTickle() })
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        dragOffset = Offset.Zero
                        onDragOffset(Offset.Zero)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragOffset = Offset(
                            (dragOffset.x + dragAmount.x).coerceIn(-90f, 90f),
                            (dragOffset.y + dragAmount.y).coerceIn(-90f, 90f)
                        )
                        onDragOffset(dragOffset)
                    }
                )
            }
    ) {
        // خلفية صافية بلا إطار ولا بطاقة
        drawRect(color = character.bgColor)

        val w = size.width
        val h = size.height
        val baseUnit = minOf(w, h) * 0.185f
        val eyeWidth = baseUnit * 1.05f
        val eyeHeight = baseUnit * 1.02f * eyeHeightScale
        val eyeGap = baseUnit * 0.34f
        val cornerRadius = baseUnit * 0.28f

        val shakeX = if (emotion == RobotEmotion.ANGRY) shakePhase * 12f else 0f
        val dizzyOffsetX = if (emotion == RobotEmotion.DIZZY) cos(breathPhase * 3f) * 18f else 0f
        val dizzyOffsetY = if (emotion == RobotEmotion.DIZZY) sin(breathPhase * 3f) * 14f else 0f
        val breathY = sin(breathPhase) * 8f

        val faceHalfW = baseUnit * 1.75f
        val faceHalfH = baseUnit * 1.45f
        val centerX = (w / 2f + (w * hideOffsetX) + animatedDragX + shakeX + dizzyOffsetX + variationLookX)
            .coerceIn(faceHalfW, (w - faceHalfW).coerceAtLeast(faceHalfW))
        val centerY = (h / 2f + animatedDragY + breathY + dizzyOffsetY)
            .coerceIn(faceHalfH + 70f, (h - faceHalfH - 70f).coerceAtLeast(faceHalfH + 70f))

        drawIntoCanvas { canvas ->
            val nc = canvas.nativeCanvas
            nc.save()
            // دوران مضاد لميلان الهاتف ليبقى الوجه مستقيماً ومقابلاً للمستخدم
            nc.rotate(tiltDegrees + variationTilt, centerX, centerY)

            // فرشة التوهج النيوني (مطابقة لتوهج الفيديو)
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = glowColor.toArgb()
                style = Paint.Style.FILL
                maskFilter = BlurMaskFilter(34f, BlurMaskFilter.Blur.NORMAL)
                alpha = if (character == CharacterType.MASOUD) 210 else 150
            }
            val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (emotion == RobotEmotion.ANGRY) Color(0xFFFFD180).toArgb() else glowColor.toArgb()
                style = Paint.Style.FILL
            }
            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = glowColor.toArgb()
                style = Paint.Style.STROKE
                strokeWidth = 7f
                strokeCap = Paint.Cap.ROUND
                maskFilter = BlurMaskFilter(10f, BlurMaskFilter.Blur.SOLID)
            }

            // 1. رسم القوسين الصوتيين على الجانبين (( )) كما في الفيديو
            val arcPulse = 1f + (audioLevel * 0.22f) + (sin(breathPhase * 2f) * 0.05f)
            val totalFaceWidth = (eyeWidth * 2f) + eyeGap
            for (ring in 1..2) {
                val spread = (ring * 32f) * arcPulse
                arcPaint.alpha = if (ring == 1) 200 else 115
                val leftArcRect = RectF(
                    centerX - totalFaceWidth / 2f - spread - 40f,
                    centerY - baseUnit * 0.72f,
                    centerX - totalFaceWidth / 2f - spread + 40f,
                    centerY + baseUnit * 0.72f
                )
                val rightArcRect = RectF(
                    centerX + totalFaceWidth / 2f + spread - 40f,
                    centerY - baseUnit * 0.72f,
                    centerX + totalFaceWidth / 2f + spread + 40f,
                    centerY + baseUnit * 0.72f
                )
                nc.drawArc(leftArcRect, 138f, 84f, false, arcPaint)
                nc.drawArc(rightArcRect, -42f, 84f, false, arcPaint)
            }

            // دالة مساعدة لرسم كل عين حسب الحالة الشعورية
            fun drawEye(isLeft: Boolean) {
                val cx = if (isLeft) centerX - (eyeGap / 2f) - (eyeWidth / 2f)
                else centerX + (eyeGap / 2f) + (eyeWidth / 2f)
                val rect = RectF(
                    cx - eyeWidth / 2f,
                    centerY - eyeHeight / 2f,
                    cx + eyeWidth / 2f,
                    centerY + eyeHeight / 2f
                )

                val path = Path()
                when (emotion) {
                    RobotEmotion.HAPPY, RobotEmotion.LAUGHING -> {
                        // قوس/هلال سعيد منحني للأعلى من الأسفل كما في لقطة اللمس بالفيديو
                        path.addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
                        val cutPath = Path().apply {
                            addOval(
                                RectF(
                                    rect.left - eyeWidth * 0.1f,
                                    rect.centerY() + eyeHeight * 0.08f,
                                    rect.right + eyeWidth * 0.1f,
                                    rect.bottom + eyeHeight * 0.75f
                                ),
                                Path.Direction.CW
                            )
                        }
                        path.op(cutPath, Path.Op.DIFFERENCE)
                    }

                    RobotEmotion.ANGRY -> {
                        // عينان حادتان مائلتان للداخل \ / كما في لقطة الغضب بالفيديو
                        val slant = eyeHeight * 0.45f
                        if (isLeft) {
                            path.moveTo(rect.left, rect.top)
                            path.lineTo(rect.right, rect.top + slant)
                            path.lineTo(rect.right, rect.bottom)
                            path.lineTo(rect.left, rect.bottom)
                        } else {
                            path.moveTo(rect.left, rect.top + slant)
                            path.lineTo(rect.right, rect.top)
                            path.lineTo(rect.right, rect.bottom)
                            path.lineTo(rect.left, rect.bottom)
                        }
                        path.close()
                    }

                    RobotEmotion.SAD -> {
                        val slant = eyeHeight * 0.35f
                        if (isLeft) {
                            path.moveTo(rect.left, rect.top + slant)
                            path.lineTo(rect.right, rect.top)
                            path.lineTo(rect.right, rect.bottom)
                            path.lineTo(rect.left, rect.bottom)
                        } else {
                            path.moveTo(rect.left, rect.top)
                            path.lineTo(rect.right, rect.top + slant)
                            path.lineTo(rect.right, rect.bottom)
                            path.lineTo(rect.left, rect.bottom)
                        }
                        path.close()
                    }

                    else -> {
                        // مستطيلان مستديرا الحواف أو كبسولتان عند التفكير
                        val r = if (emotion == RobotEmotion.THINKING) eyeHeight / 2f else cornerRadius
                        path.addRoundRect(rect, r, r, Path.Direction.CW)
                    }
                }

                nc.drawPath(path, glowPaint)
                nc.drawPath(path, corePaint)

                // وميض مسح داخلي أثناء التفكير/الاستماع كما في ثانية 00:20 من الفيديو
                if (emotion == RobotEmotion.THINKING || emotion == RobotEmotion.LISTENING) {
                    val scanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.White.copy(alpha = 0.55f).toArgb()
                    }
                    val scanX = rect.left + (rect.width() * scanProgress)
                    nc.save()
                    nc.clipPath(path)
                    nc.drawRect(scanX - 18f, rect.top, scanX + 18f, rect.bottom, scanPaint)
                    nc.restore()
                }
            }

            drawEye(isLeft = true)
            drawEye(isLeft = false)

            // 2. رسم الفم البسيط المتناسق (مطلوب في البريف)
            val mouthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = glowColor.toArgb()
                style = Paint.Style.STROKE
                strokeWidth = 9f
                strokeCap = Paint.Cap.ROUND
                maskFilter = BlurMaskFilter(10f, BlurMaskFilter.Blur.SOLID)
            }
            val mouthY = centerY + baseUnit * 0.85f
            val mouthW = baseUnit * 0.55f
            val mouthRect = RectF(centerX - mouthW / 2f, mouthY - 22f, centerX + mouthW / 2f, mouthY + 22f)
            when (emotion) {
                RobotEmotion.HAPPY, RobotEmotion.LAUGHING -> nc.drawArc(mouthRect, 15f, 150f, false, mouthPaint)
                RobotEmotion.SAD, RobotEmotion.ANGRY -> nc.drawArc(mouthRect, 195f, 150f, false, mouthPaint)
                RobotEmotion.SPEAKING -> {
                    val open = 10f + (audioLevel * 28f) + (sin(breathPhase * 6f) * 8f)
                    nc.drawOval(RectF(centerX - mouthW * 0.35f, mouthY - open, centerX + mouthW * 0.35f, mouthY + open), mouthPaint)
                }
                RobotEmotion.SURPRISED -> nc.drawCircle(centerX, mouthY, 18f, mouthPaint)
                else -> nc.drawLine(centerX - mouthW * 0.32f, mouthY, centerX + mouthW * 0.32f, mouthY, mouthPaint)
            }

            // 3. علامة الاستفهام المضيئة فوق العينين عند التفكير (مطابقة للقطة 01:32)
            if (emotion == RobotEmotion.THINKING) {
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = glowColor.toArgb()
                    textSize = baseUnit * 0.72f
                    textAlign = Paint.Align.CENTER
                    isFakeBoldText = true
                    maskFilter = BlurMaskFilter(12f, BlurMaskFilter.Blur.SOLID)
                }
                nc.drawText("?", centerX + eyeGap * 0.45f, centerY - baseUnit * 0.78f, textPaint)
            }

            // 4. رمز النوم Zzz
            if (emotion == RobotEmotion.SLEEPY) {
                val zPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = glowColor.toArgb()
                    textSize = baseUnit * 0.45f
                    isFakeBoldText = true
                }
                nc.drawText("Zzz", centerX + baseUnit * 0.9f, centerY - baseUnit * 0.75f, zPaint)
            }

            // 5. القبعة المضيئة (مطابقة للقطتي 00:28 و 01:04 في الفيديو)
            if (accessory == RobotAccessory.GUARD_CAP || emotion == RobotEmotion.MONITORING) {
                val capTopY = centerY - baseUnit * 1.15f
                val capBottomY = centerY - baseUnit * 0.62f
                val capPath = Path().apply {
                    moveTo(centerX - baseUnit * 1.15f, capTopY)
                    lineTo(centerX + baseUnit * 1.15f, capTopY)
                    lineTo(centerX + baseUnit * 0.85f, capBottomY)
                    lineTo(centerX - baseUnit * 0.85f, capBottomY)
                    close()
                }
                nc.drawPath(capPath, glowPaint)
                nc.drawPath(capPath, corePaint)

                // نجمة وسط القبعة
                val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = character.bgColor.toArgb()
                    textSize = baseUnit * 0.36f
                    textAlign = Paint.Align.CENTER
                }
                nc.drawText("★", centerX, (capTopY + capBottomY) / 2f + 12f, starPaint)
            }

            nc.restore()
        }
    }
}
