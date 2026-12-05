# 第三方组件与资产说明

本仓库按 LGPL-3.0 分发（见 [LICENSE](LICENSE)）。以下是源码中随附的第三方内容，
以及它们的来源与许可状态。

## 1. 上游项目

- **Legacy-SoarClient** — https://github.com/Soar-Client/Legacy-SoarClient
- 许可：GNU LGPL v3
- 本仓库是它的衍生版本。上游版权归 EldoDebug 及 Soar Client 贡献者。

## 2. libs/ 目录里随源码提交的 jar

这些是**编译期依赖**，构建时由 ForgeGradle 自动从 `libs/` 读入（`build.gradle` 未显式声明）。
与上游同名文件字节数完全一致，未修改。

| 文件 | 说明 |
|---|---|
| `ViaVersion-4.7.0-1.20-pre2-SNAPSHOT.jar` | ViaVersion，GPL-3.0（jar 内含 LICENSE） |
| `ViaBackwards-4.7.0-1.20-pre1-SNAPSHOT.jar` | ViaBackwards，GPL-3.0 |
| `ViaRewind-2.0.4-SNAPSHOT.jar` | ViaRewind，GPL-3.0 |
| `Java-WebSocket-1.5.4.jar` | Java-WebSocket，MIT |
| `snakeyaml-2.0.jar` | SnakeYAML，Apache-2.0 |
| `slf4j-api-2.0.7.jar` | SLF4J，MIT |
| `jfxrt.jar`、`jfxswt.jar` | JavaFX（JDK 8 自带运行时），GPL-2.0 + Classpath Exception |
| `jcef.jar` | JCEF / Chromium Embedded Framework，BSD-3-Clause（**本版已不使用**，见下） |
| `lwjgl-soar.jar`、`lwjgl-soar-natives.jar` | LWJGL 2 定制构建，BSD-3-Clause |

> 注意：ViaVersion 系列是 GPL-3.0，与 LGPL-3.0 兼容但要求分发时保留其许可与源码获取方式。

## 3. 字体

位于 `src/main/resources/assets/minecraft/soar/fonts/`。

| 文件 | 来源 | 许可 |
|---|---|---|
| `MiSans-Regular.ttf`、`MiSans-Medium.ttf`、`MiSans-Demibold.ttf` | 小米 MiSans | 小米官方声明免费商用；随字体发布的许可条款见小米官网 |
| `MaterialSymbolsRounded.ttf` | Google Material Symbols | Apache-2.0 |
| `Icon.ttf` | 上游自带，来源未标注 | **未知，需自行确认后再分发** |

字体共约 23 MB。如果复用到自己的项目，请自行核对上述许可。

## 4. 音效

`src/main/resources/assets/minecraft/soar/hitfx/` 下 36 个 `.wav` 是命中特效音，
`soundtitles/data.json` 配套的曲名表。这些文件的原始出处未在上游标注，
**许可状态未知**，随源码一起提交仅因为程序运行时需要。

## 5. 已从本版移除的第三方组件

- **MCEF / JCEF**（内置浏览器）：CEF 运行库约 200 MB，上游下载源已停止服务，
  本版删除了 `mcef` 包、`GuiWebBrowser`、`WebBrowserMod` 与相关下载代码。
  `libs/jcef.jar` 仍留在仓库里以保持与上游的构建一致性，但代码不再引用它。
- **微软登录旧界面**：改为系统浏览器 OAuth，删除了 JavaFX 弹窗相关类。

## 6. 源码内的 vendored 包

以下是第三方代码被改名后并入 `me.eldodebug.soar` 包，**上游也没有保留原许可头**：

| 包 | 原项目 |
|---|---|
| `me/eldodebug/soar/viaversion/` | ViaVersion |
| `me/eldodebug/soar/mp3agic/` | mp3agic（MIT） |
| `me/eldodebug/soar/mobends/` | MoBends |

如需严格合规，建议补回各自的许可文本。
