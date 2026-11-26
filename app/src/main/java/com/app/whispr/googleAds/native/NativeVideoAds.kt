package com.app.whispr.googleAds.native

import ads_mobile_sdk.na
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.lifecycleScope
import com.app.whispr.app.AppConstants
import com.app.whispr.databinding.FragmentNativeBinding
import com.app.whispr.databinding.NativeAdBinding
import com.app.whispr.googleAds.AdFragment
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.VideoController
import com.google.android.libraries.ads.mobile.sdk.common.VideoOptions
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoaderCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NativeVideoAds : AdFragment<FragmentNativeBinding>() {
    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentNativeBinding
        get() = FragmentNativeBinding::inflate

    private var lastNativeAd: NativeAd? = null
    private var customControls: CustomVideoControlsView? = null
    private var isUIEnabled = true

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        loadAd()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // Always call destroy() on ads on removal.
        destroyNativeAd()
    }

    private fun destroyNativeAd() {
        lastNativeAd?.destroy()
        lastNativeAd = null
    }

    private fun loadAd() {

        val adUnitId = VIDEO_AD_UNIT_ID
        val videoOptions: VideoOptions =
            VideoOptions.Builder().build()
        val adRequest =
            NativeAdRequest.Builder(adUnitId, listOf(NativeAd.NativeAdType.NATIVE))
                .setVideoOptions(videoOptions)
                .build()

        val adCallback =
            object : NativeAdLoaderCallback {
                override fun onNativeAdLoaded(nativeAd: NativeAd) {
                    Log.d(AppConstants.TAG, "Native ad loaded.")
                    runOnUiThread {
                        val currentBinding = safeBinding ?: run {
                            nativeAd.destroy()
                            return@runOnUiThread
                        }

                        currentBinding.nativeViewContainer.removeAllViews()

                        destroyNativeAd()

                        setEventCallback(nativeAd)
                        displayNativeAd(nativeAd)

                        lastNativeAd = nativeAd
                    }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    Log.e(AppConstants.TAG, "Native ad failed to load: $adError")
                    showToast("Ad failed to load.")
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

    private fun displayNativeAd(nativeAd: NativeAd) {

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

        val videoController = nativeAd.mediaContent.videoController
        if (videoController != null && nativeAd.mediaContent.hasVideoContent) {
            videoController.videoLifecycleCallbacks = getVideoCallbacks()
        }

    }

    private fun getVideoCallbacks(): VideoController.VideoLifecycleCallbacks {
        return object : VideoController.VideoLifecycleCallbacks {
            override fun onVideoStart() {
                customControls?.onVideoStart()
                super.onVideoStart()
            }

            override fun onVideoEnd() {
                customControls?.onVideoEnd()
                super.onVideoEnd()
            }

            override fun onVideoPause() {
                customControls?.onVideoPause()
                super.onVideoPause()
            }

            override fun onVideoPlay() {
                customControls?.onVideoPlay()
                super.onVideoPlay()
            }

            override fun onVideoMute(isMuted: Boolean) {
                customControls?.onVideoMute(isMuted)
                super.onVideoPlay()
            }
        }
    }



    private companion object {

        const val VIDEO_AD_UNIT_ID = "ca-app-pub-3940256099942544/1044960115"
    }
}