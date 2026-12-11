package uz.ilhomvich.pushupmaster

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import uz.ilhomvich.pushupmaster.core.*
import uz.ilhomvich.pushupmaster.ui.*
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.initEnforce(this)
        Locker.harden(this)
        Schedule.scheduleAll(this)
        if (Guard.check(this)) { Locker.show(this); finish(); return }
        setContent { PumTheme { App() } }
    }

    override fun onResume() {
        super.onResume()
        if (!isFinishing && Guard.check(this)) { Locker.show(this); finish() }
    }
}

@Composable
fun App() {
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var page by rememberSaveable { mutableStateOf("") }
    var tick by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<SessionResult?>(null) }
    var confirmRemove by remember { mutableStateOf(false) }

    if (page.isNotEmpty()) BackHandler { page = "" }

    when (page) {
        "workout" -> WorkoutScreen("Push-Up mashqi", onFinish = { r, s ->
            result = Game.complete(ctx, r, s); page = ""; tick++
        }, onCancel = { page = "" })
        "remove" -> WorkoutScreen("Himoyani oʻchirish", onFinish = { _, _ ->
            Locker.removeOwner(ctx); page = ""; tick++
            Toast.makeText(ctx, "Device Owner oʻchirildi. Endi ilovani oʻchirish mumkin.", Toast.LENGTH_LONG).show()
        }, onCancel = { page = "" })
        "help" -> TextPage("Yordam", HELP_TEXT) { page = "" }
        "privacy" -> TextPage("Maxfiylik siyosati", PRIVACY_TEXT) { page = "" }
        "about" -> AboutPage { page = "" }
        else -> BgGlow {
            Scaffold(
                containerColor = Color.Transparent,
                bottomBar = {
                    NavigationBar(containerColor = Color(0xF00D101A)) {
                        listOf(
                            "Bosh sahifa" to Icons.Rounded.Home, "Yutuqlar" to Icons.Rounded.Star,
                            "Tarix" to Icons.Rounded.DateRange, "Koʻproq" to Icons.Rounded.Menu
                        ).forEachIndexed { i, (label, icon) ->
                            NavigationBarItem(
                                selected = tab == i, onClick = { tab = i },
                                icon = { Icon(icon, label) }, label = { Text(label, fontSize = 11.sp) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color.White, selectedTextColor = Color.White,
                                    indicatorColor = Magenta.copy(alpha = .35f),
                                    unselectedIconColor = Muted, unselectedTextColor = Muted
                                )
                            )
                        }
                    }
                }
            ) { pad ->
                Box(Modifier.padding(pad)) {
                    when (tab) {
                        0 -> HomeScreen(tick) { page = "workout" }
                        1 -> AchScreen(tick)
                        2 -> HistoryScreen(tick)
                        else -> MoreScreen(tick, open = { page = it }, remove = { confirmRemove = true })
                    }
                }
            }
        }
    }

    result?.let { ResultDialog(it) { result = null } }
    if (confirmRemove) AlertDialog(
        onDismissRequest = { confirmRemove = false },
        containerColor = Color(0xFF151927),
        title = { Text("Himoyani oʻchirasizmi?", fontWeight = FontWeight.Black) },
        text = { Text("Device Owner, oʻchirishdan himoya va barcha cheklovlar olib tashlanadi. Tasdiqlash uchun $TARGET_REPS ta push-up qiling.") },
        confirmButton = { TextButton(onClick = { confirmRemove = false; page = "remove" }) { Text("Mashqni boshlash", color = Magenta, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Bekor qilish", color = Muted) } }
    )
}

fun greeting(h: Int) = when {
    h < 5 -> "Xayrli tun 🌙"
    h < 12 -> "Xayrli tong ☀️"
    h < 18 -> "Xayrli kun 👋"
    else -> "Xayrli kech 🌆"
}

fun left(d: Duration): String { val s = d.seconds; return "%02d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60) }

@Composable
fun HomeScreen(tick: Int, onStart: () -> Unit) {
    val ctx = LocalContext.current
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = LocalDateTime.now() } }
    val xp = remember(tick) { Store.int(ctx, "xp") }
    val (lvl, cur, need) = Game.levelInfo(xp)
    val streak = remember(tick) { Game.streak(ctx) }
    val st = remember(tick) { Game.stats(ctx) }
    val achCount = remember(tick) { Store.strSet(ctx, "ach").size }
    val owner = remember(tick) { Locker.isOwner(ctx) }
    val prog by animateFloatAsState(cur.toFloat() / need, label = "xp")
    val today = now.toLocalDate()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(greeting(now.hour), color = Muted, fontSize = 15.sp)
                Text("PushUpMaster", fontSize = 30.sp, fontWeight = FontWeight.Black)
            }
            Box(Modifier.size(54.dp).clip(CircleShape).background(Fire), contentAlignment = Alignment.Center) {
                Text("$lvl", fontWeight = FontWeight.Black, fontSize = 22.sp)
            }
        }
        if (!owner) Glass {
            Text("⚠️ Himoya toʻliq emas", fontWeight = FontWeight.Bold, color = Ember)
            Text("Device Owner yoqilmagan, shuning uchun ilovalarni bloklab boʻlmaydi. Koʻproq → Yordam boʻlimidagi buyruqni bajaring.",
                color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Glass {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${lvl}-daraja: ${Game.title(lvl)}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text("$cur / $need XP", color = Muted, fontSize = 13.sp)
            }
            Spacer(Modifier.height(10.dp))
            Bar(prog)
        }
        Glass {
            Text("Bugungi smenalar", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.height(12.dp))
            ShiftRow(1, now, Store.shiftDone(ctx, today, 1))
            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = Border)
            ShiftRow(2, now, Store.shiftDone(ctx, today, 2))
        }
        FireButton("💪  $TARGET_REPS ta push-up boshlash", onClick = onStart)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatBox("🔥", "$streak", "Kunlik zanjir", Modifier.weight(1f))
            StatBox("💪", "${st.reps}", "Jami takror", Modifier.weight(1f))
            StatBox("🏅", "$achCount", "Yutuqlar", Modifier.weight(1f))
        }
        Glass {
            Text("Bugungi fikr", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            Text(QUOTES[today.dayOfYear % QUOTES.size], fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun ShiftRow(shift: Int, now: LocalDateTime, done: Boolean) {
    val d = now.toLocalDate()
    val dl = d.atTime(deadlineOf(shift))
    val start = if (shift == 1) d.atStartOfDay() else d.atTime(DEADLINE_1)
    val (txt, col) = when {
        done -> "✅ Bajarildi" to Good
        !now.isBefore(dl) -> "🔒 Muddat oʻtdi" to Magenta
        now.isBefore(start) -> "🕑 ${hm(DEADLINE_1)} dan" to Muted
        else -> "⏳ ${left(Duration.between(now, dl))}" to Ember
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("$shift-smena", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text("${hm(deadlineOf(shift))} gacha", color = Muted, fontSize = 13.sp)
        }
        Text(txt, color = col, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
fun AchScreen(tick: Int) {
    val ctx = LocalContext.current
    val have = remember(tick) { Store.strSet(ctx, "ach") }
    LazyVerticalGrid(
        GridCells.Fixed(2), Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Title("Yutuqlar")
                Text("${have.size} / ${ACHS.size} ochildi · har biri +25 XP", color = Muted)
                Spacer(Modifier.height(10.dp))
                Bar(have.size.toFloat() / ACHS.size)
            }
        }
        gridItems(ACHS) { a ->
            val on = a.id in have
            Glass(Modifier.heightIn(min = 150.dp).alpha(if (on) 1f else 0.5f), padding = 16.dp) {
                Text(if (on) a.emoji else "🔒", fontSize = 34.sp)
                Spacer(Modifier.height(8.dp))
                Text(a.title, fontWeight = FontWeight.Bold)
                Text(a.desc, color = Muted, fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
    }
}

@Composable
fun HistoryScreen(tick: Int) {
    val ctx = LocalContext.current
    val hist = remember(tick) { Store.history(ctx).reversed() }
    val today = LocalDate.now()
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Title("Tarix") }
        item {
            Glass {
                Text("Soʻnggi 7 kun", fontWeight = FontWeight.Bold)
                Text("Yuqori nuqta — 1-smena, pastki — 2-smena", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    for (i in 6 downTo 0) {
                        val d = today.minusDays(i.toLong())
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(DAYS[d.dayOfWeek.value - 1], color = if (i == 0) Ember else Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp)); Dot(Store.shiftDone(ctx, d, 1))
                            Spacer(Modifier.height(6.dp)); Dot(Store.shiftDone(ctx, d, 2))
                            Spacer(Modifier.height(8.dp)); Text("${d.dayOfMonth}", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        if (hist.isEmpty()) item {
            Text("Hali mashqlar yoʻq. Bosh sahifada birinchisini boshlang 💪", color = Muted, modifier = Modifier.padding(top = 8.dp))
        }
        items(hist) { e ->
            val p = e.split("|")
            val tag = when (p.getOrNull(3)) { "1" -> "1-smena"; "2" -> "2-smena"; else -> "Bonus" }
            Glass(padding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("💪", fontSize = 26.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${p.getOrNull(2) ?: "-"} ta push-up · ${p.getOrNull(4) ?: "-"} s", fontWeight = FontWeight.Bold)
                        Text("${p.getOrNull(0) ?: ""}, ${p.getOrNull(1) ?: ""}", color = Muted, fontSize = 12.sp)
                    }
                    Text(tag, color = Ember, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun MoreScreen(tick: Int, open: (String) -> Unit, remove: () -> Unit) {
    val ctx = LocalContext.current
    val owner = remember(tick) { Locker.isOwner(ctx) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Title("Koʻproq")
        Glass {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (owner) "🛡️" else "⚠️", fontSize = 32.sp)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(if (owner) "Himoya faol" else "Himoya faol emas", fontWeight = FontWeight.Bold, fontSize = 17.sp,
                        color = if (owner) Good else Ember)
                    Text(if (owner) "Device Owner yoqilgan. Bloklash eng yuqori darajada." else "Device Owner yoqilmagan. Yordam boʻlimidagi buyruqni bajaring.",
                        color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
        }
        MenuItem("📘", "Yordam", "Device Owner sozlash va qoʻllanma") { open("help") }
        MenuItem("ℹ️", "Ilova haqida", "Versiya va dasturchi") { open("about") }
        MenuItem("🔐", "Maxfiylik siyosati", "Maʼlumotlaringiz qanday saqlanadi") { open("privacy") }
        if (owner) MenuItem("🧨", "Himoyani oʻchirish", "$TARGET_REPS ta push-up bilan Device Owner’ni olib tashlash", danger = true, onClick = remove)
    }
}

@Composable
fun TextPage(title: String, body: String, onBack: () -> Unit) {
    BgGlow {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
            TopBack(title, onBack)
            Glass(Modifier.weight(1f)) {
                Text(body, Modifier.verticalScroll(rememberScrollState()), fontSize = 15.sp, lineHeight = 23.sp)
            }
        }
    }
}

@Composable
fun AboutPage(onBack: () -> Unit) {
    BgGlow {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
            TopBack("Ilova haqida", onBack)
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(16.dp))
                Box(Modifier.size(110.dp).clip(CircleShape).background(Fire), contentAlignment = Alignment.Center) { Text("💪", fontSize = 54.sp) }
                Spacer(Modifier.height(16.dp))
                Text("PushUpMaster", fontSize = 28.sp, fontWeight = FontWeight.Black)
                Text("Versiya ${BuildConfig.VERSION_NAME}", color = Muted)
                Spacer(Modifier.height(24.dp))
                Glass {
                    Text("Har kuni ikki marta $TARGET_REPS ta push-up. Bajarmasangiz — telefon kutadi. Intizomni odatga, odatni kuchga aylantiring.",
                        fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(12.dp))
                Glass {
                    Text("Dasturchi", color = Muted, fontSize = 13.sp)
                    Text("Shakhzodjon Khudaybediyev", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
                Spacer(Modifier.height(24.dp))
                Text("© 2026 Shakhzodjon Khudaybediyev", color = Muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun ResultDialog(r: SessionResult, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF151927),
        confirmButton = { TextButton(onClick = onDismiss) { Text("Davom etish", color = Ember, fontWeight = FontWeight.Bold) } },
        title = { Text(if (r.levelUp) "🚀 Yangi daraja!" else "🎉 Barakalla!", fontWeight = FontWeight.Black) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(r.message)
                Text("+${r.xp} XP", color = Ember, fontWeight = FontWeight.Black, fontSize = 30.sp)
                if (r.levelUp) Text("${r.level}-darajaga koʻtarildingiz: ${Game.title(r.level)}", color = Good, fontWeight = FontWeight.Bold)
                r.achs.forEach { Text("${it.emoji}  Yangi yutuq: ${it.title}", fontWeight = FontWeight.SemiBold) }
            }
        }
    )
}
