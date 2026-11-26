package com.app.whispr.googleAds.pictureinpicture

import android.app.Activity
import android.util.Log
import com.app.whispr.app.AppConstants
import com.app.whispr.googleAds.interstitial.InterstitialAdManager.showAd
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.ExperimentalApi
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.pip.PictureInPictureAd
import com.google.android.libraries.ads.mobile.sdk.pip.PictureInPictureAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.pip.PictureInPictureAdOptions
import com.google.android.libraries.ads.mobile.sdk.pip.PictureInPictureAdPosition
import com.google.android.libraries.ads.mobile.sdk.pip.PictureInPictureAdPresentationScope
import com.google.android.libraries.ads.mobile.sdk.pip.PictureInPictureAdRequest

object PictureInPictureAdManager {
    private const val AD_UNIT_ID = "ca-app-pub-3940256099942544/9214589741"

    @OptIn(ExperimentalApi::class)
    var pipAd: PictureInPictureAd? = null

    var onAdShownListener: (() -> Unit)? = null
    var onAdHiddenListener: (() -> Unit)? = null

    @OptIn(ExperimentalApi::class)
    fun loadAd(
        onAdLoaded: ((PictureInPictureAd) -> Unit)? = null,
        onAdFailedToLoad: ((LoadAdError) -> Unit)? = null,
        activity: Activity
    ) {
        val request = PictureInPictureAdRequest.Builder(AD_UNIT_ID).build()

        val options =
            PictureInPictureAdOptions.Builder()
                .setPresentationScope(PictureInPictureAdPresentationScope.APPLICATION)
                .setPosition(PictureInPictureAdPosition.DEFAULT)
                .build()

        PictureInPictureAd.load(
            request,
            object : AdLoadCallback<PictureInPictureAd> {
                override fun onAdLoaded(ad: PictureInPictureAd) {
                    Log.d(AppConstants.TAG, "Picture-in-Picture ad loaded.")
                    pipAd?.destroy()
                    pipAd = ad
                    onAdLoaded?.invoke(ad)
                    showAd(
                        activity = activity,
                        options = options
                    )
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    onAdFailedToLoad?.invoke(adError)
                }
            }
        )
    }

    @OptIn(ExperimentalApi::class)
    fun showAd(activity: Activity, options: PictureInPictureAdOptions) {
        val ad = pipAd
        if (ad == null) {
            Log.d(AppConstants.TAG, "No Picture-in-Picture ad available to show.")
            return
        }
        ad.show(activity, options)
    }

    fun hideAd() {
        pipAd?.hide()
    }

    fun destroyAd() {
        pipAd?.destroy()
        pipAd = null
    }

    // checks if an ad exists
    fun isAdAvailable(): Boolean = pipAd != null

    @OptIn(ExperimentalApi::class)
    private fun setAdEventCallback(ad: PictureInPictureAd) {
        ad.adEventCallback =
            object : PictureInPictureAdEventCallback {
                override fun onAdShown() {
                    Log.d(AppConstants.TAG, "Picture-in-Picture ad shown.")
                    onAdShownListener?.invoke()
                }

                override fun onAdHidden() {
                    Log.d(AppConstants.TAG, "Picture-in-Picture ad hidden.")
                    onAdHiddenListener?.invoke()
                }

                override fun onAdImpression() {
                    Log.d(AppConstants.TAG, "Picture-in-Picture ad recorded an impression.")
                }

                override fun onAdClicked() {
                    Log.d(AppConstants.TAG, "Picture-in-Picture ad recorded an click.")
                }

                override fun onAdShowedFullScreenContent() {
                    Log.d(AppConstants.TAG, "Picture-in-Picture ad showed full screen content.")
                }

                override fun onAdDismissedFullScreenContent() {
                    Log.d(AppConstants.TAG, "Picture-in-Picture ad dismissed full screen content.")
                }

                override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                    Log.w(
                        AppConstants.TAG,
                        "Picture-in-Picture ad failed to show full screen content: $fullScreenContentError"
                    )
                }

                override fun onAdPaid(value: AdValue) {
                    Log.d(
                        AppConstants.TAG,
                        "Picture-in-Picture ad paid: ${value.valueMicros} ${value.currencyCode}"
                    )
                }
            }
    }

}