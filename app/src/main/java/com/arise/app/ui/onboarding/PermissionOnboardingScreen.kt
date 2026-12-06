package com.arise.app.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arise.app.ui.animation.launch.SystemInitAnimation
import com.arise.app.ui.theme.StatusHealthy
import com.arise.app.ui.theme.StatusWarning

@Composable
fun PermissionOnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showSystemInit by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val openUsageAccess = {
        context.startActivity(viewModel.permissionHelper.usageAccessIntent())
    }
    val openOverlay = {
        context.startActivity(viewModel.permissionHelper.overlayPermissionIntent())
    }
    val requestNotifications = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            context.startActivity(viewModel.permissionHelper.notificationSettingsIntent())
        }
    }
    val openBatterySettings = {
        context.startActivity(viewModel.permissionHelper.batteryOptimizationIntent())
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp)
        ) {
        Text(
            text = "ARISE",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "EARN YOUR DIGITAL FREEDOM",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Device permissions",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "ARISE runs completely offline on your phone. Grant these permissions so it can detect restricted apps and keep enforcement running reliably.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(24.dp))

        PermissionCard(
            title = "Usage access",
            explanation = "Lets ARISE check which app is in the foreground while your screen is on.",
            granted = permissions.usageAccessGranted,
            requiredLabel = "Required",
            actionLabel = if (permissions.usageAccessGranted) "Granted" else "Open settings",
            onAction = openUsageAccess
        )

        Spacer(modifier = Modifier.height(12.dp))

        PermissionCard(
            title = "Display over other apps",
            explanation = "Allows ARISE to show the calm block screen over restricted apps.",
            granted = permissions.overlayGranted,
            requiredLabel = "Required",
            actionLabel = if (permissions.overlayGranted) "Granted" else "Allow overlay",
            onAction = openOverlay
        )

        Spacer(modifier = Modifier.height(12.dp))

        PermissionCard(
            title = "Notifications",
            explanation = "Displays a quiet status indicator so Android keeps the enforcement service active.",
            granted = permissions.notificationsGranted,
            requiredLabel = "Recommended",
            actionLabel = if (permissions.notificationsGranted) "Granted" else "Allow",
            onAction = requestNotifications
        )

        Spacer(modifier = Modifier.height(12.dp))

        PermissionCard(
            title = "Battery optimization exemption",
            explanation = "Stops Android from pausing or killing the enforcement service in the background.",
            granted = permissions.batteryOptimizationIgnored,
            requiredLabel = "Recommended",
            actionLabel = if (permissions.batteryOptimizationIgnored) "Unrestricted" else "Exempt ARISE",
            onAction = openBatterySettings
        )

        Spacer(modifier = Modifier.height(20.dp))

        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "${viewModel.oemGuidance.manufacturerLabel} background checklist",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                viewModel.oemGuidance.steps.forEachIndexed { index, step ->
                    Text(
                        text = "${index + 1}. $step",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = {
                        context.startActivity(viewModel.permissionHelper.appDetailsSettingsIntent())
                    }
                ) {
                    Text("Open ARISE app info")
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        val primaryLabel: String
        val primaryAction: () -> Unit
        when {
            !permissions.usageAccessGranted -> {
                primaryLabel = "Grant usage access"
                primaryAction = openUsageAccess
            }
            !permissions.overlayGranted -> {
                primaryLabel = "Grant overlay permission"
                primaryAction = openOverlay
            }
            else -> {
                primaryLabel = "Continue to ARISE"
                primaryAction = { showSystemInit = true }
            }
        }

        Button(
            onClick = primaryAction,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Text(
                text = primaryLabel,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (!permissions.coreBlockingReady) {
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                onClick = { showSystemInit = true },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    text = "Skip for now",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        }

        SystemInitAnimation(
            visible = showSystemInit,
            onFinished = {
                showSystemInit = false
                onFinished()
            }
        )
    }
}

@Composable
private fun PermissionCard(
    title: String,
    explanation: String,
    granted: Boolean,
    requiredLabel: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (granted) "READY" else requiredLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (granted) StatusHealthy else StatusWarning
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = explanation,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(text = actionLabel)
            }
        }
    }
}
