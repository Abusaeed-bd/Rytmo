package com.abusaeed.rytmo.ui

import android.app.Application
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.abusaeed.rytmo.data.HealthSource
import com.abusaeed.rytmo.data.Repository
import com.abusaeed.rytmo.data.RytmoDatabase
import com.abusaeed.rytmo.data.Settings
import com.abusaeed.rytmo.domain.DayData
import com.abusaeed.rytmo.domain.DayRaw
import com.abusaeed.rytmo.domain.DaySummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Phase { LOADING, UNAVAILABLE, NEEDS_PERMISSION, READY }

data class Profile(val age: Int, val sleepNeedMin: Int, val wakeAt: Int, val trackCycle: Boolean)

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

    private val mutableProfile = MutableStateFlow(readProfile())

    val state = mutable.asStateFlow()
    val check = mutableCheck.asStateFlow()
    val profile = mutableProfile.asStateFlow()

    private fun readProfile() = Profile(settings.age, settings.sleepNeedMin, settings.wakeAt, settings.trackCycle)

    fun saveProfile(profile: Profile) {
        val ageChanged = profile.age != settings.age
        settings.age = profile.age
        settings.sleepNeedMin = profile.sleepNeedMin
        settings.wakeAt = profile.wakeAt
        settings.trackCycle = profile.trackCycle
        mutableProfile.value = readProfile()
        // Load depends on the age, so earlier days are worked out again.
        if (ageChanged) refresh()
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
