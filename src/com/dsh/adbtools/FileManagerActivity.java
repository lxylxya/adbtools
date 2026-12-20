package com.dsh.adbtools;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.AsyncTask;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Toast;
import android.widget.Toolbar;

import java.util.ArrayList;
import java.util.List;

/** 文件管理：浏览/新建/删除/重命名/复制/移动/上传/下载/隐藏文件 */
public class FileManagerActivity extends Activity {
    private Adb adb;
    private ListView list;
    private ArrayAdapter<String> adapter;
    private String current = "/sdcard";
    private List<String> entries = new ArrayList<>();
    private boolean showHidden = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.list_activity);
        adb = new Adb(this);
        setActionBar((Toolbar) findViewById(R.id.toolbar));
        getActionBar().setTitle(R.string.tool_file_manager);
        list = findViewById(android.R.id.list);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>());
        list.setAdapter(adapter);
        buildActions();
        list.setOnItemClickListener((p, v, pos, id) -> {
            String name = entries.get(pos);
            if (name.endsWith("/")) {
                current = join(current, name.substring(0, name.length() - 1));
                load();
            } else {
                fileMenu(join(current, name));
            }
        });
        load();
    }

    private void buildActions() {
        LinearLayout bar = findViewById(R.id.actionBar);
        bar.removeAllViews();
        addBtn(bar, R.string.parent_dir, v -> { current = parent(current); load(); });
        addBtn(bar, R.string.back_sdcard, v -> { current = "/sdcard"; load(); });
        addBtn(bar, R.string.new_folder, v -> newItem(true));
        addBtn(bar, R.string.new_file, v -> newItem(false));
        addBtn(bar, R.string.show_hidden, v -> { showHidden = !showHidden; load(); });
        addBtn(bar, R.string.upload, v -> toast("上传请使用桌面端 adb push"));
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

    private void load() {
        getActionBar().setSubtitle(current);
        new AsyncTask<Void, Void, Adb.Result>() {
            @Override protected Adb.Result doInBackground(Void... v) { return adb.listDir(current); }
            @Override protected void onPostExecute(Adb.Result r) {
                entries.clear();
                if (r.ok) {
                    for (String line : r.output.split("\n")) {
                        String l = line.trim();
                        if (l.isEmpty() || l.startsWith("total")) continue;
                        String name = parseName(l);
                        if (name == null || name.equals(".") || name.equals("..")) continue;
                        if (!showHidden && name.startsWith(".")) continue;
                        boolean dir = l.startsWith("d");
                        entries.add(name + (dir ? "/" : ""));
                    }
                }
                adapter.clear(); adapter.addAll(entries); adapter.notifyDataSetChanged();
                if (r.output.contains("No such file") || r.output.contains("Permission denied")) toast("未获取文件权限");
            }
        }.execute();
    }

    private String parseName(String line) {
        // ls -la 输出：drwxr-xr-x 2 u g 4096 date name 或 -rw...
        String[] parts = line.split("\\s+");
        if (parts.length < 2) return null;
        // 名称是最后一个 token（可能含空格，简化处理）
        return parts[parts.length - 1];
    }

    private void newItem(boolean dir) {
        EditText et = new EditText(this);
        et.setHint(dir ? "文件夹名" : "文件名");
        new AlertDialog.Builder(this).setTitle(dir ? R.string.new_folder : R.string.new_file)
                .setView(et).setPositiveButton(R.string.ok, (d, w) -> {
                    String name = et.getText().toString().trim();
                    if (name.isEmpty()) return;
                    String full = join(current, name);
                    final String cmd = dir ? "mkdir \"" + full + "\"" : "touch \"" + full + "\"";
                    new AsyncTask<Void, Void, Adb.Result>() {
                        @Override protected Adb.Result doInBackground(Void... v) { return adb.shell(cmd); }
                        @Override protected void onPostExecute(Adb.Result r) { toast(r.ok ? "已创建" : "失败: " + r.output); load(); }
                    }.execute();
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void fileMenu(String full) {
        new AlertDialog.Builder(this).setTitle(full)
                .setItems(new String[]{
                        getString(R.string.delete), getString(R.string.rename),
                        getString(R.string.copy), getString(R.string.move),
                        "查看内容", getString(R.string.download)
                }, (d, which) -> fileAction(which, full)).show();
    }

    private void fileAction(int which, String full) {
        switch (which) {
            case 0:
                new AlertDialog.Builder(this).setMessage("确定要删除文件吗")
                        .setPositiveButton(R.string.ok, (d, w) -> {
                            new AsyncTask<Void, Void, Adb.Result>() {
                                @Override protected Adb.Result doInBackground(Void... v) { return adb.deleteFile(full); }
                                @Override protected void onPostExecute(Adb.Result r) { toast(r.ok ? "已删除" : "失败: " + r.output); load(); }
                            }.execute();
                        }).setNegativeButton(R.string.cancel, null).show();
                break;
            case 1: renameDialog(full, false); break;
            case 2: renameDialog(full, true); break; // copy = 复制到新路径
            case 3: renameDialog(full, false); break;
            case 4:
                new AsyncTask<Void, Void, Adb.Result>() {
                    @Override protected Adb.Result doInBackground(Void... v) { return adb.readFile(full); }
                    @Override protected void onPostExecute(Adb.Result r) {
                        new AlertDialog.Builder(FileManagerActivity.this).setTitle(full)
                                .setMessage(r.output).setPositiveButton(R.string.ok, null).show();
                    }
                }.execute();
                break;
            case 5:
                String local = getExternalFilesDir("downloads") + "/" + nameOf(full);
                new java.io.File(getExternalFilesDir("downloads").getPath()).mkdirs();
                new AsyncTask<Void, Void, Adb.Result>() {
                    @Override protected Adb.Result doInBackground(Void... v) { return adb.pull(full, local); }
                    @Override protected void onPostExecute(Adb.Result r) { toast(r.ok ? "已下载到应用目录" : "失败: " + r.output); }
                }.execute();
                break;
        }
    }

    private void renameDialog(String full, boolean copy) {
        EditText et = new EditText(this);
        et.setText(nameOf(full));
        new AlertDialog.Builder(this)
                .setTitle(copy ? R.string.copy : R.string.rename).setView(et)
                .setPositiveButton(R.string.ok, (d, w) -> {
                    String to = join(current, et.getText().toString().trim());
                    final String cmd = copy ? "cp \"" + full + "\" \"" + to + "\""
                            : "mv \"" + full + "\" \"" + to + "\"";
                    new AsyncTask<Void, Void, Adb.Result>() {
                        @Override protected Adb.Result doInBackground(Void... v) { return adb.shell(cmd); }
                        @Override protected void onPostExecute(Adb.Result r) { toast(r.ok ? "完成" : "失败: " + r.output); load(); }
                    }.execute();
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private String join(String dir, String name) {
        return dir.endsWith("/") ? dir + name : dir + "/" + name;
    }
    private String parent(String path) {
        int i = path.lastIndexOf('/');
        if (i <= 0) return "/";
        return path.substring(0, i);
    }
    private String nameOf(String path) {
        int i = path.lastIndexOf('/');
        return i < 0 ? path : path.substring(i + 1);
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
