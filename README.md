<p align="center"><img src="/.github/Resources/logo.png" alt="SoarClient-Custom" title="SoarClient-Custom"></p>

# SoarClient-Custom

SoarClient-Custom 是 [Soar-Client/Legacy-SoarClient](https://github.com/Soar-Client/Legacy-SoarClient) 的**非官方衍生版本**，
面向 Minecraft 1.8.9，由个人维护。本项目**不是 Soar Client 官方发布**，也没有获得上游团队的授权或背书；
上游版权归 EldoDebug 与 Soar Client 全体贡献者所有。

- 上游项目：https://github.com/Soar-Client/Legacy-SoarClient
- 上游许可：GNU LGPL v3（本项目沿用同一许可，见 [LICENSE](LICENSE)）
- 问题反馈：请在本仓库的 Issue 中提出，不要打扰上游项目

## 相对上游的改动

以源文件逐个比对（去掉行尾差异）统计，相对上游最后一次提交 `cd02a9e`：

| 类别 | 数量 |
|---|---|
| 新增文件 | 46（38 个 `.java` + 8 个资源） |
| 删除文件 | 14（全部是 `.java`） |
| 修改文件 | 201（194 个 `.java` + 7 个资源）；其中 104 个 `.java` 只补了第三方版权头注释，无功能改动 |

主要方向如下。

### 1. 音乐播放器模块对接

`src/main/java/me/eldodebug/soar/integration/dango/` 下六个类，通过反射接管同包内可选的
DangoMusic 模块，不改它的字节码；模块不存在时静默降级：

| 类 | 作用 |
|---|---|
| `DangoBridge` | 主桥接：播放状态、歌单、封面、进度 |
| `DangoMusicApi` | 播放控制封装（播放/暂停/上一首/下一首/音量） |
| `DangoThemeBridge` | 把 DangoMusic 的色板换成 Soar 的主题色板 |
| `DangoI18n` | DangoMusic 设置项的注解文案中文化（文案在 `@ModuleValue` 注解里，不能靠资源文件覆盖） |
| `DangoFontCache` | 给它的 CJK 字形图集加容量上限，避免长时间运行后不断开新图集页 |
| `DangoGlCaps` | 修正 1.8.9 `GlStateManager` 的 cap 缓存与真实 GL 状态不一致的问题 |

对应界面：`DangoIslandMod`（音乐岛）、`DangoSongCardMod`（歌曲卡片）、`MusicGate`（进世界恢复播放）、
`MusicCategory`（模组菜单里的音乐分类）。

### 2. 自绘界面与渲染

- `MenuBlurMod` + `utils/render/blur/{BlurController,BlurRenderer}` + `blurArea` 着色器：
  菜单背景实时模糊（暂停菜单、容器、聊天界面）。
- `CustomSkyMod`：自定义天空。
- `ClickGuiMod` + `gui/modmenu/{CategoryIslandRenderer,HeaderGlow,ModIcons,ModMenuTheme}`：模组菜单重绘。
- `PlayerTrailMod`、`NametagsMod`、`ScriptHudMod`：拖尾、名牌、脚本 HUD。
- 新增模组：`SnapTapMod`、`JumpResetIndicatorMod`、`NoJumpDelayMod`、`PitchDisplayMod`、`YawDisplayMod`。

### 3. 移除的功能与组件

- **HitFX 命中特效**：整个功能已从本项目移除，包括模组类、事件监听、渲染与音效播放逻辑、
  设置项、语言条目，以及 `assets/minecraft/soar/hitfx/` 下 36 个 wav 音效。
  其它命中反馈（击退、粒子、音效字幕等）不受影响。
- 内置浏览器（MCEF/JCEF）：`mcef` 包、`GuiWebBrowser`、`WebBrowserMod`、`management/download/file`。
  原因：CEF 运行库约 200 MB，上游下载源已停。`libs/jcef.jar` 与 `libs/jfxswt.jar` 已一并从仓库删除
  （实测零引用：源码 0 处、编译产物 0 个 class），版本清单里的 `soar:jcef`、`soar:jfxswt` 条目也已移除。
- 微软登录的旧界面：`MicrosoftLoginScene`、`MicrosoftLoginWindow`，改为 `MicrosoftBrowserAuth`（系统浏览器 OAuth）。

### 4. 其它修复

- `ProfileManager`：布尔设置项读配置文件时不再硬编码 `false`，改回各自的默认值。
- `MixinEffectRenderer`：粒子视锥裁剪的包围盒改为罩住 `lastTickPos` 与 `pos` 两端，
  修掉快粒子在部分 `partialTicks` 被误裁导致的闪烁。
- 中文本地化补全（`language/cn.properties`、`language/ja.properties`）。

## 构建

需要 **JDK 8**。仓库自带 `libs/` 目录，里面 7 个 jar 是编译期依赖，
`build.gradle` 没有显式声明它们，靠 ForgeGradle 默认把 `libs/` 加进类路径，**不要删除该目录**。

```
gradlew.bat setupDecompWorkspace
gradlew.bat build --offline
```

产物在 `build/libs/SoarClient-Release.jar`，jar 内 `META-INF/licenses/` 与 `META-INF/NOTICE.md`
由 `build.gradle` 从仓库根目录自动打包，无需手工复制。

仓库根目录的 `一键构建.bat` 是作者自用的发版脚本（构建 → 缝合进已有客户端 jar → 部署 → 同步清单），
依赖三个可用环境变量覆盖的路径，不设则用作者本机默认值：

| 变量 | 含义 |
|---|---|
| `SOAR_JDK8` | JDK 8 安装目录 |
| `SOAR_PCL` | 启动器的 `.minecraft` 目录 |
| `SOAR_PKG` | 分发包目录（不存在时跳过该步） |

只做源码构建时执行 `gradlew.bat build --offline` 即可，不需要这个脚本。

## 许可与第三方

本项目代码沿用上游 **LGPL-3.0**（见 [LICENSE](LICENSE)）。
分发编译产物时，必须同时提供与之完全对应的源码版本，否则违反 LGPL-3.0 第 4、5 条。

第三方库、字体、音效的来源与许可状态见 [NOTICE.md](NOTICE.md)，
许可证全文在 [licenses/](licenses/) 目录，汇总表见 [licenses/THIRD-PARTY-NOTICES.md](licenses/THIRD-PARTY-NOTICES.md)。

本项目在界面左下角标注了所使用的 MiSans 字体，以符合小米《MiSans 字体知识产权许可协议》的署名要求。
