package me.eldodebug.soar;

import java.awt.image.BufferedImage;

import javax.imageio.ImageIO;

import org.apache.commons.lang3.StringUtils;

import me.eldodebug.soar.debug.UiCapture;
import me.eldodebug.soar.gui.modmenu.GuiModMenu;
import me.eldodebug.soar.logger.SoarLogger;
import me.eldodebug.soar.management.account.Account;
import me.eldodebug.soar.management.account.AccountManager;
import me.eldodebug.soar.management.account.AccountType;
import me.eldodebug.soar.management.cape.CapeManager;
import me.eldodebug.soar.management.cape.impl.Cape;
import me.eldodebug.soar.management.event.EventTarget;
import me.eldodebug.soar.management.event.impl.EventClickMouse;
import me.eldodebug.soar.management.event.impl.EventJoinServer;
import me.eldodebug.soar.management.event.impl.EventLoadWorld;
import me.eldodebug.soar.management.event.impl.EventLocationCape;
import me.eldodebug.soar.management.event.impl.EventLocationSkin;
import me.eldodebug.soar.management.event.impl.EventReceivePacket;
import me.eldodebug.soar.management.event.impl.EventTick;
import me.eldodebug.soar.management.event.impl.EventUpdateFramebufferSize;
import me.eldodebug.soar.management.event.impl.EventUpdate;
import me.eldodebug.soar.management.mods.HUDMod;
import me.eldodebug.soar.management.mods.Mod;
import me.eldodebug.soar.management.music.MusicGate;
import me.eldodebug.soar.management.profile.Profile;
import me.eldodebug.soar.utils.OptifineUtils;
import me.eldodebug.soar.utils.TargetUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.play.server.S2EPacketCloseWindow;
import net.minecraft.util.ResourceLocation;

public class SoarHandler {

	private Minecraft mc = Minecraft.getMinecraft();
	
	private Soar instance;
	
	private String prevOfflineName;
	private ResourceLocation offlineSkin;
	
	public SoarHandler() {
		instance = Soar.getInstance();
	}
	
	@EventTarget
	public void onTick(EventTick event) {
		OptifineUtils.disableFastRender();
		UiCapture.tick();
	}
	
	/**
	 * 窗口尺寸变了 —— HUD 重新按锚点算坐标。
	 *
	 * <p>HUD 的坐标重算原来只挂在各自的 draw 里（setWidth/setHeight），
	 * 一旦某个 HUD 当帧没在绘制（未启用、暂停菜单里、当前没有计分板），
	 * 窗口缩放就完全没人处理，重新放大后它还停在旧尺寸的边上。
	 * 这个事件由 {@code MixinMinecraft.updateFramebufferSize} 触发，每次 resize 必到。</p>
	 */
	@EventTarget
	public void onUpdateFramebufferSize(EventUpdateFramebufferSize event) {
		
		if(instance.getModManager() == null) {
			return;
		}
		
		for(Mod m : instance.getModManager().getHudMods()) {
			((HUDMod) m).onScreenResized();
		}
	}
	
	/**
	 * 世界加载完成 —— 音乐真正的恢复点。
	 *
	 * <p>放在这里而不是主菜单的 {@code onGuiClosed()}：关掉主菜单只代表玩家点了
	 * 「单人游戏」或「多人游戏」，他还在存档列表 / 服务器列表里挑，
	 * 那时候放歌就是用户抱怨的「还没进世界就开始播」。
	 * 只有世界真的开始加载了才算「开玩」。</p>
	 *
	 * <p>顺序刻意排在 {@link #onJoinServer} 之前：进服时那个方法会
	 * {@code disableAll()} + 载入档案，可能连带动到音乐模块的设置，
	 * 先把歌恢复起来再让档案去改，才不会出现「刚 play 又被配置覆盖」。</p>
	 */
	@EventTarget
	public void onLoadWorld(EventLoadWorld event) {
		MusicGate.resumeOnWorldJoin();
	}
	
	@EventTarget
	public void onJoinServer(EventJoinServer event) {
		for(Profile p : instance.getProfileManager().getProfiles()) {
			if(!p.getServerIp().isEmpty() && StringUtils.containsIgnoreCase(event.getIp(), p.getServerIp())) {
				instance.getModManager().disableAll();
				instance.getProfileManager().load(p.getJsonFile());
				break;
			}
		}
	}
	
	@EventTarget
	public void onUpdate(EventUpdate event) {
		TargetUtils.onUpdate();
	}
	
	@EventTarget
	public void onClickMouse(EventClickMouse event) {
        if (mc.gameSettings.keyBindTogglePerspective.isPressed()) {
            mc.gameSettings.thirdPersonView = (mc.gameSettings.thirdPersonView + 1) % 3;
            mc.renderGlobal.setDisplayListEntitiesDirty();
        }
	}
	
	@EventTarget
	public void onReceivePacket(EventReceivePacket event) {
    	if(event.getPacket() instanceof S2EPacketCloseWindow && mc.currentScreen instanceof GuiModMenu) {
    		event.setCancelled(true);
    	}
	}
	
	@EventTarget
	public void onCape(EventLocationCape event) {
		
		CapeManager capeManager = instance.getCapeManager();
		
		if(event.getPlayerInfo() != null && event.getPlayerInfo().getGameProfile().getId().equals(mc.thePlayer.getGameProfile().getId())) {
			
			Cape currentCape = capeManager.getCurrentCape();
			
			if(!currentCape.equals(capeManager.getCapeByName("None"))) {
				event.setCancelled(true);
				event.setCape(currentCape.getCape());
			}
		}
	}
	
	@EventTarget
	public void onSkin(EventLocationSkin event) {
		
		if(event.getPlayerInfo() != null && event.getPlayerInfo().getGameProfile().getId().equals(mc.thePlayer.getGameProfile().getId())) {
			
			AccountManager accountManager = instance.getAccountManager();
			Account currentAccount = accountManager == null ? null : accountManager.getCurrentAccount();
			
			// No account at all (e.g. a launcher that hands over no session) used to
			// throw from inside the render loop on every frame; just leave the skin alone.
			if(currentAccount == null) {
				return;
			}
			
			if(currentAccount.getType().equals(AccountType.OFFLINE)) {
				
				if(prevOfflineName != currentAccount.getName()) {
					
					if(currentAccount.getSkinFile() != null) {
						try {
							
				            BufferedImage t = ImageIO.read(currentAccount.getSkinFile());
				            DynamicTexture nibt = new DynamicTexture(t);
				            
				            offlineSkin = mc.getTextureManager().getDynamicTextureLocation("offlineskin", nibt);
						} catch(Exception e) {
							SoarLogger.error("Failed to load offline skin", e);
						}
					}
				}
				
				if(offlineSkin != null) {
					event.setCancelled(true);
					event.setSkin(offlineSkin);
				}
			}
		}
	}
}
