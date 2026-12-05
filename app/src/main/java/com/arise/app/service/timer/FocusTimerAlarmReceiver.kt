package com.arise.app.service.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.arise.app.data.productivity.ProductivityRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class FocusTimerAlarmReceiver : BroadcastReceiver() {

    @Inject
    lateinit var productivityRepository: ProductivityRepository

    override fun onReceive(context: Context?, intent: Intent?) {
        val sessionId = intent?.getLongExtra(FocusTimerController.EXTRA_SESSION_ID, -1L) ?: -1L
        if (sessionId <= 0L) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                productivityRepository.completeFocusSession(sessionId, notifyUser = true)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
