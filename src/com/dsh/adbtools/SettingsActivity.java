package com.dsh.adbtools;

import android.app.Activity;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Toolbar;

/** 设置与关于 */
public class SettingsActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.list_activity);
        setActionBar((Toolbar) findViewById(R.id.toolbar));
        getActionBar().setTitle(R.string.settings);
        ListView list = findViewById(android.R.id.list);
        String[] items = {
                "ADB 服务：重启 / 启动",
                "连接设备后默认界面：工具箱",
                "默认显示隐藏文件：关闭",
                "截图保存目录：应用私有目录",
                "关于：ADB 工具箱 v1.0（原创实现）",
                "本 App 使用开源 adb (Apache-2.0) 与标准 Android 调试协议",
                "免费功能完整实现；高级功能为原创方案，不依赖任何闭源组件"
        };
        list.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, items));
    }
}
