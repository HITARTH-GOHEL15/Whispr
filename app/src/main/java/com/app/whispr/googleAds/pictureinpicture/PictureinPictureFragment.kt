package com.app.whispr.googleAds.pictureinpicture

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.app.whispr.databinding.FragmentPictureInPictureBinding
import com.app.whispr.googleAds.AdFragment
import com.google.android.libraries.ads.mobile.sdk.common.ExperimentalApi

class PictureInPictureFragment : AdFragment<FragmentPictureInPictureBinding>() {

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentPictureInPictureBinding
        get() = FragmentPictureInPictureBinding::inflate

    @OptIn(ExperimentalApi::class)
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        PictureInPictureAdManager.loadAd(
            activity = requireActivity()
        )
    }

    override fun onDestroyView() {
        PictureInPictureAdManager.destroyAd()
        super.onDestroyView()
    }
}