package com.abusaeed.rytmo.ui

import android.app.Application
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.abusaeed.rytmo.data.HealthSource
import com.abusaeed.rytmo.data.Repository
import com.abusaeed.rytmo.data.RytmoDatabase
import com.abusaeed.rytmo.domain.DaySummary
import com.abusaeed.rytmo.domain.Sample
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Phase { LOADING, UNAVAILABLE, NEEDS_PERMISSION, READY }

data class HomeState(
    val phase: Phase = Phase.LOADING,
    val days: List<DaySummary> = emptyList(),
    val heartRate: List<Sample> = emptyList(),
    val syncedAt: Instant? = null,
    val syncing: Boolean = false,
    val partialPermission: Boolean = false,
    val failed: Boolean = false,
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val health = HealthSource(application)
    private val repository = Repository(health, RytmoDatabase.get(application).days())
    private val mutable = MutableStateFlow(HomeState())
    private var job: Job? = null

    val state = mutable.asStateFlow()
    val requestedPermissions = health.requestedPermissions

    fun refresh() {
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            try {
                if (health.sdkStatus() != HealthConnectClient.SDK_AVAILABLE) {
                    mutable.update { it.copy(phase = Phase.UNAVAILABLE) }
                    return@launch
                }
                val granted = health.granted()
                if (!health.hasAnyData(granted)) {
                    mutable.update { it.copy(phase = Phase.NEEDS_PERMISSION) }
                    return@launch
                }
                val stored = repository.stored()
                mutable.update {
                    it.copy(
                        phase = Phase.READY, days = stored, syncing = true, failed = false,
                        partialPermission = !health.hasAllData(granted),
                    )
                }
                val result = repository.sync(granted)
                mutable.update {
                    it.copy(
                        days = result.days, heartRate = result.heartRateToday,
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
