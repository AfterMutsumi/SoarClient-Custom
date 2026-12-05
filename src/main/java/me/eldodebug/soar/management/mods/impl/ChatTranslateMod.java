package me.eldodebug.soar.management.mods.impl;

import java.util.ArrayList;
import java.util.Arrays;

import me.eldodebug.soar.logger.SoarLogger;
import me.eldodebug.soar.management.event.EventTarget;
import me.eldodebug.soar.management.event.impl.EventReceivePacket;
import me.eldodebug.soar.management.language.TranslateText;
import me.eldodebug.soar.management.mods.Mod;
import me.eldodebug.soar.management.mods.ModCategory;
import me.eldodebug.soar.management.mods.settings.impl.BooleanSetting;
import me.eldodebug.soar.management.mods.settings.impl.ComboSetting;
import me.eldodebug.soar.management.mods.settings.impl.combo.Option;
import me.eldodebug.soar.utils.Multithreading;
import me.eldodebug.soar.utils.translate.Translator;
import net.minecraft.event.ClickEvent;
import net.minecraft.event.HoverEvent;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;

public class ChatTranslateMod extends Mod {

	private static ChatTranslateMod instance;
	
	private ComboSetting languageSetting = new ComboSetting(TranslateText.LANGUAGE, this, TranslateText.JAPANESE, new ArrayList<Option>(Arrays.asList(
			new Option(TranslateText.JAPANESE), new Option(TranslateText.ENGLISH), new Option(TranslateText.CHINESE), new Option(TranslateText.POLISH))));

	private BooleanSetting autoTranslateIncoming = new BooleanSetting(TranslateText.AUTO_TRANSLATE_RECEIVED, this, true);
	
	public ChatTranslateMod() {
		super(TranslateText.CHAT_TRANSLATE, TranslateText.CHAT_TRANSLATE_DESCRIPTION, ModCategory.OTHER);
		
		instance = this;
	}

	@EventTarget
	public void onReceivePacket(EventReceivePacket event) {
		
		if(event.getPacket() instanceof S02PacketChat) {
			
			S02PacketChat chatPacket = (S02PacketChat)event.getPacket();
			IChatComponent translate = new ChatComponentText(" [A\u6587]").setChatStyle(new ChatStyle().setColor(EnumChatFormatting.GREEN).setChatClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, ".soarcmd translate " + chatPacket.getChatComponent().getUnformattedText()))
					.setChatHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new ChatComponentText(TranslateText.CLICK_TO_TRANSLATE.getText()))));
            final String chatMessage = chatPacket.getChatComponent().getUnformattedText();
            
            if(chatMessage.replaceAll(" ", "").isEmpty() || chatPacket.getType() == 2) {
            	return;
            }
            
			event.setCancelled(true);

			// 原消息先照常打印，不要等翻译。翻译要联网，等它会让聊天延迟好几百毫秒，
			// 而且多条消息同时到达时顺序会乱。
			mc.ingameGUI.getChatGUI().printChatMessage(chatPacket.getChatComponent().appendSibling(translate));

			if(autoTranslateIncoming.isToggled()) {
				autoTranslate(chatMessage);
				return;
			}
		}
	}
	
	public static ChatTranslateMod getInstance() {
		return instance;
	}

	public ComboSetting getLanguageSetting() {
		return languageSetting;
	}

	// 目标语言跟着设置项走（与 .soarcmd translate 一致）。
	private String getTranslateTo() {
		Option option = languageSetting.getOption();

		if(option.getTranslate().equals(TranslateText.JAPANESE)) {
			return Translator.JAPANESE;
		} else if(option.getTranslate().equals(TranslateText.ENGLISH)) {
			return Translator.ENGLISH;
		} else if(option.getTranslate().equals(TranslateText.CHINESE)) {
			return Translator.CHINESE_SIMPLIFIED;
		} else if(option.getTranslate().equals(TranslateText.POLISH)) {
			return Translator.POLISH;
		}

		return Translator.JAPANESE;
	}

	// 译文单独一行，缩进加灰色，跟原消息区分开。翻译失败就什么都不加，不刷屏。
	private void autoTranslate(final String chatMessage) {

		final String to = getTranslateTo();

		Multithreading.runAsync(() -> {

			String result = "";

			try {
				result = Translator.translate(chatMessage, Translator.AUTO_DETECT, to);
			} catch (Exception e) {
				SoarLogger.warn("Failed auto translate: " + e.getMessage());
				return;
			}

			final String translated = result == null ? "" : result.trim();

			if(translated.isEmpty() || translated.equals(chatMessage.trim())) {
				return;
			}

			runOnMainThread(() -> mc.ingameGUI.getChatGUI().printChatMessage(
					new ChatComponentText(EnumChatFormatting.DARK_GRAY + "    " + EnumChatFormatting.GRAY + translated)));
		});
	}

	private void runOnMainThread(Runnable runnable) {
		if(mc.isCallingFromMinecraftThread()) {
			runnable.run();
		} else {
			mc.addScheduledTask(runnable);
		}
	}
}
