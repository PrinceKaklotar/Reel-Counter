package com.prince.reelcounter.tracking.watchtime

import com.prince.reelcounter.data.repository.WatchTimeRepository
import com.prince.reelcounter.tracking.SupportedApps
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/**
 * Snapshot of an active watch-time session exposed for observability.
 */
data class ActiveWatchSessionState(
    val appPackageName: String,
    val segmentStartWallMillis: Long
)

/**
 * Manages accurate, non-overlapping, crash-resilient watch-time sessions for supported
 * short-form video viewers (currently Instagram Reels and YouTube Shorts).
 *
 * All commands are processed sequentially in FIFO order on [scope] so session starts, checkpoints,
 * midnight splits, interruptions, and finalizations never overlap or race.
 */
class WatchTimeSessionTracker(
    private val repository: WatchTimeRepository,
    private val scope: CoroutineScope,
    private val clock: WatchTimeClock = SystemWatchTimeClock,
    private val trackedPackages: Set<String> = DEFAULT_TRACKED_PACKAGES,
    private val checkpointIntervalMillis: Long = DEFAULT_CHECKPOINT_INTERVAL_MS,
    private val systemTimeChanges: Flow<Unit> = emptyFlow()
) {
    private val commandChannel = Channel<TrackerCommand>(Channel.UNLIMITED)

    private val _activeSessionState = MutableStateFlow<ActiveWatchSessionState?>(null)
    val activeSessionState: StateFlow<ActiveWatchSessionState?> = _activeSessionState.asStateFlow()

    private var activeSession: InternalActiveSession? = null
    private var isTrackingEnabled: Boolean = true
    private var isScreenInteractive: Boolean = true
    private var hasRecoveredOrphans: Boolean = false

    private var tickerJob: Job? = null
    private var timeChangeJob: Job? = null
    private val consumerJob: Job

    init {
        require(checkpointIntervalMillis > 0L) { "checkpointIntervalMillis must be positive" }
        consumerJob = scope.launch {
            for (command in commandChannel) {
                runCatching {
                    handleCommand(command)
                }
            }
        }
    }

    fun recoverIfNeeded() {
        enqueue(TrackerCommand.RecoverOrphanedSessions)
    }

    fun onServiceConnected(screenInteractiveAndUnlocked: Boolean = true) {
        enqueue(
            TrackerCommand.ServiceConnected(
                screenInteractiveAndUnlocked = screenInteractiveAndUnlocked,
                wallMillis = clock.wallClockMillis(),
                monoMillis = clock.monotonicMillis()
            )
        )
    }

    fun onServiceDisconnected() {
        enqueue(
            TrackerCommand.ServiceDisconnected(
                wallMillis = clock.wallClockMillis(),
                monoMillis = clock.monotonicMillis()
            )
        )
    }

    fun setTrackingEnabled(enabled: Boolean) {
        enqueue(
            TrackerCommand.SetTrackingEnabled(
                enabled = enabled,
                wallMillis = clock.wallClockMillis(),
                monoMillis = clock.monotonicMillis()
            )
        )
    }

    fun onScreenOff() {
        enqueue(
            TrackerCommand.ScreenOff(
                wallMillis = clock.wallClockMillis(),
                monoMillis = clock.monotonicMillis()
            )
        )
    }

    fun onScreenInteractive(resumePackageName: String? = null) {
        enqueue(
            TrackerCommand.ScreenInteractive(
                resumePackageName = resumePackageName,
                wallMillis = clock.wallClockMillis(),
                monoMillis = clock.monotonicMillis()
            )
        )
    }

    fun onViewerStateChanged(appPackageName: String, isActivelyViewing: Boolean) {
        enqueue(
            TrackerCommand.ViewerStateChanged(
                appPackageName = appPackageName,
                isActivelyViewing = isActivelyViewing,
                wallMillis = clock.wallClockMillis(),
                monoMillis = clock.monotonicMillis()
            )
        )
    }

    fun onAppLeft(appPackageName: String) {
        enqueue(
            TrackerCommand.AppLeft(
                appPackageName = appPackageName,
                wallMillis = clock.wallClockMillis(),
                monoMillis = clock.monotonicMillis()
            )
        )
    }

    /**
     * Suspends until all commands currently enqueued in the tracker have finished processing.
     */
    suspend fun awaitIdle() {
        val deferred = CompletableDeferred<Unit>()
        if (commandChannel.trySend(TrackerCommand.AwaitIdle(deferred)).isSuccess) {
            deferred.await()
        }
    }

    fun close() {
        cancelSessionJobs()
        commandChannel.close()
        consumerJob.cancel()
    }

    private fun enqueue(command: TrackerCommand) {
        commandChannel.trySend(command)
    }

    private suspend fun handleCommand(command: TrackerCommand) {
        when (command) {
            is TrackerCommand.RecoverOrphanedSessions -> {
                recoverOrphansIfNeeded()
            }
            is TrackerCommand.ServiceConnected -> {
                recoverOrphansIfNeeded()
                isTrackingEnabled = true
                isScreenInteractive = command.screenInteractiveAndUnlocked
            }
            is TrackerCommand.ServiceDisconnected -> {
                isTrackingEnabled = false
                stopActiveSession(command.monoMillis)
            }
            is TrackerCommand.SetTrackingEnabled -> {
                isTrackingEnabled = command.enabled
                if (!command.enabled) {
                    stopActiveSession(command.monoMillis)
                }
            }
            is TrackerCommand.ScreenOff -> {
                isScreenInteractive = false
                stopActiveSession(command.monoMillis)
            }
            is TrackerCommand.ScreenInteractive -> {
                isScreenInteractive = true
                val pkg = command.resumePackageName
                if (pkg != null && isTrackingEnabled && pkg in trackedPackages) {
                    ensureSessionActive(pkg, command.wallMillis, command.monoMillis)
                }
            }
            is TrackerCommand.ViewerStateChanged -> {
                handleViewerStateChanged(command)
            }
            is TrackerCommand.AppLeft -> {
                val current = activeSession
                if (current != null && current.appPackageName == command.appPackageName) {
                    stopActiveSession(command.monoMillis)
                }
            }
            is TrackerCommand.Tick -> {
                val current = activeSession ?: return
                advanceActiveSession(current, command.monoMillis, stillActive = true)
                scheduleNextTickIfNeeded()
            }
            is TrackerCommand.TimeOrTimezoneChanged -> {
                val current = activeSession ?: return
                val recomputedMidnight = computeNextMidnightMillis(
                    wallMillis = current.segmentStartWallMillis,
                    zoneId = clock.zoneId()
                )
                val updated = current.copy(nextMidnightWallMillis = recomputedMidnight)
                activeSession = updated
                advanceActiveSession(updated, command.monoMillis, stillActive = true)
                scheduleNextTickIfNeeded()
            }
            is TrackerCommand.AwaitIdle -> {
                command.deferred.complete(Unit)
            }
        }
    }

    private suspend fun recoverOrphansIfNeeded() {
        if (hasRecoveredOrphans || activeSession != null) return
        repository.recoverOrphanedActiveSessions()
        hasRecoveredOrphans = true
    }

    private suspend fun handleViewerStateChanged(command: TrackerCommand.ViewerStateChanged) {
        val pkg = command.appPackageName
        if (pkg !in trackedPackages) {
            // Leaving a tracked app for an untracked package closes any running session.
            if (activeSession != null) {
                stopActiveSession(command.monoMillis)
            }
            return
        }

        if (!command.isActivelyViewing || !isTrackingEnabled || !isScreenInteractive) {
            val current = activeSession
            if (current != null && current.appPackageName == pkg) {
                stopActiveSession(command.monoMillis)
            }
            return
        }

        ensureSessionActive(pkg, command.wallMillis, command.monoMillis)
    }

    private suspend fun ensureSessionActive(
        appPackageName: String,
        wallMillis: Long,
        monoMillis: Long
    ) {
        val current = activeSession
        if (current != null) {
            if (current.appPackageName == appPackageName) {
                // Already actively tracking this app; checkpoint periodically without creating duplicates.
                val sinceLastUpdate = (monoMillis - current.lastUpdateMonoMillis).coerceAtLeast(0L)
                val currentEndWall = current.segmentStartWallMillis +
                    (monoMillis - current.segmentStartMonoMillis).coerceAtLeast(0L)
                if (sinceLastUpdate >= checkpointIntervalMillis ||
                    currentEndWall >= current.nextMidnightWallMillis
                ) {
                    advanceActiveSession(current, monoMillis, stillActive = true)
                    scheduleNextTickIfNeeded()
                }
                return
            }
            // Switching directly from one tracked app to another: close previous session first.
            stopActiveSession(monoMillis)
        }

        recoverOrphansIfNeeded()

        val nextMidnight = computeNextMidnightMillis(wallMillis, clock.zoneId())
        val dbSessionId = repository.startSession(appPackageName, wallMillis)
        val created = InternalActiveSession(
            dbSessionId = dbSessionId,
            appPackageName = appPackageName,
            segmentStartWallMillis = wallMillis,
            segmentStartMonoMillis = monoMillis,
            lastUpdateMonoMillis = monoMillis,
            nextMidnightWallMillis = nextMidnight
        )
        activeSession = created
        _activeSessionState.value = ActiveWatchSessionState(
            appPackageName = appPackageName,
            segmentStartWallMillis = wallMillis
        )
        startTimeChangeObserver()
        scheduleNextTickIfNeeded()
    }

    private suspend fun stopActiveSession(monoMillis: Long) {
        val current = activeSession ?: return
        cancelSessionJobs()
        advanceActiveSession(current, monoMillis, stillActive = false)
    }

    private suspend fun advanceActiveSession(
        session: InternalActiveSession,
        monoMillis: Long,
        stillActive: Boolean
    ) {
        val elapsedSinceSegmentStart = (monoMillis - session.segmentStartMonoMillis).coerceAtLeast(0L)
        val endWallMillis = session.segmentStartWallMillis + elapsedSinceSegmentStart

        if (endWallMillis < session.nextMidnightWallMillis) {
            if (stillActive) {
                if (elapsedSinceSegmentStart > 0L) {
                    repository.updateActiveSession(
                        sessionId = session.dbSessionId,
                        endTimeMillis = endWallMillis,
                        durationMillis = elapsedSinceSegmentStart
                    )
                }
                activeSession = session.copy(lastUpdateMonoMillis = monoMillis)
            } else {
                repository.finalizeSession(
                    sessionId = session.dbSessionId,
                    endTimeMillis = endWallMillis,
                    durationMillis = elapsedSinceSegmentStart
                )
                activeSession = null
                _activeSessionState.value = null
            }
            return
        }

        // Crossed one or more local midnight boundaries: finalize each completed calendar day
        // segment independently so daily history and totals remain exact.
        val zoneId = clock.zoneId()
        var currentStartWall = session.segmentStartWallMillis
        var currentStartMono = session.segmentStartMonoMillis
        var currentNextMidnight = session.nextMidnightWallMillis

        val firstSegmentDuration = (currentNextMidnight - currentStartWall).coerceAtLeast(0L)
        repository.finalizeSession(
            sessionId = session.dbSessionId,
            endTimeMillis = currentNextMidnight,
            durationMillis = firstSegmentDuration
        )
        currentStartWall = currentNextMidnight
        currentStartMono += firstSegmentDuration
        currentNextMidnight = computeNextMidnightMillis(currentStartWall, zoneId)

        while (endWallMillis >= currentNextMidnight) {
            repository.recordFinalizedSession(
                appPackageName = session.appPackageName,
                startTimeMillis = currentStartWall,
                endTimeMillis = currentNextMidnight
            )
            val span = (currentNextMidnight - currentStartWall).coerceAtLeast(0L)
            currentStartWall = currentNextMidnight
            currentStartMono += span
            currentNextMidnight = computeNextMidnightMillis(currentStartWall, zoneId)
        }

        val remainingDuration = (endWallMillis - currentStartWall).coerceAtLeast(0L)
        if (stillActive) {
            val newDbSessionId = repository.startSession(session.appPackageName, currentStartWall)
            if (remainingDuration > 0L) {
                repository.updateActiveSession(
                    sessionId = newDbSessionId,
                    endTimeMillis = endWallMillis,
                    durationMillis = remainingDuration
                )
            }
            activeSession = InternalActiveSession(
                dbSessionId = newDbSessionId,
                appPackageName = session.appPackageName,
                segmentStartWallMillis = currentStartWall,
                segmentStartMonoMillis = currentStartMono,
                lastUpdateMonoMillis = monoMillis,
                nextMidnightWallMillis = currentNextMidnight
            )
            _activeSessionState.value = ActiveWatchSessionState(
                appPackageName = session.appPackageName,
                segmentStartWallMillis = currentStartWall
            )
        } else {
            if (remainingDuration > 0L) {
                repository.recordFinalizedSession(
                    appPackageName = session.appPackageName,
                    startTimeMillis = currentStartWall,
                    endTimeMillis = endWallMillis
                )
            }
            activeSession = null
            _activeSessionState.value = null
        }
    }

    private fun scheduleNextTickIfNeeded() {
        tickerJob?.cancel()
        val session = activeSession ?: return
        val nowMono = clock.monotonicMillis()
        val estimatedWall = session.segmentStartWallMillis +
            (nowMono - session.segmentStartMonoMillis).coerceAtLeast(0L)
        val millisUntilMidnight = (session.nextMidnightWallMillis - estimatedWall).coerceAtLeast(1L)
        val delayMillis = minOf(checkpointIntervalMillis, millisUntilMidnight)

        tickerJob = scope.launch {
            delay(delayMillis)
            enqueue(
                TrackerCommand.Tick(
                    wallMillis = clock.wallClockMillis(),
                    monoMillis = clock.monotonicMillis()
                )
            )
        }
    }

    private fun startTimeChangeObserver() {
        if (timeChangeJob?.isActive == true) return
        timeChangeJob = scope.launch {
            systemTimeChanges.collect {
                enqueue(
                    TrackerCommand.TimeOrTimezoneChanged(
                        wallMillis = clock.wallClockMillis(),
                        monoMillis = clock.monotonicMillis()
                    )
                )
            }
        }
    }

    private fun cancelSessionJobs() {
        tickerJob?.cancel()
        tickerJob = null
        timeChangeJob?.cancel()
        timeChangeJob = null
    }

    private data class InternalActiveSession(
        val dbSessionId: Long,
        val appPackageName: String,
        val segmentStartWallMillis: Long,
        val segmentStartMonoMillis: Long,
        val lastUpdateMonoMillis: Long,
        val nextMidnightWallMillis: Long
    )

    private sealed interface TrackerCommand {
        data object RecoverOrphanedSessions : TrackerCommand
        data class ServiceConnected(
            val screenInteractiveAndUnlocked: Boolean,
            val wallMillis: Long,
            val monoMillis: Long
        ) : TrackerCommand

        data class ServiceDisconnected(
            val wallMillis: Long,
            val monoMillis: Long
        ) : TrackerCommand

        data class SetTrackingEnabled(
            val enabled: Boolean,
            val wallMillis: Long,
            val monoMillis: Long
        ) : TrackerCommand

        data class ScreenOff(
            val wallMillis: Long,
            val monoMillis: Long
        ) : TrackerCommand

        data class ScreenInteractive(
            val resumePackageName: String?,
            val wallMillis: Long,
            val monoMillis: Long
        ) : TrackerCommand

        data class ViewerStateChanged(
            val appPackageName: String,
            val isActivelyViewing: Boolean,
            val wallMillis: Long,
            val monoMillis: Long
        ) : TrackerCommand

        data class AppLeft(
            val appPackageName: String,
            val wallMillis: Long,
            val monoMillis: Long
        ) : TrackerCommand

        data class Tick(
            val wallMillis: Long,
            val monoMillis: Long
        ) : TrackerCommand

        data class TimeOrTimezoneChanged(
            val wallMillis: Long,
            val monoMillis: Long
        ) : TrackerCommand

        data class AwaitIdle(
            val deferred: CompletableDeferred<Unit>
        ) : TrackerCommand
    }

    companion object {
        const val DEFAULT_CHECKPOINT_INTERVAL_MS = 10_000L

        val DEFAULT_TRACKED_PACKAGES: Set<String> = setOf(
            SupportedApps.INSTAGRAM_PACKAGE,
            SupportedApps.YOUTUBE_PACKAGE
        )

        internal fun computeNextMidnightMillis(wallMillis: Long, zoneId: ZoneId): Long {
            val localDate = Instant.ofEpochMilli(wallMillis).atZone(zoneId).toLocalDate()
            return localDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        }
    }
}
