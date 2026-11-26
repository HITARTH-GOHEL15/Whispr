package com.app.whispr.ui.join

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.R
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.commit
import androidx.navigation.fragment.findNavController
import com.app.whispr.databinding.FragmentJoinGroupBinding
import com.app.whispr.googleAds.AdPlacement
import com.app.whispr.googleAds.banner.BannerFragment
import com.app.whispr.googleAds.banner.CollapsibleBannerFragment
import com.app.whispr.googleAds.banner.inlinebanner.InlineBannerFragment
import com.app.whispr.googleAds.icon.IconAdFragment
import com.app.whispr.googleAds.interstitial.InterstitialAdManager
import com.app.whispr.googleAds.native.NativeFragment
import com.app.whispr.googleAds.openApp.AppOpenAdManager
import com.app.whispr.googleAds.pictureinpicture.PictureInPictureAdManager
import com.app.whispr.googleAds.pictureinpicture.PictureInPictureFragment
import com.app.whispr.ui.paywall.PlanChooserActivity
import com.app.whispr.ui.viewModel.WebSocketViewModel
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.common.ExperimentalApi
import com.google.android.libraries.ads.mobile.sdk.pip.PictureInPictureAdOptions
import com.google.android.libraries.ads.mobile.sdk.pip.PictureInPictureAdPosition
import com.google.android.libraries.ads.mobile.sdk.pip.PictureInPictureAdPresentationScope
import okhttp3.internal.platform.PlatformRegistry.applicationContext
import kotlin.to

class JoinGroupFragment : Fragment() {

    private var _binding: FragmentJoinGroupBinding? = null
    private val binding get() = _binding!!

    // Shared ViewModel instance with ChatFragment
    private val viewModel: WebSocketViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentJoinGroupBinding.inflate(
            inflater,
            container,
            false
        )
        return binding.root
    }

    @OptIn(ExperimentalApi::class)
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupJoinButton()
        AdPlacement.KeepInFirstViewport(binding.scroll, binding.bannerAdContainer)

        if(savedInstanceState == null) {
            childFragmentManager.commit {
                setReorderingAllowed(true)
                replace(binding.bannerAdContainer.id, CollapsibleBannerFragment())
            }
        }

        if(savedInstanceState == null) {
            childFragmentManager.commit {
                setReorderingAllowed(true)
                replace(binding.pipAd.id, PictureInPictureFragment())
            }
        }

    }



    private fun setupJoinButton() {
        binding.btnJoinChat.setOnClickListener {

            val groupSlug = binding.etGroupName.text.toString().trim()
            val email = binding.etGroupEmail.text.toString().trim()
            val displayName = binding.etDisplayName.text.toString().trim()

            if (groupSlug.isBlank()) {
                binding.etGroupName.error = "Enter group name or slug"
                return@setOnClickListener
            }

            if (email.isBlank()) {
                binding.etGroupEmail.error = "Enter your email"
                return@setOnClickListener
            }

            if (displayName.isBlank()) {
                binding.etDisplayName.error = "Enter your display name"
                return@setOnClickListener
            }

            val bundle = bundleOf(
                "groupName" to groupSlug,
                "groupSlug" to groupSlug,
                "email" to email,
                "displayName" to displayName
            )

            // Connect to selected room
            viewModel.connectToRoom(
                room = groupSlug,
                email = email
            )

            InterstitialAdManager.showAd(requireActivity()) {

                if (!isAdded || _binding == null) return@showAd

                findNavController().navigate(
                    com.app.whispr.R.id.action_joinGroupFragment_to_chatFragment,
                    bundle
                )
            }

        }
    }

    override fun onStart() {
        super.onStart()
        AppOpenAdManager.startPreloadingWithCallback()
        AppOpenAdManager.pollAndShowAd(requireActivity())
    }



    override fun onDestroyView() {
        PictureInPictureAdManager.destroyAd()
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val AD_UNIT_ID = "/21775744923/example/api-demo/ad-sizes"
    }

}
