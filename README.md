<p align="center">
  <picture>
    <source media="(prefers-color-scheme: light)" srcset="extras/brand/app-logos/maortv_logo_eggshell_light.png">
    <img src="extras/brand/app-logos/maortv_logo_eggshell.png" alt="MaorTV" width="360">
  </picture>
</p>

<p align="center">
  <b>专为电视直播打造的 Android TV IPTV 播放器</b><br>
  <sub>开机即直播 · 简体中文默认 · 频道延迟与连接速度一目了然 · 自带 M3U / Xtream / Stalker 源接入</sub>
</p>

<p align="center">
  <img alt="平台" src="https://img.shields.io/badge/平台-Android%20TV-3DDC84?logo=android&logoColor=white">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.4.20-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Compose for TV" src="https://img.shields.io/badge/Jetpack%20Compose-for%20TV-4285F4?logo=jetpackcompose&logoColor=white">
  <img alt="播放引擎" src="https://img.shields.io/badge/引擎-libmpv%20%2B%20ExoPlayer-FB8C00">
  <img alt="许可" src="https://img.shields.io/badge/许可-GPLv3-blue">
  <a href="https://github.com/magic-monkey/MaorTV/releases/latest">
    <img alt="最新版本" src="https://img.shields.io/github/v/release/magic-monkey/MaorTV?label=%E6%9C%80%E6%96%B0%E7%89%88%E6%9C%AC&color=brightgreen">
  </a>
</p>

---

> ## ⚠️ 郑重声明：本项目是基于 OwnTV 修改的衍生版本
>
> **MaorTV 不是原创项目。** 它是在上游开源项目 **[OwnTV](https://github.com/ahXN00/OwnTV)**（作者
> [@ahXN00](https://github.com/ahXN00)，及其配套的
> **[OwnTV_Core](https://github.com/ahXN00/OwnTV_Core)** 核心库）的基础上修改、裁剪并重新打包而成的
> **非官方衍生版本（fork）**，与上游作者及上游社区没有任何隶属或背书关系。
>
> - 上游项目的名称、商标、图标与文档版权归其原作者所有；本仓库仅在 GPLv3 许可允许的范围内使用与修改其代码。
> - 本仓库的修改集中在**直播体验、国内使用习惯与品牌外观**三方面（详见下文「本修改版做了什么」）；
>   播放器内核、数据库、同步、解析、EPG 与双播放引擎等绝大部分代码均直接来自上游。
> - 上游的问题、需求与翻译贡献请到上游仓库提出；只有本修改版自身的问题才提到本仓库。
> - 本项目沿用上游的 **GNU General Public License v3.0**，详见 [LICENSE](LICENSE)。

---

## 这是什么

MaorTV 是一个原生 **Android TV** IPTV **播放器**，用 Kotlin 与 Jetpack Compose for TV 编写。它只做播放器
一件事：你自己提供 **M3U** 播放列表（URL 或本地文件）、**Xtream** 账号或 **Stalker/Ministra** 门户
（Portal URL + MAC）。

> ⚠️ MaorTV **不附带**任何频道、播放列表、订阅或直播流。你添加什么源、看到什么内容，责任都在你自己。

> <font color="#c99700">**关于更新与需求的说明**：本项目出发点是满足个人需求而创建，无定期更新计划，也无法满足其他需求；个人时间精力有限，如有个性定制化的 issues，不保证会实现。</font>

相比上游，本修改版把重心完全放在**电视直播**上：打开应用直接进直播、界面默认简体中文、字号按客厅
观看距离放大、每个频道旁边直接显示延迟、播放时显示实时连接速度。

## 本修改版做了什么

### 📺 直播专版

- **导航栏只保留直播相关分区**：搜索、主页、直播、节目指南、更多。
  「更多」里是设置、收藏、观看记录、备份和恢复、本地同步、错误日志与关于。
  体育、电影、剧集、下载、本地文件五个分区**不再出现在导航栏**——它们的代码仍在核心里，只是
  界面上没有入口（除非你自己把遥控器快捷键映射到这些分区）；需要恢复时把对应的 `MainSection`
  加回 `StageRail.kt` 的 `StageRailOrder` 即可。
- **开机直进全屏直播**：启动即播放上次观看的频道；还没有观看记录时，直接进入直播频道列表。
- **界面默认简体中文**：「跟随系统」在本版本里解析为 `zh-CN`；手动选过的其他语言照旧生效。

### 🔢 看得见的网络状态

- **每个频道显示延迟**：台名旁显示该频道流地址的**首字节耗时（TTFB）**，按快慢分三档着色——
  `< 200 ms` 绿色、`< 1000 ms` 琥珀色、更高为红色；连不上的频道显示「—」，测量中显示「…」。
  只探测屏幕上已组合出来的行，结果缓存 5 分钟；正在播放时降到单并发，播放列表的连接数占满时
  干脆不测，绝不为了一个数字掐断你正在看的画面。
- **播放时显示实时连接速度**：播放器顶栏信息条末尾显示当前下行速率，Mbps / kbps 自动切换，
  速率为零时自动隐藏。

  <img src="extras/screenshots/maortv-speed-chip.png" alt="播放顶栏显示连接速度" width="620">
- **播放中的侧边频道列表同样显示延迟**：全屏播放时按 `DPAD_LEFT` 打开的浮层与主列表保持一致。

### 🔠 看得清的字号

- **界面字号整体放大**：各档文字上调 2~3 号，频道名与节目名提升最明显。
- **字体缩放上限提高到 200%**（上游为 140%），按 5% 一档调节。
- **频道编号列宽随字号缩放**：高字号下编号不再被截成「7…」。

### 🎨 MaorTV 品牌

- **全新应用图标**：采用 MaorTV v12 品牌标 —— 渐变 M 图形 +「Maor」+「TV」，M 斜臂端边与三角斜边
  视觉等宽；方形应用图标以 M 标为视觉中心（整体留白适配 TV 桌面），电视桌面 Banner 与 4K 主屏图同步更新。
- **应用内品牌同步更换**：导航栏、关于页、图标选择器与启动页统一使用新的 M 图形（小尺寸场景不再显示
  中间的 Maor 字样，保证清晰）；关于页字标改为 SF Rounded Bold 的「Maor」+「TV」。
- **项目更名为 MaorTV**：应用名、界面文案（25 种语言包）、发布包名 `MaorTV-*.apk` 与 GitHub 仓库
  全部同步更名。

### 🔄 自带更新与签名

- **应用内在线更新**：自动检查**本仓库**的最新 Release，下载并调起系统安装。
  （更新源必须指向本仓库——指向上游会拿到用不同密钥签名的 APK，Android 会拒绝覆盖安装。）
- **正式签名发布**：Release 包由固定私钥签名，可直接覆盖升级，不需要卸载重装。

## 沿用上游的能力

以下功能来自上游 OwnTV，本修改版原样保留：

- **双播放引擎**：libmpv（FFmpeg）求最广的兼容，ExoPlayer（Media3）求直播秒开；自动回退，支持按频道单独指定。
- **4K HDR** 直出、可选自动帧率匹配、环绕声与立体声兜底、150% 音量增强。
- **字幕**：文本、图形与隐藏字幕，支持 OpenSubtitles 搜索与本地文件。
- **源接入**：Xtream、M3U、Stalker/Ministra，支持用手机扫码 + PIN 在电视上添加。
- **电视节目指南（EPG）**：XMLTV 多源、当前节目标记、自动频道匹配。
- **回看与录制**：最多 7 天回看、直播时移，以及没有节目指南的频道的「回到…」；
  录制入口仍在（节目指南、频道列表、播放中），但**录制列表所在的「下载」分区已从导航栏移除**，
  想看回放需要先按上面的方法把该分区加回来。
- **多画面**：最多四路频道同屏，其中一路出声音（需在设置中开启）。
- **多用户配置**：各自的收藏、历史与续播点，PIN 锁与儿童模式。
- **备份与恢复**：单个 `.own` 文件，可选加密，本地或 Wi-Fi 传输。
- **深色 / 浅色主题**、自选强调色与背景、遥控器按键自定义、远程快捷键。
- **多语言界面**：沿用上游的全部语言包，本版本默认简体中文。
- **可导出的播放错误日志**，便于排查不听话的直播流。

## 📸 截图

<table>
  <tr>
    <td align="center"><img src="extras/screenshots/maortv-live-list.png" alt="直播频道列表"><br><sub>直播列表 — 节目名与延迟</sub></td>
    <td align="center"><img src="extras/screenshots/maortv-guide.png" alt="电视节目指南"><br><sub>电视节目指南（EPG）</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="extras/screenshots/maortv-player-overlay.png" alt="播放中的频道列表"><br><sub>播放中 — 侧边频道列表同样显示延迟</sub></td>
    <td align="center"><img src="extras/screenshots/maortv-about.png" alt="关于页"><br><sub>关于页 — MaorTV 品牌</sub></td>
  </tr>
  <tr>
    <td align="center" colspan="2"><img src="extras/screenshots/maortv-icon-themes.png" alt="MaorTV 图标与 Banner"><br><sub>MaorTV 应用图标与电视桌面 Banner</sub></td>
  </tr>
  <tr>
    <td align="center" colspan="2"><img src="extras/screenshots/maortv-tv-desktop.png" alt="电视桌面上的 MaorTV"><br><sub>电视桌面上的 MaorTV</sub></td>
  </tr>
</table>

更多截图见 **[extras/screenshots/](extras/screenshots/)**。

## 📥 安装

从 [**最新 Release**](https://github.com/magic-monkey/MaorTV/releases/latest) 下载签名 APK：

```
https://github.com/magic-monkey/MaorTV/releases/latest/download/MaorTV.apk
```

每个 Release 提供三个文件：

| 文件 | 用途 |
|------|------|
| `MaorTV.apk` | arm 架构，**所有真实电视盒子**用这个（上面的直链也是它） |
| `MaorTV-<版本>.apk` | 与 `MaorTV.apk` 内容相同，带版本号便于归档 |
| `MaorTV-x86_64-<版本>.apk` | 模拟器与少数 Intel 盒子 |

安装方式：U 盘拷贝、`adb install`、或「Send files to TV」之类的局域网传文件工具。
最低 **Android 8.0 / API 26**。

> 请只从本仓库的 Releases 安装。**不要**使用上游 OwnTV 的 Downloader 短码——它下载的是上游的 APK，
> 签名不同，无法覆盖安装本应用。

## 🗓️ 第一次使用：别忘了添加 EPG 源

节目指南不会自动出现，需要你告诉应用去哪里取节目单：

**设置 › 来源与节目指南 › 电子节目指南（EPG）源 › 添加 › 从播放列表填充**

如果播放列表自带 XMLTV 地址，这一步会自动填好；否则手动填入 XMLTV URL（支持 `.gz`）。
添加后同步一次，**重启应用**，频道列表里的「正在播出 / 接下来」才会刷新。
部分频道没有节目名，通常是 XMLTV 源本身没有提供这些频道的数据，不是程序故障。

## 🛠️ 从源码构建

> 只想装来用的话直接看上面的[安装](#-安装)一节。

本仓库的界面代码依赖核心库（`tv.own.owntv:core` / `:player-core`）中尚未发布的接口，因此**从源码
构建核心库**，而不是拉取已发布的 Maven 制品。核心库同样是本修改版的 fork：
**[magic-monkey/OwnTV_Core](https://github.com/magic-monkey/OwnTV_Core)**，固定在
`.github/workflows/android.yml` 里 `CORE_SHA` 指定的提交上。

```bash
# 1. 取出核心库源码（提交号见 .github/workflows/android.yml 的 CORE_SHA）
git clone https://github.com/magic-monkey/OwnTV_Core.git
git -C OwnTV_Core checkout <CORE_SHA>

# 2. 构建本应用，指向核心库源码
./gradlew assembleStandardRelease -Powntv.corePath="$PWD/OwnTV_Core"
```

- **构建变体**：`standard` 用于真实设备与 arm 模拟器，`x86_64` 用于 x86_64 模拟器。
  原生播放库只会在 ABI 匹配的包体里加载。
- **签名**：Release 构建从环境变量 `KEYSTORE_FILE` / `KEYSTORE_PASSWORD` / `KEY_ALIAS` /
  `KEY_PASSWORD` 读取签名凭据（CI 通过 GitHub Secrets 注入）；本地也可以把这四项写成
  `owntv.keystoreFile` / `owntv.keystorePassword` / `owntv.keyAlias` / `owntv.keyPassword` 放进
  **用户级** `~/.gradle/gradle.properties`（不要提交进仓库）。两者都没有时构建照常成功，只是产物未签名。
- 命令行产物位于 `app/build/outputs/apk/`。

**技术栈**

| 领域 | 选型 |
|------|------|
| 语言 | Kotlin 2.4.20（不使用 `kotlin-android` 插件） |
| 构建 | AGP 9.4.0 / Gradle 9.8.2，KSP2 2.3.11，JDK 25 |
| 界面 | Jetpack Compose for TV（`androidx.tv:tv-material` 1.1.0），Compose BOM 2026.08.00 |
| 媒体 | **libmpv**（FFmpeg）· **ExoPlayer / Media3** 1.11.1 |
| 数据库 | Room 2.8.5 + Paging 3.5.1 + FTS4 |
| 依赖注入 · 网络 · 图片 | Koin 4.2.2 · OkHttp 5 · Coil 3.6.0 |

`minSdk 26`，`targetSdk 36`，`compileSdk 37`，`applicationId tv.own.owntv`（沿用上游包名，以便覆盖升级）。

## 📚 文档

- 📖 **[上游用户指南](extras/USER_GUIDE.md)**（英文）— 上游 OwnTV 的完整功能说明与遥控器快捷键。
  注意其中关于体育、电影、剧集、下载、本地文件分区的描述在本修改版中**没有导航入口**。
- 📄 **[上游产品说明书](extras/OwnTV_Master_Product_Brief.md)**（英文）— 上游的完整功能与架构参考。
- 📝 **[CHANGELOG.md](CHANGELOG.md)** — 本修改版自 `v0.2` 起的版本记录（`v5.2.3` 及更早为上游条目）。

## 🤝 参与

本仓库欢迎针对**本修改版**的问题反馈与改进建议。请保持「只做播放器、源由用户自带」的定位，
并沿用现有代码风格。

- 属于**上游 OwnTV** 的问题、需求与翻译贡献，请到
  [ahXN00/OwnTV](https://github.com/ahXN00/OwnTV) 提出。
- 界面翻译由上游的 [Hosted Weblate 项目](https://hosted.weblate.org/projects/owntv/) 维护。

## 🙏 致谢

- **[OwnTV](https://github.com/ahXN00/OwnTV)** 及其作者 [@ahXN00](https://github.com/ahXN00) ——
  没有上游的开源工作，就没有本修改版。
- **[Weblate](https://weblate.org/)** 与所有译者 — 多语言界面由他们提供。
- **[TMDB](https://www.themoviedb.org/)** — 影视元数据与预告片。
  **本产品使用 TMDB API，但未获 TMDB 认可或认证。**
- **[OpenSubtitles.com](https://www.opensubtitles.com/)** — 字幕搜索与下载。
  **本产品使用 OpenSubtitles API，但未获其认可或认证。** 使用你自己的账号登录，并受其条款与下载额度约束。
- **[mpv](https://mpv.io/)**（经由 [libmpv](https://github.com/mpv-android/mpv-android)，基于
  [FFmpeg](https://ffmpeg.org/)）与 **[Media3 / ExoPlayer](https://github.com/androidx/media)** ——
  两个播放引擎。
- [Jetpack Compose for TV](https://developer.android.com/jetpack/compose) ·
  [Room](https://developer.android.com/jetpack/androidx/releases/room) ·
  [Koin](https://insert-koin.io/) · [OkHttp](https://square.github.io/okhttp/) ·
  [Coil](https://coil-kt.github.io/coil/) · [ZXing](https://github.com/zxing/zxing)
  以及更广泛的 Kotlin / AndroidX 开源生态。

## ⚖️ 法律声明

MaorTV 只是一个媒体**播放器**。它不附带任何频道、播放列表、订阅或内容，也不认可、不协助访问未经授权的
直播流。用户对自己添加的源以及遵守相关法律与权利负有全部责任。

## 📄 许可

沿用上游的 **GNU General Public License v3.0（GPLv3）** — 见 [LICENSE](LICENSE)。

简而言之：你可以自由使用、研究、修改与再分发（包括商用），但任何再分发的版本（包括 fork 与基于它的
商业产品）同样必须以 GPLv3 授权并公开源码。

---

<sub>MaorTV 是基于 <a href="https://github.com/ahXN00/OwnTV">OwnTV</a> 修改的非官方衍生版本，遵循 GPLv3。</sub>
