package com.app.whispr

import android.os.Bundle
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.fragment.app.commit
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.android.billingclient.BuildConfig
import com.app.whispr.app.AppConstants
import com.app.whispr.app.WhisprApp
import com.app.whispr.data.AppStore
import com.app.whispr.databinding.ActivityMainBinding
import com.app.whispr.googleAds.AdPlacement
import com.app.whispr.googleAds.banner.BannerFragment
import com.app.whispr.googleAds.banner.CollapsibleBannerFragment
import com.app.whispr.googleAds.interstitial.InterstitialAdManager
import com.app.whispr.googleAds.openApp.AppOpenAdManager
import com.google.android.gms.ads.MobileAds
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesAreCompletedBy
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.fragmentContainer) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }


        val navHost = supportFragmentManager
            .findFragmentById(R.id.fragment_container) as NavHostFragment
        val navController = navHost.navController

        val startDestination = R.id.joinGroupFragment

        val graph = navController.navInflater
            .inflate(R.navigation.nav_graph)

        graph.setStartDestination(startDestination)
        navController.graph = graph

        binding.bottomNav.setupWithNavController(navController)

        val topLevel = setOf(
            R.id.joinGroupFragment,
            R.id.createGroupFragment
        )

        navController.addOnDestinationChangedListener { _, destination, _ ->
            val isTopLevel = destination.id in topLevel
            binding.bottomNav.isVisible = isTopLevel
            binding.bottomNav.isVisible = isTopLevel
        }
    }

    override fun onStart() {
        super.onStart()

        AppOpenAdManager.pollAndShowAd(this)
    }


}

