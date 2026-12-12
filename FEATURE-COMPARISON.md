# 功能差异对照：Legacy-SoarClient / SoarClient-Custom / Soar 8.0

本文回答一个问题：**本项目和 Soar 8.0 到底谁做了什么，本项目有没有抄 8.0。**

取证方式：三方仓库都拉到本地按提交比对，用脚本逐文件统计（脚本在 `_tools/`，不进 Git）。
所有数字都是实测，不是估算。

| 简称 | 仓库 | 基线 |
|---|---|---|
| 上游 / Legacy | `Soar-Client/Legacy-SoarClient` | 提交 `cd02a9e`（tag `v7.1.2` = `91f93fc`） |
| 本项目 / fork | `AfterMutsumi/SoarClient-Custom` | 提交 `HEAD` |
| v8 / Soar 8.0 | `Soar-Client/Discontinued-SoarClient-v8.0` | `main` 头提交 `a757238` |

## 一、三方平台与代码规模

| 项 | 上游 / 本项目 | Soar 8.0 |
|---|---|---|
| Minecraft | 1.8.9 | **1.21.4** |
| 加载器 | Forge + Mixin（捆绑） | **Fabric**（loader 0.16.10、fabric-api 0.115.0+1.21.4） |
| 包名 | `me.eldodebug.soar` | `com.soarclient` |
| 构建 | Gradle 4.7 + ForgeGradle（**必须 JDK 8**） | Gradle + fabric-loom 1.9-SNAPSHOT + JDK 21 + ProGuard 7.6.1 |
| 渲染 | NanoVG | **Skia**（`libraries/material3` 41 个类） |
| 事件系统 | `@EventTarget` + `EventManager` | `EventBus.EventListener<T>` |
| 图标 | `MaterialIcons` 字形（3412 行枚举） | `skia.font.Icon` 常量 |
| 语言 | `.properties` cn / en / ja | 单份 `en.lang` |
| `.java` 文件 / 行 | 695 / 75540（上游 674 / 53753） | 369 / 38560 |
| 模组类 | **134**（上游 123） | **52** |
| 许可 | LGPL-3.0 | **MIT** |

**这不是同一个项目的两个分支。** v8 是 1.21.4 上的完全重写，
package、事件、渲染、语言打包、模组基类全部换掉，唯一延续的是产品定位和部分功能名。

## 二、模组集合的集合运算

按「类继承 `Mod` / `HUDMod` / `SimpleHUDMod`」判定为模组类：

| 集合 | 数量 |
|---|---|
| 上游模组 | 123 |
| 本项目模组 | 134 |
| v8 模组 | 52 |
| 上游 ∩ v8 | 33 |
| 上游独有 | 90 |
| v8 独有 | 19 |
| 本项目相对上游新增 | 13 |
| 本项目相对上游删除 | 2（`MechvibesMod`、`WebBrowserMod`） |

### v8 独有的 19 个

其中 5 个是基础设施类（`HUDMod`、`HUDModSettings`、`SimpleHUDMod`、`ModMenuSettings`、`SystemSettings`），
14 个是真模组：

| 模组 | v8 行数 | v8 做什么 | 本项目对应 |
|---|---|---|---|
| `AutoGGMod` | 77 | `ReceiveChatEvent` 里按服务器正则匹配胜利文案（Hypixel 19 条字符串），自动发 `gg`；有 delay / message / hypixel 三个设置项 | **没有独立模组**。`HypixelMod` 内有同名 AutoGG 设置项（上游就有） |
| `BedwarsStatsOverlayMod` | 104 | `RenderSkiaEvent` 画起床战争战绩（等级 / WLR / FKDR） | **无** |
| `BloodParticleMod` | 50 | `AttackEntityEvent` 改血粒子贴图 | `BloodParticlesMod`（上游就有，改的是粒子纹理与数量） |
| `BossBarMod` | 32 | `HUDMod`，**只有一个**「是否用原版位置」开关，`getRadius()` 返回 0，自己不画条 | `BossHealthMod`（上游就有，直接画血条：拿 `BossStatus.healthScale` 画原版 `icons` 贴图 + 标题） |
| `CustomHandMod` | 46 | 手部 x / y / z 偏移 + 统一 scale（4 个 `NumberSetting`） | `CustomHeldItemsMod`（上游就有）做 6 个轴的分轴缩放（xScale/yScale/zScale + x/y/z） |
| `ForceMainHandMod` | 29 | 强制主手为左或右手（`ComboSetting`） | **无**（本项目代码里仅 `ChangelogManager` 有一条历史文案提到过） |
| `MusicWaveformMod` | 41 | `RenderSkiaEvent` 画音乐波形 | `MusicWaveform`（`management/music/MusicWaveform.java`，**上游就有**，是播放器内部数据类不是模组） |
| `NoJumpDelayMod` | 20 | **空壳**，只有 `instance` 与构造器，逻辑在 Mixin 里 | 有同名模组，见下节 |
| `ParticlesMod` | 68 | `AttackEntityEvent` 生成自定义命中粒子 | `DamageParticlesMod` / `ClickEffectMod` / `KillEffectsMod`（均上游已有） |
| `PitchDisplayMod` | 31 | 显示 pitch | 有同名模组，见下节 |
| `ProtocolVersionMod` | 29 | 读 `ViaFabricPlus.getImpl().getTargetVersion().getName()` | `ViaVersionMod`（上游就有）走自研 `ViaLoadingBase` + vendored ViaVersion 三件套 |
| `SnapTapMod` | 53 | **纯状态存储**，4 个 `long` 按下时间 + getter/setter，逻辑在 Mixin 里 | 有同名模组，见下节 |
| `YawDisplayMod` | 31 | 显示 yaw | 有同名模组，见下节 |
| `JumpResetIndicatorMod` | 68 | 显示起跳间隔是否「Perfect」 | 有同名模组，见下节 |

**这 14 个里，本项目一个都没有移植。** 有对应关系的那几项，对应物全都存在于上游 `cd02a9e`
（即本项目 fork 之前的代码），不是从 8.0 拿的。

> 说清楚「移植」的定义：本文件里的「没移植」只指**没有复制 8.0 的源码**。
> 功能创意确实有来自 8.0 的部分（见第三节末「创作来源」），那与复制源码是两件事。

## 三、5 个同名模组：同名不同实现，创意来自 8.0

这是最需要说清的部分——两边都有 `SnapTapMod`、`JumpResetIndicatorMod`、`NoJumpDelayMod`、
`PitchDisplayMod`、`YawDisplayMod`，光看名字像是移植。

**维护者说明（2026-12-06 口头确认）**：这 5 个功能是**反编译 Soar 8.0 看到效果后，在本项目的
1.8.9 架构上重新实现**的。功能灵感与要解决的问题来自 8.0，代码一行没抄。下面的比对就是为这个结论提供依据。

逐文件比对（忽略空行、注释、`import`、`package` 后的有效行集合，交集 / 较大集合）：

| 模组 | 本项目行数 | v8 行数 | 有效行重合 |
|---|---|---|---|
| `PitchDisplayMod` | 40 | 31 | **47%** |
| `YawDisplayMod` | 41 | 31 | **47%** |
| `NoJumpDelayMod` | 36 | 20 | **25%** |
| `JumpResetIndicatorMod` | 76 | 68 | **6%** |
| `SnapTapMod` | 124 | 53 | **5%** |

### 三处硬证据

**1. 事件系统不同（不可能是同一份代码）**

`PitchDisplayMod` 逐字对比：

```java
// 本项目 management/mods/impl/PitchDisplayMod.java（40 行）
public class PitchDisplayMod extends SimpleHUDMod {

    private BooleanSetting iconSetting = new BooleanSetting(TranslateText.ICON, this, true);

    public PitchDisplayMod() {
        super(TranslateText.PITCH_DISPLAY, TranslateText.PITCH_DISPLAY_DESCRIPTION);
    }

    @EventTarget
    public void onRender2D(EventRender2D event) { this.draw(); }

    @Override
    public String getText() {
        if (mc.thePlayer == null) { return null; }
        return String.format(Locale.US, "Pitch: %.1f", mc.thePlayer.rotationPitch);
    }

    @Override
    public String getIcon() { return iconSetting.isToggled() ? Icon.MOVE : null; }
}

// Soar 8.0 impl/hud/PitchDisplayMod.java（31 行）
public class PitchDisplayMod extends SimpleHUDMod {

    private DecimalFormat df = new DecimalFormat("0.##");

    public PitchDisplayMod() {
        super("mod.pitchdisplay.name", "mod.pitchdisplay.description", Icon.ARROW_UPWARD);
    }

    public EventBus.EventListener<RenderSkiaEvent> onRenderSkia = event -> { this.draw(); };

    @Override
    public String getText() { return "Pitch: " + df.format(client.player.getPitch()); }

    @Override
    public String getIcon() { return Icon.ARROW_UPWARD; }
}
```

差异项：`@EventTarget` 注解 vs `EventBus.EventListener` 函数式字段、`EventRender2D` vs `RenderSkiaEvent`、
`String.format("Pitch: %.1f")` vs `"Pitch: " + DecimalFormat("0.##")`、
`mc.thePlayer.rotationPitch` vs `client.player.getPitch()`、`Icon.MOVE`（可开关）vs `Icon.ARROW_UPWARD`（固定）、
**有图标设置项 vs 无任何设置项**、构造器 2 参 vs 3 参（v8 把图标塞进构造器）。
47% 重合全部来自 `"Pitch: "` 字面量、类名、`SimpleHUDMod` 继承关系这类无法回避的公共部分。

**2. 实现结构不同**

| 模组 | 本项目的实现方式 | Soar 8.0 的实现方式 |
|---|---|---|
| `SnapTapMod` | 124 行真实实现：`adSetting`/`wsSetting` 两个开关、`adDown/wsDown/adTime/wsTime` 四组数组、`onUpdate(EventUpdate)` 里用 `KeyBinding.setKeyBindState` 做「后按优先」，`onEnable` 重置、`onDisable` 全部释放 | 53 行纯状态容器：4 个 `long` 字段 + getter/setter，**一行按键逻辑都没有**，逻辑在 Mixin 里 |
| `NoJumpDelayMod` | 36 行：`onLivingUpdate(EventLivingUpdate)` 取 `event.getEntity()`，判断 `onGroundSetting`，调 `((IMixinEntityLivingBase) entity).setJumpTicks(0)` | 20 行空壳：只有 `instance` 与构造器，无任何方法 |
| `JumpResetIndicatorMod` | 76 行：`onDamageEntity(EventDamageEntity)` 记录 `triggerTime`，`onRender2D` 按 `durationSetting`（300-3000ms，默认 900）淡出提示 | 68 行：`RenderSkiaEvent` 里比较 `hurtAge`/`jumpAge` 两个 tick 计数，输出 `"Perfect!"` / `"Late: N Tick"` / `"No Jump"` 文本，设置有 `maxtick`（1-100） |
| `YawDisplayMod` | 41 行：`MathHelper.wrapAngleTo180_float(mc.thePlayer.rotationYaw)`，`String.format("Yaw: %.1f")`，图标 `Icon.COMPASS` 可开关 | 31 行：`Math.abs(client.player.getYaw() % 90)`，`DecimalFormat("0.##")`，图标 `Icon.ARROW_RANGE` 固定 |

同一个「起跳重置指示」，本项目是**被打时按时间窗淡出图形**，v8 是**按 tick 差判定并输出文本评级**——
判定模型都不一样，不可能是同一份代码改的。

**3. 构造器签名不同（整个模组体系的区别）**

- 本项目：`super(TranslateText.X, TranslateText.X_DESCRIPTION, ModCategory.PLAYER)`
- v8：`super("mod.x.name", "mod.x.description", Icon.KEYBOARD_KEYS, ModCategory.PLAYER)`

参数个数与语义都不同，源码层面无法互相搬运。

### 反向核查：v8 特征名在本项目的来源

| v8 里的名字 | 本项目命中位置 | 来源判定 |
|---|---|---|
| `MusicWaveform` | `management/music/MusicWaveform.java` | 上游 `cd02a9e` 已有 |
| `HitDelayFix` | `HitDelayFixMod.java` | 上游已有（且 v8 也保留，重合 88%） |
| `Stopwatch` | `StopwatchMod.java` | 上游已有（v8 重合 68%） |
| `Taplook` | `TaplookMod.java` | 上游已有（v8 重合 28%） |
| `AutoGG` | `HypixelMod.java` 内的设置项 | 上游已有 |
| `Bedwars` | `QuickPlayManager` 的 `BedwarsQuickPlay` | 上游已有，是快捷加入不是战绩面板 |

### 创作来源（功能 vs 代码，分开说）

| 层次 | 结论 | 依据 |
|---|---|---|
| **代码** | 本项目没有任何一行来自 Soar 8.0 | 事件系统、图标体系、设置项模型、构造器签名四者全不同；行重合 5%-47% 全为公共骨架（类名、`"Pitch: "` 字面量、`SimpleHUDMod` 继承关系） |
| **功能创意** | 5 个同名模组（SnapTap / JumpResetIndicator / NoJumpDelay / Pitch / Yaw）的想法来自 8.0 | 维护者确认：反编译 8.0 看到效果，按 1.8.9 架构重新设计实现 |
| **许可后果** | 功能创意不受版权保护，只有代码表达受保护；本仓库仍按 LGPL-3.0 单独授权 | 创意/实现二分是通例；本项目未取用 8.0 的 MIT 代码，因此不产生 MIT 与 LGPL 混同 |

8.0 的许可是 MIT、本项目是 LGPL-3.0。因为**没有复制 8.0 的源码**，两边不存在许可混同；
即使有，MIT 也允许并入更严格的许可（保留原作者声明即可），不会破坏本项目的 LGPL 分发。
本文件仍如实标注创意来源，避免读者误以为这 5 个功能是原创。

**结论：本项目没有任何一行代码来自 Soar 8.0，但有 5 个功能的创意来自 8.0。**
v8 独有的其余 9 个真模组（AutoGG、Bedwars 战绩、BossBar、CustomHand、ForceMainHand、Particles、
ProtocolVersion、MusicWaveform 波形、BloodParticle）本项目一个都没做；
从 8.0 借来的这些功能名，在本项目里的实际代码载体全部早于 fork 存在。

## 四、本项目相对上游新增的 13 个模组

全部在导入提交 `ccf27ee`（2025-12-05）就存在，**不是后来加的**：

| 模组 | 行数 | 说明 |
|---|---|---|
| `DangoSongCardMod` | 503 | 歌曲卡片 |
| `NametagsMod` | 622 | 名牌（血条 / 距离 / ping / 背景 / 自身） |
| `DangoIslandMod` | 350 | 音乐岛 |
| `MenuBlurMod` | 230 | 菜单背景实时模糊，半径 0-40 |
| `ScriptHudMod` | 219 | 脚本 HUD |
| `CustomSkyMod` | 142 | 自定义天空 |
| `PlayerTrailMod` | 128 | 玩家拖尾 |
| `SnapTapMod` | 124 | 后按优先，见上节 |
| `JumpResetIndicatorMod` | 76 | 起跳间隔提示 |
| `ClickGuiMod` | 65 | 模组菜单重绘 |
| `YawDisplayMod` | 41 | 显示 yaw |
| `PitchDisplayMod` | 40 | 显示 pitch |
| `NoJumpDelayMod` | 36 | 起跳无延迟 |

## 五、能力对照（同一领域，两边做法不同）

| 领域 | 上游 / 本项目 | Soar 8.0 |
|---|---|---|
| 模组菜单 | 自绘 NanoVG 面板 + 分类岛（`CategoryIslandRenderer`）+ 首页音乐卡 | Skia Material3 组件（41 类）+ `ModMenuSettings` |
| HUD 基类 | `HUDMod` / `SimpleHUDMod` + 拖拽编辑（`GuiEditHUD`）+ 锚点 | `api/hud/HUDMod`，拖拽走 `HUDModSettings` |
| 音乐 | 本地 mp3（mp3agic + JavaFX）+ 可选 DangoMusic 桥接 | `MusicWaveformMod` + 自带 FLAC 解码（`libraries/flac` 44 类） |
| 协议版本 | vendored ViaVersion / ViaBackwards / ViaRewind + 自研 `ViaLoadingBase` | ViaFabricPlus 4.0.2 |
| 浏览器 | 已删除（原 MCEF / JCEF） | `browser/JCefBrowser`（1 个类，JCef） |
| 聊天 | 翻译（Bing `ttranslatev3`）+ 绿色后缀点击翻译 + 光标修复 | 无对应实现 |
| Discord | `DiscordRPCMod` | `libraries/discordipc` 17 类 |
| 资源包支持 | 上游无，本项目无 | `libraries/resourcepack` 25 类 |

**不是一方替代另一方**，是两套独立实现。

## 六、结论

1. 本项目是 **LGPL-3.0 的 1.8.9 客户端**，v8 是 **MIT 的 1.21.4 客户端**。两边代码不互通。
2. 本项目**没有复制** 8.0 的任何源码。5 个同名模组是同名不同实现，判定依据是事件系统、图标体系、
   设置项、实现结构、构造器签名五者全不同，行重合度 5%-47% 均来自公共骨架。
3. 但**功能创意有 5 项来自 8.0**：SnapTapMod、JumpResetIndicatorMod、NoJumpDelayMod、
   PitchDisplayMod、YawDisplayMod。做法是反编译 8.0 看到效果后，按 1.8.9 架构重新实现。
   创意不受版权保护，故不影响许可判定；此处如实标注来源，不让读者误以为是原创。
4. v8 独有的其余真模组（AutoGG、Bedwars 战绩、BossBar、CustomHand、ForceMainHand、
   Particles、ProtocolVersion、MusicWaveform 波形、BloodParticle）本项目**一个都没做**。
5. 反过来，本项目相对于上游新增的其余 8 个模组也**没有一个**出现在 v8 里，属自研。
   两边是平行演化，不是派生关系。
