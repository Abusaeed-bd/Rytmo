package com.abusaeed.rytmo.ui

import com.abusaeed.rytmo.data.FoodPhoto
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import com.abusaeed.rytmo.data.TripEntity
import android.app.Application
import android.app.backup.BackupManager
import androidx.compose.ui.graphics.asImageBitmap
import com.abusaeed.rytmo.data.ProfilePhoto
import android.net.Uri
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.abusaeed.rytmo.background.TripRecorder
import com.abusaeed.rytmo.data.TripStore
import com.abusaeed.rytmo.background.Background
import com.abusaeed.rytmo.background.SummaryWidget
import com.abusaeed.rytmo.data.Accent
import com.abusaeed.rytmo.data.BackupFile
import com.abusaeed.rytmo.data.FeedbackEntity
import com.abusaeed.rytmo.data.HealthSource
import com.abusaeed.rytmo.data.JournalEntity
import com.abusaeed.rytmo.data.LogEntity
import com.abusaeed.rytmo.data.Repository
import com.abusaeed.rytmo.data.RytmoDatabase
import com.abusaeed.rytmo.data.Settings
import com.abusaeed.rytmo.data.ThemeChoice
import com.abusaeed.rytmo.domain.AdviceKind
import com.abusaeed.rytmo.domain.Biokoop
import com.abusaeed.rytmo.domain.Feel
import com.abusaeed.rytmo.domain.RawCodec
import com.abusaeed.rytmo.domain.Sample
import com.abusaeed.rytmo.domain.Sex
import com.abusaeed.rytmo.domain.Verify
import com.abusaeed.rytmo.domain.DayData
import com.abusaeed.rytmo.domain.DayRaw
import com.abusaeed.rytmo.domain.DaySummary
import com.abusaeed.rytmo.domain.DistanceUnit
import com.abusaeed.rytmo.domain.EnergyUnit
import com.abusaeed.rytmo.domain.Experiment
import com.abusaeed.rytmo.domain.HeightUnit
import com.abusaeed.rytmo.domain.WeightUnit
import com.abusaeed.rytmo.domain.Habits
import com.abusaeed.rytmo.domain.Rating
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Phase { LOADING, UNAVAILABLE, NEEDS_PERMISSION, READY }

data class Profile(
    val name: String,
    val birthDate: LocalDate?,
    val age: Int,
    val heightCm: Float,
    val stepGoal: Int,
    val sleepNeedMin: Int,
    val wakeAt: Int,
    val trackCycle: Boolean,
    val googleName: String,
    val googleEmail: String,
    /** 0 means no goal. */
    val goalKg: Float = 0f,
    val sex: Sex? = null,
)

/** How things are shown. */
data class Prefs(
    val heightUnit: HeightUnit = HeightUnit.FEET,
    val weightUnit: WeightUnit = WeightUnit.KG,
    val distanceUnit: DistanceUnit = DistanceUnit.KM,
    val energyUnit: EnergyUnit = EnergyUnit.KCAL,
    val theme: ThemeChoice = ThemeChoice.DARK,
    val accent: Accent = Accent.GREEN,
    val weekStart: DayOfWeek = DayOfWeek.SATURDAY,
)

data class HomeState(
    val phase: Phase = Phase.LOADING,
    val days: List<DaySummary> = emptyList(),
    val today: DayData? = null,
    /** Saved readings of yesterday and today, for last night's charts. */
    val recent: DayRaw = DayRaw(),
    val syncedAt: Instant? = null,
    val syncing: Boolean = false,
    val partialPermission: Boolean = false,
    val failed: Boolean = false,
)

data class Notes(
    val journal: Map<LocalDate, Set<String>> = emptyMap(),
    val logs: List<LogEntity> = emptyList(),
    val ratings: Map<AdviceKind, Rating> = emptyMap(),
    /** What was said about today's advice. */
    val ratedToday: Map<AdviceKind, Boolean> = emptyMap(),
)

data class Privacy(
    val cloudBackup: Boolean,
    val lastBackup: Long,
    val askAboutBackup: Boolean,
    val appLock: Boolean,
    val hideScreen: Boolean,
    /** Android refused the automatic backup for being too large. */
    val backupTooBig: Boolean = false,
)

enum class FileResult { SAVED, RESTORED, FAILED }

data class CheckState(
    val date: LocalDate = LocalDate.now(),
    val data: DayData? = null,
    val loading: Boolean = false,
    val failed: Boolean = false,
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val health = HealthSource(application)
    private val settings = Settings(application)
    private val database = RytmoDatabase.get(application)
    private val repository = Repository(health, database.days(), settings)
    private val mutable = MutableStateFlow(HomeState())
    private var job: Job? = null

    private val mutableCheck = MutableStateFlow(CheckState())
    private var checkJob: Job? = null

    val band = BandController(application, viewModelScope) { readings ->
        repository.saveBand(readings)
        // A sync that is already running may have missed them, so it is done once more.
        job?.join()
        refresh()
    }

    val weather = WeatherController(application, viewModelScope)

    val coach = CoachController(application, viewModelScope)

    val trips = database.trips().watch().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun renameTrip(id: Long, kind: String) {
        viewModelScope.launch { database.trips().rename(id, kind) }
    }

    fun deleteTrip(trip: TripEntity) {
        viewModelScope.launch {
            database.trips().remove(trip.id)
            withContext(Dispatchers.IO) { TripStore.remove(getApplication(), trip.startTime) }
        }
    }

    suspend fun tripPath(startTime: Long) = withContext(Dispatchers.IO) { TripStore.route(getApplication(), startTime) }

    /** The average of the heart rate readings saved from that stretch of time, if any. */
    suspend fun heartDuring(from: Long, to: Long): Int? = repository.heartBetween(Instant.ofEpochMilli(from), Instant.ofEpochMilli(to))

    override fun onCleared() {
        band.close()
        coach.leave()
    }

    private val mutableExperiment = MutableStateFlow(settings.experiment)
    val experiment = mutableExperiment.asStateFlow()

    fun setExperiment(plan: Experiment?) {
        settings.experiment = plan
        mutableExperiment.value = plan
    }

    suspend fun stressSince(first: LocalDate) = repository.savedStress(first)

    private val mutableProfile = MutableStateFlow(readProfile())

    private val mutableNotes = MutableStateFlow(Notes())
    val notes = mutableNotes.asStateFlow()

    val state = mutable.asStateFlow()
    val check = mutableCheck.asStateFlow()
    val profile = mutableProfile.asStateFlow()

    private fun readProfile() = Profile(
        settings.name, settings.birthDate, settings.age, settings.heightCm, settings.stepGoal,
        settings.sleepNeedMin, settings.wakeAt, settings.trackCycle, settings.googleName, settings.googleEmail,
        settings.goalKg, settings.sex,
    )

    fun saveProfile(profile: Profile) {
        val ageBefore = settings.age
        settings.name = profile.name
        settings.birthDate = profile.birthDate
        settings.heightCm = profile.heightCm
        settings.stepGoal = profile.stepGoal
        settings.sleepNeedMin = profile.sleepNeedMin
        settings.wakeAt = profile.wakeAt
        settings.trackCycle = profile.trackCycle
        settings.goalKg = profile.goalKg
        settings.sex = profile.sex
        mutableProfile.value = readProfile()
        // Load depends on the age, so earlier days are worked out again.
        if (settings.age != ageBefore) refresh()
    }

    private fun readPrefs() = Prefs(
        settings.heightUnit, settings.weightUnit, settings.distanceUnit,
        settings.energyUnit, settings.theme, settings.accent, settings.weekStart,
    )

    private val mutablePrefs = MutableStateFlow(readPrefs())
    val prefs = mutablePrefs.asStateFlow()

    fun savePrefs(prefs: Prefs) {
        settings.heightUnit = prefs.heightUnit
        settings.weightUnit = prefs.weightUnit
        settings.distanceUnit = prefs.distanceUnit
        settings.energyUnit = prefs.energyUnit
        settings.theme = prefs.theme
        val recoloured = settings.accent != prefs.accent
        settings.accent = prefs.accent
        if (recoloured) viewModelScope.launch { SummaryWidget.refresh(getApplication()) }
        settings.weekStart = prefs.weekStart
        mutablePrefs.value = prefs
    }

    private val mutablePhoto = MutableStateFlow(ProfilePhoto.load(getApplication<Application>())?.asImageBitmap())
    val photo = mutablePhoto.asStateFlow()

    private val mutablePhotoFailed = MutableStateFlow(false)
    val photoFailed = mutablePhotoFailed.asStateFlow()

    fun setPhoto(uri: Uri) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching { ProfilePhoto.save(getApplication<Application>(), uri) }.getOrNull()
            }
            mutablePhotoFailed.value = saved == null
            if (saved != null) mutablePhoto.value = saved.asImageBitmap()
        }
    }

    fun removePhoto() {
        ProfilePhoto.delete(getApplication<Application>())
        mutablePhoto.value = null
        mutablePhotoFailed.value = false
    }

    fun signedIn(name: String, email: String) {
        settings.googleName = name
        settings.googleEmail = email
        if (settings.name.isEmpty()) settings.name = name
        mutableProfile.value = readProfile()
    }

    fun signOut() {
        settings.googleName = ""
        settings.googleEmail = ""
        mutableProfile.value = readProfile()
        viewModelScope.launch { googleSignOut(getApplication()) }
    }

    fun loadCheck(date: LocalDate) {
        checkJob?.cancel()
        mutableCheck.value = CheckState(date = date, loading = true)
        checkJob = viewModelScope.launch {
            try {
                val data = health.day(health.granted(), date, ZoneId.systemDefault())
                mutableCheck.value = CheckState(date = date, data = data)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Rytmo", "Data check failed: ${e.javaClass.simpleName}")
                mutableCheck.value = CheckState(date = date, failed = true)
            }
        }
    }

    val requestedPermissions = health.requestedPermissions

    init {
        viewModelScope.launch { loadNotes() }
    }

    private suspend fun loadNotes() {
        val dao = database.notes()
        val feedback = dao.feedback().mapNotNull { row ->
            AdviceKind.entries.firstOrNull { it.name == row.advice }?.let { it to row }
        }
        val today = LocalDate.now().toString()
        mutableNotes.value = Notes(
            journal = dao.journal().groupBy({ LocalDate.parse(it.date) }, { it.tag }).mapValues { it.value.toSet() },
            logs = dao.logs(),
            ratings = feedback.groupBy({ it.first }, { it.second.helpful })
                .mapValues { (_, list) -> Rating(list.count { it }, list.count { !it }) },
            ratedToday = feedback.filter { it.second.date == today }.associate { it.first to it.second.helpful },
        )
    }

    fun rate(kind: AdviceKind, helpful: Boolean) {
        viewModelScope.launch {
            database.notes().rate(FeedbackEntity(LocalDate.now().toString(), kind.name, helpful))
            loadNotes()
        }
    }

    private val mutablePrivacy = MutableStateFlow(readPrivacy())
    val privacy = mutablePrivacy.asStateFlow()
    private val mutableFile = MutableStateFlow<FileResult?>(null)
    val fileResult = mutableFile.asStateFlow()

    private fun readPrivacy(): Privacy {
        val twoWeeks = 14L * 24 * 60 * 60 * 1000
        return Privacy(
            settings.cloudBackup,
            settings.lastBackup,
            !settings.cloudBackup && System.currentTimeMillis() - settings.backupAskedAt > twoWeeks,
            settings.appLock,
            settings.hideScreen,
            settings.cloudBackup && settings.backupOverQuota,
        )
    }

    fun reloadPrivacy() {
        mutablePrivacy.value = readPrivacy()
    }

    fun setCloudBackup(on: Boolean) {
        settings.cloudBackup = on
        // Tells Android there is something to back up.
        if (on) BackupManager(getApplication<Application>()).dataChanged()
        reloadPrivacy()
    }

    fun notNowBackup() {
        settings.backupAskedAt = System.currentTimeMillis()
        reloadPrivacy()
    }

    fun setAppLock(on: Boolean) {
        settings.appLock = on
        reloadPrivacy()
        viewModelScope.launch { SummaryWidget.refresh(getApplication()) }
    }

    fun setHideScreen(on: Boolean) {
        settings.hideScreen = on
        reloadPrivacy()
    }

    fun exportTo(uri: Uri) {
        viewModelScope.launch {
            mutableFile.value = file {
                withContext(Dispatchers.IO) {
                    val stream = getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
                    requireNotNull(stream).use { BackupFile.write(it, database, settings) }
                }
                FileResult.SAVED
            }
        }
    }

    fun importFrom(uri: Uri) {
        viewModelScope.launch {
            mutableFile.value = file {
                withContext(Dispatchers.IO) {
                    val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                    requireNotNull(stream).use { BackupFile.read(it, database, settings) }
                }
                FileResult.RESTORED
            }
            mutableProfile.value = readProfile()
            mutablePrefs.value = readPrefs()
            loadNotes()
            mutable.update { it.copy(days = repository.stored(), recent = recentReadings()) }
        }
    }

    private suspend fun file(work: suspend () -> FileResult): FileResult = try {
        work()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("Rytmo", "Backup file failed: ${e.javaClass.simpleName}")
        FileResult.FAILED
    }

    /** Removes Rytmo's own copy. Health Connect and Kstyle keep theirs. */
    fun deleteEverything() {
        viewModelScope.launch {
            band.close()
            coach.delete()
            job?.cancelAndJoin()
            TripRecorder.unregister(getApplication())
            TripRecorder.discard(getApplication())
            withContext(Dispatchers.IO) {
                database.clearAllTables()
                TripStore.deleteAll(getApplication())
                FoodPhoto.saveKey(getApplication(), "")
            }
            if (settings.googleEmail.isNotEmpty()) googleSignOut(getApplication())
            weather.turnOff()
            settings.clear()
            mutableExperiment.value = null
            Background.schedule(getApplication())
            SummaryWidget.refresh(getApplication())
            removePhoto()
            mutablePrefs.value = readPrefs()
            mutable.value = HomeState(phase = Phase.NEEDS_PERMISSION)
            mutableProfile.value = readProfile()
            mutableFile.value = null
            loadNotes()
            reloadPrivacy()
        }
    }

    /** "Nothing of these" and the habits exclude each other. */
    fun toggleHabit(date: LocalDate, tag: String) {
        viewModelScope.launch {
            val dao = database.notes()
            val ticked = mutableNotes.value.journal[date].orEmpty()
            if (tag in ticked) {
                dao.untick(date.toString(), tag)
            } else {
                val clashing = if (tag == Habits.NONE) ticked else ticked.filter { it == Habits.NONE }
                clashing.forEach { dao.untick(date.toString(), it) }
                dao.tick(JournalEntity(date.toString(), tag))
            }
            loadNotes()
        }
    }

    fun addLog(type: String, value: Double, note: String = "", time: Instant = Instant.now()) {
        viewModelScope.launch {
            database.notes().add(LogEntity(time = time.toEpochMilli(), type = type, value = value, note = note))
            loadNotes()
        }
    }

    /** One rating a day: a new one takes the place of the earlier one. */
    fun setFeel(rating: Int) {
        viewModelScope.launch {
            val dao = database.notes()
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now()
            dao.logs()
                .filter { it.type == Feel.TYPE && Instant.ofEpochMilli(it.time).atZone(zone).toLocalDate() == today }
                .forEach { dao.remove(it.id) }
            dao.add(LogEntity(time = System.currentTimeMillis(), type = Feel.TYPE, value = rating.toDouble(), note = ""))
            loadNotes()
        }
    }

    /** A file for checking the band's direct readings against what the other apps wrote. */
    fun exportCheck(uri: Uri) {
        viewModelScope.launch {
            mutableFile.value = null
            mutableCheckFile.value = file {
                val zone = ZoneId.systemDefault()
                val today = LocalDate.now()
                val first = today.minusDays(27)
                val steps = runCatching {
                    health.read(health.granted(), first.atStartOfDay(zone).toInstant(), Instant.now()).steps
                }.getOrDefault(emptyList())
                val bandSteps = band.state.value.minutes.mapNotNull { minute ->
                    minute.steps?.takeIf { it > 0 }?.let { Sample(minute.time, it.toDouble(), Biokoop.SOURCE) }
                }
                withContext(Dispatchers.IO) {
                    val days = database.days().raw().filter { it.date >= first.toString() }
                        .associate { LocalDate.parse(it.date) to RawCodec.decode(it.data) }
                    val text = Verify.report(days, steps, bandSteps, today, zone)
                    val stream = getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
                    requireNotNull(stream).bufferedWriter().use { it.write(text) }
                }
                FileResult.SAVED
            }
        }
    }

    private val mutableCheckFile = MutableStateFlow<FileResult?>(null)
    val checkFileResult = mutableCheckFile.asStateFlow()

    fun removeLog(id: Long) {
        viewModelScope.launch {
            database.notes().remove(id)
            loadNotes()
        }
    }

    private suspend fun recentReadings(): DayRaw {
        val today = LocalDate.now()
        return repository.savedDay(today.minusDays(1)).plus(repository.savedDay(today))
    }

    fun refresh() {
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            try {
                if (health.sdkStatus() != HealthConnectClient.SDK_AVAILABLE) {
                    mutable.update { it.copy(phase = Phase.UNAVAILABLE, days = repository.stored()) }
                    return@launch
                }
                val granted = health.granted()
                val stored = repository.stored()
                if (!health.hasAnyData(granted)) {
                    // A restored backup can be looked at before access is given.
                    val recent = recentReadings()
                    mutable.update {
                        it.copy(
                            phase = if (stored.isEmpty()) Phase.NEEDS_PERMISSION else Phase.READY,
                            days = stored, recent = recent,
                        )
                    }
                    return@launch
                }
                mutable.update {
                    it.copy(
                        phase = Phase.READY, days = stored, syncing = true, failed = false,
                        partialPermission = !health.hasAllData(granted),
                    )
                }
                val result = repository.sync(granted)
                val recent = recentReadings()
                mutable.update {
                    it.copy(
                        days = result.days, today = result.today, recent = recent,
                        syncedAt = Instant.now(), syncing = false,
                    )
                }
                SummaryWidget.refresh(getApplication())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // No health values are logged, only the kind of error.
                Log.w("Rytmo", "Sync failed: ${e.javaClass.simpleName}")
                mutable.update {
                    it.copy(
                        phase = if (it.phase == Phase.LOADING) Phase.READY else it.phase,
                        syncing = false, failed = true,
                    )
                }
            }
        }
    }
}
