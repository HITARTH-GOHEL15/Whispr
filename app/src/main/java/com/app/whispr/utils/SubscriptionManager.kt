package com.app.whispr.utils

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.app.whispr.BuildConfig
import com.app.whispr.R
import com.app.whispr.app.WhisprApp
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PackageType
import com.revenuecat.purchases.ProductType
import com.revenuecat.purchases.models.Period
import com.revenuecat.purchases.models.SubscriptionOption
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.getCustomerInfoWith
import com.revenuecat.purchases.getOfferingsWith
import com.revenuecat.purchases.models.StoreTransaction
import com.revenuecat.purchases.purchaseWith
import com.revenuecat.purchases.restorePurchasesWith
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages all RevenueCat billing operations.
 *
 * Plans come from two RevenueCat offerings (see [buildPlans]):
 *  - **"Free Trial"** — weekly plan with the free trial, shown on the plan chooser and
 *    the main paywall.
 *  - **"Default"** — weekly (no trial) and yearly, the "See more plans" options.
 * Any active subscription unlocks premium: no ads and every locked style.
 * Thread-safe singleton injected via Hilt.
 */
class SubscriptionManager (
    private val context: Context,
    private val prefUtils: PrefsUtils,
) {

    companion object {
        private const val TAG = "SubscriptionManager"
        /** Waiting for RevenueCat to finish configuring (it runs off the main thread): up to 4.5 s. */
        private const val RC_INIT_MAX_RETRIES = 15
        private const val RC_INIT_RETRY_DELAY_MS = 300L
        /** Fetching offerings is retried this many times, this far apart (slow or flaky network). */
        private const val FETCH_RETRY_MAX = 2
        private const val FETCH_RETRY_MS = 1_500L

        /** RevenueCat offering identifiers (dashboard → Offerings). */
        private const val OFFERING_TRIAL = "Free Trial"
        private const val OFFERING_DEFAULT = "Default"

        /** Single source of truth for what a customer owns: an active subscription. */
        fun applyEntitlements(customerInfo: CustomerInfo, prefs: PrefsUtils) {
            // activeSubscriptions keeps a cancelled plan until its period ends, then drops it
            // (expired trial, lapsed renewal, refund) → back to free.
            // Only real subscriptions are saved; review builds are premium through
            // PrefsUtils.isPremium() without being stored.
            prefs.setPremium(customerInfo.activeSubscriptions.isNotEmpty())
            prefs.premiumExpiresAt = customerInfo.latestExpirationDate?.time ?: 0L
            // Any past purchase (active, expired or cancelled trial) means the trial is used up.
            if (customerInfo.allPurchasedProductIds.isNotEmpty() || customerInfo.entitlements.all.isNotEmpty()) {
                prefs.hasUsedTrial = true
            }
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    // ──────────────────────────────────────────────
    // Public data model
    // ──────────────────────────────────────────────

    /**
     * One purchasable plan. [option] is the exact Play subscription option to buy (the
     * free-trial offer for the trial plan, the base plan otherwise); null falls back to
     * the package's default option.
     */
    data class Plan(
        val pkg: Package,
        val option: SubscriptionOption?,
        val formattedPrice: String,   // recurring price, e.g. "₹399"
        val trialDays: Int?,          // free-trial length, null when there's no trial
    ) {
        val packageType: PackageType get() = pkg.packageType
    }

    data class Plans(
        /** Subscription with an eligible free trial, else the plain weekly plan. */
        val featured: Plan?,
        val weekly: Plan?,
        val yearly: Plan?,
    )

    // ──────────────────────────────────────────────
    // Premium status
    // ──────────────────────────────────────────────

    /** Fast local check — no network call. */
    fun isPremium(): Boolean = prefUtils.isPremium()

    /**
     * Verifies premium status against RevenueCat and syncs local pref.
     * Always returns on the main thread via the callback.
     */
    fun checkPremiumStatus(callback: (isPremium: Boolean, error: String?) -> Unit) {
        withPurchases(
            onReady = { purchases ->
                purchases.getCustomerInfoWith(
                    onError = { error ->
                        Log.e(TAG, "checkPremiumStatus error: ${error.message}")
                        callback(false, error.message)
                    },
                    onSuccess = { customerInfo ->
                        applyEntitlements(customerInfo, prefUtils)
                        val premium = prefUtils.isPremium()
                        Log.d(TAG, "Premium status: $premium")
                        callback(premium, null)
                    }
                )
            },
            onNotReady = { message ->
                callback(false, message)
            }
        )
    }

    // ──────────────────────────────────────────────
    // Fetch plans
    // ──────────────────────────────────────────────

    /** Fetches the featured (trial), weekly and yearly plans. Error only when none exist. */
    fun fetchPlans(callback: (plans: Plans?, error: String?) -> Unit) = fetchPlans(FETCH_RETRY_MAX, callback)

    private fun fetchPlans(retriesLeft: Int, callback: (plans: Plans?, error: String?) -> Unit) {
        withPurchases(
            onReady = { purchases ->
                purchases.getOfferingsWith(
                    onError = { error ->
                        Log.e(TAG, "fetchOfferings error: ${error.message} (retries left $retriesLeft)")
                        if (retriesLeft > 0) {
                            mainHandler.postDelayed({ fetchPlans(retriesLeft - 1, callback) }, FETCH_RETRY_MS)
                        } else {
                            callback(null, context.getString(R.string.no_plan_available))
                        }
                    },
                    onSuccess = { offerings ->
                        if (BuildConfig.DEBUG) logOfferings(offerings)
                        val plans = buildPlans(offerings)
                        if (plans.featured == null && plans.weekly == null && plans.yearly == null) {
                            Log.e(TAG, "No subscription packages found in offerings")
                            callback(null, context.getString(R.string.no_plan_available))
                            return@getOfferingsWith
                        }
                        callback(plans, null)
                    }
                )
            },
            onNotReady = {
                callback(null, context.getString(R.string.no_plan_available))
            }
        )
    }

    /**
     * Plans by RevenueCat offering identifier:
     *  - [OFFERING_TRIAL] Weekly package: Play base plan "weekly" with the free-trial offer.
     *    Plan chooser + paywall trial page; trial wording only while the user is eligible,
     *    otherwise the same plan at its regular price.
     *  - [OFFERING_DEFAULT] Weekly ("weekly-no-trial") and Annual ("yearly"): "See more" plans,
     *    always bought through their base plan (no trial).
     * A missing offering falls back to the current one.
     */
    private fun buildPlans(offerings: Offerings): Plans {
        fun Package?.subscription() = this?.takeIf { it.product.type == ProductType.SUBS }
        fun Package.basePlan(): Plan = Plan(
            pkg = this,
            option = product.subscriptionOptions?.basePlan,
            formattedPrice = (product.subscriptionOptions?.basePlan?.fullPricePhase?.price
                ?: product.price).formatted,
            trialDays = null,
        )
        fun Package.trialPlan(): Plan {
            val option = product.subscriptionOptions?.freeTrial ?: return basePlan()
            return Plan(
                pkg = this,
                option = option,
                formattedPrice = (option.fullPricePhase?.price ?: product.price).formatted,
                trialDays = option.freePhase?.billingPeriod?.let(::periodDays),
            )
        }

        val default = offerings[OFFERING_DEFAULT] ?: offerings.current
        val trialPkg = (offerings[OFFERING_TRIAL] ?: default)?.weekly.subscription()
        val weeklyPkg = default?.weekly.subscription()
        val featured = trialPkg?.trialPlan()
        val weekly = (weeklyPkg ?: trialPkg)?.basePlan()
        val yearly = default?.annual.subscription()?.basePlan()
        return Plans(featured = featured ?: weekly, weekly = weekly, yearly = yearly)
    }

    private fun logOfferings(offerings: Offerings) {
        Log.d(TAG, "current='${offerings.current?.identifier}' offerings=${offerings.all.keys}")
        offerings.all.values.forEach { offering ->
            offering.availablePackages.forEach { pkg ->
                val options = pkg.product.subscriptionOptions
                Log.d(
                    TAG,
                    "offering='${offering.identifier}' package=${pkg.identifier} " +
                            "product=${pkg.product.id} price=${pkg.product.price.formatted} " +
                            "period=${pkg.product.period?.iso8601} trial=${options?.freeTrial?.id}",
                )
            }
        }
    }

    private fun periodDays(period: Period): Int = when (period.unit) {
        Period.Unit.DAY -> period.value
        Period.Unit.WEEK -> period.value * 7
        Period.Unit.MONTH -> period.value * 30
        Period.Unit.YEAR -> period.value * 365
        else -> period.value
    }

    // ──────────────────────────────────────────────
    // Purchase
    // ──────────────────────────────────────────────

    /**
     * Initiates a purchase of the given plan.
     * All callbacks are delivered on the main thread by RevenueCat.
     *
     * @param activity   Must be a live, non-finishing Activity.
     * @param plan       A [Plan] from [fetchPlans].
     * @param onSuccess  Called when purchase completes and premium is confirmed.
     * @param onCancel   Called when the user dismisses the Play billing sheet.
     * @param onError    Called on any non-cancellation error.
     */
    fun purchase(
        activity: Activity,
        plan: Plan,
        onSuccess: () -> Unit,
        onCancel: () -> Unit,
        onError: (message: String) -> Unit,
    ) {
        if (activity.isFinishing || activity.isDestroyed) {
            Log.w(TAG, "purchase() called on finishing/destroyed activity — aborting")
            return
        }
        withPurchases(
            onReady = { purchases ->
                if (activity.isFinishing || activity.isDestroyed) {
                    Log.w(TAG, "purchase() activity invalid by the time RC initialized")
                    onCancel()
                    return@withPurchases
                }

                // Buy the exact option: the free-trial offer for the trial plan, the base
                // plan (no trial) for the "See more" plans.
                val params = (plan.option?.let { PurchaseParams.Builder(activity, it) }
                    ?: PurchaseParams.Builder(activity, plan.pkg)).build()
                purchases.purchaseWith(
                    purchaseParams = params,
                    onError = { error, userCancelled ->
                        if (userCancelled) {
                            Log.d(TAG, "Purchase cancelled by user")
                            onCancel()
                        } else {
                            Log.e(TAG, "Purchase error: ${error.message}")
                            onError(error.message.ifEmpty { context.getString(R.string.something_went_wrong) })
                        }
                    },
                    onSuccess = { _: StoreTransaction?, customerInfo: CustomerInfo ->
                        prefUtils.hasUsedTrial = true
                        applyEntitlements(customerInfo, prefUtils)
                        if (prefUtils.isPremium()) {
                            Log.d(TAG, "Purchase successful — premium=${prefUtils.isPremium()}")
                            onSuccess()
                        } else {
                            Log.w(TAG, "Purchase succeeded but no entitlement found")
                            onError(context.getString(R.string.something_went_wrong))
                        }
                    }
                )
            },
            onNotReady = onError
        )
    }

    // ──────────────────────────────────────────────
    // Restore
    // ──────────────────────────────────────────────

    /**
     * Restores previous purchases and updates local premium state.
     *
     * @param onSuccess  Called when an active subscription is found and restored.
     * @param onNotFound Called when restore completes but no active subscription exists.
     * @param onError    Called on network/SDK errors.
     */
    fun restorePurchases(
        onSuccess: () -> Unit,
        onNotFound: () -> Unit,
        onError: (message: String) -> Unit,
    ) {
        withPurchases(
            onReady = { purchases ->
                purchases.restorePurchasesWith(
                    onError = { error ->
                        Log.e(TAG, "Restore error: ${error.message}")
                        onError(context.getString(R.string.restore_failed_, error.message))
                    },
                    onSuccess = { customerInfo ->
                        applyEntitlements(customerInfo, prefUtils)
                        if (prefUtils.isPremium()) {
                            Log.d(TAG, "Restore successful — premium=${prefUtils.isPremium()}")
                            onSuccess()
                        } else {
                            Log.d(TAG, "Restore: no purchase found")
                            onNotFound()
                        }
                    }
                )
            },
            onNotReady = onError
        )
    }

    // ──────────────────────────────────────────────
    // Internal helpers
    // ──────────────────────────────────────────────

    private fun ensureInitialized() {
        WhisprApp.getAppInstance().ensureRevenueCatInitialized()
    }

    private fun withPurchases(
        onReady: (Purchases) -> Unit,
        onNotReady: (message: String) -> Unit,
    ) {
        ensureInitialized()
        waitForPurchasesReady(
            retriesLeft = RC_INIT_MAX_RETRIES,
            onReady = onReady,
            onNotReady = onNotReady
        )
    }

    private fun waitForPurchasesReady(
        retriesLeft: Int,
        onReady: (Purchases) -> Unit,
        onNotReady: (message: String) -> Unit,
    ) {
        val purchases = if (Purchases.isConfigured) runCatching { Purchases.sharedInstance }.getOrNull() else null
        if (purchases != null) {
            onReady(purchases)
            return
        }

        if (retriesLeft <= 0) {
            val message = context.getString(R.string.billing_not_ready)
            Log.e(TAG, "RevenueCat is not initialized yet — skipping billing call")
            onNotReady(message)
            return
        }

        mainHandler.postDelayed(
            {
                waitForPurchasesReady(
                    retriesLeft = retriesLeft - 1,
                    onReady = onReady,
                    onNotReady = onNotReady
                )
            },
            RC_INIT_RETRY_DELAY_MS
        )
    }
}
