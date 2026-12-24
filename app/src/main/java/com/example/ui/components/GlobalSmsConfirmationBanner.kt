package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.sms.EmergencySmsDispatcher
import com.example.ui.design.StatusLine
import com.example.ui.design.LinkState
import com.example.ui.theme.NightSurfaceTheme
import com.example.ui.theme.Ramisa

/** Receipt-backed status on every screen after an SOS. Sent and delivered stay distinct. */
@Composable
fun GlobalSmsConfirmationBanner(modifier: Modifier = Modifier, isBangla: Boolean = false) {
  val report by EmergencySmsDispatcher.lastDispatchEvent.collectAsStateWithLifecycle()
  AnimatedVisibility(
    visible = report != null,
    modifier = modifier,
    enter = slideInVertically { -it } + fadeIn(),
    exit = slideOutVertically { -it } + fadeOut()
  ) {
    report?.let { status ->
      NightSurfaceTheme {
        val signals = Ramisa.signals
        val total = status.totalAttempted.coerceAtLeast(1)
        val location = status.locationUsed
        val locationNote = when {
          location?.isAvailable != true -> if (isBangla) "অবস্থান যুক্ত হয়নি" else "No location attached"
          location.locationAgeMillis == null -> if (isBangla) "সংরক্ষিত অবস্থান" else "Saved location, age unknown"
          location.locationAgeMillis!! > 30_000L -> if (isBangla) "পুরনো অবস্থান" else "Cached location, ${location.locationAgeMillis!! / 1000}s old"
          location.isApproximate -> if (isBangla) "আনুমানিক অবস্থান" else "Approximate location"
          else -> if (isBangla) "সাম্প্রতিক অবস্থান" else "Recent location"
        }
        Surface(
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("sms_delivery_confirmation_banner")
        ) {
          Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
              Text(
                (if (isBangla) "পাঠানো " else "Sent ") + "${status.successCount}/${status.totalAttempted}" +
                  (if (isBangla) " · পৌঁছেছে " else " · Delivered ") + "${status.deliveredCount}" +
                  if (status.pendingCount > 0) (if (isBangla) " · অপেক্ষায় " else " · Waiting ") + "${status.pendingCount}" else "",
                style = MaterialTheme.typography.titleSmall
              )
              val allDelivered = status.totalAttempted > 0 && status.deliveredCount == status.totalAttempted
              StatusLine(
                if (allDelivered) LinkState.Delivered else if (status.successCount > 0) LinkState.Sent else LinkState.Waiting,
                color = signals.attention,
                progress = if (status.successCount > 0) status.successCount.toFloat() / total else 1f
              )
              Text(locationNote, style = MaterialTheme.typography.bodySmall, color = signals.ink2)
              if (status.failedContactNames.isNotEmpty()) Text(
                (if (isBangla) "ব্যর্থ: " else "Failed: ") + status.failedContactNames.joinToString(", "),
                style = MaterialTheme.typography.bodySmall, color = signals.alarmInk
              )
            }
            IconButton(onClick = { EmergencySmsDispatcher.clearLastDispatchEvent() }) {
              Icon(Icons.Filled.Close, contentDescription = if (isBangla) "বন্ধ করুন" else "Dismiss SMS status", modifier = Modifier.size(20.dp))
            }
          }
        }
      }
    }
  }
}
