package com.app.whispr.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "app_store")

private object Keys {
    val unlocked = stringSetPreferencesKey("unlocked")
    val premium = booleanPreferencesKey("premium")
}

/**
 * Premium state and timed "Get it free" unlocks (premium alarm features). Alarms themselves
 * live in [AlarmRepository], which the alarm receivers read synchronously.
 */
object AppStore {
    private lateinit var store: DataStore<Preferences>
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val main = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val ready = CompletableDeferred<Unit>()
    private val writes = Channel<(MutablePreferences) -> Unit>(Channel.UNLIMITED)

    private fun save(block: (MutablePreferences) -> Unit) {
        writes.trySend(block)
    }

    /** First-run screens wait without blocking Android's main thread. */
    suspend fun awaitReady() = ready.await()

    /** A change computed before the saved data loads would overwrite it on disk, so it waits. */
    private fun afterLoad(block: () -> Unit) {
        if (ready.isCompleted) block() else main.launch { ready.await(); block() }
    }

    /** Unlock key -> time (System.currentTimeMillis) it stops being free. */
    private val _unlockedUntil = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val _unlocked = MutableStateFlow<Set<String>>(emptySet())
    /** Keys unlocked right now (ad unlocks that have not expired). */
    val unlocked: StateFlow<Set<String>> = _unlocked.asStateFlow()

    private val _premium = MutableStateFlow(false)
    val premium: StateFlow<Boolean> = _premium.asStateFlow()

    fun init(context: Context) {
        if (::store.isInitialized) return
        store = context.applicationContext.dataStore
        io.launch {
            val prefs = runCatching { store.data.first() }.getOrElse {
                Log.e("AppStore", "Could not load saved state; using defaults", it)
                emptyPreferences()
            }
            _unlockedUntil.value = UnlockTimes.decode(prefs[Keys.unlocked].orEmpty())
            _unlocked.value = UnlockTimes.active(_unlockedUntil.value, System.currentTimeMillis())
            // Premium comes from PrefsUtils/RevenueCat, not this duplicate disk snapshot.
            ready.complete(Unit)
            for (write in writes) {
                runCatching { store.edit { write(it) } }
                    .onFailure { Log.e("AppStore", "Could not save state", it) }
            }
        }
    }

    fun isUnlocked(key: String, locked: Boolean): Boolean =
        !locked || _premium.value || (_unlockedUntil.value[key] ?: 0L) > System.currentTimeMillis()

    /** Unlocks [key] for [durationMs] (an ad unlock); 0 or less means no time limit. */
    fun unlock(key: String, durationMs: Long) {
        afterLoad {
            val now = System.currentTimeMillis()
            val until = if (durationMs <= 0L) Long.MAX_VALUE else now + durationMs
            setUnlockTimes(_unlockedUntil.value + (key to until), now)
        }
    }

    private fun setUnlockTimes(times: Map<String, Long>, now: Long) {
        _unlockedUntil.value = times
        _unlocked.value = UnlockTimes.active(times, now)
        val encoded = UnlockTimes.encode(times)
        save { it[Keys.unlocked] = encoded }
    }

    fun setPremium(premium: Boolean) {
        _premium.value = premium
        save { it[Keys.premium] = premium }
    }
}
