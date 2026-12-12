# SoarClient-Custom 发布前审计报告

审计对象：`D:/DSH lele/dango`（GitHub `AfterMutsumi/SoarClient-Custom`，**PUBLIC**（2026-12-12 重写 git 历史并替换 JavaFX 后公开；此前 2026-12-08 曾公开又改回私有），分支 `main`）
审计时间：2026-12-07（2026-12-08 更新：公开并发布 Release）
审计基线：`93130fd` + 许可清理 + JOrbis 补齐；构建工具在 `942c2cf` 与 `30b41c9` 两次重写
构建产物（2026-12-08 最后一次构建 `468993f35794419a7d4179e3c9bbe722d40a9b686efecd81c48b9994fd97683e` / **27155448 B** / 缝合后 3322 条目 / 部署 sha1 `919b18818968f4ecab65bdf6f3d9e35f1dc7cf82`）
已发布 Release 资产（**2026-12-12 已替换为新包**）：`SoarClient-7.1.2-Lite.zip` 67052131 B / SHA-256 `aba71510832eca07d0ac45efa8b3df3fa555e37bb82adc4e69ee303768a9d386`，内含 jar sha1 `e3fddca687fd286568f35f2a6c56c8e9a25e0b64` / 30307292 B（替换过程与复验见 D-13；替换前状态见 D-12）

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
| 5 | JavaFX | 合规 | `libs/jfxrt.jar` 已从 Oracle 专有构建换成 Azul Zulu FX 8.98.0.201（GPL-2.0 + Classpath Exception），`ORACLE PROPRIETARY` 头计数 0。启动器侧与精简分发包内的同名 jar（含 `net/soarclient/offline` 副本）已于 2026-12-12 一并换成同一份 Zulu 构建，两份版本清单的 size/sha1 同步；v7.1.2 Release 资产内一度也是 Oracle 版，**2026-12-12 晚已随资产替换消除**（D-11 记替换前状态，D-13 记替换结果） |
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
| 进世界后实体冻结、抽搐、玩家不能移动 | P0 | `MixinWorld` 的 `@ModifyVariable(HEAD, argsOnly)` 把 `isForced` 改成 `isForced && !isRemote`，客户端世界恒 `isRemote=true` → 所有实体跳过 tick | `d63a4b9` |
| 饱和度退出重进数值不一致 | P1 | `ColorSaturationMod.onShader` 重建 `ShaderGroup` 后同步 `prev*`，`if (prev* != *)` 恒假，uniform 从不下发 | `d05bab0` |
| HUD 靠边与窗口缩放错位 | P1 | 锚点不进 profile + 缩放无监听 + `EventUpdateFramebufferSize` 零监听者 + profile 存的是乘过 scale 的宽高 + `MixinMinecraft.preRun` 伪造最小窗口 | `48d6302` |

### B-2 一键构建脚本重写

`一键构建.bat` 全量重写：实测 `git show 942c2cf:一键构建.bat` 为 **35831 B / 1009 行**
（CRLF / UTF-8 无 BOM）。六项配置（`SOAR_JDK8`、`SOAR_MC_DIR`、`SOAR_VERSION`、
`SOAR_LIB_NAME`、`SOAR_LIB_VERSION`、`SOAR_PKG`），环境变量优先于 `build-config.ini`。
菜单 0-7，环境检测，部署后五项校验，失败给恢复提示，日志记录 Git SHA / Java 版本 /
产物 SHA-256，`SOAR_BUILD_ACTION` 支持无人值守。`942c2cf`

> 早期文档把这一版写成 30335 B / 981 行，与仓库实际内容不符，已按 `git show` 实测值更正。

### B-3 模组菜单首页音乐面板

右上角「更新日志」卡片换成音乐播放卡，复用 `DangoMusicApi` / `MusicManager`，
沿用 ModMenuTheme 视觉，空状态处理到位，不挤压左侧列表。版本胶囊改为打开更新日志悬浮窗。
`182ad69`

### B-4 Mechvibes 功能整体删除

原音色包许可为 `Personal use only`（`https://mechvibes.com/terms` 原文，三个包内 `LICENSE.txt`
实测均为该表述），不可再分发。删除：`MechvibesMod.java`、`mechibes/SoundKey.java`、
`ModManager` 注册、`ModIcons` 映射、`TranslateText` 13 个常量、三份语言包 14 个键、
`assets/minecraft/soar/mechvibes/` 78 个 wav。共用件保留（`Sound` 仍被 `KillSoundsMod` 用）。
`1dc90ad`

### B-5 文档重写

`README.md` 重写（12796 B）、`FEATURE-COMPARISON.md` 新增（三方对照 + 5 个同名模组逐文件比对）、
`CHANGELOG.md` 新增。`93130fd`

### B-6 许可文件清理（本次）

删除 `licenses/MIT-Java-WebSocket.txt`（1097 B）与 `licenses/MIT-SLF4J.txt`（1108 B）：
对应 jar 已在 `5f62164` 删除，`src/main` 中 `slf4j|java_websocket|jcef` 引用数 0。
`NOTICE.md` 与 `licenses/THIRD-PARTY-NOTICES.md` 同步说明。重建后 jar 条目 1624 → **1622**，
`META-INF/licenses/` 12 → **10 个文件**。

### B-7 构建工具再重写：校验、回滚、helper（本次）

`942c2cf` 那版 `一键构建.bat` 有三个实测缺陷，本次全部修掉并把工具升级为 **1446 行 / 54047 B**
（GBK(CP936) 无 BOM，SHA-256 `95cc3afb325f77004163865a39334c4e457e265829891447288f3db4d8052c6e`）：

| # | 缺陷 | 复现 | 修法 |
|---|---|---|---|
| 1 | `derive_paths` 用括号块 `set`，`%GAMEDIR%` 在 parse 阶段就被展开为空 | `VJSON` 变成 `\1.8.9-SoarClient.json`，环境检测报「版本清单缺失」 | 改成 `if not defined X goto :dp_label` + 逐行 `set`，不再用括号块（本版 `setlocal DisableDelayedExpansion`，文件内 `!var!` 出现 0 次） |
| 2 | helper 调用参数未加引号 | 路径含空格（`D:/DSH lele/…`）时 PowerShell 直接失败，缝合那步 SHA1 输出 `unknown`、部署报「备份文件校验不符」 | 四处改 `-Path "%~1"` / `-JarPath "%~2"` |
| 3 | 只读目标文件导致部署失败、且回滚也失败 | 目标 `attrib +R` 后 `copy /y` 报 `Access is denied.`，回滚同样报错 → `ROLLBACK=FAILED` | `:deploy_copy` 改三段：先 copy → 失败则 `attrib -R` 重试一次 → 仍失败才判失败；`:rollback` 恢复前也 `attrib -R` |

同时新增：部署前备份并 SHA-256 比对（备份坏则不动原文件）、四路回滚（有备份 / 原本无 jar /
无备份 / 删不掉）、分发包同步改为无条件复制并逐项校验（原先 `if not exist goto` 会在
分发包缺 jar 时静默跳过）。新增 `tools/soar-helper.ps1`（380 行 / 17684 B，SHA-256
`a0a5da7a2ed928a357ce0110eb1fb74db115ed9286d836162ce0c97f16272c87`，无硬编码机器路径，
**首次进版本库，缺它新克隆会 `goto no_helper` 直接失败**）。

另修三个菜单 bug：菜单 7 列日志的 PowerShell 管道被批处理解析坏（改 `dir /b /o-d`）、
菜单 7 中文乱码（初版改 `-Encoding UTF8`，见 B-8 第三次修正）、
空输入（EOF）导致无限回菜单（加 `EMPTYREAD` 三次上限）。

### B-8 批处理编码改为 GBK，看日志改为自动识别（本次）

`一键构建.bat` 与分发包的 `install.bat` 原先都是 **UTF-8 无 BOM**。中文 Windows 的 cmd 控制台
代码页是 CP936，批处理的 `echo`/提示文字按字节直出，UTF-8 字节被 CP936 解读后整段变成乱码；
更严重的是命令行参数里的中文路径也随之失效。专项测试里 UTF-8 版运行 `install.bat` 打印
「锟斤拷装锟斤拷」这类乱码，参数入口把 `D:/...` 路径解析坏并报「文件夹不存在」——
**这属于真实缺陷，不是显示问题**。

| # | 文件 | 改前 | 改后 |
|---|---|---|---|
| 1 | `一键构建.bat` | UTF-8 无 BOM / 1445 行 / 57203 B / SHA-256 `572f76b5…` | **GBK(CP936) 无 BOM** / 1446 行 / 54047 B / SHA-256 `95cc3afb…` |
| 2 | `install.bat`（分发包） | UTF-8 无 BOM / 325 行 / 11180 B / SHA-256 `574f93f5…` | **GBK(CP936) 无 BOM** / 324 行 / 10670 B（脚本正文固定；内嵌 40 位 SHA-1 常量由每次构建自动同步，故整体 SHA-256 随构建而变，最近一次为 `f90d8bf1…`） |
| 3 | `tools/soar-helper.ps1` | UTF-8 无 BOM / 316 行 / 13752 B | UTF-8 无 BOM / 380 行 / 17684 B（新增 `tail` 动作） |

转换校验：两份 bat 的 GBK 解码结果与转换前 UTF-8 原文**逐字符相同**，U+FFFD 计数 0，
CRLF 行数不变（1446 / 324），无 BOM，无 LF-only 行。

**看日志必须跟着改**：构建日志在换编码前是 UTF-8、换编码后是 GBK，`Get-Content -Encoding Default`
按 ANSI 读，两边必然错一边（B-7 里改的 `-Encoding UTF8` 只对旧日志对）。新增 helper `tail` 动作：
按 BOM → 严格 UTF-8 → CP936 的顺序解码，再按 `[Console]::OutputEncoding.CodePage` 重新编码后
写 stdout，因此 cp936 与 cp65001 两种控制台都能正常显示。`一键构建.bat` 里看日志（菜单 7）与
构建失败打印日志末尾两处都改成调用它，不再用 `Get-Content`。

实机验证（本机真实环境，非沙箱）：

| 项 | 结果 |
|---|---|
| 菜单 5 环境检查 | 7 项全 `[OK]`，中文与路径全部可读 |
| 菜单 7 看日志 | 旧 UTF-8 日志 `build-20261208-072423.log` 完整可读，无乱码 |
| 菜单 2 仅构建 → 菜单 7 | 新 GBK 日志 `build-20261208-221642.log` 完整可读；实测该文件不是合法 UTF-8、按 GBK 解码得「开始时间」，证明新日志确为 GBK |
| 菜单 1 完整流程 | `FULL_EXIT=0`，部署 `eb312b1a…` / 30307292 B / 3322 条目，清单与分发包全部同步 |
| 控制台代码页 | cp936 与 cp65001 两种情况分别验证，均正常 |

`install.bat` 五个入口在 GBK 版上的实跑结果见 D-7。



`install.bat` 同步重写为 **325 行 / 11180 B**（SHA-256 `574f93f5774f83c4d75c16e2e9393aea4dd402d9e5762ff639982e6ae2eddb9b`）：
自动探测 `.minecraft`（APPDATA → USERPROFILE → PCL `Setup.ini` 的 `LaunchFolderSelect` →
各盘常见目录）、任何含 `install.bat` 的目录判为安装包并跳过、`certutil` 取 SHA1 与 40 位常量比对。
修一个实测缺陷：正斜杠路径会绕过「装到安装包自身」判断，最后 `xcopy` 报
`Cannot perform a cyclic copy`；改为 `set "MC=%MC:/=\%"` 后重判。

验证方式为 **沙箱真跑**（假 `.minecraft`、假分发包、路径故意含 `!` 与空格）加上一次真实全流程，
见 D-1。`30b41c9`

---

## 四、构建与测试验证（全部实测，非推断）

### D-0 测试总表

状态口径：**实跑通过** = 有日志/文件哈希/截图证据；**实跑失败** = 真跑且报错（均已修）；
**仅静态检查** = 只读代码或结构，未运行；**未执行** = 完全没做。

| # | 测试 | 状态 | 证据位置 |
|---|---|---|---|
| 1 | 环境检测（JDK8 / gradlew / libs / .minecraft / 版本清单 / 写权限 / 部署目录） | 实跑通过 | 菜单 5，7 项全 `[OK]` |
| 2 | 完整构建 → 缝合 → 部署 → 清单同步 → 分发包同步 | 实跑通过 | D-1 三次 `EXIT=0` |
| 3 | 部署后五项校验（大小 / 条目数 / mixins.soar.json / LICENSE / sha1） | 实跑通过 | D-1 |
| 4 | 五处哈希一致（部署 jar / 分发包 jar / install.bat 常量 / 两侧清单） | 实跑通过 | D-1 |
| 5 | 只读目标文件部署（`attrib +R`） | 实跑失败 → 已修复 → 复测通过 | 日志一行 `Access is denied.` 后 `[OK] 已部署` |
| 6 | 回滚四场景（有备份 / 原本无 jar / 备份丢失 / 备份被篡改） | 实跑通过 | 沙箱 S1-S4 |
| 7 | 部署失败回滚（只读且不可解除时） | 实跑通过（正确报 `ROLLBACK=FAILED` 并给手工提示） | 沙箱 |
| 8 | 分发包缺 jar 时同步 | 实跑失败 → 已修复 → 复测通过 | 沙箱原为静默跳过，现正确复制并校验 |
| 9 | 菜单 0 / 4 / 9 / 空输入 / 首次生成配置 | 实跑通过 | D-6 |
| 10 | 菜单 2（无产物）/ 菜单 3（无产物）失败分支 | 实跑通过（退出码非 0，提示正确） | 沙箱 |
| 11 | 菜单 7 列日志与显示中文 | 实跑失败 → 已修复 → 复测通过 | 现能列出 `build-*.log` 且中文正常 |
| 12 | `install.bat` 五场景（正斜杠 / 环境变量 / 安装包自身 / 不存在 / 尾斜杠） | 实跑通过 | D-7 |
| 13 | 游戏启动、`Mixin apply failed=0`、中文输入 len=2、世界加载 | 实跑通过 | D-2 |
| 14 | HUD 窗口缩放重锚、guiScale、缩放动画、模糊半径 | 实跑通过 | D-3 |
| 15 | 配置持久化（134 模组条目 / 锚点 51 条 / `Width=WidthRaw×Scale`） | 实跑通过 | D-4 |
| 16 | 删除检查（`mechvibes`/`hitfx` 均为 0） | 实跑通过 | D-5 |
| 17 | 已发布资产 jar 与当前 jar 逐条目比对 | 实跑通过 | D-1 末段 |
| 18 | `install.bat` OptiFine 检测八场景（已装三来源 / 未装跳过 / 空 `.minecraft` / 传包自身 / 清单含条目 / 连按重检到上限） | 实跑通过 | D-10 |
| 19 | OptiFine 检测后真实构建菜单 3 复跑 + `installer-sync` 常量同步 | 实跑通过 | D-10 末段 |
| 20 | 换成 Zulu 版 `jfxrt-8.jar` 后启动游戏（启动器侧副本） | 实跑通过 | D-11 替换后实机：`sequence complete`、`OptiFine` 143 次、`ClassNotFoundException` 0 次、EXIT=0 |
| 21 | 已发布 Release 资产解包后与当前分发包逐文件比对（替换前） | 实跑通过 | D-12：52 vs 52 文件、仅 6 个不同、`mechvibes`/`optifine` 均 0 处 |
| 22 | Release 资产替换为新包（删旧 + 传新 + 改正文） | 实跑通过 | D-13：远端 67052131 B / `sha256:aba71510…`、正文校验段已同步；新包沙箱 install.bat EXIT=0、OptiFine 文件 0 个 |
| 23 | `install.bat` 自动接入本地 OptiFine 三场景（已打补丁 jar / 安装器原文件 / 没装）+ 幂等重跑 | 实跑通过 | D-14：48 / 47 / 47 条，重跑不重复插条目，三者 EXIT=0 |
| 24 | OptiFine 与 SoarClient 真实共存（隔离 gameDir 启动） | 实跑通过 | D-14：窗口标题 `Soar Client Custom for Minecraft 1.8.9`，日志 142 行 `[OptiFine]`、`OptiFine_1.8.9_HD_U_M5` |
| 25 | Release 资产第二次替换（含自动接入的安装器，剔除构建遗留 `.bak` 后重打） | 实跑通过 | D-15：远端 67060750 B / `sha256:6dead2f1…` / 183 条目，`.bak` 与 `optifine` 命中均 0；解包重装实测清单 48 条、OptiFine 条目 2366273 / `697ccf61…` |


### D-1 构建

一键构建 `SOAR_BUILD_ACTION=1` 全流程 `EXIT=0`（已完成三次，最后一次在构建工具重写之后）：
环境检测 7 项全 `[OK]` → 构建 → 缝合 → 部署（自动备份）→ 五项校验通过 → 分发包三件同步。

| # | 时间 | 构建产物 | 缝合后 jar | 日志 |
|---|---|---|---|---|
| 1 | 阶段 7（`942c2cf` 版脚本） | 27128234 B / SHA256 `d43b00b0…` | 27134995 B / SHA1 `d51fe59f2ddd57f4d0189d0ea15d01d5c8afa9bc` / 1622 条目 | — |
| 2 | 2026-12-08 07:12（首跑新脚本） | — | 30307292 B / SHA1 `ad1355a4a0acafe01c5c79653e8e570576bfdcc9` / 3322 条目 | `logs/build-20261208-071243.log` |
| 3 | 2026-12-08 07:24（修完菜单 bug 后） | 27155448 B / SHA256 `468993f35794419a7d4179e3c9bbe722d40a9b686efecd81c48b9994fd97683e` | 30307292 B / SHA1 `919b18818968f4ecab65bdf6f3d9e35f1dc7cf82` / 3322 条目 | `logs/build-20261208-072423.log` |

**第 1 行与第 3 行的 jar 条目数差 1700，原因是 `5151c11` 把 DangoMusic 模块重新打回包内**，不是构建不稳定。
逐条目实测：缝合后多出的 1699 条中，`me/sorihiko/` 1670 条、`assets/dangomusic/` 24 条、
`firebase.properties` 1 条、`me/eldodebug/` 4 条；同时构建产物里另有 3 个纯目录条目
（`mechibes/`、`mcef/`、`download/file/`）不在缝合结果里。

第 3 次构建后的五处哈希实测一致（`ALL CONSISTENT=true`）：部署 jar = 分发包 jar = `919b1881…`、
`install.bat` 内唯一 40 位常量 = `919b1881…`、部署侧与分发包侧版本清单的 size/sha1 同为 `30307292`/`919b1881…`。

相邻两次构建的 jar 逐条目比对（自写中央目录解析）：3322 vs 3322 条目，缺失 0，CRC/大小差异 0
—— 重新构建只改 zip 元数据，文件内容不变。

**已发布资产 jar 与当前部署 jar 的逐条目比对**（同样方法）：3322 vs 3322，条目名集合完全一致，
CRC 有差异的仅 3 个许可/说明文件（`META-INF/licenses/THIRD-PARTY-NOTICES.md`、
`META-INF/NOTICE.md`、`NOTICE.md`），**其余 3319 个条目逐字节相同**
—— 即 D-2 至 D-5 的游戏实测所对应的代码，与当前部署包、与已发布资产是同一份代码。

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

### D-6 构建菜单回归（沙箱）

沙箱目录 `_btest/clean`，假 `gradlew` 不产 jar：菜单 0 打印「再见 / bye.」`EXIT=0`；
菜单 9 「[warn] 没有这个编号」；菜单 4 确认 y 时 `build` / `_stitch` / `.gradle` 三目录全删、
确认 n 或空时「已取消, 什么都没删」；菜单 2 报「[X] 构建没有产出」+「构建失败」+「什么都没部署」，
退出码非 0；菜单 3 报「[X] 没有构建产物」+「先跑菜单 2」；删掉 `build-config.ini` 首次运行正确重建
（该沙箱 `%APPDATA%\.minecraft` 不存在，故 `SOAR_MC_DIR` 为空，属预期）。

另一沙箱 `_btest/My!Proj/run`（路径故意含 `!` 与空格）验证：菜单 3 全流程在含 `!` 的路径下跑通，
无字符被吞、无变量展开错误。

### D-7 安装脚本（沙箱 `_btest/inst`）

| 场景 | 结果 |
|---|---|
| S1 以路径参数传正斜杠目录 | 装成功（假 jar → SHA1 校验 warn，属预期） |
| S2 用 `MINECRAFT_DIR` 环境变量 | 装成功（须用 wrapper `.bat` 设变量，`cmd /c "set X= && bat"` 不生效） |
| S3 拖入安装包自身目录 | 正确拒绝：「[X] 目标就是安装包自己, 已停止」 |
| S4 不存在的路径 | 正确报 `BADMC` |
| S5 路径带尾斜杠 | 装成功 |

### D-8 安装脚本 GBK 版五入口（沙箱 `_encprobe/pk2`，本次）

夹具：假安装包用真版本清单与真 jar（30307292 B / sha1 `919b1881…`，与 `install.bat` 内常量一致，
校验分支静默通过）；四个目标目录分别为 `测试 目录 cn`、`b 空格`、`c!bang`、`d(paren)`，
每个预置 `versions/1.8.9-Other/keep.txt` 用于验证不覆盖其他版本。wrapper 先用 UTF-8 写再转 GBK
并 `chcp 936`。

| 入口 | 结果 |
|---|---|
| 命令行参数（`测试 目录 cn`） | `EXIT=0`，中文全部可读（「安装包」「使用你拖进来的路径」「安装到」「安装完成」） |
| `MINECRAFT_DIR` 环境变量（`b 空格`） | `EXIT=0`，同上 |
| 路径含 `!`（`c!bang`） | `EXIT=0` |
| 路径含括号（`d(paren)`） | `EXIT=0` |
| 自动探测（无参数，APPDATA 指向不存在目录） | 正确报「没找到 .minecraft」并以 `EXIT=1` 退出，未把安装包自身当游戏目录 |

四个目标目录均出现 `versions/1.8.9-SoarClient` 与 `libraries/soar/soarclient/7.1.2/soarclient-7.1.2.jar`；
预置的 `versions/1.8.9-Other/keep.txt` 全部保留（未覆盖、未循环复制）。

#### D-8-b 粘贴形态（沙箱 `_encprobe/pk2/e 粘贴 cn`，本次补测）

方法：`CreateProcess` 建新控制台跑 `install.bat`，`AttachConsole(pid)` 后向 `CONIN$` 用
`WriteConsoleInputW` **一次性整串投递** KEY_EVENT 记录（`UnicodeChar` 逐字符、`wRepeatCount=1`），
等价于 conhost 收到粘贴时写入输入缓冲的那一串，而非逐个按键；屏幕用
`GetConsoleScreenBufferInfo` + `ReadConsoleOutputCharacterW` 回读。目标目录名含中文与空格。

| 粘贴内容形态 | 字符数 | 结果 |
|---|---|---|
| 纯路径 `D:\...\pk2\e 粘贴 cn` | 46 | `EXIT=0`，屏幕回显路径正确，落盘齐全 |
| 带引号 `"D:\...\e 粘贴 cn"` | 48 | `EXIT=0` |
| 路径 + 尾反斜杠 `...\e 粘贴 cn\` | 47 | `EXIT=0` |
| 路径 + 尾 CRLF | 48 | `EXIT=0`，跳过 `set /p` 的二次确认 |
| 引号 + 尾 CRLF（资源管理器「复制为路径」格式） | 50 | `EXIT=0`，「[1/4]…[4/4]」四步全过 |

五例均落盘 `versions/1.8.9-SoarClient/1.8.9-SoarClient.json`（56645 B）与
`libraries/soar/soarclient/7.1.2/soarclient-7.1.2.jar`（30307292 B），预置的
`versions/1.8.9-Other/keep.txt`（4 B）全部保留。剪贴板侧同时核对：写入值与期望串逐字符相等，
GBK 往返编码相等，「粘贴」两字在 CP936 下确为 `D5 B3 CC F9`（不是替换符）。

**仍未实测**：真实剪贴板 `Ctrl+V` 的触发链路。本会话拿不到前台窗口权限 ——
`SetForegroundWindow` 恒返回 `False`，`GetForegroundWindow` 始终是另一个窗口，
`SendInput` 四键全发成功（`SENT=4/4`、`GetLastError=0`）但按键落在前台窗口、不在控制台，
屏幕无变化；`PostMessage(WM_PASTE)` 与 `PostMessage(WM_KEYDOWN Ctrl+V)` 同样返回 `True` 而无效，
`GetSystemMenu` 返回 0（无系统菜单可点）。因此「整串进入输入缓冲后的处理」已实测，
「按键/菜单真把剪贴板送进控制台」这一步由操作系统负责、本地无法复现，按纪律不写成已通过。

### D-9 OptiFine 条目丢失与恢复（本机部署，本次）

**现象**：PCL 真实启动（`versions/1.8.9-SoarClient/logs/latest.log`，2026-12-08 23:53）报
`Error loading class: net/optifine/LightMap (java.lang.ClassNotFoundException: The specified class 'net.optifine.LightMap' was not found)`，
游戏内没有高清修复。

**根因**：部署清单 `versions/1.8.9-SoarClient/1.8.9-SoarClient.json` 的 `libraries` 里没有 `soar:optifine:1.8.9` 条目，
启动器因此不把 `optifine-1.8.9.jar` 加进 classpath。jar 本身完好（2366273 B / sha1 `697ccf61…`）。
来源是制作 Lite 精简包时跑的 `_tools/lite_strip_optifine.js`（非版本库文件）：它同时删了 `_rel` 与部署侧的条目，
而 `_rel` 就是 `build-config.ini` 的 `SOAR_PKG`，构建脚本的 `:do_ensure_version` 只在清单缺失时才从分发包复制，
所以在 2026-12-08 00:14 之前部署侧就已丢失（`.bak-20261208-071354` 已是 47 条）。

**以前的实机日志为什么看不出问题**：`_tools/uicapture_launch.bat` 是手写死 classpath 的测试台，第 4 行硬编码了
`optifine-1.8.9.jar`（第 34 位）以及 `jfxswt`/`jcef`/`java-websocket`/`slf4j-api` 四个清单里没有的 jar，掩盖了清单缺陷。
对照实证：`launch_noof.log`（抠掉 OF 的版本）`OptiFine=4 / CNF=1`；`launch_lic.log`（含 OF）`OptiFine=113 / CNF=0`。

**修复**：向部署清单 `libraries` 插回 `soar:optifine:1.8.9`（位置在 `soar:soarclient:7.1.2` 之后，与全量包相对顺序一致），
47 → 48 条，56645 → 57268 B，只增这一条，其余 47 条与全部 15 个顶层字段逐字不变。
公开分发包 `_rel/SoarClient-7.1.2-Lite` **继续不含** OptiFine（jar 与清单条目都没有），符合 `README.md:28-29` 的许可说明。

**验证**：用改好的清单重建 classpath（`_tools/_ofverify_launch.bat`），实机跑完自动序列，输出 84491 B：

| 判据 | 改前（PCL 启动 23:53） | 改后（本次验证 00:24） |
|---|---|---|
| `[OptiFine] OptiFine_1.8.9_HD_U_M6_pre2` | 无 | 有（`Build: 20211101-204933`） |
| `[OptiFine] OpenGL: AMD Radeon RX 6750 XT, version 4.6.0` | 无 | 有 |
| `ClassNotFoundException: … 'net.optifine.LightMap'` | 1 次 | 0 次 |
| `OptiFine` 出现次数 | 4（均为报错行） | 143 |
| `sequence complete` | 无（非测试台启动） | 有 |

注：`Classloader restrictions [PACKAGE_CLASSLOADER_EXCLUSION] … optifine.MixinLightMap` 这一行在有 OF 时同样出现（`launch_lic.log` 也有），
不作为失败判据；只以 OF 版本行与 `ClassNotFoundException` 为准。

**复验（同日 00:42 与 00:43，部署 jar 换成 `de3d58dc…` 之后）**：测试台 `uicapture_launch.bat`（`OptiFine` 143 / `ClassNotFoundException` 0 / `sequence complete` 为真）
与按新清单重建 classpath 的 `_ofverify_launch.bat`（同样 143 / 0 / 真，并打出 `OpenGL: AMD Radeon RX 6750 XT, version 4.6.0 Compatibility Profile Context 26.11.2.261112`）双双通过。

**防回归**：`一键构建.bat` 新增 `:optifine_hint`，在完整构建与仅部署两条流程的校验之后各调一次，
清单缺 OF 时打印提示并写日志，**绝不自动添加**（公开包按许可不含）。已实测三态：真部署清单→`[OK] 含 OptiFine`；
`_rel` 清单→`[warn] 没有 OptiFine`；清单不存在→静默跳过。

### D-10 安装器 OptiFine 检测与引导（沙箱 e2e 八场景 + 真实构建复跑，本次）

**动机**：D-9 说明公开包按许可不含 OptiFine，但使用者并不知道自己缺这一层。此前 `install.bat` 全程不提 OptiFine，
装完进游戏才发现没高清修复。本次在安装器里补检测与引导，**不改变「不含、不代下、不代装」这条红线**。

**检测口径（顺序，命中第一条即停）**：

| # | 位置 | 说明 |
|---|---|---|
| 1 | `<目标>/libraries/optifine/OptiFine/*.jar` | 官方 Installer 的默认落点 |
| 2 | `<目标>/libraries/soar/optifine/*.jar` | 本项目分发包/本机部署使用的坐标 |
| 3 | `<目标>/versions/*OptiFine*` | 独立 OptiFine 版本目录（如 `1.8.9-Forge_11.15.1.1902-OptiFine_M5`） |
| 4 | `<目标>/versions/1.8.9-SoarClient/1.8.9-SoarClient.json` 含 `optifine` | 清单里已挂上的库条目 |

1.8.9 环境判定用 `for /d %%d in ("<目标>\versions\*1.8.9*")`，另分「有 versions 但无 1.8.9」与「没有 versions、不像 .minecraft」两种提示，
两种都继续往下查（安装器本身允许装进空的 `.minecraft`）。

**未安装时的输出**：官网地址 `https://optifine.net/downloads` + 三步做法（下 1.8.9 HD U、双击 jar 点 Install 并选同一个 `.minecraft`、
回来输入 `1` 重检），并明确写出「本安装包不含 OptiFine，本项目的服务器与 GitHub Release 也不提供其文件」。
输入 `1` 当场重查（上限 3 次，超出后打印「已重新检测 3 次仍未找到」），直接回车则跳过并继续装客户端本体。

**文件**：`_rel/SoarClient-7.1.2-Lite/install.bat` 10670 → **14445 B / 325 → 417 行**，GBK 无 BOM / CRLF 416 / bare LF 0 / U+FFFD 0，
`call :OFCHECK` 2 处（主流程与「装到安装包自己」重问后各一处）。

**沙箱 e2e 结果（`_tools/_oftest/e2e`，安装包为真分发包副本，jar 与内嵌常量一致）**：

| 场景 | 目标状态 | 结果 | 退出码 |
|---|---|---|---|
| A | 有 1.8.9、无 OF，回车跳过 | 打引导与地址 → `[1/4]`…`[4/4]` → 安装完成；落盘 8 个 `libraries/soar` 库且无 optifine | 0 |
| B | `libraries/soar/optifine/1.8.9/optifine-1.8.9.jar` 存在 | `[OK] 已检测到 OptiFine : libraries\soar\optifine\optifine-1.8.9.jar` → 直接安装完成 | 0 |
| C | `versions/1.8.9-ForgeOptiFine_M5` | 检出 `versions\1.8.9-ForgeOptiFine_M5` → 安装完成 | 0 |
| D | 停在提示处现场写入 OF jar，再输入 `1` | 重检命中 → `[OK] 已检测到 OptiFine` → 继续安装完成 | 0 |
| E | 空 `.minecraft`（无 versions） | `[i] 这个目录里还没有 1.8.9 版本` → 引导 → 跳过 → 装完并生出 `versions/1.8.9-SoarClient` | 0 |
| F | 传入安装包自身路径，重问后给合法路径 | `:SAMEDIR` 拒绝 → 重问 → 装完（见下方修复） | 0 |
| H | 清单含 `soar:optifine:1.8.9` | `[OK] 已检测到 OptiFine : versions\1.8.9-SoarClient 版本清单` | 0 |
| I | 连续按 5 次 `1` | 重检 3 次 → `已重新检测 3 次仍未找到` → 跳过 → 安装完成 | 0 |

**顺带修掉一个旧版就有的缺陷**：`:SAMEDIR` 处原写 `if /i "%MC:\"=="%SRC%\"`，反斜杠落在变量闭合的里侧，
cmd 报 `此时不应有 goto。`（stderr）且退出码 255，「拖进安装包自己 → 重问路径」这条路永远走不下去。
改成 `if /i "%MC%\"=="%SRC%\"`，最小复现四例（目标带/不带尾反斜杠）全部 `EXIT=0`，F 场景自此通过。
全库扫 `/%[A-Za-z_0-9]+:\"/` 仅此一处。

**真实构建复跑**：`一键构建.bat` 菜单 3（仅部署）`EXIT=0`，日志 `logs/build-20261209-220803.log`。
`installer-sync` 只按字节替换 40 位常量，内嵌常量同步为 `e3fddca6…`，文件仍 14445 B、CRLF 416、`:OFCHECK` 段逐字未动；
分发包 README 也一并更新（见下）。

**分发包文档**：`README.txt` 4330 → 4803 B、`README.en.txt` 5206 → 5779 B，各补一节 OptiFine 说明（同样写明不代下不代装）。

**没有做的事**：不提供 OptiFine 文件（分发包 `libraries/soar` 下无 optifine，清单 47 条不含该条目），
安装器也不联网、不调用任何下载逻辑。

---
### D-11 历史重写与 JavaFX 全链替换（2026-12-12）

**目的**：把仓库从 PRIVATE 转 PUBLIC 前，清除历史里两份不可再分发的内容。

**历史重写（已完成）**

| 项 | 结果 |
|---|---|
| 方法 | 自写 Node 脚本按路径前缀只重写受影响子树（`git mktree` + `git hash-object -t commit`），保留 author/committer/date/message |
| 提交数 | 35 → 35（无 merge，全部重写） |
| 删除内容 | `src/main/resources/assets/minecraft/soar/mechvibes/**`（78 个 wav，前 13 个提交可见） |
| 替换内容 | `libs/jfxrt.jar` 从 Oracle blob `6906d117` 换成 Zulu blob `abaf2c6a`（`ccf27ee`、`cddcdbc` 两个提交） |
| 新 HEAD | `1c222f035e222c68b1842250703a758e6cdf89c9`（旧 `1c222f0`） |
| 验证 | 新 HEAD tree 与旧 HEAD **完全相同**（`87a7be61`）；35 个提交相对旧版仅 79 个路径不同，全部是 mechvibes 文件或 `libs/jfxrt.jar`，unexpected = 0；`git rev-list --objects` 里 Oracle blob 0 处、mechvibes 路径 0 处 |
| tag 重打 | 本地 tag 原指上游 `91f93fc`（错），已改为 `75468d0`（= 旧 `75468d0` 的重写版，v7.1.2 Release 对应的提交） |
| 推送 | main 与 tag 均 `--force-with-lease` 推送成功；`gh api` 核实远端 main = `1c222f0`、`git/ref/tags/v7.1.2` = `75468d0` |

**旧对象仍可按完整 SHA 直连访问（GitHub 行为，非本次失误）**

`gh api repos/.../commits/1c222f0` 仍返回完整 JSON；`gh api repos/.../git/blobs/6906d117... --jq .size` = `18211499`。
`git fetch --depth=1 origin <40 位 SHA>` 对 `ccf27ee`、`cddcdbc`、`a93faf2` 全部 EXIT=0（短 SHA 会 `couldn't find remote ref`）。
彻底不可达需 GitHub Support 执行 GC，或删库重建。**这一项已如实记入第六节 C11。**

**JavaFX 全链替换（本次完成）**

发现：仓库内的 `libs/jfxrt.jar` 早已是 Zulu 版，但**启动器侧、精简分发包、以及 `net/soarclient/offline` 三份副本仍是 Oracle 版**，且两份版本清单都在引用它。

| 位置 | 换前 | 换后 |
|---|---|---|
| `G:/PCL II/minecraft/.minecraft/libraries/soar/jfxrt/8/jfxrt-8.jar` | 18211499 B / `f0d06e2d…` | 9150720 B / `d7050c5e…` |
| `_rel/SoarClient-7.1.2-Lite/libraries/soar/jfxrt/8/jfxrt-8.jar` | 同上 | 同上 |
| `G:/PCL II/minecraft/.minecraft/libraries/net/soarclient/offline/jfxrt/1/jfxrt-1.jar` | 同上 | 同上 |
| 部署清单 `versions/1.8.9-SoarClient/1.8.9-SoarClient.json` 第 42 条 | size 18211499 / sha1 `f0d06e2d…` | size 9150720 / sha1 `d7050c5e…` |
| 分发包清单 `_rel/.../versions/1.8.9-SoarClient.json` 同条 | 同上 | 同上 |

换的是同一份 `libs/jfxrt.jar`（`d7050c5e0720c9878566d2c2e28fe32f5d41291c`，Azul Zulu 8.98.0.201-ca-fx）。
三处原 Oracle jar 各留一份 `.bak-oracle-20261212` 备份（在 `_rel` 里那份已移到 `_tools/_held/rel-bak-20261212/`，不进分发目录）。
替换后实测：`_rel` 全目录 52 个文件逐个算 SHA-1，**Oracle blob 命中 0**。

**换后实机验证（2026-12-12）**：用 `_tools/uicapture_launch.bat`（classpath 里含 `G:\PCL II\minecraft\.minecraft\libraries\soar\jfxrt\8\jfxrt-8.jar`，即换过的启动器侧副本）跑一次无头全流程，**EXIT=0**，日志 `_tools/_ofzulu_launch.log` 584 行：`sequence complete` 出现、`OptiFine` 143 次、`ClassNotFoundException` 0 次。**该结论的边界**：日志里 `JavaFX`/`jfx`/`QuantumRenderer` 关键字出现 **0 次**，说明本次流程没有走到 JavaFX 代码路径（客户端只在本地音乐与内置浏览器里用到它，两者本就因缺原生库不可用）。所以这条只证明「换成 Zulu 版后客户端不会因为这个 jar 而启动失败」，**不等于**验证了 JavaFX 功能本身；功能可用性仍受 C5（缺原生库）限制。

**顺带恢复 OptiFine 条目**：部署清单 47 → 48 条（56644 → 57267 B），插回 `soar:optifine:1.8.9`（index 40，`e3fddca6…` 那条之后）。分发包清单按许可纪律**保持 47 条不含 OptiFine**。

**分发包清理**：移出 14 个 `.bak` 文件（8 份 install.bat 旧版 + 6 份清单旧版），`_rel` 从 66 个文件 / 80.9 MB 降到 **52 个文件 / 71532848 B**。

---

### D-12 已发布 Release 资产与当前分发包的差异（2026-12-12 实测）

用途：为用户决定「是否重建 v7.1.2 资产」提供逐项实测数据。**本段记录的是决定前的状态**（当时资产未改动）；
维护者于 2026-12-12 晚选定「替换资产」，执行结果见 **D-13**，本节保留为历史取证。

**解包后逐文件比对**（把已发布 zip 解到 `_tools/_held/relzip-check/`，与 `_rel/SoarClient-7.1.2-Lite/` 比）

| 项 | 已发布资产（zip 内） | 当前分发包 |
|---|---|---|
| 文件数 | 52 | 52 |
| 只在一边出现的文件 | 0 | 0 |
| 大小不同的文件 | **6 个** | 同左 |

6 个差异文件：

| 文件 | 资产内 | 当前 |
|---|---|---|
| `install.bat` | 5685 B / 208 行（旧版，无 OptiFine 检测） | 14445 B / 417 行（含 OF 检测与引导） |
| `libraries/soar/jfxrt/8/jfxrt-8.jar` | **18211499 B / sha1 `f0d06e2d…`（Oracle 版，`ORACLE PROPRIETARY` 17 处）** | 9150720 B / sha1 `d7050c5e…`（Zulu 版） |
| `libraries/soar/soarclient/7.1.2/soarclient-7.1.2.jar` | 30306972 B / sha1 `600edb26…` | 30307292 B / sha1 `e3fddca6…` |
| `versions/1.8.9-SoarClient/1.8.9-SoarClient.json` | 26632 B / 47 条 / jfxrt size 18211499 sha1 `f0d06e2d…` | 56644 B / 47 条 / jfxrt size 9150720 sha1 `d7050c5e…` |
| `README.txt` | 4124 B | 4803 B（补 OptiFine 说明） |
| `README.en.txt` | 4971 B | 5779 B（同上） |

**已发布资产内另有两点实测结论**

- 资产内 `mechvibes` 路径 **0 处**（不受 Mechvibes 删除影响）。
- 资产内 `optifine` 路径 **0 处**、清单 optifine 命中 **0 处**（符合公开包不含 OptiFine 的许可红线）。
- 资产内 `install.bat` 内嵌 40 位常量唯一值 `600edb267ca7aa9adc5e4e9f657501919f099606`，与其包内 jar 一致（当时同源）。

**结论**：资产内容旧，但旧得有边界 —— 6 个文件，其中 1 个是 Oracle jar（C12）、1 个是已过时的安装器、1 个是旧 jar（内容与当前仅差 3 个许可/说明文件，见 D-1）。

**可选的处置（三选一，由维护者决定；本报告不代为执行）**

| 方案 | 做法 | 优点 | 代价 |
|---|---|---|---|
| A 保持现状 | 不动资产，靠 C12 披露 | 不违反「已发布资产不可变」；下载者拿到的是 12-07 的完整包 | Oracle jar 继续可被下载 |
| B 追加新资产 | 在原 Release 上再传一个修正版 zip（新文件名），旧的保留 | 两种都可得；旧 sha256 不变 | Release 页出现两个包，需文案说明 |
| C 替换资产 | 删旧资产、传新的、同步更新正文与 sha256 | 页面干净 | 旧包的下载链接与 sha256 记录失效，违背「资产不可变」纪律。**维护者已选此项，执行结果见 D-13** |

若选 B 或 C，候选包可现成重建：`_rel/SoarClient-7.1.2-Lite` 当前 52 文件 / 71532848 B；用 `tar -a -c -f <out>.zip -C _rel SoarClient-7.1.2-Lite` 打包（顶层目录名与旧包一致，可直接替换上传）。

> 哈希口径说明：本节写作时记录的候选值 `fa976795…`（67052131 B）与最终上传的 `aba71510…`（同为 67052131 B）**字节数相同但 sha256 不同**，
> 原因未取证（两次打包之间可能有等长的内容改动，也可能早期记录值本身有误）。
> **以 D-13 记录的、远端 `gh release view` 复核过的 `aba71510…` 为准**；`fa976795…` 这个包未被上传。

### D-13 v7.1.2 Release 资产替换（2026-12-12，维护者选择方案 C）

> **注（后补）**：本节记录的是当天第一次替换（`aba71510…`）。当晚为合入安装器自动接入 OptiFine 又替换了一次，
> 现行资产以 **D-15** 为准（`ddcd3a22…`）。本节保留作为过程记录，其中的远端哈希已不是当前值。

背景：D-12 列出的三个方案中，维护者选定 **C 替换资产** —— 删旧资产、传新包、同步正文哈希。
理由是新包同时修掉了两件对外可见的事（Oracle 版 JavaFX、缺 OptiFine 检测的安装器），
留着旧包等于把 C12 那条风险长期挂在下载页上。

**执行步骤（全部实测，无推断）**

| 步 | 动作 | 实测结果 |
|---|---|---|
| 1 | 旧资产取口令 | 唯一资产 `SoarClient-7.1.2-Lite.zip` 64149131 B / `sha256:9cd7f757…` / id `RA_kwDOWHgM6M4ycoZf` |
| 2 | 本地旧 zip 备份 | `_rel/SoarClient-7.1.2-Lite.zip` 原 64149131 B、sha256 `9cd7f757…`，与远端一致；改名留存为 `SoarClient-7.1.2-Lite.zip.orig-v712-20261207` |
| 3 | 打包新 zip | `tar -a -c -f _rel/SoarClient-7.1.2-Lite-new.zip -C _rel SoarClient-7.1.2-Lite` → **67052131 B / sha256 `aba71510…` / 182 条目**，顶层目录名与旧包一致 |
| 4 | 沙箱实测新包 | 解包后跑包内 `install.bat`（GBK wrapper，目标预置 `versions/1.8.9-Other/keep.txt`），输入回车跳过 OptiFine → **EXIT=0** |
| 5 | 删旧资产 | `gh release delete-asset v7.1.2 SoarClient-7.1.2-Lite.zip` → EXIT=0 |
| 6 | 传新资产 | `gh release upload v7.1.2 SoarClient-7.1.2-Lite.zip` → EXIT=0 |
| 7 | 复核远端 | `gh release view --json assets` → 67052131 B / `sha256:aba71510…` / id `RA_kwDOWHgM6M4zxOAv`，与本地一致 |
| 8 | 改 Release 正文 | `gh release edit v7.1.2 --notes-file _relbody.txt` → EXIT=0；回读正文 5455 B，校验段已是新哈希 |

**新包沙箱实测细节**

- 输出完整（GBK 解码）：`[OK] 已确认 1.8.9 环境 / Minecraft 1.8.9 present : 1.8.9-Other` →
  `[!] 没检测到 OptiFine` → `https://optifine.net/downloads` → 三步做法 →
  `输入 1 重新检测, 直接回车跳过并继续安装` → `[1/4]`~`[4/4]` → `校验客户端 jar` → `安装完成 / DONE`。
- 落盘核对：jar 30307292 B / `e3fddca6…`、`jfxrt-8.jar` 9150720 B / `d7050c5e…`、
  预先放好的 `keep.txt` 保留（未覆盖其他版本）、装出 48 个文件、**OptiFine 文件 0 个**。
- 红线保持：新包 `libraries/optifine` 与 `libraries/soar/optifine` 均不存在，清单 optifine 引用 0 处。

**替换后 Release 页现状**

| 项 | 值 |
|---|---|
| tag | `v7.1.2` |
| 资产 | `SoarClient-7.1.2-Lite.zip` 67052131 B / SHA-256 `aba71510832eca07d0ac45efa8b3df3fa555e37bb82adc4e69ee303768a9d386` |
| 包内 jar | 30307292 B / SHA-1 `e3fddca687fd286568f35f2a6c56c8e9a25e0b64` |
| 正文校验段 | 已同步为上面两个值 |

**这次替换推翻了此前的两条纪律判断，需明确记录**

- C12（资产含 Oracle 版 JavaFX）**已消除**：新包内 `jfxrt-8.jar` 是 Zulu 版。
- C8（资产含旧 `install.bat` 与旧 jar）**已消除**：新包内安装器 14445 B / 417 行含 OptiFine 检测。
- 代价（如实写明）：**旧包的下载链接内容与 `9cd7f757…` 这条 sha256 正式失效**。
  2026-12-07 至 2026-12-12 之间下载过旧包的人，手里的文件不再与页面校验值对应；
  旧包字节仍留存在本地 `_rel/SoarClient-7.1.2-Lite.zip.orig-v712-20261207`。
  这是维护者知情选择的代价，不是遗漏。

---

---
### D-14 安装器自动接入本地 OptiFine（沙箱三场景 + 真实构建同步，2026-12-12 晚）

**动机**：D-10 只做到「检测 + 引导玩家去官网」，玩家照着做完仍然没效果。原因不在许可，在加载链路：
OptiFine 装好以后落在 `libraries/optifine/OptiFine/1.8.9_HD_U_M5/`，而 SoarClient 的版本清单里没有对应条目，
启动器不会把它加进 classpath，等于没装。玩家自己改不了清单，所以这一步必须由安装器做。

**关键实测前提（决定方案可行）**

- 官方安装器可以通过 `optifine.Installer.doInstall(File)` 无头调用；对 1.8.9 原版 jar 打补丁后产出
  `libraries/optifine/OptiFine/1.8.9_HD_U_M5/OptiFine-1.8.9_HD_U_M5.jar` = **2367088 B / sha1 `6024d995123f44262377c713642fdce7b50247c1` / 1633 条目**。
- 该产物与直接调用 `optifine.Patcher.process` 的产物解包后逐文件 SHA-1 比对：`contentDiff=0 / onlyInst=0 / onlyMine=0`
  （整 jar 哈希不同只因 zip 时间戳）。**官方安装器产出即可用产物**，因此本项目不需要分发任何预打补丁文件。

**实现（`_rel/SoarClient-7.1.2-Lite/`）**

| 项 | 值 |
|---|---|
| `install.bat` | 14445 → **16278 B / 417 → 475 行**，GBK 无 BOM / bare LF 0 / U+FFFD 0 |
| 新增 `ofadopt.ps1` | 3827 B，纯 ASCII（零非 ASCII 字符），无需 BOM |
| `call :OFADOPT` | 2 处：主流程 xcopy `libraries` 之后（第 119 行）、`:COPY_AGAIN` 分支同样位置（第 279 行） |
| 判定结果分派 | `ADOPTED\|` / `ALREADY\|` / `NONE` / `FAIL\|` / `INSTALLER` / `NOJSON` |

为什么放在 xcopy `libraries` 之后：清单里的路径指向 `%MC%\libraries\...`，jar 与目录必须先就位，否则插进清单也是坏条目。

**三种形态的处理**

| 目标里有什么 | 行为 | 清单变化 |
|---|---|---|
| 已打补丁的 jar（1633 条目 / 约 2367088 B） | 复制为 `libraries/soar/optifine/1.8.9/optifine-1.8.9.jar`，按实际文件算 size/sha1 插入 `soar:optifine:1.8.9` | 47 → 48 条，位置在 `soar:soarclient:7.1.2` 之后 |
| 安装器原文件（约 2585014 B，内含 `patch/*.class.xdelta`） | 识别为安装器，提示先双击点 Install 打补丁，**不复制不改清单** | 保持 47 条 |
| 什么都没有 | 静默跳过（官网引导由 `:OFCHECK` 负责，不重复刷屏） | 保持 47 条 |

`NONE` 静默是刻意的：`:OFCHECK` 已经打印过「没检测到 OptiFine」与官网地址，再来一遍只是噪音。

**沙箱 e2e（`_tools/_oftest4`，GBK wrapper `chcp 936` + `call install.bat "<target>" < nul`）**

| 场景 | 结果 | 退出码 |
|---|---|---|
| a_patched | `[OK] 已检测到 OptiFine ...` → `[OK] 已把本地 OptiFine 接进客户端`；清单 48 条、`optifine` 条目 2367088 / `6024d995…`、jar 落盘、`keep.txt` 保留、客户端 jar 在位 | 0 |
| b_installer | 打印 `[!] 你放的是 OptiFine 安装器原文件, 还没打补丁。`，清单保持 47 条、无 optifine jar | 0 |
| c_none | 走 `:OFCHECK` 官网引导（`optifine.net/downloads` + 三步），回车跳过后正常装完 | 0 |
| a_patched 重跑 | 仍 48 条，`optifine` 条目数 = 1（不重复插入） | 0 |

**真实构建同步**：菜单 3（仅部署）`EXIT=0`，日志 `logs/build-20261212-202103.log`。
缝合后 jar **30307524 B / sha1 `0a309864c8e46715bfeafafff899c3d06a288870` / 3322 条目**；
部署侧与分发包 jar、分发包清单 `soarclient` 条目、`install.bat` 内 40 位常量四处一致。
同步后用分发包重跑上面三场景，结果同上（a 48 条 / b 47 条 / c 47 条）。

**OptiFine 与 SoarClient 真实共存验证**

- 隔离 gameDir 实机启动，窗口标题 `Soar Client Custom for Minecraft 1.8.9`；运行日志 397 行里 **142 行 `[OptiFine]`**，
  含 `[OptiFine] OptiFine_1.8.9_HD_U_M6_pre2`、`[Shaders] OpenGL Version: 4.6.0 Compatibility Profile Context …`、
  `Renderer: AMD Radeon RX 6750 XT`、`[Shaders] No shaderpack loaded`。
- 截图取证：`Get-Process java` 取 `MainWindowHandle` → `PrintWindow(hwnd, hdc, 2)`（`CopyFromScreen` 会被其它窗口遮挡，只拍到浏览器）。

**未能验证的项（如实列出）**

运行中客户端里「选项 → 视频设置 → OptiFine 页签」的界面截图**没有拍到**。该环境下窗口抢不到前台：
`SetForegroundWindow` 恒 False、`SetCursorPos + mouse_event` 无效、`PostMessage WM_LBUTTONDOWN/UP` 不推进界面。
页签存在性由字节码与日志共同证明：`ayb.class`（原版 `GuiScreen` 被打补丁）内含
`net/optifine/gui/GuiScreenOF`、`GuiDetailSettingsOF`、`GuiQualitySettingsOF`、`GuiAnimationSettingsOF`、
`GuiPerformanceSettingsOF`、`GuiOtherSettingsOF`、`GuiOptionSliderOF`、`GuiOptionButtonOF`、`TooltipManager`；
`avh.class`（`GameSettings`）含 `public boolean ofFastRender` / `public int ofAaLevel`。

**红线保持**：分发包内 `libraries/optifine` 与 `libraries/soar/optifine` 均不存在，分发包清单 optifine 引用 0 处。
安装器不联网、不下载、不调用任何分发逻辑；它只搬运玩家**已经在自己机器上**装好的文件。

---

### D-15 v7.1.2 Release 资产第二次替换（2026-12-12 晚，含安装器 OptiFine 自动接入）

背景：D-14 给 `install.bat` 加了「自动接入本地 OptiFine」，D-13 替换过的资产（`aba71510…`）因此又不代表当前分发包。
维护者要求对外下载页与仓库一致，故再替换一次。**纪律说明**：这是同一天内的第二次资产替换，
D-13 末段记录的「旧包校验值失效」代价再次发生 —— 本次替换后 `aba71510…` 同样失效。

**执行（全部实测）**

| 步 | 动作 | 结果 |
|---|---|---|
| 1 | 真实构建菜单 3（仅部署） | `EXIT=0`，日志 `logs/build-20261212-202103.log`；缝合 jar 30307524 B / sha1 `0a309864…` / 3322 条目；部署、分发包、清单、`install.bat` 常量四处同步 |
| 2 | 分发包补文档 | `README.txt` 4803 → 5206 B、`README.en.txt` 5779 → 6182 B，各补一段「重跑 install.bat 自动接入」 |
| 3 | 打包（第一版） | `tar -a -c -f` → 67076792 B / sha256 `ddcd3a22…` / 186 条目。**事后发现包里混进了 3 个 `.bak` 文件**（本次构建在同目录生成的 `install.bat.bak-*` 与 `1.8.9-SoarClient.json.bak-*`），属构建留下的备份，不该对外发布 |
| 4 | 解包实测 | 解到空目录 → 用包内 `install.bat` 装进预置了 `versions/1.8.9-Other/keep.txt` 与官方安装器产物 M5 的假 `.minecraft` → `EXIT` 正常，清单 47 → 48 条，`optifine` 条目 2367088 / `6024d995…`，jar 落盘，`keep.txt` 保留 |
| 5 | 备份旧资产 | 本地旧 zip（`aba71510…`）改名留存到 `_tools/_held/` |
| 6 | 删旧资产 + 传新 | 首次上传时文件名带了 `-new` 后缀（`gh release upload` 用本地文件名），发现后删掉重传为正确名，最终只剩一个资产 |
| 7 | 剔除备份文件 | 三个 `.bak` 移出分发包（存 `_tools/_held/rel-bak-20261212b/`）→ 重新打包 → **67060750 B / sha256 `6dead2f1…` / 183 条目**；`tar -tf` 里 `.bak` 命中 **0**、`optifine` 命中 **0** |
| 8 | 最终包再解包实测 | 用本机 2366273 B 的真实预打补丁 jar 装进假 `.minecraft` → 清单 47 → 48 条、`optifine` 条目 2366273 / `697ccf61…`、jar 落盘、`keep.txt` 保留 |
| 9 | 替换为最终包 | 删 `ddcd3a22…` → 传 `6dead2f1…`；回读远端唯一资产 67060750 B / `sha256:6dead2f111fe996270a4359724a1cf556965d8ee426b5b5a0e0e9c6be9645a86`，与本地一致 |
| 10 | 改正文 | `gh release edit v7.1.2 --notes-file` → `EDIT=0`；回读正文含最终哈希 `6dead2f1` 1 处 |

**替换后 Release 页现状**

| 项 | 值 |
|---|---|
| 资产 | `SoarClient-7.1.2-Lite.zip` 67060750 B / SHA-256 `6dead2f111fe996270a4359724a1cf556965d8ee426b5b5a0e0e9c6be9645a86`（183 条目） |
| 包内 `soarclient-7.1.2.jar` | 30307524 B / SHA-1 `0a309864c8e46715bfeafafff899c3d06a288870` |
| 包内 `install.bat` | 16278 B / 475 行，含 OptiFine 检测与自动接入 |
| 包内 `ofadopt.ps1` | 3827 B |

**红线复核**：新包内 `libraries/optifine` 与 `libraries/soar/optifine` 均不存在（`tar -tf` 里 optifine 命中 0、`.bak` 命中 0），
分发包清单 optifine 引用 0 处。安装器只搬运玩家自己机器上已装好的文件，不联网、不下载。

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
| `install.bat` 真实剪贴板 `Ctrl+V` 触发 | 本会话 `SetForegroundWindow` 恒 `False`，抢不到前台；`SendInput`、`WM_PASTE`、`WM_KEYDOWN` 三条路均返回成功但无效。**粘贴内容进入输入缓冲后的处理已实测通过**（五种形态，见 D-8-b） |
| OptiFine 恢复后经 PCL 图形界面启动 | 本次用测试台 classpath（`_tools/_ofverify_launch.bat`，按改后清单逐条重建）验证，清单与 classpath 已核对一致，但未走 PCL 的启动链路（见 D-9） |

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
| C8 | 已发布资产 v7.1.2 曾含旧版 `install.bat`（5685 B，无 OptiFine 检测）与旧 jar（`600edb26…`） | **已消除** | 2026-12-12 按 D-13、D-15 替换，现资产为 `6dead2f1…`：包内 `install.bat` 16278 B / 475 行（含检测 + 自动接入），jar 为 `0a309864…`。代价是此前三版包的校验值（`9cd7f757…`、`aba71510…`、`ddcd3a22…`）正式失效 |
| C9 | 部署清单的 OptiFine 条目可能再次丢失 | 低 | 构建脚本现已只警告不改写；但清单若被分发包清单覆盖（版本目录被删后重建），条目会消失，需按 D-9 手工加回 |
| C10 | 安装器只做检测与引导，不保证用户装对 OptiFine | 低 | 检测认四条落点（官方 Installer 默认位置、本项目坐标、`versions/*OptiFine*`、清单条目）；用户装到别处或只装了 Forge 版本时可能仍显示「未检测到」，此时可选择跳过并照常安装，不影响客户端本体 |
| C11 | force push 后旧对象仍可按完整 SHA 直连访问 | 中 | GitHub 服务端保留旧对象；`gh api .../git/blobs/6906d117...` 实测仍返回 18211499。`git fetch --depth=1 origin <40位SHA>` 对三个旧提交均成功。已重写内容从默认分支不可见，但直连 SHA 仍可取。**仓库转 PUBLIC 后实测（匿名、清空凭据）**：`git fetch --depth=1 origin 060cf7b12c1807d8edf22e21617245b8a1df99e0` EXIT=0，随后 `git cat-file -s 6906d117...` = 18211499，即未登录也能拿到 Oracle jar。彻底清除需联系 GitHub Support 执行 GC 或删库重建 |
| C12 | v7.1.2 Release 资产曾含 Oracle 版 jfxrt-8.jar | **已消除** | 旧资产内该 jar 为 18211499 B / `f0d06e2d…`（17 处 `ORACLE PROPRIETARY`）。D-13 与 D-15 两次替换后的资产内均为 9150720 B / `d7050c5e…` Zulu 版；D-15 后未再解包复算全量 sha1，仅核对安装落盘结果 |

---

## 七、发布判断

**Q1 源码可以公开吗？** 可以。第一节 13 项检查全部通过，无阻塞项。

**Q2 可以发 JAR 吗？** 可以。第二节 8 项检查全部通过，不可再分发的音效条目为 0。

**Q3 现在能转公开仓库吗？** **已转公开（2026-12-12，`gh repo view` 实测 `visibility=PUBLIC`、`isPrivate=false`）。** 此前曾于 2026-12-08 转公开并发布 Release，其后改回 PRIVATE（Release 与资产保留），本次为第二次转公开，前置动作为历史重写与 JavaFX 全链替换（D-11）。

> **2026-12-12 状态更新：历史已重写，Oracle jar 与 mechvibes 音频已从全部 35 个提交移除**（见 D-11）。
> 仓库内、启动器侧、精简分发包的 JavaFX 已全部换成 Zulu GPL-2.0+CE 版本。
> **仍未解决的只剩一处由 GitHub 侧保留的东西**：旧对象可按完整 40 位 SHA 直连获取（C11）。
> 该项不影响源码公开的许可结论。
Release 资产为 `SoarClient-7.1.2-Lite.zip`（67060750 B / SHA-256 `6dead2f111fe996270a4359724a1cf556965d8ee426b5b5a0e0e9c6be9645a86`），
该包**不含** OptiFine jar 与 Mojang 客户端本体，两者由玩家自行下载或启动器补齐；
玩家自己装好后重跑安装器，会自动接进客户端（D-14）。

> **资产已于 2026-12-12 晚替换**（见 D-13）：新包内 `jfxrt-8.jar` 为 Zulu 版、
> `install.bat` 为 14445 B / 417 行含 OptiFine 检测、包内 jar 为 `e3fddca6…`（30307292 B）。
> C8 与 C12 因此消除；代价是旧包的 `9cd7f757…` 校验值正式失效（旧包字节留在
> `_rel/SoarClient-7.1.2-Lite.zip.orig-v712-20261207`）。

**Q4 还能继续改什么？** 代码层面没有已知的、有证据支持的待修项。剩下的都需要外部条件：
换带 JavaFX 的 JDK 才能恢复本地音乐；补 CEF 原生库才能恢复内置浏览器。

**Q5 必须告诉使用者什么？** 第二节 2.1 的四条：本地音乐不可用、内置浏览器不可用、
网易云需外部模块、Mechvibes 已移除。
