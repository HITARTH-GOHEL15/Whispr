
package com.app.whispr.ui.splash

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.commit
import com.app.whispr.BuildConfig
import com.app.whispr.MainActivity
import com.app.whispr.R
import com.app.whispr.app.WhisprApp
import com.app.whispr.databinding.ActivitySplashBinding
import com.app.whispr.googleAds.banner.CollapsibleBannerFragment
import com.app.whispr.googleAds.interstitial.InterstitialAdManager
import com.app.whispr.ui.paywall.PlanChooserActivity
import com.app.whispr.utils.SubscriptionManager
import com.app.whispr.utils.PrefsUtils

class SplashActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashBinding
    private lateinit var splashAnimator: SplashAnimator

    private val handler = Handler(Looper.getMainLooper())

    // Application-level dependencies (without Hilt)
    private lateinit var prefsUtils: PrefsUtils
    private lateinit var subscriptionManager: SubscriptionManager

    private var animationDone = false
    private var splashAdHandled = false
    private var isAdShowing = false
    private var isRedirecting = false
    private var bannerReady = false

    private var adWaitStartTime = 0L

    // ----------------------------------------------------
    // INTERSTITIAL CHECK
    // ----------------------------------------------------

    private val adCheckRunnable = object : Runnable {

        override fun run() {

            if (isFinishing || isDestroyed || splashAdHandled) return

            if (InterstitialAdManager.isAdAvailable()) {
                showSplashInterstitial()
                return
            }

            val elapsed =
                System.currentTimeMillis() - adWaitStartTime

            if (elapsed >= AD_WAIT_TIMEOUT) {

                Log.d(TAG, "Interstitial not ready. Skipping splash ad.")

                redirect()

            } else {

                handler.postDelayed(this, AD_CHECK_INTERVAL)
            }
        }
    }

    // ----------------------------------------------------
    // FAILSAFE
    // ----------------------------------------------------

    private val splashFailsafeRunnable = Runnable {

        if (isFinishing || isDestroyed || isRedirecting || isAdShowing) {
            return@Runnable
        }

        Log.w(TAG, "Splash failsafe triggered")

        redirect()
    }

    // ----------------------------------------------------
    // ACTIVITY
    // ----------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Get initialized application dependencies
        val app = WhisprApp.getAppInstance()

        prefsUtils = app.prefsUtils

        subscriptionManager = SubscriptionManager(
            applicationContext,
            prefsUtils
        )

        setupUI()
        showFooterBanner()

        // Failsafe to avoid getting stuck on splash
        handler.postDelayed(
            splashFailsafeRunnable,
            SPLASH_FAILSAFE_TIMEOUT
        )

        // Start splash animation
        splashAnimator = SplashAnimator(binding) {
            onAnimationComplete()
        }

        binding.clockArt.post {
            if (!isFinishing && !isDestroyed) {
                splashAnimator.start()
            }
        }
    }

    // ----------------------------------------------------
    // UI
    // ----------------------------------------------------

    private fun setupUI() {

        binding.tvVersion.text = getString(
            R.string.splash_version_format,
            BuildConfig.VERSION_NAME
        )
    }

    // ----------------------------------------------------
    // SPLASH ANIMATION
    // ----------------------------------------------------

    private fun onAnimationComplete() {

        if (isFinishing || isDestroyed || animationDone) return

        animationDone = true

        Log.d(TAG, "Splash animation completed")

        waitForInterstitial()
    }

    // ----------------------------------------------------
    // WAIT FOR PRELOADED INTERSTITIAL
    // ----------------------------------------------------

    private fun waitForInterstitial() {

        if (isFinishing || isDestroyed || splashAdHandled) return

        adWaitStartTime = System.currentTimeMillis()

        // Check immediately, then poll if the ad is not ready
        adCheckRunnable.run()
    }

    // ----------------------------------------------------
    // FOOTER BANNER
    // ----------------------------------------------------

    private fun showFooterBanner() {

        if (isFinishing || isDestroyed || bannerReady) return

        bannerReady = true

        supportFragmentManager.commit {

            setReorderingAllowed(true)

            replace(
                binding.bannerAdLayout.id,
                CollapsibleBannerFragment()
            )
        }
    }

    // ----------------------------------------------------
    // SHOW SPLASH INTERSTITIAL
    // ----------------------------------------------------

    private fun showSplashInterstitial() {

        if (
            isFinishing ||
            isDestroyed ||
            splashAdHandled ||
            isAdShowing
        ) return

        splashAdHandled = true
        isAdShowing = true

        handler.removeCallbacks(adCheckRunnable)
        handler.removeCallbacks(splashFailsafeRunnable)

        Log.d(TAG, "Showing splash interstitial")

        InterstitialAdManager.showAd(this) {

            Log.d(TAG, "Splash interstitial dismissed")

            isAdShowing = false

            redirect()
        }
    }

    // ----------------------------------------------------
    // NAVIGATION ROUTER
    // ----------------------------------------------------

    private fun redirect() {

        if (isRedirecting || isFinishing || isDestroyed) return

        isRedirecting = true
        splashAdHandled = true

        handler.removeCallbacks(adCheckRunnable)
        handler.removeCallbacks(splashFailsafeRunnable)

        Log.d(TAG, "Redirecting from splash")

        // Premium users can directly enter the app
        if (prefsUtils.isPremium()) {
            openMain()
            return
        }

        // Verify premium status with RevenueCat
        checkPremiumStatus()
    }

    // ----------------------------------------------------
    // PREMIUM CHECK
    // ----------------------------------------------------

    private fun checkPremiumStatus() {

        if (prefsUtils.isPremium()) {
            openMain()
            return
        }

        subscriptionManager.checkPremiumStatus { premium, error ->

            runOnUiThread {

                if (isFinishing || isDestroyed) return@runOnUiThread

                if (!error.isNullOrEmpty()) {
                    Log.e(TAG, "Premium status check error: $error")
                }

                if (premium || prefsUtils.isPremium()) {

                    Log.d(TAG, "Premium user detected")

                    openMain()

                } else {

                    Log.d(TAG, "Non-premium user detected")

                    openNextScreen()
                }
            }
        }
    }

    // ----------------------------------------------------
    // FIRST-TIME / RETURNING USER ROUTING
    // ----------------------------------------------------

    private fun openNextScreen() {

        if (isFinishing || isDestroyed) return

        if (!prefsUtils.isPlanChooserDone) {

            Log.d(TAG, "Opening PlanChooserActivity")

            startActivity(
                Intent(this, PlanChooserActivity::class.java)
            )

        } else {

            Log.d(TAG, "Plan chooser already completed. Opening MainActivity")

            openMain()
            return
        }

        finish()
        overridePendingTransition(
            android.R.anim.fade_in,
            android.R.anim.fade_out
        )
    }

    // ----------------------------------------------------
    // MAIN ACTIVITY
    // ----------------------------------------------------

    private fun openMain() {

        if (isFinishing || isDestroyed) return

        Log.d(TAG, "Opening MainActivity")

        startActivity(
            Intent(this, MainActivity::class.java)
        )

        finish()

        overridePendingTransition(
            android.R.anim.fade_in,
            android.R.anim.fade_out
        )
    }

    // ----------------------------------------------------
    // LIFECYCLE
    // ----------------------------------------------------

    override fun onDestroy() {

        handler.removeCallbacksAndMessages(null)

        if (::splashAnimator.isInitialized) {
            splashAnimator.cancel()
        }

        super.onDestroy()
    }

    // ----------------------------------------------------
    // CONSTANTS
    // ----------------------------------------------------

    companion object {

        private const val TAG = "WhisprSplash"

        // Maximum time to wait for an interstitial
        private const val AD_WAIT_TIMEOUT = 1_500L

        // Poll interval
        private const val AD_CHECK_INTERVAL = 100L

        // Absolute splash failsafe
        private const val SPLASH_FAILSAFE_TIMEOUT = 7_000L
    }
}
