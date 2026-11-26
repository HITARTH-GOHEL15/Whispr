package com.app.whispr.ui.paywall

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.app.whispr.MainActivity
import com.app.whispr.databinding.ActivitySuccessBinding

class SuccessActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySuccessBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivitySuccessBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupListeners()
    }

    private fun setupListeners() {
        binding.btnContinue.setOnClickListener {
            openMain()
        }
    }

    private fun openMain() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TASK or
                    Intent.FLAG_ACTIVITY_NEW_TASK
        }

        startActivity(intent)
        finish()
    }

    companion object {

        const val EXTRA_CONTINUE_FIRST_RUN = "continue_first_run"

        fun intent(
            context: Context,
            continueFirstRun: Boolean = false
        ): Intent {
            return Intent(context, SuccessActivity::class.java).apply {
                putExtra(EXTRA_CONTINUE_FIRST_RUN, continueFirstRun)
            }
        }
    }
}
