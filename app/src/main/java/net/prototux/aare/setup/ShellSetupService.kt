package net.prototux.aare.setup

import android.content.ComponentName
import android.content.Context
import android.os.Binder
import android.os.Build
import android.os.Bundle
import android.os.Parcel
import android.util.Log
import kotlin.system.exitProcess
import net.prototux.aare.BuildConfig
import net.prototux.aare.mirror.MirrorTouchService
import net.prototux.aare.notify.CarNotificationListener
import net.prototux.aare.privileged.HelperCaller
import net.prototux.aare.privileged.runFixed

/**
 * Runs AARE's setup commands in a process that Shizuku starts with adb (shell) rights: granting
 * AARE's own permissions and notification access, and disabling or enabling Google's Android
 * Auto. Only the commands [ShizukuSetup] builds, for AARE's package and the caller's user: no call
 * takes a command line.
 */
class ShellSetupService : IShellSetup.Stub {
    /** The only uid served ([HelperCaller]). */
    private val appUid: Int

    constructor() : this(null)

    /** Shizuku passes a Context (made for AARE's package) when the service has this constructor. */
    constructor(context: Context?) {
        appUid = HelperCaller.ofShizuku(context)
    }

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        HelperCaller.enforce(code, appUid, TAG)
        return super.onTransact(code, data, reply, flags)
    }

    override fun grantPermission(permission: String): Bundle {
        val user = callerUser()
        if (!ShizukuSetup.mayGrant(permission, Build.VERSION.SDK_INT)) return result("pm grant $permission", -1, "not a permission AARE's setup asks for")
        return run(ShizukuSetup.grant(BuildConfig.APPLICATION_ID, permission, user))
    }

    override fun allowNotificationListener(): Bundle {
        val component = ComponentName(BuildConfig.APPLICATION_ID, CarNotificationListener::class.java.name).flattenToString()
        return run(ShizukuSetup.allowListener(component, callerUser()))
    }

    override fun allowHyperOsOp(code: Int): Bundle {
        val user = callerUser()
        val op = HyperOs.Op.entries.firstOrNull { it.code == code } ?: return result("appops set $code", -1, "not a switch AARE's setup asks for")
        return run(ShizukuSetup.allowHyperOsOp(BuildConfig.APPLICATION_ID, op, user))
    }

    override fun exemptFromBattery(): Bundle = run(ShizukuSetup.exemptFromBattery(BuildConfig.APPLICATION_ID))

    override fun allowDoNotDisturb(): Bundle = run(ShizukuSetup.allowDoNotDisturb(BuildConfig.APPLICATION_ID, callerUser()))

    override fun allowScreenCapture(): Bundle = run(ShizukuSetup.allowScreenCapture(BuildConfig.APPLICATION_ID, callerUser()))

    override fun enableTouchService(): Bundle {
        val user = callerUser()
        val read = runFixed(ShizukuSetup.readAccessibility(user), TIMEOUT_MS, MAX_SETTING)
        // Not read whole, the list can't be written back: another app's service would be switched off.
        if (!read.ok || read.output.length >= MAX_SETTING) return result("settings get accessibility", -1, "the services that are on could not be read")
        val component = ComponentName(BuildConfig.APPLICATION_ID, MirrorTouchService::class.java.name).flattenToString()
        val written = run(ShizukuSetup.writeAccessibility(ShizukuSetup.withService(read.output, component), user))
        if (written.getInt(KEY_EXIT) != 0) return written
        return run(ShizukuSetup.accessibilityOn(user))
    }

    override fun defaultFileTransfer(): Bundle {
        val set = run(ShizukuSetup.DEFAULT_FILE_TRANSFER)
        if (set.getInt(KEY_EXIT) != 0) return set
        val state = runFixed(ShizukuSetup.USB_STATE, TIMEOUT_MS, MAX_USB_STATE)
        return if (ShizukuSetup.defaultsToFiles(state.output)) set else result("svc usb", -1, "the USB default didn't change")
    }

    override fun setAndroidAutoEnabled(enabled: Boolean): Bundle {
        val user = callerUser()
        return run(if (enabled) ShizukuSetup.enableAndroidAuto(user) else ShizukuSetup.disableAndroidAuto(user))
    }

    override fun destroy() = exitProcess(0)

    private fun callerUser() = ShizukuSetup.userId(Binder.getCallingUid())

    /** Runs [argv] as this process (no shell in between), waits for it, and logs what it said. */
    private fun run(argv: List<String>): Bundle {
        val line = argv.joinToString(" ")
        val r = runFixed(argv, TIMEOUT_MS, MAX_OUTPUT)
        val exit = r.exit ?: -1
        val output = when {
            r.startFailure != null -> r.startFailure.message ?: r.startFailure.toString()
            r.timedOut -> "timed out"
            else -> r.output
        }
        Log.i(TAG, "$line -> $exit${if (output.isNotEmpty()) ": $output" else ""}")
        return result(line, exit, output)
    }

    private fun result(command: String, exit: Int, output: String) = Bundle().apply {
        putString(KEY_COMMAND, command)
        putInt(KEY_EXIT, exit)
        putString(KEY_OUTPUT, output)
    }

    companion object {
        private const val TAG = "AareShellSetup"
        private const val TIMEOUT_MS = 15_000L
        private const val MAX_OUTPUT = 2000
        private const val MAX_SETTING = 20_000
        private const val MAX_USB_STATE = 400_000
        const val KEY_COMMAND = "command"
        const val KEY_EXIT = "exit"
        const val KEY_OUTPUT = "output"
    }
}
