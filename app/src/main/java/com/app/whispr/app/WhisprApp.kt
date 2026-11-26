package com.app.whispr.app

import android.app.Application
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.app.whispr.data.AppStore
import com.app.whispr.googleAds.banner.BannerPreloading
import com.app.whispr.googleAds.interstitial.InterstitialAdManager
import com.app.whispr.googleAds.openApp.AppOpenAdManager
import com.app.whispr.utils.PrefsUtils
import com.app.whispr.utils.SubscriptionManager
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.getCustomerInfoWith
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class WhisprApp : Application() {

    lateinit var prefsUtils: PrefsUtils

    private val revenueCatConfigured = java.util.concurrent.atomic.AtomicBoolean(false)

    private val appScope = CoroutineScope(SupervisorJob())


    @Volatile
    private var lastEntitlementCheckAt = 0L

    companion object {

        private const val ENTITLEMENT_CHECK_INTERVAL_MS = 5 * 60 * 1000L
        private lateinit var _instance: WhisprApp

        private const val ADAPTER_INIT_TIMEOUT_MS = 2_000L

        /** First launch only: the longest ads wait for the first Remote Config fetch. */
        private const val FIRST_CONFIG_WAIT_MS = 8_000L

        fun getAppInstance(): WhisprApp = _instance
    }

    override fun onCreate() {
        super.onCreate()

        _instance = this

        // MUST be initialized first
        prefsUtils = PrefsUtils(applicationContext)

        val onCreateStart = android.os.SystemClock.uptimeMillis()

        // Initialize AppStore
        AppStore.init(this)

        // Sync local premium state
        AppStore.setPremium(prefsUtils.isPremium())

        // RevenueCat initialization
        warmUpRevenueCat()

        // App foreground listener
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    refreshEntitlements()
                }
            }
        )

        // Mobile Ads initialization
        com.google.android.libraries.ads.mobile.sdk.MobileAds.initialize(
            applicationContext,
            InitializationConfig.Builder(
                AppConstants.ADMOB_APP_ID
            ).build()
        ) {
            Log.d("WhisprAds", "Next-Gen SDK initialized")

            AppOpenAdManager.startPreloadingWithCallback()
            InterstitialAdManager.startPreloading()
            BannerPreloading.startPreloadingWithCallback(applicationContext)
        }
    }

    fun ensureRevenueCatInitialized() = warmUpRevenueCat()

    fun warmUpRevenueCat() {
        if (revenueCatConfigured.get()) return
        appScope.launch(Dispatchers.IO) {
            initializeRevenueCatIfNeeded()
        }
    }

    private fun initializeRevenueCatIfNeeded() {
        if (Purchases.isConfigured) return

        val key = AppConstants.REVENUECAT_API_KEY.trim()

        if (key.isEmpty()) {
            Log.e(AppConstants.TAG, "RevenueCat API key is empty — billing disabled")
            return
        }

        if (!revenueCatConfigured.compareAndSet(false, true)) return

        try {
            Purchases.configure(
                PurchasesConfiguration.Builder(this, key)
                    // Whispr has no user authentication system.
                    // Let RevenueCat generate an anonymous App User ID.
                    .build()
            )

            Purchases.sharedInstance.updatedCustomerInfoListener =
                UpdatedCustomerInfoListener { customerInfo ->
                    SubscriptionManager.applyEntitlements(customerInfo, prefsUtils)
                }

            Log.d(AppConstants.TAG, "RevenueCat configured successfully")

            refreshEntitlements(force = true)

        } catch (e: Exception) {
            revenueCatConfigured.set(false)
            Log.e(AppConstants.TAG, "RevenueCat initialization failed", e)
        }
    }


    fun refreshEntitlements(force: Boolean = false) {
        if (!Purchases.isConfigured) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (!force && now - lastEntitlementCheckAt < ENTITLEMENT_CHECK_INTERVAL_MS) return
        lastEntitlementCheckAt = now
        runCatching {
            Purchases.sharedInstance.getCustomerInfoWith(
                onError = { Log.w(AppConstants.TAG, "Entitlement refresh failed: ${it.message}") },
                onSuccess = { SubscriptionManager.applyEntitlements(it, prefsUtils) },
            )
        }.onFailure { Log.w(AppConstants.TAG, "Entitlement refresh skipped", it) }
    }


}