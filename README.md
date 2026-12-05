<p align="center"><img src="/.github/Resources/logo.png" alt="SoarClient" title="SoarClient"></p>

# SoarClient（Dango 修改版）

本仓库是 [Soar-Client/Legacy-SoarClient](https://github.com/Soar-Client/Legacy-SoarClient) 的**非官方衍生版本**，
由个人维护，面向 Minecraft 1.8.9。上游版权归 EldoDebug 与 Soar Client 全体贡献者所有。

- 上游项目：https://github.com/Soar-Client/Legacy-SoarClient
- 上游许可：GNU LGPL v3（本仓库沿用同一许可，见 [LICENSE](LICENSE)）
- 本仓库不是上游官方发布，问题请提到本仓库 Issue，不要打扰上游。

## 这个分支改了什么

相对上游最后一次提交（`cd02a9e`）的差异：新增 40 个 java 文件、修改 89 个、删除 14 个；
资源新增 44 个、修改 7 个。主要方向如下。

### 1. 内建音乐播放器对接（Dango）

`src/main/java/me/eldodebug/soar/integration/dango/` 下六个类，通过反射接管同包内可选的
DangoMusic 模块，不改它的字节码：

| 类 | 作用 |
|---|---|
| `DangoBridge` | 主桥接：播放状态、歌单、封面、进度，全部走反射，模块不存在时静默降级 |
| `DangoMusicApi` | 播放控制封装（播放/暂停/上一首/下一首/音量） |
| `DangoThemeBridge` | 把 Dango 的色板换成 Soar 的主题色板 |
| `DangoI18n` | Dango 设置项的注解文案中文化（文案在 `@ModuleValue` 注解里，不能靠资源文件覆盖） |
| `DangoFontCache` | 给它的 CJK 字形图集加容量上限，避免长时间运行后不断开新图集页 |
| `DangoGlCaps` | 修正 1.8.9 `GlStateManager` 的 cap 缓存与真实 GL 状态不一致的问题 |

对应界面：`DangoIslandMod`（音乐岛）、`DangoSongCardMod`（歌曲卡片）、`MusicGate`（进世界恢复播放）、
`MusicCategory`（模组菜单里的音乐分类）。

### 2. 自绘界面与渲染

- `MenuBlurMod` + `utils/render/blur/{BlurController,BlurRenderer}` + `blurArea` 着色器：
  菜单背景实时模糊（暂停菜单、容器、聊天界面）。
- `CustomSkyMod`：自定义天空。
- `ClickGuiMod` + `gui/modmenu/{CategoryIslandRenderer,HeaderGlow,ModIcons,ModMenuTheme}`：模组菜单重绘。
- `PlayerTrailMod`、`HitFXMod`、`NametagsMod`、`ScriptHudMod`：拖尾、命中特效、名牌、脚本 HUD。

- 新增模组：`SnapTapMod`、`JumpResetIndicatorMod`、`NoJumpDelayMod`、`PitchDisplayMod`、`YawDisplayMod`。

### 3. 删掉的部分

- 内置浏览器（MCEF/JCEF）：`mcef` 包、`GuiWebBrowser`、`WebBrowserMod`、`management/download/file`。
  原因：CEF 运行库约 200 MB，上游下载源已停。
- 微软登录的旧界面：`MicrosoftLoginScene`、`MicrosoftLoginWindow`，改为 `MicrosoftBrowserAuth`（系统浏览器 OAuth）。

### 4. 其它修复

- `ProfileManager`：布尔设置项读配置文件时不再硬编码 `false`，改回各自的默认值。
- `MixinEffectRenderer`：粒子视锥裁剪的包围盒改为罩住 `lastTickPos` 与 `pos` 两端，
  修掉快粒子在部分 `partialTicks` 被误裁导致的闪烁。
- 中文本地化补全（`language/cn.properties`、`ja.properties`）。

## 构建

需要 **JDK 8**。仓库自带 `libs/` 目录，里面 11 个 jar 是编译期依赖，
`build.gradle` 没有显式声明它们，靠 ForgeGradle 默认把 `libs/` 加进类路径。

```
gradlew.bat setupDecompWorkspace
gradlew.bat build --offline
```

产物在 `build/libs/SoarClient-Release.jar`。

仓库根目录的 `一键构建.bat` 是作者自用的发版脚本（构建 → 缝合进已有客户端 jar → 部署 → 同步清单），
依赖三个可用环境变量覆盖的路径，不设则用作者本机默认值：

| 变量 | 含义 |
|---|---|
| `SOAR_JDK8` | JDK 8 安装目录 |
| `SOAR_PCL` | 启动器的 `.minecraft` 目录 |
| `SOAR_PKG` | 分发包目录（不存在时跳过该步） |

不打包发布时只需 `gradlew build`。

## 许可与第三方

本仓库代码沿用上游 **LGPL-3.0**。分发编译产物时请同时提供源码，否则违反 LGPL。

第三方资产与库的来源、许可见 [NOTICE.md](NOTICE.md)（字体、音效、随源码附带的 jar）。
