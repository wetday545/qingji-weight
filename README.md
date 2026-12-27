# 轻记体重

一个把「每天最多三次体重」记清楚的小 App：单页面、原生 Android 视图、无第三方库，数据只写入本机 SQLite。

| 列表模式 | 折线图模式 |
| :---: | :---: |
| ![列表模式](docs/screenshot-list.png) | ![折线图模式](docs/screenshot-chart.png) |

> 截图来自 Android 14 模拟器上的实际运行画面，图中为演示数据。

## 安装

- **安装包**：[qingji-weight-v1.0.0.apk](dist/qingji-weight-v1.0.0.apk)
- **大小**：46,713 字节（45.6 KiB）
- **包名 / 版本**：`com.qingji.weightlog` / `1.0.0`
- **系统要求**：Android 6.0 及以上（minSdk 23，targetSdk 34）
- **SHA-256**：`2e0b76a81e35b309666669704bd1598096625e18ab868e2ea77d8d0509a9cca0`

把 APK 发到手机上打开，按系统提示允许「安装未知应用」即可；也可以用 ADB：

```powershell
adb install -r dist\qingji-weight-v1.0.0.apk
```

这是用项目本地生成的密钥做的自签名安装包，不是应用商店发布签名。若以后要发布更新版覆盖安装，请保留 `signing/` 目录，让每次构建使用同一把密钥。

## 功能

- **三行输入**：第 1、2、3 次测量分别占一行，单位 kg；可以只填其中一行或两行，留空表示这次没测。
- **保存**：保存今天的记录；再次保存会按当前输入更新今天的数据。因为打开 App 时会回填今天已经保存的值，所以清空某一行再保存就会删除那一次测量。
- **历史列表**：保存后立即出现在下方，按日期倒序展示，每天一张卡片，显示当天均值或「1 次测量」。没有测量的次数显示「—」。
- **折线图模式**：点击「折线图」即可在原位切换成趋势图，按钮变成「列表」可切回。折线按真实日期和测量次序分布，纵轴随数据自动缩放，横轴自动选择最多 4 个不重叠的日期标签。
- **本地 SQLite**：唯一的数据文件是应用私有目录里的 `weight_log.db`，只有一张 `weights` 表。
- **数据与隐私**：没有 `INTERNET` 权限，也没有任何其他权限；没有广告、统计或第三方 SDK；`allowBackup=false`，数据不会进入系统云备份，卸载 App 即清除。
- **状态保留**：屏幕旋转时保留当前模式与尚未保存的输入；重新打开 App（或进程结束后再打开）会从 SQLite 恢复今天的数值和历史。

### 使用细节

- 体重范围为 **1–500 kg**，最多两位小数；输入非法时不会写库，并会在对应行下提示。
- 三行全部留空时不会保存，也不会清掉今天已有的记录。
- 记录日期取设备本地日期，不支持补记其他日期。
- 历史记录目前没有删除单条/全部的功能；可在输入区修正或清空某一次测量。

### 数据表

```sql
CREATE TABLE weights (
  _id INTEGER PRIMARY KEY,
  day TEXT NOT NULL,                 -- 本地日期 yyyy-MM-dd
  slot INTEGER NOT NULL CHECK(slot BETWEEN 1 AND 3),
  kg REAL NOT NULL CHECK(kg >= 1.0 AND kg <= 500.0),
  updated_at INTEGER NOT NULL,       -- 毫秒时间戳
  UNIQUE(day, slot)
);
```

一次保存会删除当天旧值并写入新值，整个过程在同一个 SQLite 事务中完成。

## 为什么这么小

- 只有一个 `Activity`，没有 Fragment、Navigation、ViewModel、AndroidX、Kotlin 运行时或图片/图表库。
- 界面使用系统原生 `ScrollView`、`LinearLayout`、`TextView`、`EditText`、`Button`。
- 折线图是自带的 `LineChartView`，只使用 `Canvas` 和 `Paint`。
- 所有图标和控件背景都是矢量或 XML drawable，没有位图资源。
- 不依赖 Gradle 构建；`build.py` 直接调用 `aapt2`、`javac`、`d8`、`zipalign`、`apksigner`。

最终 APK 中只有一个 `classes.dex`（约 31 KB）、Android 清单、资源表和少量 XML 资源。

## 源码与重新构建

需要 Windows、Python 3.10+ 和 JDK 11+。在项目根目录运行：

```powershell
python build.py
```

首次运行会把 Google 官方的 Android SDK Build-Tools 35.0.1 和 Platform 35（Windows 版，约 120 MB）下载解压到 `.android-sdk/`；不会安装 Android Studio，也不会下载 Gradle。脚本随后会：

1. 用 `aapt2` 编译并链接资源；
2. 用 `javac` 编译 Java 源码；
3. 运行 46 项纯 Java 冒烟测试（数值范围、格式化和日期文案）；
4. 用 `d8` 生成 DEX，打包并 `zipalign`；
5. 用本地密钥签名，并调用 `apksigner verify` 校验。

首次构建会自动生成 `signing/qingji-release.p12` 和 `signing/signing.properties`；如果这两个文件已存在则会复用。`signing/`、`build/` 和 `.android-sdk/` 默认不纳入版本管理。构建脚本的自动下载只适配 Windows；其他系统可手动准备 Android SDK Platform 35 和 Build-Tools 35.0.1 后放到 `.android-sdk/` 下。

目录速览：

| 路径 | 用途 |
| --- | --- |
| [dist/qingji-weight-v1.0.0.apk](dist/qingji-weight-v1.0.0.apk) | 可安装的最终 APK |
| [dist/SHA256SUMS.txt](dist/SHA256SUMS.txt) | APK 校验值 |
| [app/src/main](app/src/main) | 清单、Java 源码和资源 |
| [app/src/test](app/src/test) | 不依赖设备的冒烟测试 |
| [build.py](build.py) | 从源码到已签名 APK 的全部构建流程 |
| [docs](docs) | 实际运行截图 |

## 已做的验证

- **纯 Java 冒烟测试**：46 项通过，覆盖体重解析与范围校验、格式化、日期与星期、每日均值。
- **Android 14（API 34）x86_64 官方 AOSP 模拟器**：实际安装并冷启动；输入并保存 1 次、2 次、3 次测量；覆盖修改后再次保存；空值与非法输入校验；强制停止后重新打开确认数值仍在；列表/图表切换；旋转屏幕后保留未保存输入和图表模式。日志中无 `FATAL EXCEPTION`。
- **Android 6.0（API 23）x86_64 官方 AOSP 模拟器**：验证最低系统版本可以安装并冷启动、保存一次测量、切换到折线图、强制停止后数据仍能恢复；日志中无 `FATAL EXCEPTION`。
- **安装包**：`apksigner` 验证 v1 / v2 / v3 签名全部通过；`zipalign` 对齐；ZIP 完整；清单中无 `uses-permission`；包名、版本、minSdk 23 / targetSdk 34 均符合预期。

验证环境均为模拟器，没有在实体手机或 Android 7–13 设备上逐款验证。

更详细的数据与验证记录见 [docs/VERIFICATION.md](docs/VERIFICATION.md)。
