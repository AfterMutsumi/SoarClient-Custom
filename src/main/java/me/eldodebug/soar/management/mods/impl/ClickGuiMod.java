package me.eldodebug.soar.management.mods.impl;

import java.util.ArrayList;
import java.util.Arrays;

import me.eldodebug.soar.management.language.TranslateText;
import me.eldodebug.soar.management.mods.Mod;
import me.eldodebug.soar.management.mods.ModCategory;
import me.eldodebug.soar.management.mods.settings.impl.ComboSetting;
import me.eldodebug.soar.management.mods.settings.impl.combo.Option;

/**
 * ClickGUI：用自定义按键打开的菜单。
 *
 * <p><b>为什么它不能被关掉</b>：这个模组存在的意义就是「把菜单召唤出来」。
 * 一旦关掉，{@code GlobalSettingsMod.onKey} 里那条唯一的入口也跟着没了（它的
 * 按键事件也依赖模组系统），玩家再想开菜单就只能去手改 profile 里的
 * {"Toggle":false}。所以这里 {@link #isForceEnabled()} 返回 true，
 * 卡片上不画开关、改画一把锁，点击也不会触发 toggle。</p>
 *
 * <p><b>为什么样式要单独做成下拉</b>：以后要加别的界面风格（比如网格版、
 * 极简版），只需要往 {@link #styleSetting} 的选项里加一项，再在
 * {@code ClickGuiCategory} 里按当前选项分派绘制即可，不用再动模组列表与按键逻辑。</p>
 */
public class ClickGuiMod extends Mod {

	private static ClickGuiMod instance;

	/**
	 * 界面样式。
	 *
	 * <p>目前只有「经典列表」——就是 Soar 原来的模组菜单（左侧栏 + 磨砂顶栏 +
	 * 模块卡片栅格）。保留下拉是因为配置系统与 profile 里已经有这条键，
	 * 直接删会让老配置读不出来。</p>
	 */
	private ComboSetting styleSetting = new ComboSetting(TranslateText.CLICK_GUI_STYLE, this,
			TranslateText.CLICK_GUI_STYLE_CLASSIC,
			new ArrayList<Option>(Arrays.asList(new Option(TranslateText.CLICK_GUI_STYLE_CLASSIC))));

	public ClickGuiMod() {
		super(TranslateText.CLICK_GUI, TranslateText.CLICK_GUI_DESCRIPTION, ModCategory.OTHER);

		instance = this;
	}

	@Override
	public void setup() {
		// 默认就是开着的，而且不允许被关掉（见 isForceEnabled）
		this.setToggled(true);
	}

	@Override
	public boolean isForceEnabled() {
		return true;
	}

	public static ClickGuiMod getInstance() {
		return instance;
	}

	public ComboSetting getStyleSetting() {
		return styleSetting;
	}
}
