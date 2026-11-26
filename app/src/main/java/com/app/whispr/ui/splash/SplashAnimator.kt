package com.app.whispr.ui.splash

import android.graphics.drawable.Animatable
import android.os.Handler
import android.os.Looper
import android.view.animation.DecelerateInterpolator
import com.app.whispr.databinding.ActivitySplashBinding

class SplashAnimator(
    private val binding: ActivitySplashBinding,
    private val onComplete: () -> Unit
) {

    private val handler = Handler(Looper.getMainLooper())

    private var introDone = false

    private var adSettled = false

    private var completed = false

    private var started = false

    private var cancelled = false

    private val introFinished = Runnable {
        introDone = true
        completeIfReady()
    }

    fun start() {
        if (cancelled || started) return
        started = true
        (binding.clockArt.drawable as? Animatable)?.start()
        val rise = 12f * binding.root.resources.displayMetrics.density
        binding.tvAppName.translationY = rise
        binding.tvAppName.animate().alpha(1f).translationY(0f)
            .setStartDelay(150L).setDuration(550L).setInterpolator(DecelerateInterpolator()).start()
        binding.tvTagline.animate().alpha(1f)
            .setStartDelay(400L).setDuration(550L).setInterpolator(DecelerateInterpolator()).start()
        handler.postDelayed(introFinished, INTRO_MS)
    }

    fun releaseFinalStage() {
        adSettled = true
        completeIfReady()
    }

    private fun completeIfReady() {
        if (!cancelled && !completed && introDone && adSettled) {
            completed = true
            onComplete()
        }
    }

    fun cancel() {
        cancelled = true
        handler.removeCallbacks(introFinished)
        (binding.clockArt.drawable as? Animatable)?.stop()
        binding.tvAppName.animate().cancel()
        binding.tvTagline.animate().cancel()
    }


    private companion object {
        const val INTRO_MS = 1_900L
    }
}