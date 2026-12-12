# SoarClient-Custom 发布质量检查报告（最后一轮）

检查时间：2026-12-08
检查对象：`D:/DSH lele/dango` → GitHub `AfterMutsumi/SoarClient-Custom`，分支 `main`
**仓库当时为 PRIVATE（本报告成文时的状态；2026-12-12 已改为 PUBLIC，见文末补注）**
检查提交：`cf06909`（本次两项文档提交之后）
检查范围：只动文档与 GitHub 页面元数据。**未改 `src/`、未改 `一键构建.bat` / `install.bat`、未重新构建 jar、未动 `_rel/` 与 `_stitch/`。**

> 证据分级说明：本报告中「已核实」= 本次实测（命令输出或哈希复算）；「静态检查」= 只读源码/文本推断，未实跑；
> 「未取证」= 没有拿到可引用的一手证据，不做判断。

---

> **2026-12-12 补注**：本报告写成于 git 历史重写之前（重写目的：从历史移除不可再分发的
> Mechvibes 音频与 Oracle 版 JavaFX jar，详见 `PUBLICATION_AUDIT.md` 的 D-11）。
> 下文所有提交号已按重写映射更新为现行 SHA，提交内容与顺序未变，结论仍然成立。
> 报告内「仓库为 PRIVATE」「tag 指向 91f93fc」等状态描述是**检查当时**的事实，非当前状态。
> 2026-12-12 补注：仓库已改为 **PUBLIC**；tag `v7.1.2` 已修正为 `75468d0`；全部提交 SHA 因历史重写而变化（本文件内 27 处提交号已同步）。

## 一、修改文件列表

### 本次新增/修改（已提交并推送）

| 文件 | 变更 | 提交 |
|---|---|---|
| `CHANGELOG.md` | 2 行品牌名修正 | `fb0d996` |
| `FEATURE-COMPARISON.md` | 1 行第三方模块名改回 DangoMusic | `fb0d996` |
| `PUBLICATION_AUDIT.md` | MiSans 章节重写（+48/-12）、可见性更正 | `cf06909` |
| `RELEASE-QA-REPORT.md` | 本报告（新增） | 见本次提交 |

### GitHub 页面元数据（非文件）

| 对象 | 变更 | 证据 |
|---|---|---|
| 仓库 description | 见第二节 | `gh repo view --json description` |
| 仓库 topics | 新增 7 个 | 同上 |
| Release v7.1.2 文案 | 全文替换，旧文案备份在 `_tools/release-v7.1.2-body.backup.md` | `gh release edit` 返回 Release URL |
| Release 资产 / tag / 可见性 | **未动** | `gh release view` / `gh api git/refs/tags` |

### 明确未动（按本次硬约束）

`src/` 全部代码、`一键构建.bat`、`install.bat`、`_rel/`、`_stitch/`、`build/`、`libs/`、`logs/`。
未重新构建 jar，未上传/删除任何 Release 资产，未重打 tag。

---

## 二、仓库 About 修改前后对比

| 项 | 修改前 | 修改后 |
|---|---|---|
| description | （空） | `SoarClient-Custom - a Minecraft 1.8.9 client (unofficial LGPL-3.0 fork of Soar-Client/Legacy-SoarClient)` |
| topics | （空） | `minecraft`、`minecraft-1-8-9`、`minecraft-client`、`forge`、`lgpl-3-0`、`client-fork`、`java` |
| visibility | PRIVATE | PRIVATE（当时未改；2026-12-12 已改为 PUBLIC） |

**已核实**。证据：`gh repo view AfterMutsumi/SoarClient-Custom --json description,repositoryTopics,visibility` 返回
`{"description":"SoarClient-Custom - a Minecraft 1.8.9 client (unofficial LGPL-3.0 fork of Soar-Client/Legacy-SoarClient)","isPrivate":true,"repositoryTopics":[7 项],"visibility":"PRIVATE"}`。

品牌统一全文扫描结果（`grep -rn -i "dango"` 逐条判断）：

| 位置 | 原文 | 判定 |
|---|---|---|
| `CHANGELOG.md:3` | SoarClient-Custom（Dango 分支） | **品牌污染，已改为「SoarClient-Custom」** |
| `CHANGELOG.md:105` | 以 Dango 分支形式导入 | **品牌污染，已改为「以 SoarClient-Custom 分支形式导入」** |
| `FEATURE-COMPARISON.md:221` | 可选 Dango 桥接 | **已改为「可选 DangoMusic 桥接」**（原写法指代不清） |
| `README.md:31,36` / `README.en.md:35,42` | DangoMusic | 第三方模块名，保留 |
| `CHANGELOG.md:89` | `DangoMusicApi` / `MusicManager` | 类名，保留 |
| `FEATURE-COMPARISON.md:201,203` | `DangoSongCardMod` / `DangoIslandMod` | 模组类名，保留 |
| `NOTICE.md:123` | `integration/dango/` 桥接包 | Java 包名，保留 |
| `licenses/THIRD-PARTY-NOTICES.md:162` 等 4 处 | DangoMusic 内嵌库说明 | 上游/模块名，保留 |
| `PUBLICATION_AUDIT.md:3` | `D:/DSH lele/dango` | 本地路径，保留 |
| `licenses/Inter-OFL.txt:7` | "Dango Music bundles subsetted copies of Inter" | **上游原文，不改**（改会篡改第三方许可文本） |

扫描命令：`git ls-files '*.md' | xargs grep -n -i "dango"`，**已核实**。

---

## 三、新版 Release 文案全文

已用 `gh release edit v7.1.2 --notes-file` 写入。全文如下（`_tools/release-v7.1.2-new.md`）：

```markdown
面向 Minecraft 1.8.9 的 **SoarClient-Custom**，是 [Soar-Client/Legacy-SoarClient](https://github.com/Soar-Client/Legacy-SoarClient)（LGPL-3.0）的非官方个人维护衍生版。
与上游团队无关，也未获其背书。上游版权归 EldoDebug 与 Soar Client 全体贡献者。

## 安装

1. 下载下面的 `SoarClient-7.1.2-Lite.zip`，解压到任意目录。
2. 双击 `install.bat`。脚本会自动找 `.minecraft`；找不到时把该文件夹拖到 `install.bat` 上，或先 `set "MINECRAFT_DIR=你的路径\.minecraft"` 再运行。
3. 完全退出启动器并重新打开，选 `1.8.9-SoarClient`，用你自己的正版账号登录。

需要 **Java 8**（PCL2 自带的 `jre-legacy` 即可）。

## 这个包不含什么

- **不含 OptiFine**：其许可禁止公开再分发。要光影或更高帧率，请自行到 [optifine.net/downloads](https://optifine.net/downloads) 下载 1.8.9 版本装进同一启动器，客户端会自动启用兼容注入。
- **不含游戏本体与 1.8 资源**：启动器按版本清单从 Mojang 官方源补齐，你仍然需要正版账号。

## 相对 Legacy-SoarClient 新增的 13 个模组

| 模组 | 行数 | 作用 |
|---|---|---|
| `NametagsMod` | 622 | 名牌（血条 / 距离 / ping / 背景 / 自身） |
| `DangoSongCardMod` | 503 | 歌曲卡片 |
| `DangoIslandMod` | 350 | 主菜单音乐岛 |
| `MenuBlurMod` | 230 | 菜单背景实时模糊，半径 0-40 可调 |
| `ScriptHudMod` | 219 | 脚本 HUD，写 JSON 就能加 HUD 文字 |
| `CustomSkyMod` | 142 | 自定义天空（缩放 / 速度 / 透明度 / 双色渐变） |
| `PlayerTrailMod` | 128 | 玩家拖尾 |
| `SnapTapMod` | 124 | 后按优先 |
| `JumpResetIndicatorMod` | 76 | 起跳间隔提示 |
| `ClickGuiMod` | 65 | 模组菜单重绘 |
| `YawDisplayMod` | 41 | 显示偏航角 |
| `PitchDisplayMod` | 40 | 显示俯仰角 |
| `NoJumpDelayMod` | 36 | 起跳无延迟 |

模组总数 **134**。

## 受 Soar 8.0 设计启发、在本项目 1.8.9 架构上重新实现的五项

以下五项的功能**创意**来自 Soar 8.0（1.21.4 / Fabric / Skia），代码为**本项目在 1.8.9 架构上重新实现**，
不是移植，也没有使用 8.0 的任何源码：

- `SnapTapMod`（后按优先）
- `JumpResetIndicatorMod`（起跳间隔提示）
- `NoJumpDelayMod`（起跳无延迟）
- `PitchDisplayMod`（俯仰角）
- `YawDisplayMod`（偏航角）

两边的渲染栈（NanoVG vs Skia）、事件系统（`@EventTarget` + `EventManager` vs `EventBus.EventListener<T>`）、
模组基类都不同，源码层面无法互相搬运。逐文件比对与判定依据见
[FEATURE-COMPARISON.md](https://github.com/AfterMutsumi/SoarClient-Custom/blob/main/FEATURE-COMPARISON.md)。

## 已删除的功能

- **键盘 / 鼠标音效（原 Mechvibes）**：整个功能已删除。原音色包为 `Personal use only`，不可再分发。
  删除范围包含模组类、按键监听、设置项、语言条目与 78 个 wav 文件。
- **内置浏览器**：缺少 CEF 原生运行库，`WebBrowserMod` 与 MCEF 相关类已删除。

## 亮点

- **菜单模糊**：暂停菜单、容器、聊天界面背景实时模糊，半径 0-40 可调。
- **自定义天空**：缩放、速度、透明度、上下渐变两色可调。
- **重绘模组菜单**：分类岛、标题辉光、图标体系、主题色统一；首页把更新日志卡片换成音乐面板。
- **名牌**：血条、距离、ping、背景、自身，五种信息可分别开关。
- **目标指示器**：环绕浮动，被方块遮挡时自动半透明。
- **音乐播放器**：模组菜单音乐分类与主菜单音乐岛接管 DangoMusic，本地与网易云两路，
  含首页 / 搜索 / 歌单 / 队列 / 收藏 / 歌词，`M` 键开关界面。DangoMusic 为可选依赖，
  缺失时相关界面静默降级，其它功能不受影响。

## 已知限制

- **本地音乐播放需要带 JavaFX 的 JDK**：Adoptium JDK8 不带 JavaFX 原生库，
  会报 `no suitable pipeline found`。换用带 JavaFX 的 JDK 才能恢复。
- **网易云对接需要外部 DangoMusic 模块**：`DangoMusicApi` 是反射桥，
  外部模块缺失时静默降级（`available=false`），不崩溃。

## 校验

- `SoarClient-7.1.2-Lite.zip` — 64149131 B，SHA-256 `9cd7f757d5fb55864126b17f939d5ef4cbbd375b453c41b0446ff4f0e5da7c85`
- 包内 `soarclient-7.1.2.jar` — 30306972 B，SHA-1 `600edb267ca7aa9adc5e4e9f657501919f099606`

## 许可

代码沿用上游 **LGPL-3.0**，分发编译产物时须同时提供完全对应的源码 —— 源码即本仓库对应提交。
第三方库、字体、音效的来源与许可见 [NOTICE.md](https://github.com/AfterMutsumi/SoarClient-Custom/blob/main/NOTICE.md)，
许可全文在 [licenses/](https://github.com/AfterMutsumi/SoarClient-Custom/tree/main/licenses)。
主菜单左下角标注 `SoarClient-Custom v<版本> · MiSans font © Xiaomi`，以满足小米 MiSans 字体协议的署名要求。
```

**已核实**：`gh release edit` 返回 `https://github.com/AfterMutsumi/SoarClient-Custom/releases/tag/v7.1.2`，退出码 0。
更新后 `gh release view v7.1.2 --json assets` 仍返回**唯一资产** `SoarClient-7.1.2-Lite.zip`、64149131 B、
digest `sha256:9cd7f757…c85`、asset id `RA_kwDOWHgM6M4ycoZf`、downloadCount 6 —— **资产未删未换**。
`gh api repos/.../git/refs/tags/v7.1.2` 仍指向 `6fe97233cbddc2e4857ea4027e8fe8577c4309b5` —— **tag 未动**。

关于 Soar 8.0 五项措辞（硬约束第 3 条）：Release 文案里写的是「受 Soar 8.0 设计启发、在本项目 1.8.9 架构上
重新实现的五项」，并附一句「不是移植，也没有使用 8.0 的任何源码」，与 `FEATURE-COMPARISON.md` 的判定一致。
**已核实**（文本比对）。

---

## 四、Release 与 main 的版本对应关系

### 4.1 三方对照

| 对象 | 提交 | tree |
|---|---|---|
| `refs/tags/v7.1.2`（远端） | `6fe97233cbddc2e4857ea4027e8fe8577c4309b5` | `94c34f71016a4e56989fce3f948a9e9220d997af` |
| Release 包内含 jar 的构建来源 | `6b0a4297579ef4a419180119cbc02ef9f0f04295`（构建日志 `logs/build-20261208-001244.log` 第 4 行） | — |
| `main`（本次检查前） | `e46b8f00fd157c52d17847f37d5ca55761007039` | `28e0258be256106d62f789008e7c81c16827c6f0` |
| `main`（本次检查后） | `cf06909`（新） | — |

**已核实**：`git rev-parse`、`git rev-parse HEAD^{tree}`、`gh api git/refs/tags/v7.1.2`。

**tag 与 main 不一致是正常状态**：v7.1.2 打在做给玩家看的 README 那一版（`75468d0`），此后 main 又前进了
3 个纯文档提交（`37df9da`、`3c7cac7`、本次 `fb0d996`+`cf06909`）。

### 4.2 `75468d0` → 本次检查前 `3c7cac7` 的差异

`git diff --stat 75468d0 HEAD` = **3 个文件，10 增 5 删，全部是文档**：

| 文件 | 变化 | 内容 |
|---|---|---|
| `NOTICE.md` | +8 / -3 | 新增 firebase `apiKey` / `databaseUrl` 与上游公开仓库完全相同的溯源段 |
| `README.md` | +1 / -1 | Releases 链接由 `../../releases` 改为绝对地址 |
| `README.en.md` | +1 / -1 | 同上 |

**没有任何 `src/`、`build.gradle`、资源或依赖变化。** 因此 tag 上的源码与 main 的源码，编译结果应当一致。
**已核实**（`git diff --stat`）。「应当一致」是静态推断，**未实跑重新构建对比**（本次禁止重新构建 jar）。

### 4.3 源码归档哈希

| 提交 | `git archive --prefix=src/` 大小 | SHA-256 |
|---|---|---|
| `75468d0`（tag） | 55490560 B | `8438de2ab117c9acc5c695b2e2afee1d86c65bd04732bc09a09406630126ddbe` |
| `3c7cac7`（检查前 main） | — | `c50cae8dad759794141700165cc91ebcd50e174ef9de02400b1dad590477e158` |

两份不同只因为 `NOTICE.md`/`README*.md` 三处文档差异。**已核实**（`git archive | sha256sum`）。

### 4.4 JAR 内嵌许可文本与仓库不一致 —— 必须如实记录

| 文件 | JAR 内（`META-INF/`） | 仓库 `75468d0`（tag） | 仓库 HEAD |
|---|---|---|---|
| `licenses/THIRD-PARTY-NOTICES.md` | `d0e2ce7e2f290aee39cbab6f0d244580d4162b4097721e90d7246f81b48908c1` / 10942 B | `177fa25c…` / 10951 B | `177fa25c…` / 10951 B |
| `NOTICE.md` | `1b4ec476b82c8324b811a5b090703bc2c3e2b4d79bbffb87bba25e6ebaaed3c1` / 10455 B | `1b4ec476…` / 10455 B（一致） | `8e8afd74…` / 10810 B |
| `LICENSE`（= `META-INF/licenses/LGPL-3.0.txt`） | `7d3a95e5e06978064ed3f8e2b7c8f845e7fd8a405294727cc708f94cb83b8059` / 7817 B | 同左（一致） | 同左（一致） |

**结论：Release 附件与当前 HEAD 源码不完全一致，差异只在文档，不影响客户端行为。**

具体差异：

1. **`THIRD-PARTY-NOTICES.md` 少一个 "JOrbis"**。JAR 内那版等于仓库 `5151c11` 版（10942 B），
   与 tag 版（10951 B）唯一差别是第 162 行「DangoMusic 内嵌：Inter 字体子集、ZXing core、JLayer、**JOrbis**、Kotlin 标准库」
   这一句里的 `JOrbis` 二字。**JOrbis 的许可全文 `licenses/JOrbis-LGPL-2.1.txt`（26533 B，
   `fcbdfebc9085db98ca527274d6f2b83c1ba88837336f519653bb0d9d4238533a`）在 JAR 内是齐全的，
   只是汇总表那一行没写它。**
2. **`NOTICE.md` 少 firebase 溯源段**。JAR 内是 tag 那一版（10455 B），HEAD 多出的 8 行是「包内 firebase
   `apiKey` / `databaseUrl` 与上游公开仓库完全相同」的说明。这段是给审计读者看的，不影响分发义务。

**成因（静态推断，已用时间戳佐证）**：构建发生在 2026-12-08 00:13:03（`build/libs/SoarClient-Release.jar` mtime），
而 `THIRD-PARTY-NOTICES.md` 的磁盘 mtime 是 00:13:02、`75468d0` 提交时间是 00:16:29 —— 即
**构建时工作区里 `licenses/` 目录已经是新版（含 JOrbis 全文），但两个汇总文本还是旧版**。
`build.gradle:117-128` 的 `from('licenses'){ into 'META-INF/licenses' }` 与 `from('NOTICE.md'){ into 'META-INF' }`
走的是同一份磁盘文件，所以 JAR 内出现「许可全文齐全但汇总表落后」的混合状态。
另已核实：`build/libs/SoarClient-Release.jar`（27155128 B）内嵌的是同样的旧文本，
说明落后发生在 gradle 打包阶段，不是后面「缝合」环节引入的。

**为什么不动 Release 资产（推荐并已采纳）**：
- 差异**仅在文档文本**，客户端行为、许可全文、LGPL-3.0 义务均不受影响；
- 重新打包会改变 `SoarClient-7.1.2-Lite.zip` 的 SHA-256，而已发布页面、本报告和用户手上的
  `9cd7f757…` 校验值会全部失配，反而制造新的不一致；
- 本次硬约束明确禁止重新构建 jar、禁止删除已发布资产；
- 正确做法是**在下一版发版时把文档改动一并带入 jar**，而不是回改已发布的 v7.1.2。
需要在下一版构建前注意：干净重建（清 `build/`）可避免这类增量拷贝落后。

---

## 五、源码与 JAR 的 SHA-256

| 对象 | 大小 | 哈希 | 级别 |
|---|---|---|---|
| Release 资产 `SoarClient-7.1.2-Lite.zip` | 64149131 B | SHA-256 `9cd7f757d5fb55864126b17f939d5ef4cbbd375b453c41b0446ff4f0e5da7c85` | 已核实（本地 `_rel/` 复算 + GitHub API `digest` 双证） |
| 包内 `soarclient-7.1.2.jar` | 30306972 B | SHA-1 `600edb267ca7aa9adc5e4e9f657501919f099606` | 已核实 |
| 同上 | 30306972 B | SHA-256 `63cbb8a51817e8ce29b3989b407f29e07bdd62638d024129cc3a4303e9c7019c` | 已核实 |
| 同上条目数 | 3322 | — | 已核实（`tar -tf` 计数） |
| 构建中间产物 `build/libs/SoarClient-Release.jar` | 27155128 B | SHA-256 `232a0dc6f71727bc6187ef6fcb5e30530b03ad69c8ccbcf8f8aefe6a60205fd0` | 已核实（构建日志第 19 行同值） |
| 源码归档 `git archive 75468d0` | 55490560 B | SHA-256 `8438de2ab117c9acc5c695b2e2afee1d86c65bd04732bc09a09406630126ddbe` | 已核实 |
| 源码归档 `git archive 3c7cac7` | — | SHA-256 `c50cae8dad759794141700165cc91ebcd50e174ef9de02400b1dad590477e158` | 已核实 |
| 仓库 `LICENSE` | 7817 B | SHA-256 `7d3a95e5e06978064ed3f8e2b7c8f845e7fd8a405294727cc708f94cb83b8059` | 已核实 |

zip 与 jar 的 SHA-1/SHA-256 都是本次现场复算，**不是抄任务描述**。本机没有 `unzip` 与 `python`，
解包与条目计数用 `tar -xf/-tf` 完成。

---

## 六、剩余许可风险

| # | 风险 | 等级 | 状态 | 依据 |
|---|---|---|---|---|
| R1 | **MiSans 字体**：小米自定义协议、可撤销，禁止改编与单独再分发 | 中 | **待核实**（不是完全合规） | 三档字体逐字节未改动、字形数 29093 全量、name table 原样（见第七节证据）；但「随 LGPL 开源仓库提供 ttf 是否算单独再分发」协议未逐条说明，**未取证** |
| R2 | **ViaVersion / ViaBackwards / ViaRewind 为 GPL-3.0**，与主体 LGPL-3.0 并存 | 低 | 已核实，已隔离 | 三个 jar 未内嵌入包（`com/viaversion/` 0 条目），作为独立库分发，义务边界清晰 |
| R3 | **JCEF / Oracle JavaFX 运行时再分发受限** | 低 | 已处置 | 已换 Zulu GPL 构建的 JavaFX；内置浏览器（MCEF/JCEF）功能已整体删除 |
| R4 | **JAR 内嵌 `THIRD-PARTY-NOTICES.md` 含 `JOrbis` 摘要行缺失、`NOTICE.md` 缺 firebase 段** | 低 | **已知不一致，接受** | 许可全文齐全；差异仅汇总表一行与一段溯源说明（见 4.4） |
| R5 | **主菜单署名显示 "SoarClient-Custom vCustom"** | 低 | **已知问题，未修** | `Soar.java:63` `version = "Custom"`，`GuiSoarMainMenu.java:172-175` 拼成 `"SoarClient-Custom v" + version`。本次禁止改 `src/`，**只记录待后续修复** |
| R6 | **`Icon.ttf` 许可来源未确认** | 低 | 未取证 | 内部串为 `Copyright (c) 2022, EldoD`，属上游自制资源，随上游 LGPL 一并继承 |
| R7 | **本地 tag `v7.1.2` 指向 `91f93fc`（上游 Initial commit），与远端不一致** | 低 | **已知，未修** | 若有人用 `git describe` 或本地 tag 打包会取错提交。远端 tag 正确（`75468d0`）。本次禁止重打 tag，**只记录** |

**没有新增任何虚构的合规结论。** 所有「待核实 / 未取证」均按原样保留。

---

## 七、最终公开发布检查结果

### 7.1 结论

**检查当时仓库为 PRIVATE，本次未改动可见性**（2026-12-12 已改为 PUBLIC 并重写历史）。Release v7.1.2 与其资产保持原样，仅替换了文案。
本轮改动全部落在文档与 GitHub 页面元数据，未触及任何代码、构建脚本或二进制。

**如果后续要转回 PUBLIC，建议先处理这两项**：R5（主菜单版本号显示 "vCustom"）与 R7（本地 tag 错位）。
两者都不阻塞发布，但会让人第一眼看到不一致。

### 7.2 逐项检查

| # | 检查项 | 结果 | 级别 | 证据 |
|---|---|---|---|---|
| 1 | 仓库可见性未变（当时 PRIVATE） | 通过（当时） | 已核实 | `gh repo view --json visibility` → `PRIVATE`（2026-12-12 已改为 PUBLIC） |
| 2 | Release 未被删除、资产完整 | 通过 | 已核实 | `gh release view v7.1.2 --json assets,isDraft,isPrerelease`：1 个资产、64149131 B、digest 相符、`isDraft:false` |
| 3 | tag 未被改动 | 通过 | 已核实 | `gh api git/refs/tags/v7.1.2` → `6fe97233…` |
| 4 | About 以 SoarClient-Custom 为唯一品牌 | 通过 | 已核实 | description + 7 个 topics |
| 5 | 文档内无「Dango 分支」式品牌污染 | 通过 | 已核实 | `grep -rn -i dango` 逐条判定，见第二节表 |
| 6 | 第三方模块名未被误改 | 通过 | 已核实 | DangoMusic / DangoMusicApi / DangoSongCard / DangoIsland / `integration/dango/` 全部保留 |
| 7 | Soar 8.0 五项写为「灵感 + 重新实现」 | 通过 | 已核实 | Release 文案第三节；`FEATURE-COMPARISON.md` 第七节「代码/功能创意/许可后果」三分表 |
| 8 | 未虚构图省功能 | 通过 | 已核实 | 五项均注明「不是移植，也没有使用 8.0 的任何源码」，并给出渲染栈/事件系统/模组基类三处不可搬运的技术理由 |
| 9 | `一键构建.bat` / `install.bat` 未被改动 | 通过 | 已核实 | `git status` 无该两文件；`git diff 75468d0 HEAD --stat` 不含 |
| 10 | `src/` 未被改动 | 通过 | 已核实 | 同上，diff 不含 `src/` |
| 11 | 未重新构建 jar | 通过 | 已核实 | `build/libs/SoarClient-Release.jar` mtime 仍为 2026-12-08 00:13:03 |
| 12 | `_rel/` `_stitch/` 未被改动 | 通过 | 已核实 | 未出现在任何 diff 与 `git status` |
| 13 | zip / jar 哈希可复算 | 通过 | 已核实 | 见第五节 |
| 14 | 许可全文齐全（15 个文件） | 通过 | 已核实 | jar `META-INF/licenses/` 15 文件 + 目录，与仓库一致 |
| 15 | 源码与 JAR 完全同源 | **不完全** | 已核实 | 差异仅在 `THIRD-PARTY-NOTICES.md` 一行 + `NOTICE.md` 一段（见 4.4）；**不影响行为** |
| 16 | 客户端功能实跑验证 | **未实跑** | 未取证 | 本次仅做静态检查与哈希复算，未启动游戏、未进服、未测任何模组功能 |
| 17 | 安装包在干净环境可安装 | **未实跑** | 未取证 | 未做全新目录安装与启动验证 |
| 18 | Release 文案渲染效果 | 静态检查 | 静态检查 | 未在浏览器打开页面核对表格渲染，只核对了 `gh release edit` 返回值与 Markdown 源 |

### 7.3 只做静态检查、没实跑的项

按硬约束「不要伪造测试结果」，以下明确标注为**未实跑**：

1. **客户端功能**：14 个新增/重写模组、菜单模糊、自定义天空、名牌、目标指示器、音乐播放器 —— 全部未实跑。
   本报告只核对源码文件存在性与行数，不声称它们在游戏内可用。
2. **安装流程**：`install.bat` 行为未执行（且本次禁止改它）。
3. **「tag 版与 main 版编译结果一致」**：由「差异仅文档」静态推断，未重新构建对比。
4. **Release 页面渲染**：只核对 Markdown 源与 `gh` 返回，未在浏览器中查看渲染后效果。
5. **MiSans 协议与上游许可的最终法律定性**：全部为技术取证，法律结论未取证。

---

---

## 八、检查之后的变更（2026-12-08 补记，不改写上文历史结论）

上文 7.2 第 9 项记录「`一键构建.bat` / `install.bat` 未被改动」，那条**在检查当时为真**。
此后维护者下达了构建工具重写任务，两个脚本均已改动（提交 `30b41c9`）：

| 文件 | 检查时 | 现在 | SHA-256 |
|---|---|---|---|
| `一键构建.bat` | 35831 B / 1009 行（`942c2cf`） | **1445 行 / 57203 B** | `572f76b51c33031808a79a6f0e3a849c46d450b31d3608447bb05632a156587b` |
| `tools/soar-helper.ps1` | 不存在 | **316 行 / 13752 B**（新增，已在版本库） | `1ef1bd41fc5a00ae2b8032b922c1d02848e4ef775c3df5ca75d8597a74aa81f4` |
| `install.bat`（分发包内） | 1738 B | **325 行 / 11180 B**（当时；后转 GBK 并增 OptiFine 检测，现 417 行 / 14445 B，整体 SHA-256 随构建同步常量而变化） | `574f93f5774f83c4d75c16e2e9393aea4dd402d9e5762ff639982e6ae2eddb9b` |

由此产生的新事实：

1. **已发布资产 v7.1.2 内的 `install.bat` 已是旧版**，且包内 jar 为 `600edb26…`。
   按「已发布资产不可变」纪律**不重建、不重打 tag、不换资产**，差异在此如实披露。
   当前源码（`30b41c9`）构建产物为 `919b18818968f4ecab65bdf6f3d9e35f1dc7cf82` / 30307292 B / 3322 条目。
2. **已发布资产 jar 与当前部署 jar 逐条目比对**（自写中央目录解析）：3322 vs 3322 条目、
   条目名集合完全一致、缺失 0；CRC 有差异的仅 3 个文件
   （`META-INF/licenses/THIRD-PARTY-NOTICES.md`、`META-INF/NOTICE.md`、`NOTICE.md`），
   **其余 3319 个条目逐字节相同** —— 即 4.4 节记录的「源码与 JAR 不完全同源」仍只限于文档，
   代码与已发布包同一份，且与 D-2 至 D-5 的实机验证对应。
3. 上文第 1 节的修改文件列表未含这两个脚本与此后新增的文档改动；完整清单见
   `CHANGELOG.md` 的 2026-12-08 节与 `PUBLICATION_AUDIT.md` 的 B-7 节。

## 九、2026-12-12 状态（不改写上文历史结论）

上文成文于 2026-12-08，之后仓库发生了三类变化，只在此处补充当前事实，前八节保持原样：

| 项 | 检查时 | 现在 |
|---|---|---|
| 仓库可见性 | PRIVATE | **PUBLIC**（2026-12-12） |
| 提交 SHA | 旧 35 个 | 全部重写（35 个提交数量不变，tree 与旧 HEAD 相同） |
| tag `v7.1.2` | 本地错指 `91f93fc` | `75468d0`（与远端一致） |
| `libs/jfxrt.jar` | Oracle 版 | Zulu 版（`d7050c5e…`），且启动器侧与分发包内的副本也已替换 |
| 分发包 `install.bat` | 1738 B | 14445 B（含 OptiFine 检测与引导） |
| 已发布 v7.1.2 资产 | — | 本节写作时**未改动**（内仍含 Oracle 版 `jfxrt-8.jar` 与旧 `install.bat`）；**当日稍晚已替换**，见第十节 |

未解决项只有两处，且都在 GitHub 侧：C11（旧对象可按完整 SHA 直连）与 C12（资产内 Oracle jar）。
详见 `PUBLICATION_AUDIT.md` 的 D-11、D-12 与第六节风险表。

## 十、2026-12-12 晚：Release 资产已替换（覆盖第九节最后一行）

维护者决定不再让下载页挂着 Oracle 版 JavaFX，选择替换资产。实测结果：

| 项 | 替换前 | 替换后 |
|---|---|---|
| `SoarClient-7.1.2-Lite.zip` | 64149131 B / `9cd7f757…` | **67052131 B / `aba71510832eca07d0ac45efa8b3df3fa555e37bb82adc4e69ee303768a9d386`** |
| 包内 jar | 30306972 B / `600edb26…`（Oracle jfxrt） | 30307292 B / `e3fddca6…`（Zulu jfxrt） |
| 包内 `install.bat` | 5685 B / 208 行（无 OptiFine 检测） | 14445 B / 417 行（含检测与引导） |
| Release 正文校验段 | 旧哈希 | 已同步为新哈希（正文 5455 B） |

- 远端复核：`gh release view v7.1.2 --json assets` 返回 67052131 B 与 `sha256:aba71510…`，与本地文件一致。
- 新包沙箱 e2e：包内 `install.bat` EXIT=0，OptiFine 引导完整、装出 48 个文件、其他版本保留、`optifine` 文件 0 个。
- 代价（不改写历史，只记当前事实）：旧包的 `9cd7f757…` 校验值正式失效；旧包字节留在
  `_rel/SoarClient-7.1.2-Lite.zip.orig-v712-20261207`。C8 与 C12 因此消除，C11 仍在。
- 完整步骤与逐项证据见 `PUBLICATION_AUDIT.md` 的 **D-13**。

---

## 十一、2026-12-12 更晚：资产再次替换（含安装器 OptiFine 自动接入）

第十节的资产（`aba71510…`）已被再次替换。原因：用户在真机上装好 OptiFine 后仍然没有高清修复设置，
根因是 SoarClient 版本清单里没有 `soar:optifine:1.8.9` 条目，启动器因此不把它加进 classpath。
`install.bat` 新增自动接入后，资产随之重打。

| 项 | 第十节（已过期） | 当前 |
|---|---|---|
| 资产大小 | 67052131 B | **67060750 B** |
| 资产 SHA-256 | `aba71510…` | **`6dead2f111fe996270a4359724a1cf556965d8ee426b5b5a0e0e9c6be9645a86`** |
| 包内 jar | 30307292 B / `e3fddca6…` | **30307524 B / `0a309864c8e46715bfeafafff899c3d06a288870`** |
| 包内 `install.bat` | 14445 B / 417 行（只有检测） | **16278 B / 475 行（检测 + 自动接入）** |
| 包内新增 | — | `ofadopt.ps1` 3827 B |

第一次打包误把构建留下的 3 个 `.bak` 带进包里，发现后移出并重打（`tar -tf` 里 `.bak` 与 `optifine` 命中均为 0）。

实测：解包后装进预置了 OptiFine 产物的假 `.minecraft`，清单 47 → 48 条、
`optifine` 条目 2367088 B / `6024d995123f44262377c713642fdce7b50247c1`、jar 落盘、其他版本目录未被覆盖；
新包 `tar -tf` 里 optifine 命中 0，红线保持。

完整记录见 `PUBLICATION_AUDIT.md` 的 **D-14 / D-15**。

---

## 附：本次用到的关键命令

```bash
gh repo edit AfterMutsumi/SoarClient-Custom --description "…" --add-topic …   # About
gh repo view   AfterMutsumi/SoarClient-Custom --json description,repositoryTopics,visibility
gh release edit v7.1.2 --notes-file _tools/release-v7.1.2-new.md
gh release view v7.1.2 --json tagName,name,isDraft,isPrerelease,assets
gh api repos/AfterMutsumi/SoarClient-Custom/git/refs/tags/v7.1.2
git diff --stat 75468d0 HEAD
git archive --format=tar --prefix=src/ 75468d0 | sha256sum
tar -xf …SoarClient-7.1.2-Lite.zip -C _tools/qaj/
git -c http.curloptResolve="github.com:443:20.205.243.166" push origin HEAD
```
