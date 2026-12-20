package com.dsh.adbtools;

import android.app.Activity;
import android.os.AsyncTask;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Toast;
import android.widget.Toolbar;

import java.util.ArrayList;
import java.util.List;

/** 设备信息：型号/品牌/序列号/系统/分辨率/DPI/CPU/电池/网络/存储等 */
public class DeviceInfoActivity extends Activity {
    private Adb adb;
    private ListView list;
    private ArrayAdapter<String> adapter;

    private static final String[][] PROPS = {
            {"设备名称", "ro.product.model"},
            {"品牌", "ro.product.brand"},
            {"厂商", "ro.product.manufacturer"},
            {"产品代号", "ro.product.device"},
            {"序列号", "ro.serialno"},
            {"Android 版本", "ro.build.version.release"},
            {"SDK 版本", "ro.build.version.sdk"},
            {"兼容 SDK", "ro.build.version.compatible_sdk"},
            {"安全补丁级别", "ro.build.version.security_patch"},
            {"版本名", "ro.build.display.id"},
            {"架构", "ro.product.cpu.abi"},
            {"指令集", "ro.product.cpu.abilist"},
            {"屏幕密度", "ro.sf.lcd_density"},
            {"语言", "ro.product.locale"},
            {"启动时间", "ro.build.date"},
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.list_activity);
        adb = new Adb(this);
        setActionBar((Toolbar) findViewById(R.id.toolbar));
        getActionBar().setTitle(R.string.tool_device_info);
        list = findViewById(android.R.id.list);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>());
        list.setAdapter(adapter);
        load();
    }

    private void load() {
        new AsyncTask<Void, Void, List<String>>() {
            @Override protected List<String> doInBackground(Void... v) {
                List<String> out = new ArrayList<>();
                for (String[] p : PROPS) {
                    Adb.Result r = adb.getProp(p[1]);
                    out.add(p[0] + "：" + (r.output.isEmpty() ? "未知" : r.output.trim()));
                }
                // 动态信息
                out.add("分辨率：" + val(adb.shell("wm size")));
                out.add("内存：" + val(adb.shell("cat /proc/meminfo | head -3")));
                out.add("电量：" + val(adb.shell("dumpsys battery | grep level")));
                out.add("存储：" + val(adb.shell("df -h /data")));
                out.add("CPU 核心数：" + val(adb.shell("nproc")));
                out.add("网络类型：" + val(adb.shell("getprop gsm.network.type")));
                out.add("运营商：" + val(adb.shell("getprop gsm.operator.alpha")));
                out.add("WiFi SSID：" + val(adb.shell("dumpsys wifi | grep -m1 SSID")));
                out.add("IP 地址：" + val(adb.shell("ip addr show wlan0 | grep 'inet '")));
                return out;
            }
            @Override protected void onPostExecute(List<String> r) {
                adapter.clear(); adapter.addAll(r); adapter.notifyDataSetChanged();
            }
        }.execute();
    }

    private String val(Adb.Result r) {
        return r.output.isEmpty() ? "未知" : r.output.trim().replace("\n", " ");
    }
}
