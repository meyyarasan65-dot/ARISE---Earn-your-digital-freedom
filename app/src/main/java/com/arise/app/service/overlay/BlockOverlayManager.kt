package com.arise.app.service.overlay

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.arise.app.MainActivity
import com.arise.app.data.blocker.BlockerPreferencesRepository
import com.arise.app.data.enforcement.EnforcementRepository
import com.arise.app.data.enforcement.OverrideGrantResult
import com.arise.app.domain.blocker.BlockReason
import com.arise.app.ui.overlay.BlockScreenContent
import com.arise.app.ui.theme.AriseTheme
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class OverlayBlockPayload(
    val blockedPackage: String,
    val blockedAppLabel: String,
    val balanceSeconds: Int,
    val blockReason: BlockReason,
    val overridesUsedToday: Int,
    val dailyOverrideLimit: Int,
    val studyTaskLabel: String? = null
)

@Singleton
class BlockOverlayManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferencesRepository: BlockerPreferencesRepository,
    private val enforcementRepository: EnforcementRepository
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val overlayScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var containerView: FrameLayout? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var currentlyBlockedPackage: String? = null
    private val payloadState = mutableStateOf<OverlayBlockPayload?>(null)
    private val overrideErrorState = mutableStateOf<String?>(null)
    private val isSubmittingOverrideState = mutableStateOf(false)
    private val unlockedAppLabelState = mutableStateOf<String?>(null)

    fun show(payload: OverlayBlockPayload) {
        mainHandler.post {
            if (enforcementRepository.hasActiveOverrideInMemory(payload.blockedPackage)) {
                removeInternal(clearPayload = true)
                return@post
            }
            payloadState.value = payload
            if (containerView != null && currentlyBlockedPackage == payload.blockedPackage) {
                return@post
            }
            overrideErrorState.value = null
            isSubmittingOverrideState.value = false
            unlockedAppLabelState.value = null
            removeInternal(clearPayload = false)

            val owner = OverlayLifecycleOwner()
            owner.performRestore()
            owner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            owner.handleLifecycleEvent(Lifecycle.Event.ON_START)
            owner.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

            val container = object : FrameLayout(context) {
                override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                    if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                        navigateHomeAndHide()
                        return true
                    }
                    return super.dispatchKeyEvent(event)
                }
            }.apply {
                isFocusable = true
                isFocusableInTouchMode = true
                setViewTreeLifecycleOwner(owner)
                setViewTreeSavedStateRegistryOwner(owner)
            }

            val composeView = ComposeView(context).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setViewTreeLifecycleOwner(owner)
                setViewTreeSavedStateRegistryOwner(owner)
                setContent {
                    val isDark = preferencesRepository.config.collectAsState().value.isDarkTheme
                    val activePayload = payloadState.value ?: payload
                    AriseTheme(darkTheme = isDark) {
                        BlockScreenContent(
                            blockedAppName = activePayload.blockedAppLabel,
                            balanceSeconds = activePayload.balanceSeconds,
                            blockReason = activePayload.blockReason,
                            overridesUsedToday = activePayload.overridesUsedToday,
                            dailyOverrideLimit = activePayload.dailyOverrideLimit,
                            overrideError = overrideErrorState.value,
                            isSubmittingOverride = isSubmittingOverrideState.value,
                            studyTaskLabel = activePayload.studyTaskLabel,
                            unlockedAppLabel = unlockedAppLabelState.value,
                            onUnlockAnimationFinished = {
                                unlockedAppLabelState.value = null
                                removeInternal(clearPayload = true)
                            },
                            onStartWorkout = { openAriseTab(MainActivity.TAB_TRAIN) },
                            onStartFocus = { openAriseTab(MainActivity.TAB_FOCUS) },
                            onLeaveApp = { navigateHomeAndHide() },
                            onSubmitOverride = { durationSeconds, reason ->
                                handleOverrideSubmit(
                                    packageName = activePayload.blockedPackage,
                                    appLabel = activePayload.blockedAppLabel,
                                    durationSeconds = durationSeconds,
                                    reason = reason
                                )
                            }
                        )
                    }
                }
            }

            container.addView(
                composeView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )

            @Suppress("DEPRECATION")
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
                softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            }

            try {
                windowManager.addView(container, params)
                container.requestFocus()
                containerView = container
                lifecycleOwner = owner
                currentlyBlockedPackage = payload.blockedPackage
            } catch (_: Exception) {
                owner.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
                containerView = null
                lifecycleOwner = null
                currentlyBlockedPackage = null
            }
        }
    }

    fun hide() {
        mainHandler.post {
            removeInternal(clearPayload = true)
        }
    }

    private fun handleOverrideSubmit(
        packageName: String,
        appLabel: String,
        durationSeconds: Int,
        reason: String
    ) {
        if (isSubmittingOverrideState.value) return
        isSubmittingOverrideState.value = true
        overrideErrorState.value = null

        overlayScope.launch {
            try {
                when (val result = enforcementRepository.grantManualOverride(
                    packageName = packageName,
                    appLabel = appLabel,
                    durationSeconds = durationSeconds,
                    reason = reason
                )) {
                    is OverrideGrantResult.Success -> {
                        unlockedAppLabelState.value = appLabel
                    }
                    OverrideGrantResult.LimitReached -> {
                        overrideErrorState.value = "Daily override limit reached."
                    }
                    OverrideGrantResult.InvalidInput -> {
                        overrideErrorState.value = "Enter a reason to override."
                    }
                }
            } catch (e: Exception) {
                overrideErrorState.value = "Could not grant override: ${e.message ?: "unexpected error"}"
            } finally {
                isSubmittingOverrideState.value = false
            }
        }
    }

    private fun removeInternal(clearPayload: Boolean) {
        val view = containerView
        val owner = lifecycleOwner
        containerView = null
        lifecycleOwner = null
        currentlyBlockedPackage = null
        if (clearPayload) {
            payloadState.value = null
            overrideErrorState.value = null
            isSubmittingOverrideState.value = false
            unlockedAppLabelState.value = null
        }

        if (view != null) {
            try {
                windowManager.removeViewImmediate(view)
            } catch (_: Exception) {
                // View may already be detached by WindowManager.
            }
        }
        owner?.let {
            it.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
            it.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
            it.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
    }

    private fun openAriseTab(tabRoute: String) {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_NAVIGATE_TAB, tabRoute)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        }
        context.startActivity(intent)
        removeInternal(clearPayload = true)
    }

    private fun navigateHomeAndHide() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(homeIntent)
        removeInternal(clearPayload = true)
    }

    private class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {
        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateController = SavedStateRegistryController.create(this)

        override val lifecycle: Lifecycle
            get() = lifecycleRegistry

        override val savedStateRegistry: SavedStateRegistry
            get() = savedStateController.savedStateRegistry

        fun performRestore() {
            savedStateController.performRestore(null)
        }

        fun handleLifecycleEvent(event: Lifecycle.Event) {
            lifecycleRegistry.handleLifecycleEvent(event)
        }
    }
}
