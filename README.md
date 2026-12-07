# SoarClient-Custom

SoarClient-Custom 是 [Soar-Client/Legacy-SoarClient](https://github.com/Soar-Client/Legacy-SoarClient) 的**非官方衍生版本**，
面向 Minecraft 1.8.9，由个人维护。本项目**不是 Soar Client 官方发布**，未获得上游团队的授权或背书。
上游版权归 EldoDebug 与 Soar Client 全体贡献者所有。

- 上游项目：https://github.com/Soar-Client/Legacy-SoarClient（基线提交 `cd02a9e`）
- 上游许可：GNU LGPL v3（本项目沿用同一许可，见 [LICENSE](LICENSE)）
- Soar 8.0 上游：https://github.com/Soar-Client/Discontinued-SoarClient-v8.0（MIT，平台 1.21.4 + Fabric）
- 问题反馈：请在本仓库 Issue 中提出，不要打扰上游项目

## 快速开始

### 依赖

- **JDK 8**。Gradle 4.7 在 JDK 9 及以上无法启动（`Could not create service of type ScriptPluginFactory`），
  这是上游构建链的硬限制，不是本项目引入的。
- 仓库自带 `libs/` 七个 jar：ViaVersion 4.7.0 / ViaBackwards 4.7.0 / ViaRewind 2.0.4 / SnakeYAML 2.0 /
  LWJGL 2 定制构建（`lwjgl-soar`、`lwjgl-soar-natives`）/ JavaFX 8（`jfxrt`，已换 Azul Zulu FX 构建）。
  `build.gradle` 没有显式声明它们，靠 ForgeGradle 默认把 `libs/` 加进类路径，**不要删除该目录**。

### 只做源码构建

```
gradlew.bat setupDecompWorkspace
gradlew.bat build --offline
```

产物在 `build/libs/SoarClient-Release.jar`。jar 内 `META-INF/licenses/` 与 `META-INF/NOTICE.md`
由 `build.gradle` 从仓库根目录自动打包，不需要手工复制。

### 一键构建并部署

`一键构建.bat` 是作者自用的发版脚本：构建 → 缝合进已有客户端 jar → 部署到启动器版本目录 → 同步版本清单。
首次运行会在仓库根目录生成 `build-config.ini`（已进 `.gitignore`，不进 Git），六项配置：

| 键 | 含义 |
|---|---|
| `SOAR_JDK8` | JDK 8 根目录，必须含 `bin\javac.exe` |
| `SOAR_MC_DIR` | 启动器的 `.minecraft` 目录（含 `versions` 与 `libraries` 的那一层） |
| `SOAR_VERSION` | `versions` 下的版本名，同时也是版本 json 的文件名 |
| `SOAR_LIB_NAME` | 客户端 jar 在 `libraries` 里的坐标名，默认 `soarclient` |
| `SOAR_LIB_VERSION` | 上述坐标的版本号，默认 `7.1.2` |
| `SOAR_PKG` | 分发包目录，可选，留空则跳过同步 |

同名环境变量优先级高于配置文件。菜单 0-7：完整构建部署 / 仅构建 / 仅部署 / 清理缓存 /
检查环境 / 修改配置 / 查看日志 / 退出。设 `SOAR_BUILD_ACTION=<编号>` 可无人值守执行后退出。

脚本会做环境检测（JDK 8 的 `javac` 与 `java -version` 实测、`gradlew`、`libs`、`.minecraft`、
版本清单、写权限）、部署后校验（大小 / 条目数 / `mixins.soar.json` / `LICENSE` / sha1 一致性），
并在日志里记录 Git SHA、Java 版本与产物 SHA-256。

## 相对上游的改动

统计口径：`git diff --name-status -M cd02a9e HEAD`（重命名检测）配合 `git diff --numstat -w`（忽略空白差异），
剔除 `.gradle/` 构建缓存噪声。**这是逐文件比对的实测数字，不是按目录估算。**

| 类别 | 文件数 | 构成 |
|---|---|---|
| 新增 | 58 | `.java` 38、`.txt` 11、`.png` 4、`.md` 3、`.ttf` 1、`.bat` 1 |
| 删除 | 112 | `.wav` 78（Mechvibes 音效包）、`.java` 17、`.png` 13、`.jar` 4 |
| 修改 | 682 | `.java` 657、`.json` 8、`.properties` 4、`.fsh` 3、`.launch` 2、其它 8 |

	extasciitilde 修改的 657 个 `.java` 里有大量只动了版权头注释；忽略空白差异后实际变更 253 个，
其中改动 ≤6 行的 30 个、7-60 行的 145 个、>60 行的 78 个。改动量最大的文件：
`MaterialIcons.java`(3412 行)、`MusicCategory.java`(1635)、`UiCapture.java`(1459)、
`TargetInfoMod.java`(1403)、`ModuleCategory.java`(1278)、`GuiModMenu.java`(1019)。

### 规模

| 指标 | 上游 cd02a9e | 本项目 |
|---|---|---|
| `.java` 文件 | 674 | 695 |
| `.java` 行数 | 53753 | 75540 |
| Mixin 文件 | — | 103（5713 行，`mixins.soar.json` 注册 102 条） |
| `src/main/resources` 文件 | 168 | 82 |
| Git 跟踪文件 | — | 811 |

### 1. 音乐播放器对接（Dango）

`src/main/java/me/eldodebug/soar/integration/dango/` 下六个类，通过反射接管可选的 DangoMusic 模块，
**不改它的字节码**；模块不存在时静默降级。

| 类 | 作用 |
|---|---|
| `DangoBridge` | 主桥接：播放状态、歌单、封面、进度 |
| `DangoMusicApi` | 播放控制封装（播放 / 暂停 / 上一首 / 下一首 / 音量） |
| `DangoThemeBridge` | 把 DangoMusic 的色板换成 Soar 的主题色板 |
| `DangoI18n` | DangoMusic 设置项的注解文案中文化（文案在 `@ModuleValue` 注解里，无法用资源文件覆盖） |
| `DangoFontCache` | 给它的 CJK 字形图集加容量上限，避免长时间运行后不断开新图集页 |
| `DangoGlCaps` | 修正 1.8.9 `GlStateManager` 的 cap 缓存与真实 GL 状态不一致的问题 |

对应界面：`DangoIslandMod`（音乐岛）、`DangoSongCardMod`（歌曲卡片）、
`MusicGate`（进世界才恢复播放）、`MusicCategory`（模组菜单里的音乐分类）。

### 2. 自绘界面与渲染

- `MenuBlurMod` + `utils/render/blur/{BlurController,BlurRenderer}` + `blurArea` 着色器：
  菜单背景实时模糊（暂停菜单、容器、聊天界面），半径 0-40 可调。模糊采样改为一趟横竖各取 7 像素做加权平均。
- `CustomSkyMod`：自定义天空（缩放 / 速度 / 透明度 / 上下渐变色）。
- `ClickGuiMod` + `gui/modmenu/{CategoryIslandRenderer,HeaderGlow,ModIcons,ModMenuTheme}`：模组菜单重绘。
- `NametagsMod`（名牌：血条 / 距离 / ping / 背景 / 自身）、`PlayerTrailMod`（拖尾）、`ScriptHudMod`（脚本 HUD）。
- 首页「更新日志」卡片换成音乐播放面板，版本胶囊作为更新日志入口。

### 3. 新增的模组（相对上游 13 个）

`ClickGuiMod`、`CustomSkyMod`、`DangoIslandMod`、`DangoSongCardMod`、`JumpResetIndicatorMod`、
`MenuBlurMod`、`NametagsMod`、`NoJumpDelayMod`、`PitchDisplayMod`、`PlayerTrailMod`、
`ScriptHudMod`、`SnapTapMod`、`YawDisplayMod`。

模组总数：134（上游 123）。

### 4. 移除的功能与组件

- **Mechvibes 机械键盘音效**：整个功能移除，含模组类、`SoundKey`、`ModManager` 注册、图标映射、
  语言条目与 `assets/minecraft/soar/mechvibes/` 下 78 个 `.wav`。原因：原音色包许可为 Personal use only，不可再分发。
- **HitFX 命中特效**：模组类、事件监听、渲染与音效播放、设置项、语言条目与 36 个 wav 一并移除；
  其它命中反馈（击退、粒子、音效字幕）不受影响。
- **内置浏览器（MCEF / JCEF）**：`mcef` 包、`GuiWebBrowser`、`WebBrowserMod`、`management/download/file`。
  原因：CEF 运行库约 200 MB，上游下载源已停。`libs/jcef.jar`、`libs/jfxswt.jar` 一并删除（实测零引用）。
- **微软登录旧界面**：`MicrosoftLoginScene`、`MicrosoftLoginWindow`，改为 `MicrosoftBrowserAuth`（系统浏览器 OAuth）。
- 无引用资源 19 个 / 293225 B：`fogblur` 三件套、`logo.png`、`microsoft-background.png`、11 张未注册的 hypixel 图标。

### 5. 缺陷修复

| 问题 | 根因 | 处理 |
|---|---|---|
| 进世界后实体冻结、原地抽搐、玩家不能移动 | `MixinWorld` 用 `@ModifyVariable(HEAD, argsOnly)` 把 `updateEntityWithOptionalForce` 的 `isForced` 改成 `isForced && !isRemote`，而客户端 `WorldClient` 恒传 `isRemote=true` → 全部实体跳过 tick | 整块删除该注入 |
| 饱和度设置退出重进后数值不一致 | `ColorSaturationMod` 重建 `ShaderGroup` 后把 `prev*` 同步成当前值，紧接着的「值变了才下发」判断恒假，uniform 从未下发，实际用 fsh 默认值 | 加 `uniformsDirty` 标志，重建后强制下发 |
| HUD 靠边元件与窗口缩放错位 | ① 锚点只活内存不进 profile；② 只有 setWidth/setHeight/setScale 触发 reanchor；③ `EventUpdateFramebufferSize` 全仓零监听；④ profile 存的是已乘 scale 的宽高，重启按 scale² 膨胀；⑤ `MixinMinecraft.preRun` 把显示尺寸伪抬到 ≥1100x630 | 锚点入档、监听 framebuffer 事件重排、存原始宽高、删 `preRun` |
| `ProfileManager` 布尔设置读档后恒为 false | 读配置时硬编码 `false`，未用各自默认值 | 改回默认值 |
| 快粒子在部分 `partialTicks` 被误裁闪烁 | 粒子视锥裁剪包围盒只罩当前 `pos` | 改为罩住 `lastTickPos` 与 `pos` 两端（margin 0.5） |
| 主菜单背景视差溢出、计分板贴边错位 | 视差位移无上界；`ScoreboardMod` 用全量 `size()` 而非可见条数 | 位移夹到 `[-21,0]`；改 `filteredScores.size()` |
| 点「单人游戏 / 多人游戏 / 设置」就起歌 | `GuiSoarMainMenu.onGuiClosed` 无条件 `resumeMusic` | 改为只暂停，进世界才续播 |
| 聊天历史存的是译文不是原文 | `GuiChatHook.send()` 把译文加进 `addToSentMessages` | 已定位，见「已知限制」 |
| 中文输入失效 | 1.8.9 `GuiScreen.handleKeyboardInput` 只认 `getEventKeyState()==true`，`WM_CHAR` 送来的中文 `keyCode=0/state=false` 被丢弃 | 参考版用 `@Overwrite` 补投递，本项目当前未带该 Mixin |

## 与 Soar 8.0 的关系

Soar 8.0（`Discontinued-SoarClient-v8.0`）**不是本项目上游**，两者是不同的代码库：

| 项 | Legacy-SoarClient / 本项目 | Soar 8.0 |
|---|---|---|
| Minecraft | 1.8.9 | 1.21.4 |
| 加载器 | Forge + Mixin（捆绑） | Fabric |
| 包名 | `me.eldodebug.soar` | `com.soarclient` |
| 渲染 | NanoVG | Skia（`libraries/material3` 41 类） |
| 事件 | `EventTarget` / `EventManager` | `EventBus.EventListener<T>` |
| 语言 | `.properties`（cn / en / ja） | 单份 `en.lang` |
| 许可 | LGPL-3.0 | **MIT** |
| 规模 | 695 java / 75540 行 | 369 java / 38560 行 |

逐项功能差异见 [FEATURE-COMPARISON.md](FEATURE-COMPARISON.md)。三条结论：

1. 本项目**没有复制** 8.0 的源码。8.0 是 MIT、本项目是 LGPL-3.0；且两者的渲染栈、
   事件系统、模组基类完全不同，代码无法直接搬运。
2. 双方有 5 个同名模组（`SnapTapMod`、`JumpResetIndicatorMod`、`NoJumpDelayMod`、`PitchDisplayMod`、
   `YawDisplayMod`），实现完全不同：事件系统、图标体系、设置项三者全不同，行重合度仅 3%-47%，
   重合部分来自类名与公共骨架。
3. 这 5 个模组的**功能创意来自 8.0**：反编译 8.0 看到效果，按 1.8.9 架构重新实现。
   创意不受版权保护，代码为本项目自写，此处如实标注来源。
4. 8.0 独有的其余功能（AutoGG 独立模组、Bedwars 战绩面板、BossBar、CustomHand、ForceMainHand、
   Particles、ProtocolVersion、MusicWaveform 视觉化）本项目**一个都没做**；
   本项目里同名的字符串（`AutoGG`、`Bedwars`、`HitDelayFix`、`MusicWaveform`）都来自 7.1.2 时代的上游代码，
   已逐一核对存在于 `cd02a9e`。

## 已知限制

- **JavaFX 原生库缺失**：`libs/jfxrt.jar` 已换成 Azul Zulu FX 构建（GPL-2.0 + Classpath Exception，
  原 Oracle 构建含 `ORACLE PROPRIETARY` 头不可再分发）。但 JavaFX 原生库（`jfxmedia.dll`、`prism_*.dll`、
  `glass.dll`）只在 JDK 的 `jre/bin` 里。用 Adoptium JDK 8 跑本地音乐播放会报
  `Error initializing QuantumRenderer: no suitable pipeline found`。**换源只解决许可，没修功能**，
  要真能播需换带 JavaFX 的 JDK（如 Zulu FX）。
- **Dango 模块缺失**：音乐桥接依赖可选的 DangoMusic 模块，仓库不含其字节码（`firebase.properties` 等不上传）。
  缺失时相关界面静默降级，网易云那路不可用。
- **单人世界不显示计分板**：`ScoreboardMod` 在 `mc.isSingleplayer()` 时把 objective 置 null，
  HUD 靠边与缩放的重排无法在单人环境实机验证计分板本身。
- **Mixin 注入是否生效只能靠 `-Dmixin.debug=true` 判定**：`@Inject` 存在不等于 handler 会执行。
  上游有多处注入因签名/调用点变化静默失败（普通日志看不到，只会打
  `expected N invocation(s) but 0 succeeded`），本项目已清理其中五处。

## 许可与第三方

本项目代码沿用上游 **LGPL-3.0**（见 [LICENSE](LICENSE)）。
分发编译产物时，必须同时提供与之完全对应的源码版本，否则违反 LGPL-3.0 第 4、5 条。

第三方库、字体、音效的来源与许可状态见 [NOTICE.md](NOTICE.md)，
许可证全文在 [licenses/](licenses/)，汇总表见 [licenses/THIRD-PARTY-NOTICES.md](licenses/THIRD-PARTY-NOTICES.md)，
发布前审计结论见 [PUBLICATION_AUDIT.md](PUBLICATION_AUDIT.md)。

本项目在主菜单左下角标注 `SoarClient-Custom v<版本> · MiSans font © Xiaomi`，
以满足小米《MiSans 字体知识产权许可协议》的署名要求。
