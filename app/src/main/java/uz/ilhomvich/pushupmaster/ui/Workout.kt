package uz.ilhomvich.pushupmaster.ui

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import uz.ilhomvich.pushupmaster.core.TARGET_REPS

@Composable
fun WorkoutScreen(title: String, onFinish: (reps: Int, secs: Int) -> Unit, onCancel: (() -> Unit)?) {
    val ctx = LocalContext.current
    val view = LocalView.current
    DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }

    val sm = remember { ctx.getSystemService(SensorManager::class.java) }
    val prox = remember { sm?.getDefaultSensor(Sensor.TYPE_PROXIMITY) }
    val vib = remember { ctx.getSystemService(Vibrator::class.java) }
    val tone = remember { runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 80) }.getOrNull() }
    DisposableEffect(Unit) { onDispose { tone?.release() } }

    var countdown by remember { mutableIntStateOf(3) }
    var reps by remember { mutableIntStateOf(0) }
    var startedAt by remember { mutableLongStateOf(0L) }
    var lastRep by remember { mutableLongStateOf(0L) }
    var near by remember { mutableStateOf(false) }
    val finish by rememberUpdatedState(onFinish)

    LaunchedEffect(Unit) {
        while (countdown > 0) { tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 60); delay(1000); countdown-- }
        startedAt = System.currentTimeMillis()
        tone?.startTone(ToneGenerator.TONE_PROP_ACK, 150)
    }

    fun rep() {
        if (countdown > 0 || reps >= TARGET_REPS) return
        val now = System.currentTimeMillis()
        if (now - lastRep < 700) return // anti-cheat: one rep per 0.7 s max
        lastRep = now
        reps++
        runCatching { vib?.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE)) }
        tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 70)
    }

    if (prox != null) DisposableEffect(prox) {
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val isNear = e.values[0] < minOf(prox.maximumRange, 5f)
                if (isNear && !near) rep()
                near = isNear
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        sm?.registerListener(l, prox, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sm?.unregisterListener(l) }
    }

    LaunchedEffect(reps) {
        if (reps >= TARGET_REPS) {
            tone?.startTone(ToneGenerator.TONE_CDMA_CONFIRM, 400)
            delay(800)
            finish(reps, ((lastRep - startedAt) / 1000).toInt())
        }
    }

    val progress by animateFloatAsState(reps / TARGET_REPS.toFloat(), spring(dampingRatio = 0.6f), label = "p")
    val tapArea = if (prox == null) Modifier.clickable(
        interactionSource = remember { MutableInteractionSource() }, indication = null
    ) { rep() } else Modifier

    BgGlow {
        Column(
            Modifier.fillMaxSize().then(tapArea).statusBarsPadding().navigationBarsPadding().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontSize = 22.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                if (onCancel != null) IconButton(onClick = onCancel) { Icon(Icons.Rounded.Close, "Yopish", tint = Muted) }
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(290.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val w = 24.dp.toPx()
                    val s = Size(size.width - w, size.height - w)
                    val o = Offset(w / 2, w / 2)
                    drawArc(Color(0x1FFFFFFF), -90f, 360f, false, o, s, style = Stroke(w, cap = StrokeCap.Round))
                    drawArc(Brush.sweepGradient(listOf(Ember, Magenta, Ember)), -90f, 360f * progress, false, o, s,
                        style = Stroke(w, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (countdown > 0) {
                        Text("$countdown", fontSize = 110.sp, fontWeight = FontWeight.Black)
                        Text("Tayyorlaning", color = Muted)
                    } else {
                        Text("$reps", fontSize = 110.sp, fontWeight = FontWeight.Black)
                        Text("/ $TARGET_REPS", color = Muted, fontSize = 20.sp)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(
                when {
                    reps >= TARGET_REPS -> "🎉 Bajarildi!"
                    countdown > 0 -> "Telefonni yerga qoʻying"
                    near -> "⬇️ Pastda — endi koʻtariling"
                    else -> "⬆️ Pastga tushing"
                },
                fontSize = 18.sp, fontWeight = FontWeight.Bold,
                color = if (reps >= TARGET_REPS) Good else Color.White
            )
            Spacer(Modifier.weight(1f))
            Glass {
                Text(
                    if (prox != null)
                        "Telefonni ekrani tepaga qaragan holda koʻkragingiz ostiga qoʻying. Har safar pastga tushganingizda koʻkragingiz telefonning yuqori qismidagi sensorga yaqinlashadi — bu 1 ta takror."
                    else
                        "Bu qurilmada yaqinlik sensori yoʻq. Telefonni yerga qoʻying va har pastga tushganingizda burningiz bilan ekranga teging.",
                    color = Muted, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Start
                )
            }
        }
    }
}
