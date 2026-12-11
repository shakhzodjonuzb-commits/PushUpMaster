package uz.ilhomvich.pushupmaster

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.ilhomvich.pushupmaster.core.*
import uz.ilhomvich.pushupmaster.ui.*

class LockActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {}
        })
        setContent { PumTheme { LockScreen(onUnlocked = { exitLock() }) } }
    }

    override fun onResume() {
        super.onResume()
        if (!Guard.check(this)) { exitLock(); return }
        if (Locker.isOwner(this)) {
            val am = getSystemService(ActivityManager::class.java)
            if (am.lockTaskModeState == ActivityManager.LOCK_TASK_MODE_NONE) runCatching { startLockTask() }
        }
    }

    private fun exitLock() {
        runCatching { stopLockTask() }
        Locker.release(this)
        startActivity(Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }
}

private fun emergency(c: Context) = runCatching {
    c.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
fun LockScreen(onUnlocked: () -> Unit) {
    val ctx = LocalContext.current
    var working by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<SessionResult?>(null) }
    var free by remember { mutableStateOf(false) }
    var shift by remember { mutableIntStateOf(Store.lockedShift(ctx).coerceAtLeast(1)) }

    if (working) {
        WorkoutScreen("Blokdan chiqish", onFinish = { r, s ->
            result = Game.complete(ctx, r, s)
            val next = Shifts.missed(ctx)
            if (next != 0) { Store.setLockedShift(ctx, next); shift = next } else free = true
            working = false
        }, onCancel = { working = false })
    } else BgGlow {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
        ) {
            Text("🔒", fontSize = 80.sp)
            Spacer(Modifier.height(12.dp))
            Text("Telefon bloklandi", fontSize = 32.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(10.dp))
            Text(
                "$shift-smena (${hm(deadlineOf(shift))} gacha) bajarilmadi.\nBarcha ilovalar toʻxtatildi. Ochish uchun $TARGET_REPS ta push-up qiling.",
                color = Muted, textAlign = TextAlign.Center, fontSize = 16.sp, lineHeight = 23.sp
            )
            Spacer(Modifier.height(32.dp))
            FireButton("💪  Mashqni boshlash") { working = true }
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = { emergency(ctx) }) { Text("📞 Favqulodda qoʻngʻiroq", color = Muted) }
            if (!Locker.isOwner(ctx)) Text("⚠️ Device Owner yoqilmagan — himoya cheklangan", color = Ember, fontSize = 12.sp)
        }
    }

    result?.let { ResultDialog(it) { result = null; if (free) onUnlocked() } }
}
