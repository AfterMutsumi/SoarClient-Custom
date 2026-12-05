package me.eldodebug.soar.gui.mainmenu;

import java.awt.Color;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;

import org.lwjgl.input.Mouse;

import me.eldodebug.soar.Soar;
import me.eldodebug.soar.gui.mainmenu.impl.AccountScene;
import me.eldodebug.soar.gui.mainmenu.impl.BackgroundScene;
import me.eldodebug.soar.gui.mainmenu.impl.MainScene;
import me.eldodebug.soar.gui.mainmenu.impl.welcome.AccentColorSelectScene;
import me.eldodebug.soar.gui.mainmenu.impl.welcome.CheckingDataScene;
import me.eldodebug.soar.gui.mainmenu.impl.welcome.FirstLoginScene;
import me.eldodebug.soar.gui.mainmenu.impl.welcome.LastMessageScene;
import me.eldodebug.soar.gui.mainmenu.impl.welcome.LoginMessageScene;
import me.eldodebug.soar.gui.mainmenu.impl.welcome.ThemeSelectScene;
import me.eldodebug.soar.gui.mainmenu.impl.welcome.WelcomeMessageScene;
import me.eldodebug.soar.management.account.Account;
import me.eldodebug.soar.management.account.AccountManager;
import me.eldodebug.soar.management.color.palette.ColorPalette;
import me.eldodebug.soar.management.event.impl.EventRenderNotification;
import me.eldodebug.soar.management.music.MusicGate;
import me.eldodebug.soar.management.nanovg.NanoVGManager;
import me.eldodebug.soar.management.nanovg.font.Fonts;
import me.eldodebug.soar.management.nanovg.font.Icon;
import me.eldodebug.soar.management.profile.mainmenu.impl.Background;
import me.eldodebug.soar.management.profile.mainmenu.impl.CustomBackground;
import me.eldodebug.soar.management.profile.mainmenu.impl.DefaultBackground;
import me.eldodebug.soar.utils.MathUtils;
import me.eldodebug.soar.utils.animation.normal.Animation;
import me.eldodebug.soar.utils.animation.normal.Direction;
import me.eldodebug.soar.utils.animation.normal.other.DecelerateAnimation;
import me.eldodebug.soar.utils.animation.simple.SimpleAnimation;
import me.eldodebug.soar.utils.mouse.MouseUtils;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.ResourceLocation;

public class GuiSoarMainMenu extends GuiScreen {

	private MainMenuScene currentScene;
	
	private SimpleAnimation closeFocusAnimation = new SimpleAnimation();
	private SimpleAnimation backgroundSelectFocusAnimation = new SimpleAnimation();
	private SimpleAnimation[] backgroundAnimations = new SimpleAnimation[2];
	
    private boolean openAccount;
    private SimpleAnimation accountAnimation = new SimpleAnimation();
    
    private ArrayList<MainMenuScene> scenes = new ArrayList<MainMenuScene>();
    
    private Account removeAccount;
    
    private Animation fadeIconAnimation, fadeBackgroundAnimation;
	public GuiSoarMainMenu() {
		
		Soar instance = Soar.getInstance();
		
		for(int i = 0; i < backgroundAnimations.length; i++) {
			backgroundAnimations[i] = new SimpleAnimation();
		}
		
		scenes.add(new MainScene(this));
		scenes.add(new AccountScene(this));
		scenes.add(new BackgroundScene(this));
		scenes.add(new WelcomeMessageScene(this));
		scenes.add(new ThemeSelectScene(this));
		scenes.add(new AccentColorSelectScene(this));
		scenes.add(new LoginMessageScene(this));
		scenes.add(new FirstLoginScene(this));
		scenes.add(new LastMessageScene(this));
		scenes.add(new CheckingDataScene(this));
		
		if(instance.getApi().isFirstLogin()) {
			currentScene = getSceneByClass(WelcomeMessageScene.class);
		} else {
			if(instance.getAccountManager().getCurrentAccount() == null) {
				currentScene = getSceneByClass(AccountScene.class);
			} else {
				currentScene = getSceneByClass(MainScene.class);
			}
		}
	}
	
	@Override
	public void initGui() {
		
		currentScene.initGui();
		
		// 上面那行会把场景切进主菜单（可能触发场景回调），所以暂停放在最后。
		//
		// 只暂停，不负责续播：这里只是「回到菜单」，玩家还没选定去哪个世界。
		// 真正的恢复点在世界加载（SoarHandler.onLoadWorld → MusicGate.resumeOnWorldJoin），
		// 所以点「单人游戏」「多人游戏」「设置」都不会再把歌放起来。
		MusicGate.pauseForMenu();
	}
	
	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		
		ScaledResolution sr = new ScaledResolution(mc);
		
		Soar instance = Soar.getInstance();
		NanoVGManager nvg = instance.getNanoVGManager();
		boolean isFirstLogin = instance.getApi().isFirstLogin();
		
		if(removeAccount != null) {
			instance.getAccountManager().getAccounts().remove(removeAccount);
			instance.getAccountManager().save();
			removeAccount = null;
		}
		
		backgroundAnimations[0].setAnimation(Mouse.getX(), 16);
		backgroundAnimations[1].setAnimation(Mouse.getY(), 16);
		
		nvg.setupAndDraw(() -> {
			
			drawNanoVG(sr, instance, nvg);
			
			if(!isFirstLogin) {
				drawButtons(mouseX, mouseY, sr, nvg);
			}
		});
		
		if(!isFirstLogin) {
			drawAccount(mouseX, mouseY, instance, nvg);
		}
		
		if(currentScene != null) {
			currentScene.drawScreen(mouseX, mouseY, partialTicks);
		}
		
		if(fadeBackgroundAnimation == null || (fadeBackgroundAnimation != null && !fadeBackgroundAnimation.isDone(Direction.FORWARDS))) {
			nvg.setupAndDraw(() -> drawSplashScreen(sr, nvg));
		}
		
		nvg.setupAndDraw(() -> {
			new EventRenderNotification().call();
		});
		
		super.drawScreen(mouseX, mouseY, partialTicks);
	}
	
	private void drawNanoVG(ScaledResolution sr, Soar instance, NanoVGManager nvg) {
		
		String copyright = "Copyright Mojang AB. Do not distribute!";
		Background currentBackground = instance.getProfileManager().getBackgroundManager().getCurrentBackground();
		
		// 视差位移必须钉在「图片永远盖满整屏」的范围内，见 backgroundOffsetX 的注释。
		float bgX = backgroundOffsetX();
		float bgY = backgroundOffsetY();
		float bgWidth = sr.getScaledWidth() + BACKGROUND_OVERSCAN_X;
		float bgHeight = sr.getScaledHeight() + BACKGROUND_OVERSCAN_Y;
		
		if(currentBackground instanceof DefaultBackground) {
			
			DefaultBackground bg = (DefaultBackground) currentBackground;
			
			nvg.drawImage(bg.getImage(), bgX, bgY, bgWidth, bgHeight);
		}else if(currentBackground instanceof CustomBackground) {
			
			CustomBackground bg = (CustomBackground) currentBackground;
			
			nvg.drawImage(bg.getImage(), bgX, bgY, bgWidth, bgHeight);
		}

		nvg.drawText(copyright, sr.getScaledWidth() - (nvg.getTextWidth(copyright, 9, Fonts.REGULAR)) - 4, sr.getScaledHeight() - 12, new Color(255, 255, 255), 9, Fonts.REGULAR);

		// MiSans 的许可协议要求「在软件中特别注明使用了 MiSans 字体」，左下角这行就是那个注记。
		// 不要把字体文件单独再分发出去 —— 协议只允许随软件嵌入。
		String brand = "SoarClient-Custom v" + instance.getVersion() + "  \u00b7  MiSans font \u00a9 Xiaomi";
		nvg.drawText(brand, 4, sr.getScaledHeight() - 12, new Color(255, 255, 255), 9, Fonts.REGULAR);
	}
	
	/** 壁纸比屏幕多画出去的像素，视差位移只能在这个范围内用掉。 */
	private static final int BACKGROUND_OVERSCAN_X = 21;
	private static final int BACKGROUND_OVERSCAN_Y = 20;

	/**
	 * 壁纸横向视差位移，范围夹在 {@code [-BACKGROUND_OVERSCAN_X, 0]}。
	 *
	 * <p>原公式是 {@code -21 + Mouse.getX() / 90}：位移随鼠标像素线性增长、没有上界。
	 * 窗口宽 2560 时能到 +7.4，壁纸左边缘于是跑进屏幕里面，左边露出一条竖缝；鼠标移出窗口时
	 * Mouse.getX() 还会是负数，右边同样会露。主菜单既不画 panorama 也不调 drawDefaultBackground，
	 * 缝里没有任何东西覆盖，留下的是上一帧的残留画面 —— 前几帧的壁纸位置略有不同，
	 * 叠起来就是「一层一层堆上去」的样子。</p>
	 *
	 * <p>公式本身不动（那样在正常范围内手感完全不变），只把结果夹到溢出量以内，
	 * 保证无论鼠标在哪，壁纸恒定盖满整屏。</p>
	 */
	private float backgroundOffsetX() {
		return MathUtils.clamp(-BACKGROUND_OVERSCAN_X + backgroundAnimations[0].getValue() / 90F,
			-BACKGROUND_OVERSCAN_X, 0F);
	}

	/** 纵向同理：范围 {@code [-BACKGROUND_OVERSCAN_Y, 0]}，超出就夹住，不让底边露缝。 */
	private float backgroundOffsetY() {
		return MathUtils.clamp(backgroundAnimations[1].getValue() * -1F / 90F, -BACKGROUND_OVERSCAN_Y, 0F);
	}

	private void drawButtons(int mouseX, int mouseY, ScaledResolution sr, NanoVGManager nvg) {
		
		closeFocusAnimation.setAnimation(MouseUtils.isInside(mouseX, mouseY, sr.getScaledWidth() - 28, 6, 22, 22) ? 1.0F : 0.0F, 16);
		
		nvg.drawRoundedRect(sr.getScaledWidth() - 28, 6, 22, 22, 4, this.getBackgroundColor());
		nvg.drawCenteredText(Icon.X, sr.getScaledWidth() - 19F, 8F, new Color(255, 255 - (int) (closeFocusAnimation.getValue() * 200), 255 - (int) (closeFocusAnimation.getValue() * 200)), 18, Fonts.ICON);
		
		backgroundSelectFocusAnimation.setAnimation(MouseUtils.isInside(mouseX, mouseY, sr.getScaledWidth() - 28 - 28, 6, 22, 22) ? 1.0F : 0.0F, 16);
		
		nvg.drawRoundedRect(sr.getScaledWidth() - 28 - 28, 6, 22, 22, 4, this.getBackgroundColor());
		nvg.drawCenteredText(Icon.IMAGE, sr.getScaledWidth() - 19F - 26.5F, 9.5F, new Color(255 - (int) (backgroundSelectFocusAnimation.getValue() * 200), 255, 255 - (int) (backgroundSelectFocusAnimation.getValue() * 200)), 15, Fonts.ICON);
		

		


	}
	
	private void drawAccount(int mouseX, int mouseY, Soar instance, NanoVGManager nvg) {
		
		Account currentAccount = instance.getAccountManager().getCurrentAccount();
		
		nvg.setupAndDraw(() -> drawAccountNanoVG(mouseX, mouseY, instance, nvg, currentAccount));
	}
	
	private void drawAccountNanoVG(int mouseX, int mouseY, Soar instance, NanoVGManager nvg, Account currentAccount) {
		
		AccountManager accountManager = instance.getAccountManager();
		
		if(accountManager.getCurrentAccount() != null) {
			File headFile = new File(instance.getFileManager().getCacheDir(), "head/" + accountManager.getCurrentAccount().getName() + ".png");
			String name = currentAccount.getName();
			ColorPalette palette = instance.getColorManager().getPalette();
			
			float maxUserWidth = nvg.getTextWidth(name, 9.5F, Fonts.REGULAR);
			float progress = accountAnimation.getValue();
			int size = accountManager.getAccounts().size() - 1;
			int offsetY = 20;
			
			for(Account acc : accountManager.getAccounts()) {
				
				float tWidth = nvg.getTextWidth(acc.getName(), 9.5F, Fonts.REGULAR);
				
				if(tWidth > maxUserWidth) {
					maxUserWidth = tWidth;
				}
			}
			
			boolean isInsideAccount = MouseUtils.isInside(mouseX, mouseY, 6, 6, 20, 20);

			if (openAccount) {
				isInsideAccount = true;
			}

			if (MouseUtils.isInside(mouseX, mouseY, 6, 6, 20 + maxUserWidth + 18, 20)) {
			    openAccount = isInsideAccount;
			} else {
			    openAccount = isInsideAccount && MouseUtils.isInside(mouseX, mouseY, 6, 6, 20 + maxUserWidth + 18, 20 + (size * 20));
			}
			
			accountAnimation.setAnimation(openAccount ? 1.0F : 0F, 16);
			
			nvg.drawRoundedRect(6, 6, 20 + (progress * (maxUserWidth + 18)), 20 + (progress * 20 * size), 4, this.getBackgroundColor());
			
			if(!headFile.exists()) {
				nvg.drawPlayerHead(new ResourceLocation("textures/entity/steve.png"), 9, 9, 14, 14, 2);
			}else {
				nvg.drawRoundedImage(headFile, 9, 9, 14, 14, 2);
			}
			
			nvg.save();
			nvg.translate(-18 + (progress * 18), 0);
			nvg.drawText(name, 26, 13, new Color(255, 255, 255, (int) (progress * 255)), 9.5F, Fonts.REGULAR);
			nvg.drawText(Icon.PLUS, maxUserWidth + 29, 10F, new Color(255, 255, 255, (int) (progress * 255)), 13F, Fonts.ICON);
			nvg.restore();
			
			for(Account acc : accountManager.getAccounts()) {
				
				if(!acc.equals(currentAccount)) {
					
					headFile = new File(instance.getFileManager().getCacheDir(), "head/" + acc.getName() + ".png");
					
					nvg.save();
					nvg.translate(0, -18 + (progress * 18));
					
					if(!headFile.exists()) {
						nvg.drawPlayerHead(new ResourceLocation("textures/entity/steve.png"), 9, 9 + offsetY, 14, 14, 2, accountAnimation.getValue());
					}else {
						nvg.drawRoundedImage(headFile, 9, 9 + offsetY, 14, 14, 2, accountAnimation.getValue());
					}
					
					nvg.restore();
					
					nvg.save();
					nvg.translate(-18 + (progress * 18), -18 + (progress * 18));
					
					nvg.drawText(acc.getName(), 26, 13 + offsetY, new Color(255, 255, 255, (int) (progress * 255)), 9.5F, Fonts.REGULAR);
					nvg.drawText(Icon.TRASH, maxUserWidth + 30, 11F + offsetY, palette.getMaterialRed((int) (progress * 255)), 10F, Fonts.ICON);
					
					nvg.restore();
					
					offsetY+=20;
				}
			}
		}
	}
	
	private void drawSplashScreen(ScaledResolution sr, NanoVGManager nvg) {
		
		if(fadeIconAnimation == null) {
			fadeIconAnimation = new DecelerateAnimation(1000, 1);
			fadeIconAnimation.setDirection(Direction.FORWARDS);
			fadeIconAnimation.reset();
		}
		
		if(fadeIconAnimation != null) {
			
			if(fadeIconAnimation.isDone(Direction.FORWARDS) && fadeBackgroundAnimation == null) {
				fadeBackgroundAnimation = new DecelerateAnimation(1000, 1);
				fadeBackgroundAnimation.setDirection(Direction.FORWARDS);
				fadeBackgroundAnimation.reset();
			}
			
			nvg.drawRect(0, 0, sr.getScaledWidth(), sr.getScaledHeight(), new Color(0, 0, 0, fadeBackgroundAnimation != null ? (int) (255 - (fadeBackgroundAnimation.getValue() * 255)) : 255));
			nvg.drawCenteredText(Icon.SOAR, sr.getScaledWidth() / 2, (sr.getScaledHeight() / 2) - (nvg.getTextHeight(Icon.SOAR, 130, Fonts.ICON) / 2) - 1, new Color(255, 255, 255, (int) (255 - (fadeIconAnimation.getValue() * 255))), 130, Fonts.ICON);
		}
	}
	
	@Override
	public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
		
		ScaledResolution sr = new ScaledResolution(mc);
		
		Soar instance = Soar.getInstance();
		NanoVGManager nvg = instance.getNanoVGManager();
		AccountManager accountManager = instance.getAccountManager();
		boolean isFirstLogin = instance.getApi().isFirstLogin();
		
		if(mouseButton == 0 && !isFirstLogin) {
			
			if(MouseUtils.isInside(mouseX, mouseY, sr.getScaledWidth() - 28, 6, 22, 22)) {
				mc.shutdown();
			}
			
			if(MouseUtils.isInside(mouseX, mouseY, sr.getScaledWidth() - 28 - 28, 6, 22, 22)) {
				this.setCurrentScene(this.getSceneByClass(BackgroundScene.class));
			}
			
			if(false) {
				// 商店已移除
			}
			
			if(openAccount) {
				
				Account currentAccount = accountManager.getCurrentAccount();
				float maxUserWidth = nvg.getTextWidth(currentAccount.getName(), 9.5F, Fonts.REGULAR);
				int offsetY = 20;
				
				for(Account acc : accountManager.getAccounts()) {
					
					float tWidth = nvg.getTextWidth(acc.getName(), 9.5F, Fonts.REGULAR);
					
					if(tWidth > maxUserWidth) {
						maxUserWidth = tWidth;
					}
				}
				
				if(MouseUtils.isInside(mouseX, mouseY, maxUserWidth + 28, 9, 15, 15)) {
					this.setCurrentScene(getSceneByClass(AccountScene.class));
				}
				
				for(Account acc : accountManager.getAccounts()) {
					
					if(!acc.equals(currentAccount)) {
						
						if(MouseUtils.isInside(mouseX, mouseY, maxUserWidth + 28, 8 + offsetY, 15, 15)) {
							removeAccount = acc;
						}
						
						if(MouseUtils.isInside(mouseX, mouseY, 6, 6 + offsetY, maxUserWidth + 20, 20)) {
							accountManager.switchAccount(acc);
						}
						
						offsetY+=20;
					}
				}
			}
		}
		
		currentScene.mouseClicked(mouseX, mouseY, mouseButton);
		try {
			super.mouseClicked(mouseX, mouseY, mouseButton);
		} catch (IOException e) {}
	}
	
	@Override
	public void mouseReleased(int mouseX, int mouseY, int mouseButton) {
		currentScene.mouseReleased(mouseX, mouseY, mouseButton);
	}
	
	@Override
	public void keyTyped(char typedChar, int keyCode) {
		currentScene.keyTyped(typedChar, keyCode);
	}
	
	@Override
	public void onGuiClosed() {
		
		currentScene.onGuiClosed();
		
		// 关掉主菜单不恢复音乐：点「单人游戏」只是进存档列表，点「设置」也只是进设置页，
		// 都还没进世界。续播交给 MusicGate.resumeOnWorldJoin()。
	}
	
	public MainMenuScene getCurrentScene() {
		return currentScene;
	}

	public void setCurrentScene(MainMenuScene currentScene) {
		
		if(this.currentScene != null) {
			this.currentScene.onSceneClosed();
		}
		
		this.currentScene = currentScene;
		
		if(this.currentScene != null) {
			this.currentScene.initScene();
		}
	}
	
	public boolean isDoneBackgroundAnimation() {
		return fadeBackgroundAnimation != null && fadeBackgroundAnimation.isDone(Direction.FORWARDS);
	}
	
	public MainMenuScene getSceneByClass(Class<? extends MainMenuScene > clazz) {
		
		for(MainMenuScene s : scenes) {
			if(s.getClass().equals(clazz)) {
				return s;
			}
		}
		
		return null;
	}
	
	public Color getBackgroundColor() {
		return new Color(230, 230, 230, 120);
	}
}