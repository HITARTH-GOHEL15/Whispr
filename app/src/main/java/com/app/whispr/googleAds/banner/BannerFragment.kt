package com.app.whispr.googleAds.banner

import ads_mobile_sdk.ad
import ads_mobile_sdk.el
import android.app.Activity
import android.content.ContextWrapper
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.app.whispr.app.AppConstants
import com.app.whispr.databinding.FragmentBannerBinding
import com.app.whispr.googleAds.AdFragment
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRefreshCallback
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError


class BannerFragment : AdFragment<FragmentBannerBinding>() {

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentBannerBinding
        get() = FragmentBannerBinding::inflate
     private lateinit var adView: AdView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adView = binding.adView


       val adSize = AdSize.getLargeAnchoredAdaptiveBannerAdSize(requireContext(), adWith)


        loadAd(adSize)

    }

    fun loadAd(adSize: AdSize) {
        adView.loadAd(
            BannerAdRequest.Builder(AD_UNIT_ID, adSize).build(),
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
                                showToast("Banner ad refreshed.")
                                Log.d(AppConstants.TAG, "Banner ad refreshed.")
                            }

                            override fun onAdFailedToRefresh(adError: LoadAdError) {
                                showToast("Banner ad failed to refresh.")
                                Log.w(AppConstants.TAG, "Banner ad failed to refresh: $adError")
                            }
                        }

                    showToast("Banner ad loaded.")
                    Log.d(AppConstants.TAG, "Banner ad loaded.")
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    showToast("Banner failed to load.")
                    Log.w(AppConstants.TAG, "Banner ad failed to load: $adError")
                }
            }
        )
    }

    private val adWith: Int
        get() {
            val displayMetrics = resources.displayMetrics
            val adWidthPixels = displayMetrics.widthPixels
            val density = displayMetrics.density
            return (adWidthPixels / density).toInt()
        }

    override fun onDestroyView() {
        if (this::adView.isInitialized) {
            adView.destroy()
        }
        super.onDestroyView()
    }

    companion object {
        private const val AD_UNIT_ID = "ca-app-pub-3940256099942544/9214589741"
    }

}