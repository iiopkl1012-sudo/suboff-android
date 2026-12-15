package com.suboff.android.ui

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.annotation.IdRes
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.withResumed
import androidx.navigation.NavController
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import com.suboff.android.R
import kotlinx.coroutines.launch

private const val SUBSCRIPTION_ID = "subscriptionId"
private const val EDIT_MODE = "editMode"
private const val NO_SUBSCRIPTION = 0L

internal fun Bundle?.subscriptionId(): Long = this?.getLong(SUBSCRIPTION_ID) ?: NO_SUBSCRIPTION

internal fun Bundle?.isCreateRequest(): Boolean =
    this?.getBoolean(EDIT_MODE) != true && subscriptionId() == NO_SUBSCRIPTION

internal fun Bundle?.isEditRequest(): Boolean =
    this?.getBoolean(EDIT_MODE) == true && subscriptionId() > NO_SUBSCRIPTION

internal fun Fragment.navigateAction(@IdRes action: Int, subscriptionId: Long? = null) {
    if (viewLifecycleOwnerLiveData.value?.lifecycle?.currentState != Lifecycle.State.RESUMED) return
    val controller = findNavController()
    if (!controller.canNavigate() || controller.currentDestination?.getAction(action) == null) return

    val args = subscriptionId?.let { bundleOf(SUBSCRIPTION_ID to it) }
    controller.navigate(action, args)
}

internal fun NavController.canNavigate(): Boolean =
    currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED

internal fun Fragment.leaveDestination(@IdRes destination: Int) {
    val controller = findNavController()
    if (controller.currentDestination?.id == destination && controller.canNavigate()) {
        controller.popBackStack()
    }
}

internal fun Fragment.leaveMissingSubscription(view: View, @IdRes destination: Int) {
    view.visibility = View.INVISIBLE
    viewLifecycleOwner.lifecycleScope.launch {
        viewLifecycleOwner.lifecycle.withResumed {
            val controller = findNavController()
            if (controller.currentDestination?.id != destination) return@withResumed
            Toast.makeText(requireContext(), R.string.subscription_unavailable, Toast.LENGTH_SHORT).show()
            if (!controller.popBackStack()) {
                controller.navigate(R.id.homeFragment, null, navOptions { launchSingleTop = true })
            }
        }
    }
}
