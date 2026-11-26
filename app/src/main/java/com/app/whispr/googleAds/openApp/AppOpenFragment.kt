package com.app.whispr.googleAds.openApp

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.preference.PreferenceManager
import com.app.whispr.databinding.FragmentAppOpenBinding
import com.app.whispr.googleAds.AdFragment
import androidx.core.content.edit

/** A simple [Fragment] subclass that loads an app open ad. */
class AppOpenFragment : AdFragment<FragmentAppOpenBinding>() {
    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentAppOpenBinding
        get() = FragmentAppOpenBinding::inflate

    // SharedPreferences instance.
    private val sharedPreferences by lazy {
        PreferenceManager.getDefaultSharedPreferences(requireActivity())
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        super.onCreateView(inflater, container, savedInstanceState)

        binding.showAppOpenAdAllStartsSwitch.isChecked =
            sharedPreferences.getBoolean(KEY_SHOW_APP_OPEN_AD_ON_ALL_STARTS, true)

        binding.showAppOpenAdAllStartsSwitch.setOnCheckedChangeListener { _, isChecked ->
            sharedPreferences.edit { putBoolean(KEY_SHOW_APP_OPEN_AD_ON_ALL_STARTS, isChecked) }
        }

        return binding.root
    }

    companion object {
        // Sample app open ad unit ID.
        const val AD_UNIT_ID = "ca-app-pub-3940256099942544/9257395921"

        // Constant for SharedPreferences.
        const val KEY_SHOW_APP_OPEN_AD_ON_ALL_STARTS = "show_app_open_ad_on_all_starts"
    }
}