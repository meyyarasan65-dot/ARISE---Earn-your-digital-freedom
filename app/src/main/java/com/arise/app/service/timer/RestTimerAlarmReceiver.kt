package com.arise.app.service.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class RestTimerAlarmReceiver : BroadcastReceiver() {

    @Inject
    lateinit var restTimerController: RestTimerController

    override fun onReceive(context: Context?, intent: Intent?) {
        restTimerController.onAlarmFired()
    }
}
