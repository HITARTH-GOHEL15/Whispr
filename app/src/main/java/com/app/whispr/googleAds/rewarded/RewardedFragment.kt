
package com.app.whispr.googleAds.rewarded

import android.os.Bundle
import android.os.CountDownTimer
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup

import com.app.whispr.R
import com.app.whispr.app.AppConstants
import com.app.whispr.databinding.FragmentRewardedBinding
import com.app.whispr.googleAds.AdFragment
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAd
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardedAdEventCallback

class RewardedFragment : AdFragment<FragmentRewardedBinding>() {

    override val bindingInflater:
                (LayoutInflater, ViewGroup?, Boolean) -> FragmentRewardedBinding
        get() = FragmentRewardedBinding::inflate

    private var rewardedAd: RewardedAd? = null

    private var isAdLoading = false
    private var isAdShowing = false
    private var rewardEarned = false

    private var countDownTimer: CountDownTimer? = null

    private var gamePaused = false
    private var gameOver = false

    private var timerMilliseconds = GAME_LENGTH_MILLISECONDS
    private var coinCount = 0

    // ---------------------------------------------------------
    // LIFECYCLE
    // ---------------------------------------------------------

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?
    ) {
        super.onViewCreated(view, savedInstanceState)

        setupListeners()
        startGame()
        loadRewardedAd()
        updateUI()
    }

    private fun setupListeners() {

        binding.playAgainButton.setOnClickListener {
            startGame()
        }

        binding.watchVideoButton.setOnClickListener {
            showRewardedAd()
        }
    }

    // ---------------------------------------------------------
    // MAIN THREAD HELPER
    // ---------------------------------------------------------

    private fun runOnMainThread(action: () -> Unit) {

        val currentActivity = activity ?: return

        if (currentActivity.isFinishing || currentActivity.isDestroyed) return

        currentActivity.runOnUiThread {
            if (!isAdded || view == null) return@runOnUiThread
            action()
        }
    }

    // ---------------------------------------------------------
    // LOAD AD
    // ---------------------------------------------------------

    private fun loadRewardedAd() {

        if (isAdLoading || rewardedAd != null || isAdShowing) return

        isAdLoading = true
        updateUI()

        val adRequest = AdRequest.Builder(AD_UNIT_ID).build()

        RewardedAd.load(
            adRequest,
            object : AdLoadCallback<RewardedAd> {

                override fun onAdLoaded(ad: RewardedAd) {

                    runOnMainThread {

                        Log.d(
                            AppConstants.TAG,
                            "Rewarded ad loaded successfully"
                        )

                        rewardedAd = ad
                        isAdLoading = false

                        updateUI()
                    }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {

                    runOnMainThread {

                        Log.e(
                            AppConstants.TAG,
                            "Rewarded ad failed: ${adError.message}"
                        )

                        rewardedAd = null
                        isAdLoading = false

                        updateUI()
                    }
                }
            }
        )
    }

    // ---------------------------------------------------------
    // SHOW AD
    // ---------------------------------------------------------

    private fun showRewardedAd() {

        if (isAdShowing) return

        val ad = rewardedAd

        if (ad == null) {

            showToast(
                if (isAdLoading) {
                    "Ad is loading. Please wait."
                } else {
                    "Ad unavailable. Try again."
                }
            )

            if (!isAdLoading) loadRewardedAd()

            return
        }

        rewardedAd = null
        isAdShowing = true
        rewardEarned = false

        // Pause timer while ad is playing.
        if (!gameOver && !gamePaused) {
            countDownTimer?.cancel()
            gamePaused = true
        }

        updateUI()

        ad.adEventCallback =
            object : RewardedAdEventCallback {

                override fun onAdShowedFullScreenContent() {
                    Log.d(AppConstants.TAG, "Rewarded ad shown")
                }

                override fun onAdImpression() {
                    Log.d(AppConstants.TAG, "Rewarded ad impression")
                }

                override fun onAdClicked() {
                    Log.d(AppConstants.TAG, "Rewarded ad clicked")
                }

                override fun onAdDismissedFullScreenContent() {

                    runOnMainThread {

                        Log.d(
                            AppConstants.TAG,
                            "Rewarded ad dismissed"
                        )

                        isAdShowing = false

                        if (!gameOver && gamePaused) {
                            resumeGame()
                        }

                        updateUI()
                        loadRewardedAd()
                    }
                }

                override fun onAdFailedToShowFullScreenContent(
                    error: FullScreenContentError
                ) {

                    runOnMainThread {

                        Log.e(
                            AppConstants.TAG,
                            "Rewarded ad failed to show: ${error.message}"
                        )

                        isAdShowing = false

                        if (!gameOver && gamePaused) {
                            resumeGame()
                        }

                        updateUI()
                        loadRewardedAd()
                    }
                }

                override fun onAdPaid(value: AdValue) {

                    Log.d(
                        AppConstants.TAG,
                        "Ad revenue: ${value.valueMicros} ${value.currencyCode}"
                    )
                }
            }

        try {

            ad.show(requireActivity()) { reward ->

                runOnMainThread {

                    if (rewardEarned) return@runOnMainThread

                    rewardEarned = true

                    Log.d(
                        AppConstants.TAG,
                        "Reward earned: ${reward.amount} ${reward.type}"
                    )

                    addCoins(reward.amount)

                    showToast(
                        "You earned ${reward.amount} ${reward.type}!"
                    )
                }
            }

        } catch (exception: Exception) {

            Log.e(
                AppConstants.TAG,
                "Error showing rewarded ad",
                exception
            )

            isAdShowing = false

            if (!gameOver && gamePaused) {
                resumeGame()
            }

            updateUI()
            loadRewardedAd()
        }
    }

    // ---------------------------------------------------------
    // UI
    // ---------------------------------------------------------

    private fun updateUI() {

        runOnMainThread {

            binding.coins.text =
                getString(R.string.coins, coinCount)

            binding.txtStatus.text = when {
                rewardedAd != null -> getString(R.string.available)
                isAdLoading -> getString(R.string.loading_ad)
                else -> getString(R.string.exhausted)
            }

            binding.watchVideoButton.isEnabled =
                rewardedAd != null && !isAdShowing

            binding.watchVideoButton.text = when {
                isAdShowing -> getString(R.string.ad_showing)
                isAdLoading -> getString(R.string.loading_ad)
                rewardedAd != null -> getString(R.string.watch_video)
                else -> getString(R.string.retry_ad)
            }
        }
    }

    // ---------------------------------------------------------
    // REWARD
    // ---------------------------------------------------------

    private fun addCoins(amount: Int) {

        runOnMainThread {

            coinCount += amount

            binding.coins.text =
                getString(R.string.coins, coinCount)

            updateUI()
        }
    }

    // ---------------------------------------------------------
    // TIMER
    // ---------------------------------------------------------

    private fun createTimer(milliseconds: Long) {

        countDownTimer?.cancel()

        countDownTimer = object : CountDownTimer(
            milliseconds,
            COUNTDOWN_INTERVAL
        ) {

            override fun onTick(millisUntilFinished: Long) {

                timerMilliseconds = millisUntilFinished

                val seconds = (millisUntilFinished + 999) / 1000

                binding.timer.text =
                    getString(R.string.seconds_left, seconds)
            }

            override fun onFinish() {

                gameOver = true
                gamePaused = false
                timerMilliseconds = 0L

                binding.timer.text =
                    getString(R.string.you_lose)

                addCoins(GAME_OVER_REWARD)

                binding.playAgainButton.visibility =
                    View.VISIBLE

                updateUI()
            }
        }

        countDownTimer?.start()
    }

    // ---------------------------------------------------------
    // GAME
    // ---------------------------------------------------------

    private fun startGame() {

        countDownTimer?.cancel()

        gameOver = false
        gamePaused = false

        timerMilliseconds = GAME_LENGTH_MILLISECONDS

        binding.playAgainButton.visibility =
            View.INVISIBLE

        createTimer(GAME_LENGTH_MILLISECONDS)

        updateUI()
    }

    private fun pauseGame() {

        if (gameOver || gamePaused || isAdShowing) return

        countDownTimer?.cancel()
        gamePaused = true
    }

    private fun resumeGame() {

        if (gameOver || !gamePaused || isAdShowing) return

        gamePaused = false

        createTimer(timerMilliseconds)
    }

    // ---------------------------------------------------------
    // LIFECYCLE
    // ---------------------------------------------------------

    override fun onResume() {
        super.onResume()

        if (!gameOver && gamePaused && !isAdShowing) {
            resumeGame()
        }

        updateUI()
    }

    override fun onPause() {

        pauseGame()

        super.onPause()
    }

    override fun onDestroyView() {

        countDownTimer?.cancel()
        countDownTimer = null

        rewardedAd = null
        isAdLoading = false
        isAdShowing = false

        super.onDestroyView()
    }

    // ---------------------------------------------------------
    // CONSTANTS
    // ---------------------------------------------------------

    private companion object {

        const val COUNTDOWN_INTERVAL = 50L
        const val GAME_LENGTH_MILLISECONDS = 5000L
        const val GAME_OVER_REWARD = 1

        const val AD_UNIT_ID =
            "ca-app-pub-3940256099942544/5224354917"
    }
}
