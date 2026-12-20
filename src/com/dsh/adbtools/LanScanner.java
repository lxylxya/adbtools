package com.dsh.adbtools;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.util.Log;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 局域网 ADB 设备扫描器。
 * 扫描本机所在 /24 网段的 5555 端口，只返回私网 IP，按地址顺序排列。
 */
public class LanScanner {
    private final Context ctx;

    public interface Callback {
        void onResult(List<String> ips, String localIp);
    }

    public LanScanner(Context ctx) {
        this.ctx = ctx;
    }

    /** 获取本机 WLAN IP（小端转换为点分十进制） */
    public String getLocalIp() {
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext()
                    .getSystemService(Context.WIFI_SERVICE);
            if (wm == null) return null;
            int ip = wm.getConnectionInfo().getIpAddress();
            if (ip == 0) return null;
            return String.format("%d.%d.%d.%d",
                    ip & 0xff, (ip >> 8) & 0xff, (ip >> 16) & 0xff, (ip >> 24) & 0xff);
        } catch (Exception e) {
            return null;
        }
    }

    /** 是否为私网/局域网 IP */
    public static boolean isPrivateIp(String ip) {
        if (ip == null) return false;
        String[] p = ip.split("\\.");
        if (p.length != 4) return false;
        try {
            int a = Integer.parseInt(p[0]);
            int b = Integer.parseInt(p[1]);
            if (a == 10) return true;                       // 10.0.0.0/8
            if (a == 192 && b == 168) return true;          // 192.168.0.0/16
            if (a == 172 && b >= 16 && b <= 31) return true; // 172.16.0.0/12
            return false;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** 探测某 IP 的 5555 端口是否开放 */
    private static boolean probe(String ip, int port, int timeoutMs) {
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress(ip, port), timeoutMs);
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            try { s.close(); } catch (Exception ignored) {}
        }
    }

    /** 异步扫描整个网段 */
    public void scan(final Callback cb) {
        final String local = getLocalIp();
        new Thread(() -> {
            final List<String> found = Collections.synchronizedList(new ArrayList<String>());
            if (local == null || !isPrivateIp(local)) {
                if (cb != null) cb.onResult(found, local);
                return;
            }
            final String[] seg = local.split("\\.");
            final String prefix = seg[0] + "." + seg[1] + "." + seg[2] + ".";
            int myLast = Integer.parseInt(seg[3]);

            ExecutorService pool = Executors.newFixedThreadPool(24);
            final CountDownLatch latch = new CountDownLatch(254);
            for (int i = 1; i <= 254; i++) {
                final int last = i;
                pool.execute(() -> {
                    try {
                        String ip = prefix + last;
                        if (last != myLast && isPrivateIp(ip) && probe(ip, 5555, 250)) {
                            found.add(ip);
                        }
                    } catch (Exception ignored) {
                    } finally {
                        latch.countDown();
                    }
                });
            }
            try {
                latch.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            pool.shutdownNow();

            List<String> result = new ArrayList<>();
            for (String ip : found) {
                if (!result.contains(ip)) result.add(ip);
            }
            Collections.sort(result, (l, r) -> {
                int a = Integer.parseInt(l.substring(l.lastIndexOf('.') + 1));
                int b = Integer.parseInt(r.substring(r.lastIndexOf('.') + 1));
                return a - b;
            });
            if (cb != null) cb.onResult(result, local);
        }, "lan-scan").start();
    }
}
