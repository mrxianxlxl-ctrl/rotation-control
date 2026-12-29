# 旋转控制（RotationControl）

一款安卓屏幕方向控制应用，使用 **Kotlin + Jetpack Compose** 开发。
浅紫 / 淡紫背景、圆角卡片、Material 风格；所有界面文字均为简体中文。

| 项目 | 内容 |
| --- | --- |
| 应用名 | 旋转控制 |
| 包名 | `com.rotationcontrol.app` |
| 版本 | `1.0.3`（versionCode `4`） |
| 最低系统 | Android 8.0（API 26） |
| 目标 / 编译 SDK | API 37（Android 17） |
| 仓库地址 | https://github.com/mrxianxlxl-ctrl/rotation-control |
| 构建工具 | Gradle 9.7.1 + AGP 9.2.1 + Kotlin 2.4.20 + Compose BOM 2026.09.00 |

---

## 更新日志

### v1.0.3（versionCode 4）

1. **彻底移除 Token 相关入口与逻辑**：删除「设置 → 更新」中的 GitHub Token 选项与输入弹窗，并清理全部相关代码、常量与本地清理逻辑；本版本不含任何 Token 输入、存储或鉴权代码，更新检查始终为匿名请求。
2. **更新检查改用镜像 + 本地缓存**：
   - **镜像访问**：按顺序尝试多个 GitHub 镜像（`https://gh-proxy.com/https://api.github.com/...`、`https://ghproxy.net/...`），镜像失败自动切换，最后直连 `api.github.com` 兜底；镜像返回 HTML 等非法内容时自动跳过。APK 下载同样优先走镜像并校验 ZIP 头。
   - **24 小时本地缓存 + 请求次数限制**：保存 Release JSON、ETag 与缓存时间；同一应用版本在任意连续 24 小时（滚动窗口）内最多发起 **2 次** 网络检查（手动与静默合计，按请求时间戳精确统计），额度用完后直接返回本地缓存；静默检查在 24 小时缓存期内不访问网络，无缓存时提示恢复时间。
   - **请求中禁用按钮**：检查更新进行中（含静默检查、下载中）时，设置页「检查更新」行与三点菜单项均禁用并显示「正在检查… / 进行中…」。
   - **点击冷却 4 秒**：点击「检查更新」后 4 秒内两个入口均不可再次点击，并显示「N 秒后可再次检查 / Ns 后可点」倒计时；错误弹窗的「重新检查」同样受冷却限制。
   - 保留规范 User-Agent、ETag / 304 条件请求、403/429 退避与「在浏览器中打开 Releases 页面」备用按钮。
3. **桌面长按快捷方式改为单按钮切换**：
   - 长按桌面图标只显示 **1 个** 快捷按钮：未运行时显示「**开始**」，运行中自动变为「**暂停**」；点击同一个按钮即可切换开始 / 暂停，无需打开 App；
   - 使用系统动态快捷方式（`ShortcutManagerCompat`）实现，文案、图标随运行状态实时刷新；每次只发布 1 个快捷方式；
   - 无界面透明入口（`ShortcutActivity`）执行后立刻关闭，不进入 App、不留在最近任务；
   - 未授予「修改系统设置」或方向为「不指定」时，会 Toast 提示并自动打开 App 引导处理。

### v1.0.2（versionCode 3）

1. **修复「检查更新」GitHub API 403 限流问题**：
   - 所有 GitHub API 请求携带规范 `User-Agent`：`RotationControl/<版本> (Android <系统版本>; <厂商> <型号>)`（自动过滤非法 Header 字符）。
   - **ETag 条件请求（`If-None-Match`）**：首次请求缓存响应 ETag 与 Release JSON，后续请求携带 ETag；内容未变化时 GitHub 返回 `304 Not Modified`，直接读取本地缓存。
   - **静默检查退避与防重入**：启动静默检查每 12 小时最多成功一次；失败（含 403/网络异常）后至少退避 2 小时再静默重试，不再每次启动都重试导致持续触发限流；同时防止检查/下载并发重复执行。
   - **403 / 429 限额退避**：收到 403 或 429 时读取 `Retry-After` 或 `X-RateLimit-Reset`（无有效头时默认退避 15 分钟），在退避期内不再发起静默请求。
2. **403 友好提示与浏览器备用入口**：遇到 403 / 429 时弹窗显示恢复时间与处理建议，并提供 **「在浏览器中打开 Releases 页面」** 备用按钮，一键跳转浏览器下载；下载失败、未附带 APK 时同样提供浏览器入口。
3. （1.0.2 曾加入可选 GitHub Token 入口，已在 v1.0.3 中彻底移除。）

### v1.0.1（versionCode 2）

1. **通知栏方向控制面板**：运行中时，通知栏显示一排可点击的圆形方向按钮（竖屏、横屏、反向竖屏、反向横屏），无需进入 App 即可直接切换方向；点击立即生效，并支持**展开 / 折叠**——
   - 折叠态：4 个常用方向 + 展开按钮（向下箭头）；
   - 展开态：按「外观 → 方向按钮」的配置展示全部按钮（含全自动、竖屏自动、设置等，最多 8 个）+ 收起按钮（向上箭头）；
   - 展开态点击「设置」直接打开 App 的设置页；
   - 按钮配色、图标形状跟随外观配置；选中方向高亮显示；展开状态会被记住。
2. **反馈邮件自动带版本**：点击「给开发者发邮件」时，邮件主题自动为 `旋转控制 1.0.1 (versionCode 2, Android 15)` 格式（版本名、versionCode、系统版本自动获取）。
3. **应用信息中的链接可点击**：「应用信息」弹窗里的项目地址（GitHub 链接）变为可点击超链接，点击直接用浏览器打开；开发者邮箱也会识别为可点击的 `mailto` 链接；开源许可中的许可证地址同样可点击。
4. **清理文案**：全局移除「个人自用」「个人用途」等字样，统一保留「本地运行 · 不收集任何数据」。
5. **底部导航新增「首页」**：底部标签变为 5 个等宽按钮，依次为 **首页 / 外观 / 按应用 / 诊断 / 设置**，首页即主控制页面（方向按钮、待机/开始状态、警告提示、最近使用的应用）。
6. **修正 GitHub 仓库地址**：`AppConfig.GITHUB_REPO_URL` 更新为 `https://github.com/mrxianxlxl-ctrl/rotation-control`（此前 `mrxianxl-ctrl` 少了 `xl`，账号实际为 `mrxianxlxl-ctrl`），更新检查逻辑已同步校验。

### v1.0.0（versionCode 1）

- 首次发布：强制控制屏幕方向（14 种策略）、按应用单独设置方向、实时传感器诊断、外观自定义、设置项、GitHub Releases 检查更新、反馈邮件。

---

## 一、功能总览

### 1. 主界面（首页）
- 顶部标题「旋转控制」，右侧紫色胶囊版本号（当前显示 `1.0.3`），右上角三点菜单。
- 一排圆形方向图标（默认 6 个：竖屏、横屏、反向竖屏、反向横屏、全自动、设置），当前选中项蓝色高亮。
- 状态区：左侧暂停图标 + 「待机中 / 运行中」文字，右侧紫色圆角「开始 / 暂停」按钮。
- 系统自动旋转未开启（且未在运行时）显示深色警告横幅：**「请启用系统的自动旋转设置。否则，可能无法旋转到反向等方向。」**
- 底部 5 个等宽标签：**首页 / 外观 / 按应用 / 诊断 / 设置**（非首页时左上角有返回箭头，可随时回到首页）。
- 首页下方「最近使用的应用」区域（需开启无障碍服务后自动积累记录，点击可快速设置该应用方向）。

### 2. 通知栏方向控制按钮（v1.0.1 新增）
当旋转控制处于「运行中」时，常驻通知会显示一排可点击的圆形方向按钮：

| 状态 | 显示内容 |
| --- | --- |
| 折叠态（默认） | 竖屏、横屏、反向竖屏、反向横屏 + 「展开」按钮（向下箭头） |
| 展开态 | 按「外观 → 方向按钮」配置依次显示（默认：竖屏、横屏、反向竖屏、反向横屏、全自动、设置，最多 8 个）+ 「收起」按钮（向上箭头） |

- 点击任一方向按钮：**立即生效**（不需要打开 App），同时更新全局方向、通知高亮与 App 内主界面的高亮状态。
- 点击「设置」：直接打开 App 并切换到「设置」标签页。
- 点击通知标题 / 状态文字：打开 App 首页。
- 手动在通知栏选择的方向优先于「全局 / 按应用 / 电源 / 耳机」策略立即生效，直到切换前台应用、回到本应用，或在 App 内重新选择方向。
- 通知按钮的配色（前景色、选中背景色等）与图标形状跟随「外观」设置；开启「通知隐私」后状态文字只显示「正在运行」。
- 展开 / 折叠状态保存在本地；通知权限被拒绝或关闭时按钮不可见。

### 3. 方向策略（14 种真实方向）
竖屏、横屏、反向竖屏、反向横屏、不指定、全自动、竖屏自动、横屏自动、左侧躺、右侧躺、倒立、全向、顺方向、反向。

| 类型 | 模式 | 实现方式 |
| --- | --- | --- |
| 锁定方向 | 竖屏 / 横屏 / 反向竖屏 / 反向横屏 / 左侧躺 / 右侧躺 / 倒立 | 关闭自动旋转并写入固定角度（`ACCELEROMETER_ROTATION=0` + `USER_ROTATION`） |
| 交给系统 | 全自动 | 开启系统自动旋转（`ACCELEROMETER_ROTATION=1`） |
| 不干预 | 不指定 | 不修改任何系统设置；若正在运行会停止控制并恢复自动旋转 |
| 传感器智能 | 竖屏自动 / 横屏自动 / 全向 / 顺方向 / 反向 | 前台服务监听加速度计实时计算方向并刷新 `USER_ROTATION` |

### 4. 外观页
- 颜色自定义（带取色器：预设色板 + `#RRGGBB` 输入 + 实时预览）：
  前景色、背景色、选中时的前景色、选中时的背景色、基色。
- 「重置主题」按钮。
- 方向按钮网格（15 项，含「设置」），带勾选状态，用于控制主界面顶部与通知栏展开态显示哪些按钮；「重置按钮布局」。
- 图标形状：圆形、圆角、方形、无边框（同时作用于 App 内图标与通知栏按钮）。
- 「将状态栏图标设为透明」开关（隐藏常驻通知在状态栏上的小图标）。

### 5. 按应用页
- 搜索框（应用名 / 包名）+ 筛选标签（全部、有启动图标、有单独设置）。
- 应用列表：图标、名称、包名、当前策略胶囊。
- 点击任意应用可单独指定方向策略（或「跟随全局」）。
- 通过无障碍服务识别前台应用并自动切换方向；回到本应用时应用全局方向。

### 6. 诊断页
- 「测试方向」按钮网格：点击立即应用该方向（需已授权修改系统设置）。
- 「判定结果」卡片：当前检测到的方向与倾斜角度。
- 中央雷达圆盘：紫色扇区（当前方向 ±45°）、指针、指示点，四向标注。
- 实时数值：X / Y / Z 加速度与角度。
- 选项：「平放时保持方向」「边界缓冲（±5°）」。

### 7. 设置页
- 应用主题：跟随系统（默认）/ 浅色 / 深色。
- 根据电源类型控制（开关）+ 连接电源时的屏幕方向。
- 连接耳机时的屏幕方向（默认「跟随全局」）。
- 系统设置警告（开关，默认开启）。
- 通知隐私（开关）：常驻通知不显示当前方向。
- 通知设置入口（跳转系统通知设置）。
- 权限状态：修改系统设置 / 无障碍服务（点击前往设置）。
- 更新分组：**检查更新** 入口（显示当前版本；检查进行中或 4 秒冷却期内自动禁用并显示状态）。

### 8. 右上角三点菜单
开源许可、隐私政策、**给开发者发邮件**、分享此应用、**检查更新**。

- 「给开发者发邮件」直接调用系统邮件客户端，收件人为 `AppConfig.DEVELOPER_EMAIL`（默认 `mebot@qq.com`）；
  邮件主题自动生成：`旋转控制 <版本名> (versionCode <版本号>, Android <系统版本>)`，例如 `旋转控制 1.0.3 (versionCode 4, Android 15)`；正文为空。
- 未安装邮件客户端时会 Toast 提示收件地址。

### 9. 版本更新（GitHub Releases，镜像 + 本地缓存）
- 常量 `AppConfig.GITHUB_REPO_URL` = `https://github.com/mrxianxlxl-ctrl/rotation-control`。
- **镜像优先**：`AppConfig.GITHUB_MIRRORS` 默认配置 `https://gh-proxy.com/`、`https://ghproxy.net/`，请求时按顺序尝试 `镜像前缀 + https://api.github.com/repos/<owner>/<repo>/releases/latest`，全部失败后直连 `api.github.com`；镜像返回 HTML 拦截页、403 等会自动跳到下一个线路。
- 请求头：`User-Agent: RotationControl/<版本> (Android <系统>; <厂商> <型号>)`、`Accept: application/vnd.github+json`、`X-GitHub-Api-Version: 2022-11-28`（匿名请求）。
- **本地缓存与 24 小时限次**：
  - 成功获取后保存 Release JSON、ETag 与缓存时间；同一应用版本在任意连续 24 小时内最多发起 **2 次** 网络检查（手动 + 静默合计，滚动窗口）；
  - 静默检查在 24 小时缓存期内直接使用缓存，不访问网络；
  - 手动检查在额度用完后直接返回缓存；若 2 次均失败且无缓存，则提示还需等待多久，并给出浏览器备用入口；
  - 应用版本变化（如升级到新版本）后自动重置缓存与计数；网络检查全失败但本地有缓存时优先用缓存兜底。
- ETag 条件请求：第二次请求携带 `If-None-Match`，内容未变返回 `304` 并复用本地缓存。
- **按钮禁用与冷却**：检查进行中（含静默检查、下载中）设置页「检查更新」行与三点菜单项禁用；点击后冷却 **4 秒**，期间显示「N 秒后可再次检查 / Ns 后可点」且不可点击，错误弹窗的「重新检查」同样受冷却限制。
- 403 / 429 / 401 / 下载失败时显示友好原因与建议，并提供 **「在浏览器中打开 Releases 页面」** 按钮（跳转 `<仓库地址>/releases/latest`）以及「重新检查」「关闭」。
- 有新版本时弹出对话框，展示新版本号与更新说明；点击「立即更新」后自动下载 APK（同样优先走镜像，并校验文件 ZIP 头，防止把镜像 HTML 错误页当成安装包），再拉起系统安装界面（首次会引导开启「安装未知应用」权限）。
- 若 Release 未附带 `.apk` 资源，也会尝试从更新说明正文中匹配 `.apk` 直链；都没有时提供浏览器手动下载入口。

### 10. 桌面长按快捷方式（v1.0.3 单按钮切换）
在桌面长按「旋转控制」应用图标，快捷菜单中只有 **1 个** 快捷按钮，文案与动作随当前运行状态自动切换：

| 当前状态 | 快捷按钮显示 | 点击后的行为 |
| --- | --- | --- |
| 未运行 | **开始** | 按当前全局方向立即开始控制，提示「已开始旋转控制：<方向>」，按钮变为「暂停」 |
| 运行中 | **暂停** | 立即暂停控制、停止前台服务并归还系统自动旋转，提示「已暂停旋转控制」，按钮变为「开始」 |

- 通过系统动态快捷方式（`ShortcutManagerCompat`）发布，固定只发布 `shortcut_toggle` 这一个快捷方式；文案（短/长标签）与图标随状态实时更新。
- 使用独立的透明无界面 `ShortcutActivity` 执行切换后立刻结束，**不会打开 App**，也不出现在最近任务中。
- 若未运行时点击「开始」但尚未授予「修改系统设置」权限，或全局方向为「不指定」，会 Toast 提示并自动打开 App 引导处理；此时按钮仍保持「开始」。
- 状态同步点：应用启动/重载、主界面开始/暂停/选方向、通知栏切换方向、快捷方式点击切换后都会立即刷新快捷方式文案与图标。
- 图标为 `drawable/ic_shortcut_start.xml`、`drawable/ic_shortcut_pause.xml`；部分定制桌面可能不展示动态快捷方式或更新文案有延迟，属桌面支持差异。

---

## 二、安装

成品安装包位于：`app/build/outputs/apk/release/app-release.apk`（已用 release 密钥签名，可直接安装）。

1. 将 APK 传到手机（数据线 / 网盘 / 聊天工具均可）。
2. 点击安装，系统提示「未知来源」时允许即可。
3. 首次打开按引导授予权限（见下一节）。
4. 从 v1.0.0 ~ v1.0.2 升级：同一签名可直接覆盖安装，数据保留（本版本不读取、不保存任何 Token）。
   - 注：升级后首次打开 App 会发布唯一的桌面长按快捷方式，之后长按图标即可看到「开始 / 暂停」单按钮。

---

## 三、首次使用必读（权限说明）

| 权限 | 用途 | 授予方式 |
| --- | --- | --- |
| 修改系统设置 `WRITE_SETTINGS` | **核心权限**，用于更改屏幕方向与自动旋转状态 | 点击方向图标 / 警告条 → 在系统页面打开「允许修改系统设置」，返回后自动继续 |
| 无障碍服务 | 按应用控制方向：仅用于识别前台应用包名 | 按应用页顶部提示 → 系统设置 → 无障碍 → 「旋转控制 · 按应用方向」开启 |
| 安装未知应用 `REQUEST_INSTALL_PACKAGES` | 应用内更新时安装新版本 APK | 首次点击「立即更新」时按提示开启 |
| 通知 `POST_NOTIFICATIONS`（Android 13+） | 显示带方向按钮的常驻通知 | 首次启动时系统弹窗；不授权时看不到通知栏按钮 |
| 网络 `INTERNET` | 仅用于检查更新与下载安装包 | 安装时自动授予 |
| 前台服务 `FOREGROUND_SERVICE(SPECIAL_USE)` | 维持智能方向、按应用策略与通知栏方向按钮运行 | 安装时自动授予 |

> 本应用不申请相机、麦克风、存储、位置、通讯录等任何无关权限。

### 快速上手
1. 打开应用 → 弹出权限引导 → 点「去授权」开启「修改系统设置」。
2. 回到首页，点击顶部任一方向图标（或先点选方向再点「开始」）。
3. 授权通知权限后，下拉通知栏即可看到一排方向按钮，点一下立即切换，点向下箭头展开全部按钮。
4. 长按桌面上的「旋转控制」图标，出现唯一的「开始 / 暂停」快捷按钮：未运行时显示「开始」，运行中显示「暂停」，点一下即可切换，无需打开 App。
5. 需要「按应用」时：底部「按应用」→ 开启无障碍 → 选择应用 → 选择方向。

---

## 四、自定义配置（改这几处即可）

| 配置 | 位置 | 当前值 |
| --- | --- | --- |
| 开发者邮箱 | `app/src/main/java/com/rotationcontrol/app/core/AppConfig.kt` → `DEVELOPER_EMAIL` | `mebot@qq.com` |
| 反馈邮件主题 | 同上 → `feedbackSubject()`（自动拼接版本名、versionCode、Android 版本） | `旋转控制 1.0.3 (versionCode 4, Android …)` |
| GitHub 仓库地址 | 同上 → `GITHUB_REPO_URL` | `https://github.com/mrxianxlxl-ctrl/rotation-control` |
| GitHub 镜像列表 | 同上 → `GITHUB_MIRRORS` | `https://gh-proxy.com/`、`https://ghproxy.net/`（最后自动直连兜底） |
| 版本号 | `app/build.gradle.kts` → `versionName` / `versionCode` | `1.0.3` / `4` |

> `GITHUB_REPO_URL` 支持 `https://github.com/owner/repo` 形式（末尾斜杠、`.git` 后缀均可）。

---

## 五、本地构建

### 环境要求
- JDK 17 或更高
- Android SDK：Platform **API 37（Android 17，minorApiLevel 1）**、Build-Tools 36+
- Gradle 9.7.1（项目自带 wrapper，也可以直接用 Android Studio 打开）

### 方式 A：Android Studio（推荐）
1. `File → Open` 选择本项目根目录（含 `settings.gradle.kts` 的目录）。
2. 等待 Gradle 同步完成（首次需联网下载依赖）。
3. 若没有 `local.properties`，Android Studio 会自动写入本机 SDK 路径。
4. `Build → Build App Bundle(s) / APK(s) → Build APK(s)`，或菜单 `Build → Generate Signed App Bundle or APK`。
5. 产物位于 `app/build/outputs/apk/release/app-release.apk`。

### 方式 B：命令行
```bash
# 1) 设置环境变量（Windows PowerShell 用 $env:JAVA_HOME="..."）
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk

# 2) 写入 SDK 路径（首次）
echo "sdk.dir=$ANDROID_HOME" > local.properties

# 3) 构建（Linux / macOS / Git Bash）
chmod +x gradlew
./gradlew assembleRelease

# Windows CMD / PowerShell
gradlew.bat assembleRelease
```
或直接使用脚本：`./scripts/build.sh`。

> 产物：`app/build/outputs/apk/release/app-release.apk`。
> 注：`gradle.properties` 已包含 `android.suppressUnsupportedCompileSdk=37.1` 以消除 AGP 编译 SDK 提示。

### 关于签名
- 密钥库：`keystore/rotation.jks`（**已保存在项目目录，但被 `.gitignore` 忽略，未推送到 GitHub**）
- 别名：`rotation`，密钥库 / 密钥口令：`rotation2026`
- 可在构建时用环境变量覆盖：`ROTATION_STORE_PASSWORD`、`ROTATION_KEY_ALIAS`、`ROTATION_KEY_PASSWORD`
- ⚠️ 请务必备份 `keystore/rotation.jks`。**同一台手机升级安装要求签名一致**，丢失密钥将无法覆盖安装（只能卸载重装、数据丢失）。
- 若在另一台电脑 / GitHub Actions 构建，请把 `keystore/rotation.jks` 一并带过去（或配置 Secrets，见下）。

---

## 六、发布到 GitHub 与后续版本更新

### 仓库与分支
- 仓库：`https://github.com/mrxianxlxl-ctrl/rotation-control`（默认分支 `main`）
- 已忽略：`local.properties`、`keystore/`、`build/`、`.gradle/`、`artifacts/`、`build.log` 等

### 发布新版本（应用内自动提示更新）
1. 修改 `app/build.gradle.kts`：`versionCode +1`、`versionName` 改为新版本（如 `1.0.4`）。
2. 本地执行 `./gradlew assembleRelease` 生成新 APK。
3. 在 GitHub 创建新的 Release：
   - Tag：`v1.0.4`（应用按 `tag_name` 去掉 `v` 后比较版本）；
   - 标题：`1.0.4`；
   - 正文：写更新说明（会显示在应用的更新弹窗中）；
   - 附件：上传 `app-release.apk`（**文件名需以 `.apk` 结尾**，应用会取第一个 `.apk` 资源）。
4. 旧版本应用在下次启动（或手动点「检查更新」）时会发现 `1.0.4` 并弹出更新提示，点击「立即更新」自动下载安装。

```bash
git tag v1.0.4
git push origin v1.0.4
```

### 可选：GitHub Actions 自动发布
仓库已包含 `.github/workflows/release.yml`：推送 `v*` 标签时自动构建并创建 Release。
需在仓库 `Settings → Secrets and variables → Actions` 中配置：

| Secret | 说明 |
| --- | --- |
| `KEYSTORE_BASE64` | `keystore/rotation.jks` 的 Base64（PowerShell：`[Convert]::ToBase64String([IO.File]::ReadAllBytes("keystore\rotation.jks"))`） |
| `ROTATION_STORE_PASSWORD` | 密钥库口令（默认 `rotation2026`） |
| `ROTATION_KEY_ALIAS` | 别名（默认 `rotation`） |
| `ROTATION_KEY_PASSWORD` | 密钥口令（默认 `rotation2026`） |

> 检查更新使用匿名 GitHub API，限额为 60 次/小时/公网 IP（共享网络下可能被其他用户耗尽）；应用已加入规范 User-Agent、ETag 304 缓存、失败/限流退避与浏览器备用入口，偶尔遇到 403 时可直接点弹窗里的「在浏览器中打开 Releases 页面」手动下载。

---

## 七、项目结构

```
RotationControl/
├─ README.md
├─ .gitignore
├─ build.gradle.kts / settings.gradle.kts / gradle.properties
├─ gradle/libs.versions.toml               # 依赖版本目录
├─ scripts/build.sh                        # 一键构建脚本
├─ .github/workflows/release.yml           # 推送 tag 自动发版（可选）
├─ keystore/rotation.jks                   # 发布签名密钥（不入库，务必保留）
└─ app/
   ├─ build.gradle.kts                     # 包名、版本（1.0.3 / 4）、签名配置
   └─ src/main/
      ├─ AndroidManifest.xml               # 权限、服务、FileProvider、快捷方式入口声明
      ├─ res/
      │  ├─ layout/notification_controls_collapsed.xml  # 通知栏方向按钮（折叠态）
      │  ├─ layout/notification_controls_expanded.xml   # 通知栏方向按钮（展开态）
      │  ├─ drawable/ 通知小图标、启动图标前景 / 背景、快捷方式图标（开始 / 暂停）
      │  ├─ mipmap-anydpi-v26/ 自适应启动图标
      │  └─ values / values-night / xml（字符串、主题、无障碍配置、FileProvider 路径）
      └─ java/com/rotationcontrol/app/
         ├─ MainActivity.kt                # 入口（Edge-To-Edge、通知权限、外部标签页跳转）
         ├─ ShortcutActivity.kt            # 桌面单按钮快捷方式入口（透明无界面，切换开始/暂停）
         ├─ AppState.kt                    # 表现层状态（单一数据源，读写 Prefs + 触发服务 + 刷新快捷方式）
         ├─ core/
         │  ├─ AppConfig.kt                # 可修改常量：邮箱、仓库地址、镜像列表、feedbackSubject()
         │  ├─ ToggleShortcut.kt           # 动态快捷方式发布：未运行=开始 / 运行中=暂停（仅 1 个）
         │  └─ RotationMode.kt             # 14 种方向 + 设置 的枚举定义
         ├─ data/
         │  ├─ PrefsStore.kt               # SharedPreferences 持久化（主题、规则、通知展开状态等）
         │  ├─ RotationController.kt       # 唯一写系统方向设置的出口（Settings.System）
         │  ├─ OrientationCalculator.kt    # 加速度计 → 方向判定（平放保持、±5° 缓冲）
         │  ├─ AppRepository.kt            # 已安装应用列表 / 图标 / 名称
         │  └─ UpdateChecker.kt            # 更新检查：镜像候选、24h 缓存/限次、ETag、版本比较、镜像下载 APK
         ├─ service/
         │  ├─ RotationService.kt          # 前台服务：智能方向、电源/耳机策略、通知栏方向面板
         │  ├─ NotifIconRenderer.kt        # 通知栏按钮位图绘制（android.graphics）
         │  ├─ RotationAccessibilityService.kt # 识别前台应用 → 按应用策略；切换应用清除手动覆盖
         │  └─ RotationEngine.kt           # 同进程共享状态（前台包名、手动覆盖方向）
         └─ ui/
            ├─ RotationApp.kt              # 根界面：顶栏、方向图标行、五标签、菜单、弹窗、更新流程
            ├─ theme/Theme.kt              # 调色板推导（浅色/深色 + 自定义颜色）
            ├─ components/                 # 手绘矢量图标、方向图标、取色器、单选 / 信息（可点击链接）/ 更新弹窗
            └─ screens/                    # Home / Appearance / PerApp / Diagnostics / Settings
```

分层约定：界面层只调用 `AppState`；`AppState` 负责持久化与触发服务；`data/` 只做数据与系统写入；`service/` 负责后台策略与通知面板；`core/` 只放常量与枚举。

---

## 八、隐私

- 不收集、不上传、不分享任何数据；无广告、无统计、无崩溃上报 SDK。
- 所有配置仅保存在本机 SharedPreferences，卸载即清除。
- 网络访问仅发生在检查更新 / 下载安装包时：仅匿名请求 GitHub API 与 Release 附件，优先经可配置的第三方 GitHub 镜像（`gh-proxy.com`、`ghproxy.net`）转发，镜像不可用时直连 GitHub；不发送任何账号或鉴权信息。
- 无障碍服务只读取 `TYPE_WINDOW_STATE_CHANGED` 事件中的包名，不读取窗口内容。

---

## 九、已知限制

- 强制方向依赖「修改系统设置」权限，个别厂商系统（如 MIUI / EMUI 的增强旋转）可能覆盖该设置，可在系统设置中关闭「增强自动旋转」类选项。
- 智能方向（竖屏自动 / 横屏自动 / 全向等）由前台服务持续监听传感器，会增加少量耗电。
- 「顺方向 / 反向」简化为全向自动（按传感器角度切换 0/1/2/3），未区分顺/逆时针历史路径。
- 按应用策略依赖无障碍服务；部分系统在后台清理无障碍服务后需要重新开启。
- 通知栏方向按钮依赖通知权限（Android 13+）；若关闭通知或受勿扰模式限制，按钮将不可见。
- 通知栏展开态最多显示 8 个按钮（超出部分请精简「外观 → 方向按钮」或使用 App 内主界面）。
- 镜像与 GitHub 匿名 API 均可能偶发 403 / 超时；应用已做镜像切换、24 小时缓存、同版本 24 小时最多 2 次请求与 4 秒点击冷却，仍失败时可直接使用弹窗内的「在浏览器中打开 Releases 页面」按钮手动下载。
- 第三方镜像的可用性会随时间变化，可在 `AppConfig.GITHUB_MIRRORS` 中增删；所有镜像都失败时会自动直连 `api.github.com`。
- 桌面长按快捷方式使用动态快捷方式（`ShortcutManagerCompat`）实现单按钮自动切换；个别定制桌面可能不展示动态快捷方式或文案刷新有延迟，重新打开一次 App 或重启桌面后一般恢复；未授权「修改系统设置」时会自动打开 App 引导授权。
