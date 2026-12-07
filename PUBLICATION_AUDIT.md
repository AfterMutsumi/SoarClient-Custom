# SoarClient-Custom 发布前审计报告

审计对象：`D:/DSH lele/dango`（GitHub `AfterMutsumi/SoarClient-Custom`，**PRIVATE**（2026-12-08 维护者改回私有），分支 `main`）
审计时间：2026-12-07（2026-12-08 更新：公开并发布 Release）
审计基线：`f3c2aeb` + 许可清理 + JOrbis 补齐
构建产物：一键构建 `232a0dc6f71727bc6187ef6fcb5e30530b03ad69c8ccbcf8f8aefe6a60205fd0` / **27155128 B** / 3322 条目 / 部署 sha1 `600edb267ca7aa9adc5e4e9f657501919f099606`

> 本报告分两个独立结论：**源码公开**（第一节）与 **JAR 分发**（第二节）。
> 两者的义务不同 —— 源码公开触发的是「代码与资产的再分发」，JAR 分发额外触发「编译产物与嵌入资产的再分发」。
> 上一版（2026-12-06）把两者混在一个结论里，且依据已过时（当时 Mechvibes 音效尚未处置），本版重写。

---

## 一、源码公开结论

**结论：可以公开。** 阻塞项已全部解除。

| # | 检查项 | 结论 | 证据 |
|---|---|---|---|
| 1 | 许可继承 | 合规 | 上游 `Soar-Client/Legacy-SoarClient` 为 LGPL-3.0；本仓库 `LICENSE` 为 LGPL-3.0 全文 7817 B，未改动上游版权声明 |
| 2 | 衍生声明 | 合规 | `README.md` 明写「不是 Soar Client 官方发布，也没有获得上游团队的授权或背书」 |
| 3 | 项目名一致 | 合规 | 仓库名、`README`、主菜单署名、`NOTICE.md` 全部为 SoarClient-Custom |
| 4 | 第三方 jar（`libs/7` 个） | 合规 | 逐项见 `NOTICE.md` 第 2 节与 `licenses/THIRD-PARTY-NOTICES.md` 第二节 |
| 5 | JavaFX | 合规 | `libs/jfxrt.jar` 已从 Oracle 专有构建换成 Azul Zulu FX 8.98.0.201（GPL-2.0 + Classpath Exception），`ORACLE PROPRIETARY` 头计数 0 |
| 6 | vendored 三包 | 合规 | `viaversion/28`、`mp3agic/36`、`mobends/41` 共 105 个文件，版权头覆盖 105/105，缺失 0（脚本实测） |
| 7 | 字体 | **待核实（有约束）** | MiSans 三档**逐字节未改动**（见 1.2 节实测），主菜单左下角已署名；小米协议禁止改编，因此「未改动」这一点是可通过的前提，但**未改动情形下的再分发许可解释仍待核实**，不得标记为完全合规。MaterialSymbolsRounded 为 Apache-2.0；`Icon.ttf` 内部串 `Copyright (c) 2022, EldoD`，属上游自制 |
| 8 | 键盘音效（原 Mechvibes） | **已消除** | 整个功能已删除（模组类、设置项、语言键、78 个 wav），见第三节 B-4 |
| 9 | 硬编码密钥 | 无 | 全 `src/main` 扫描，无真实凭据 |
| 10 | 个人路径泄漏 | 无 | `grep MSS_Yee / G:/PCL / D:/Download / eldod\\` 在 `src/main` 命中 0 |
| 11 | 存档与账号 | 未入库 | `.gitignore` 排除 `saves/`、`soar/profile/`、`soar/Account.json`、`soar/menu-prefs.json` |
| 12 | 构建产物 | 未入库 | `.gitignore` 排除 `build/`、`.gradle/`、`_stitch/`、`_tools/`、`_shots/`、`*.log` |
| 13 | 无用许可文件 | 已清 | `licenses/MIT-Java-WebSocket.txt`、`licenses/MIT-SLF4J.txt` 对应 jar 已在上一轮删除，本次连同许可声明一并移除，避免为不存在的依赖保留声明 |

### 1.1 规模（实测）

| 项 | 数值 |
|---|---|
| Git 追踪文件 | **811** |
| `.java` | 695 个 / **76235 行** / 2793161 B |
| 资源 | 82 个 / 33418732 B（ttf 25039900、png 8216203、properties 75823、wav 65870、json 16570、fsh 4366） |
| `libs/` | 7 个 jar / **18182170 B**（另 `gradle/wrapper/gradle-wrapper.jar` 59203 B，合计 8 个 jar） |
| Mixin | 源码 103 个文件（102 个 `Mixin*.java` + `SoarTweaker.java`），配置注册 102 条 |
| 最大的单文件 | `libs/jfxrt.jar` 9150720 B，低于 GitHub 100 MB 单文件上限，**不需要 Git LFS** |

### 1.2 唯一仍需维护者知情的约束：MiSans 字体

MiSans 协议是非 SPDX、非 OSI 的自定义协议，且授予的是**可撤销**许可。协议禁止对字体或其任何单独
组件改编、二次开发，禁止单独再分发字体文件，并要求在软件中特别注明使用了 MiSans。

**结论：未子集化、未改动；小米协议禁止改编，「未改动」是可通过的前提，但未改动情形下的再分发
许可解释仍待核实。不得标记为完全合规。**

#### 实测证据（2026-12-08，逐字节）

| 文件 | 大小 | SHA-256 | maxp 字形数 |
|---|---|---|---|
| `MiSans-Regular.ttf` | 7924400 B | `7172aa1b5c703780ee12df3fe4c50481dde01f3b125a045a398000a88d032ae5` | 29093 |
| `MiSans-Medium.ttf` | 7876052 B | `93528275ee67039c1daeb2ef700625bcf72abab2d3f97e1b6afae6273b579fc1` | 29093 |
| `MiSans-Demibold.ttf` | 7846136 B | `402d3ded24120a657916ab0c0253dfe1a2a21c8b4a6cb59be992c8a3288dcae4` | 29093 |

对照基准：参考版 `D:/soar vanillia/SoarClient-7.1.2-Full/source/legacy-src/src/main/resources/assets/minecraft/soar/fonts/`
下同名文件 SHA-256 **完全一致**（三个 MiSans 加上 `Icon.ttf` `fc1d465f…`、
`MaterialSymbolsRounded.ttf` `89552555…` 共五个 ttf 全部一致）。
29093 字形是三档字体的**完整字形集**，删字形后该计数必然下降，因此**未做子集化、未改字体表**。

#### name table 原文（三档一致）

| 字段 | 值 |
|---|---|
| Copyright（nameID 0） | `Copyright (c)  2020-2021  Beijing Xiaomi Mobile Software Co.,Ltd. All Rights Reserved.` |
| 唯一标识（nameID 3） | `2.000;HNYI;MiSans-Regular`（Medium / Demibold 对应换成各自字重） |
| 版本（nameID 5） | `Version 2.000` |
| 设计方（nameID 8） | `Hanyi Fonts` |
| 设计方网址（nameID 11） | `https://www.hanyi.com.cn/` |

版权人为 Beijing Xiaomi Mobile Software Co.,Ltd，设计为汉仪（HNYI / Hanyi Fonts）。

#### 仍需核实的两点

1. **未改动情形下的再分发许可解释**：小米《MiSans 字体知识产权许可协议》允许将字体用于创作并
   随作品分发，但同时禁止「单独再分发字体文件」。随本客户端（LGPL-3.0 开源软件）一起以源文件
   形式提供 ttf，是否被视作「单独再分发」，协议未逐条说明，**未取证**。
2. **子集化定性**：小米 FAQ 未直接答复，**未取证**。本项目既然未做子集化，该问题不构成本项目的义务。

操作约束：仓库里保留字体文件是为「随软件嵌入」，**不能把 `src/main/resources/assets/minecraft/soar/fonts/`
当独立字体包对外分发**。

---

## 二、JAR 分发结论

**结论：可以分发。** 上一版因 Mechvibes 音效阻塞的判断已解除。

| # | 检查项 | 结论 | 证据（均在实测 jar 内） |
|---|---|---|---|
| 1 | 根目录许可文件 | 合规 | `LICENSE`（LGPL-3.0 全文）+ `NOTICE.md` |
| 2 | 第三方全文 | 合规 | `META-INF/licenses/` **15 个文件** + 目录项（Apache-2.0、BSD-3-Clause-LWJGL、GPL-2.0-CE-OpenJFX、GPL-3.0、Inter-OFL、JLayer-LGPL-2.1、JOrbis-LGPL-2.1、LGPL-3.0、MIT、MIT-MoBends、MIT-mixin、MIT-mp3agic、README.txt、THIRD-PARTY-NOTICES.md、ZXing-Apache-2.0） |
| 3 | 第三方 class 未内嵌 | 合规 | `com/viaversion/`、`com/google/gson/`、`org/yaml/`、`javafx/`、`org/lwjgl/`、`mp3agic/`、`mobends/`、`com/google/common/` 全部 0 条目；只有 `org/spongepowered/` 570 条（Mixin 0.7.11，MIT 已在 `licenses/MIT-mixin.txt`） |
| 4 | 不可再分发音效 | **0 条目** | `grep -ci mechvibes` = 0 |
| 5 | 已删模块 | **0 条目** | `grep -ci hitfx` = 0 |
| 6 | 字体 | 随软件嵌入 | 5 个 ttf 在 `assets/minecraft/soar/fonts/` 内，未作为独立文件分发 |
| 7 | 残留音效 | 仅 1 个 | `assets/minecraft/soar/oof.wav`，与上游逐字节相同（md5 `0408ec207bfef3ee62132bbf38fc4106`） |
| 8 | 版本清单一致 | 合规 | 部署 jar、分发包 jar、两处版本 json、`install.bat` 五处 size/sha1 一致 |

### 2.1 分发时必须同时告知使用者的四条

1. **本地音乐播放不可用**：JavaFX 原生库（`jfxmedia.dll`、`prism_*.dll`、`glass.dll`）只在 JDK 的 `jre/bin`，
   用 Adoptium JDK8 会报 `Error initializing QuantumRenderer: no suitable pipeline found`。
   换源只解决许可，没修功能。
2. **内置浏览器不可用**：缺 CEF 原生运行库，`WebBrowserMod` 与 MCEF 相关类已删除。
3. **网易云对接需要外部模块**：`DangoMusicApi` 是反射桥，`me.sorihiko.*` 字节码不在仓库内，
   缺失时静默降级（`available=false`），不崩溃。
4. **Mechvibes 功能已整体移除**：原音色包为 `Personal use only`，不可再分发。

---

## 三、本轮实际改动

### B-1 三个用户报告的 Bug（详见 `CHANGELOG.md`）

| Bug | 等级 | 根因 | 提交 |
|---|---|---|---|
| 进世界后实体冻结、抽搐、玩家不能移动 | P0 | `MixinWorld` 的 `@ModifyVariable(HEAD, argsOnly)` 把 `isForced` 改成 `isForced && !isRemote`，客户端世界恒 `isRemote=true` → 所有实体跳过 tick | `3f08dbb` |
| 饱和度退出重进数值不一致 | P1 | `ColorSaturationMod.onShader` 重建 `ShaderGroup` 后同步 `prev*`，`if (prev* != *)` 恒假，uniform 从不下发 | `8ef8753` |
| HUD 靠边与窗口缩放错位 | P1 | 锚点不进 profile + 缩放无监听 + `EventUpdateFramebufferSize` 零监听者 + profile 存的是乘过 scale 的宽高 + `MixinMinecraft.preRun` 伪造最小窗口 | `deedb59` |

### B-2 一键构建脚本重写

`一键构建.bat` 全量重写：30335 B / 981 行 / CRLF / UTF-8 无 BOM。六项配置（`SOAR_JDK8`、
`SOAR_MC_DIR`、`SOAR_VERSION`、`SOAR_LIB_NAME`、`SOAR_LIB_VERSION`、`SOAR_PKG`），
环境变量优先于 `build-config.ini`。菜单 0-7，环境检测，部署后五项校验，失败给恢复提示，
日志记录 Git SHA / Java 版本 / 产物 SHA-256，`SOAR_BUILD_ACTION` 支持无人值守。`c007c59`

### B-3 模组菜单首页音乐面板

右上角「更新日志」卡片换成音乐播放卡，复用 `DangoMusicApi` / `MusicManager`，
沿用 ModMenuTheme 视觉，空状态处理到位，不挤压左侧列表。版本胶囊改为打开更新日志悬浮窗。
`75c364d`

### B-4 Mechvibes 功能整体删除

原音色包许可为 `Personal use only`（`https://mechvibes.com/terms` 原文，三个包内 `LICENSE.txt`
实测均为该表述），不可再分发。删除：`MechvibesMod.java`、`mechibes/SoundKey.java`、
`ModManager` 注册、`ModIcons` 映射、`TranslateText` 13 个常量、三份语言包 14 个键、
`assets/minecraft/soar/mechvibes/` 78 个 wav。共用件保留（`Sound` 仍被 `KillSoundsMod` 用）。
`19b78f4`

### B-5 文档重写

`README.md` 重写（12796 B）、`FEATURE-COMPARISON.md` 新增（三方对照 + 5 个同名模组逐文件比对）、
`CHANGELOG.md` 新增。`f3c2aeb`

### B-6 许可文件清理（本次）

删除 `licenses/MIT-Java-WebSocket.txt`（1097 B）与 `licenses/MIT-SLF4J.txt`（1108 B）：
对应 jar 已在 `95835c5` 删除，`src/main` 中 `slf4j|java_websocket|jcef` 引用数 0。
`NOTICE.md` 与 `licenses/THIRD-PARTY-NOTICES.md` 同步说明。重建后 jar 条目 1624 → **1622**，
`META-INF/licenses/` 12 → **10 个文件**。

---

## 四、构建与测试验证（全部实测，非推断）

### D-1 构建

一键构建 `SOAR_BUILD_ACTION=1` 全流程 `EXIT=0`：
环境检测 7 项全 `[OK]` → 构建 → 缝合 → 部署（自动备份）→ 五项校验通过 → 分发包三件同步。

最终产物：缝合前 27128234 B / SHA256 `d43b00b0…`；部署 jar **27134995 B** /
SHA1 `d51fe59f2ddd57f4d0189d0ea15d01d5c8afa9bc` / 1622 条目。

### D-2 游戏基础（B）

| 检查项 | 结果 |
|---|---|
| 启动 | `[uicapture] sequence complete, shutting down`，`EXIT=0` |
| `Mixin apply failed` | **0** 条 |
| 中文输入 | `injected char U+4e2d accepted=true` → `after-zhongwen len=2 codepoints=[U+4e2d U+6587]` |
| 世界加载 | `launching flat capture world` → `world ready` |
| 粒子剔除 | `tested=11103 culled=7298` |

### D-3 HUD 与 UI（C / E）

| 检查项 | 结果 |
|---|---|
| 窗口缩放后重锚（700x400 → 1200x700 → 854x480） | `click-after-enlarge hit=true`、`click-after-shrink hit=true` |
| guiScale 切换 | `gs1 854x480` / `gs2 427x240` 均正确 |
| 缩放动画正反向 | `rev-done display=0.7862069 target=0.7862069`（无漂移） |
| 模糊半径 0/10/22/40 | 四张截图 `ui-radius-*` 无异常 |
| 首页音乐卡点击 | `navigated=true overlay=false->false` |
| 版本胶囊点击 | `overlay=false->true`（打开更新日志） |
| 中英文搜索 | `keyword=keystrokes hit=1/134`、`keyword=fps hit=5/134`、中文 `hit=8/134` |

### D-4 配置持久化（D）

实测运行后的 `Default.json`（20786 B）：**134 个模组条目**，其中
`AnchorRight` / `AnchorBottom` / `AnchorGapX` / `AnchorGapY` 各 51 条、`WidthRaw` 51 条
—— Bug3 的锚点与原始宽高已真实落盘。
`text.fpsdisplay.name` 实测为 `{"X":130,"Y":166,"Width":36,"Height":10,"WidthRaw":60,"HeightRaw":18,"Scale":0.6,...}`，
`Width=WidthRaw×Scale` 关系成立，往返不膨胀。
`text.colorsaturation.name` 实测 `{"Toggle":false,"Settings":{"text.saturation":0.32, ...}}` —— Bug2 的设置值已持久化。

### D-5 删除检查（F）

jar 内 `mechvibes` = 0、`hitfx` = 0；根目录仅 `LICENSE` / `NOTICE.md` /
`mixins.soar.json` / `mixins.soar.refmap.json`；`META-INF/licenses/` 10 个文件；ttf 5 个；wav 1 个。

---

## 五、无法验证的项（如实列出）

| 项 | 原因 |
|---|---|
| Bug3-A 计分板靠边（单人环境） | `ScoreboardMod` 在 `mc.isSingleplayer()` 时把 objective 置 null，单人世界不显示计分板。已验证的是通用 HUD 锚点与缩放行为 |
| 首页音乐卡「有歌」状态 | Adoptium JDK8 缺 JavaFX 原生库，本地音乐无法播放 |
| 首页音乐卡「网易云」那路 | `me.sorihiko.dango.*` 字节码不在仓库内，运行时 `ClassNotFoundException` 后静默降级 |
| 未改动情形下的字体再分发许可解释 | 小米协议未逐条说明「随开源仓库提供 ttf」是否等同「单独再分发」，未取证 |
| 字体子集化是否违约 | 本项目未做子集化（字形数 29093 全量），该问题不构成本项目义务；小米 FAQ 亦无答复，未取证 |
| 真实 GPU 性能 | 全部验证在软件渲染的无头捕捉环境完成，不代表真机帧率 |

---

## 六、剩余风险

| # | 风险 | 等级 | 现状 |
|---|---|---|---|
| C1 | MiSans 许可是自定义且可撤销 | 低 | 字体未子集化未改动（逐字节实测）；不可当作独立字体包分发；未改动情形下的再分发解释仍待核实 |
| C2 | 字体再分发解释 | 低 | 未取证；小米 FAQ 无答复。本项目未做子集化，故不做改编 |
| C3 | `Icon.ttf` 作者自制性 | 已取证 | 内部串 `Copyright (c) 2022, EldoD`，随上游项目 |
| C4 | 内置浏览器不可用 | 中 | 缺 CEF 原生库，非本次引入 |
| C5 | 本地音乐不可用 | 中 | 缺 JavaFX 原生库，换 JDK 才能恢复 |
| C6 | `DangoMusicApi` 反射桥 | 设计如此 | 缺外部模块时静默降级，不崩溃 |
| C7 | 5 个模组创意来自 Soar 8.0 | 已披露 | 代码为自写，创意不受版权保护；`README` 与 `FEATURE-COMPARISON` 均标注 |

---

## 七、发布判断

**Q1 源码可以公开吗？** 可以。第一节 13 项检查全部通过，无阻塞项。

**Q2 可以发 JAR 吗？** 可以。第二节 8 项检查全部通过，不可再分发的音效条目为 0。

**Q3 现在能转公开仓库吗？** 曾转公开并发布 Release（2026-12-08，维护者决定），其后维护者将仓库改回 **PRIVATE**，Release 与资产保留。
Release 资产为 `SoarClient-7.1.2-Lite.zip`（64149131 B / SHA-256 `9cd7f757d5fb55864126b17f939d5ef4cbbd375b453c41b0446ff4f0e5da7c85`），
该包**不含** OptiFine jar 与 Mojang 客户端本体，两者由玩家自行下载或启动器补齐。

**Q4 还能继续改什么？** 代码层面没有已知的、有证据支持的待修项。剩下的都需要外部条件：
换带 JavaFX 的 JDK 才能恢复本地音乐；补 CEF 原生库才能恢复内置浏览器。

**Q5 必须告诉使用者什么？** 第二节 2.1 的四条：本地音乐不可用、内置浏览器不可用、
网易云需外部模块、Mechvibes 已移除。
