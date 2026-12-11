package uz.ilhomvich.pushupmaster.core

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.UserManager
import android.telecom.TelecomManager
import androidx.core.app.NotificationCompat
import uz.ilhomvich.pushupmaster.LockActivity
import uz.ilhomvich.pushupmaster.MainActivity
import uz.ilhomvich.pushupmaster.R
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

const val TARGET_REPS = 20
val DEADLINE_1: LocalTime = LocalTime.of(14, 0)
val DEADLINE_2: LocalTime = LocalTime.of(21, 0)
fun deadlineOf(shift: Int): LocalTime = if (shift == 1) DEADLINE_1 else DEADLINE_2
fun hm(t: LocalTime) = "%02d:%02d".format(t.hour, t.minute)

/* ---------------- Storage ---------------- */
object Store {
    private fun p(c: Context) = c.getSharedPreferences("pum", Context.MODE_PRIVATE)
    fun int(c: Context, k: String, d: Int = 0) = p(c).getInt(k, d)
    fun setInt(c: Context, k: String, v: Int) { p(c).edit().putInt(k, v).commit() }
    fun inc(c: Context, k: String, by: Int = 1) = setInt(c, k, int(c, k) + by)
    fun long(c: Context, k: String) = p(c).getLong(k, 0L)
    fun setLong(c: Context, k: String, v: Long) { p(c).edit().putLong(k, v).commit() }
    fun str(c: Context, k: String) = p(c).getString(k, "") ?: ""
    fun setStr(c: Context, k: String, v: String) { p(c).edit().putString(k, v).commit() }
    fun bool(c: Context, k: String) = p(c).getBoolean(k, false)
    fun setBool(c: Context, k: String, v: Boolean) { p(c).edit().putBoolean(k, v).commit() }
    fun strSet(c: Context, k: String): Set<String> = p(c).getStringSet(k, null)?.toSet() ?: emptySet()
    fun setStrSet(c: Context, k: String, v: Set<String>) { p(c).edit().putStringSet(k, HashSet(v)).commit() }

    fun shiftDone(c: Context, d: LocalDate, s: Int) = bool(c, "d_${d}_s$s")
    fun markShift(c: Context, d: LocalDate, s: Int) = setBool(c, "d_${d}_s$s", true)
    fun lockedShift(c: Context) = int(c, "locked")
    fun setLockedShift(c: Context, s: Int) = setInt(c, "locked", s)
    fun initEnforce(c: Context) { if (long(c, "enforce_from") == 0L) setLong(c, "enforce_from", System.currentTimeMillis()) }
    fun history(c: Context): List<String> = str(c, "hist").split(";").filter { it.isNotBlank() }
    fun addHistory(c: Context, e: String) = setStr(c, "hist", (history(c) + e).takeLast(100).joinToString(";"))
}

/* ---------------- Shifts ---------------- */
object Shifts {
    fun active(t: LocalTime) = when {
        t.isBefore(DEADLINE_1) -> 1
        t.isBefore(DEADLINE_2) -> 2
        else -> 0
    }
    private fun ms(dt: LocalDateTime) = dt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Returns the shift (1/2) whose deadline passed today without being done, or 0. */
    fun missed(c: Context, now: LocalDateTime = LocalDateTime.now()): Int {
        val from = Store.long(c, "enforce_from")
        if (from == 0L) return 0
        val d = now.toLocalDate()
        for (s in 1..2) {
            val dl = d.atTime(deadlineOf(s))
            if (!now.isBefore(dl) && ms(dl) > from && !Store.shiftDone(c, d, s)) return s
        }
        return 0
    }
}

object Guard {
    /** Applies the lock if needed. Returns true when the device must stay locked. */
    fun check(c: Context): Boolean {
        var s = Store.lockedShift(c)
        if (s == 0) s = Shifts.missed(c)
        if (s == 0) return false
        Locker.engage(c, s)
        return true
    }
}

/* ---------------- Gamification ---------------- */
data class Stats(
    val reps: Int, val sessions: Int, val bestStreak: Int, val fullDays: Int,
    val early: Boolean, val night: Boolean, val rescues: Int, val fastest: Int,
    val level: Int, val maxDay: Int
)
data class Ach(val id: String, val emoji: String, val title: String, val desc: String, val cond: (Stats) -> Boolean)
data class SessionResult(val xp: Int, val level: Int, val levelUp: Boolean, val achs: List<Ach>, val message: String)

val ACHS = listOf(
    Ach("first", "🎯", "Birinchi qadam", "Birinchi mashqni yakunlang") { it.sessions >= 1 },
    Ach("r100", "💯", "Yuzlik", "Jami 100 ta push-up") { it.reps >= 100 },
    Ach("r500", "🏋️", "Besh yuzlik", "Jami 500 ta push-up") { it.reps >= 500 },
    Ach("r1000", "🦾", "Ming bosh", "Jami 1000 ta push-up") { it.reps >= 1000 },
    Ach("r5000", "🗿", "Temir qoʻllar", "Jami 5000 ta push-up") { it.reps >= 5000 },
    Ach("full", "⚖️", "Ikki smena", "Bir kunda ikkala smenani bajaring") { it.fullDays >= 1 },
    Ach("s3", "🔥", "Uchqun", "3 kunlik zanjir") { it.bestStreak >= 3 },
    Ach("s7", "⚔️", "Haftalik jangchi", "7 kunlik zanjir") { it.bestStreak >= 7 },
    Ach("s30", "👑", "Oy qahramoni", "30 kunlik zanjir") { it.bestStreak >= 30 },
    Ach("early", "🌅", "Erta qush", "Soat 08:00 dan oldin mashq qiling") { it.early },
    Ach("night", "🌙", "Tungi boʻri", "21:00 dan keyin qoʻshimcha mashq") { it.night },
    Ach("rescue", "🔓", "Qaytish", "Bloklangan telefonni mashq bilan oching") { it.rescues >= 1 },
    Ach("triple", "🚀", "Uch karra", "Bir kunda 3 ta mashq") { it.maxDay >= 3 },
    Ach("speed", "⚡", "Chaqmoq", "20 ta push-up 30 soniyadan tez") { it.fastest in 1..30 },
    Ach("s50", "🏅", "Ellik sessiya", "50 ta mashqni yakunlang") { it.sessions >= 50 },
    Ach("l5", "⭐", "5-daraja", "5-darajaga yeting") { it.level >= 5 },
    Ach("l10", "🏆", "PushUp Master", "10-darajaga yeting") { it.level >= 10 },
)

object Game {
    private val TITLES = listOf(
        "Yangi boshlovchi", "Harakatchan", "Qat’iyatli", "Kuchli", "Temir iroda",
        "Jangchi", "Chempion", "Afsona", "Titan", "PushUp Master"
    )
    fun title(l: Int) = TITLES[(l - 1).coerceIn(0, TITLES.lastIndex)]

    /** (level, xp inside level, xp needed for next level) */
    fun levelInfo(xp: Int): Triple<Int, Int, Int> {
        var l = 1; var need = 100; var rem = xp
        while (rem >= need) { rem -= need; l++; need = 100 + (l - 1) * 50 }
        return Triple(l, rem, need)
    }

    fun streak(c: Context): Int {
        val last = Store.str(c, "last_full"); val t = LocalDate.now()
        return if (last == t.toString() || last == t.minusDays(1).toString()) Store.int(c, "streak") else 0
    }

    fun stats(c: Context) = Stats(
        reps = Store.int(c, "reps"), sessions = Store.int(c, "sessions"),
        bestStreak = Store.int(c, "best"), fullDays = Store.int(c, "full_days"),
        early = Store.bool(c, "early"), night = Store.bool(c, "night"),
        rescues = Store.int(c, "rescues"), fastest = Store.int(c, "fastest"),
        level = levelInfo(Store.int(c, "xp")).first, maxDay = Store.int(c, "max_day")
    )

    fun complete(c: Context, reps: Int, secs: Int): SessionResult {
        val now = LocalDateTime.now(); val d = now.toLocalDate(); val t = now.toLocalTime()
        val oldXp = Store.int(c, "xp"); val oldLvl = levelInfo(oldXp).first
        var gain = reps * 2 + 30
        var tag = 0
        val locked = Store.lockedShift(c)
        val msg = if (locked != 0) {
            Store.markShift(c, d, locked); Store.inc(c, "rescues"); tag = locked
            "$locked-smena tiklandi. Keyingi safar vaqtida bajaring — bonus XP shunda beriladi."
        } else {
            val s = Shifts.active(t)
            if (s != 0 && !Store.shiftDone(c, d, s)) {
                Store.markShift(c, d, s); gain += 20; tag = s
                "$s-smena oʻz vaqtida bajarildi! +20 bonus XP"
            } else "Qoʻshimcha mashq — siz zoʻrsiz! 💪"
        }
        if (Store.shiftDone(c, d, 1) && Store.shiftDone(c, d, 2) && Store.str(c, "last_full") != d.toString()) {
            val st = if (Store.str(c, "last_full") == d.minusDays(1).toString()) Store.int(c, "streak") + 1 else 1
            Store.setInt(c, "streak", st)
            Store.setInt(c, "best", maxOf(st, Store.int(c, "best")))
            Store.setStr(c, "last_full", d.toString())
            Store.inc(c, "full_days")
            gain += 50 + minOf(st * 5, 100)
        }
        Store.inc(c, "reps", reps); Store.inc(c, "sessions")
        Store.inc(c, "d_${d}_n")
        Store.setInt(c, "max_day", maxOf(Store.int(c, "max_day"), Store.int(c, "d_${d}_n")))
        if (t.hour < 8) Store.setBool(c, "early", true)
        if (!t.isBefore(DEADLINE_2) && locked == 0) Store.setBool(c, "night", true)
        if (secs > 0) { val f = Store.int(c, "fastest"); if (f == 0 || secs < f) Store.setInt(c, "fastest", secs) }
        Store.addHistory(c, "$d|${hm(t)}|$reps|$tag|$secs")
        Store.setInt(c, "xp", oldXp + gain)

        val have = Store.strSet(c, "ach").toMutableSet()
        val fresh = mutableListOf<Ach>()
        repeat(2) { // second pass catches level achievements unlocked by bonus XP
            val st = stats(c)
            ACHS.filter { it.id !in have && it.cond(st) }.forEach { have += it.id; fresh += it; Store.inc(c, "xp", 25) }
        }
        Store.setStrSet(c, "ach", have)
        val newLvl = levelInfo(Store.int(c, "xp")).first
        return SessionResult(Store.int(c, "xp") - oldXp, newLvl, newLvl > oldLvl, fresh, msg)
    }
}

/* ---------------- Device Owner lock ---------------- */
object Locker {
    fun admin(c: Context) = ComponentName(c, AdminReceiver::class.java)
    private fun dpm(c: Context) = c.getSystemService(DevicePolicyManager::class.java)
    fun isOwner(c: Context) = runCatching { dpm(c).isDeviceOwnerApp(c.packageName) }.getOrDefault(false)
    private fun homeAlias(c: Context) = ComponentName(c.packageName, "uz.ilhomvich.pushupmaster.LockHome")
    private fun dialer(c: Context) = runCatching { c.getSystemService(TelecomManager::class.java)?.defaultDialerPackage }.getOrNull()

    private fun exempt(c: Context) = setOfNotNull(
        c.packageName, dialer(c), "android", "com.android.systemui", "com.android.phone",
        "com.android.server.telecom", "com.android.emergency", "com.samsung.android.emergency"
    )

    private fun targets(c: Context): List<String> {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val ex = exempt(c)
        return c.packageManager.queryIntentActivities(i, PackageManager.MATCH_ALL)
            .map { it.activityInfo.packageName }.distinct().filterNot { it in ex }
    }

    /** Permanent hardening, applied once Device Owner is active. */
    fun harden(c: Context) {
        if (!isOwner(c)) return
        val d = dpm(c); val a = admin(c)
        runCatching { d.setUninstallBlocked(a, c.packageName, true) }
        runCatching { d.addUserRestriction(a, UserManager.DISALLOW_SAFE_BOOT) }
        runCatching { d.addUserRestriction(a, UserManager.DISALLOW_CONFIG_DATE_TIME) }
        if (Build.VERSION.SDK_INT >= 30) {
            runCatching { d.setAutoTimeEnabled(a, true) }
            runCatching { d.setAutoTimeZoneEnabled(a, true) }
        }
        if (Build.VERSION.SDK_INT >= 33) runCatching {
            d.setPermissionGrantState(a, c.packageName, Manifest.permission.POST_NOTIFICATIONS,
                DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED)
        }
    }

    fun engage(c: Context, shift: Int) {
        Store.setLockedShift(c, shift)
        if (!isOwner(c)) return
        val d = dpm(c); val a = admin(c)
        runCatching {
            c.packageManager.setComponentEnabledSetting(homeAlias(c),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            val f = IntentFilter(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME); addCategory(Intent.CATEGORY_DEFAULT)
            }
            d.addPersistentPreferredActivity(a, f, homeAlias(c))
        }
        runCatching {
            val t = targets(c)
            val failed = d.setPackagesSuspended(a, t.toTypedArray(), true).toSet()
            Store.setStrSet(c, "suspended", Store.strSet(c, "suspended") + (t.toSet() - failed))
        }
        runCatching { d.setLockTaskPackages(a, listOfNotNull(c.packageName, dialer(c)).toTypedArray()) }
        runCatching {
            d.setLockTaskFeatures(a, DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS or
                DevicePolicyManager.LOCK_TASK_FEATURE_SYSTEM_INFO)
        }
        runCatching { d.setStatusBarDisabled(a, true) }
    }

    fun show(c: Context) {
        c.startActivity(Intent(c, LockActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
    }

    fun release(c: Context) {
        Store.setLockedShift(c, 0)
        if (!isOwner(c)) return
        val d = dpm(c); val a = admin(c)
        runCatching {
            val all = Store.strSet(c, "suspended") + targets(c)
            d.setPackagesSuspended(a, all.toTypedArray(), false)
            Store.setStrSet(c, "suspended", emptySet())
        }
        runCatching { d.clearPackagePersistentPreferredActivities(a, c.packageName) }
        runCatching {
            c.packageManager.setComponentEnabledSetting(homeAlias(c),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
        runCatching { d.setStatusBarDisabled(a, false) }
        runCatching { d.setLockTaskPackages(a, arrayOf(c.packageName)) }
    }

    @Suppress("DEPRECATION")
    fun removeOwner(c: Context) {
        if (!isOwner(c)) return
        release(c)
        val d = dpm(c); val a = admin(c)
        runCatching { d.setUninstallBlocked(a, c.packageName, false) }
        runCatching { d.clearUserRestriction(a, UserManager.DISALLOW_SAFE_BOOT) }
        runCatching { d.clearUserRestriction(a, UserManager.DISALLOW_CONFIG_DATE_TIME) }
        runCatching { d.setLockTaskPackages(a, arrayOf()) }
        runCatching { d.clearDeviceOwnerApp(c.packageName) }
    }
}

/* ---------------- Alarms & receivers ---------------- */
data class Slot(val code: Int, val time: LocalTime, val shift: Int, val check: Boolean)

object Schedule {
    val SLOTS = listOf(
        Slot(1, LocalTime.of(13, 0), 1, false), Slot(2, DEADLINE_1, 1, true),
        Slot(3, LocalTime.of(20, 0), 2, false), Slot(4, DEADLINE_2, 2, true),
    )
    fun scheduleAll(c: Context) = SLOTS.forEach { schedule(c, it) }

    fun schedule(c: Context, s: Slot) {
        val am = c.getSystemService(AlarmManager::class.java)
        var at = LocalDate.now().atTime(s.time)
        if (!at.isAfter(LocalDateTime.now())) at = at.plusDays(1)
        val ms = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val pi = PendingIntent.getBroadcast(c, s.code,
            Intent(c, AlarmReceiver::class.java).putExtra("slot", s.code),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        try {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        }
    }
}

object Notify {
    fun remind(c: Context, shift: Int) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("remind", "Smena eslatmalari", NotificationManager.IMPORTANCE_HIGH))
        val pi = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(c, "remind")
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("⏰ 1 soat qoldi!")
            .setContentText("$shift-smena: ${hm(deadlineOf(shift))} gacha $TARGET_REPS ta push-up qiling, aks holda telefon bloklanadi.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("$shift-smena: ${hm(deadlineOf(shift))} gacha $TARGET_REPS ta push-up qiling, aks holda telefon bloklanadi."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pi).setAutoCancel(true).build()
        runCatching { nm.notify(100 + shift, n) }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val slot = Schedule.SLOTS.firstOrNull { it.code == i.getIntExtra("slot", 0) }
        if (slot != null) Schedule.schedule(c, slot)
        if (slot != null && !slot.check) {
            if (Store.long(c, "enforce_from") != 0L && !Store.shiftDone(c, LocalDate.now(), slot.shift)) Notify.remind(c, slot.shift)
        } else if (Guard.check(c)) Locker.show(c)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Schedule.scheduleAll(c)
        Locker.harden(c)
        if (Guard.check(c)) Locker.show(c)
    }
}

class AdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(c: Context, i: Intent) {
        Store.initEnforce(c)
        Locker.harden(c)
    }
}
