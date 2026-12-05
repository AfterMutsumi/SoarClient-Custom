package me.eldodebug.soar.injection.mixin.mixins.gui;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.gen.Invoker;

import me.eldodebug.soar.injection.interfaces.IMixinGuiScreen;
import me.eldodebug.soar.management.mods.impl.ClickEffectMod;
import me.eldodebug.soar.management.mods.impl.MenuBlurMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import org.lwjgl.input.Keyboard;
import net.minecraft.client.gui.GuiIngameMenu;
import net.minecraft.client.gui.GuiScreen;

/**
 * GuiScreen 的通用注入。
 *
 * <p><b>不要 extends GuiScreen。</b>这一条踩了很久：以前写的是
 * {@code extends GuiScreen}，Mixin 在校验时会要求「mixin 的父类出现在目标类的继承链里」，
 * 而这里父类和目标类是同一个 axu，判定不通过，整个 mixin 被直接丢弃，只留一行
 * {@code Super class 'axu' of gui.MixinGuiScreen was not found in the hierarchy of target class 'axu'}，
 * 然后三个注入全都不生效——ESC 菜单不糊、原版深灰底也没被拦住。
 * 需要的成员用 {@code @Shadow} 拿，不要靠继承。</p>
 */
@Mixin(GuiScreen.class)
public abstract class MixinGuiScreen implements IMixinGuiScreen {

	@Shadow
	protected Minecraft mc;

	@Shadow
	public int width;

	@Shadow
	public int height;


	/**
	 * 菜单模糊：在界面自己画之前先把背后的世界糊一层。
	 *
	 * <p>放在 HEAD 而不是 TAIL，因为 MC 的界面背景（drawDefaultBackground）是
	 * 在 drawScreen 内部先画的；先糊再画，界面内容才压在糊好的底上。</p>
	 */
	@Inject(method = "drawScreen", at = @At("HEAD"))
	public void preDrawScreen(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
		MenuBlurMod menuBlur = MenuBlurMod.getInstance();

		// 容器由 MixinGuiContainer 负责、聊天由 MixinGuiChat 负责，这里都跳过。
		if (menuBlur != null
				&& !(((Object) this) instanceof net.minecraft.client.gui.inventory.GuiContainer)
				&& !(((Object) this) instanceof net.minecraft.client.gui.GuiChat)) {
			menuBlur.blurIfNeeded((GuiScreen) (Object) this);
		}
	}

	/**
	 * ESC 暂停菜单的原版深灰底。
	 *
	 * <p>GuiIngameMenu.drawScreen 第一句就是 drawDefaultBackground()，它转发到这里的
	 * drawWorldBackground(0)，在有世界时画 0xC0101010→0xD0101010 的渐变（75%~81% 不透明）。
	 * 那层压在糊好的画面上，模糊等于白做。</p>
	 *
	 * <p>拦在声明类 GuiScreen 上而不是给 GuiIngameMenu 写 @Redirect：字节码里那次调用的
	 * owner 是继承者自己（axp），@Redirect 的 target 按 owner 精确匹配会对不上；
	 * 而 drawWorldBackground 本身就定义在 GuiScreen，注入点稳。</p>
	 *
	 * <p>只对「正在模糊的暂停菜单」生效，其它界面原样走。</p>
	 */
	@Inject(method = "drawWorldBackground", at = @At("HEAD"), cancellable = true)
	public void skipPauseMenuBackground(int tint, CallbackInfo ci) {
		if (!(((Object) this) instanceof GuiIngameMenu)) {
			return;
		}

		MenuBlurMod menuBlur = MenuBlurMod.getInstance();

		if (menuBlur == null) {
			return;
		}

		// 关键：这里必须自己先请求模糊。
		// GuiIngameMenu.drawScreen 的字节码顺序是「先 drawDefaultBackground()，再 super.drawScreen()」，
		// 而 preDrawScreen 挂在 super.drawScreen 的 HEAD —— 等它跑，原版那层 75% 深灰早就画完了，
		// isBlurring() 此刻还是 false，拦不住。所以在背景真正落笔之前把请求提前发出去。
		menuBlur.blurIfNeeded((GuiScreen) (Object) this);

		if (menuBlur.isBlurring()) {
			// 原版那层 75% 深灰不能用，但一点不加也不行：暂停菜单的按钮是浅色文字，
			// 直接压在明亮的天空/草地上看不清。这里补一层和 MixinGuiContainer 完全相同的
			// 极淡压暗（约 9%~16% 黑），两处观感统一。
			// 用 Gui.drawRect（public static）而不是 drawGradientRect：后者声明在 Gui 上，
			// 本 mixin 不再继承 GuiScreen 后 @Shadow 找不到它（会报 @Shadow method a was not located），
			// 而静态方法不需要 shadow。0x20101010 约 12.5% 黑，落在容器那边 0x18~0x28 的中间。
			Gui.drawRect(0, 0, this.width, this.height, 0x20101010);
			ci.cancel();
		}
	}

	@Inject(method = "drawScreen", at = @At("TAIL"))
	public void postDrawScreen(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
		if (ClickEffectMod.getInstance().isToggled()) {
			ClickEffectMod.getInstance().drawClickEffects();
		}
	}

	@Inject(method = "mouseClicked", at = @At("HEAD"))
	public void preMouseClicked(int mouseX, int mouseY, int mouseButton, CallbackInfo ci) {
		if (ClickEffectMod.getInstance().isToggled()) {
			ClickEffectMod.getInstance().addClickEffect(mouseX, mouseY);
		}
	}

	/**
	 * 中文（以及任何非 ASCII 字符）的投递。
	 *
	 * <p>Windows 收到 WM_CHAR 时，LWJGL 把字符塞进键盘队列，keyCode=0、state=false。
	 * 而 {@link GuiScreen#handleKeyboardInput()} 第一句就是
	 * {@code if (Keyboard.getEventKeyState())}，state=false 直接跳到末尾，字符被丢掉。
	 * 原版之所以没这个问题，是因为原版文本输入本来就不支持输入法。</p>
	 *
	 * <p>为什么挂在 handleKeyboardInput 而不是 Miinecraft.runTick：runTick 里那圈键盘
	 * 循环前面有一道 allowUserInput 门禁，而且 {@link GuiScreen#handleInput()} 在门禁
	 * 之前就已经把队列里的键盘事件全部 next() 走了，runTick 那边永远拿到空队列。这里
	 * 是事件真正经过的地方。</p>
	 *
	 * <p>不 cancel：原方法对 state=false 什么都不做，但末尾还会调一次
	 * {@code mc.dispatchKeypresses()}，那一步不能省。</p>
	 */
	@Inject(method = "handleKeyboardInput", at = @At("HEAD"))
	public void deliverCharEvent(CallbackInfo ci) {
		if (Keyboard.getEventKeyState() || Keyboard.getEventKey() != 0) {
			return;
		}

		char typedChar = Keyboard.getEventCharacter();

		// 只补投可打印字符；控制字符仍旧交给原版忽略。
		if (typedChar < ' ') {
			return;
		}

		((IMixinGuiScreen) (Object) this).callKeyTyped(typedChar, 0);
	}

	/**
	 * keyTyped 在 GuiScreen 里是 protected 抽象方法，mixin 之外直接调不到。
	 * 这里用 @Invoker 转出一个 public 入口，给字符事件补投递用。
	 *
	 * <p>为什么不用 @Overwrite handleKeyboardInput：原版 runTick 在调用它之前
	 * 已经用 getEventKeyState() 把非按键事件滤掉了，字符事件根本走不到那里，
	 * 覆写它没有意义。真正要补的是一次「原版会丢掉」的投递。</p>
	 */
	@Invoker("keyTyped")
	public abstract void callKeyTyped(char typedChar, int keyCode);
}
