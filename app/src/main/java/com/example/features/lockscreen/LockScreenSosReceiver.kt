package com.example.features.lockscreen

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.core.sensor.ShakeDetectorManager
import com.example.core.service.RamisaSafetyService

class LockScreenSosReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    Log.d("LockScreenSosReceiver", "Received intent action: ${intent.action}")
    when (intent.action) {
      LockScreenSosManager.ACTION_TRIGGER_LOCKSCREEN_SOS -> {
        val pending = goAsync()
        LockScreenSosManager.triggerOfflineEmergency(context, "Lock Screen Notification Action Trigger") { pending.finish() }
      }
      Intent.ACTION_BOOT_COMPLETED,
      Intent.ACTION_MY_PACKAGE_REPLACED,
      Intent.ACTION_SCREEN_OFF,
      Intent.ACTION_USER_PRESENT -> {
        if ((intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) &&
          ShakeDetectorManager.isEnabled(context)) {
          RamisaSafetyService.startService(context)
        }
        if (LockScreenSosManager.isGuardEnabled(context)) {
          LockScreenSosManager.showLockScreenNotification(context)
        }
      }
    }
  }
}
