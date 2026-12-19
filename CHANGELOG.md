# 更新日志

本文件记录 SoarClient-Custom 相对上游
[Soar-Client/Legacy-SoarClient](https://github.com/Soar-Client/Legacy-SoarClient) 基线的全部改动。

上游基线提交：`cd02a9e`（`Update LICENSE`）。
本项目是从该基线 fork 出来的 1.8.9 客户端，项目名统一为 **SoarClient-Custom**，许可 LGPL-3.0。

条目按时间倒序。每条都对应仓库里真实存在的提交，提交号列在末尾。

---

## 2026-12-19

### 新增（模组卡片悬停提示）

- **模组菜单卡片悬停 1 秒后显示功能简述**：鼠标停在卡片（含底栏开关与收藏星标）上满 `1000ms`，从指针位置缩放展开并淡入一个圆角提示框，内容是现成的 `Mod.getDescription()`（跟随中 / 英 / 日语言切换）。移开指针、滚到别的卡片、打开设置页或改搜索词后，提示淡出；换到另一张卡片要重新计满 1 秒。实现在 `ModuleCategory.java`，没有新增类。
- 提示框自动换行（最宽 190px、最多 3 行，超出加 `...`），常规贴近指针右下；放不下时翻到指针左侧或上方，并夹在面板范围内。
- **实机取证**（`-Dsoar.uicapture.tooltip=true` 的临时 UiCapture 场景，测试后已还原、不提交）：指针停在第一张卡片「苹果皮肤」上，
  - 400ms：`hovered=苹果皮肤 visible=false tooltip=null anim=0.000`（未显示）
  - 1200ms：`visible=true tooltip=苹果皮肤 anim=0.911`（已出现，处于展开动画）
  - 1500ms：`anim=0.999`（完全展开）
  - 移开后 4 tick：`hovered=null visible=false anim=0.088`；约 0.2 秒后 `tooltip=null anim=0.000`
  - 6 张截图 `tt-0-before` 至 `tt-5-faded` 已核对：1500ms 图上出现提示框「显示饱食度和饥饿度」，卡片其余部分与底栏照常绘制。
  - 说明：实机只测到一条短中文描述；多行换行、靠边翻转是代码级保证，未逐条截图验证。
- 最终完整构建 `EXIT=0`：部署与分发包 jar 均 30309869 B / sha1 `12762177f4e37b7734f47cb0c4e69ea49ccce6c0`，两侧版本清单、install.bat 常量同步一致。
- 附带：本次构建把部署版本清单写回 47 条（缺 OptiFine 条目），已按此前做法在构建后补回 `soar:optifine:1.8.9`（48 条 / 27658 B，OptiFine jar 2366273 B / `697ccf61…`）。分发包仍保持不含 OptiFine。

## 2026-12-16

### 修复（名字标签显存不释放）

- **名字标签（NametagsMod）淡出后仍然一直占着显存**：标签淡到透明度 < 0.01 时，循环里只是 `continue`，它对应的 FBO
  （RGBA 纹理 + 模板渲染缓冲）要一直留到玩家走出 64 格才回收。多人服务器里几十上百个「曾经靠近过」的玩家会让显存只增不减，
  高缩放（纹理密度最高 10 倍，单张可达 MB 级）时更容易耗尽。
  现在不可见（finalAlpha < 0.01）的标签会立刻 `deleteFramebuffer` 归还显存，重新进入可见范围时 `updateTexture` 自动重建，表现不变（`NametagsMod.java`）。
- 实测：完整构建 EXIT=0；部署 jar 30308008 B / sha1 `9b89be2f5be5425fcfcf6e0265cc9d09424a9823`，
  部署与分发包 jar、两侧版本清单、install.bat 校验值五处一致；uicapture 实机 `sequence complete`，OptiFine 110 行正常。

### 发布（v7.1.2 Release 资产第二次替换）

- 因安装器新增 OptiFine 自动接入，重新打包并替换 v7.1.2 资产：`SoarClient-7.1.2-Lite.zip`
  **67060750 B / SHA-256 `6dead2f111fe996270a4359724a1cf556965d8ee426b5b5a0e0e9c6be9645a86`** / 183 条目，
  Release 正文校验段同步为该值与包内 jar 的 30307524 B / `0a309864…`。
- 第一次打包误把构建留下的 3 个 `.bak`（`install.bat.bak-*`、`1.8.9-SoarClient.json.bak-*`）带进包里，
  发现后移出并重打；最终包 `tar -tf` 里 `.bak` 与 `optifine` 命中均为 0。
- 解包后重跑安装实测（两次，分别在剔除 `.bak` 前后）：清单 47 → 48 条、OptiFine 条目 2367088 B / `6024d995…`
  与 2366273 B / `697ccf61…`、jar 落盘、预置的其他版本目录未被覆盖。
- 红线保持：新包不含 OptiFine jar，清单 optifine 引用 0 处。代价是上一版包的 `aba71510…` 校验值失效。

## 2026-12-12（晚）

### 新增（安装器自动接入本地 OptiFine）

- **install.bat 现在能把已经装好的 OptiFine 自动接进客户端**。以前只是检测并提示官网，玩家自己装完 OptiFine 仍然进不了
  SoarClient 的 classpath（版本清单里没有对应条目，启动器不会加载）。现在安装器在复制完 `libraries` 之后，会调用包内的
  `ofadopt.ps1` 判断目标 `.minecraft` 里的 OptiFine 是哪一种形态：
  - **已打补丁的 jar**（官方安装器产出，1633 条目 / 约 2367088 B）→ 复制成
    `libraries/soar/optifine/1.8.9/optifine-1.8.9.jar`，并在 `versions/1.8.9-SoarClient/1.8.9-SoarClient.json` 里
    插入 `soar:optifine:1.8.9` 条目（size/sha1 按实际文件算），保证只插一次。
  - **安装器原文件**（约 2585014 B，内含 `patch/*.class.xdelta`）→ 识别出来并提示先双击点 Install 打补丁，
    **不会**把安装器的原始文件当成可用 jar 塞进清单。
  - **没装** → 静默跳过（官网引导已由 OptiFine 检测环节负责，不重复刷屏）。
- 脚本体积 `install.bat` 14445 → 16278 B / 417 → 475 行，新增包内文件 `ofadopt.ps1`（3827 B，纯 ASCII）。
- 三个场景在沙箱实跑：放入已打补丁 jar → 清单 47 条变 48 条且 jar 落盘；放入安装器原文件 → 清单保持 47 条并给出提示；
  没放 → 正常安装。三者 EXIT=0，重跑不产生重复条目。
- 真实构建（仅部署）同步后：部署与分发包 jar 均 30307524 B / sha1 `0a309864c8e46715bfeafafff899c3d06a288870`，
  分发包清单与 `install.bat` 内的校验常量同步为该值。

### 验证（OptiFine 真实共存）

- 用官方安装器产物（`optifine.Installer.doInstall` 对 1.8.9 原版 jar 打补丁）放进清单后，客户端在隔离 gameDir 真实启动，
  窗口标题 `Soar Client Custom for Minecraft 1.8.9`，运行日志 142 行 `[OptiFine]`，含
  `[OptiFine] OptiFine_1.8.9_HD_U_M5` 与 `[Shaders] OpenGL Version: 4.6.0`。
- 官方安装器产物与直接调用 `optifine.Patcher.process` 的产物解包后逐文件 SHA-1 比对一致（差异 0），
  因此本包可以只引导玩家跑官方安装器，不需要分发任何预打补丁的文件。
- 未能验证的项：运行中客户端「选项 → 视频设置 → OptiFine 页签」的界面截图。该环境下窗口抢不到前台，
  `SetForegroundWindow`、`mouse_event`、`PostMessage` 三条路都无法推进界面。页签存在性由字节码
  （`ayb.class` 内含 `net/optifine/gui/GuiScreenOF` 等 8 个类）与加载日志共同证明。
  （提交：本次改动尚未提交）

## 2026-12-12

### 安全（git 历史重写）

- **从全部 35 个提交移除两份不可再分发内容**：Mechvibes 的 78 个音效 wav（`src/main/resources/assets/minecraft/soar/mechvibes/**`，在前 13 个提交可见）、
  以及 Oracle JDK 8 自带的 `libs/jfxrt.jar`（blob `6906d117`，在 `ccf27ee` 与 `cddcdbc` 两个提交可见）。
  后者替换为仓库早已在用的 Azul Zulu FX 构建（blob `abaf2c6a`，9150720 B / sha1 `d7050c5e…`）。
  重写只改这两条路径，author/committer/日期/提交说明原样保留；35 个提交数量不变，新 HEAD 的 tree 与旧 HEAD **完全相同**（`87a7be61`）。
  逐提交比对：相对旧版只有 79 个路径不同，全部是上述两处，unexpected = 0。详见 `PUBLICATION_AUDIT.md` 的 D-11。
- **本地 tag `v7.1.2` 修正**：原指上游 `91f93fc`（Initial commit，与远端不一致），改为 `75468d0`（v7.1.2 Release 对应的提交）。

### 修复（JavaFX 全链换成可再分发版本）

- **启动器侧与分发包里的 Oracle 版 JavaFX 已换掉**。仓库内的 `libs/jfxrt.jar` 早已是 Zulu 版，但
  `libraries/soar/jfxrt/8/jfxrt-8.jar`（启动器侧 + 精简分发包各一份）与
  `libraries/net/soarclient/offline/jfxrt/1/jfxrt-1.jar` 一直是 Oracle 版（18211499 B / `f0d06e2d…`，17 处类文件头含
  `ORACLE PROPRIETARY`）。三份已统一换成 9150720 B / `d7050c5e…`，两份版本清单里该条的 size 与 sha1 同步更新。
  替换后逐文件复算 SHA-1，分发包内 Oracle blob 命中 **0**。
- **部署清单重新补回 `soar:optifine:1.8.9`**：12-09 恢复的条目在当天 00:20 – 00:36 之间再次丢失（47 条 / 56644 B）。
  本次插回后 48 条 / 57267 B，位置在 `soar:soarclient:7.1.2` 之后。分发包清单按许可纪律保持 47 条不含 OptiFine。

### 清理（分发包）

- **移出 14 个 `.bak` 文件**（8 份 install.bat 旧版 + 6 份版本清单旧版），`_rel/SoarClient-7.1.2-Lite`
  从 66 个文件 / 80921850 B 降到 **52 个文件 / 71532848 B**。

### 验证（本日实测）

- **换成 Zulu 版后实机启动一次**：用 `_tools/uicapture_launch.bat`（classpath 含换过的启动器侧 `jfxrt-8.jar`）跑无头全流程，
  EXIT=0，日志 584 行，`sequence complete` 出现、`OptiFine` 143 次、`ClassNotFoundException` 0 次。
  注意日志里 `JavaFX`/`jfx` 关键字 0 次，说明本次未走到 JavaFX 代码路径，**只证明该 jar 不会让客户端启动失败**。
- **已发布 Release 资产解包比对**：与当前分发包同为 52 个文件，仅 6 个不同（Oracle 版 `jfxrt-8.jar`、旧版 `install.bat` 5685 B、
  旧 `soarclient.jar`、旧版本清单、两份 README）。资产内 `mechvibes` 与 `optifine` 路径均为 0 处。
  逐项对照与三种处置方案见 `PUBLICATION_AUDIT.md` 的 D-12。

### 文档

- 提交号批量更新：历史重写后全部提交 SHA 均变化，`CHANGELOG.md`、`FEATURE-COMPARISON.md`、
  `PUBLICATION_AUDIT.md`、`RELEASE-QA-REPORT.md` 共 74 处引用已按映射换成新 SHA。
  上游基线 `cd02a9e`、Soar 8.0 仓库头 `a757238` 等非本仓库提交不在替换范围。
- `NOTICE.md`、`licenses/THIRD-PARTY-NOTICES.md`、`PUBLICATION_AUDIT.md` 补记分发包侧 JavaFX 的替换事实，
  以及 v7.1.2 Release 资产内仍是 Oracle 版的现状（当日稍晚资产已替换，见下节）。
- **仓库已转为公开**（`gh repo edit --visibility public`，实测 `visibility=PUBLIC`、`isPrivate=false`）。
  公开后复核：已重写的旧提交仍可按完整 40 位 SHA 直连获取（未登录也能 fetch），
  资产内 Oracle 版 `jfxrt-8.jar` 当时仍可下载；前者记为 C11，后者已于当日随资产替换消除（C12、D-13）。

### 发布（v7.1.2 Release 资产替换）

- **把 v7.1.2 的 Release 资产换成新包**（维护者在三种方案中选了「替换」）：
  删掉旧的 `SoarClient-7.1.2-Lite.zip`（64149131 B / `9cd7f757…`），
  上传新包 **67052131 B / SHA-256 `aba71510832eca07d0ac45efa8b3df3fa555e37bb82adc4e69ee303768a9d386`**（182 条目），
  再用 `gh release edit --notes-file` 把正文里的校验段同步成新哈希。
  远端复核：`gh release view --json assets` 返回 67052131 B 与同一个 sha256。
- **新包解决两件对外可见的事**：安装器含 OptiFine 检测与引导（14445 B / 417 行），
  包内 `jfxrt-8.jar` 是 Zulu 版（9150720 B / `d7050c5e…`），jar 为 `e3fddca6…`（30307292 B）。
- **新包端到端实测**（沙箱，目标预置 `versions/1.8.9-Other/keep.txt`）：包内 `install.bat` EXIT=0，
  OptiFine 引导完整打印、`[1/4]`~`[4/4]` 全走完、装出 48 个文件、其他版本 `keep.txt` 保留、`optifine` 文件 0 个。
- **代价如实记录**：旧包的 `9cd7f757…` 校验值正式失效，12-07 至 12-12 之间下载过的人手里文件不再对应页面数字；
  旧包字节保留在 `_rel/SoarClient-7.1.2-Lite.zip.orig-v712-20261207`。详见 `PUBLICATION_AUDIT.md` 的 D-13。

---

## 2026-12-09

### 修复（本机部署的 OptiFine 丢失）

- **部署清单补回 `soar:optifine:1.8.9`**：`versions/1.8.9-SoarClient/1.8.9-SoarClient.json` 的 `libraries`
  从 47 条恢复为 48 条（56645 → 57268 B），只增这一条，其余条目与全部顶层字段逐字不变。
  缺这条时启动器不把 `optifine-1.8.9.jar` 放进 classpath，游戏内没有高清修复，日志报
  `ClassNotFoundException: The specified class 'net.optifine.LightMap' was not found`。
  根因是 2026-12-08 制作 Lite 精简包时 `_tools/lite_strip_optifine.js` 同时删掉了部署侧与分发包的条目，
  而测试台 `_tools/uicapture_launch.bat` 硬编码了 classpath（含 OptiFine），所以历次实机验证都没暴露这个问题。
  **公开分发包 `_rel/SoarClient-7.1.2-Lite` 仍然不含 OptiFine**，与 `README.md:28-29` 的许可说明一致。
- 实机验证（`_tools/_ofverify_launch.bat`，按改后清单重建 classpath）：`[OptiFine] OptiFine_1.8.9_HD_U_M6_pre2`
  与 `Build: 20211101-204933` 均出现，`OptiFine` 计数 143，`ClassNotFoundException` 归零，`sequence complete` 为真。

### 重构（构建脚本防回归）

- **`一键构建.bat` 新增 `:optifine_hint`**：完整构建与仅部署两条流程在校验之后各检查一次版本清单里有没有
  OptiFine 条目，缺了只打 `[warn]` 并写日志，**绝不自动添加**（公开包按许可不含 OptiFine）。
  文件 54047 → 54986 B / 1446 → 1467 行，仍为 GBK 无 BOM / 全 CRLF。
  三态实测：真部署清单 `[OK]`、Lite 清单 `[warn]`、清单不存在静默跳过；
  菜单 3 真实全流程 `EXIT=0`（日志 `logs/build-20261209-003617.log`）。
- 部署 jar 因重新打包时间戳变化，sha1 由 `eb312b1a…` 变为 `de3d58dc…`（同为 30307292 B / 3322 条目）；
  **逐条目 CRC 比对 3322 vs 3322，差异 0**，代码内容完全一致。分发包 jar 与 `install.bat` 常量已同步。

### 新增（安装器 OptiFine 检测与引导）

- **`install.bat` 增加 OptiFine 检测**：装之前先判断目标是不是 1.8.9 环境，再按四条口径查 OptiFine ——
  `libraries/optifine/OptiFine/*.jar`、`libraries/soar/optifine/*.jar`、`versions/*OptiFine*`、
  以及 `<目标>/versions/1.8.9-SoarClient/1.8.9-SoarClient.json` 里有没有 `optifine`。
  查到了就打印 `[OK] 已检测到 OptiFine : <路径>` 并直接走原安装流程。
- **没查到时的引导**：打印官网地址 `https://optifine.net/downloads` 与三步做法（下载 1.8.9 HD U、
  双击 jar 点 Install 并选同一个 `.minecraft`、回来输入 `1` 重检），并明确写出
  **本安装包不含 OptiFine，本项目的服务器与 GitHub Release 也不提供其文件**。
- **重检与跳过**：输入 `1` 当场重查，最多 3 次；直接回车跳到安装本体，`SoarClient` 照常装完。
  文件 10670 → 14445 B / 325 → 417 行，仍为 GBK 无 BOM / 全 CRLF。
- 沙箱 e2e 八场景全部 `EXIT=0`：已装（三种来源）、未装跳过、空 `.minecraft`、
  传安装包自身路径后改路径、清单含条目、连续重检到上限；另有一次交互式实测——
  停在提示处现场放入 OptiFine 后按 `1`，重检成功并继续装完。
- 顺带修掉旧版就有的缺陷：`:SAMEDIR` 里 `if /i "%MC:\"=="%SRC%\"` 的反斜杠写在了变量闭合的里侧，
  cmd 报 `此时不应有 goto。` 且退出码 255，导致「传到安装包自身路径」后重问的那条路永远走不下去。
  改成 `if /i "%MC%\"=="%SRC%\"`。
- `install.bat` 不在版本库（`_rel/` 被 `.gitignore` 忽略），本次只随分发包更新；
  真实构建菜单 3 复跑 `EXIT=0`，`installer-sync` 把内嵌常量同步为 `e3fddca6…`，
  正文与 `:OFCHECK` 段未被改动（14445 B 不变）。
- 包内 `README.txt` 与 `README.en.txt` 各补一节 OptiFine 说明。

---

## 2026-12-08

### 重构（构建工具）

- **`一键构建.bat` 再重写**：旧版 35831 B / 1009 行，新版 **1446 行 / 54047 B**（SHA-256 `95cc3afb…`），
  **GBK(CP936) 无 BOM** / 全 CRLF / `setlocal DisableDelayedExpansion`（文件内 `!var!` 出现 0 次）。
  修三个实测缺陷：括号块 `set` 导致路径变量在 parse 阶段被清空；helper 调用参数未加引号，
  路径含空格时 PowerShell 失败；只读目标文件导致部署失败且回滚也失败。
  新增部署前备份 + SHA-256 比对、四路回滚、分发包无条件复制并逐项校验。
  新引入 `tools/soar-helper.ps1`（380 行 / 17684 B，无硬编码机器路径），**新克隆缺它脚本会直接退出**。
  修菜单 7 列日志被批处理解析坏、菜单 7 中文乱码、空输入死循环。
- **`install.bat` 重写**，**325 行 / 11180 B**（UTF-8，SHA-256 `574f93f5…`；当日稍后转 GBK，见下节）：自动探测 `.minecraft`
  （含 PCL `Setup.ini` 的 `LaunchFolderSelect`）、跳过安装包自身目录、`certutil` 校验 SHA1。
  修正斜杠路径会绕过「装到安装包自身」判断、最终 `xcopy` 报 `Cannot perform a cyclic copy` 的问题。
- 文档同步：`PUBLICATION_AUDIT.md` 更正旧版脚本的实测大小（早期写的 30335 B / 981 行与仓库不符，
  实际 `942c2cf` 版为 35831 B / 1009 行），新增 B-7 节记录本次工具重写与沙箱验证，
  D-1 节改为三次构建的完整证据表，并在发布判断 Q3 注明已发布资产已过时且按纪律不重建。
  `30b41c9`

### 编码（控制台乱码专项）

- **两个批处理改为 GBK(CP936) 无 BOM**：`一键构建.bat`（54047 B / 1446 行）与
  `install.bat`（10670 B / 324 行，正文固定；其中内嵌的 40 位 jar SHA-1 常量由每次构建自动同步，
  故该文件整体 SHA-256 随构建变化，最近一次为 `f90d8bf1…`，对应常量 `eb312b1a…`）。此前存成 UTF-8 无 BOM，中文 Windows 的 cmd（CP936）
  按字节直出，所有中文都变乱码，命令行参数里的中文路径也跟着解析失败。
  转换后 GBK 解码与 UTF-8 原文逐字符相同，U+FFFD 计数 0，CRLF 行数不变。
- **看日志改为自动识别编码**：`tools/soar-helper.ps1` 新增 `tail` 动作。构建日志在换编码前
  是 UTF-8、换编码后是 GBK，`Get-Content -Encoding Default` 两边都会错一边。
  helper 按 BOM → 严格 UTF-8 → CP936 的顺序解码，再按 `[Console]::OutputEncoding` 的代码页
  编码输出，cp936 与 cp65001 两种控制台实测都正常（GBK 样本日志与真实 UTF-8 日志各验一遍）。
- 文档同步：`README.md`、`README.en.md` 与分发包内 `README.txt`、`README.en.txt`
  各加一段「脚本按 GBK 保存，改脚本请存 ANSI/GBK，不要存 UTF-8」。

### 验证

- 沙箱真跑（假 `.minecraft`、假分发包、路径故意含 `!` 与空格）：菜单 0/2/3/4/5/9 全通过；
  回滚四场景（有备份 / 原本无 jar / 备份丢失 / 备份被篡改）全部符合预期；
  `install.bat` 五场景（正斜杠路径 / 环境变量 / 安装包自身 / 不存在路径 / 尾斜杠）全部符合预期。
- 真实全流程两次 `EXIT=0`，最后一次部署 jar `919b1881…` / 30307292 B / 3322 条目，
  与部署侧版本清单、分发包 jar、分发包清单、`install.bat` 内常量五处哈希一致。
- `install.bat` 粘贴形态实测（沙箱目标目录 `e 粘贴 cn`，名含中文与空格）：用 `AttachConsole` +
  `WriteConsoleInputW` 一次性整串投递 KEY_EVENT 模拟粘贴，五种形态（纯路径 46 字符 / 带引号 48 /
  尾反斜杠 47 / 尾 CRLF 48 / 引号+CRLF 50）全部 `EXIT=0`，落盘齐全，预置的其它版本 `keep.txt` 保留。
  真实 `Ctrl+V` 的触发链路未实测：本会话 `SetForegroundWindow` 恒 `False`，`SendInput`、`WM_PASTE`、
  `WM_KEYDOWN` 三条路均返回成功但无效，详见 `PUBLICATION_AUDIT.md` D-8-b。

---

## 2026-12-07

### 文档

- 重写 `README.md`：加入一键构建的六项配置说明、相对上游的真实改动统计（按 `git diff -M -w`
  口径）、与 Soar 8.0 的关系说明、已知限制。
- 新增 `FEATURE-COMPARISON.md`：三方对照（上游 `cd02a9e` / 本项目 / Soar 8.0 `a757238`），
  并逐文件比对双方同名的 5 个模组。
- 重写 `PUBLICATION_AUDIT.md`，把「源码公开」与「JAR 分发」拆成两个独立结论。
- 新增本文件 `CHANGELOG.md`。

---

## 2026-12-06

### 修复（三个用户报告的 Bug）

- **进世界后实体冻结、抽搐、玩家不能移动（P0）**。
  根因是 `injection/mixin/mixins/world/MixinWorld.java` 的
  `@ModifyVariable(method = "updateEntityWithOptionalForce", at = @At("HEAD"), argsOnly = true)`
  把 `isForced` 改成 `isForced && !isRemote`。客户端世界 `WorldClient` 恒以 `isRemote = true`
  构造，于是所有实体的 `isForced` 被清成 `false`，`World.updateEntityWithOptionalForce`
  跳过 tick 递增与位置更新，只同步上一帧位置 —— 表现为原地抽搐。
  这个注入在上游本来就处于「apply failed」状态（`0 succeeded`），是审计提交把它改成
  `HEAD` 后才第一次真正生效，因此是回归。
  处理：整块删除该注入。
  `d63a4b9`

- **饱和度设置退出重进后数值不一致（P1）**。
  根因是 `management/mods/impl/ColorSaturationMod.java` 的 `onShader` 在窗口尺寸变化时
  重建 `ShaderGroup`，重建后把 `prevHue/prevSaturation/prevBrightness/prevContrast`
  同步成当前值，紧接着的 `if (prev* != *)` 恒为假，新 group 的 uniform 从不下发，
  实际渲染用的是 `colorsaturation.fsh` 里的默认值 0.8。
  处理：加 `uniformsDirty` 标志，重建后置 `true`，判断改为
  `if (uniformsDirty || prev* != *)`。
  `d05bab0`

- **HUD 靠边与窗口缩放错位（P1）**。四个原因叠加：
  1. 锚点 `anchorRight / anchorBottom / anchorGapX / anchorGapY` 只存在内存里，不写进 profile；
  2. 重新锚定只由 `setWidth / setHeight / setScale` 触发，HUD 未绘制时缩放窗口无人处理；
  3. `EventUpdateFramebufferSize` 全仓零监听者；
  4. `ProfileManager` 保存时写 `getWidth()`（已乘 scale），加载时又 `setWidth + setScale`，
     每次重启宽高按 `scale²` 膨胀；
  5. `MixinMinecraft.preRun` 把 displayWidth/Height 伪抬到 ≥1100x630，与真实窗口不符。
  处理：`HUDMod` 增加 `getRawWidth / getRawHeight / applyAnchor / onScreenResized / restoreAnchor`
  与锚点 getter；`ProfileManager` 改存 `WidthRaw / HeightRaw / Anchor*` 并对旧档除以 scale 反算；
  `SoarHandler` 监听 `EventUpdateFramebufferSize` 遍历 `getHudMods()` 调 `onScreenResized()`；
  删除 `MixinMinecraft.preRun`。顺带修 `GuiEditHUD` 的 `findFirst().get()` 无保护、
  滚轮条件写反（`if (dWheel > 1)` / `if (dWheel < 1)` 重复命中）、调试残留 `println`。
  `48d6302`

### 重构

- **一键构建脚本重写**（`一键构建.bat`，实测 `git show 942c2cf:一键构建.bat` 为 35831 B / 1009 行 / CRLF）。
  六项配置：`SOAR_JDK8`、`SOAR_MC_DIR`、`SOAR_VERSION`、`SOAR_LIB_NAME`、`SOAR_LIB_VERSION`、
  `SOAR_PKG`，环境变量优先于 `build-config.ini`。首次运行自动生成配置文件和 `logs/`。
  菜单 0-7：完整构建部署 / 仅构建 / 仅部署 / 清理缓存 / 检查环境 / 改配置 / 看日志。
  环境检测覆盖 JDK8（实测 `javac` 与 `java -version`）、gradlew、`libs/`、`.minecraft`、
  版本清单、写权限。部署后校验大小、条目数、`mixins.soar.json`、`LICENSE`、sha1。
  失败给恢复提示。日志记录 Git SHA、Java 版本、产物 SHA-256。
  `SOAR_BUILD_ACTION` 支持无人值守。
  `942c2cf`

### 移除

- **Mechvibes 键盘/鼠标音效功能整体删除**。
  原音色包为 `Personal use only`，不可再分发（证据见 `NOTICE.md` 4.1 节）。
  删除范围：`MechvibesMod.java`、`management/mods/impl/mechibes/SoundKey.java`、
  `ModManager` 中的模块注册、`ModIcons` 图标映射、`TranslateText` 13 个常量、
  三份语言包 14 个键、`assets/minecraft/soar/mechvibes/` 下 78 个 wav。
  共用件保留（`Sound` 仍被 `KillSoundsMod` 使用，`MaterialIcons.KEYBOARD` 多处共用）。
  `1dc90ad`

### 功能

- **模组菜单首页右上角「更新日志」卡片改为音乐播放面板**。
  复用现有 `DangoMusicApi` / `MusicManager`，沿用 ModMenuTheme 视觉，
  无播放器与无歌曲时显示空状态，不挤压左侧列表。版本胶囊改为打开更新日志悬浮窗的入口。
  `182ad69`

### 测试

- `debug/UiCapture.java` 增加首页两处点击探针（音乐卡、版本胶囊），
  实测音乐卡跳转正确、版本胶囊打开更新日志悬浮窗正确。
  `88ea9f4`

---

## 2026-12-05

### 导入

- 以 SoarClient-Custom 分支形式导入 Legacy-SoarClient `cd02a9e`，补充衍生声明。
  `ccf27ee`

### 修复

- 五个整类回滚的 Mixin 修到 0 条 `Mixin apply failed`：
  `MixinWorld` 删死注入、`MixinSoundManager` 改重定向 `Map.keySet()`、
  `MixinRenderGlobal` 改 `@ModifyVariable(STORE)`、`MixinRenderItem` 补 `@Final`、
  `MixinBlockModelRenderer` 整删。
- `libs/jfxrt.jar` 从 Oracle 专有构建换成 Azul Zulu FX 构建（GPL-2.0 + Classpath Exception），
  仓库内 `ORACLE PROPRIETARY` 头计数归零。
- 统一两个构建产物的许可布局：根目录 `LICENSE` + `NOTICE.md`，
  `META-INF/licenses/` 放第三方全文。
- 删除 `HitFX` 模块，隔离发布 jar。
  `a93faf2`、`cddcdbc`

### 清理

- 删除零引用的 `libs/jcef.jar`、`libs/jfxswt.jar`、`libs/Java-WebSocket-1.5.4.jar`、
  `libs/slf4j-api-2.0.7.jar`（`libs/` 从 11 个 jar 减到 7 个）。
- 删除 19 个无引用资源（fogblur 三件套、`logo.png`、`microsoft-background.png`、
  11 张 hypixel 图标等，共 293225 B）。
  `5f62164`

### 文档

- 新增发布前审计报告，记录许可证取证与构建验证。
  `515383b`
- 补齐资产出处取证与 Mechvibes 音色包许可结论。
  `35475e4`、`a3fb7b9`、`c3fef29`

---

## 与 Soar 8.0 的关系

本项目**没有复制** Soar 8.0 的任何源码。8.0 是 MIT 许可的 1.21.4 客户端，本项目是
LGPL-3.0 的 1.8.9 客户端，渲染栈（NanoVG vs Skia）、事件系统（`EventTarget` vs
`EventBus.EventListener<T>`）、模组基类都不同，代码无法直接搬运。

但**有 5 个功能的创意来自 8.0**：`SnapTapMod`、`JumpResetIndicatorMod`、`NoJumpDelayMod`、
`PitchDisplayMod`、`YawDisplayMod`。做法是反编译 8.0 看到效果，再按 1.8.9 的架构重新实现。
创意不受版权保护，代码为本项目自写，此处如实标注来源。

逐文件比对与判定依据见 `FEATURE-COMPARISON.md`。
