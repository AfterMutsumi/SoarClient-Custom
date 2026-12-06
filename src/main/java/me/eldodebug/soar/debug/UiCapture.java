package me.eldodebug.soar.debug;

import me.eldodebug.soar.Soar;
import me.eldodebug.soar.gui.modmenu.GuiModMenu;
import me.eldodebug.soar.gui.modmenu.category.Category;
import me.eldodebug.soar.gui.modmenu.category.impl.HomeCategory;
import me.eldodebug.soar.gui.modmenu.category.impl.ModuleCategory;
import me.eldodebug.soar.gui.modmenu.category.impl.MusicCategory;
import me.eldodebug.soar.gui.modmenu.category.impl.SettingCategory;
import me.eldodebug.soar.logger.SoarLogger;
import me.eldodebug.soar.management.nanovg.font.Fonts;
import me.eldodebug.soar.management.mods.impl.FPSBoostMod;
import me.eldodebug.soar.management.mods.impl.MenuBlurMod;
import me.eldodebug.soar.management.profile.MenuPrefs;
import me.eldodebug.soar.management.language.Language;
import me.eldodebug.soar.management.mods.Mod;
import me.eldodebug.soar.management.mods.ModManager;
import me.eldodebug.soar.utils.MathUtils;
import me.eldodebug.soar.utils.SearchUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.gui.inventory.GuiCrafting;
import net.minecraft.client.gui.inventory.GuiFurnace;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;

import java.nio.ByteBuffer;

/**
 * 自动化视觉验收用的调试钩子。
 *
 * <p>这台机器上抓不到 LWJGL 窗口的 GL 内容：GDI 拿到的永远是「白底 + 黑框」的
 * 未绘制 backing，桌面上换四个不同构建抓出来逐字节相同；而 keybd_event 抢焦点
 * 又会被终端反复抢回去。唯一可靠的取证方式是让客户端自己走流程并自己落盘截图。</p>
 *
 * <p>仅在 JVM 参数 -Dsoar.uicapture=true 时启用，正常启动完全不做任何事。</p>
 */
public class UiCapture {

    private static final boolean ENABLED = Boolean.getBoolean("soar.uicapture");

    /**
     * 先建一个超平坦创造世界再开菜单。
     *
     * <p>坐在主菜单上截图时，菜单背后只有一张很暗的全景图 —— 顶部磨砂即便真的在
     * 跑，背后也没有任何可辨认的纹理，读起来依旧是一块白板。只有在世界里，磨砂
     * 才有「草地/天空被糊开」的样子可以判读。</p>
     */
    private static final boolean WITH_WORLD = Boolean.getBoolean("soar.uicapture.world");

    private static int tick;

    /** 已经触发过建世界。 */
    private static boolean worldRequested;

    /** 世界已经进得去、可以开始截图序列。 */
    private static boolean worldReady;

    /** 世界模式下的截图序列计数（与 tick 分开，避免等世界加载时把 40/80 这些点错过）。 */
    private static int seq;

    /** 调试开关：把遮罩纵向翻转，用来验证 shader 里的 texCoord 朝向。 */
    private static boolean frostInverted;

    /** 调试开关：把模糊半径压到 0，用来证明「顶部那块确实是模糊」而不是纯色渐变。 */
    private static boolean blurProbeOff;

    public static boolean isFrostInverted() {
        return frostInverted;
    }

    public static boolean isBlurProbeOff() {
        return blurProbeOff;
    }

    public static void setFrostInverted(boolean inverted) {
        frostInverted = inverted;
    }

    public static void setBlurProbeOff(boolean off) {
        blurProbeOff = off;
    }

    public static boolean isEnabled() {
        return ENABLED;
    }

    /** 由 SoarHandler.onTick 每 tick 调用一次。 */
    public static void tick() {

        if (!ENABLED) {
            return;
        }

        tick++;

        Minecraft mc = Minecraft.getMinecraft();

        // 看门狗：这套钩子只在无人值守的截图会话里开，窗口没人点关，跑完不退出
        // 就会一直空转到天亮（真挂过 5 小时）。6000 tick 约 5 分钟，远超正常
        // 流程（建世界最多等 2400 tick，截图序列 526 tick）。
        if (tick > 6000) {
            SoarLogger.info("[uicapture] watchdog timeout at tick " + tick + ", shutting down");
            shutdownNow();
            return;
        }

        if (WITH_WORLD) {

            if (!worldRequested) {
                if (tick >= 20) {
                    worldRequested = launchWorld(mc);
                }
                return;
            }

            if (!worldReady) {
                if (mc.theWorld != null && mc.currentScreen == null) {
                    worldReady = true;
                    seq = 0;
                    SoarLogger.info("[uicapture] world ready");
                } else if (tick > 2400) {
                    worldReady = true;
                    seq = 0;
                    SoarLogger.info("[uicapture] world wait timeout, continue anyway");
                }
                return;
            }

            seq++;
            runSequence(mc, seq);
            return;
        }

        runSequence(mc, tick);
    }

    private static boolean launchWorld(Minecraft mc) {
        try {
            if (mc.theWorld != null) {
                return true;
            }

            // GameType 用静态工厂取：这份 mcp jar 里 WorldSettings$GameType 的
            // InnerClasses 名字被重映射成了 a，javac 不认 WorldSettings.GameType 这写法。
            WorldSettings settings = new WorldSettings(4321L, WorldSettings.getGameTypeById(1),
                    true, false, WorldType.FLAT);
            settings.setWorldName("uicapture");
            settings.enableCommands();

            mc.launchIntegratedServer("uicapture", "uicapture", settings);
            SoarLogger.info("[uicapture] launching flat capture world");
            return true;
        } catch (Throwable t) {
            t.printStackTrace();
            SoarLogger.info("[uicapture] world launch failed");
            return false;
        }
    }

    private static void runSequence(Minecraft mc, int step) {

        switch (step) {
            case 40:
                openMenu(mc);
                dumpTheme();
                break;
            case 80:
                shot("ui-home");
                break;
            case 84:
                gotoCategory(mc, ModuleCategory.class);
                break;
            case 120:
                shot("ui-module");
                break;
            case 124:
                gotoCategory(mc, SettingCategory.class);
                break;
            case 160:
                shot("ui-setting");
                break;
            case 164:
                gotoCategory(mc, MusicCategory.class);
                break;
            case 200:
                shot("ui-music");
                break;
            case 204:
                gotoCategory(mc, ModuleCategory.class);
                break;
            case 240:
                shot("ui-module2");
                break;
            case 244:
                shot("ui-frost-on");
                break;
            case 248:
                // 对照：同样一帧、同样分类，只把模糊半径压到 0。
                // 两张图在顶部那一带的差异就是「模糊本身」贡献的像素。
                blurProbeOff = true;
                SoarLogger.info("[uicapture] blur probe off");
                break;
            case 284:
                shot("ui-frost-off");
                break;
            case 288:
                blurProbeOff = false;
                SoarLogger.info("[uicapture] sequence finished");
                break;
            case 292:
                // 合入的 DangoMusic 界面：走它自己的入口（LegacyPlatform.openMusicScreen），
                // 与玩家点「DangoMusic」按钮时执行的完全是同一条路径。
                me.eldodebug.soar.integration.dango.DangoBridge.openScreen(mc.currentScreen);
                break;
            case 320:
                shot("ui-dango");
                break;
            case 340:
                if (mc.currentScreen != null) {
                    mc.displayGuiScreen(null);
                }
                SoarLogger.info("[uicapture] dango screen closed, available="
                    + me.eldodebug.soar.integration.dango.DangoBridge.isAvailable());
                break;
            case 400:
                // 关掉所有 GUI 后再截：Dango 的 DynamicIsland / SongCard 是挂在
                // WorldRenderEndEvent 上的 HUD，之前每张图都带着整屏菜单，必然被盖掉。
                // 这里留 60 tick（约 3 秒）让弹簧把 w/h 从 0 长到目标尺寸。
                shot("ui-hud");
                break;
            case 420:
                openContainer(mc, "inventory");
                break;
            case 430:
                logBlurState("inventory");
                shot("ui-inv");
                break;
            case 434:
                openContainer(mc, "chest");
                break;
            case 444:
                logBlurState("chest");
                shot("ui-chest");
                break;
            case 448:
                openContainer(mc, "crafting");
                break;
            case 458:
                logBlurState("crafting");
                shot("ui-crafting");
                break;
            case 462:
                openContainer(mc, "furnace");
                break;
            case 472:
                logBlurState("furnace");
                shot("ui-furnace");
                break;
            case 476:
                mc.displayGuiScreen(null);
                SoarLogger.info("[uicapture] container closed, blurring=" + blurring());
                break;
            case 477:
                // 聊天模糊。MixinGuiChat 是独立于 MixinGuiScreen 的一条线
                // （GuiChat 被 MixinGuiScreen 显式排除，自己 inject 一次），
                // 之前几轮一直没实测，这里补上。
                mc.displayGuiScreen(new net.minecraft.client.gui.GuiChat());
                SoarLogger.info("[uicapture] opened chat");
                break;
            case 478:
                logBlurState("chat");
                shot("ui-chat");
                break;
            case 479:
                mc.displayGuiScreen(null);
                SoarLogger.info("[uicapture] chat closed, blurring=" + blurring());
                break;
            case 480:
                // ESC 暂停菜单。它自己会调 drawDefaultBackground()（75% 深灰），
                // 若不拦掉那一层，背后的模糊会被压成一片黑。这里构造真实的
                // GuiIngameMenu，走的是玩家按 ESC 的同一个类。
                mc.displayGuiScreen(new net.minecraft.client.gui.GuiIngameMenu());
                SoarLogger.info("[uicapture] opened pause menu");
                break;
            case 484:
                logBlurState("pause");
                shot("ui-pause");
                break;
            case 488:
                mc.displayGuiScreen(null);
                SoarLogger.info("[uicapture] pause menu closed, blurring=" + blurring());
                break;
            case 490:
                openMenu(mc);
                break;
            case 500:
                savedScale = MenuPrefs.getInstance().getMenuScale();
                SoarLogger.info("[uicapture] scale baseline " + savedScale + " target=" + designScale());
                shot("ui-scale-base");
                break;
            case 502:
                setScale(0.6F, "down");
                break;
            case 504:
                shot("ui-scale-down-a");
                break;
            case 506:
                shot("ui-scale-down-b");
                break;
            case 512:
                SoarLogger.info("[uicapture] after down anim target=" + designScale());
                shot("ui-scale-down-done");
                break;
            case 514:
                setScale(1.45F, "up");
                break;
            case 516:
                shot("ui-scale-up-a");
                break;
            case 518:
                shot("ui-scale-up-b");
                break;
            case 524:
                SoarLogger.info("[uicapture] after up anim target=" + designScale());
                shot("ui-scale-up-done");
                break;
            case 526:
                MenuPrefs.getInstance().setMenuScale(savedScale);
                if (mc.currentScreen instanceof GuiModMenu) {
                    ((GuiModMenu) mc.currentScreen).refreshLayout();
                }
                SoarLogger.info("[uicapture] scale restored " + savedScale);
                break;
            case 528:
                armParticleProbe(mc);
                break;
            case 534:
                reportParticleProbe();
                break;
            case 540:
                // 「关模糊开关立即停」的取证。先开背包截一张开着的，再把
                // MenuBlurMod 整个关掉截一张。两张的差别是决定性的：开着时
                // 世界被磨砂、只压一层极淡的底；关掉后 blurring 立刻变 false，
                // MixinGuiContainer 会退回原版那层深灰底。同一台机器、同一个
                // 界面、只差一个开关。
                openContainer(mc, "inventory");
                break;
            case 550:
                logBlurState("bluroff-on");
                shot("ui-bluroff-on");
                break;
            case 553: {
                MenuBlurMod offMod = MenuBlurMod.getInstance();
                if (offMod != null) {
                    offMod.setToggled(false);
                    SoarLogger.info("[uicapture] menu blur toggled off");
                }
                break;
            }
            case 560:
                logBlurState("bluroff-off");
                shot("ui-bluroff-off");
                break;
            case 563: {
                MenuBlurMod restoreMod = MenuBlurMod.getInstance();
                if (restoreMod != null) {
                    restoreMod.setToggled(true);
                    SoarLogger.info("[uicapture] menu blur toggled back on");
                }
                mc.displayGuiScreen(null);
                break;
            }
            case 570:
                openMenu(mc);
                break;
            case 590:
                // 动画中途反向。先往小改，4 tick 之后（240ms 动画的前 1/5）
                // 再改大。若补间起点取的是「此刻屏幕上的尺寸」，宽度会连续
                // 掉头；若每帧都从上一段的起点重算，这里会看到一次回跳。
                savedScale = MenuPrefs.getInstance().getMenuScale();
                setScale(0.6F, "reverse-down");
                break;
            case 594:
                setScale(1.45F, "reverse-up");
                break;
            case 596:
                logScaleState("rev-a");
                shot("ui-scale-rev-a");
                break;
            case 600:
                logScaleState("rev-b");
                shot("ui-scale-rev-b");
                break;
            case 612:
                logScaleState("rev-done");
                shot("ui-scale-rev-done");
                break;
            case 616:
                MenuPrefs.getInstance().setMenuScale(savedScale);
                if (mc.currentScreen instanceof GuiModMenu) {
                    ((GuiModMenu) mc.currentScreen).refreshLayout();
                }
                SoarLogger.info("[uicapture] reverse test scale restored " + savedScale);
                break;
            case 620:
                // 半径横向对比。任务书要求 14 / 18 / 22 / 26 各截一张，
                // 同一界面、同一个世界，唯一的差别就是半径。
                savedRadius = MenuBlurMod.getInstance() == null
                    ? 22.0F : MenuBlurMod.getInstance().getRadiusSetting().getValueFloat();
                openContainer(mc, "inventory");
                break;
            case 645:
                // 淡入时长是 fade 设置（默认 1 秒），打开界面后 20 tick 内
                // updateFade 会把半径乘成小数。上一轮在淡入没走完时就截图，
                // 四档半径被压成 2.6~4.9 像素，当然看不出差别。
                // 这里先空等到 25 tick（1.25 秒）让 fade 到 1.0 再开始扫。
                setRadius(0.0F, "r0");
                break;
            case 648:
                shot("ui-radius-0");
                break;
            case 650:
                setRadius(10.0F, "r10");
                break;
            case 653:
                shot("ui-radius-10");
                break;
            case 655:
                setRadius(22.0F, "r22");
                break;
            case 658:
                shot("ui-radius-22");
                break;
            case 660:
                setRadius(40.0F, "r40");
                break;
            case 663:
                shot("ui-radius-40");
                break;
            case 670:
                // 半径那一段收尾时把界面关了，点击测试必须先把菜单重新打开，
                // 并给它 10 tick 落到基准尺寸，否则量到的是「刚 open 的中间态」。
                openMenu(mc);
                break;
            case 680:
                // 动画中间帧点击命中。先往小改，2 tick 后（240ms 动画的前 1/12）
                // 在「按这一帧显示尺寸算出来的」导航项位置上点一下。
                savedScale = MenuPrefs.getInstance().getMenuScale();
                setScale(0.6F, "clicktest-down");
                break;
            case 682:
                clickNav(mc, 1, "click-mid-down");
                break;
            case 686:
                // 负对照：同一个动画帧，点在导航栏上方空白处，不应该换分类。
                // 没有这一条，无法排除「任何一次点击都会换分类」的假阳性。
                clickBlank(mc, "click-mid-down-blank");
                break;
            case 690:
                setScale(1.45F, "clicktest-up");
                break;
            case 692:
                clickNav(mc, 2, "click-mid-up");
                break;
            case 696:
                clickBlank(mc, "click-mid-up-blank");
                break;
            case 700:
                MenuPrefs.getInstance().setMenuScale(savedScale);
                if (mc.currentScreen instanceof GuiModMenu) {
                    ((GuiModMenu) mc.currentScreen).refreshLayout();
                }
                SoarLogger.info("[uicapture] click test scale restored " + savedScale);
                break;
            case 702:
                // 改 GUI Scale 必须在原生 1100x630 上测，而且只能拿 1 和 2 比。
                // 原版 ScaledResolution 会把缩放因子一路往下减，直到
                // scaledWidth >= 320 且 scaledHeight >= 240：
                //   630/3 = 210 < 240 → guiScale=3 实际退化成 2，
                // 所以 3 与 2 量出来必然一样，只有 1（1100x630）与 2（550x315）是真两档。
                savedGuiScale = mc.gameSettings.guiScale;
                setGuiScale(mc, 1, "gs1");
                break;
            case 704:
                shot("ui-gs1");
                break;
            case 706:
                setGuiScale(mc, 2, "gs2");
                break;
            case 708:
                shot("ui-gs2");
                break;
            case 709:
                setGuiScale(mc, savedGuiScale, "gs-restore");
                break;
            case 711:
                // 改分辨率后 blur 重建。走 Display.setDisplayMode 就是玩家拖窗口边
                // 真正会触发的路径：下一 tick Minecraft.checkWindowResize 发现
                // Display.wasResized()，改写 displayWidth/Height 并重建主 framebuffer。
                // 菜单此时是开着的，所以下一帧 BlurRenderer.acquire() 一定会看到
                // builtWidth/Height 不等于新的显示尺寸，从而走 resize()。
                resizeWindow(mc, 700, 400);
                break;
            case 713:
                SoarLogger.info("[uicapture] after resize display="
                    + mc.displayWidth + "x" + mc.displayHeight);
                break;
            case 715:
                // 早拍一张：距 resize 只有 4 tick（约 200ms），比开场动画的 320ms 短。
                // 如果 onResize 覆写没生效、动画又被重播，这一张必然是半透明的；
                // 反过来这张就已经实心，才能证明「不再重播」，而不是「等它播完了」。
                SoarLogger.info("[uicapture] resize early display="
                    + mc.displayWidth + "x" + mc.displayHeight);
                shot("ui-resized-early");
                break;
            case 722:
                // 必须等几帧：Display.setDisplayMode 只是请求，Minecraft 下一帧
                // checkWindowResize 才真正换尺寸，BlurRenderer 也要在那一刻才重建
                // framebuffer。上一版在同一 tick 内截图，读到的还是空 framebuffer，
                // 存出来是一张 894 字节的纯黑图。
                SoarLogger.info("[uicapture] resize settled display="
                    + mc.displayWidth + "x" + mc.displayHeight);
                shot("ui-resized");
                break;
            // ---- 中文输入验证 ----
            // 走的是真实 IME 路径：IME 上屏时 Windows 发 WM_CHAR，LWJGL 的
            // WindowsDisplay.handleChar 把它变成 key=0 / state=false 的键盘事件
            // 塞进 event_queue。这里用反射把同一形状的 18 字节事件直接放进队列，
            // 后面的 runTick 键盘循环、@Inject 补投递、CompTextBoxBase 全部照真跑。
            case 724:
                gotoCategory(mc, ModuleCategory.class);
                break;
            case 726:
                if (mc.currentScreen instanceof GuiModMenu) {
                    GuiModMenu menu = (GuiModMenu) mc.currentScreen;
                    Category cat = menu.getCurrentCategory();
                    SoarLogger.info("[uicapture] cn test category=" + cat.getName()
                        + " showSearchBox=" + cat.isShowSearchBox()
                        + " subPageOpen=" + cat.isSubPageOpen());
                    if (cat.isShowSearchBox() && !cat.isSubPageOpen()) {
                        cat.getSearchBox().setText("");
                        cat.getSearchBox().setFocused(true);
                        SoarLogger.info("[uicapture] cn test search box focused="
                            + cat.getSearchBox().isFocused());
                    }
                } else {
                    SoarLogger.warn("[uicapture] cn test screen is not mod menu");
                }
                break;
            case 730:
                injectKeyboardEvent('中');
                break;
            case 734:
                logSearchText("after-zhong");
                break;
            case 738:
                injectKeyboardEvent('文');
                break;
            case 742:
                logSearchText("after-zhongwen");
                shot("ui-cn-typed");
                break;
            case 746:
                // 中文界面下按英文名搜索。切语言会重建整个菜单文案，所以先记下原语言。
                cnSavedLanguage = Soar.getInstance().getLanguageManager().getCurrentLanguage();
                Soar.getInstance().getLanguageManager().setCurrentLanguage(Language.CHINESE);
                SoarLogger.info("[uicapture] language switched to "
                    + Soar.getInstance().getLanguageManager().getCurrentLanguage().getId());
                break;
            case 750:
                probeEnglishSearch("keystrokes");
                probeEnglishSearch("fps");
                break;
            case 754:
                probeEnglishSearch("按键");
                shot("ui-cn-search");
                break;
            case 758:
                Soar.getInstance().getLanguageManager().setCurrentLanguage(cnSavedLanguage);
                SoarLogger.info("[uicapture] language restored to " + cnSavedLanguage.getId());
                break;
            // ---- 窗口放大后点击对齐验证 ----
            // 前面的 clickNav 直接调 menu.mouseClicked，把原版 GuiScreen.handleMouseInput
            // 里那一步「像素 → scaled 坐标」的换算绕了过去，所以它测不出
            // 「窗口变了而 GuiScreen 自己的 width/height 没跟着变」。
            // 这一段改成往 LWJGL 鼠标事件队列里塞真事件，让原版换算照跑一遍。
            case 760:
                logGeometry("before-enlarge");
                resizeWindow(mc, 1200, 700);
                break;
            case 772:
                logGeometry("after-enlarge");
                // 点第 3 项（Click GUI），当前停在「模块」，点中就会换类，
                // before != now 才算真的命中，否则可能是恰好点回了原地。
                clickNavThroughInput(mc, 2, "click-after-enlarge");
                break;
            case 780:
                logInputClickResult("click-after-enlarge");
                break;
            case 782:
                resizeWindow(mc, 854, 480);
                break;
            case 792:
                logGeometry("after-shrink");
                clickNavThroughInput(mc, 0, "click-after-shrink");
                break;
            case 800:
                logInputClickResult("click-after-shrink");
                break;
            // ---- 首页两处可点区域 ----
            // 这两块的命中矩形都由 HomeCategory 自己算，所以直接喂设计坐标，
            // 让 GuiModMenu 那层照常做 scaled -> design 的换算，测的就是真实链路。
            case 806:
                probeHomeMusicCard(mc);
                break;
            case 810:
                logHomeProbeResult("click-music-card");
                break;
            case 814:
                probeVersionPill(mc);
                break;
            case 818:
                logHomeProbeResult("click-version-pill");
                break;
            case 822:
                shot("ui-changelog");
                break;
            case 826:
                // 悬浮窗开着的时候整支鼠标事件都被它接管，留着会挡住后面收尾
                if (mc.currentScreen instanceof GuiModMenu) {
                    GuiModMenu menu = (GuiModMenu) mc.currentScreen;
                    if (menu.isChangelogOverlayOpen()) {
                        menu.closeChangelogOverlay();
                    }
                }
                break;
            case 832:
                // 序列跑完必须自己退：留足余量让最后一张截图落盘，再走
                // Minecraft.shutdown()。它会把 running 置 false，主循环退出后
                // 由 shutdownMinecraftApplet 存盘并 System.exit(0)，与玩家点
                // 主菜单的「退出游戏」是同一条路径。
                SoarLogger.info("[uicapture] sequence complete, shutting down");
                shutdownNow();
                break;
            default:
                break;
        }
    }

    /**
     * 点首页右上那张播放卡的空白处。
     *
     * <p>命中矩形由 HomeCategory.getMusicCardLayout 现算，这里按同一套公式重建，
     * 取卡片左下角（控制按钮在正中，左下必然空白），点中应当跳到音乐分类。</p>
     */
    private static void probeHomeMusicCard(Minecraft mc) {

        if (!prepareHome(mc)) {
            return;
        }

        GuiModMenu menu = (GuiModMenu) mc.currentScreen;
        Category home = menu.getCategoryByClass(HomeCategory.class);

        // 公式与 HomeCategory 同源：MARGIN=24、GAP=14、hero 高 clamp(0.42,148,196)。
        float contentWidth = home.getWidth() - 48F;
        float contentHeight = (home.getY() + home.getHeight() - 16F) - (home.getY() + 16F);
        float heroHeight = MathUtils.clamp(contentHeight * 0.42F, 148F, 196F);
        float heroWidth = Math.max(300F, Math.min(contentWidth - 260F, (contentWidth - 14F) * 0.58F));
        float cardX = home.getX() + 24F + heroWidth + 14F;
        float cardY = home.getY() + 16F;
        float cardWidth = contentWidth - heroWidth - 14F;

        // 左下角往里收，避开底部的上一首/播放/下一首三颗按钮
        float designX = cardX + 16F;
        float designY = cardY + heroHeight - 12F;

        probeBefore = menu.getCurrentCategory();
        probeChangelogBefore = menu.isChangelogOverlayOpen();
        menu.mouseClicked(menu.toScreenX(designX), menu.toScreenY(designY), 0);
        probeAfter = menu.getCurrentCategory();
        probeChangelogAfter = menu.isChangelogOverlayOpen();

        SoarLogger.info("[uicapture] click-music-card rect=(" + cardX + "," + cardY
            + "," + cardWidth + "," + heroHeight + ") design=(" + designX + "," + designY + ")"
            + " before=" + probeBefore.getName() + " after=" + probeAfter.getName());
    }

    /**
     * 点首页 hero 卡上的版本胶囊，应当打开更新内容悬浮窗。
     *
     * <p>胶囊矩形同样由 HomeCategory.mouseClicked 现算，公式抄自同一处。</p>
     */
    private static void probeVersionPill(Minecraft mc) {

        if (!prepareHome(mc)) {
            return;
        }

        GuiModMenu menu = (GuiModMenu) mc.currentScreen;
        Category home = menu.getCategoryByClass(HomeCategory.class);

        float contentWidth = home.getWidth() - 48F;
        float contentHeight = (home.getY() + home.getHeight() - 16F) - (home.getY() + 16F);
        float heroHeight = MathUtils.clamp(contentHeight * 0.42F, 148F, 196F);
        float avatarSize = MathUtils.clamp(heroHeight * 0.40F, 52F, 76F);
        float textX = home.getX() + 24F + 22F + avatarSize + 18F;
        float textY = (home.getY() + 16F) + (heroHeight / 2F) - 38F;
        float pillWidth = Soar.getInstance().getNanoVGManager()
            .getTextWidth("SoarClient-Custom", 9.5F, Fonts.MEDIUM) + 22F;

        float designX = textX + (pillWidth / 2F);
        float designY = textY + 46F + 11F;

        probeBefore = home;
        probeChangelogBefore = menu.isChangelogOverlayOpen();
        menu.mouseClicked(menu.toScreenX(designX), menu.toScreenY(designY), 0);
        probeAfter = menu.getCurrentCategory();
        probeChangelogAfter = menu.isChangelogOverlayOpen();

        SoarLogger.info("[uicapture] click-version-pill pill=(" + textX + "," + (textY + 46F)
            + "," + pillWidth + ",22) design=(" + designX + "," + designY + ")"
            + " overlay=" + probeChangelogBefore + "->" + probeChangelogAfter);
    }

    /** 两次探针都要求菜单开着且停在首页；不满足就当场补到首页。 */
    private static boolean prepareHome(Minecraft mc) {

        if (!(mc.currentScreen instanceof GuiModMenu)) {
            SoarLogger.info("[uicapture] home probe skipped: no mod menu");
            return false;
        }

        GuiModMenu menu = (GuiModMenu) mc.currentScreen;
        Category home = menu.getCategoryByClass(HomeCategory.class);

        if (home == null) {
            SoarLogger.info("[uicapture] home probe skipped: no home category");
            return false;
        }

        if (menu.isChangelogOverlayOpen()) {
            menu.closeChangelogOverlay();
        }

        menu.setCurrentCategory(home);
        return true;
    }

    /**
     * 打印一次探针结果。
     *
     * <p>点击那一步只记现场，判定和落日志分开，避免同一步里既点又判、日志混在一起
     * 分不清是哪次点击产生的。</p>
     */
    private static void logHomeProbeResult(String label) {

        if (probeBefore == null || probeAfter == null) {
            SoarLogger.info("[uicapture] " + label + " result: no probe recorded");
            return;
        }

        boolean navigated = probeAfter != probeBefore;

        SoarLogger.info("[uicapture] " + label + " result"
            + " from=" + probeBefore.getName()
            + " to=" + probeAfter.getName()
            + " navigated=" + navigated
            + " overlay=" + probeChangelogBefore + "->" + probeChangelogAfter);
    }

    private static Category probeBefore;
    private static Category probeAfter;
    private static boolean probeChangelogBefore;
    private static boolean probeChangelogAfter;

    /** 尺寸动画取证前保存的原始菜单缩放，序列末尾还原。 */
    private static float savedScale = 1.0F;

    private static boolean blurring() {
        MenuBlurMod mod = MenuBlurMod.getInstance();
        return mod != null && mod.isBlurring();
    }

    /** GuiModMenu 当前**目标**尺寸（动画终点），不是这一帧正在显示的尺寸。 */
    private static float designScale() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen instanceof GuiModMenu) {
            return ((GuiModMenu) mc.currentScreen).getDesignScale();
        }
        return -1.0F;
    }

    /** 这一帧真正在渲染的尺寸。动画期间它与 designScale() 的差就是补间进度。 */
    private static float displayScale() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen instanceof GuiModMenu) {
            return ((GuiModMenu) mc.currentScreen).getDisplayScale();
        }
        return -1.0F;
    }

    /** 把「目标尺寸」与「这一帧显示尺寸」一起打出来，作为补间在跑的数值证据。 */
    private static void logScaleState(String label) {
        SoarLogger.info("[uicapture] " + label + " display=" + displayScale() + " target=" + designScale());
    }

    /** 半径横向对比期间保存的原始值，扫完还原，不污染玩家配置。 */
    private static float savedRadius = 22.0F;

    /** 改 GUI Scale 前的原值，测完还原。 */
    private static int savedGuiScale = 2;

    /** 改模糊半径并落一条日志，日志里的值就是这一张截图用的半径。 */
    private static void setRadius(float radius, String label) {
        MenuBlurMod mod = MenuBlurMod.getInstance();
        if (mod == null) {
            return;
        }
        mod.getRadiusSetting().setValue(radius);
        SoarLogger.info("[uicapture] radius " + label + " = " + mod.getRadiusSetting().getValueFloat());
    }

    /** 把 MenuBlurMod 的判定结果落进日志，作为容器界面确实进了模糊分支的文字证据。 */
    private static void logBlurState(String label) {
        Minecraft mc = Minecraft.getMinecraft();
        String name = mc.currentScreen == null ? "null" : mc.currentScreen.getClass().getSimpleName();
        SoarLogger.info("[uicapture] " + label + " screen=" + name + " blurring=" + blurring());
    }

    /**
     * 在动画中间帧模拟一次真实点击。
     *
     * <p>坐标不是硬编码的：先用 GuiModMenu 自己的 toScreenX/toScreenY 把
     * 「设计坐标下的导航项中心」换算成这一帧的屏幕像素，再走公开的
     * mouseClicked 入口 —— 与玩家真的按下鼠标是同一个方法、同一套命中换算。
     * 如果渲染用的 displayScale 与命中的 displayScale 不是同一个值，
     * 这里就会点空。</p>
     */

    /**
     * 聊天翻译按钮的可点区域验证。
     *
     * <p>drawChat 把整块聊天区上移了 8px，而点击命中是另一条路径
     * （GuiNewChat.getChatComponent）。两边只要差 8px，鼠标就要画在图标下方
     * 才能点中，也就是「画笔和可点区域对不上」。这里把一张带译文按钮的
     * 消息打进聊天栏，然后在图标实际绘制的那一行上逐像素扫一遍，
     * 看命中返回的是哪个组件。</p>
     */
    /**
     * 聊天翻译按钮的可点区域验证。
     *
     * <p>drawChat 把整块聊天区上移了 8px，而点击命中是另一条路径
     * （GuiNewChat.getChatComponent）。两边只要差 8px，鼠标就得画在图标下方
     * 才能点中，也就是「画笔和可点区域对不上」。这里打印一条真实带按钮的消息，
     * 然后把整屏扫一遍，看命中矩形落在哪几行上，与绘制的行位置对比。</p>
     */
    private static void clickNav(Minecraft mc, int index, String label) {

        if (!(mc.currentScreen instanceof GuiModMenu)) {
            SoarLogger.info("[uicapture] " + label + " skipped: no mod menu");
            return;
        }

        GuiModMenu menu = (GuiModMenu) mc.currentScreen;

        if (index >= menu.getCategories().size()) {
            SoarLogger.info("[uicapture] " + label + " skipped: index out of range");
            return;
        }

        Category target = menu.getCategories().get(index);
        Category before = menu.getCurrentCategory();

        // 与绘制同一份公式：navStart = y + 92，间距 = clamp((height-196)/n, 43..56)，
        // 图标中心 = itemY + 15，x 轴在导航栏正中。全部是设计坐标。
        float navPitch = Math.max(43F, Math.min(56F,
            (menu.getHeight() - 196F) / Math.max(1F, menu.getCategories().size())));
        float designX = menu.getX() + (menu.getRailWidth() / 2F);
        float designY = menu.getY() + 92F + (index * navPitch) + 15F;

        int screenX = menu.toScreenX(designX);
        int screenY = menu.toScreenY(designY);

        menu.mouseClicked(screenX, screenY, 0);

        SoarLogger.info("[uicapture] " + label
            + " display=" + displayScale() + " target=" + designScale()
            + " design=(" + designX + "," + designY + ")"
            + " screen=(" + screenX + "," + screenY + ")"
            + " from=" + before.getName() + " to=" + menu.getCurrentCategory().getName()
            + " hit=" + (menu.getCurrentCategory() == target));
    }

    /**
     * 改 GUI Scale 并让菜单立刻按新比例重排。
     *
     * <p>guiScale 不改 displayWidth/Height，所以模糊的 framebuffer 不用重建；
     * 它改的是 ScaledResolution 的换算比 —— 菜单的屏幕矩形、模糊 mask 的
     * frostEnd 都按 scaledHeight 算，两者必须一起跟着变。</p>
     */
    private static void setGuiScale(Minecraft mc, int scale, String label) {

        mc.gameSettings.guiScale = scale;

        if (mc.currentScreen instanceof GuiModMenu) {
            ((GuiModMenu) mc.currentScreen).refreshLayout();
        }

        SoarLogger.info("[uicapture] " + label + " guiScale=" + scale
            + " scaled=" + scaledWidth(mc) + "x" + scaledHeight(mc)
            + " display=" + mc.displayWidth + "x" + mc.displayHeight);
    }

    private static int scaledWidth(Minecraft mc) {
        return new net.minecraft.client.gui.ScaledResolution(mc).getScaledWidth();
    }

    /** 当前的缩放后高度，模糊 mask 用它把像素深度换算成 0~1 的比例。 */
    private static int scaledHeight(Minecraft mc) {
        return new net.minecraft.client.gui.ScaledResolution(mc).getScaledHeight();
    }

    /**
     * 改窗口尺寸，模拟玩家拖动窗口边缘。
     *
     * <p>不直接调 Minecraft.resize（private），而是改 Display 的尺寸 ——
     * 下一 tick 原版的 checkWindowResize() 会发现 wasResized() 为真，
     * 自己走完 displayWidth/Height 改写、主 framebuffer 重建、界面 onResize。
     * 这条路径与真人拖窗口完全一致。</p>
     */
    private static void resizeWindow(Minecraft mc, int width, int height) {

        try {
            org.lwjgl.opengl.Display.setDisplayMode(new org.lwjgl.opengl.DisplayMode(width, height));
            SoarLogger.info("[uicapture] requested window resize to " + width + "x" + height
                + " currentDisplay=" + mc.displayWidth + "x" + mc.displayHeight);
        } catch (org.lwjgl.LWJGLException error) {
            SoarLogger.info("[uicapture] window resize failed: " + error);
        }
    }

    /** 负对照：同一帧点在导航栏上方的标题区，分类不应改变。 */
    private static void clickBlank(Minecraft mc, String label) {

        if (!(mc.currentScreen instanceof GuiModMenu)) {
            SoarLogger.info("[uicapture] " + label + " skipped: no mod menu");
            return;
        }

        GuiModMenu menu = (GuiModMenu) mc.currentScreen;
        Category before = menu.getCurrentCategory();

        // 导航栏正上方 40 像素，落在标题栏区域，不属于任何导航项。
        int screenX = menu.toScreenX(menu.getX() + (menu.getRailWidth() / 2F));
        int screenY = menu.toScreenY(menu.getY() + 40F);

        menu.mouseClicked(screenX, screenY, 0);

        SoarLogger.info("[uicapture] " + label
            + " display=" + displayScale()
            + " screen=(" + screenX + "," + screenY + ")"
            + " category=" + menu.getCurrentCategory().getName()
            + " unchanged=" + (menu.getCurrentCategory() == before));
    }

    private static void setScale(float scale, String label) {
        Minecraft mc = Minecraft.getMinecraft();
        MenuPrefs.getInstance().setMenuScale(scale);
        if (mc.currentScreen instanceof GuiModMenu) {
            ((GuiModMenu) mc.currentScreen).refreshLayout();
        }
        SoarLogger.info("[uicapture] scale " + label + " request=" + scale + " target=" + designScale());
    }

    /** 直接构造真实容器界面，绕开方块与物品栏，只验证界面本身。 */
    private static void openContainer(Minecraft mc, String kind) {
        if (mc.thePlayer == null || mc.theWorld == null) {
            SoarLogger.info("[uicapture] no world, skip " + kind);
            return;
        }
        try {
            if ("inventory".equals(kind)) {
                mc.displayGuiScreen(new GuiInventory(mc.thePlayer));
            } else if ("chest".equals(kind)) {
                mc.displayGuiScreen(new GuiChest(mc.thePlayer.inventory,
                    new InventoryBasic("uicapture", false, 27)));
            } else if ("crafting".equals(kind)) {
                mc.displayGuiScreen(new GuiCrafting(mc.thePlayer.inventory, mc.theWorld));
            } else if ("furnace".equals(kind)) {
                mc.displayGuiScreen(new GuiFurnace(mc.thePlayer.inventory, new TileEntityFurnace()));
            }
            SoarLogger.info("[uicapture] opened container " + kind);
        } catch (Throwable t) {
            t.printStackTrace();
            SoarLogger.info("[uicapture] container " + kind + " failed");
        }
    }

    private static void dumpTheme() {
        try {
            SoarLogger.info("[uicapture] surface=" + me.eldodebug.soar.gui.modmenu.ModMenuTheme.surface()
                + " container=" + me.eldodebug.soar.gui.modmenu.ModMenuTheme.surfaceContainer()
                + " containerLow=" + me.eldodebug.soar.gui.modmenu.ModMenuTheme.surfaceContainerLow()
                + " onSurface=" + me.eldodebug.soar.gui.modmenu.ModMenuTheme.onSurface()
                + " onSurfaceVariant=" + me.eldodebug.soar.gui.modmenu.ModMenuTheme.onSurfaceVariant()
                + " primary=" + me.eldodebug.soar.gui.modmenu.ModMenuTheme.primary()
                + " isDark=" + me.eldodebug.soar.gui.modmenu.ModMenuTheme.isDark());
            Minecraft mc = Minecraft.getMinecraft();
            net.minecraft.client.gui.ScaledResolution sr = new net.minecraft.client.gui.ScaledResolution(mc);
            SoarLogger.info("[uicapture] guiScale=" + sr.getScaleFactor() + " scaled=" + sr.getScaledWidth() + "x" + sr.getScaledHeight()
                + " display=" + mc.displayWidth + "x" + mc.displayHeight
                + " world=" + (mc.theWorld != null));
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    private static void openMenu(Minecraft mc) {

        if (!(mc.currentScreen instanceof GuiModMenu)) {
            mc.displayGuiScreen(Soar.getInstance().getApi().getModMenu());
            SoarLogger.info("[uicapture] opened mod menu");
        }
    }

    private static void gotoCategory(Minecraft mc, Class<?> clazz) {

        if (!(mc.currentScreen instanceof GuiModMenu)) {
            SoarLogger.info("[uicapture] not in menu, skip " + clazz.getSimpleName());
            return;
        }

        GuiModMenu menu = (GuiModMenu) mc.currentScreen;
        Category category = menu.getCategoryByClass(clazz);

        if (category != null) {
            menu.setCurrentCategory(category);
            SoarLogger.info("[uicapture] category -> " + clazz.getSimpleName());
        }
    }

    /**
     * 收尾退出。
     *
     * <p>先走 {@code Minecraft.shutdown()}（与主菜单「退出游戏」同一条路径，会让
     * running 变 false，主循环结束后照常存盘、关 integrated server）。但这条路径
     * 依赖 JVM 里没有残留的非守护线程；客户端里有 CEF、音频、HTTP 一类后台线程，
     * 万一退不干净就又会挂着。所以再挂一个守护线程，60 秒后直接 halt。</p>
     */
    /**
     * 粒子视锥裁剪的实机验证。
     *
     * <p>光看「游戏没崩」分不清注入是生效还是静默失败，所以这里做一次对照实验：
     * 先记下 FPSBoost 与子开关的原值，强制打开，在**相机背后**撒一批粒子
     * （它们在视锥外，正确实现必须把它们全裁掉），跑几帧后把计数打进日志，
     * 最后把开关还原成玩家原来的值。</p>
     *
     * <p>为什么撒在背后：撒在视野里的粒子本来就该被画，测不出裁剪有没有做事；
     * 背后的粒子如果还被画，就说明 isBoxInFrustum 恒真、注入空转。</p>
     */
    private static void armParticleProbe(Minecraft mc) {

        if (mc.theWorld == null || mc.thePlayer == null) {
            SoarLogger.info("[uicapture] particle probe skipped: no world");
            probeSkipped = true;
            return;
        }

        FPSBoostMod mod = FPSBoostMod.getInstance();

        if (mod == null) {
            SoarLogger.info("[uicapture] particle probe skipped: no FPSBoostMod");
            probeSkipped = true;
            return;
        }

        probeWasModToggled = mod.isToggled();
        probeWasCullToggled = mod.getParticleCullSetting().isToggled();

        mod.setToggled(true);
        mod.getParticleCullSetting().setToggled(true);

        ParticleCullStats.resetTotals();

        // 先把界面关掉：界面开着时游戏处于暂停态，粒子的 tick 逻辑会被挂起，
        // 干扰判读。关掉之后是干干净净的一场正常世界渲染。
        mc.displayGuiScreen(null);

        // 相机背后 8 格，横着铺开一格，避免全部叠在同一个包围盒里。
        double yaw = Math.toRadians(mc.thePlayer.rotationYaw);
        double backX = Math.sin(yaw);
        double backZ = -Math.cos(yaw);

        int spawned = 0;

        for (int i = -4; i <= 4; i++) {
            double px = mc.thePlayer.posX + backX * 8.0D + backZ * i;
            double py = mc.thePlayer.posY + 1.0D;
            double pz = mc.thePlayer.posZ + backZ * 8.0D - backX * i;
            mc.theWorld.spawnParticle(EnumParticleTypes.FLAME, px, py, pz, 0.0D, 0.0D, 0.0D);
            spawned++;
        }

        // 再在正面放同样一批作对照：它们应该被正常渲染，不进 culled。
        for (int i = -4; i <= 4; i++) {
            double px = mc.thePlayer.posX - backX * 8.0D + backZ * i;
            double py = mc.thePlayer.posY + 1.0D;
            double pz = mc.thePlayer.posZ - backZ * 8.0D - backX * i;
            mc.theWorld.spawnParticle(EnumParticleTypes.FLAME, px, py, pz, 0.0D, 0.0D, 0.0D);
            spawned++;
        }

        SoarLogger.info("[uicapture] particle probe armed: spawned=" + spawned
            + " modWas=" + probeWasModToggled + " cullWas=" + probeWasCullToggled);
    }

    /** 打出探测结果并把开关还原，避免污染玩家的配置文件。 */
    private static void reportParticleProbe() {

        SoarLogger.info("[uicapture] particle probe result: tested=" + ParticleCullStats.totalTested
            + " culled=" + ParticleCullStats.totalCulled
            + " lastFrameTested=" + ParticleCullStats.tested
            + " lastFrameCulled=" + ParticleCullStats.culled);

        if (probeSkipped) {
            return;
        }

        FPSBoostMod mod = FPSBoostMod.getInstance();

        if (mod == null) {
            return;
        }

        mod.getParticleCullSetting().setToggled(probeWasCullToggled);
        mod.setToggled(probeWasModToggled);

        SoarLogger.info("[uicapture] particle probe restored: mod=" + probeWasModToggled
            + " cull=" + probeWasCullToggled);
    }

    private static boolean probeSkipped;
    private static boolean probeWasModToggled;
    private static boolean probeWasCullToggled;

    /** 中文界面验证前记录的语言，序列末尾还原。 */
    private static Language cnSavedLanguage = Language.ENGLISH;

    /**
     * 往 LWJGL 的键盘事件队列塞一个字符事件，形状与 IME 上屏完全一致。
     *
     * <p>LWJGL 2.9.4 的 `Keyboard` 没有公开的写入口，事件队列藏在
     * `WindowsDisplay.keyboard.event_queue` 这个包私有对象里。事件固定 18 字节：
     * int key / byte state / int char / long nanos / byte repeat。用反射把
     * `EventQueue.putEvent` 拿出来直接用，下一帧 `Display.update()` 触发
     * `Keyboard.poll()` 时会把它搬进 readBuffer，再由 `Keyboard.next()` 读走。</p>
     */
    private static void injectKeyboardEvent(char ch) {
        try {
            Class<?> displayClass = Class.forName("org.lwjgl.opengl.Display");
            java.lang.reflect.Field implField = displayClass.getDeclaredField("display_impl");
            implField.setAccessible(true);
            Object displayImpl = implField.get(null);

            java.lang.reflect.Field kbField = displayImpl.getClass().getDeclaredField("keyboard");
            kbField.setAccessible(true);
            Object keyboard = kbField.get(displayImpl);

            java.lang.reflect.Field eqField = keyboard.getClass().getDeclaredField("event_queue");
            eqField.setAccessible(true);
            Object eventQueue = eqField.get(keyboard);

            java.lang.reflect.Method putEvent = eventQueue.getClass()
                .getDeclaredMethod("putEvent", ByteBuffer.class);
            putEvent.setAccessible(true);

            ByteBuffer buf = ByteBuffer.allocate(18);
            buf.putInt(0);                    // keyCode：IME 字符事件恒为 0
            buf.put((byte) 0);                // keyState：false，正是原版丢弃的那批
            buf.putInt(ch);                   // 字符本体
            buf.putLong(System.nanoTime());   // 时间戳
            buf.put((byte) 0);                // repeat：false
            buf.flip();

            Object accepted = putEvent.invoke(eventQueue, buf);
            java.lang.reflect.Field queueField = eventQueue.getClass().getDeclaredField("queue");
            queueField.setAccessible(true);
            ByteBuffer rawQueue = (ByteBuffer) queueField.get(eventQueue);
            SoarLogger.info("[uicapture] injected char U+" + Integer.toHexString(ch)
                + " accepted=" + accepted + " queuePos=" + rawQueue.position()
                + " buffered=" + org.lwjgl.input.Keyboard.getNumKeyboardEvents());
        } catch (Throwable t) {
            SoarLogger.error("[uicapture] inject char failed: " + t, t instanceof Exception
                ? (Exception) t : new Exception(t));
        }
    }

    /** 上一次经真实鼠标队列发出的点击，用于下一 tick 回读结果。 */
    private static String pendingClickLabel;
    private static Category pendingClickTarget;
    private static Category pendingClickBefore;
    private static int pendingClickScreenX;
    private static int pendingClickScreenY;

    /**
     * 把当前窗口尺寸、GuiScreen 的 width/height（混淆后 l/m）、菜单几何一起打出来。
     *
     * <p>点击偏移的判定依据就是这里的三组数是否自洽：
     * GuiScreen.width 应该等于 scaledWidth，而不是菜单的设计宽度 938。</p>
     */
    private static void logGeometry(String label) {
        try {
            Minecraft mc = Minecraft.getMinecraft();
            GuiScreen screen = mc.currentScreen;
            SoarLogger.info("[uicapture] geom " + label
                + " display=" + mc.displayWidth + "x" + mc.displayHeight
                + " scaled=" + scaledWidth(mc) + "x" + scaledHeight(mc)
                + " screenW=" + (screen == null ? -1 : screen.width)
                + " screenH=" + (screen == null ? -1 : screen.height));

            if (screen instanceof GuiModMenu) {
                GuiModMenu menu = (GuiModMenu) screen;
                SoarLogger.info("[uicapture] geom-menu " + label
                    + " displayScale=" + menu.getDisplayScale()
                    + " design=" + menu.getWidth() + "x" + menu.getHeight()
                    + " rail=" + menu.getRailWidth());
            }
        } catch (Throwable t) {
            SoarLogger.error("[uicapture] log geometry failed: " + t,
                t instanceof Exception ? (Exception) t : new Exception(t));
        }
    }

    /**
     * 用真实鼠标事件点导航项：先算屏幕像素，再塞进 LWJGL 鼠标队列。
     *
     * <p>下一帧 Display.update() 会 Mouse.poll()，原版 runTick 里
     * GuiScreen.handleInput() 再用 handleMouseInput() 的
     * {@code Mouse.getEventX() * width / displayWidth} 把它换算成 scaled 坐标，
     * 最后才调 mouseClicked。这条链一旦 width 过期，换算就会偏 —— 正是要测的东西。</p>
     */
    private static void clickNavThroughInput(Minecraft mc, int index, String label) {

        if (!(mc.currentScreen instanceof GuiModMenu)) {
            SoarLogger.info("[uicapture] " + label + " skipped: no mod menu");
            return;
        }

        GuiModMenu menu = (GuiModMenu) mc.currentScreen;

        if (index >= menu.getCategories().size()) {
            SoarLogger.info("[uicapture] " + label + " skipped: index out of range");
            return;
        }

        float navPitch = Math.max(43F, Math.min(56F,
            (menu.getHeight() - 196F) / Math.max(1F, menu.getCategories().size())));
        float designX = menu.getX() + (menu.getRailWidth() / 2F);
        float designY = menu.getY() + 92F + (index * navPitch) + 15F;

        // toScreenX/toScreenY 返回的是 scaled GUI 坐标，而鼠标事件队列收的是
        // 窗口客户区像素，两者差一个缩放因子。直接拿 scaled 值当像素塞，
        // 会被 handleMouseInput 再除一次，落点整体往左上缩 —— 上一版就是这么错的。
        int scaledX = menu.toScreenX(designX);
        int scaledY = menu.toScreenY(designY);
        int scaledW = Math.max(1, scaledWidth(mc));
        int scaledH = Math.max(1, scaledHeight(mc));
        int pixelX = Math.round(scaledX * (float) mc.displayWidth / scaledW);
        int pixelYFromTop = Math.round(scaledY * (float) mc.displayHeight / scaledH);

        pendingClickLabel = label;
        pendingClickTarget = menu.getCategories().get(index);
        pendingClickBefore = menu.getCurrentCategory();
        pendingClickScreenX = scaledX;
        pendingClickScreenY = scaledY;

        // LWJGL 的 y 轴朝上：mouseY = height - eventY*height/displayHeight - 1，
        // 所以这里要先把「自上而下的像素 y」翻成事件坐标再塞。
        int eventY = mc.displayHeight - pixelYFromTop - 1;

        injectMouseEvent(0, true, pixelX, eventY);
        injectMouseEvent(0, false, pixelX, eventY);

        SoarLogger.info("[uicapture] " + label + " queued scaled=(" + scaledX + "," + scaledY + ")"
            + " pixel=(" + pixelX + "," + pixelYFromTop + ")"
            + " display=" + mc.displayWidth + "x" + mc.displayHeight
            + " scaledSize=" + scaledW + "x" + scaledH
            + " screenW=" + mc.currentScreen.width
            + " target=" + pendingClickTarget.getName()
            + " from=" + pendingClickBefore.getName());
    }

    /** 回读上一 tick 那次真实鼠标点击是否命中了目标分类。 */
    private static void logInputClickResult(String label) {
        try {
            Minecraft mc = Minecraft.getMinecraft();

            if (!(mc.currentScreen instanceof GuiModMenu) || pendingClickTarget == null) {
                SoarLogger.info("[uicapture] " + label + " skipped: no pending click");
                return;
            }

            GuiModMenu menu = (GuiModMenu) mc.currentScreen;
            SoarLogger.info("[uicapture] " + label
                + " hit=" + (menu.getCurrentCategory() == pendingClickTarget)
                + " before=" + pendingClickBefore.getName()
                + " now=" + menu.getCurrentCategory().getName()
                + " screenW=" + mc.currentScreen.width
                + " scaled=" + scaledWidth(mc) + "x" + scaledHeight(mc));
            pendingClickTarget = null;
        } catch (Throwable t) {
            SoarLogger.error("[uicapture] " + label + " failed: " + t,
                t instanceof Exception ? (Exception) t : new Exception(t));
        }
    }

    /**
     * 往 LWJGL 的鼠标事件队列塞一条事件，形状与 WindowsMouse 自己写的一样。
     *
     * <p>一条事件 22 字节：byte button / byte state / int x / int y / int dwheel
     * / long nanos。x、y 是窗口客户区像素坐标，y 轴朝上。反射路径
     * Display.display_impl → WindowsDisplay.mouse → EventQueue.putEvent。</p>
     */
    private static void injectMouseEvent(int button, boolean pressed, int x, int y) {
        try {
            Class<?> displayClass = Class.forName("org.lwjgl.opengl.Display");
            java.lang.reflect.Field implField = displayClass.getDeclaredField("display_impl");
            implField.setAccessible(true);
            Object displayImpl = implField.get(null);

            java.lang.reflect.Field mouseField = displayImpl.getClass().getDeclaredField("mouse");
            mouseField.setAccessible(true);
            Object mouse = mouseField.get(displayImpl);

            java.lang.reflect.Field eqField = mouse.getClass().getDeclaredField("event_queue");
            eqField.setAccessible(true);
            Object eventQueue = eqField.get(mouse);

            java.lang.reflect.Method putEvent = eventQueue.getClass()
                .getDeclaredMethod("putEvent", ByteBuffer.class);
            putEvent.setAccessible(true);

            ByteBuffer buf = ByteBuffer.allocate(22);
            buf.put((byte) button);
            buf.put((byte) (pressed ? 1 : 0));
            buf.putInt(x);
            buf.putInt(y);
            buf.putInt(0);
            buf.putLong(System.nanoTime());
            buf.flip();

            Object accepted = putEvent.invoke(eventQueue, buf);
            SoarLogger.info("[uicapture] injected mouse button=" + button
                + " state=" + pressed + " x=" + x + " y=" + y
                + " accepted=" + accepted);
        } catch (Throwable t) {
            SoarLogger.error("[uicapture] inject mouse failed: " + t,
                t instanceof Exception ? (Exception) t : new Exception(t));
        }
    }

    /** 打印搜索框当前文本，并把每个字符的码位一起写出来，避免日志编码吃掉中文。 */
    private static void logSearchText(String label) {
        try {
            Minecraft mc = Minecraft.getMinecraft();

            if (!(mc.currentScreen instanceof GuiModMenu)) {
                SoarLogger.warn("[uicapture] cn test " + label + " screen is not mod menu");
                return;
            }

            String text = ((GuiModMenu) mc.currentScreen).getSearchBox().getText();
            StringBuilder codes = new StringBuilder();

            for (int i = 0; i < text.length(); i++) {
                codes.append("U+").append(Integer.toHexString(text.charAt(i))).append(' ');
            }

            SoarLogger.info("[uicapture] cn test " + label + " len=" + text.length()
                + " codepoints=[" + codes.toString().trim() + "] text=" + text);
        } catch (Throwable t) {
            SoarLogger.error("[uicapture] log search text failed: " + t, t instanceof Exception
                ? (Exception) t : new Exception(t));
        }
    }

    /** 用某个关键词过一遍 ModManager 的搜索词表，看能命中几个模组。 */
    private static void probeEnglishSearch(String keyword) {
        try {
            ModManager manager = Soar.getInstance().getModManager();
            int hit = 0;
            int total = 0;
            StringBuilder sample = new StringBuilder();

            for (Mod mod : manager.getMods()) {
                total++;

                if (SearchUtils.isSimillar(manager.getWords(mod), keyword)) {
                    hit++;

                    if (sample.length() < 160) {
                        sample.append(mod.getName()).append(" | ");
                    }
                }
            }

            SoarLogger.info("[uicapture] search probe keyword=" + keyword
                + " hit=" + hit + "/" + total + " sample=" + sample);
        } catch (Throwable t) {
            SoarLogger.error("[uicapture] search probe failed: " + t, t instanceof Exception
                ? (Exception) t : new Exception(t));
        }
    }

    private static void shutdownNow() {

        try {
            Minecraft.getMinecraft().shutdown();
        } catch (Throwable t) {
            t.printStackTrace();
        }

        Thread killer = new Thread("uicapture-exit") {
            @Override
            public void run() {
                try {
                    Thread.sleep(60000L);
                } catch (InterruptedException ignored) {
                    return;
                }
                SoarLogger.info("[uicapture] still alive after shutdown, halting");
                Runtime.getRuntime().halt(0);
            }
        };

        killer.setDaemon(true);
        killer.start();
    }

    private static void shot(String name) {

        Minecraft mc = Minecraft.getMinecraft();

        try {
            ScreenShotHelper.saveScreenshot(mc.mcDataDir, name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            SoarLogger.info("[uicapture] saved " + name);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }
}
