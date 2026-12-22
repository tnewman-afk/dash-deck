package net.prototux.aare.transport

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlin.concurrent.thread
import net.prototux.aare.DiagLog
import net.prototux.aare.launch.AppLauncher
import net.prototux.aare.privileged.Privileged
import net.prototux.aare.service.ProjectionService

/**
 * Getting a car to look at the phone at all. Some (a 2020 Nissan Leaf) only ask a phone for Android
 * Auto while it offers its files (MTP): with the phone's USB on charging, or on debugging alone,
 * they say "USB device not supported" and never select a configuration. File transfer is then turned
 * on for this one connection.
 *
 * Never the phone's default ("Default USB configuration", svc usb setScreenUnlockedFunctions): with
 * one set, Android changes the functions at every lock and unlock and restarts adbd each time, and a
 * Shizuku started over adb dies with it. Changing the current functions leaves adbd running.
 */
object CarUsb {
    /** UsbManager's, hidden: the state of the phone's own port, sent to receivers registered in code. */
    private const val ACTION_USB_STATE = "android.hardware.usb.action.USB_STATE"
    /** A computer selects a configuration within a second. */
    private const val SETTLE_MS = 3_000L
    /** Switching drops the link and raises it again, which comes back here: not in circles. Short enough for a cable pulled and put back. */
    private const val AGAIN_AFTER_MS = 10_000L

    private val main = Handler(Looper.getMainLooper())
    private var switchedAt = 0L

    /** A host is there (a charger never is) and wants nothing of what the phone offers. */
    fun ignored(connected: Boolean, configured: Boolean, accessory: Boolean, mtp: Boolean): Boolean =
        connected && !configured && !accessory && !mtp

    fun watch(context: Context) {
        val app = context.applicationContext
        val switch = Runnable { offerFiles(app) }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                main.removeCallbacks(switch)
                fun on(key: String) = i.getBooleanExtra(key, false)
                if (ignored(on("connected"), on("configured"), on("accessory"), on("mtp"))) main.postDelayed(switch, SETTLE_MS)
            }
        }
        // Sticky: a car already plugged in is told of at once.
        runCatching { ContextCompat.registerReceiver(app, receiver, IntentFilter(ACTION_USB_STATE), ContextCompat.RECEIVER_NOT_EXPORTED) }
    }

    internal fun offerFiles(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (switchedAt != 0L && now - switchedAt < AGAIN_AFTER_MS) return
        if (!Privileged.now(context).appLauncher) {
            byHand(context)
            return
        }
        switchedAt = now
        thread(name = "aare-usb-mode", isDaemon = true) {
            val ok = AppLauncher.command(context) { it.usbFileTransfer() }
            DiagLog.add("USB: the car ignored the phone, file transfer ${if (ok) "turned on for it" else "could not be turned on"}")
            if (!ok) byHand(context)
        }
    }

    private fun byHand(context: Context) {
        DiagLog.add("USB: the car ignores the phone as it is; asked for File transfer by hand")
        ProjectionService.usbIgnoredNotice(context)
    }
}
