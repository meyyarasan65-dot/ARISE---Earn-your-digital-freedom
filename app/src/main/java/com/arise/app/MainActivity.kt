package com.arise.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.arise.app.core.permissions.PermissionHelper
import com.arise.app.data.blocker.BlockerPreferencesRepository
import com.arise.app.data.productivity.ProductivityRepository
import com.arise.app.data.wallet.WalletRepository
import com.arise.app.service.enforcement.BlockerServiceController
import com.arise.app.ui.navigation.AriseAppShell
import com.arise.app.ui.theme.AriseTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var preferencesRepository: BlockerPreferencesRepository
    @Inject lateinit var permissionHelper: PermissionHelper
    @Inject lateinit var serviceController: BlockerServiceController
    @Inject lateinit var walletRepository: WalletRepository
    @Inject lateinit var productivityRepository: ProductivityRepository

    private var pendingTabRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingTabRoute = intent?.getStringExtra(EXTRA_NAVIGATE_TAB)

        val startOnOnboarding = !permissionHelper.snapshot().coreBlockingReady

        setContent {
            val config by preferencesRepository.config.collectAsStateWithLifecycle()
            AriseTheme(darkTheme = config.isDarkTheme) {
                AriseAppShell(
                    startOnOnboarding = startOnOnboarding,
                    pendingTabRoute = pendingTabRoute,
                    onPendingTabConsumed = { pendingTabRoute = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(EXTRA_NAVIGATE_TAB)?.let {
            pendingTabRoute = it
        }
    }

    override fun onResume() {
        super.onResume()
        serviceController.ensureStartedIfNeeded()
        lifecycleScope.launch {
            walletRepository.reconcileExpiryIfNeeded()
            productivityRepository.reconcileActiveFocusIfExpired()
        }
    }

    companion object {
        const val EXTRA_NAVIGATE_TAB = "extra_navigate_tab"
        const val TAB_HOME = "home"
        const val TAB_TRAIN = "train"
        const val TAB_FOCUS = "focus"
        const val TAB_WALLET = "wallet"
    }
}
