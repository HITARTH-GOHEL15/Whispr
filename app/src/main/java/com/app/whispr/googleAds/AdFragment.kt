package com.app.whispr.googleAds

import ads_mobile_sdk.fa
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.viewbinding.ViewBinding

abstract class AdFragment<T : ViewBinding> : Fragment() {

    abstract val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> T

    private var _binding: T? = null

    val binding: T
        get() = requireNotNull(_binding) {
            "Binding accessed outside the Fragment view lifecycle"
        }

    // Safe accessor for asynchronous callbacks
    protected val safeBinding: T?
        get() = _binding

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = bindingInflater(inflater, container, false)

        return binding.root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    fun showToast(message: String) {
        Handler(Looper.getMainLooper()).post {
            if (!isAdded || context == null) return@post

            Toast.makeText(
                requireContext(),
                message,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun runOnUiThread(action: Runnable?) {
        val activity = activity ?: return
        activity.runOnUiThread(action)
    }
}