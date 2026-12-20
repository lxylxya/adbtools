package com.dsh.adbtools;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.AsyncTask;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.Toolbar;

/** 已连接主页：顶部标签 + 功能网格（对齐原 App 的连接后设备页面） */
public class DeviceHomeActivity extends Activity {
    private Adb adb;
    private String device;
    private GridView grid;
    private LinearLayout tabs;
    private int currentTab = 0;

    private final String[] TABS = {"应用", "文件", "信息", "工具", "更多"};

    // 各标签页的功能项
    private final String[][] ITEMS = {
            {"应用管理", "安装 APK", "进程管理"},
            {"文件管理", "截屏", "下载文件"},
            {"设备信息", "修改 DPI", "保持唤醒"},
            {"Shell 终端", "高级重启", "应用激活", "投屏遥控"},
            {"重启 ADB 服务", "无线配对", "设置", "关于"}
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.device_home);
        adb = new Adb(this);
        device = getIntent().getStringExtra("device");

        Toolbar toolbar = findViewById(R.id.toolbar);
        setActionBar(toolbar);
        getActionBar().setTitle("设备 · " + (device == null ? "" : device));
        getActionBar().setDisplayHomeAsUpEnabled(true);

        grid = findViewById(R.id.toolGrid);
        tabs = findViewById(R.id.tabs);
        buildTabs();
        showTab(0);
    }

    @Override
    public boolean onNavigateUp() {
        finish();
        return true;
    }

    private void buildTabs() {
        tabs.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            TextView t = new TextView(this);
            t.setText(TABS[i]);
            t.setTextSize(15);
            t.setPadding(28, 12, 28, 12);
            t.setOnClickListener(v -> { currentTab = idx; showTab(idx); updateTabColors(); });
            tabs.addView(t);
        }
        updateTabColors();
    }

    private void updateTabColors() {
        for (int i = 0; i < tabs.getChildCount(); i++) {
            TextView t = (TextView) tabs.getChildAt(i);
            if (i == currentTab) {
                t.setTextColor(getResources().getColor(R.color.primary));
                t.setBackgroundColor(getResources().getColor(R.color.surface));
            } else {
                t.setTextColor(getResources().getColor(R.color.text_secondary));
                t.setBackgroundColor(getResources().getColor(R.color.bg));
            }
        }
    }

    private void showTab(int tab) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, ITEMS[tab]);
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, pos, id) -> onItemClick(tab, pos));
    }

    private void onItemClick(int tab, int pos) {
        String name = ITEMS[tab][pos];
        switch (name) {
            case "应用管理": startActivity(new Intent(this, AppManagerActivity.class)); break;
            case "文件管理": startActivity(new Intent(this, FileManagerActivity.class)); break;
            case "设备信息": startActivity(new Intent(this, DeviceInfoActivity.class)); break;
            case "进程管理": startActivity(new Intent(this, ProcessManagerActivity.class)); break;
            case "Shell 终端": startActivity(new Intent(this, TerminalActivity.class)); break;
            case "安装 APK": pickApk(); break;
            case "截屏": screenshot(); break;
            case "修改 DPI": dpiDialog(); break;
            case "保持唤醒": keepAwake(); break;
            case "高级重启": rebootDialog(); break;
            case "应用激活": info(getString(R.string.tool_activate), "需要 Shizuku 授权，通过标准 Shell 接口激活。"); break;
            case "投屏遥控": info(getString(R.string.tool_screencast), "使用开源 scrcpy 方案，需设备允许模拟点击。"); break;
            case "重启 ADB 服务": restartAdb(); break;
            case "无线配对": info(R.string.connect_pair, "在开发者选项的无线调试里查看配对码。"); break;
            case "设置": startActivity(new Intent(this, SettingsActivity.class)); break;
            case "关于": info("关于", "ADB 工具箱 v1.1 · 原创实现"); break;
            case "下载文件": info("下载文件", "请在文件管理页选择文件后下载。"); break;
        }
    }

    private void pickApk() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("application/vnd.android.package-archive");
        startActivityForResult(i, 1001);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 1001 && res == RESULT_OK && data != null) {
            String path = data.getData().getPath();
            if (path == null) { toast("无法读取文件"); return; }
            final String p = path;
            new AlertDialog.Builder(this).setTitle("安装应用").setMessage("确定安装 " + p + " ?")
                    .setPositiveButton(R.string.ok, (d, w) -> {
                        new AsyncTask<String, Void, Adb.Result>() {
                            @Override protected Adb.Result doInBackground(String... a) { return adb.install(a[0], true); }
                            @Override protected void onPostExecute(Adb.Result r) { toast(r.ok ? "安装完成" : "失败: " + r.output); }
                        }.execute(p);
                    }).setNegativeButton(R.string.cancel, null).show();
        }
    }

    private void screenshot() {
        new AsyncTask<Void, Void, Adb.Result>() {
            @Override protected Adb.Result doInBackground(Void... v) {
                String remote = "/sdcard/Pictures/adbtools_shot.png";
                Adb.Result r = adb.screenshot(remote);
                if (!r.ok) return r;
                new java.io.File(getExternalFilesDir("screenshots").getPath()).mkdirs();
                return adb.pull(remote, getExternalFilesDir("screenshots") + "/shot_" + System.currentTimeMillis() + ".png");
            }
            @Override protected void onPostExecute(Adb.Result r) { toast(r.ok ? "截图已保存" : "失败: " + r.output); }
        }.execute();
    }

    private void dpiDialog() {
        final EditText et = new EditText(this);
        et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        et.setHint("例如 480");
        new AlertDialog.Builder(this).setTitle("修改 DPI").setView(et)
                .setPositiveButton(R.string.ok, (d, w) -> {
                    try {
                        final int dpi = Integer.parseInt(et.getText().toString());
                        new AsyncTask<Void, Void, Adb.Result>() {
                            @Override protected Adb.Result doInBackground(Void... v) { return adb.setDpi(dpi); }
                            @Override protected void onPostExecute(Adb.Result r) { toast(r.ok ? "DPI 已修改" : "失败: " + r.output); }
                        }.execute();
                    } catch (Exception e) { toast("请输入有效数字"); }
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void keepAwake() {
        new AsyncTask<Void, Void, Adb.Result>() {
            @Override protected Adb.Result doInBackground(Void... v) { return adb.keepAwake(true); }
            @Override protected void onPostExecute(Adb.Result r) { toast(r.ok ? "已保持唤醒" : "失败: " + r.output); }
        }.execute();
    }

    private void rebootDialog() {
        new AlertDialog.Builder(this).setTitle("高级重启")
                .setItems(new String[]{"正常重启", "Recovery", "Fastboot"}, (d, w) -> {
                    final String mode = w == 1 ? "recovery" : (w == 2 ? "bootloader" : "");
                    new AsyncTask<Void, Void, Adb.Result>() {
                        @Override protected Adb.Result doInBackground(Void... v) { return adb.reboot(mode); }
                        @Override protected void onPostExecute(Adb.Result r) { toast("已发送重启指令"); }
                    }.execute();
                }).show();
    }

    private void restartAdb() {
        new AsyncTask<Void, Void, Adb.Result>() {
            @Override protected Adb.Result doInBackground(Void... v) { return adb.restartServer(); }
            @Override protected void onPostExecute(Adb.Result r) { toast(r.ok ? "ADB 服务已重启" : "失败"); }
        }.execute();
    }

    private void info(String title, String msg) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(msg)
                .setPositiveButton(R.string.ok, null).show();
    }
    private void info(int title, String msg) { info(getString(title), msg); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
