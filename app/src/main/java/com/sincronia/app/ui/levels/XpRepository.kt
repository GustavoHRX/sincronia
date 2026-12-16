package com.sincronia.app.ui.levels

import com.sincronia.app.core.database.CompletedTaskXp
import com.sincronia.app.core.database.DailySpinDao
import com.sincronia.app.core.database.DailySpinEntity
import com.sincronia.app.core.database.GoalDao
import com.sincronia.app.core.database.HabitDao
import com.sincronia.app.core.database.XpDao
import com.sincronia.app.core.database.XpLedgerEntity
import com.sincronia.app.data.ActiveAccount
import com.sincronia.app.data.demo.DemoPreferences
import com.sincronia.app.data.settings.SettingsRepository
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Sprint 8: XP of one day, for the history (banked or still provisional). */
data class XpDay(val date: LocalDate, val amount: Int, val provisional: Boolean, val sources: Map<XpSource, Int>)

/** Sprint 8: everything the level screens show. */
data class LevelState(
    val status: LevelCurve.Status = LevelCurve.status(0, 0),
    /** XP of today and yesterday, still open (it can go back if a habit is unmarked). */
    val provisional: Int = 0,
    val skin: AppSkin = AppSkin.DEFAULT,
    val start: LocalDate? = null,
    val history: List<XpDay> = emptyList(),
    val seenLevel: Int = 0,
    val seenPrestiges: Int = 0,
    val celebrationSound: Boolean = true,
    /** Sprint 12: multiplier of today's XP in hundredths (prize of the roulette + semester bonus). */
    val todayMultiplier: Int = 100,
    /** Sprint 12: semester bonus in hundredths, after today's choice. */
    val semesterBonus: Int = 0,
) {
    val level: Int get() = status.level
    val prestiges: Int get() = status.prestiges
    /** Theme of the last prestige (the category takes the theme's name); Padrão before the first one. */
    val category: AppSkin get() = AppSkin.forPrestiges(prestiges)
    /** Theme the next prestige opens; null after the last one. */
    val nextSkin: AppSkin? get() = AppSkin.forPrestiges(prestiges + 1).takeIf { prestiges < LevelCurve.MAX_PRESTIGES }
}

/**
 * Sprint 8: the XP of this phone. Locked days (two days ago and before) go into `xp_ledger` once; today and
 * yesterday are computed on the fly. The level is never stored: it comes from the sum plus the prestiges.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class XpRepository @Inject constructor(
    private val xp: XpDao,
    private val habits: HabitDao,
    private val goals: GoalDao,
    private val settings: SettingsRepository,
    private val demo: DemoPreferences,
    private val account: ActiveAccount,
    private val spins: DailySpinDao,
) {
    private val lock = Mutex()

    /**
     * Sets the start of the XP the first time (answer 10: older days are legacy) and writes the days that
     * locked since the last time. In the demo, the made-up history counts, so the levels can be shown.
     */
    suspend fun bank(today: LocalDate = LocalDate.now()) = lock.withLock {
        val owner = account.current() ?: return@withLock
        var prefs = settings.levelPrefs(owner).first()
        if (prefs.xpStart == null) {
            val demoOn = demo.enabled.first()
            val start = if (demoOn) habits.habits().minOfOrNull { it.createdOn } ?: today else today
            settings.setXpStart(owner, start)
            prefs = settings.levelPrefs(owner).first()
        }
        val start = prefs.xpStart ?: return@withLock
        val lastLocked = today.minusDays(2)
        bankTasks(owner, start, lastLocked)
        var day = maxOf(start, prefs.bankedUntil?.plusDays(1) ?: start)
        if (day.isAfter(lastLocked)) return@withLock
        val allHabits = habits.habits()
        val checks = habits.observeChecks(start, lastLocked).first()
        val goalList = goals.observeGoals().first()
        val links = goals.observeLinks().first()
        val paid = xp.bySource(owner, XpSource.GOAL_MONTHLY.name).mapTo(HashSet()) { it.refId to YearMonth.from(it.date) }
        // Sprint 12: the tasks of each day (already banked above) count for the roulette's multiplier.
        val taskXp = xp.bySource(owner, XpSource.TASK.name).groupBy { it.date }.mapValues { e -> e.value.sumOf { it.amount } }
        val choices = spins.all(owner).map(::daySpin)
        val out = mutableListOf<XpLedgerEntity>()
        while (!day.isAfter(lastLocked)) {
            val entries = XpRules.dayEntries(day, start, allHabits, checks, goalList, links, paid)
            entries.forEach {
                out += XpLedgerEntity(ownerId = owner, date = it.date, source = it.source.name, refId = it.refId, amount = it.amount)
                if (it.source == XpSource.GOAL_MONTHLY) paid += it.refId to YearMonth.from(it.date)
            }
            rouletteEntry(day, entries.sumOf { it.amount } + (taskXp[day] ?: 0), choices)?.let {
                out += XpLedgerEntity(ownerId = owner, date = it.date, source = it.source.name, refId = it.refId, amount = it.amount)
            }
            day = day.plusDays(1)
        }
        xp.insertAll(out)
        settings.setBankedUntil(owner, lastLocked)
    }

    /**
     * Sprint 8 (part 3): tasks completed on locked days go into the ledger, whatever day the sync brought them
     * (a task done on the computer days ago still pays once). Each task pays once ever.
     */
    private suspend fun bankTasks(owner: String, start: LocalDate, lastLocked: LocalDate) {
        val done = xp.observeCompletedTasks(account.all()).first().map(::taskDone)
        val paid = xp.bySource(owner, XpSource.TASK.name).mapTo(HashSet()) { it.refId }
        val entries = XpRules.taskEntries(done, start, start, lastLocked, paid)
        if (entries.isEmpty()) return
        xp.insertAll(entries.map { XpLedgerEntity(ownerId = owner, date = it.date, source = it.source.name, refId = it.refId, amount = it.amount) })
    }

    /** Sprint 8 (part 3): emits whenever the completed tasks change (a sync, a tick), so they get banked. */
    fun completedTasksChanged(): Flow<Unit> =
        account.ids.flatMapLatest { xp.observeCompletedTasks(it) }.distinctUntilChanged().map { }

    /** Sprint 8 (part 3): what each task is worth (task localId to 5 or 10), for the badge on its card. */
    fun taskValues(): Flow<Map<String, Int>> = xp.observeTaskValues().map { rows -> rows.associate { it.taskLocalId to it.value } }

    /** Sprint 12: the roulette's share of a day that earned [base] XP; null at 1x or when nothing was earned. */
    private fun rouletteEntry(day: LocalDate, base: Int, choices: List<DaySpin>): XpEntry? =
        SpinRules.bonusXp(base, SpinRules.multiplier(day, choices)).takeIf { it != 0 }?.let { XpEntry(day, XpSource.ROULETTE, 0, it) }

    private fun daySpin(row: DailySpinEntity) = DaySpin(row.date, SpinChoice.valueOf(row.choice),
        row.prize?.let { p -> SpinPrize.entries.firstOrNull { it.hundredths == p } })

    private fun taskDone(row: CompletedTaskXp) =
        TaskDone(row.refId, row.value, row.completedAt.atZone(ZoneId.systemDefault()).toLocalDate())

    /** Level state of the account on screen; another account on the phone has its own levels. */
    fun state(today: LocalDate = LocalDate.now()): Flow<LevelState> =
        account.id.flatMapLatest { owner -> state(owner, today) }

    private fun state(owner: String, today: LocalDate): Flow<LevelState> {
        val prefs = settings.levelPrefs(owner)
        val start = prefs.map { it.xpStart }.distinctUntilChanged()
        val tasks = combine(account.ids.flatMapLatest { xp.observeCompletedTasks(it) }, xp.observeRefIds(owner, XpSource.TASK.name)) { t, paid ->
            t.map(::taskDone) to paid.toSet()
        }
        val open = start.flatMapLatest { s ->
            if (s == null) flowOf(emptyList()) else combine(
                habits.observeHabits(), habits.observeChecks(s, today), goals.observeGoals(), goals.observeLinks(), tasks,
            ) { h, c, g, l, (done, paid) ->
                val taskXp = XpRules.taskEntries(done, s, today.minusDays(1), today, paid)
                listOf(today.minusDays(1), today).filter { !it.isBefore(s) }.map { day ->
                    day to XpRules.dayEntries(day, s, h, c, g, l) + taskXp.filter { it.date == day }
                }
            }
        }
        val since = today.minusDays(30)
        val choices = spins.observe(owner).map { rows -> rows.map(::daySpin) }
        return combine(prefs, xp.observeTotal(owner), xp.observeSince(owner, since), open, choices) { p, banked, ledger, provisionalDays, chosen ->
            val notBanked = provisionalDays.filter { (day, _) -> p.bankedUntil == null || day.isAfter(p.bankedUntil) }
                .map { (day, entries) -> day to entries + listOfNotNull(rouletteEntry(day, entries.sumOf { it.amount }, chosen)) }
            val provisional = notBanked.sumOf { (_, entries) -> entries.sumOf { it.amount } }
            val history = notBanked.filter { it.second.isNotEmpty() }.map { (day, entries) ->
                XpDay(day, entries.sumOf { it.amount }, true, entries.groupBy { it.source }.mapValues { e -> e.value.sumOf { it.amount } })
            }.sortedByDescending { it.date } + ledger.groupBy { it.date }.map { (day, rows) ->
                XpDay(day, rows.sumOf { it.amount }, false,
                    rows.groupBy { XpSource.valueOf(it.source) }.mapValues { e -> e.value.sumOf { it.amount } })
            }.sortedByDescending { it.date }
            LevelState(
                status = LevelCurve.status(banked + provisional, p.prestiges),
                provisional = provisional,
                skin = AppSkin.chosen(p.skin, p.prestiges),
                start = p.xpStart,
                history = history,
                seenLevel = p.seenLevel,
                seenPrestiges = p.seenPrestiges,
                celebrationSound = p.celebrationSound,
                todayMultiplier = SpinRules.multiplier(today, chosen),
                semesterBonus = SpinRules.semesterBonus(today, chosen),
            )
        }
    }

    /** The "Prestigiar" button: only at 10, 20… 100; it opens the next theme and the next 10 levels. */
    suspend fun prestige(): Boolean = lock.withLock {
        val current = state().first()
        val owner = account.current() ?: return@withLock false
        if (!current.status.canPrestige) return@withLock false
        settings.setPrestiges(owner, current.prestiges + 1)
        true
    }

    suspend fun useSkin(skin: AppSkin) {
        val owner = account.current() ?: return
        val prestiges = settings.levelPrefs(owner).first().prestiges
        if (skin.isUnlocked(prestiges) && skin.available) settings.setSkin(skin.name)
    }

    suspend fun markSeen(level: Int, prestiges: Int) {
        val owner = account.current() ?: return
        settings.setSeen(owner, level, prestiges)
    }
    suspend fun setCelebrationSound(on: Boolean) = settings.setCelebrationSound(on)
}
