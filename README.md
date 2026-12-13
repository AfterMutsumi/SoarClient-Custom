# SoarClient-Custom

面向 Minecraft 1.8.9 的客户端，[Soar-Client/Legacy-SoarClient](https://github.com/Soar-Client/Legacy-SoarClient) 的个人维护衍生版。
非官方发布，与上游团队无关；上游版权归 EldoDebug 与 Soar Client 全体贡献者。

- 许可：GNU LGPL v3（沿用上游，见 [LICENSE](LICENSE)）
- English: [README.en.md](README.en.md)
- 问题反馈请在本仓库 Issue 提出，不要打扰上游项目

## 安装

从 [Releases](https://github.com/AfterMutsumi/SoarClient-Custom/releases/latest) 下载 `SoarClient-7.1.2-Lite.zip`，解压到任意目录，双击 `install.bat`。

脚本会自动找 `.minecraft`；找不到时把该文件夹拖到 `install.bat` 上，或先执行

```
set "MINECRAFT_DIR=D:\你的路径\.minecraft"
```

再运行。装完彻底退出启动器并重新打开，选 `1.8.9-SoarClient` 启动，登录用自己的正版账号。

> 批处理用 **GBK（CP936）** 编码保存。Windows 中文系统直接双击即正常显示；
> 如果想用记事本或编辑器改脚本，请按 ANSI/GBK 保存，不要存成 UTF-8，
> 否则脚本里的中文会变成乱码，路径也跟着认不出来。

需要 **Java 8**（PCL2 自带的 `jre-legacy` 即可）。客户端本体与 1.8 资源不随包提供，启动器会按版本清单自动补齐。

包内**不含 OptiFine**（其许可禁止公开再分发）。需要光影或更高帧率，请自行下载
[OptiFine 1.8.9](https://optifine.net/downloads) 装进同一启动器，客户端会自动启用对应的兼容注入。

安装器会先检测目标 `.minecraft` 有没有 OptiFine：查到就打印路径并照常安装；没查到会给上面这个官网地址，
装好后可以回到安装窗口输入 `1` 重新检测，不想装直接回车也能把客户端本体装完。
本项目的服务器和 GitHub Release 不提供 OptiFine 文件。

###还没修####装完 OptiFine 之后再跑一次 `install.bat`：如果本机已有打好补丁的 OptiFine，脚本会把它自动接进
`1.8.9-SoarClient`（写 `optifine-1.8.9.jar` 并补上版本清单条目），不需要手动改文件。
如果只放了安装器原文件（还没点过 Install），脚本会认出来并提醒你先去打补丁。###还没修####

## 功能

### 音乐播放器

模组菜单的音乐分类与主菜单音乐岛直接接管 **DangoMusic**，本地与网易云两路都在里面：
首页、搜索、歌单、队列、收藏、歌词，播放条可拖动，一个音量滑条同时作用于两路。

- 进世界才开始播。停在主菜单只暂停正在播的那一路，你手动暂停的不会被复活。
- 快捷键 `M` 开关音乐界面。
- DangoMusic 为可选依赖，缺失时相关界面静默降级，其它功能不受影响。

### 界面与渲染

- **菜单模糊**：暂停菜单、容器、聊天界面背景实时模糊，半径 0-40 可调。
- **自定义天空**：缩放、速度、透明度、上下渐变两色可调。
- **重绘模组菜单**：分类岛、标题辉光、图标体系、主题色统一。
- **首页**：更新日志卡片换成音乐播放面板，版本胶囊是更新日志入口。

### HUD 与模组

名牌（血条 / 距离 / ping / 背景 / 自身）、目标指示器（环绕浮动、被方块遮挡时半透明）、
玩家拖尾、脚本 HUD（写 JSON 就能加 HUD 文字）、跳跃重置提示、无跳跃延迟、俯仰角与偏航角、SnapTap。

模组总数 134。

## 从源码构建

需要 **JDK 8**。Gradle 4.7 在 JDK 9 及以上起不来（`Could not create service of type ScriptPluginFactory`）。

```
gradlew.bat setupDecompWorkspace
gradlew.bat build --offline
```

产物在 `build/libs/SoarClient-Release.jar`。仓库自带 `libs/` 下七个 jar，
靠 ForgeGradle 默认加入类路径，**不要删除该目录**。

发版用 `一键构建.bat`：构建 → 缝合 → 部署到启动器 → 同步版本清单。
首次运行生成 `build-config.ini`（已 gitignore）填写 JDK 8 路径、`.minecraft` 目录等；
同名环境变量优先。设 `SOAR_BUILD_ACTION=<编号>` 可无人值守。

## 许可

本项目代码沿用上游 **LGPL-3.0**。分发编译产物时须同时提供完全对应的源码，
源码即本仓库当前提交，与 Release 资产一一对应。

第三方库、字体、音效的来源与许可见 [NOTICE.md](NOTICE.md)，全文在 [licenses/](licenses/)。

主菜单左下角标注 `SoarClient-Custom v<版本> · MiSans font © Xiaomi`，
以满足小米《MiSans 字体知识产权许可协议》的署名要求。
