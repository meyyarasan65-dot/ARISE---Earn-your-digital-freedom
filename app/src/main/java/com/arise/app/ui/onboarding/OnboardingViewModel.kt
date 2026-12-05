package com.arise.app.ui.onboarding

import androidx.lifecycle.ViewModel
import com.arise.app.core.permissions.OemBackgroundGuidance
import com.arise.app.core.permissions.PermissionHelper
import com.arise.app.core.permissions.PermissionStatusSnapshot
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    val permissionHelper: PermissionHelper
) : ViewModel() {

    private val _permissions = MutableStateFlow(permissionHelper.snapshot())
    val permissions: StateFlow<PermissionStatusSnapshot> = _permissions.asStateFlow()

    val oemGuidance: OemBackgroundGuidance = permissionHelper.oemBackgroundGuidance()

    fun refreshPermissions() {
        _permissions.value = permissionHelper.snapshot()
    }
}
