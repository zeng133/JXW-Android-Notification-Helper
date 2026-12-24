package com.zeng133.jxwnotificationhelper;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

final class RootShell {

    private RootShell() {
    }

    static Result runReadOnlyDiagnostics() {
        // This command is intentionally fixed. No user-provided shell text is accepted.
        String command =
                "echo '=== ROOT ==='; " +
                "id; " +
                "echo '=== DEVICE ==='; " +
                "echo sdk=$(getprop ro.build.version.sdk); " +
                "echo release=$(getprop ro.build.version.release); " +
                "echo abi=$(getprop ro.product.cpu.abi); " +
                "echo current_user=$(am get-current-user); " +
                "echo '=== SETTINGS ==='; " +
                "echo zen_mode=$(settings get global zen_mode); " +
                "echo device_provisioned=$(settings get global device_provisioned); " +
                "echo '=== SERVICES ==='; " +
                "service check notification; " +
                "echo systemui_pid=$(pidof com.android.systemui); " +
                "echo '=== NOTIFICATION LISTENER / ZEN ==='; " +
                "dumpsys notification | grep -E 'NotificationListeners|All notification listeners|Snoozed notification listeners|manualRule=|zenMode=' | head -n 25";

        Process process = null;
        try {
            process = new ProcessBuilder("su", "-c", command)
                    .redirectErrorStream(true)
                    .start();

            // Poll exitValue instead of Process.waitFor(timeout), which is not
            // available on every Android release supported by this app (API 21+).
            long deadline = System.currentTimeMillis() + 15000L;
            int exitCode = -1;
            boolean finished = false;
            while (System.currentTimeMillis() < deadline) {
                try {
                    exitCode = process.exitValue();
                    finished = true;
                    break;
                } catch (IllegalThreadStateException stillRunning) {
                    Thread.sleep(100L);
                }
            }

            if (!finished) {
                process.destroy();
                return new Result(false, -1,
                        "Root 命令超时（15 秒）。请检查 Magisk 授权弹窗或 su 管理器。");
            }

            String output = readFully(process.getInputStream());
            if (exitCode != 0) {
                return new Result(false, exitCode, output + "\nRoot 命令退出码：" + exitCode);
            }
            return new Result(true, exitCode, output);
        } catch (Exception e) {
            if (process != null) process.destroy();
            return new Result(false, -1,
                    "无法调用 su：" + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private static String readFully(InputStream input) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[2048];
        int count;
        while ((count = input.read(buffer)) != -1) {
            output.write(buffer, 0, count);
            if (output.size() > 48 * 1024) break;
        }
        return new String(output.toByteArray(), StandardCharsets.UTF_8).trim();
    }

    static final class Result {
        final boolean success;
        final int exitCode;
        final String output;

        Result(boolean success, int exitCode, String output) {
            this.success = success;
            this.exitCode = exitCode;
            this.output = output;
        }
    }
}
