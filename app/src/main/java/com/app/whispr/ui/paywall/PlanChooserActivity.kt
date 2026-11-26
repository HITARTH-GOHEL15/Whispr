package com.app.whispr.ui.paywall

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.app.whispr.MainActivity
import com.app.whispr.R
import com.app.whispr.databinding.PlanChooseBinding
import com.app.whispr.utils.PrefsUtils
import com.app.whispr.utils.SubscriptionManager

class PlanChooserActivity : AppCompatActivity() {

    private lateinit var binding: PlanChooseBinding


    lateinit var prefsUtils: PrefsUtils


    lateinit var subscriptionManager: SubscriptionManager

    private var isBusy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        prefsUtils = PrefsUtils(applicationContext)
        subscriptionManager = SubscriptionManager(applicationContext, prefsUtils)
        binding = PlanChooseBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupListeners()
        checkPremiumStatus()
    }

    private fun setupListeners() = with(binding) {

        btnStartTrial.setOnClickListener {
            openPaywall()
        }

        btnContinueFree.setOnClickListener {
            continueFree()
        }

        tvRestore.setOnClickListener {
            restorePurchases()
        }

        tvTerms.setOnClickListener {
            Toast.makeText(
                this@PlanChooserActivity,
                "Add your Terms URL",
                Toast.LENGTH_SHORT
            ).show()
        }

        tvPrivacy.setOnClickListener {
            Toast.makeText(
                this@PlanChooserActivity,
                "Add your Privacy URL",
                Toast.LENGTH_SHORT
            ).show()
        }

        onBackPressedDispatcher.addCallback(
            this@PlanChooserActivity,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    // Do not exit onboarding accidentally.
                }
            }
        )
    }

    private fun checkPremiumStatus() {
        if (prefsUtils.isPremium()) {
            openMain()
            return
        }

        subscriptionManager.checkPremiumStatus { premium, error ->
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread

                if (premium || prefsUtils.isPremium()) {
                    openMain()
                }
            }
        }
    }

    private fun openPaywall() {
        if (isBusy || supportFragmentManager.isStateSaved) return

        PayWallBottomSheet.newInstance(
            handlesResult = true,
            continueFirstRun = true,
            startOnTrialPage = !prefsUtils.hasUsedTrial
        ).show(
            supportFragmentManager,
            PayWallBottomSheet.TAG
        )
    }

    private fun continueFree() {
        if (isBusy) return

        prefsUtils.isPlanChooserDone = true
        openMain()
    }

    private fun restorePurchases() {
        if (isBusy) return

        isBusy = true

        subscriptionManager.restorePurchases(
            onSuccess = {
                runOnUiThread {
                    isBusy = false
                    prefsUtils.setPremium(true)
                    openSuccess()
                }
            },
            onNotFound = {
                runOnUiThread {
                    isBusy = false
                    Toast.makeText(
                        this,
                        getString(R.string.no_purchase_to_restore),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onError = { message ->
                runOnUiThread {
                    isBusy = false
                    Toast.makeText(
                        this,
                        message,
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    private fun openSuccess() {
        startActivity(SuccessActivity.intent(this, true))
        finish()
    }

    private fun openMain() {
        if (isFinishing || isDestroyed) return

        startActivity(
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TASK or
                        Intent.FLAG_ACTIVITY_NEW_TASK
            }
        )
        finish()
    }
}
