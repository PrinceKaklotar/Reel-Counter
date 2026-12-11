package com.prince.reelcounter.data.local

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.shareIn

/**
 * Emits a signal whenever the device's local date, clock, timezone, or wake state changes
 * so calendar-bound queries can re-evaluate without polling.
 */
interface SystemTimeChangeSource {
    val timeChanges: Flow<Unit>

    /**
     * Requests collectors to re-check current date/time boundaries (for example after wake or midnight).
     */
    fun notifyTimeChange() = Unit
}

/**
 * No-op [SystemTimeChangeSource] suitable for deterministic unit tests.
 */
object NoOpSystemTimeChangeSource : SystemTimeChangeSource {
    override val timeChanges: Flow<Unit> = emptyFlow()
}

/**
 * Android [BroadcastReceiver]-backed [SystemTimeChangeSource] listening for OS date, time,
 * timezone, unlock, and screen-on broadcasts while collectors are active.
 */
class AndroidSystemTimeChangeSource(
    context: Context,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) : SystemTimeChangeSource {

    private val appContext = context.applicationContext
    private val manualTriggers = MutableSharedFlow<Unit>(extraBufferCapacity = 8)

    override val timeChanges: Flow<Unit> = merge(
        manualTriggers,
        callbackFlow {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    trySend(Unit)
                }
            }

            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_DATE_CHANGED)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_USER_PRESENT)
            }

            ContextCompat.registerReceiver(
                appContext,
                receiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )

            awaitClose {
                runCatching { appContext.unregisterReceiver(receiver) }
            }
        }
    ).shareIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
        replay = 0
    )

    override fun notifyTimeChange() {
        manualTriggers.tryEmit(Unit)
    }
}
