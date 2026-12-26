package com.abusaeed.rytmo.ui

import android.app.Application
import android.util.Log
import com.abusaeed.rytmo.ai.CoachEngine
import com.abusaeed.rytmo.ai.CoachModel
import com.abusaeed.rytmo.data.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class ModelStage { ABSENT, DOWNLOADING, CHECKING, READY }

enum class CoachProblem { NO_ROOM, DOWNLOAD, DAMAGED, ANSWER }

data class ChatLine(val mine: Boolean, val text: String)

data class CoachState(
    val stage: ModelStage = ModelStage.ABSENT,
    val bytes: Long = 0,
    val waitingForWifi: Boolean = false,
    val paused: Boolean = false,
    val answering: Boolean = false,
    /** Kept in memory only; gone when the screen is left. */
    val lines: List<ChatLine> = emptyList(),
    val problem: CoachProblem? = null,
)

/** The AI coach: fetching its model, and the talk with it. */
class CoachController(private val application: Application, private val scope: CoroutineScope) {
    private val mutable = MutableStateFlow(CoachState())
    val state = mutable.asStateFlow()

    private val engine = CoachEngine(application)
    /** The model is used by one piece of work at a time; closing waits its turn too. */
    private val turn = Mutex()
    private var watching: Job? = null
    private var answering: Job? = null

    /** Looks at where things stand, each time the coach is opened. */
    fun look() {
        if (watching?.isActive == true) return
        watching = scope.launch {
            while (isActive) {
                if (CoachModel.ready(application)) {
                    mutable.update { it.copy(stage = ModelStage.READY) }
                    break
                }
                when (val download = withContext(Dispatchers.IO) { CoachModel.status(application) }) {
                    is CoachModel.Download.Running -> mutable.update {
                        it.copy(
                            stage = ModelStage.DOWNLOADING, bytes = download.bytes,
                            waitingForWifi = download.waitingForWifi, paused = download.paused,
                        )
                    }
                    CoachModel.Download.Arrived -> {
                        mutable.update { it.copy(stage = ModelStage.CHECKING) }
                        val good = withContext(Dispatchers.IO) { runCatching { CoachModel.accept(application) }.getOrDefault(false) }
                        mutable.update {
                            it.copy(
                                stage = if (good) ModelStage.READY else ModelStage.ABSENT,
                                problem = if (good) null else CoachProblem.DAMAGED,
                            )
                        }
                        break
                    }
                    CoachModel.Download.Failed -> {
                        CoachModel.cancel(application)
                        mutable.update { it.copy(stage = ModelStage.ABSENT, problem = CoachProblem.DOWNLOAD) }
                        break
                    }
                    CoachModel.Download.None -> {
                        mutable.update { it.copy(stage = ModelStage.ABSENT) }
                        break
                    }
                }
                delay(1_000)
            }
        }
    }

    fun download(mobileData: Boolean, title: String) {
        val problem = when {
            !CoachModel.hasRoom(application) -> CoachProblem.NO_ROOM
            !CoachModel.start(application, mobileData, title) -> CoachProblem.DOWNLOAD
            else -> null
        }
        mutable.update {
            it.copy(problem = problem, bytes = 0, stage = if (problem == null) ModelStage.DOWNLOADING else ModelStage.ABSENT)
        }
        if (problem == null) {
            watching?.cancel()
            watching = null
            look()
        }
    }

    fun cancelDownload() {
        watching?.cancel()
        watching = null
        CoachModel.cancel(application)
        mutable.update { it.copy(stage = ModelStage.ABSENT, bytes = 0) }
    }

    fun ask(brief: String, question: String) {
        if (question.isBlank() || mutable.value.answering || mutable.value.stage != ModelStage.READY) return
        mutable.update {
            it.copy(answering = true, problem = null, lines = it.lines + ChatLine(true, question) + ChatLine(false, ""))
        }
        answering = scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    turn.withLock {
                        engine.ask(brief, question).collect { piece ->
                            mutable.update {
                                val last = it.lines.lastOrNull() ?: return@update it
                                it.copy(lines = it.lines.dropLast(1) + last.copy(text = last.text + piece))
                            }
                        }
                        engine.worked()
                    }
                }
            } catch (e: CancellationException) {
                // Stopped by the person.
            } catch (e: Throwable) {
                // Only the kind of error is logged, never what was asked.
                Log.w("Rytmo", "Coach failed: ${e.javaClass.simpleName}")
                withContext(Dispatchers.IO) { turn.withLock { engine.forgetConversation() } }
                mutable.update { it.copy(problem = CoachProblem.ANSWER) }
            } finally {
                mutable.update { it.copy(answering = false) }
            }
        }
    }

    fun stop() = engine.stop()

    fun newChat() {
        if (mutable.value.answering) return
        mutable.update { it.copy(lines = emptyList(), problem = null) }
        scope.launch(Dispatchers.IO) { turn.withLock { engine.forgetConversation() } }
    }

    /** Frees the memory the model takes. Runs on its own, so it finishes even as the app closes. */
    fun leave() {
        val running = answering
        engine.stop()
        mutable.update { it.copy(lines = emptyList(), problem = null) }
        CoroutineScope(Dispatchers.IO).launch {
            running?.join()
            turn.withLock {
                engine.close()
                Settings(application).coachGpuTrying = false
            }
        }
    }

    /** Removes the model from the phone. */
    suspend fun delete() {
        watching?.cancel()
        watching = null
        engine.stop()
        answering?.join()
        withContext(Dispatchers.IO) {
            turn.withLock { engine.close() }
            CoachModel.delete(application)
        }
        Settings(application).coachGpuTrying = false
        mutable.value = CoachState()
    }
}
