package me.eldodebug.soar.gui.modmenu.category.impl;

import me.eldodebug.soar.Soar;
import me.eldodebug.soar.gui.modmenu.GuiModMenu;
import me.eldodebug.soar.gui.modmenu.ModMenuTheme;
import me.eldodebug.soar.gui.modmenu.category.Category;
import me.eldodebug.soar.management.color.AccentColor;
import me.eldodebug.soar.management.language.TranslateText;
import me.eldodebug.soar.management.mods.impl.GlobalSettingsMod;
import me.eldodebug.soar.management.nanovg.NanoVGManager;
import me.eldodebug.soar.management.nanovg.font.Fonts;
import me.eldodebug.soar.management.nanovg.font.Icon;
import me.eldodebug.soar.ui.comp.impl.CompKeybind;

/**
 * ClickGUI 的设置页：改「打开菜单的按键」。
 *
 * <p>之所以单开一页而不是塞进模组卡片，是因为它属于<b>入口配置</b>，玩家想改键位时
 * 应该一眼能找到，而不是先翻到 OTHER 分类再点进二级页。</p>
 *
 * <p><b>按键控件复用同一个 KeybindSetting 实例</b>：这里拿的是
 * {@code GlobalSettingsMod.getModMenuKeybindSetting()}，和模组菜单自己的那条
 * 是同一个对象。因此这里改完，主菜单的打开键立刻跟着变，不存在两份键位打架。</p>
 *
 * <p><b>不能关掉</b>：{@code ClickGuiMod.isForceEnabled()} 返回 true —— 关掉它就
 * 等于把打开菜单的唯一入口弄丢了。</p>
 */
public class ClickGuiCategory extends Category {

	private static final float MARGIN = 24F;
	private static final float CARD_HEIGHT = 78F;

	private CompKeybind keybindComp;

	public ClickGuiCategory(GuiModMenu parent) {
		super(parent, TranslateText.CLICK_GUI, Icon.SLIDERS, false);
	}

	@Override
	public void initGui() {

		GlobalSettingsMod global = GlobalSettingsMod.getInstance();

		keybindComp = new CompKeybind(150F, global.getModMenuKeybindSetting());
	}

	@Override
	public void onShown() {

		// 每次切回这一页都把绑定状态清掉：否则上一次点了「绑定」又直接切走，
		// 回来时控件还在等按键，玩家会莫名其妙发现敲键盘改了键位。
		if(keybindComp != null && keybindComp.isBinding()) {
			keybindComp.mouseClicked(-1, -1, 1);
		}
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {

		NanoVGManager nvg = Soar.getInstance().getNanoVGManager();
		AccentColor accent = Soar.getInstance().getColorManager().getCurrentColor();

		float contentX = getX() + MARGIN;
		float contentY = getY() + 18F;
		float contentWidth = Math.min(getWidth() - (MARGIN * 2F), 520F);

		// ── 卡片：打开按键 ──
		drawCard(nvg, contentX, contentY, contentWidth, CARD_HEIGHT, accent);
		drawCardTitle(nvg, TranslateText.CLICK_GUI_KEY, contentX, contentY, contentWidth, accent);

		float keyCompX = contentX + contentWidth - 150F - 20F;
		float keyCompY = contentY + 40F;

		if(keybindComp != null) {
			keybindComp.setX(keyCompX);
			keybindComp.setY(keyCompY);
			keybindComp.draw(mouseX, mouseY, partialTicks);
		}

		// ── 说明（不算卡片，只是一段灰字）──
		float noteY = contentY + CARD_HEIGHT + 20F;

		nvg.drawCenteredTextMid(Icon.INFO, contentX + 8F, noteY + 5F,
				ModMenuTheme.onSurfaceVariant(), 11F, Fonts.ICON);
		nvg.drawText(TranslateText.CLICK_GUI_LOCKED.getText(), contentX + 22F, noteY,
				ModMenuTheme.onSurface(), 10.5F, Fonts.MEDIUM);
		nvg.drawText(TranslateText.CLICK_GUI_LOCKED_HINT.getText(), contentX + 22F, noteY + 14F,
				ModMenuTheme.onSurfaceVariant(), 9.5F, Fonts.REGULAR);
	}

	private void drawCard(NanoVGManager nvg, float x, float y, float width, float height, AccentColor accent) {

		nvg.drawRoundedRect(x, y, width, height, 12, ModMenuTheme.surfaceContainerLow());
		nvg.drawOutlineRoundedRect(x, y, width, height, 12, 1F,
				ModMenuTheme.applyAlpha(accent.getColor1(), 40));
	}

	private void drawCardTitle(NanoVGManager nvg, TranslateText title, float x, float y,
			float width, AccentColor accent) {

		nvg.drawCenteredTextMid(Icon.SLIDERS, x + 20F, y + 24F, accent.getColor1(), 13F, Fonts.ICON);
		nvg.drawText(title.getText(), x + 34F, y + 18F, ModMenuTheme.onSurface(), 11.5F, Fonts.DEMIBOLD);
	}

	@Override
	public void mouseClicked(int mouseX, int mouseY, int mouseButton) {

		if(keybindComp != null) {
			keybindComp.mouseClicked(mouseX, mouseY, mouseButton);
		}
	}

	@Override
	public void mouseReleased(int mouseX, int mouseY, int mouseButton) {

		if(keybindComp != null) {
			keybindComp.mouseReleased(mouseX, mouseY, mouseButton);
		}
	}

	@Override
	public void keyTyped(char typedChar, int keyCode) {

		// 绑定中的按键由控件自己吃，页面不拦；没在绑定时 ESC 仍然交给父级关菜单。
		if(keybindComp != null) {
			keybindComp.keyTyped(typedChar, keyCode);
		}
	}

	@Override
	public boolean isEscapeConsumed() {

		// 正在等玩家按键时不能把 ESC 当成「关菜单」：玩家按 ESC 应该表示「取消绑定」。
		return keybindComp != null && keybindComp.isBinding();
	}
}
