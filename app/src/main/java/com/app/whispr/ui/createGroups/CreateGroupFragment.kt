package com.app.whispr.ui.createGroups

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.annotation.Dimension
import androidx.browser.customtabs.CustomTabsCallback
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.browser.customtabs.CustomTabsServiceConnection
import androidx.browser.customtabs.CustomTabsSession
import androidx.core.net.toUri
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.app.whispr.R
import com.app.whispr.app.AppConstants
import com.app.whispr.databinding.FragmentCreateGroupBinding
import com.app.whispr.googleAds.AdPlacement
import com.app.whispr.googleAds.native.NativeFragment
import com.app.whispr.googleAds.native.NativeVideoAds
import com.app.whispr.googleAds.native.SmallNativeFragment
import com.app.whispr.ui.viewModel.RestApiViewModel
import com.example.nextgenexample.swipeableinterstitial.SwipeableInterstitialFragment
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.net.MalformedURLException
import java.net.URL

@AndroidEntryPoint
class CreateGroupFragment : Fragment() {

    private var _binding: FragmentCreateGroupBinding? = null
    private val binding get() = _binding!!

    private val viewModel: RestApiViewModel by viewModels()

    private var customTabsClient: CustomTabsClient? = null

    private var customTabsSession: CustomTabsSession? = null

    private lateinit var webView: WebView


    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCreateGroupBinding.inflate(
            inflater,
            container,
            false
        )

       return binding.root

    }

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        setupCreateButton()
        observeCreateGroupState()

        webView = binding.webView

        if(savedInstanceState == null) {
            childFragmentManager.commit {
                setReorderingAllowed(true)
                replace(binding.nativeAdContainer.id, SmallNativeFragment())
            }
        }

        AdPlacement.KeepInFirstViewport(
            binding.scroll,
            binding.nativeAdContainer
        )


    }


    private fun setupCreateButton() {

        binding.btnCreate.setOnClickListener {

            val name = binding.etGroupName.text.toString().trim()
            val email = binding.etEmail.text.toString().trim()
            val description = binding.etDescription.text.toString().trim()
            val slug = binding.etGroupSlug.text.toString().trim()

            if (name.isBlank()) {
                binding.etGroupName.error = "Enter group name"
                return@setOnClickListener
            }

            if (email.isBlank()) {
                binding.etEmail.error = "Enter email"
                return@setOnClickListener
            }

            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                binding.etEmail.error = "Enter a valid email"
                return@setOnClickListener
            }

            if (slug.isBlank()) {
                binding.etGroupSlug.error = "Enter group slug"
                return@setOnClickListener
            }

            launchCustomTab()

            viewModel.createGroup(
                name = name,
                email = email,
                description = description,
                slug = slug
            )

            findNavController().navigate(
                R.id.action_createGroupFragment_to_chatFragment,
                bundleOf(
                    "groupName" to name,
                    "groupSlug" to slug,
                    "email" to email
                )
            )
        }
    }


    private fun observeCreateGroupState() {

        viewLifecycleOwner.lifecycleScope.launch {

            viewLifecycleOwner.repeatOnLifecycle(
                Lifecycle.State.STARTED
            ) {

                viewModel.uiState.collect { state ->

                    when {
                        state.isLoading -> {
                            binding.btnCreate.isEnabled = false
                        }

                        state.error != null -> {
                            binding.btnCreate.isEnabled = true

                            Toast.makeText(
                                requireContext(),
                                state.error.errorMessage
                                    ?: "Group creation failed",
                                Toast.LENGTH_LONG
                            ).show()
                        }

                        state.success -> {
                            binding.btnCreate.isEnabled = true

                            Toast.makeText(
                                requireContext(),
                                "Group created successfully",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            }
        }
    }

    // Web View Ads implementation
    private fun launchWebView() {
        webView.visibility = View.VISIBLE

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        MobileAds.registerWebView(webView)

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url ?: return false
                if (url.host == null) return false

                val scheme = url.scheme
                if (scheme != null && scheme != "http" && scheme != "https") {
                    try {
                        requireContext().startActivity(Intent(Intent.ACTION_VIEW, url))
                    } catch (exception: ActivityNotFoundException) {
                        Toast.makeText(
                            requireContext(),
                            "Failed to load URL with scheme: $scheme",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    return true
                }

                // Allow subframe loads and automatic (non-user-gesture) redirects inside WebView
                if (!request.isForMainFrame || !request.hasGesture()) {
                    return false
                }

                val currentUrl = view.url ?: WEB_VIEW_URL
                val currentDomain = try {
                    URL(currentUrl).host
                } catch (e: MalformedURLException) {
                    null
                }

                if (currentDomain == url.host) {
                    return false
                }

                CustomTabsIntent.Builder().build().launchUrl(requireContext(), url)
                return true
            }
        }

        webView.loadUrl(WEB_VIEW_URL)
    }


    private fun launchCustomTab() {
        // Get the default browser package name, this will be null if
        // the default browser does not provide a CustomTabsService.
        val packageName = CustomTabsClient.getPackageName(requireContext(), null)
            ?: // Do nothing as service connection is not supported.
            return

        // Listen for events from the CustomTabsSession delegated by the Google Mobile Ads SDK.
        val customTabsCallback =
            object : CustomTabsCallback() {
                override fun onNavigationEvent(navigationEvent: Int, extras: Bundle?) {
                    // Called when a navigation event happens.
                    Log.i(AppConstants.TAG, "onNavigationEvent: $navigationEvent")
                }

                override fun onMessageChannelReady(extras: Bundle?) {
                    // Called when the channel is ready for sending and receiving messages on both
                    // ends. This frequently happens, such as each time the SDK requests a
                    // new channel.
                    Log.i(AppConstants.TAG, "onMessageChannelReady")
                }

                override fun onPostMessage(message: String, extras: Bundle?) {
                    // Called when a tab controlled by this CustomTabsSession has sent a postMessage.
                    Log.i(AppConstants.TAG, "onPostMessage: $message")
                }

                override fun onRelationshipValidationResult(
                    relation: Int,
                    requestedOrigin: Uri,
                    result: Boolean,
                    extras: Bundle?,
                ) {
                    // Called when a relationship validation result is available.
                    Log.i(AppConstants.TAG, "onRelationshipValidationResult: $result")
                }

                override fun onActivityResized(
                    @Dimension(unit = 1) height: Int,
                    @Dimension(unit = 1) width: Int,
                    extras: Bundle,
                ) {
                    // Called when the tab is resized.
                    Log.i(AppConstants.TAG, "onActivityResized")
                }
            }

        val connection =
            object : CustomTabsServiceConnection() {
                override fun onCustomTabsServiceConnected(name: ComponentName, client: CustomTabsClient) {
                    customTabsClient = client

                    // Warm up the browser process.
                    customTabsClient?.warmup(0L)

                    // Create a new browser session using the Google Mobile Ads SDK.
                    customTabsSession =
                        MobileAds.registerCustomTabsSession(
                            client,
                            // Checks the "Digital Asset Link" to connect the postMessage channel.
                            ORIGIN,
                            // Optional parameter to receive the delegated callbacks.
                            customTabsCallback,
                        )

                    // Create a new browser session if the Google Mobile Ads SDK is
                    // unable to create one.
                    if (customTabsSession == null) {
                        customTabsSession = client.newSession(customTabsCallback)
                    }

                    // Pass the custom tabs session into the intent.
                    val customTabsIntent = CustomTabsIntent.Builder(customTabsSession).build()
                    customTabsIntent.launchUrl(requireContext(), CUSTOM_TABS_URL.toUri())
                }

                override fun onServiceDisconnected(componentName: ComponentName) {
                    // Remove the custom tabs client and custom tabs session.
                    customTabsClient = null
                    customTabsSession = null
                }
            }

        CustomTabsClient.bindCustomTabsService(requireContext(), packageName, connection)
    }


    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val WEB_VIEW_URL = "https://google.github.io/webview-ads/test/#api-for-ads-tests"

        const val CUSTOM_TABS_URL = "https://google.github.io/webview-ads/test/?browser=cct"

        const val ORIGIN = "https://www.google.com"
    }
}