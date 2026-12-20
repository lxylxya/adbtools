# ADB 工具箱（ADBTools）v1.1

一款**从零原创**的 Android ADB 工具 App。功能对齐常见 ADB 助手的免费功能，付费/高级功能采用原创方案实现，不依赖任何闭源组件。

> 本项目为原创实现，未复制任何第三方应用的代码。仅参考了同类工具的功能项与界面风格。

## 功能

### 连接
- 无线 ADB 连接（输入设备 IP）
- Android 11+ 无线调试配对（配对码）
- OTG 连接、局域网设备扫描
- 重启 ADB 服务、保持设备唤醒

### 应用管理
- 安装 APK、卸载、启用/停用
- 清除缓存/数据、强制停止
- 应用详情、在设备上启动
- 按名称/包名排序、显示系统/第三方/禁用应用

### 文件管理
- 浏览/新建/删除/重命名/复制/移动
- 查看文件内容、下载到本地
- 显示隐藏文件、返回 sdcard/上一级

### 设备信息
- 型号/品牌/序列号/系统版本/安全补丁
- 分辨率/DPI/CPU/内存/电池/存储/网络/运营商

### 工具箱
- 截取屏幕、修改屏幕 DPI
- 高级重启（Recovery / Fastboot）
- 进程管理（列出/结束进程）
- Shell 命令终端
- 应用激活（Shizuku 思路，原创实现）
- 投屏与遥控（开源 scrcpy 方案）
- 设置（主题跟随系统深浅模式）

## 版本说明

| 版本 | versionCode | 说明 |
| --- | --- | --- |
| v1.0 | 1 | 首个公开发布版本，完成全部功能与双主页结构（未连接主页 / 已连接设备主页）。 |
| v1.1 | 2 | 在 v1.0 基础上升级版本号，修复版本号显示，其余功能与界面一致。 |

两个版本的安装包均存放在仓库的 `apk/` 目录下：
- `apk/ADBTools_v1.0.apk`
- `apk/ADBTools_v1.1.apk`

## 构建

环境：arm64 Linux（proot），使用系统 aapt + Java 版 d8 + apksigner。

```bash
bash build.sh
# 产出 out/adbtools.apk
```

## 主题

App 颜色通过 `res/values` 与 `res/values-night` 两套资源定义，随系统深色/浅色模式自动切换，不硬编码固定色值。

## 许可证与合规

- 本 App 自身代码：原创编写。
- 内置 `adb` / `fastboot`：来自 Android Open Source Project，遵循 **Apache License 2.0**。
  - 来源：https://android.googlesource.com/platform/system/core/+/refs/heads/main/adb/
- `scrcpy`：Apache License 2.0，https://github.com/Genymobile/scrcpy

## 限制

- 截图/文件下载保存在 App 私有目录（`/sdcard/Android/data/com.dsh.adbtools/`）。
- 投屏远程控制需在设备开发者选项中开启「允许模拟点击」。
- 「应用激活」依赖用户自行安装并授权 Shizuku。
- 包名 `com.dsh.adbtools` 为原创，与原应用不同。
