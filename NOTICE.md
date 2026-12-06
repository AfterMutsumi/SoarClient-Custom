# 第三方组件与资产说明

本文件适用于 **SoarClient-Custom**。项目按 GNU LGPL v3 分发（见 [LICENSE](LICENSE)），
许可证全文集中在 [licenses/](licenses/)，逐项结论见 [licenses/THIRD-PARTY-NOTICES.md](licenses/THIRD-PARTY-NOTICES.md)。
本文件不含 HitFX 相关内容 —— 该功能已从本项目移除。

## 1. 上游项目

- **Legacy-SoarClient** — https://github.com/Soar-Client/Legacy-SoarClient
- 许可：GNU LGPL v3
- 版权：EldoDebug 及 Soar Client 全体贡献者
- 本项目是它的非官方衍生版本，不是官方发布，也未获得上游授权或背书。

## 2. libs/ 目录中随源码提交的 jar

这些是**编译期依赖**，由 ForgeGradle 自动从 `libs/` 读入（`build.gradle` 未显式声明）。
与上游同名文件字节数一致，本项目未修改。

`Java-WebSocket-1.5.4.jar`、`slf4j-api-2.0.7.jar`、`jcef.jar`、`jfxswt.jar` 已从 `libs/` 删除：
前者只被 ViaVersion 的 Velocity 平台类引用（本项目不加载该平台），后三者零引用。
删除后编译与实机启动均通过，详见 `PUBLICATION_AUDIT.md`。

| 文件 | 组件 | 许可 | 取证情况 |
|---|---|---|---|
| `ViaVersion-4.7.0-1.20-pre2-SNAPSHOT.jar` | ViaVersion | GPL-3.0 | jar 根目录内含 LICENSE 全文 |
| `ViaBackwards-4.7.0-1.20-pre1-SNAPSHOT.jar` | ViaBackwards | GPL-3.0 | 同属 ViaVersion 项目体系 |
| `ViaRewind-2.0.4-SNAPSHOT.jar` | ViaRewind | GPL-3.0 | 同属 ViaVersion 项目体系 |
| `snakeyaml-2.0.jar` | SnakeYAML | Apache-2.0 | jar 内含 META-INF/LICENSE.txt；ViaVersion 的 `util/Config` → `compatibility/Yaml1Compat` 需要它 |
| `lwjgl-soar.jar`、`lwjgl-soar-natives.jar` | LWJGL 2 定制构建 | BSD-3-Clause | Copyright (c) 2002-2008 Lightweight Java Game Library Project |
| `jfxrt.jar` | JavaFX 8 运行时（Azul Zulu FX 构建） | GPL-2.0 + Classpath Exception | 见下方说明，全文在 `licenses/GPL-2.0-CE-OpenJFX.txt` |

> **JavaFX jar 的来源与许可（已替换）。** 仓库内的 `libs/jfxrt.jar`
> 取自 **Azul Zulu 8.98.0.201-ca-fx-jdk8.0.514** 的 `jre/lib/ext/jfxrt.jar`，
> 该构建以 **GPL-2.0 + Classpath Exception** 授权，许可全文随发行包放在
> `META-INF/licenses/GPL-2.0-CE-OpenJFX.txt`。
>
> 之前的版本用的是 Oracle JDK 8 自带的 `jfxrt.jar`（18149 KiB，类文件头含
> `ORACLE PROPRIETARY/CONFIDENTIAL`），那份**不可再分发**，已从仓库移除。
>
> **代码仍在使用 JavaFX**：`management/music/MusicManager.java` 通过
> `javafx.scene.media.MediaPlayer` 播放本地音乐文件。`jfxswt.jar` 实测零引用，已从 `libs/` 删除。
>
> **已知限制**：JavaFX 的原生库（`jfxmedia.dll`、`prism_*.dll`、`glass.dll` 等）随 JDK 的
> `jre/bin` 一起分发，不在这两个 jar 内。本项目使用的 Adoptium JDK 8 不含 JavaFX，
> 因此仅把 jar 放进类路径时 JavaFX 无法初始化（实测报
> `Error initializing QuantumRenderer: no suitable pipeline found`，换成 Zulu 版 jar 同样如此）。
> 本地音乐播放要真正可用，需要把 JDK 换成带 JavaFX 的构建（如 Zulu FX）。此限制在替换前即已存在。

> **ViaVersion 系列是 GPL-3.0**，与 LGPL-3.0 属兼容方向但要求更严格：分发二进制时须一并提供其源码或获取方式。
> 运行时它们以独立 jar 形式放在启动器 `libraries/` 下，不嵌入本项目 jar。

## 3. 字体

位于 `src/main/resources/assets/minecraft/soar/fonts/`。

| 文件 | 来源 | 许可 | 说明 |
|---|---|---|---|
| `MiSans-Regular.ttf`、`MiSans-Medium.ttf`、`MiSans-Demibold.ttf` | 小米 MiSans | 小米《MiSans 字体知识产权许可协议》 | 非 SPDX / 非 OSI 协议，见下 |
| `MaterialSymbolsRounded.ttf` | Google Material Symbols | Apache-2.0 | 版权 Google LLC |
| `Icon.ttf` | 上游作者 EldoD 自制 | 随本项目 / 上游代码 | 内部串为 `Copyright (c) 2022, EldoD`，非第三方资产 |

**MiSans 使用说明（据小米官方协议）**

- 允许：免费商用；**嵌入软件并随软件一同分发**；调整粗细与间距。
- 禁止：对字形外观进行改编或二次开发；**单独再分发字体文件**；单独出租、再许可或售卖字体本身。
- 要求：**在软件中特别注明使用了 MiSans 字体**。

本项目已履行署名要求：主菜单界面左下角显示
`SoarClient-Custom v<版本> · MiSans font © Xiaomi`（见 `gui/mainmenu/GuiSoarMainMenu.java`）。
仓库中保留 MiSans 字体文件是为随软件嵌入，**不要把它们作为独立字体包再分发**。

MaterialSymbolsRounded.ttf 属 Apache-2.0，允许再分发与闭源嵌入；署名非强制，本项目仍在此列明来源。

## 4. 其它资源

| 资源 | 位置 | 状态 |
|---|---|---|
| 机械键盘音效（78 个 wav） | `assets/minecraft/soar/mechvibes/` | **已取证：不可再分发（Personal use only）**。详见下方专段 |
| 音效字幕数据 | `assets/minecraft/soar/soundtitles/data.json` | 与上游 `Legacy-SoarClient` 同名文件**内容完全相同**（8587 B 与 8369 B 的差异只是 CRLF；去 CR 后 md5 双方均为 `f0408accc3cf91ee4a0e39c81b87c5b3`）。上游即存在，非本项目新增；上游未标注出处 |
| `oof.wav` | `assets/minecraft/soar/oof.wav` | 与上游同名文件**逐字节相同**（md5 `0408ec207bfef3ee62132bbf38fc4106`）。上游即存在；上游未标注出处 |
| 目标信息贴图（boom/nice/smash/ultra） | `assets/soar/targetinfo/` | 上游没有这 4 张；与参考版 7.1.2 发行 jar 内同名文件 **md5 完全一致**（boom `d9235d6e…`、nice `d589032a…`、smash `bc31177e…`、ultra `7611d1db…`），属从既有发行物带回，授权随该发行物一并继承 |
| 界面图标、背景、准星等 png（58 张） | `assets/minecraft/soar/{icons,backgrounds,mainmenu,cosmetics,flag,...}` | 逐个比对上游：**58 张与上游逐字节相同，0 张不同**，即没有一张是本项目自绘。上游未标注出处 |

### 4.1 机械键盘音效（mechvibes）：不可再分发

这批音效不是本项目新增，上游就有，功能本体是 Soar 原版自带的 Mechvibes 模组（播放键盘和鼠标声音）。取证结果如下。

1. **应用本体是 MIT。** `https://github.com/hainguyents13/mechvibes` 的 LICENSE 为 MIT License, Copyright (c) 2021 Hai Nguyen。
2. **但音色包不在 MIT 之下，每包各自授权。** `https://mechvibes.com/terms` 原文：「Each pack is provided by its author under the license shown on its page. Follow that license: for example, CC BY 4.0 requires credit to the author, and **Personal use packs may not be redistributed or used commercially**. Publishing a changed copy of someone else's pack is only allowed when its license permits it, with the credit it requires.」
3. **本项目用到的包逐一下载核对了包内 `LICENSE.txt`，结论均为 Personal use only：**

| 本地目录 | 对应音色包 | 包内 LICENSE.txt 原文要点 |
|---|---|---|
| `nk_cream/` | NK Cream（`mv-d9f16fbc9efc4664953cbeee953511d6`） | `Personal use only.` / Original author: unknown / Source: mechvibes.com/sound-packs/sound-pack-1200000000011/ |
| `hyperX_aqua/` | HyperX Aqua（`mv-799552b14b2d4f0b8c0c60fa261b6f12`） | `Personal use only.` / Original author: TheRealOXY |
| `topre_purple/` | Topre Purple（`default-keyboard-topre-purple-hybrid-pbt`） | `Personal use only.` / Original author: Mechvibes |

4. **本地文件确实出自这些包（已实测，非推断）**：`nk_cream/` 与 `hyperX_aqua/` 各 11 个 wav 的时长与该包 `config.json` 里按键时间跨度逐一精确相等（差值全为 0.0000）；`nk_cream/1.wav` 与包内拼接音频对应段的归一化包络相关系数 0.9464。
5. **其余 4 个轴体（`mx_black`、`mx_blue`、`mx_silver`、`razer_green`）与 `mouse.wav` 未定位到具体音色包**，上游与参考版都没写出处。按同一站点的条款推断，未标注的包同样受各包自身许可约束，不能默认可再分发。

**结论**：这 78 个 wav 依其原始条款**不可随源码或发行包再分发**。当前它们仍随私有仓库与分发包存在于 `assets/minecraft/soar/mechvibes/`，属于已知的授权风险，**处置方式须由维护者裁定**（删除模组与音效 / 换成可再分发的音色 / 保留但要求使用者自备）。本项目不为其授权状态作任何保证。

> **已完成的无引用资源清理。** 逐文件比对 `src/main/java` 的引用后，删除了一批源码中已无任何引用的资源：
> `shaders/{post,program}/fogblur.*`（3 个文件）、`soar/logo.png`、`soar/mainmenu/microsoft-background.png`、
> `soar/icons/hypixel/` 下 11 张（Blitz、BuildBattle、ClassicLobby、CopsAndCrims、Housing、MegaWalls、
> Pit、Prototype、Skyblock、SmashHeroes、Warlords —— `QuickPlayManager` 只注册 8 个模式）。
> 仍在用的 8 张 hypixel 图、其余图标、4 组 shader、5 个字体全部保留。

## 5. 已从本项目移除的组件

- **HitFX 命中特效**：整个功能已删除（模组类、事件监听、渲染、音效播放、设置项、语言条目，以及
  `assets/minecraft/soar/hitfx/` 下全部 wav）。其它命中反馈与战斗特效不受影响。
- **MCEF / JCEF 内置浏览器**：CEF 运行库约 200 MB，上游下载源已停止服务。已删除 `mcef` 包、
  `GuiWebBrowser`、`WebBrowserMod` 与相关下载代码。`libs/jcef.jar` 已从仓库删除（源码与编译产物均零引用）。
- **微软登录旧界面**：`MicrosoftLoginScene`、`MicrosoftLoginWindow`，改为 `MicrosoftBrowserAuth`（系统浏览器 OAuth）。
  `jfxswt.jar` 零引用，已从仓库删除；`jfxrt.jar` 仍被本地音乐播放（`MusicManager`）使用。

## 6. 源码内的 vendored 包

以下第三方代码被改包名并入 `me.eldodebug.soar`，原项目源文件内没有保留许可头，
本项目已在每个文件顶部补记版权与许可来源（不仿造原始声明，只标注真实上游与条款）：

| 包 | 原项目 | 许可 | 版权 |
|---|---|---|---|
| `me/eldodebug/soar/viaversion/` | ViaLoadingBase（含 ViaVersion 适配） | GPL-3.0 | ViaVersionMCP/ViaLoadingBase、ViaVersion |
| `me/eldodebug/soar/mp3agic/` | mp3agic | MIT | Copyright (c) 2006-2017 Michael Patricios |
| `me/eldodebug/soar/mobends/` | MoBends | MIT | Copyright (c) 2017 Iwo Plaza |

> `viaversion` 包实为 **ViaLoadingBase** 的改包名副本（`ViaLoadingBase`、`VLBTask`、`JLoggerToLog4j`、
> `VLBBaseVersionProvider` 等类名来自该项目），该项目以 GPL-3.0 授权，因此该包按 **GPL-3.0** 对待，
> 不是 MIT／LGPL。详见 [licenses/THIRD-PARTY-NOTICES.md](licenses/THIRD-PARTY-NOTICES.md)。

## 7. 不应进入公开仓库的构建产物

历史部署包内曾出现 DangoMusic 模块（GPL-3.0）的整包 class、其 `assets/dangomusic/` 资源、
`META-INF/licenses/*` 以及明文 `firebase.properties`（含 apiKey 与数据库地址）。
这些内容来自作者的本地部署环境，**不属于本项目源码，也不得随源码或发行包公开分发**。
源码树中不存在 `firebase.properties`；`一键构建.bat` 在缝合阶段会把这些残留从产物中剔除。
