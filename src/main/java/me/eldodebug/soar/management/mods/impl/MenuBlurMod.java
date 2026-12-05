package me.eldodebug.soar.management.mods.impl;

import me.eldodebug.soar.management.language.TranslateText;
import me.eldodebug.soar.management.mods.Mod;
import me.eldodebug.soar.management.mods.ModCategory;
import me.eldodebug.soar.management.mods.settings.impl.BooleanSetting;
import me.eldodebug.soar.management.mods.settings.impl.NumberSetting;
import me.eldodebug.soar.utils.render.BlurUtils;
import me.eldodebug.soar.utils.render.blur.BlurController;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiEnchantment;
import net.minecraft.client.gui.GuiHopper;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiMerchant;
import net.minecraft.client.gui.GuiRepair;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiBeacon;
import net.minecraft.client.gui.inventory.GuiBrewingStand;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.client.gui.inventory.GuiCrafting;
import net.minecraft.client.gui.inventory.GuiDispenser;
import net.minecraft.client.gui.inventory.GuiFurnace;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.gui.inventory.GuiScreenHorseInventory;

/**
 * 菜单模糊：站在界面背后那层世界磨砂。
 *
 * <p>这里只剩「该不该糊」和「糊多少」两件事——参数算完就交给
 * {@link BlurUtils}，真正画的部分在 blur 包里。</p>
 *
 * <p>只认白名单：MC 里一堆界面共用 GuiScreen / GuiContainer 当父类，靠「不是自己的类就糊」
 * 会连单人世界选择、多人游戏列表、资源包页都糊掉，所以这里逐个点名。</p>
 */
public class MenuBlurMod extends Mod {

	private static MenuBlurMod instance;

	private NumberSetting radiusSetting = new NumberSetting(TranslateText.RADIUS, this, 22.0D, 0.0D, BlurController.MAX_RADIUS, false);
	private NumberSetting depthSetting = new NumberSetting(TranslateText.DEPTH, this, 240.0D, 40.0D, 900.0D, true);
	private NumberSetting strengthSetting = new NumberSetting(TranslateText.STRENGTH, this, 1.0D, 0.0D, 1.0D, false);
	private NumberSetting fadeSetting = new NumberSetting(TranslateText.MENU_BLUR_FADE, this, 0.2D, 0.0D, 1.0D, false);
	private BooleanSetting inventorySetting = new BooleanSetting(TranslateText.MENU_BLUR_INVENTORY, this, true);
	private BooleanSetting chatSetting = new BooleanSetting(TranslateText.MENU_BLUR_CHAT, this, true);
	private BooleanSetting pauseMenuSetting = new BooleanSetting(TranslateText.MENU_BLUR_PAUSE, this, true);
	private BooleanSetting invertSetting = new BooleanSetting(TranslateText.INVERT, this, false);

	/** 只糊这些界面。其它 MC 界面一律不动。 */
	private static final Class<?>[] CONTAINER_SCREENS = new Class<?>[] {
			GuiInventory.class,
			GuiChest.class,
			GuiCrafting.class,
			GuiFurnace.class,
			GuiContainerCreative.class,
			GuiScreenHorseInventory.class,
			GuiEnchantment.class,
			GuiRepair.class,
			GuiBeacon.class,
			GuiBrewingStand.class,
			GuiHopper.class,
			GuiDispenser.class,
			GuiMerchant.class
	};

	/** 当前正在模糊哪个界面。变了就重新起一次淡入。 */
	private String activeScreen;

	private long fadeStartTime;

	private float fade;

	/** 上一帧到底糊没糊。mixin 用它决定要不要换成淡底。 */
	private boolean blurring;

	public MenuBlurMod() {
		super(TranslateText.MENU_BLUR, TranslateText.MENU_BLUR_DESCRIPTION, ModCategory.RENDER);

		instance = this;
	}

	public static MenuBlurMod getInstance() {
		return instance;
	}

	public boolean isBlurring() {
		return blurring;
	}

	/** 半径设置项本身。取证脚本要临时扫几个值对比，只读引用，不改行为。 */
	public NumberSetting getRadiusSetting() {
		return radiusSetting;
	}

	/**
	 * 每帧由 mixin 调一次：是允许的界面就记一帧模糊请求。
	 *
	 * @return 这一帧有没有真的糊上
	 */
	public boolean blurIfNeeded(GuiScreen screen) {

		blurring = false;

		if (!this.isToggled() || screen == null) {
			return false;
		}

		if (!shouldBlur(screen)) {
			return false;
		}

		if (radiusSetting.getValueFloat() <= 0.01F) {
			return false;
		}

		ScaledResolution resolution = new ScaledResolution(mc);
		float screenHeight = Math.max(1, resolution.getScaledHeight());
		float frostEnd = (float) (depthSetting.getValue() / screenHeight);

		if (screen instanceof GuiIngameMenu) {
			// 暂停菜单只有半透明底 + 几个按钮，没有需要保持清晰的正文，所以整屏都糊。
			// MaskStrength 给 0 走 shader 的「无条件输出糊图」分支，
			// 比把 MaskY 压成 (0,0) 安全——那样 smoothstep 会 0/0。
			BlurUtils.setFrostMask(0.0F, 1.0F, 0.0F);
		} else if (frostEnd >= 1.0F) {
			// 深度够盖满整屏（滑块被拉到底就是这个意思）时也走整屏均匀糊。
			// 以前这里把 frostEnd 夹到 1.0 后仍然按 0→1 做 smoothstep，
			// 结果整块屏幕变成一条从顶糊到底清晰的渐变带：越往下越清楚，
			// 底部快捷栏、物品栏背后的世界几乎是原始清晰度。
			// 这就是「模糊偏弱」和「下半屏不参与」的真正来源。
			BlurUtils.setFrostMask(0.0F, 1.0F, 0.0F);
		} else {
			// 没盖满时留一条软边：上段完全糊，最后 soft 段渐变成清晰。
			if (frostEnd < 0.02F) {
				frostEnd = 0.02F;
			}

			float soft = Math.min(0.18F, frostEnd * 0.5F);

			BlurUtils.setFrostMask(frostEnd - soft, frostEnd, (float) strengthSetting.getValue());
		}

		BlurUtils.setFrostInvert(invertSetting.isToggled());
		BlurUtils.drawBlurScreen(radiusSetting.getValueFloat() * updateFade(screen));

		blurring = true;

		return true;
	}

	/** 刚打开时慢慢糊起来，避免一开就「啪」地变糊。 */
	private float updateFade(GuiScreen screen) {

		String name = screen.getClass().getName();
		long now = System.currentTimeMillis();

		if (!name.equals(activeScreen)) {
			activeScreen = name;
			fadeStartTime = now;
		}

		float duration = (float) fadeSetting.getValue() * 1000.0F;

		if (duration <= 1.0F) {
			fade = 1.0F;
			return fade;
		}

		float progress = (now - fadeStartTime) / duration;

		if (progress > 1.0F) {
			progress = 1.0F;
		}

		if (progress < 0.0F) {
			progress = 0.0F;
		}

		// 先快后慢。
		float inverse = 1.0F - progress;

		fade = 1.0F - inverse * inverse * inverse;

		return fade;
	}

	private boolean shouldBlur(GuiScreen screen) {

		// 聊天框单独开关；只糊打字界面，左下角常驻聊天栏由 GuiIngame 画，走不到这里。
		if (screen instanceof GuiChat) {
			return chatSetting.isToggled();
		}

		// ESC 暂停菜单不是 GuiContainer，会掉进下面那道闸。它自己没有正文，
		// 只是把世界压暗，所以单独开一个开关，默认开。
		if (screen instanceof GuiIngameMenu) {
			return pauseMenuSetting.isToggled();
		}

		if (!(screen instanceof GuiContainer)) {
			return false;
		}

		if (!inventorySetting.isToggled()) {
			return false;
		}

		// 用 Class 而不是类名字符串：混淆过的客户端里 getName() 返回的是 avt 这种名字，
		// 字符串白名单永远匹配不上。Class 字面量会被 reobf 一起重映射，真实环境才对得上。
		// isAssignableFrom 顺带把子类也认了。
		for (Class<?> allowed : CONTAINER_SCREENS) {
			if (allowed.isAssignableFrom(screen.getClass())) {
				return true;
			}
		}

		return false;
	}

	@Override
	public void onDisable() {
		// 关掉模组就立刻把显存还回去，不留半张模糊图挂在屏幕上。
		blurring = false;
		activeScreen = null;
		BlurUtils.dispose();
		super.onDisable();
	}
}