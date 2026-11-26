package com.app.whispr.googleAds.banner.inlinebanner

import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd

internal class BannerItem {

    lateinit var bannerAd: BannerAd

    fun isBannerAdInitialized() = ::bannerAd.isInitialized
}