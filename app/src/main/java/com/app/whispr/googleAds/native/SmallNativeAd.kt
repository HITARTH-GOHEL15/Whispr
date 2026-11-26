package com.app.whispr.googleAds.native


import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RatingBar
import android.widget.TextView
import android.widget.ViewAnimator
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.app.whispr.R
import com.app.whispr.app.AppConstants
import com.app.whispr.databinding.FragmentNativeBinding
import com.app.whispr.databinding.SmallNativeAdBinding
import com.app.whispr.googleAds.AdFragment
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.PreloadCallback
import com.google.android.libraries.ads.mobile.sdk.common.PreloadConfiguration
import com.google.android.libraries.ads.mobile.sdk.common.ResponseInfo
import com.google.android.libraries.ads.mobile.sdk.common.VideoOptions
import com.google.android.libraries.ads.mobile.sdk.nativead.MediaView
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdEventCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoadResult
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoaderCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdPreloader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdRequest
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmallNativeFragment : AdFragment<FragmentNativeBinding>() {
    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentNativeBinding
        get() = FragmentNativeBinding::inflate

    private var lastNativeAd: NativeAd? =  null

    private var isUIEnabled = true

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        startPreloadingWithCallback()
        loadAd()
        pollAndShowAd()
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

        setUIEnabled(false)

        // Show loading state
        binding.nativeViewContainer.removeAllViews()

        val adRequest = NativeAdRequest.Builder(
            IMAGE_AD_UNIT_ID,
            listOf(NativeAd.NativeAdType.NATIVE)
        ).build()

        val adCallback = object : NativeAdLoaderCallback {

            override fun onNativeAdLoaded(nativeAd: NativeAd) {

                Log.d(AppConstants.TAG, "Native ad loaded.")

                viewLifecycleOwner.lifecycleScope.launch {

                    // Destroy previous ad
                    destroyNativeAd()

                    // Store newly loaded ad
                    lastNativeAd = nativeAd

                    // Set ad event callbacks
                    setEventCallback(nativeAd)




                    // Display native ad
                    displayNativeAd(nativeAd)

                    setUIEnabled(true)
                }
            }

            override fun onAdFailedToLoad(adError: LoadAdError) {

                Log.e(
                    AppConstants.TAG,
                    "Native ad failed to load: $adError"
                )

                viewLifecycleOwner.lifecycleScope.launch {
                    setUIEnabled(true)

                    showToast("Ad failed to load.")
                }
            }
        }

        NativeAdLoader.load(adRequest, adCallback)
    }

    fun startPreloadingWithCallback() {
        val preloadCallback =
            object : PreloadCallback {
                override fun onAdFailedToPreload(preloadId: String, adError: LoadAdError) {
                    Log.i(AppConstants.TAG, ("Native preload ad failed to load with error:" + adError.message))
                }

                override fun onAdsExhausted(preloadId: String) {
                    Log.i(AppConstants.TAG, "Native preload ad is not available")
                }

                override fun onAdPreloaded(preloadId: String, responseInfo: ResponseInfo) {
                    Log.i(AppConstants.TAG, "Native preload ad is available.")
                }

            }
        val videoOptions: VideoOptions = VideoOptions.Builder().setStartMuted(true).build()
        val adRequest =
            NativeAdRequest
                .Builder(IMAGE_AD_UNIT_ID, listOf(NativeAd.NativeAdType.NATIVE))
                .setVideoOptions(videoOptions)
                .build()
        val preload = PreloadConfiguration(adRequest)
        NativeAdPreloader.start(IMAGE_AD_UNIT_ID, preload, preloadCallback)
    }

    private fun pollAndShowAd() {
        val result = NativeAdPreloader.pollAd(IMAGE_AD_UNIT_ID)

        if(result is NativeAdLoadResult.NativeAdSuccess) {
            destroyNativeAd()
            val nativeAd = result.ad

            nativeAd.apply {
                Log.d(AppConstants.TAG, "Banner ad response info: ${nativeAd.getResponseInfo()}")
                this.adEventCallback =
                    object : NativeAdEventCallback {
                        override fun onAdImpression() {
                            Log.d(AppConstants.TAG, "App Open ad recorded an impression.")
                        }

                        override fun onAdPaid(value: AdValue) {
                            Log.d(AppConstants.TAG, "Native ad onPaidEvent: ${value.valueMicros} ${value.currencyCode}")
                        }
                    }

                displayNativeAd(nativeAd)
                lastNativeAd = nativeAd
            }
        }
    }


    private fun displayNativeAd(nativeAd: NativeAd) {

        val nativeAdBinding = SmallNativeAdBinding.inflate(layoutInflater)

        binding.nativeViewContainer.removeAllViews()
        binding.nativeViewContainer.addView(nativeAdBinding.root)

        val nativeAdView = nativeAdBinding.nativeAdView

        // Register native ad assets
        nativeAdView.headlineView = nativeAdBinding.adHeadline
        nativeAdView.bodyView = nativeAdBinding.adBody
        nativeAdView.callToActionView = nativeAdBinding.adCallToAction
        nativeAdView.iconView = nativeAdBinding.adAppIcon
        nativeAdView.advertiserView = nativeAdBinding.adAdvertiser
        nativeAdView.starRatingView = nativeAdBinding.adStars

        // Headline
        nativeAdBinding.adHeadline.text = nativeAd.headline

        // Body
        if (nativeAd.body.isNullOrEmpty()) {
            nativeAdBinding.adBody.visibility = View.GONE
        } else {
            nativeAdBinding.adBody.text = nativeAd.body
            nativeAdBinding.adBody.visibility = View.VISIBLE
        }

        // CTA
        if (nativeAd.callToAction.isNullOrEmpty()) {
            nativeAdBinding.adCallToAction.visibility = View.GONE
        } else {
            nativeAdBinding.adCallToAction.text = nativeAd.callToAction
            nativeAdBinding.adCallToAction.visibility = View.VISIBLE
        }

        // App icon
        if (nativeAd.icon?.drawable != null) {
            nativeAdBinding.adAppIcon.setImageDrawable(nativeAd.icon?.drawable)
            nativeAdBinding.adAppIcon.visibility = View.VISIBLE
        } else {
            nativeAdBinding.adAppIcon.visibility = View.GONE
        }

        // Advertiser
        if (nativeAd.advertiser.isNullOrEmpty()) {
            nativeAdBinding.adAdvertiser.visibility = View.GONE
        } else {
            nativeAdBinding.adAdvertiser.text = nativeAd.advertiser
            nativeAdBinding.adAdvertiser.visibility = View.VISIBLE
        }

        // Rating
        if (nativeAd.starRating != null) {
            nativeAdBinding.adStars.rating = nativeAd.starRating!!.toFloat()
            nativeAdBinding.adStars.visibility = View.VISIBLE
        } else {
            nativeAdBinding.adStars.visibility = View.GONE
        }

        // Register the native ad
        nativeAdView.registerNativeAd(nativeAd, null)

        nativeAdBinding.root.displayedChild = 1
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



    private fun setUIEnabled(enableUI: Boolean) {
        isUIEnabled = enableUI
    }


    private companion object {
        const val IMAGE_AD_UNIT_ID = "ca-app-pub-3940256099942544/2247696110"
    }

}