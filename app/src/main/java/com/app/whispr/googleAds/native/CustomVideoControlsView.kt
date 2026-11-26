package com.app.whispr.googleAds.native

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import com.app.whispr.R
import com.app.whispr.databinding.CustomVideoControlsBinding
import com.google.android.libraries.ads.mobile.sdk.common.VideoController
import com.google.android.libraries.ads.mobile.sdk.nativead.MediaContent

/**
 * This view represents the status of a video controller and also displays custom controls for the
 * video controller when appropriate.
 */
class CustomVideoControlsView
@JvmOverloads
constructor(context: Context, attrs: AttributeSet? = null, defStyle: Int = 0) :
    LinearLayout(context, attrs, defStyle), VideoController.VideoLifecycleCallbacks {
    private val playButton: ImageButton
    private val muteButton: ImageButton
    private val controlsView: View
    private var isVideoPlaying: Boolean = true

    init {
        val binding = CustomVideoControlsBinding.inflate(LayoutInflater.from(context), this, true)
        playButton = binding.btnPlay
        muteButton = binding.btnMute
        controlsView = binding.videoControls
        controlsView.visibility = View.GONE
    }

    fun destroy() {
        controlsView.visibility = View.GONE
    }

    /*
     * Sets up the custom controls view with the provided VideoController
     * and mute state, video lifecycle callbacks.
     */
    fun initialize(mediaContent: MediaContent?, muted: Boolean) {
        controlsView.visibility = View.GONE
        val videoController = mediaContent?.videoController
        if (
            mediaContent != null && videoController != null && videoController.isCustomControlsEnabled
        ) {
            controlsView.visibility = View.VISIBLE
            onVideoMute(muted)
            muteButton.setOnClickListener { videoController.mute(!videoController.isMuted) }
            playButton.setOnClickListener {
                if (isVideoPlaying) {
                    videoController.pause()
                } else {
                    videoController.play()
                }
            }
        }
    }

    override fun onVideoMute(muted: Boolean) {
        val muteResource = if (muted) R.drawable.volume_up_24dp_e3e3e3_fill0_wght400_grad0_opsz24 else R.drawable.volume_off_24dp_e3e3e3_fill0_wght400_grad0_opsz24
        muteButton.setImageResource(muteResource)
        super.onVideoMute(muted)
    }

    override fun onVideoPause() {
        playButton.setImageResource(R.drawable.play_arrow_24dp_e3e3e3_fill0_wght400_grad0_opsz24)
        isVideoPlaying = false
        super.onVideoPause()
    }

    override fun onVideoPlay() {
        playButton.setImageResource(R.drawable.pause_24dp_e3e3e3_fill0_wght400_grad0_opsz24)
        isVideoPlaying = true
        super.onVideoPlay()
    }

    override fun onVideoStart() {
        playButton.setImageResource(R.drawable.pause_24dp_e3e3e3_fill0_wght400_grad0_opsz24)
        isVideoPlaying = true
        super.onVideoStart()
    }

    override fun onVideoEnd() {
        playButton.setImageResource(R.drawable.play_arrow_24dp_e3e3e3_fill0_wght400_grad0_opsz24)
        isVideoPlaying = false
        super.onVideoEnd()
    }
}