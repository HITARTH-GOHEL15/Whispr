package com.app.whispr.ui.paywall

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.view.isVisible
import com.app.whispr.R
import com.app.whispr.databinding.FragmentPaywellBinding
import com.app.whispr.utils.PrefsUtils
import com.app.whispr.utils.SubscriptionManager
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class PayWallBottomSheet : BottomSheetDialogFragment() {


    lateinit var prefsUtils: PrefsUtils

    lateinit var subscriptionManager: SubscriptionManager

    private var _binding: FragmentPaywellBinding? = null
    private val binding get() = _binding!!

    private var plans: SubscriptionManager.Plans? = null
    private var yearlySelected = true
    private var busy = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPaywellBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        return (super.onCreateDialog(savedInstanceState) as BottomSheetDialog).apply {
            setCancelable(true)
            setCanceledOnTouchOutside(true)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefsUtils = PrefsUtils(requireContext())
        subscriptionManager = SubscriptionManager(requireContext(), prefsUtils)
        setupListeners()
        loadPlans()
    }

    private fun setupListeners() = with(binding) {

        btnClose.setOnClickListener {
            dismiss()
        }

        btnStartTrial.setOnClickListener {
            plans?.featured?.let(::purchase)
        }

        btnStartPlan.setOnClickListener {
            val selected = if (yearlySelected) {
                plans?.yearly
            } else {
                plans?.weekly
            }

            selected?.let(::purchase)
        }

        tvSeeMore.setOnClickListener {
            showPlansPage()
        }

        cardYearly.setOnClickListener {
            selectPlan(true)
        }

        cardWeekly.setOnClickListener {
            selectPlan(false)
        }

        tvRestoreTrial.setOnClickListener {
            restorePurchases()
        }

        tvRestorePlans.setOnClickListener {
            restorePurchases()
        }

        tvPrivacyTrial.setOnClickListener {
            openPrivacy()
        }

        tvPrivacyPlans.setOnClickListener {
            openPrivacy()
        }

        tvTermsTrial.setOnClickListener {
            openTerms()
        }

        tvTermsPlans.setOnClickListener {
            openTerms()
        }
    }

    private fun loadPlans() {
        setLoading(true)

        subscriptionManager.fetchPlans { fetched, error ->
            if (!isAdded || _binding == null) return@fetchPlans

            requireActivity().runOnUiThread {
                if (!isAdded || _binding == null) return@runOnUiThread

                setLoading(false)
                plans = fetched

                if (fetched == null) {
                    showError(error ?: "Unable to load subscription plans")
                    return@runOnUiThread
                }

                bindTrialPlan(fetched.featured)
                bindPlans(fetched)

                if (fetched.featured?.trialDays == null && fetched.weekly != null) {
                    prefsUtils.hasUsedTrial = true
                    showPlansPage()
                } else {
                    showTrialPage()
                }
            }
        }
    }

    private fun bindTrialPlan(plan: SubscriptionManager.Plan?) = with(binding) {
        if (plan == null) {
            btnStartTrial.isEnabled = false
            tvTrialPrice.text = "Plan unavailable"
            return@with
        }

        btnStartTrial.isEnabled = true
        tvTrialPrice.text = plan.formattedPrice

        val trialDays = plan.trialDays

        if (trialDays != null) {
            tvTrialBadge.isVisible = true
            tvTrialBadge.text = "$trialDays days free"

            tvAfterTrial.isVisible = true
            tvAfterTrial.text = "Then ${plan.formattedPrice}"

            tvTrialTerms.isVisible = true
            tvTrialTerms.text =
                "After $trialDays days, subscription renews at ${plan.formattedPrice}. Cancel anytime."
        } else {
            tvTrialBadge.isVisible = false
            tvAfterTrial.isVisible = false
            tvTrialTerms.isVisible = true
            tvTrialTerms.text = "Subscription ${plan.formattedPrice}. Cancel anytime."
        }
    }

    private fun bindPlans(p: SubscriptionManager.Plans) = with(binding) {
        cardYearly.isVisible = p.yearly != null
        cardWeekly.isVisible = p.weekly != null

        p.yearly?.let {
            tvYearlyPrice.text = it.formattedPrice
        }

        p.weekly?.let {
            tvWeeklyPrice.text = it.formattedPrice
        }

        selectPlan(p.yearly != null)
    }

    private fun selectPlan(yearly: Boolean) {
        yearlySelected = yearly

        with(binding) {
            cardYearly.isSelected = yearly
            cardWeekly.isSelected = !yearly

            ivYearlyRadio.setImageResource(
                if (yearly) R.drawable.radio_button_checked_24dp_e3e3e3_fill0_wght400_grad0_opsz24
                else R.drawable.radio_button_unchecked_24dp_e3e3e3_fill0_wght400_grad0_opsz24
            )

            ivWeeklyRadio.setImageResource(
                if (!yearly) R.drawable.radio_button_checked_24dp_e3e3e3_fill0_wght400_grad0_opsz24
                else R.drawable.radio_button_unchecked_24dp_e3e3e3_fill0_wght400_grad0_opsz24
            )

            val selectedPlan = if (yearly) plans?.yearly else plans?.weekly

            btnStartPlan.isEnabled = selectedPlan != null && !busy
            btnStartPlan.text =
                if (yearly) "Continue with Yearly" else "Continue with Weekly"

            tvPlanTerms.isVisible = selectedPlan != null
            tvPlanTerms.text = selectedPlan?.formattedPrice?.let {
                "Subscription $it. Cancel anytime."
            }
        }
    }

    private fun showTrialPage() = with(binding) {
        pageTrial.isVisible = true
        pagePlans.isVisible = false
    }

    private fun showPlansPage() = with(binding) {
        pageTrial.isVisible = false
        pagePlans.isVisible = true
    }

    private fun purchase(plan: SubscriptionManager.Plan) {
        if (busy) return

        val host = activity ?: return
        if (host.isFinishing || host.isDestroyed) return

        setLoading(true)

        subscriptionManager.purchase(
            activity = host,
            plan = plan,
            onSuccess = {
                if (!isAdded) return@purchase

                requireActivity().runOnUiThread {
                    if (!isAdded) return@runOnUiThread

                    setLoading(false)
                    prefsUtils.setPremium(true)
                    prefsUtils.isPlanChooserDone = true
                    openSuccess()
                }
            },
            onCancel = {
                if (!isAdded) return@purchase

                requireActivity().runOnUiThread {
                    if (!isAdded) return@runOnUiThread

                    setLoading(false)
                    Toast.makeText(
                        requireContext(),
                        "Purchase cancelled",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onError = { message ->
                if (!isAdded) return@purchase

                requireActivity().runOnUiThread {
                    if (!isAdded) return@runOnUiThread

                    setLoading(false)
                    Toast.makeText(
                        requireContext(),
                        message,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
    }

    private fun restorePurchases() {
        if (busy) return

        setLoading(true)

        subscriptionManager.restorePurchases(
            onSuccess = {
                if (!isAdded) return@restorePurchases

                requireActivity().runOnUiThread {
                    if (!isAdded) return@runOnUiThread

                    setLoading(false)
                    prefsUtils.setPremium(true)
                    prefsUtils.isPlanChooserDone = true
                    openSuccess()
                }
            },
            onNotFound = {
                if (!isAdded) return@restorePurchases

                requireActivity().runOnUiThread {
                    if (!isAdded) return@runOnUiThread

                    setLoading(false)
                    Toast.makeText(
                        requireContext(),
                        "No purchases found",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onError = { message ->
                if (!isAdded) return@restorePurchases

                requireActivity().runOnUiThread {
                    if (!isAdded) return@runOnUiThread

                    setLoading(false)
                    Toast.makeText(
                        requireContext(),
                        message,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
    }

    private fun openSuccess() {
        startActivity(SuccessActivity.intent(requireContext(), true))
        dismissAllowingStateLoss()
    }

    private fun setLoading(loading: Boolean) {
        busy = loading

        if (_binding == null) return

        binding.progressBar.isVisible = loading

        binding.btnStartTrial.isEnabled =
            !loading && plans?.featured != null

        binding.btnStartPlan.isEnabled =
            !loading && (if (yearlySelected) plans?.yearly else plans?.weekly) != null
    }

    private fun showError(message: String) {
        Toast.makeText(
            requireContext(),
            message,
            Toast.LENGTH_LONG
        ).show()
    }

    private fun openTerms() {
        // Add your Whispr terms URL
    }

    private fun openPrivacy() {
        // Add your Whispr privacy URL
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    companion object {
        const val TAG = "WhisprPaywall"

        fun newInstance(
            handlesResult: Boolean = false,
            continueFirstRun: Boolean = false,
            startOnTrialPage: Boolean = false
        ) = PayWallBottomSheet().apply {
            arguments = Bundle().apply {
                putBoolean("handles_result", handlesResult)
                putBoolean("continue_first_run", continueFirstRun)
                putBoolean("start_on_trial_page", startOnTrialPage)
            }
        }
    }
}
