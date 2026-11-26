package com.app.whispr.googleAds.banner

import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.WindowMetrics
import com.app.whispr.app.AppConstants
import com.app.whispr.databinding.FragmentBannerBinding
import com.app.whispr.googleAds.AdFragment
import com.google.android.gms.ads.mediation.admob.AdMobAdapter
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdPreloader
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRefreshCallback
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.PreloadCallback
import com.google.android.libraries.ads.mobile.sdk.common.PreloadConfiguration
import com.google.android.libraries.ads.mobile.sdk.common.ResponseInfo

class CollapsibleBannerFragment : AdFragment<FragmentBannerBinding>() {

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentBannerBinding
        get() = FragmentBannerBinding::inflate

    private lateinit var adView: AdView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adView = binding.adView

        val adSize = AdSize.getLargeAnchoredAdaptiveBannerAdSize(requireContext(), 360)

        BannerPreloading.pollAndShowAd(requireActivity())

        loadCollapsibleBanner(adSize)

    }

    private fun loadCollapsibleBanner(adSize: AdSize) {

        val extras = Bundle()
        extras.putString("Collapsible", "bottom")

        val adRequest =
            BannerAdRequest.Builder(AD_UNIT_ID, adSize)
                .setGoogleExtrasBundle(extras)
                .build()

        adView.loadAd(
            adRequest,
            object : AdLoadCallback<BannerAd> {
                override fun onAdLoaded(ad: BannerAd) {
                    ad.adEventCallback =
                        object : BannerAdEventCallback {
                            override fun onAdImpression() {
                                Log.d(AppConstants.TAG, "Collapsible banner ad recorded an impression.")
                            }

                            override fun onAdClicked() {
                                Log.d(AppConstants.TAG, "Collapsible banner ad recorded a click.")
                            }
                        }
                    ad.bannerAdRefreshCallback =
                        object : BannerAdRefreshCallback {
                            override fun onAdRefreshed() {
                                showToast("Collapsible banner ad refreshed.")
                                Log.d(AppConstants.TAG, "Collapsible banner ad refreshed.")
                            }

                            override fun onAdFailedToRefresh(adError: LoadAdError) {
                                showToast("Collapsible banner ad failed to refresh.")
                                Log.w(AppConstants.TAG, "Collapsible banner ad failed to refresh: $adError")
                            }
                        }

                    showToast("Collapsible banner ad loaded.")
                    Log.d(AppConstants.TAG, "Collapsible banner ad loaded.")
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    showToast("Banner failed to load.")
                    Log.w(AppConstants.TAG, "Collapsible banner ad failed to load: $adError")
                }
            }
        )
    }

    override fun onDestroyView() {

        if(this::adView.isInitialized) {
            adView.destroy()
        }
        super.onDestroyView()
    }

    companion object {
        const val AD_UNIT_ID = "ca-app-pub-3940256099942544/9214589741"
    }
}