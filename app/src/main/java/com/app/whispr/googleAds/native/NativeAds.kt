package com.app.whispr.googleAds.native


import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.app.whispr.app.AppConstants
import com.app.whispr.databinding.FragmentNativeBinding
import com.app.whispr.databinding.NativeAdBinding
import com.app.whispr.googleAds.AdFragment
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.PreloadCallback
import com.google.android.libraries.ads.mobile.sdk.common.PreloadConfiguration
import com.google.android.libraries.ads.mobile.sdk.common.ResponseInfo
import com.google.android.libraries.ads.mobile.sdk.common.VideoOptions
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoadResult
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoaderCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdPreloader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NativeFragment : AdFragment<FragmentNativeBinding>() {
    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentNativeBinding
        get() = FragmentNativeBinding::inflate

    private var lastNativeAd: NativeAd? =  null

    private var isUIEnabled = true

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        loadAd()
    }

    override fun onStart() {
        super.onStart()

    }

    override fun onDestroyView() {
        destroyNativeAd()
        super.onDestroyView()
        // Always call destroy() on ads on removal.
    }

    private fun destroyNativeAd() {
        if (lastNativeAd != null) {
            lastNativeAd?.destroy()
            lastNativeAd = null
        }
    }

    private fun loadAd() {
        setUIEnabled(false)
        val adUnitId = IMAGE_AD_UNIT_ID
        val adRequest =
            NativeAdRequest.Builder(adUnitId, listOf(NativeAd.NativeAdType.NATIVE))
                .build()

        //callback to handle successful ad loading or failed ad loading.
        val adCallback =
            object : NativeAdLoaderCallback {
                override fun onNativeAdLoaded(nativeAd: NativeAd) {
                    Log.d(AppConstants.TAG, "Native ad loaded.")
                    CoroutineScope(Dispatchers.Main).launch {
                        binding.nativeViewContainer.removeAllViews()
                        destroyNativeAd()
                        setEventCallback(nativeAd)
                        displayNativeAd(nativeAd)
                        lastNativeAd = nativeAd
                        setUIEnabled(true)
                    }
                }



                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Log.e(AppConstants.TAG, "Native ad failed to load: $adError")
                    showToast("Ad failed to load.")
                    setUIEnabled(true)
                }
            }

        NativeAdLoader.load(adRequest, adCallback)
    }
    private fun setEventCallback(nativeAd: NativeAd) {
        nativeAd.adEventCallback =
            object : NativeAdEventCallback {
                override fun onAdShowedFullScreenContent() {
                    Log.d(AppConstants.TAG, "Native ad showed full screen content.")
                }

                override fun onAdDismissedFullScreenContent() {
                    Log.d(AppConstants.TAG, "Native ad dismissed full screen content.")
                }

                override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) {
                    Log.d(AppConstants.TAG, "Native ad failed to show full screen content with error: $fullScreenContentError")
                }

                override fun onAdImpression() {
                    Log.d(AppConstants.TAG, "Native ad recorded an impression.")
                }

                override fun onAdClicked() {
                    Log.d(AppConstants.TAG, "Native ad recorded a click.")
                }
            }
    }

    fun displayNativeAd(nativeAd: NativeAd) {
        val nativeAdBinding = NativeAdBinding.inflate(layoutInflater)
        binding.nativeViewContainer.addView(nativeAdBinding.root)

        val nativeAdView = nativeAdBinding.root
        nativeAdView.advertiserView = nativeAdBinding.adAdvertiser
        nativeAdView.bodyView = nativeAdBinding.adBody
        nativeAdView.callToActionView = nativeAdBinding.adCallToAction
        nativeAdView.headlineView = nativeAdBinding.adHeadline
        nativeAdView.iconView = nativeAdBinding.adIcon
        nativeAdView.priceView = nativeAdBinding.adPrice
        nativeAdView.starRatingView = nativeAdBinding.adStars
        nativeAdView.storeView = nativeAdBinding.adStore

        // Set the view element with the native ad assets.
        nativeAdBinding.adAdvertiser.text = nativeAd.advertiser
        nativeAdBinding.adBody.text = nativeAd.body
        nativeAdBinding.adCallToAction.text = nativeAd.callToAction
        nativeAdBinding.adHeadline.text = nativeAd.headline
        nativeAdBinding.adIcon.setImageDrawable(nativeAd.icon?.drawable)
        nativeAdBinding.adPrice.text = nativeAd.price
        nativeAd.starRating?.toFloat().also { value ->
            if (value != null) {
                nativeAdBinding.adStars.rating = value
            }
        }
        nativeAdBinding.adStore.text = nativeAd.store

        // Hide views for assets that don't have data.
        nativeAdBinding.adAdvertiser.visibility =
            if (nativeAd.advertiser == null) View.INVISIBLE else View.VISIBLE
        nativeAdBinding.adIcon.visibility = if (nativeAd.icon == null) View.INVISIBLE else View.VISIBLE
        nativeAdBinding.adPrice.visibility =
            if (nativeAd.price == null) View.INVISIBLE else View.VISIBLE
        nativeAdBinding.adStars.visibility =
            if (nativeAd.starRating == null) View.INVISIBLE else View.VISIBLE
        nativeAdBinding.adStore.visibility =
            if (nativeAd.store == null) View.INVISIBLE else View.VISIBLE

        nativeAdView.registerNativeAd(nativeAd, nativeAdBinding.adMedia)
    }
    private fun setUIEnabled(enableUI: Boolean) {
        isUIEnabled = enableUI
    }


    private companion object {
        const val IMAGE_AD_UNIT_ID = "ca-app-pub-3940256099942544/2247696110"

        const val VIDEO_AD_UNIT_ID = "ca-app-pub-3940256099942544/1044960115"
    }
}