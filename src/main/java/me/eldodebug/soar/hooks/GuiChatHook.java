package me.eldodebug.soar.hooks;

import java.awt.Color;

import java.util.List;

import me.eldodebug.soar.management.language.TranslateText;
import me.eldodebug.soar.management.mods.impl.ChatTranslateMod;
import me.eldodebug.soar.management.mods.settings.impl.ComboSetting;
import me.eldodebug.soar.management.mods.settings.impl.combo.Option;
import me.eldodebug.soar.utils.ColorUtils;
import me.eldodebug.soar.utils.mouse.MouseUtils;
import me.eldodebug.soar.utils.render.RenderUtils;
import me.eldodebug.soar.utils.translate.Translator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;

public class GuiChatHook {

	private static Minecraft mc = Minecraft.getMinecraft();
	private static boolean toggled = false;

	public static void drawScreen(int mouseX, int mouseY, float partialTicks) {

		ScaledResolution sr = new ScaledResolution(mc);
		FontRenderer fr = mc.fontRendererObj;
		String translateText = translateText();
		String toText = toText();

		int y = sr.getScaledHeight() - 30;
		int x = barX(fr, translateText, toText);

		RenderUtils.drawRect(x, y, fr.getStringWidth(translateText) + 5, 14, ColorUtils.getColorByInt(Integer.MIN_VALUE));
		fr.drawString(translateText, x + 3, y + 3, Color.WHITE.getRGB());

		int x2 = x + fr.getStringWidth(translateText) + 10;
		RenderUtils.drawRect(x2, y, fr.getStringWidth(toText) + 5, 14, ColorUtils.getColorByInt(Integer.MIN_VALUE));
		fr.drawString(toText, x2 + 3, y + 3, Color.WHITE.getRGB());
	}

	private static String translateText() {
		return "Translate: " + (toggled ? EnumChatFormatting.GREEN + "On" : EnumChatFormatting.RED + "Off");
	}

	private static String toText() {
		return "To: " + translateTo();
	}

	/**
	 * 两个开关块贴右下角画。
	 * 原来钉死在最左边（x=2、y=高度-30），那一行正是聊天区最后一行的位置，
	 * 结果聊天文字被这两块盖住。挪到右边，聊天区左对齐，就不会再撞上。
	 */
	private static int barX(FontRenderer fr, String translateText, String toText) {
		int width = fr.getStringWidth(translateText) + 5 + 10 + fr.getStringWidth(toText) + 5;
		return Math.max(2, new ScaledResolution(mc).getScaledWidth() - 4 - width);
	}

	public static void mouseClicked(int mouseX, int mouseY, int mouseButton) {

		ScaledResolution sr = new ScaledResolution(mc);
		FontRenderer fr = mc.fontRendererObj;
		String translateText = translateText();
		String toText = toText();

		int y = sr.getScaledHeight() - 30;
		int x = barX(fr, translateText, toText);

		if(MouseUtils.isInside(mouseX, mouseY, x, y, fr.getStringWidth(translateText) + 5, 14) && mouseButton == 0) {
			toggled = !toggled;
		}

		if(MouseUtils.isInside(mouseX, mouseY, x + fr.getStringWidth(translateText) + 10, y, fr.getStringWidth(toText) + 5, 14) && mouseButton == 0) {
			cycleLanguage();
		}
	}

	// 这个方法跑在异步线程：翻译要联网，不能在渲染线程上等。
	// 但发消息必须回主线程，否则聊天列表和网络包会在错误线程上被碰。
	public static void sendTranslatedMessage(String message) {

		final String original = message;

		// 命令和斜杠开头的输入不翻译，原样发出去。
		// 原来这里写的是 if(!a || !b)，两个取反用 || 连接恒为真，等于没判断。
		if(original.startsWith(".soarcmd") || original.startsWith("/")) {
			send(original, original);
			return;
		}

		try {
			String translated = Translator.translate(original, Translator.AUTO_DETECT, translateTo());

			if(translated == null || translated.trim().isEmpty() || translated.equals(original)) {
				send(original, original);
				return;
			}

			send(translated, original);
		} catch (Exception e) {
			// 翻译失败别把话吞掉：原话照发，并在聊天里说明这次没翻译成功。
			send(original, original);
			warn(EnumChatFormatting.RED + "[Translate] " + EnumChatFormatting.GRAY + "翻译失败，已发送原文：" + e.getMessage());
		}
	}

	// history 是写进「按向上键」历史的文本：永远是用户自己敲的原文，不是译文。
	private static void send(final String text, final String history) {
		runOnMainThread(() -> {
			mc.ingameGUI.getChatGUI().addToSentMessages(history);
			mc.thePlayer.sendChatMessage(text);
		});
	}

	/**
	 * 目标语言只有一处真相：模组设置里的「语言」。
	 * 以前这里另存一个 translateTo（默认日语），跟设置里的值各走各的，
	 * 结果设置选英文、发出去却翻成日语。左下角那块 To: 现在只是这个设置的快捷开关。
	 */
	private static String translateTo() {

		ComboSetting setting = languageSetting();
		Option option = setting == null ? null : setting.getOption();

		if(option == null) {
			return Translator.JAPANESE;
		}

		if(option.getTranslate().equals(TranslateText.ENGLISH)) {
			return Translator.ENGLISH;
		} else if(option.getTranslate().equals(TranslateText.CHINESE)) {
			return Translator.CHINESE_SIMPLIFIED;
		} else if(option.getTranslate().equals(TranslateText.POLISH)) {
			return Translator.POLISH;
		}

		return Translator.JAPANESE;
	}

	private static ComboSetting languageSetting() {
		ChatTranslateMod mod = ChatTranslateMod.getInstance();
		return mod == null ? null : mod.getLanguageSetting();
	}

	private static void cycleLanguage() {

		ComboSetting setting = languageSetting();

		if(setting == null) {
			return;
		}

		List<Option> options = setting.getOptions();

		if(options == null || options.isEmpty()) {
			return;
		}

		int index = options.indexOf(setting.getOption());
		setting.setOption(options.get((index + 1) % options.size()));
	}

	private static void warn(final String text) {
		runOnMainThread(() -> mc.ingameGUI.getChatGUI().printChatMessage(new ChatComponentText(text)));
	}

	private static void runOnMainThread(Runnable runnable) {
		if(mc.isCallingFromMinecraftThread()) {
			runnable.run();
		} else {
			mc.addScheduledTask(runnable);
		}
	}

	public static boolean isToggled() {
		return toggled;
	}
}
