# SoarClient-Custom 发布前审计报告

审计对象：`D:/DSH lele/dango`（git 仓库 https://github.com/AfterMutsumi/SoarClient-Dango，当前 PRIVATE，分支 main）
审计时间：2026-12-06；构建号：一键构建产物 sha1 `06d6ed46abe6a6c52c711c21565d8b4f3ac1dd47` / 29073915 B

---

## A. 审计报告（源码公开）

| 项 | 结论 | 证据 |
|---|---|---|
| 许可继承 | 合规 | 上游 Soar-Client/Legacy-SoarClient 为 LGPL-3.0；本仓库 `LICENSE` 为 LGPL-3.0 全文 7817 B，未改动上游版权声明 |
| 衍生声明 | 合规 | `README.md` 明写「不是 Soar Client 官方发布，也没有获得上游团队的授权或背书」 |
| 第三方 jar（libs/ 7 个） | 合规 | 逐项许可见 `NOTICE.md` 与 `licenses/THIRD-PARTY-NOTICES.md`；ViaVersion/ViaBackwards/ViaRewind = GPL-3.0，全文在 `licenses/GPL-3.0.txt`。原 11 个中有 4 个零引用 jar 已按维护者裁定删除（见 B-5） |
| JavaFX（本次修复） | 合规 | `libs/jfxrt.jar` 原为 Oracle 专有（17 处 ORACLE PROPRIETARY 头），已替换为 Azul Zulu FX 8.98.0.201 构建（GPL-2.0 + Classpath Exception），全文 `licenses/GPL-2.0-CE-OpenJFX.txt`；替换后专有头计数 0。同源的 `jfxswt.jar` 零引用，已删除 |
| vendored 三包（viaversion/mp3agic/mobends） | 合规 | 105 个文件全部补版权头，覆盖率 100%（28/28、36/36、41/41） |
| 硬编码密钥 | 无 | 全 `src/main` 扫描，仅命中变量名与 `Bearer <token>` 拼接逻辑，无真实凭据 |
| 个人路径泄漏 | 无 | `grep MSS_Yee / G:/PCL / D:/Download` 在 `src/` 命中 0 |
| Eclipse launch 配置 | 已修 | 原 `C:\Users\eldod\...` 与 `C:\Users\EldoD\...` 改为 `${workspace_loc:/Client}/run`；过时的项目名 `Soar Client 1.8.9` 改为实际值 `Client` |
| 存档/账号文件 | 未入库 | `.gitignore` 排除 `saves/`、`soar/profile/`、`soar/Account.json`、`soar/menu-prefs.json` |
| 构建产物 | 未入库 | `.gitignore` 排除 `build/`、`.gradle/`、`_stitch/`、`_tools/`、`_shots/`、`*.log` |

### A-1 体积

- 提交文件 911 个，`.git` 55 MB；`src/main/java` 4.4 MB / 697 个 .java / 75257 行；`src/main/resources` 34.8 MB / 160 个文件（B-5 清理后）；`libs/` 17.8 MB / 7 个 jar。
- 最大的单文件 `libs/jfxrt.jar` 现为 9150720 B（替换后从 18211499 B 降一半），远低于 GitHub 100 MB 单文件上限，**不需要 Git LFS**。

---

## B. 修改报告（本轮实际改动）

提交 `99f54d4`，14 个文件，+422 / -95。

### B-1 五个整类回滚的 Mixin（审计前 5 条 `Mixin apply failed`，现 0 条）

根源不在本仓库代码，而在 **OptiFine 的 jar 覆盖了原版类**：`optifine-1.8.9.jar` 根目录打包 108 个混淆原版类，classpath 上排在原版 jar 之前。

| Mixin | 原失败原因 | 处理 |
|---|---|---|
| `world.MixinWorld` | `@ModifyVariable(ordinal=1)` 在 `updateEntityWithOptionalForce` 里找不到 boolean STORE（该方法只有 3 个 int 的 istore）；另有一个 `getHorizon` 重定向是**死注入**——`World.getHorizon()` 实测根本不调 `WorldProvider.getHorizon()` | 死注入整块删除 |
| `audio.MixinSoundManager` | target 写成 `SoundManager$SoundSystemStarterThread.pause`，该方法继承自 paulscode、**不在 `joined.srg` 里**，任何 remap 都解析不到 | 改为重定向 `Map.keySet()`，只暂停真正在播的声音 |
| `render.MixinRenderGlobal` | 重定向 `EnumFacing.values()`：OptiFine 的 `bfr` 里该调用点已 0 处 | 改抓 `getVisibleFacings` 的 VisGraph 构造；`@At("NEW")` 对已被加载器解析的类不可靠，最终用 `@ModifyVariable(at=@At("STORE"))` 命中 |
| `item.MixinRenderItem` | 同上（OptiFine `bjh` 里 0 处） | 删掉该重定向；顺带补 `@Final` 修掉 `@Shadow target ...::e is final but shadow is not decorated with @Final` 告警 |
| `render.MixinBlockModelRenderer` | 4 个重定向全打 `EnumFacing.values()`，OptiFine `bgf` 里 0 处 | **整个文件删除**，并从 `mixins.soar.json` 摘除 |

判断依据：OptiFine 的 `cq`（EnumFacing）自己已内建缓存（`public static final cq[] n`，`values()` 返回 `q.clone()`），所以本仓库这三处「优化」在 OptiFine 环境下**本来就是 0 收益的冗余注入**，删掉不损失任何功能。

验证：trace 级日志实测 `Mixin apply failed` **0 条 / `Mixing ... into` 96 条**（102 个 mixin 配置里其余 6 个是 client/server 侧不加载的）。

### B-2 JavaFX 换源（许可问题，非功能问题）

- 旧：`libs/jfxrt.jar` 18211499 B / sha1 `f0d06e2d...`，17 处 `ORACLE PROPRIETARY/CONFIDENTIAL`，**不可再分发**。
- 新：Azul Zulu 8.98.0.201-ca-fx-jdk8.0.514 的 `jre/lib/ext/jfxrt.jar`，9150720 B / sha1 `d7050c5e0720c9878566d2c2e28fe32f5d41291c`，专有头计数 0。同源的 `jfxswt.jar` 零引用，已删除。
- API 等价：`javap javafx.scene.media.MediaPlayer` 两版都是 152 行；6811 条目 / 75 个 `javafx/scene/media/` 类。
- **限制（如实说明）**：JavaFX 原生库（`jfxmedia.dll`、`prism_d3d.dll`、`glass.dll`、`decora_sse.dll`）只在 JDK 的 `jre/bin`，不在 jar 内。用 Adoptium JDK8 跑，新旧两个 jfxrt 都报 `Graphics Device initialization failed for : d3d, sw` 与 `Error initializing QuantumRenderer: no suitable pipeline found`。**即本地音乐播放在替换前就不可用，本次只解决许可，没修功能。** 要真能播需把 JDK 换成 Zulu FX。

### B-3 产物许可布局统一

- 问题：`gradlew build` 的产物根目录**没有** `LICENSE`（任务级 exclude 把本项目自己那份也挡了），而一键构建缝合的产物**有**——两份产物结构不一致。
- 修复：把 exclude 下移到内嵌依赖层（`configurations.embed` 在 build.gradle 里被展开**两次**，两处都要加），任务级改为显式 `from('LICENSE')` + `from('NOTICE.md')`。
- 结果：`build/libs/SoarClient-Release.jar` 根目录现在只剩 `LICENSE`(7817 B LGPL-3.0) / `NOTICE.md`(7883 B) / 两个 mixin json；`META-INF/licenses/` 13 个许可全文 + `THIRD-PARTY-NOTICES.md`。

### B-4 launch 配置

`Client_Client.launch` / `SoarClient_Client.launch` 的工作目录与项目名已改成本仓库实际值，原作者绝对路径 0 命中。

### B-5 无用依赖与无引用资源的清理（维护者裁定「没用到的直接去除」）

依赖侧：`libs/` 从 11 个 jar 减到 7 个。

| 删除项 | 体积 | 判定依据 |
|---|---|---|
| `libs/jcef.jar` | 173068 B | 源码 0 处引用；客户端 jar 1274 个 class 中 `org/cef` 命中 0 |
| `libs/jfxswt.jar` | 33905 B | 源码 0 处；`javafx/embed/swt` 命中 0 |
| `libs/Java-WebSocket-1.5.4.jar` | 139344 B | `java_websocket` 命中 0（另 7 个 jar 内部也不引用它） |
| `libs/slf4j-api-2.0.7.jar` | 63635 B | `org/slf4j` 在客户端 jar 命中 0；仅 ViaVersion/ViaBackwards/ViaRewind 的 `VelocityPlugin`、`velocity/util/LoggerWrapper` 引用，这两个类只在 Velocity 平台包内被调用，本项目不加载该平台 |

保留 `snakeyaml`：`com/viaversion/viaversion/util/Config` → `compatibility/Yaml1Compat` 是可达路径，实测启动日志无缺类。

两份版本清单同步删掉 `soar:jcef:1.0`、`soar:jfxswt:8`、`soar:java-websocket:1.5.4`、`soar:slf4j-api:2.0.7` 四条（libraries 52 → 48），部署目录与分发包目录里对应的 4 个 jar 文件也删了。

资源侧：逐文件比对 `src/main/java` 的引用后删了 19 个文件 / 293225 B：

- `assets/minecraft/shaders/post/fogblur.json`、`assets/minecraft/shaders/program/fogblur.{fsh,json}` —— 三个文件互相引用成一个闭环，没有任何 Java 代码加载 `shaders/post/fogblur.json`（对比 `BlurRenderer` 里的 `shaders/post/blurArea.json`）。上游也没有这三份。
- `assets/minecraft/soar/logo.png`（110987 B）—— 全仓 0 处 `soar/logo` 引用；界面上的 logo 是 `Icon.SOAR` 字形画的渐变圆，不是这张图。
- `assets/minecraft/soar/mainmenu/microsoft-background.png`（180067 B）—— 旧微软登录界面专用，`MicrosoftLoginScene` 已删除。
- `assets/minecraft/soar/icons/hypixel/` 11 张（Blitz、BuildBattle、ClassicLobby、CopsAndCrims、Housing、MegaWalls、Pit、Prototype、Skyblock、SmashHeroes、Warlords）—— `QuickPlayManager` 只注册 8 个模式，这 11 张无引用；实际用到的 8 张保留。

`一键构建.bat` 增加了对应的 `del` 行：旧部署 jar 里还留着这些资源，缝合时 `xcopy` 只覆盖不删除，不显式清掉就会继续带下去。

清理后实测：`jar tf` 对 7 个已删资源名全部 0 命中，对 `Arcade.png`/`command.png`/`crosshair.png`/`blurArea.json`/`MiSans-Regular.ttf` 全部 1 命中。

---

## C. 剩余风险（未解决 / 需维护者拍板）

| # | 风险 | 等级 | 现状 |
|---|---|---|---|
| C1 | ~~`libs/jcef.jar` 留在 `libs/` 但零引用~~ → **已处理** | — | 维护者裁定「没用到的直接去除」。`libs/jcef.jar`（173068 B）、`libs/jfxswt.jar`（33905 B）、`libs/Java-WebSocket-1.5.4.jar`（139344 B）、`libs/slf4j-api-2.0.7.jar`（63635 B）已全部删除：前两者源码与编译产物引用数 0；后两者的 `org/slf4j`、`java_websocket` 引用在全部 7 个剩余 jar 与客户端 jar 的 1274 个 class 里计数为 0，唯一引用者是 ViaVersion 的 Velocity 平台类（本项目不加载）。两份版本清单里的 `soar:jcef:1.0`、`soar:jfxswt:8`、`soar:java-websocket:1.5.4`、`soar:slf4j-api:2.0.7` 条目一并移除，`libs/` 从 11 个减到 7 个。`licenses/BSD-3-Clause-JCEF.txt` 随之删除 |
| C2 | `assets/minecraft/soar/mechvibes/` 77 个 wav、`oof.wav`、`soundtitles/data.json`、`assets/soar/targetinfo/{boom,nice,smash,ultra}.png`、其余界面 png —— **授权未取证** | 中 | 逐文件 md5 比对上游（见 B-5）：清理前 79 个 wav **全部与上游字节相同**，0 个本仓库自加；清理前 75 个 png 中 71 个与上游相同，剩下 4 个是 targetinfo 的 boom/nice/smash/ultra，**与参考版 jar 内同名文件 md5 完全一致**。即没有一张图、一个音效是本仓库自绘/自制的。B-5 之后又删了 13 张零引用 png。文档中已标「待核实」（指上游本身的授权来源），**处置由维护者拍板** |
| C3 | 内置浏览器不可用 | 中 | 缺 CEF 原生运行库；`DownloadManager` 里原有下载逻辑已被移除（注释保留说明）。不是本次引入 |
| C4 | 本地音乐播放不可用 | 中 | 见 B-2，缺 JavaFX 原生库，需换 JDK，非代码问题 |
| C5 | `Icon.ttf`（5 个字体之一）来源不明 | 低 | 文档标「EldoD 自制非第三方」，未独立取证。MiSans 已按小米协议写明允许/禁止/署名 |
| C6 | 数据库/账号模块的 `tokenlogin` i18n 键仍在（`TranslateText.java:204-205` 与三语 properties） | 低 | `TokenLoginScene` 类已删，`AccountScene` 仍引用这些键做 UI 标签。**功能可用**（走正版微软登录），无凭据泄漏 |
| C7 | `DangoMusicApi.class` 仍在包里 | 设计如此 | 它是反射桥，`me.sorihiko.*` 外挂模块已从包内移除；运行期实测抛 `ClassNotFoundException` 后静默降级（`available=false`），不崩溃。这是「对接网易云但自己不打包它」的预期行为 |
| C8 | 上游 `mechvibes` 音效包许可 | 中 | 与 C2 同源，一并待核实 |

---

## D. 构建验证（实测）

### D-1 独立构建（不带缝合）

- `gradlew.bat build --offline`（JDK8）：`BUILD SUCCESSFUL in 10s`，`EXIT=0`。
- 产物 `build/libs/SoarClient-Release.jar` 29078123 B（B-5 清理后重测）。
- 根目录条目：`LICENSE`、`NOTICE.md`、`mixins.soar.json`、`mixins.soar.refmap.json`（**无多余 LICENSE.txt**）。
- `META-INF/licenses/` 14 项。

### D-2 一键构建（缝合 + 部署 + 同步）

- 五步全过，输出 `size = 29073915` / `sha1 = 06d6ed46abe6a6c52c711c21565d8b4f3ac1dd47` / 「分发包已更新」。
- **五处一致**（实测）：PCL 部署 jar、分发包 jar、PCL 版本 json、分发包版本 json、分发包 `install.bat` 内校验值。
- 部署 jar 1726 条目，根目录只 `LICENSE`(7817)/`NOTICE.md`(7883)/两个 mixin json；`META-INF/licenses/` 14 项。
- `find src -newer <jar>` = 0，源码无未打包改动。

### D-3 敏感性清零（`jar tf` 实测）

`hitfx` = 0、`sorihiko` = 0、`assets/dangomusic` = 0、`firebase.properties` = 0、`account/token` = 0、`TokenLoginScene` = 0、`javafx/` = 0；B-5 删除的 7 类资源名全部 0。

### D-4 实机启动

- `[uicapture] sequence complete, shutting down` 正常收尾，无崩溃。
- `Mixin apply failed` **0** 条；`Mixing ... into` 96 条。
- 中文输入实测通过：`injected char U+4e2d accepted=true` → `after-zhong len=1 codepoints=[U+4e2d]` → `after-zhongwen len=2 codepoints=[U+4e2d U+6587]`，截图 `ui-cn-typed` 搜索框内可见「中文」。（B-5 后又重跑一次，同上）
- `grep -i hitfx` 运行日志 **0 行**；模块列表截图无 HitFX 卡片。
- DangoMusic 缺类警告为预期行为（反射桥静默降级），客户端继续正常运行。删掉 Java-WebSocket / slf4j 后重跑，`ClassNotFoundException` 仍是同一组 7 条 `me.sorihiko.dango.*`，无新增；ViaVersion / ViaBackwards / ViaRewind 三个平台照常 `Loaded Platform`。资源清理后重跑，日志里没有任何贴图/音效加载失败行。
- 唯一 ERROR 是 `broken aspect ratio and not an animation`（`mycelium_side.png`，原版资源 + OptiFine 缩放），**旧包日志里同样存在**，非本次引入。

---

## E. 发布判断（5 问）

**Q1：源码可以公开吗？**
可以。LGPL-3.0 继承链完整，衍生声明到位，第三方许可逐项落文档，密钥与个人路径清零，无用依赖与零引用资源已按维护者裁定清理。剩余前置只有 C2/C5 两个「授权来源待核实」——它们属于上游既有资源的出处问题，不是本仓库新增代码的问题。

**Q2：可以发二进制 Release 吗？**
不建议现在发。C2（音效与贴图授权未取证）在二进制分发里风险比源码更直接——源码里的资源同样受版权约束，但二进制包会被当作「SoarClient-Custom 的正式发行物」。建议先把这个查清。

**Q3：仓库现在能转公开吗？**
技术上可以（一切就绪，`git status` 干净，无双提交历史泄漏）。但**公开是维护者的决定，我不代做**。另：仓库名仍叫 `SoarClient-Dango`，与项目名 `SoarClient-Custom` 不一致，转公开前建议一并改名。

**Q4：还能继续改什么？**
高风险低收益的都做完了。剩下的都是需要外部信息或维护者拍板的：C2/C5 授权取证、C4 换 JDK。**代码层面没有已知的、有证据支持的待修项。**

**Q5：有什么必须如实告诉使用者？**
三条：本地音乐播放不可用（缺 JavaFX 原生库）；内置浏览器不可用（缺 CEF 运行库）；网易云对接需要外部 DangoMusic 模块，否则静默降级。这三条已写进 `NOTICE.md`。
