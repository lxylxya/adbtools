package com.dsh.adbtools;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.AsyncTask;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Toast;
import android.widget.Toolbar;

import java.util.ArrayList;
import java.util.List;

/** 进程管理：列出进程、结束进程 */
public class ProcessManagerActivity extends Activity {
    private Adb adb;
    private ListView list;
    private ArrayAdapter<String> adapter;
    private List<String> lines = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.list_activity);
        adb = new Adb(this);
        setActionBar((Toolbar) findViewById(R.id.toolbar));
        getActionBar().setTitle(R.string.tool_process);
        list = findViewById(android.R.id.list);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>());
        list.setAdapter(adapter);
        load();
        list.setOnItemClickListener((p, v, pos, id) -> {
            String line = lines.get(pos);
            final String pid = line.trim().split("\\s+")[1];
            new AlertDialog.Builder(this).setTitle("结束进程")
                    .setMessage("确定要结束进程 " + pid + " 吗？系统进程可能导致异常。")
                    .setPositiveButton(R.string.ok, (d, w) -> {
                        new AsyncTask<Void, Void, Adb.Result>() {
                            @Override protected Adb.Result doInBackground(Void... v) { return adb.killProcess(pid); }
                            @Override protected void onPostExecute(Adb.Result r) { toast(r.ok ? "已结束" : "失败: " + r.output); load(); }
                        }.execute();
                    }).setNegativeButton(R.string.cancel, null).show();
        });
    }

    private void load() {
        new AsyncTask<Void, Void, Adb.Result>() {
            @Override protected Adb.Result doInBackground(Void... v) { return adb.processes(); }
            @Override protected void onPostExecute(Adb.Result r) {
                lines.clear();
                for (String l : r.output.split("\n")) if (!l.trim().isEmpty()) lines.add(l);
                adapter.clear(); adapter.addAll(lines); adapter.notifyDataSetChanged();
            }
        }.execute();
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
