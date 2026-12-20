package com.dsh.adbtools;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.Toolbar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** 应用管理：安装/卸载/启用/停用/清除/启动/排序/筛选 */
public class AppManagerActivity extends Activity {
    private Adb adb;
    private ListView list;
    private ArrayAdapter<String> adapter;
    private List<String> packages = new ArrayList<>(); // "pkg|path"
    private boolean showSystem = false, showDisabled = false;
    private int sortMode = 0;
    private static final int REQ_PICK_APK = 1001;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.list_activity);
        adb = new Adb(this);
        setActionBar((Toolbar) findViewById(R.id.toolbar));
        getActionBar().setTitle(R.string.tool_app_manager);
        list = findViewById(android.R.id.list);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>());
        list.setAdapter(adapter);
        buildActions();
        list.setOnItemClickListener((p, v, pos, id) -> showAppMenu(pos));
        refreshApps();
    }

    private void buildActions() {
        LinearLayout bar = findViewById(R.id.actionBar);
        bar.removeAllViews();
        addBtn(bar, R.string.install_apk, v -> pickApk());
        addBtn(bar, R.string.refresh, v -> refreshApps());
        addBtn(bar, R.string.sort_by_name, v -> { sortMode = 0; sortAndShow(); });
        addBtn(bar, R.string.sort_by_package, v -> { sortMode = 1; sortAndShow(); });
        addBtn(bar, R.string.show_system_apps, v -> { showSystem = !showSystem; refreshApps(); });
        addBtn(bar, R.string.show_disabled, v -> { showDisabled = !showDisabled; refreshApps(); });
    }

    private void addBtn(LinearLayout bar, int text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(12);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(2, 0, 2, 0);
        b.setLayoutParams(lp);
        b.setOnClickListener(l);
        bar.addView(b);
    }

    private void refreshApps() {
        list.setVisibility(View.GONE);
        new AsyncTask<Void, Void, Adb.Result>() {
            @Override protected Adb.Result doInBackground(Void... v) {
                return adb.listPackages(showSystem);
            }
            @Override protected void onPostExecute(Adb.Result r) {
                packages.clear();
                if (r.ok) {
                    for (String line : r.output.split("\n")) {
                        // package:/data/app/xxx/base.apk=xxx
                        String l = line.trim();
                        if (!l.startsWith("package:")) continue;
                        String body = l.substring(8);
                        String pkg = body.contains("=") ? body.substring(body.indexOf('=') + 1) : body;
                        String path = body.contains("=") ? body.substring(0, body.indexOf('=')) : "";
                        packages.add(pkg + "|" + path);
                    }
                }
                sortAndShow();
                list.setVisibility(View.VISIBLE);
                if (packages.isEmpty()) toast("未获取到应用列表，请确认已连接设备");
            }
        }.execute();
    }

    private void sortAndShow() {
        Collections.sort(packages, new Comparator<String>() {
            @Override public int compare(String a, String b) {
                String pa = a.split("\\|")[0], pb = b.split("\\|")[0];
                if (sortMode == 1) return pa.compareTo(pb);
                return pa.compareTo(pb); // 简化：按包名，实际可按 label 排序
            }
        });
        List<String> display = new ArrayList<>();
        for (String p : packages) display.add(p.split("\\|")[0]);
        adapter.clear();
        adapter.addAll(display);
        adapter.notifyDataSetChanged();
    }

    private void showAppMenu(int pos) {
        String pkg = packages.get(pos).split("\\|")[0];
        new AlertDialog.Builder(this).setTitle(pkg)
                .setItems(new String[]{
                        getString(R.string.launch_app), getString(R.string.uninstall),
                        getString(R.string.enable), getString(R.string.disable),
                        getString(R.string.force_stop), getString(R.string.clear_cache),
                        getString(R.string.clear_data), getString(R.string.app_details)
                }, (d, which) -> appAction(which, pkg)).show();
    }

    private void appAction(int which, String pkg) {
        switch (which) {
            case 0: new AsyncTask<Void, Void, Adb.Result>() {
                @Override protected Adb.Result doInBackground(Void... v) { return adb.shell("monkey -p " + pkg + " 1"); }
                @Override protected void onPostExecute(Adb.Result r) { toast(r.ok ? "已启动" : "启动失败: " + r.output); }
            }.execute(); break;
            case 1: confirmUninstall(pkg); break;
            case 2: runSimple(adb.setEnabled(pkg, true), "已启用"); break;
            case 3: runSimple(adb.setEnabled(pkg, false), "已停用"); break;
            case 4: runSimple(adb.forceStop(pkg), "已强制停止"); break;
            case 5: runSimple(adb.clearApp(pkg, false), "缓存已清除"); break;
            case 6: confirmClearData(pkg); break;
            case 7: new AsyncTask<Void, Void, Adb.Result>() {
                @Override protected Adb.Result doInBackground(Void... v) { return adb.shell("dumpsys package " + pkg); }
                @Override protected void onPostExecute(Adb.Result r) { showInfo(pkg, r.output); }
            }.execute(); break;
        }
    }

    private void runSimple(Adb.Result result, String okMsg) {
        new AsyncTask<Adb.Result, Void, Adb.Result>() {
            @Override protected Adb.Result doInBackground(Adb.Result... r) { return r[0]; }
            @Override protected void onPostExecute(Adb.Result r) { toast(r.ok ? okMsg : "失败: " + r.output); }
        }.execute(result);
    }

    private void confirmUninstall(String pkg) {
        new AlertDialog.Builder(this).setTitle(R.string.uninstall)
                .setMessage("确定要卸载 " + pkg + " 吗？")
                .setPositiveButton(R.string.ok, (d, w) -> {
                    new AsyncTask<Void, Void, Adb.Result>() {
                        @Override protected Adb.Result doInBackground(Void... v) { return adb.uninstall(pkg, false); }
                        @Override protected void onPostExecute(Adb.Result r) { toast(r.ok ? "卸载完成" : "失败: " + r.output); refreshApps(); }
                    }.execute();
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void confirmClearData(String pkg) {
        new AlertDialog.Builder(this).setTitle(R.string.clear_data)
                .setMessage("应用数据一旦清除将无法恢复，确定继续？")
                .setPositiveButton(R.string.ok, (d, w) -> {
                    new AsyncTask<Void, Void, Adb.Result>() {
                        @Override protected Adb.Result doInBackground(Void... v) { return adb.clearApp(pkg, true); }
                        @Override protected void onPostExecute(Adb.Result r) { toast(r.ok ? "数据已清除" : "失败: " + r.output); }
                    }.execute();
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void pickApk() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("application/vnd.android.package-archive");
        startActivityForResult(intent, REQ_PICK_APK);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_PICK_APK && res == RESULT_OK && data != null) {
            String path = getPath(data.getData());
            if (path == null) { toast("无法读取所选文件"); return; }
            new AlertDialog.Builder(this).setTitle(R.string.install_apk)
                    .setMessage("确定要安装该应用吗？")
                    .setPositiveButton(R.string.ok, (d, w) -> {
                        new AsyncTask<String, Void, Adb.Result>() {
                            @Override protected Adb.Result doInBackground(String... p) { return adb.install(p[0], true); }
                            @Override protected void onPostExecute(Adb.Result r) { toast(r.ok ? "安装完成" : "失败: " + r.output); refreshApps(); }
                        }.execute(path);
                    }).setNegativeButton(R.string.cancel, null).show();
        }
    }

    private String getPath(Uri uri) {
        String s = uri.getPath();
        if (s != null && s.contains("/")) {
            int idx = s.lastIndexOf('/');
            if (s.startsWith("/document/")) s = "/storage/emulated/0/" + s.substring(idx + 1);
        }
        return s;
    }

    private void showInfo(String title, String content) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(content)
                .setPositiveButton(R.string.ok, null).show();
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
