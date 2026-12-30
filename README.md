# ZTEPlus Mate（ZTEPlus 助手）

面向已安装 **ZTEPlus** 面板的 ZTE 路由器的第三方原生 Android 管理客户端，使用 **Kotlin + Jetpack Compose** 编写，界面采用 Haze 实时模糊毛玻璃风格。

> 本项目为个人兴趣作品，非官方客户端，与中兴通讯（ZTE）及 ZTEPlus 插件开发者无任何隶属或背书关系。

## 下载

前往 [Releases](https://github.com/xiaxiaorui520/ZTEPlusMate/releases) 下载最新 APK（当前为 [v1.12.0](https://github.com/xiaxiaorui520/ZTEPlusMate/releases/tag/v1.12.0)）。

## 功能

- **登录**
  - 手动填写后台地址（如 `http://192.168.1.1:9099`）与面板密码
  - **一键扫描局域网**：自动探测当前 /24 网段内开放 9099 端口且 `/api/v1/auth/state` 返回 ZTEPlus 状态的路由器；单台自动填入，多台列出选择
  - 记住登录：30 天 / 7 天 / 仅本次；下次打开自动恢复会话
- **总览**
  - 按机型能力自适应展示「路由器状态」卡
  - 实时速率、CPU / 内存 / 连接数、Wi-Fi 射频、设备数等
  - 顶部渐隐毛玻璃栏（模糊贯通状态栏）、右上角刷新与设置胶囊按钮
- **联网设备**：终端列表、在线状态、速率与名称、搜索
- **DNS / 过滤**
  - 去广告统计与日志、规则订阅源管理
  - 自定义 DNS 与内网域名解析、域名命中查询
- **插件**
  - 已安装插件列表、启停、查看日志、卸载
  - 探索插件市场：搜索仓库并一键安装
  - 支持本地 `.rpkg` 文件安装
  - 「管理界面」：内置 WebView 直接打开插件管理页（`/rpkg-ui/<ID>/`）
  - 「配置界面」：原生表单渲染插件配置（`/rpkg/<ID>/config`）
- **更多**
  - 流量监控：实时曲线、历史趋势、按设备排行与导出
  - 系统与维护：系统信息、快照、更新与恢复
  - 消息通知：推送渠道与通知偏好
  - AI 与 MCP：工具开关与状态
  - 实用工具：DNS 探测、IPv6、自动化
  - 远程访问：SideStore、组网
  - 外观主题：浅色 / 深色 / 纯黑 OLED、7 种主题色、刷新周期
- **在线更新**
  - 自动检查 GitHub Releases（进入主界面时，6 小时内最多一次）；发布新版本后打开应用即可收到更新提示
  - 弹窗展示更新日志、下载进度，一键下载并拉起系统安装器
  - 下载后校验包名与签名（必须与当前应用一致）才允许安装；设置 → 关于 → 在线更新 可手动检查
- **视觉与交互**
  - 顶部 / 子页顶栏为可实时模糊滚动内容的透明玻璃栏
  - 底部 Dock 为高透毛玻璃，选中药丸弹性滑动
  - 子页面右侧推入转场，Tab 轻量横移淡入

## 环境要求

| 项目 | 要求 |
| --- | --- |
| 手机系统 | Android 7.0（API 24）及以上 |
| 真实毛玻璃模糊 | Android 12L（API 32）及以上，低版本自动回退为半透明着色 |
| 路由器 | 已安装并启用 ZTEPlus 面板（适配 2.4.0，默认端口 `9099`） |
| 网络 | 手机与路由器处于同一局域网 |

已在 `BE7200 Max / ZXSLC SR7420`（ZTEPlus 2.4.0）上测试。

## 构建

需要 **JDK 17**、**Android SDK Platform 35**、**Build-Tools 35.0.0**。

```bash
git clone https://github.com/xiaxiaorui520/ZTEPlusMate.git
cd ZTEPlusMate

# Debug 版
./gradlew assembleDebug          # Windows: gradlew.bat assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk

# Release 版
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

说明：

- 仓库自带 Gradle Wrapper（Gradle 8.9），无需单独安装 Gradle；AGP 8.6.1，Kotlin 2.0.21。
- `settings.gradle.kts` 优先使用腾讯云 / 阿里云 Maven 镜像，再回退到 `google()` / `mavenCentral()`，国内网络可直接构建；海外环境可删掉镜像行。`gradle/wrapper/gradle-wrapper.properties` 的下载地址同理。
- 当前 Release 构建使用本机 `~/.android/debug.keystore`（`androiddebugkey`）签名，仅方便个人侧载安装；**正式分发请替换为你自己的签名配置，且不要把 keystore 提交进仓库**（`.gitignore` 已忽略 `*.jks` / `*.keystore`）。
- 在线更新要求新版本 APK 与已安装版本的**签名证书一致**，否则客户端校验会拒绝安装；升级构建环境时请保留同一份 keystore。

## 发布新版本（在线更新）

应用通过 GitHub 的 `releases/latest` 接口检查更新，发布新版本只需三步：

1. 修改 `app/build.gradle.kts`：`versionCode` 加 1，`versionName` 改为新版本号（如 `1.13.0`）
2. 执行 `./gradlew assembleRelease`（Windows：`gradlew.bat assembleRelease`），得到 `app/build/outputs/apk/release/app-release.apk`
3. 在 GitHub 仓库创建 Release：Tag 写成 `vX.Y.Z`（与 `versionName` 对应，如 `v1.13.0`），把 APK 作为附件上传并填写更新说明（Release 的正文会显示在应用的更新弹窗里）

发布后，已安装旧版本的用户打开应用就会收到提示（同一版本点「稍后」后 24 小时内不再自动弹窗）。未勾选 Pre-release 的最新 Release 即为推送目标。

## 工作原理

ZTEPlus 面板是一个独立的 SPA 后台，并不使用 LuCI / ubus。本应用直接调用它的 HTTP API：

- 登录：`POST /api/v1/auth/login` 获取 `csrf_token` 与 `zteplus_session` Cookie；写操作携带 `X-CSRF-Token` 请求头
- 状态与数据：`/api/v1/status`、`/api/v1/devices`、`/api/v1/telemetry/*`、`/api/v1/traffic/*`、`/api/v1/adblock`、`/api/v1/rpkg` 等
- 插件：`GET/PUT /rpkg/<ID>/config`、`/rpkg/<ID>/logs`、`/rpkg/<ID>/action/<action>`，管理界面为 WebView 加载 `/rpkg-ui/<ID>/`（同步注入登录 Cookie）

### 数据与安全

- 后台地址、密码、会话 Cookie、CSRF Token 以及外观偏好仅保存在**本机** `SharedPreferences`（`zteplus_mate_prefs`）中，应用不会向任何第三方服务器上传数据。
- 在线更新仅访问 GitHub 公开接口（`api.github.com` 与 Release 下载链接）；下载的 APK 保存在应用专属目录，校验通过后通过 `FileProvider` 交给系统安装器。
- 密码与 Cookie 在本地为明文存储（未加密）；请勿在共用设备上勾选「记住登录」。
- 应用与路由器之间为局域网 HTTP 明文通信（`usesCleartextTraffic="true"`），请仅在可信局域网内使用，不要把面板直接暴露到公网。
- 源码中不包含任何真实设备地址、账号或密码；发布前已清理测试环境信息。

## 项目结构

```text
.
├── app/
│   ├── build.gradle.kts              # 模块配置、依赖、签名
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/rui/zteplus/mate/
│       │   ├── MainActivity.kt       # 根界面：顶栏、Dock、子页路由与转场
│       │   ├── ZteApi.kt             # ZTEPlus HTTP API 客户端与 Cookie/CSRF 管理
│       │   ├── Models.kt             # 数据模型
│       │   ├── LanScanner.kt         # 局域网 ZTEPlus 路由器扫描
│       │   ├── Updater.kt            # 在线更新：检查 GitHub Release、下载、校验签名、安装
│       │   └── ui/
│       │       ├── Theme.kt          # 调色板、主题模式与偏好
│       │       ├── Components.kt     # 顶栏、毛玻璃卡片、图表等通用组件
│       │       ├── UpdateUi.kt       # 更新状态管理、设置页入口与更新弹窗
│       │       ├── LoginScreen.kt    # 登录页（含一键扫描）
│       │       ├── DashboardScreen.kt
│       │       ├── DevicesScreen.kt
│       │       ├── TrafficScreen.kt
│       │       ├── AdblockScreen.kt
│       │       ├── FeedsScreen.kt
│       │       ├── PluginsScreen.kt
│       │       ├── PluginWebViewScreen.kt
│       │       ├── PluginConfigScreen.kt
│       │       ├── MoreScreen.kt
│       │       └── SubScreens.kt     # 系统、通知、AI、工具、远程、主题等子页
│       └── res/                      # 图标与主题资源
├── gradle/wrapper/                   # Gradle Wrapper
├── build.gradle.kts
├── settings.gradle.kts
├── LICENSE
└── README.md
```

## 参与贡献

欢迎提交 Issue 和 Pull Request：

1. Fork 本仓库并从 `main` 创建分支
2. 保持 `./gradlew assembleDebug` 可编译通过
3. 不要提交 `build/`、`.gradle/`、`local.properties`、keystore、以及任何个人 IP / 账号 / 密码 / 截图中的隐私信息
4. 提交 PR 时说明设备型号、ZTEPlus 版本与复现步骤

## 致谢

- [Haze](https://github.com/chrisbanes/haze) —— Compose 实时模糊
- [Jetpack Compose](https://developer.android.com/jetpack/compose)、[OkHttp](https://square.github.io/okhttp/)
- [MyWRT](https://github.com/liuayueeryuan0313/MyWRT) —— 界面风格上的参考与灵感

## 许可证

[MIT](LICENSE) © 2026 Word麻鸭
