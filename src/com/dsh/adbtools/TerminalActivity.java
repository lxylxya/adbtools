package com.dsh.adbtools;

import android.app.Activity;
import android.os.AsyncTask;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toolbar;

/** Shell 终端：执行 adb shell 命令 */
public class TerminalActivity extends Activity {
    private Adb adb;
    private TextView output;
    private EditText cmdInput;
    private ScrollView scroll;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.terminal);
        adb = new Adb(this);
        setActionBar((Toolbar) findViewById(R.id.toolbar));
        output = findViewById(R.id.output);
        cmdInput = findViewById(R.id.cmdInput);
        scroll = findViewById(R.id.outScroll);
        output.append("$ adb shell 已就绪\n");
        findViewById(R.id.btnRun).setOnClickListener(v -> run());
        findViewById(R.id.btnClear).setOnClickListener(v -> output.setText(""));
    }

    private void run() {
        final String cmd = cmdInput.getText().toString().trim();
        if (cmd.isEmpty()) return;
        cmdInput.setText("");
        output.append("$ " + cmd + "\n");
        new AsyncTask<String, Void, Adb.Result>() {
            @Override protected Adb.Result doInBackground(String... p) { return adb.shell(p[0]); }
            @Override protected void onPostExecute(Adb.Result r) {
                output.append(r.output + "\n");
                scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
            }
        }.execute(cmd);
    }
}
