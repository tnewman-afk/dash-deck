package net.prototux.aare.setup;

import android.os.Bundle;

/**
 * The setup helper Shizuku runs with adb (shell) rights (ShellSetupService). Each call runs one
 * command that ShizukuSetup builds, for the caller's user, and returns a Bundle with "command",
 * "exit" and "output". It runs nothing else.
 */
interface IShellSetup {
    /** pm grant, for one of the runtime permissions AARE's setup asks for (others are refused). */
    Bundle grantPermission(String permission) = 1;

    /** cmd notification allow_listener, for AARE's notification listener. */
    Bundle allowNotificationListener() = 2;

    /** pm enable, or pm disable-user, for Google's Android Auto. */
    Bundle setAndroidAutoEnabled(boolean enabled) = 3;

    /** cmd appops set, for one of Xiaomi's own switches (HyperOs.Op, by its number; others are refused). */
    Bundle allowHyperOsOp(int code) = 4;

    /** cmd deviceidle whitelist, for AARE's package. */
    Bundle exemptFromBattery() = 5;

    /** cmd notification allow_dnd, for AARE's package. */
    Bundle allowDoNotDisturb() = 6;

    /** Adds AARE's touch service to the accessibility services that are on; every other one stays. */
    Bundle enableTouchService() = 7;

    /** cmd appops set PROJECT_MEDIA, for AARE's package. */
    Bundle allowScreenCapture() = 8;

    /** Makes file transfer the USB default while unlocked, and reads back that it is. */
    Bundle defaultFileTransfer() = 9;

    /** Shizuku's user-service teardown call. */
    void destroy() = 16777114;
}
