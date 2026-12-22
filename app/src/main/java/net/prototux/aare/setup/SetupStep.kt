package net.prototux.aare.setup

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.StringRes
import net.prototux.aare.R
import net.prototux.aare.audio.CaptureMethods
import net.prototux.aare.permissions.Capability

/**
 * Everything "Set up everything" sees to, in the order it is done and shown: what each is for, how
 * to allow it by hand, and the screen where that is done. Whether one is allowed is always asked of
 * the phone ([granted]), never taken from a command that said it worked (but see [USB_MODE]).
 */
enum class SetupStep(
    @StringRes val title: Int,
    @StringRes val why: Int,
    @StringRes val how: Int,
    /** A drive needs it. The others are for one feature each, and are asked for once only. */
    val essential: Boolean,
) {
    PERMISSIONS(R.string.step_permissions, R.string.step_permissions_why, R.string.step_permissions_how, essential = true) {
        override fun granted(context: Context) = Capability.RUNTIME_PERMISSIONS.granted(context)
    },
    NOTIFICATIONS(R.string.step_notifications, R.string.step_notifications_why, R.string.step_notifications_how, essential = true) {
        override fun granted(context: Context) = Capability.NOTIFICATION_LISTENER.granted(context)
        override fun screen(context: Context) = Capability.NOTIFICATION_LISTENER.fixIntent(context)
    },
    HYPEROS(R.string.step_hyperos, R.string.step_hyperos_why, R.string.step_hyperos_how, essential = true) {
        override fun applies(context: Context) = HyperOs.onThisPhone(context)
        override fun granted(context: Context) = HyperOs.off(context).isEmpty()
        /** Autostart is on another page than the other two: that one once they are on. */
        override fun screen(context: Context) =
            if (HyperOs.off(context) == listOf(HyperOs.Op.AUTOSTART)) Capability.appDetails(context) else HyperOs.settingsPage(context)
    },
    BATTERY(R.string.step_battery, R.string.step_battery_why, R.string.step_battery_how, essential = true) {
        override fun applies(context: Context) = HyperOs.onThisPhone(context)
        override fun granted(context: Context) = HyperOs.batteryExempt(context)
    },
    /** The one the app can't read back itself: the helper does, and the setting remembers it. By hand, opening the page counts. */
    USB_MODE(R.string.step_usb, R.string.step_usb_why, R.string.step_usb_how, essential = true) {
        override fun granted(context: Context) = net.prototux.aare.Settings(context).usbDefaultSet
        override fun screen(context: Context) = Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        override fun opened(context: Context) { net.prototux.aare.Settings(context).usbDefaultSet = true }
    },
    LOCATION_ALWAYS(R.string.step_location, R.string.step_location_why, R.string.step_location_how, essential = false) {
        override fun applies(context: Context) = Capability.BACKGROUND_LOCATION.appliesOn(Build.VERSION.SDK_INT)
        override fun granted(context: Context) = Capability.BACKGROUND_LOCATION.granted(context)
    },
    DO_NOT_DISTURB(R.string.step_dnd, R.string.step_dnd_why, R.string.step_dnd_how, essential = false) {
        override fun granted(context: Context) = Capability.DO_NOT_DISTURB.granted(context)
        override fun screen(context: Context) = Capability.DO_NOT_DISTURB.fixIntent(context)
    },
    TOUCH(R.string.step_touch, R.string.step_touch_why, R.string.step_touch_how, essential = false) {
        override fun granted(context: Context) = Capability.ACCESSIBILITY_TOUCH.granted(context)
        override fun screen(context: Context) = Capability.ACCESSIBILITY_TOUCH.fixIntent(context)
    },
    VIDEOS(R.string.step_videos, R.string.step_videos_why, R.string.step_videos_how, essential = false) {
        override fun granted(context: Context) = Capability.hasPermission(context, SetupPermissions.videos(Build.VERSION.SDK_INT))
    },
    SCREEN_CAPTURE(R.string.step_capture, R.string.step_capture_why, R.string.step_capture_how, essential = false) {
        override fun applies(context: Context) = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        override fun granted(context: Context) = CaptureMethods.consentWithoutAsking(context)
        /** No screen of Android's has it: without Shizuku, Android asks each time instead. */
        override fun screen(context: Context): Intent? = null
    };

    open fun applies(context: Context): Boolean = true
    abstract fun granted(context: Context): Boolean
    /** Where it is allowed by hand; the app's own page in the system settings unless there is a closer one. */
    open fun screen(context: Context): Intent? = Capability.appDetails(context)

    /** The user went to [screen] for it from the guide. */
    open fun opened(context: Context) {}

    companion object {
        fun missing(context: Context): List<SetupStep> = missing({ it.applies(context) }, { it.granted(context) })

        fun missing(applies: (SetupStep) -> Boolean, granted: (SetupStep) -> Boolean): List<SetupStep> =
            entries.filter { applies(it) && !granted(it) }

        /** Whether the setup card still has something to offer besides what a drive needs: only until it was [offered]. */
        fun extrasToOffer(missing: List<SetupStep>, offered: Boolean): Boolean = !offered && missing.any { !it.essential }
    }
}
