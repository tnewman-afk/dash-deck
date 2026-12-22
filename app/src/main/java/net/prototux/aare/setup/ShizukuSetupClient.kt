package net.prototux.aare.setup

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import net.prototux.aare.DiagLog
import net.prototux.aare.Settings
import net.prototux.aare.R
import net.prototux.aare.permissions.Capability
import net.prototux.aare.privileged.HelperBinding
import net.prototux.aare.privileged.Privileged
import net.prototux.aare.privileged.ShizukuHelper

/**
 * AARE's side of the Shizuku setup: binds [ShellSetupService] for one task, runs its commands,
 * logs each one with its result in the connection log, and checks the outcome itself.
 * Every call blocks: run them off the main thread.
 */
class ShizukuSetupClient(context: Context) {
    private val context = context.applicationContext

    /**
     * Allows everything still missing that the shell may allow, one step after the other: a step
     * that fails doesn't stop the next. Null if the helper didn't start. Otherwise what is still
     * missing afterwards, asked of the phone, each with what its command said (blank: nothing).
     */
    fun grantEverything(): Map<SetupStep, String>? = withHelper { s ->
        val said = SetupStep.missing(context).associateWith { step ->
            runCatching { grant(s, step) }.onFailure { Log.w(TAG, "$step", it) }.getOrElse { it.message.orEmpty() }
        }
        // Some take a moment to be seen from here.
        for (i in 1..10) { if (SetupStep.missing(context).isEmpty()) break; Thread.sleep(100) }
        SetupStep.missing(context).associateWith { said[it].orEmpty() }
    }

    /** Runs [step]'s commands; what the first one that failed said, or blank. */
    private fun grant(s: IShellSetup, step: SetupStep): String {
        val sdk = Build.VERSION.SDK_INT
        val calls: List<() -> Bundle> = when (step) {
            SetupStep.PERMISSIONS -> ShizukuSetup.toGrant(SetupPermissions.forSdk(sdk)) { Capability.hasPermission(context, it) }
                .map { p -> { s.grantPermission(p) } }
            SetupStep.NOTIFICATIONS -> listOf(s::allowNotificationListener)
            SetupStep.HYPEROS -> HyperOs.off(context).map { op -> { s.allowHyperOsOp(op.code) } }
            SetupStep.BATTERY -> listOf(s::exemptFromBattery)
            SetupStep.USB_MODE -> listOf({ s.defaultFileTransfer().also { Settings(context).usbDefaultSet = it.getInt(ShellSetupService.KEY_EXIT, -1) == 0 } })
            SetupStep.LOCATION_ALWAYS -> listOf({ s.grantPermission(android.Manifest.permission.ACCESS_BACKGROUND_LOCATION) })
            SetupStep.DO_NOT_DISTURB -> listOf(s::allowDoNotDisturb)
            SetupStep.TOUCH -> listOf(s::enableTouchService)
            SetupStep.VIDEOS -> listOf({ s.grantPermission(SetupPermissions.videos(sdk)) })
            SetupStep.SCREEN_CAPTURE -> listOf(s::allowScreenCapture)
        }
        // All of them, even after one that failed.
        return calls.map { logged(it()) }.firstOrNull { !it.ok }?.failure().orEmpty()
    }

    fun androidAutoState(): ShizukuSetup.AndroidAutoState = ShizukuSetup.androidAutoState(
        runCatching { context.packageManager.getApplicationEnabledSetting(ShizukuSetup.ANDROID_AUTO) }.getOrNull(),
    )

    /** pm enable / pm disable-user for Android Auto; null if it worked, else what went wrong. */
    fun setAndroidAutoEnabled(enabled: Boolean): String? {
        val r = withHelper { logged(it.setAndroidAutoEnabled(enabled)) } ?: return context.getString(R.string.shizuku_setup_helper_failed)
        val want = if (enabled) ShizukuSetup.AndroidAutoState.ENABLED else ShizukuSetup.AndroidAutoState.DISABLED
        return if (androidAutoState() == want) null else r.failure()
    }

    private class Result(val command: String, val exit: Int, val output: String) {
        val ok get() = ShizukuSetup.succeeded(exit, output)
        fun failure() = output.lineSequence().firstOrNull { it.isNotBlank() } ?: "exit code $exit"
    }

    private fun logged(b: Bundle): Result {
        val r = Result(b.getString(ShellSetupService.KEY_COMMAND).orEmpty(), b.getInt(ShellSetupService.KEY_EXIT, -1),
            b.getString(ShellSetupService.KEY_OUTPUT).orEmpty())
        DiagLog.add("Shizuku setup: ${r.command} -> ${if (r.ok) "ok" else "failed (${r.exit})"}" +
            if (r.output.isNotEmpty()) ": ${r.output.lineSequence().first()}" else "")
        return r
    }

    /** Binds the helper, runs [block], and removes the helper again (it isn't needed afterwards). */
    private fun <T> withHelper(block: (IShellSetup) -> T): T? {
        if (!Privileged.now(context).setupGrants) return null
        val args = ShizukuHelper.args(context, ShellSetupService::class.java, "setup")
        val binding = HelperBinding(ShizukuHelper(args, IShellSetup.Stub::asInterface, remove = true))
        try {
            val s = binding.connect(8_000)
            if (s == null) {
                binding.bindError?.let { Log.w(TAG, "Shizuku bind", it) }
                DiagLog.add("Shizuku setup: the helper didn't start")
                return null
            }
            return runCatching { block(s) }.onFailure { Log.w(TAG, "setup helper", it) }.getOrNull()
        } finally {
            binding.release()
        }
    }

    companion object {
        private const val TAG = "AareShizukuSetup"
    }
}
