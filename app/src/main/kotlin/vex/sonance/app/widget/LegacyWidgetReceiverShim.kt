package vex.sonance.app.widget

import android.content.Context
import android.content.Intent

/**
 * Compatibility shim class for Widget Receiver to ensure homescreen widgets stay active across
 * package and identity transitions without data loss or widget breakdown.
 */
open class LegacyWidgetReceiverShim : MusicWidgetReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    super.onReceive(context, intent)
  }
}
