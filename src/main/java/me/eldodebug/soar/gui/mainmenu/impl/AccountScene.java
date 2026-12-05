package me.eldodebug.soar.gui.mainmenu.impl;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.lwjgl.input.Keyboard;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import me.eldodebug.soar.Soar;
import me.eldodebug.soar.gui.mainmenu.GuiSoarMainMenu;
import me.eldodebug.soar.gui.mainmenu.MainMenuScene;
import me.eldodebug.soar.gui.mainmenu.impl.welcome.LastMessageScene;
import me.eldodebug.soar.management.account.Account;
import me.eldodebug.soar.management.account.AccountManager;
import me.eldodebug.soar.management.account.AccountType;
import me.eldodebug.soar.management.account.microsoft.MicrosoftAuthentication;
import me.eldodebug.soar.management.account.microsoft.MicrosoftBrowserAuth;
import me.eldodebug.soar.management.file.FileManager;
import me.eldodebug.soar.management.language.TranslateText;
import me.eldodebug.soar.management.nanovg.NanoVGManager;
import me.eldodebug.soar.management.nanovg.font.Fonts;
import me.eldodebug.soar.management.nanovg.font.Icon;
import me.eldodebug.soar.ui.comp.impl.field.CompMainMenuTextBox;
import me.eldodebug.soar.utils.IOUtils;
import me.eldodebug.soar.utils.ImageUtils;
import me.eldodebug.soar.utils.Multithreading;
import me.eldodebug.soar.utils.file.FileUtils;
import me.eldodebug.soar.utils.mouse.MouseUtils;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.ResourceLocation;

public class AccountScene extends MainMenuScene {

	private static final int CARD_WIDTH = 232;
	private static final int CARD_HEIGHT = 238;

	private static final int PAD = 12;
	private static final int INNER = CARD_WIDTH - PAD * 2;

	// 亮色底上用深色字才看得清，卡片本身是半透明白
	private static final Color TEXT_COLOR = new Color(38, 38, 42);
	private static final Color SUBTLE_COLOR = new Color(120, 120, 128);

	public CompMainMenuTextBox textBox = new CompMainMenuTextBox();

	// Token 登录：UUID 与 Token 两个输入框，名字沿用上面的名称框
	private CompMainMenuTextBox uuidBox = new CompMainMenuTextBox();
	private CompMainMenuTextBox tokenBox = new CompMainMenuTextBox();

	private File offlineSkin;

	// 微软登录走系统浏览器，这里只留一个句柄用来轮询状态
	private MicrosoftBrowserAuth browserAuth;
	private boolean authDispatched;
	private boolean loginCompleted;

	public AccountScene(GuiSoarMainMenu parent) {
		super(parent);
	}

	@Override
	public void initScene() {
		// 原来这里会去拉一整套 Chromium，机器上没网或者拉不下来就直接崩，已经不需要了
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {

		ScaledResolution sr = new ScaledResolution(mc);
		Soar instance = Soar.getInstance();
		NanoVGManager nvg = instance.getNanoVGManager();

		pollBrowserAuth(instance);

		nvg.setupAndDraw(() -> drawNanoVG(mouseX, mouseY, partialTicks, sr, instance, nvg));
	}

	public void drawNanoVG(int mouseX, int mouseY, float partialTicks, ScaledResolution sr, Soar instance, NanoVGManager nvg) {

		int acWidth = CARD_WIDTH;
		int acHeight = CARD_HEIGHT;
		int acX = sr.getScaledWidth() / 2 - (acWidth / 2);
		int acY = sr.getScaledHeight() / 2 - (acHeight / 2);

		nvg.drawRoundedRect(acX, acY, acWidth, acHeight, 8, this.getBackgroundColor());

		nvg.drawCenteredText(TranslateText.LOGIN_MESSAGE.getText(), acX + (acWidth / 2), acY + 12, TEXT_COLOR, 13, Fonts.REGULAR);

		drawMicrosoftButton(mouseX, mouseY, acX, acY, instance, nvg);

		drawSectionLabel(TranslateText.OFFLINE_LOGIN.getText(), acX, acY + 88, nvg);

		nvg.drawRoundedRect(acX + acWidth - PAD - 22, acY + 104, 22, 22, 4, new Color(0, 0, 0, 24));
		nvg.drawCenteredText(Icon.USER, acX + acWidth - PAD - 11, acY + 111, TEXT_COLOR, 11, Fonts.ICON);

		textBox.setBackgroundColor(new Color(0, 0, 0, 26));
		textBox.setFontColor(TEXT_COLOR);
		textBox.setPosition(acX + PAD, acY + 104, INNER - 28, 22);
		textBox.setEmptyText(Icon.PENCIL, TranslateText.NAME.getText());
		textBox.draw(mouseX, mouseY, partialTicks);

		drawButton(acX + PAD, acY + 132, INNER, 22, TranslateText.LOGIN.getText(), mouseX, mouseY, nvg);

		drawSectionLabel(TranslateText.TOKEN_LOGIN.getText(), acX, acY + 164, nvg);

		uuidBox.setBackgroundColor(new Color(0, 0, 0, 26));
		uuidBox.setFontColor(TEXT_COLOR);
		uuidBox.setPosition(acX + PAD, acY + 180, INNER, 20);
		uuidBox.setEmptyText(Icon.CLIPBOARD, TranslateText.TOKEN_LOGIN_UUID.getText());
		uuidBox.draw(mouseX, mouseY, partialTicks);

		tokenBox.setBackgroundColor(new Color(0, 0, 0, 26));
		tokenBox.setFontColor(TEXT_COLOR);
		tokenBox.setPosition(acX + PAD, acY + 204, INNER - 58, 20);
		tokenBox.setEmptyText(Icon.KEY, TranslateText.TOKEN_LOGIN_TOKEN.getText());
		tokenBox.draw(mouseX, mouseY, partialTicks);

		drawButton(acX + PAD + INNER - 52, acY + 204, 52, 20, TranslateText.TOKEN_LOGIN_SUBMIT.getText(), mouseX, mouseY, nvg);
	}

	// 分组小标题：一行短横线 + 居中文字
	private void drawSectionLabel(String label, int acX, int y, NanoVGManager nvg) {

		float textWidth = nvg.getTextWidth(label, 9F, Fonts.REGULAR);
		float centerX = acX + (CARD_WIDTH / 2F);

		nvg.drawRect(acX + PAD, y + 5, 22, 1, new Color(0, 0, 0, 20));
		nvg.drawRect(acX + CARD_WIDTH - PAD - 22, y + 5, 22, 1, new Color(0, 0, 0, 20));

		nvg.drawText(label, centerX - textWidth / 2F, y + 1, SUBTLE_COLOR, 9F, Fonts.REGULAR);
	}

	private void drawButton(float x, float y, float width, float height, String label, int mouseX, int mouseY, NanoVGManager nvg) {

		boolean hovered = MouseUtils.isInside(mouseX, mouseY, (int) x, (int) y, (int) width, (int) height);

		nvg.drawRoundedRect(x, y, width, height, 4, new Color(0, 0, 0, hovered ? 44 : 26));
		nvg.drawCenteredText(label, x + width / 2F, y + height / 2F - 4F, TEXT_COLOR, 10F, Fonts.REGULAR);
	}

	private void drawMicrosoftButton(int mouseX, int mouseY, int acX, int acY, Soar instance, NanoVGManager nvg) {

		MicrosoftAuthentication authenticator = instance.getAccountManager().getAuthenticator();

		float x = acX + PAD;
		float y = acY + 32;
		float width = INNER;
		float height = 36;

		boolean hovered = MouseUtils.isInside(mouseX, mouseY, (int) x, (int) y, (int) width, (int) height);

		nvg.drawRoundedRect(x, y, width, height, 5, new Color(0, 0, 0, hovered ? 52 : 34));

		// 四个方块拼出微软的标
		float badgeX = x + 12;
		float badgeY = y + 14;

		nvg.drawRect(badgeX, badgeY, 8, 8, new Color(247, 78, 30));
		nvg.drawRect(badgeX + 9, badgeY, 8, 8, new Color(127, 186, 0));
		nvg.drawRect(badgeX, badgeY + 9, 8, 8, new Color(0, 164, 239));
		nvg.drawRect(badgeX + 9, badgeY + 9, 8, 8, new Color(255, 185, 0));

		String label = microsoftLabel(instance);

		nvg.drawText(label, x + 34, y + 12, TEXT_COLOR, 10F, Fonts.REGULAR);

		String hint = microsoftHint(instance);

		if(hint != null) {
			nvg.drawText(hint, x + 34, y + 23, SUBTLE_COLOR, 7F, Fonts.REGULAR);
		}
	}

	private String microsoftLabel(Soar instance) {

		MicrosoftAuthentication authenticator = instance.getAccountManager().getAuthenticator();

		if(browserAuth != null && browserAuth.getState() == MicrosoftBrowserAuth.State.WAITING) {
			return "等待浏览器授权…";
		}

		if(browserAuth != null && browserAuth.getState() == MicrosoftBrowserAuth.State.EXCHANGING) {
			return "正在校验账户…";
		}

		if("working".equals(authenticator.getLoginState())) {
			return "正在获取游戏档案…";
		}

		if("failed".equals(authenticator.getLoginState())) {
			return "登录失败，点击重试";
		}

		return TranslateText.MICROSOFT_LOGIN.getText();
	}

	private String microsoftHint(Soar instance) {

		MicrosoftAuthentication authenticator = instance.getAccountManager().getAuthenticator();

		if(browserAuth != null && browserAuth.getState() == MicrosoftBrowserAuth.State.WAITING) {
			return "在打开的网页里登录，完成后会自动返回，点这里可复制链接";
		}

		if(browserAuth != null && browserAuth.getState() == MicrosoftBrowserAuth.State.EXCHANGING) {
			return "浏览器已返回，正在换取游戏凭证";
		}

		if("working".equals(authenticator.getLoginState())) {
			return "正在用 Xbox Live 和 Minecraft 服务确认身份";
		}

		if("failed".equals(authenticator.getLoginState())) {
			String message = authenticator.getLoginMessage();
			return message == null || message.isEmpty() ? "请重试" : message;
		}

		return "用系统浏览器完成授权，不需要在游戏里打开网页";
	}

	@Override
	public void mouseClicked(int mouseX, int mouseY, int mouseButton) {

		ScaledResolution sr = new ScaledResolution(mc);

		Soar instance = Soar.getInstance();
		AccountManager accountManager = instance.getAccountManager();
		FileManager fileManager = instance.getFileManager();

		int acWidth = CARD_WIDTH;
		int acHeight = CARD_HEIGHT;
		int acX = sr.getScaledWidth() / 2 - (acWidth / 2);
		int acY = sr.getScaledHeight() / 2 - (acHeight / 2);

		if(mouseButton == 0) {

			if(MouseUtils.isInside(mouseX, mouseY, acX + acWidth - PAD - 22, acY + 104, 22, 22)) {
				Multithreading.runAsync(() -> {

					File selectSkin = FileUtils.selectImageFile();

					if(selectSkin != null) {

						try {

							File copyFile = new File(fileManager.getCacheDir(), "skin/" + selectSkin.getName());
							BufferedImage image = ImageIO.read(selectSkin);

							if(image.getWidth() == 64 && image.getHeight() == 64) {
								FileUtils.copyFile(selectSkin, copyFile);
								offlineSkin = copyFile;
							}

						} catch(Exception e) {}
					}
				});
			}

			if(MouseUtils.isInside(mouseX, mouseY, acX + PAD, acY + 132, INNER, 22)) {
				loginOffline(accountManager, fileManager);
			}

			if(MouseUtils.isInside(mouseX, mouseY, acX + PAD, acY + 32, INNER, 36)) {
				startMicrosoftLogin(instance);
			}

			if(MouseUtils.isInside(mouseX, mouseY, acX + PAD + INNER - 52, acY + 204, 52, 20)) {
				loginWithToken(accountManager);
			}
		}

		textBox.mouseClicked(mouseX, mouseY, mouseButton);
		uuidBox.mouseClicked(mouseX, mouseY, mouseButton);
		tokenBox.mouseClicked(mouseX, mouseY, mouseButton);
	}

	/**
	 * 点微软按钮：第一次开浏览器，后面几次当「复制链接」用。
	 */
	private void startMicrosoftLogin(Soar instance) {

		MicrosoftAuthentication authenticator = instance.getAccountManager().getAuthenticator();

		if(browserAuth != null && browserAuth.getState() == MicrosoftBrowserAuth.State.WAITING) {
			IOUtils.copyStringToClipboard(browserAuth.getAuthUrl());
			return;
		}

		if("failed".equals(authenticator.getLoginState())) {
			authenticator.resetLoginState();
		}

		authDispatched = false;
		loginCompleted = false;
		browserAuth = new MicrosoftBrowserAuth();

		String url = browserAuth.begin();

		if(url != null) {
			MicrosoftBrowserAuth.openInBrowser(url);
		}
	}

	/**
	 * 每帧轮询浏览器授权进度，拿到 token 就灌进同一条 Xbox 链路，最后一次性把界面切走。
	 */
	protected void pollBrowserAuth(Soar instance) {

		if(browserAuth == null) {
			return;
		}

		MicrosoftAuthentication authenticator = instance.getAccountManager().getAuthenticator();

		if(browserAuth.getState() == MicrosoftBrowserAuth.State.DONE && !authDispatched) {

			// 换 token 要连几次外网，放到线程里做，否则界面会卡住
			authDispatched = true;

			final String accessToken = browserAuth.getAccessToken();
			final String refreshToken = browserAuth.getRefreshToken();

			Multithreading.runAsync(() -> authenticator.loginWithTokens(accessToken, refreshToken));

			return;
		}

		if("done".equals(authenticator.getLoginState()) && !loginCompleted) {

			loginCompleted = true;
			browserAuth = null;
			authenticator.resetLoginState();

			getAfterLoginRunnable().run();

			return;
		}

		if(browserAuth.getState() == MicrosoftBrowserAuth.State.FAILED) {
			authenticator.resetLoginState();
		}
	}

	// 离线登录：UUID/Token 用占位值，皮肤走本地缓存
	private void loginOffline(AccountManager accountManager, FileManager fileManager) {

		File renameFile = new File(fileManager.getCacheDir(), "skin/" + textBox.getText() + ".png");
		File headDir = new File(fileManager.getCacheDir(), "head");

		Account acc = new Account(textBox.getText(), "0", "0", AccountType.OFFLINE);

		if(offlineSkin != null) {
			offlineSkin.renameTo(renameFile);
			offlineSkin = renameFile;
		}

		if(offlineSkin != null && offlineSkin.exists()) {

			acc.setSkinFile(offlineSkin);

			try {

				BufferedImage rawImage = ImageIO.read(offlineSkin);
				BufferedImage headImage = ImageUtils.scissor(rawImage, 8, 8, 8, 8);
				BufferedImage layerImage = ImageUtils.scissor(rawImage, 40, 8, 8, 8);
				BufferedImage conbineImage = ImageUtils.combine(headImage, layerImage);

				ImageIO.write(ImageUtils.resize(conbineImage, 128, 128), "png", new File(headDir, acc.getName() + ".png"));
			} catch(Exception e) {}
		}

		if(accountManager.getAccountByName(acc.getName()) == null) {
			accountManager.getAccounts().add(acc);
		}

        accountManager.switchAccount(acc);

        offlineSkin = null;

        getAfterLoginRunnable().run();
	}

	// Token 登录：直接把存档里的 token 当成 session 用
	private void loginWithToken(AccountManager accountManager) {

		String token = tokenBox.getText().trim();

		if(token.isEmpty()) {
			return;
		}

		String name = textBox.getText().trim();

		if(name.isEmpty()) {
			name = resolveTokenName(token);
		}

		String uuid = uuidBox.getText().trim();

		if(uuid.isEmpty()) {
			uuid = offlineUuid(name);
		}

		Account acc = new Account(name, uuid, token, AccountType.TOKEN);

		Account exist = accountManager.getAccountByName(name);

		if(exist == null) {
			accountManager.getAccounts().add(acc);
		}

		accountManager.applyStoredSession(acc);
		accountManager.setCurrentAccount(acc);
		accountManager.save();

		tokenBox.setText("");
		uuidBox.setText("");

		getAfterLoginRunnable().run();
	}

	// 微软 token 是 base64 拼的三段，里面一般带着名字；解不出来就退回一个稳定的占位名
	private String resolveTokenName(String token) {

		try {

			String[] parts = token.split("\\.");

			if(parts.length >= 2) {

				String json = new String(Base64.getDecoder().decode(padBase64(parts[1])), StandardCharsets.UTF_8);
				JsonObject object = new JsonParser().parse(json).getAsJsonObject();

				String[] keys = new String[] {"name", "preferred_username", "displayName", "ign", "username"};

				for(String key : keys) {
					if(object.has(key) && !object.get(key).isJsonNull()) {
						return object.get(key).getAsString();
					}
				}
			}
		} catch(Exception e) {
			// 不是 JWT 就不要猜了，用占位名
		}

		return "Token-" + Integer.toHexString(token.hashCode() & 0x7fffffff);
	}

	private String padBase64(String text) {

		StringBuilder builder = new StringBuilder(text.replace('-', '+').replace('_', '/'));

		while(builder.length() % 4 != 0) {
			builder.append('=');
		}

		return builder.toString();
	}

	// 离线 UUID 和原版一样由名字算出来，服务器才不会给两次不同的身份
	private String offlineUuid(String name) {
		return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8)).toString();
	}

	@Override
	public void keyTyped(char typedChar, int keyCode) {

		textBox.keyTyped(typedChar, keyCode);
		uuidBox.keyTyped(typedChar, keyCode);
		tokenBox.keyTyped(typedChar, keyCode);

		if(keyCode == Keyboard.KEY_ESCAPE && !textBox.isFocused() && !uuidBox.isFocused() && !tokenBox.isFocused()) {
			this.setCurrentScene(this.getSceneByClass(MainScene.class));
		}
	}

	private Runnable getAfterLoginRunnable() {

		Runnable runnable = new Runnable() {
			@Override
			public void run() {
		        if(Soar.getInstance().getApi().isFirstLogin()) {
					setCurrentScene(getSceneByClass(LastMessageScene.class));
		        } else {
					setCurrentScene(getSceneByClass(MainScene.class));
		        }
			}
		};

		return runnable;
	}
}
