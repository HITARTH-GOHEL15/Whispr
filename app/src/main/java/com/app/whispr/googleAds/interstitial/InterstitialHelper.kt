
package com.app.whispr.googleAds.interstitial

import android.app.Activity
import android.util.Log
import com.app.whispr.app.AppConstants
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.PreloadConfiguration
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdPreloader
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError

object InterstitialAdManager {

    private const val TAG = "InterstitialAdManager"

    private val adUnitId = AppConstants.INTERSTITIAL_AD_ID

    /**
     * Start automatic ad preloading.
     * Call once after MobileAds initialization.
     */
    fun startPreloading() {

        val adRequest = AdRequest.Builder(adUnitId).build()

        val preloadConfig = PreloadConfiguration(
            adRequest,
            bufferSize = 2
        )

        InterstitialAdPreloader.start(
            adUnitId,
            preloadConfig
        )

        Log.d(TAG, "Interstitial preloading started")
    }

    /**
     * Show next available preloaded ad.
     */
    fun showAd(
        activity: Activity,
        onDismissed: (() -> Unit)? = null
    ) {

        if (activity.isFinishing || activity.isDestroyed) {
            return
        }

        val ad = InterstitialAdPreloader.pollAd(adUnitId)

        if (ad == null) {
            Log.d(TAG, "No preloaded interstitial ad available")
            onDismissed?.invoke()
            return
        }

        ad.adEventCallback = object : InterstitialAdEventCallback {

            override fun onAdShowedFullScreenContent() {
                Log.d(TAG, "Interstitial ad showed")
            }

            override fun onAdDismissedFullScreenContent() {
                Log.d(TAG, "Interstitial ad dismissed")
                onDismissed?.invoke()
            }

            override fun onAdFailedToShowFullScreenContent(
                error: FullScreenContentError
            ) {
                Log.e(TAG, "Failed to show: ${error.message}")
                onDismissed?.invoke()
            }

            override fun onAdImpression() {
                Log.d(TAG, "Interstitial impression")
            }

            override fun onAdClicked() {
                Log.d(TAG, "Interstitial clicked")
            }
        }

        ad.show(activity)
    }

    /**
     * Check whether an ad is available.
     */
    fun isAdAvailable(): Boolean {
        return InterstitialAdPreloader.isAdAvailable(adUnitId)
    }

    /**
     * Stop preloading when no longer needed.
     */
    fun stopPreloading() {
        InterstitialAdPreloader.destroy(adUnitId)
        Log.d(TAG, "Interstitial preloading stopped")
    }
}
