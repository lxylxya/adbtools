package com.dsh.adbtools;

import android.app.Activity;
import android.app.ProgressDialog;
import android.content.Intent;
import android.os.AsyncTask;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * 未连接主页：IP 输入 + 连接 + 局域网扫描。
 * 连接成功后跳转到 DeviceHomeActivity（已连接主页）。
 */
public class MainActivity extends Activity {
    private Adb adb;
    private LanScanner scanner;
    private TextView status;
    private EditText ipInput;
    private ListView deviceList;
    private ArrayAdapter<String> listAdapter;
    private List<String> foundIps = new ArrayList<>();
    private String selectedIp;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main);
        adb = new Adb(this);
        scanner = new LanScanner(this);
        status = findViewById(R.id.status);
        ipInput = findViewById(R.id.ipInput);
        deviceList = findViewById(R.id.deviceList);

        listAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_single_choice, foundIps);
        deviceList.setAdapter(listAdapter);
        deviceList.setOnItemClickListener((p, view, pos, id) -> {
            selectedIp = foundIps.get(pos);
            ipInput.setText(selectedIp);
            toast("已选择 " + selectedIp + "，点「连接」即可连接");
        });

        findViewById(R.id.btnConnect).setOnClickListener(v -> doConnect());
        ((ImageButton) findViewById(R.id.btnScan)).setOnClickListener(v -> doScan());
    }

    /** 扫描：结果一行一个私网 IP，直接显示在主页 ListView */
    private void doScan() {
        final ProgressDialog pd = ProgressDialog.show(this, null, getString(R.string.scanning), true, false);
        scanner.scan((ips, localIp) -> runOnUiThread(() -> {
            pd.dismiss();
            foundIps.clear();
            foundIps.addAll(ips);
            listAdapter.notifyDataSetChanged();
            if (ips.isEmpty()) {
                status.setText(R.string.no_adb_found);
                toast(R.string.no_adb_found);
            } else {
                status.setText("发现 " + ips.size() + " 个设备（点选后连接）");
            }
        }));
    }

    /** 连接：优先输入框，否则用选中的设备。成功后进入设备主页 */
    private void doConnect() {
        String ip = ipInput.getText().toString().trim();
        if (ip.isEmpty() && selectedIp != null) ip = selectedIp;
        if (ip.isEmpty()) { toast("请输入 IP 地址或扫描设备"); return; }
        if (!ip.contains(":")) ip = ip + ":5555";
        final String target = ip;
        status.setText(R.string.status_connecting);
        new AsyncTask<String, Void, Adb.Result>() {
            @Override protected Adb.Result doInBackground(String... p) { return adb.connect(p[0]); }
            @Override protected void onPostExecute(Adb.Result r) {
                String o = r.output.toLowerCase();
                if (r.ok && (o.contains("connected") || o.contains("already"))) {
                    Intent i = new Intent(MainActivity.this, DeviceHomeActivity.class);
                    i.putExtra("device", target);
                    startActivity(i);
                } else {
                    status.setText(R.string.status_disconnected);
                    toast("连接失败: " + r.output + "\n" + getString(R.string.trust_tip));
                }
            }
        }.execute(target);
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    private void toast(int id) { Toast.makeText(this, id, Toast.LENGTH_SHORT).show(); }
}
