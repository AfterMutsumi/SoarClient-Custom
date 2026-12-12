# 第三方组件汇总（SoarClient-Custom）

本表按**实际打包与实际引用**逐项列出，不是按依赖名称推断。
证据来源：仓库内 `libs/` jar 的实际内容、源码文件头、上游项目公开许可文件。
无法取得证据的项目一律标为「待核实」，不作断言。

许可证全文见本目录：`LGPL-3.0.txt`、`GPL-3.0.txt`、`MIT*.txt`、`Apache-2.0.txt`、`BSD-3-Clause-*.txt`。

---

## 一、本项目自身

| 项 | 内容 |
|---|---|
| 项目名 | SoarClient-Custom |
| 性质 | Soar-Client/Legacy-SoarClient 的**非官方衍生版本** |
| 许可 | GNU LGPL v3（沿用上游） |
| 上游版权 | EldoDebug 及 Soar Client 全体贡献者 |
| 本项目新增/修改部分 | 同上许可下分发；不含单独的版权主张声明 |
| 与上游关系 | 无官方授权、无背书；问题请提交到本仓库 Issue |

---

## 二、编译期依赖（`libs/` 目录，随源码提交，未修改）

| 组件 | 文件 | 许可 | 证据 |
|---|---|---|---|
| ViaVersion | `ViaVersion-4.7.0-1.20-pre2-SNAPSHOT.jar` | GPL-3.0 | jar 根 `LICENSE` 全文 |
| ViaBackwards | `ViaBackwards-4.7.0-1.20-pre1-SNAPSHOT.jar` | GPL-3.0 | 同项目体系（jar 内无独立 LICENSE） |
| ViaRewind | `ViaRewind-2.0.4-SNAPSHOT.jar` | GPL-3.0 | 同项目体系（jar 内无独立 LICENSE） |
| SnakeYAML | `snakeyaml-2.0.jar` | Apache-2.0 | jar 内 `META-INF/LICENSE.txt`；被 ViaVersion `util/Config` 经 `compatibility/Yaml1Compat` 引用 |
| LWJGL 2（定制构建） | `lwjgl-soar.jar`、`lwjgl-soar-natives.jar` | BSD-3-Clause | Copyright (c) 2002-2008 Lightweight Java Game Library Project |
| OpenJFX 8（Azul Zulu FX 构建） | `jfxrt.jar` | GPL-2.0 + Classpath Exception | `licenses/GPL-2.0-CE-OpenJFX.txt` |

**已从 `libs/` 删除且不再随仓库分发**：`jcef.jar`（BSD-3，零引用）、`jfxswt.jar`（GPL-2.0+CE，零引用）、
`Java-WebSocket-1.5.4.jar`（MIT，只被 ViaVersion 的 Velocity 平台类引用，本项目不加载该平台）、
`slf4j-api-2.0.7.jar`（MIT，仅被上述 Velocity 平台类引用；`org.slf4j` 引用计数已归零）。
对应的 `licenses/MIT-Java-WebSocket.txt`、`licenses/MIT-SLF4J.txt` 一并删除，避免为已不存在的依赖保留许可声明。
删除后编译与实机启动均通过，见 `PUBLICATION_AUDIT.md`。
**关于 jfxrt（已替换为 GPL-2.0+CE 版本）**：仓库内的 `libs/jfxrt.jar` 提取自
**Azul Zulu 8.98.0.201-ca-fx-jdk8.0.514** 的 `jre/lib/ext/jfxrt.jar`（9150720 B / sha1
`d7050c5e0720c9878566d2c2e28fe32f5d41291c`）。该构建的 `OPENJFX_LICENSE` 是
GPL-2.0 全文加 Classpath Exception 条款，已原样存入 `licenses/GPL-2.0-CE-OpenJFX.txt`。
该 jar 内 `ORACLE PROPRIETARY` 字符串计数为 0。

同源的 `jfxswt.jar`（`javafx.embed.swt`）在本项目零引用，已从 `libs/` 删除，不再随仓库分发。

替换前用的是 Oracle JDK 8 自带的 `jfxrt.jar`（18211499 B，17 处类文件头含
`ORACLE PROPRIETARY/CONFIDENTIAL`），**不可再分发**，已移除。

启动器侧的 `libraries/soar/jfxrt/8/jfxrt-8.jar`、精简分发包内的同名文件，以及
`libraries/net/soarclient/offline/jfxrt/1/jfxrt-1.jar`，一度仍是这份 Oracle 构建；
2026-12-12 已全部换成上文的 Zulu 构建（9150720 B / sha1
`d7050c5e0720c9878566d2c2e28fe32f5d41291c`），两份版本清单里该条的 size 与 sha1 同步更新。
2026-12-07 发布的 v7.1.2 Release 资产内一度也是这份 Oracle 构建；该资产已于 2026-12-12 换成含 Zulu 版的新包，
见 `PUBLICATION_AUDIT.md` 第四节 D-13。

代码中仍在使用 JavaFX：
`src/main/java/me/eldodebug/soar/management/music/MusicManager.java` 用 `javafx.scene.media.MediaPlayer`
播放本地音乐，运行时依赖 `jfxrt.jar`。

**GPL-2.0 + CE 的义务**：Classpath Exception 允许把本库与独立模块链接后以自选条款分发，
因此本项目整体仍按 LGPL-3.0 分发；但 JavaFX 本身若被修改须按 GPL-2.0 提供源码，
未修改时须随发行包提供许可文本（已通过 `META-INF/licenses/` 提供）与源码获取途径
（`https://openjfx.io` / `https://www.azul.com/downloads/`）。

**已知限制**：JavaFX 原生库（`jfxmedia.dll`、`prism_*.dll`、`glass.dll`、`decora_sse.dll` 等）
位于 JDK 的 `jre/bin`，不在上述两个 jar 内。Adoptium JDK 8 不含 JavaFX，仅把 jar 加入类路径
无法初始化 JavaFX（实测 `Error initializing QuantumRenderer: no suitable pipeline found`）。
需要本地音乐播放时须使用带 JavaFX 的 JDK（如 Zulu FX）。

---

## 三、运行期嵌入依赖

| 组件 | 版本 | 许可 | 说明 |
|---|---|---|---|
| SpongePowered Mixin | 0.7.11-SNAPSHOT | MIT | 经 `configurations.embed` 打进发行 jar；原 jar 的 LICENSE.txt 无版权行，故 `MIT-mixin.txt` 保留该项说明 |
| ForgeGradle / MixinGradle | 构建期 | — | 仅构建期，不进入发行 jar |

> 发行 jar 内嵌 mixin，其自带根目录 `LICENSE.txt` 会覆盖本项目许可声明，
> 故 `build.gradle` 已 `exclude 'LICENSE', 'LICENSE.txt', 'NOTICE', 'NOTICE.txt'`，
> 统一由 `licenses/` → `META-INF/licenses/` 提供完整许可集。

---

## 四、vendored 源码（改包名并入 `me.eldodebug.soar`）

| 包 | 原项目 | 许可 | 版权 | 是否修改 |
|---|---|---|---|---|
| `viaversion/` | ViaLoadingBase（https://github.com/ViaVersionMCP/ViaLoadingBase）+ ViaVersion 适配 | **GPL-3.0** | ViaVersionMCP / ViaVersion 贡献者 | 改包名；无逻辑改动 |
| `mp3agic/` | mp3agic（https://github.com/mpatric/mp3agic） | MIT | Copyright (c) 2006-2017 Michael Patricios | 改包名；无逻辑改动 |
| `mobends/` | MoBends（https://github.com/mobends/MoBends） | MIT | Copyright (c) 2017 Iwo Plaza | 改包名；无逻辑改动 |

**取证说明**：

- `viaversion/` 的类名（`ViaLoadingBase`、`VLBTask`、`JLoggerToLog4j`、`VLBBaseVersionProvider`、
  `VLBViaInjector` 等）来自 ViaLoadingBase 项目；该仓库 `LICENSE` 为 GNU GPL v3 全文，
  GitHub 元数据 `license.spdx_id = GPL-3.0`，仓库已归档（archived）。
  因此该包按 **GPL-3.0** 处理 —— 这是比上游 NOTICE 里旧写法更严格也更准确的口径。
- `mp3agic/` 与 `mobends/` 的原源码文件内均无许可头，本项目据各项目上游 `LICENSE` 补记，
  **不伪造原作者署名**，只标注真实上游地址与条款。

---

## 五、字体

| 文件 | 来源 | 许可 | 再分发条件 |
|---|---|---|---|
| `MiSans-Regular.ttf` / `MiSans-Medium.ttf` / `MiSans-Demibold.ttf` | 小米科技（MiSans） | 小米《MiSans 字体知识产权许可协议》（非 SPDX、非 OSI） | 允许随软件嵌入分发；**禁止单独再分发**；禁止改编字形；**须在软件内注明使用了 MiSans** |
| `MaterialSymbolsRounded.ttf` | Google LLC（Material Symbols） | Apache-2.0 | 允许再分发与闭源嵌入，署名非强制 |
| `Icon.ttf` | 上游作者 EldoD 自制 | 随上游项目（LGPL-3.0 项目资产） | 内部串 `Copyright (c) 2022, EldoD`；**不是第三方资产** |

- MiSans 字体内部串：`Copyright (c) 2020-2021 Beijing Xiaomi Mobile Software Co.,Ltd. All Rights Reserved.`
- 本项目已在主菜单左下角显示 `SoarClient-Custom v<版本> · MiSans font © Xiaomi`，
  满足协议「在软件中特别注明」的要求。
- 小米协议官方入口：https://hyperos.mi.com/font/download （协议正文内嵌于页面，无独立 URL）。
- **未取证事项**：字体子集化（subset）是否构成协议禁止的「改编」，小米 FAQ 未直接答复，标注待核实。

---

## 六、其它资源

| 资源 | 路径 | 状态 |
|---|---|---|
| 机械键盘音效 78 wav | 原 `assets/minecraft/soar/mechvibes/` | **已删除**。原音色包为 Personal use only，不可再分发，整个 Mechvibes 功能已移除（详见 `NOTICE.md` 第 4.1 节） |
| 音效字幕数据 | `assets/minecraft/soar/soundtitles/data.json` | 与上游同名文件内容完全相同（差异仅 CRLF；去 CR 后 md5 均为 `f0408accc3cf91ee4a0e39c81b87c5b3`）；上游未标注出处 |
| `oof.wav` | `assets/minecraft/soar/oof.wav` | 与上游同名文件逐字节相同（md5 `0408ec207bfef3ee62132bbf38fc4106`）；上游未标注出处 |
| 目标信息贴图 4 png | `assets/soar/targetinfo/{boom,nice,smash,ultra}.png` | 上游没有；与参考版 7.1.2 发行 jar 内同名文件 md5 完全一致，授权随该发行物继承 |
| 界面图标/背景/准星等 58 张 png | `assets/minecraft/soar/{icons,backgrounds,mainmenu,cosmetics,flag,...}` | 58 张与上游逐字节相同、0 张不同；上游未标注出处 |
| HitFX 36 wav | `assets/minecraft/soar/hitfx/` | **已删除**（功能整体移除） |
| `fogblur.{fsh,json}`、`soar/logo.png`、`mainmenu/microsoft-background.png`、11 张未注册的 hypixel 图标 | 见左 | **已删除**（源码零引用，逐一比对后清理；见 `NOTICE.md` 第 4 节） |

---

## 七、已移除组件

| 组件 | 移除原因 |
|---|---|
| HitFX 命中特效（含 36 个 wav） | 功能不再保留，按维护者要求整体删除 |
| MCEF / JCEF 内置浏览器（`mcef` 包、`GuiWebBrowser`、`WebBrowserMod`、下载模块） | CEF 运行库约 200 MB，上游下载源已停 |
| 微软登录旧界面（`MicrosoftLoginScene`、`MicrosoftLoginWindow`） | 改为系统浏览器 OAuth（`MicrosoftBrowserAuth`） |

---

## 八、二进制分发时的额外注意事项

发行 jar **必须包含** `me/sorihiko/**`（DangoMusic，GPL-3.0）、`assets/dangomusic/**` 与 `firebase.properties`：本项目源码通过反射调用 `me.sorihiko.dango.*`，缺失时 DangoMusic 静默降级为不可用。`一键构建.bat` 在缝合阶段**不做**剔除。

仍会被剔除的内容（源码零引用，或属作者本地环境残留）：

- `TokenLoginScene` / `TokenAuthentication` 早期残留 class（当前源码已不引用，登录由 `AccountScene` 原生实现）；
- `Mechvibes` 相关 class 与 78 个 wav、`HitFX` 相关 class 与 36 个 wav（功能整体移除）；
- `fogblur` 三件套、`soar/logo.png`、`mainmenu/microsoft-background.png`、11 张未注册的 hypixel 图标（源码零引用）。

**注意**：`firebase.properties` 内含明文 Firebase `apiKey` 与 Realtime Database 地址，随包分发意味着该凭据公开可读。这是 DangoMusic 联网对局（`Firebase` / `ListenParty`）的运行前提，删除会中断该功能。是否保留由维护者在分发包形态（自用 / 公开）之间权衡。

---

## 九、汇总

| 许可类型 | 涉及组件 |
|---|---|
| LGPL-3.0 | 本项目自身（衍生自 Legacy-SoarClient） |
| GPL-3.0 | ViaVersion、ViaBackwards、ViaRewind；vendored `viaversion/` 包；DangoMusic 模块 `me/sorihiko/**` + `assets/dangomusic/**` |
| MIT | mp3agic、MoBends、SpongePowered Mixin（曾用的 Java-WebSocket、SLF4J 已从 `libs/` 移除，许可声明一并删除） |
| Apache-2.0 | SnakeYAML、MaterialSymbolsRounded.ttf |
| BSD-3-Clause | LWJGL 2（曾用的 JCEF 已随内置浏览器移除） |
| SIL OFL 1.1 / Apache-2.0 / LGPL-2.1 | DangoMusic 内嵌：Inter 字体子集、ZXing core、JLayer、JOrbis、Kotlin 标准库 |
| 小米自定义协议 | MiSans 三个 ttf |
| 已删除（原为 Personal use only） | mechvibes 78 个键盘/鼠标音效 wav，功能整体移除 |
| 出处未标注（上游既有资产） | soundtitles/data.json、oof.wav、targetinfo 4 png、界面 png 58 张 |
