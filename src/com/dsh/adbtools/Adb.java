package com.dsh.adbtools;

import android.content.Context;
import android.os.Build;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * ADB 命令执行封装：把 assets 中的 adb/fastboot 释放到私有目录并执行。
 * adb 是 Apache License 2.0 开源工具。
 */
public class Adb {
    private final Context ctx;
    private final File adbBin;
    private final File fastbootBin;

    public Adb(Context ctx) {
        this.ctx = ctx;
        File dir = new File(ctx.getFilesDir(), "bin");
        if (!dir.exists()) dir.mkdirs();
        adbBin = new File(dir, "adb");
        fastbootBin = new File(dir, "fastboot");
        releaseAsset("adb", adbBin);
        releaseAsset("fastboot", fastbootBin);
    }

    private void releaseAsset(String name, File out) {
        try {
            if (out.exists() && out.length() > 0) return;
            InputStream in = ctx.getAssets().open(name);
            OutputStream os = new FileOutputStream(out);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            in.close();
            os.close();
            out.setExecutable(true, false);
        } catch (Exception e) {
            // 忽略：某些环境无法释放，调用时返回错误
        }
    }

    /** 设置 adb 的 Master 端口环境变量（本 App 自启 server 用） */
    private String[] withEnv(String[] cmd) {
        return cmd;
    }

    /** 执行一条 adb 命令，返回 stdout+stderr */
    public Result run(String... args) {
        List<String> cmd = new ArrayList<>();
        cmd.add(adbBin.getAbsolutePath());
        for (String a : args) cmd.add(a);
        return exec(cmd, 30000);
    }

    /** 执行 shell 命令：adb shell <cmd> */
    public Result shell(String shellCmd) {
        return run("shell", shellCmd);
    }

    /** 执行 adb shell 并以 root 运行（su -c），需设备已 root */
    public Result shellRoot(String shellCmd) {
        return run("shell", "su -c '" + shellCmd.replace("'", "'\\''") + "'");
    }

    /** fastboot 命令 */
    public Result fastboot(String... args) {
        List<String> cmd = new ArrayList<>();
        cmd.add(fastbootBin.getAbsolutePath());
        for (String a : args) cmd.add(a);
        return exec(cmd, 30000);
    }

    /** 连接设备 IP:port */
    public Result connect(String host) {
        return run("connect", host);
    }

    /** 断开设备 */
    public Result disconnect(String host) {
        return run("disconnect", host);
    }

    /** 重启 adb 服务 */
    public Result restartServer() {
        Result r1 = run("kill-server");
        Result r2 = run("start-server");
        return new Result(r1.ok && r2.ok,
                r1.output + "\n" + r2.output);
    }

    /** 列出已连接设备 */
    public Result devices() {
        return run("devices", "-l");
    }

    /** 安装 APK */
    public Result install(String apkPath, boolean keepData) {
        if (keepData) return run("install", "-r", apkPath);
        return run("install", apkPath);
    }

    /** 卸载应用 */
    public Result uninstall(String pkg, boolean keepData) {
        if (keepData) return run("uninstall", "-k", pkg);
        return run("uninstall", pkg);
    }

    /** 清除应用数据/缓存 */
    public Result clearApp(String pkg, boolean data) {
        if (data) return shell("pm clear " + pkg);
        return shell("rm -rf /data/data/" + pkg + "/cache /sdcard/Android/data/" + pkg + "/cache");
    }

    /** 启用/停用应用 */
    public Result setEnabled(String pkg, boolean enable) {
        return shell("pm " + (enable ? "enable" : "disable") + " " + pkg);
    }

    /** 强制停止应用 */
    public Result forceStop(String pkg) {
        return shell("am force-stop " + pkg);
    }

    /** 列出应用包 */
    public Result listPackages(boolean includeSystem) {
        if (includeSystem) return shell("pm list packages -f");
        return shell("pm list packages -3 -f");
    }

    /** 获取设备属性 */
    public Result getProp(String key) {
        return shell("getprop " + key);
    }

    /** 修改 DPI */
    public Result setDpi(int dpi) {
        return shell("wm density " + dpi);
    }

    /** 重启到指定模式 */
    public Result reboot(String mode) {
        if (mode == null || mode.isEmpty()) return shell("reboot");
        return shell("reboot " + mode); // recovery / bootloader(fastboot)
    }

    /** 截图到设备文件，再 pull 到本机 */
    public Result screenshot(String remotePath) {
        return shell("screencap -p " + remotePath);
    }

    public Result pull(String remote, String local) {
        return run("pull", remote, local);
    }

    public Result push(String local, String remote) {
        return run("push", local, remote);
    }

    /** 列出进程 */
    public Result processes() {
        return shell("ps -A");
    }

    /** 杀死进程 */
    public Result killProcess(String pid) {
        return shell("kill -9 " + pid);
    }

    /** 保持唤醒 */
    public Result keepAwake(boolean on) {
        return shell("settings put global stay_on_while_plugged_in " + (on ? "7" : "0"));
    }

    /** 文件列表 */
    public Result listDir(String path) {
        return shell("ls -la \"" + path.replace("\"", "") + "\"");
    }

    /** 删除文件 */
    public Result deleteFile(String path) {
        return shell("rm -rf \"" + path.replace("\"", "") + "\"");
    }

    /** 重命名/移动 */
    public Result moveFile(String from, String to) {
        return shell("mv \"" + from + "\" \"" + to + "\"");
    }

    /** 读取文件内容 */
    public Result readFile(String path) {
        return shell("cat \"" + path.replace("\"", "") + "\"");
    }

    /** 执行外部命令（用于 pairing 等额外参数） */
    public Result exec(String... args) {
        List<String> cmd = new ArrayList<>();
        cmd.add(adbBin.getAbsolutePath());
        for (String a : args) cmd.add(a);
        return exec(cmd, 30000);
    }

    private Result exec(List<String> cmd, int timeoutMs) {
        StringBuilder out = new StringBuilder();
        try {
            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            Thread t = new Thread(() -> {
                try {
                    BufferedReader r = new BufferedReader(new java.io.InputStreamReader(p.getInputStream()));
                    String line;
                    while ((line = r.readLine()) != null) out.append(line).append("\n");
                } catch (IOException ignored) {}
            });
            t.start();
            boolean finished = p.waitFor(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS);
            if (!finished) {
                p.destroyForcibly();
                out.append("\n(超时)");
                return new Result(false, out.toString());
            }
            t.join(1000);
            return new Result(p.exitValue() == 0, out.toString().trim());
        } catch (Exception e) {
            return new Result(false, e.toString());
        }
    }

    public static class Result {
        public final boolean ok;
        public final String output;
        public Result(boolean ok, String output) { this.ok = ok; this.output = output == null ? "" : output; }
        @Override public String toString() { return output; }
    }
}
