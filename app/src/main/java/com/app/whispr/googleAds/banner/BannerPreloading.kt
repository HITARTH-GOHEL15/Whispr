package com.app.whispr.googleAds.banner

import android.app.Activity
import android.content.Context
import android.util.Log
import com.app.whispr.app.AppConstants
import com.app.whispr.googleAds.banner.CollapsibleBannerFragment.Companion.AD_UNIT_ID
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdPreloader
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.PreloadCallback
import com.google.android.libraries.ads.mobile.sdk.common.PreloadConfiguration
import com.google.android.libraries.ads.mobile.sdk.common.ResponseInfo

object BannerPreloading {

    private var currentAd: BannerAd? = null

    fun startPreloadingWithCallback(context: Context) {
        val preloadCallback =
            object : PreloadCallback {
                override fun onAdFailedToPreload(preloadId: String, adError: LoadAdError) {
                    Log.i(AppConstants.TAG, ("Banner preload ad failed to load with error: " + adError.message))
                }

                override fun onAdsExhausted(preloadId: String) {
                    Log.i(AppConstants.TAG, "Banner preload ad is not available")
                }

                override fun onAdPreloaded(preloadId: String, responseInfo: ResponseInfo) {
                    Log.i(AppConstants.TAG, "Banner preload ad is available")

                    Log.i(AppConstants.TAG, "Response Info: ${responseInfo}")
                }
            }
        val adSize = AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, 360)
        val adRequest = BannerAdRequest.Builder(AD_UNIT_ID, adSize).build()
        val preload = PreloadConfiguration(adRequest)
        BannerAdPreloader.start(AD_UNIT_ID, preload, preloadCallback)
    }

    fun pollAndShowAd(activity: Activity) {
        val ad = BannerAdPreloader.pollAd(AD_UNIT_ID)

        if(ad != null) {

            ad.adEventCallback =
                object : BannerAdEventCallback {
                    override fun onAdImpression() {
                        super.onAdImpression()
                        Log.d(AppConstants.TAG, "Banner ad recorded an impression.")
                    }

                    override fun onAdPaid(value: AdValue) {
                        Log.d(AppConstants.TAG, "Banner ad onPaidEvent: ${value.valueMicros} ${value.currencyCode}")
                    }
                }

            ad.getView(activity)
            currentAd = ad
        }
    }
}