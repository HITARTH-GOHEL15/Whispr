package com.app.whispr.utils

import android.content.Context
import androidx.core.content.edit
import com.app.whispr.BuildConfig
import com.app.whispr.app.AppConstants
import com.app.whispr.app.WhisprApp
import com.app.whispr.data.AppStore
import com.google.gson.Gson

class PrefsUtils(val context: Context) {

    val sharedPreferences = context.getSharedPreferences(
        AppConstants.PREF_NAME, Context.MODE_PRIVATE
    )!!

    private val gson = Gson()

    fun isPremium(): Boolean {
        return sharedPreferences.getBoolean(AppConstants.PREMIUM, false) || debugPlan != DebugPlan.NONE
    }

    var lastAppConfig: String?
        get() = sharedPreferences.getString("last_app_config", null)
        set(value) = sharedPreferences.edit { putString("last_app_config", value) }

    var premiumExpiresAt: Long
        get() = sharedPreferences.getLong("premium_expires_at", 0L)
        set(value) = sharedPreferences.edit { putLong("premium_expires_at", value) }


    var hasUsedTrial: Boolean
        get() = sharedPreferences.getBoolean("has_used_trial", false)
        set(value) = sharedPreferences.edit { putBoolean("has_used_trial", value) }


    fun setPremium(isPremium: Boolean) {
        sharedPreferences.edit {
            putBoolean(AppConstants.PREMIUM, isPremium)
        }

        AppStore.setPremium(isPremium)
    }
    enum class DebugPlan { NONE , SUBSCRIPTION }

    var debugPlan: DebugPlan
        get() = if (BuildConfig.DEBUG) DebugPlan.NONE
        else runCatching { DebugPlan.valueOf(sharedPreferences.getString("debug_plan", null) ?: "NONE") }
            .getOrDefault(DebugPlan.NONE)
        set(value) = sharedPreferences.edit { putString("debug_plan", value.name) }

    var isFirstTime: Boolean
        get() = sharedPreferences.getBoolean(AppConstants.FIRST_TIME, true)
        set(value) {
            sharedPreferences.edit { putBoolean(AppConstants.FIRST_TIME, value) }
        }


    fun setClickCount() {
        var count = sharedPreferences.getLong(AppConstants.CLICK_COUNT, 0)
        count++
        sharedPreferences.edit { putLong(AppConstants.CLICK_COUNT, count) }
    }

    fun getClickCount(): Long {
        val count = sharedPreferences.getLong(AppConstants.CLICK_COUNT, 0)
        return count
    }

    fun setBackClickCount() {
        var count = sharedPreferences.getLong(AppConstants.BACK_CLICK_COUNT, 0)
        count++
        sharedPreferences.edit { putLong(AppConstants.BACK_CLICK_COUNT, count) }
    }

    fun getBackClickCount(): Long {
        val count = sharedPreferences.getLong(AppConstants.BACK_CLICK_COUNT, 0)
        return count
    }

    var isPlanChooserDone: Boolean
        get() = sharedPreferences.getBoolean("plan_chooser_done", false)
        set(value) {
            sharedPreferences.edit {
                putBoolean("plan_chooser_done", value)
            }
        }
}