package com.app.whispr.googleAds.banner

import android.content.Context
import android.util.Log
import android.widget.Toast
import com.app.whispr.app.AppConstants
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRefreshCallback
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError

object AdManagerMultipleAdSizesFragment {

    private lateinit var adView: AdView

    fun loadAd(adRequest: BannerAdRequest, context: Context) {
        adView.loadAd(
            adRequest,
            object : AdLoadCallback<BannerAd> {
                override fun onAdLoaded(ad: BannerAd) {

                    ad.adEventCallback =
                        object : BannerAdEventCallback {
                            override fun onAdImpression() {
                                Log.d(AppConstants.TAG, "Banner ad recorded an impression.")
                            }

                            override fun onAdClicked() {
                                Log.d(AppConstants.TAG, "Banner ad recorded a click.")
                            }
                        }
                    ad.bannerAdRefreshCallback =
                        object : BannerAdRefreshCallback {
                            override fun onAdRefreshed() {
                                Toast.makeText(context, "Banner ad refreshed.", Toast.LENGTH_SHORT).show()
                                Log.d(AppConstants.TAG, "Banner ad refreshed.")
                            }

                            override fun onAdFailedToRefresh(adError: LoadAdError) {
                                Toast.makeText(context, "Banner ad failed to refresh.", Toast.LENGTH_SHORT).show()
                                Log.w(AppConstants.TAG, "Banner ad failed to refresh: $adError")
                            }
                        }

                    Toast.makeText(context, "Banner ad loaded.", Toast.LENGTH_SHORT).show()
                    Log.d(AppConstants.TAG, "Banner ad loaded")
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Toast.makeText(context, "Banner failed to load.", Toast.LENGTH_SHORT).show()
                    Log.d(AppConstants.TAG, "Banner ad failed to load $adError")
                }
            }
        )
    }

}

