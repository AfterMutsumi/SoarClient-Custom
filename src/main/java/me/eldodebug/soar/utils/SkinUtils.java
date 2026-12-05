package me.eldodebug.soar.utils;

import java.util.HashMap;
import java.util.Map;

import me.eldodebug.soar.injection.interfaces.IMixinEntityPlayer;
import me.eldodebug.soar.management.mods.impl.skin3d.opengl.NativeImage;
import me.eldodebug.soar.management.mods.impl.skin3d.render.CustomizableModelPart;
import me.eldodebug.soar.management.mods.impl.skin3d.render.SolidPixelWrapper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

public class SkinUtils {
	
    /**
     * 烘不出 3D 层的皮肤先记一笔，别再每帧重试。
     *
     * <p>HD 皮肤（128×128 及以上）和老的 64×32 皮肤都会在 NativeImage 的尺寸校验那里
     * 被拒掉。渲染层是每帧调用 doRenderLayer 的，如果每次都重新走一遍
     * downloadTexture（带 glGetTexImage 和 GL 状态切换），一个满编服务器里几十个
     * 玩家就是每帧几百次无效的驱动往返。</p>
     *
     * <p>但不能永久记 —— 玩家换皮肤、服务端把 HD 图换成标准 64×64 之后应该自己恢复。
     * 所以记的是「什么时候拒的」，过了 {@link #RETRY_AFTER_MS} 就重新探一次。
     * 上限 {@link #REJECT_CACHE_LIMIT} 条，超了清空重来，避免无限涨。</p>
     */
    private static final Map<ResourceLocation, Long> REJECTED_SKINS = new HashMap<ResourceLocation, Long>();
    private static final int REJECT_CACHE_LIMIT = 512;
    private static final long RETRY_AFTER_MS = 30000L;

    /** 1.8.9 标准皮肤尺寸；SolidPixelWrapper 里六个 wrapBox 的 UV 全按这个布局写死 */
    private static final int SKIN_SIZE = 64;

    private static boolean isRejected(ResourceLocation key) {
        Long at = REJECTED_SKINS.get(key);

        if(at == null) {
            return false;
        }

        if(System.currentTimeMillis() - at.longValue() < RETRY_AFTER_MS) {
            return true;
        }

        REJECTED_SKINS.remove(key);
        return false;
    }

    private static void reject(ResourceLocation key) {
        if(REJECTED_SKINS.size() >= REJECT_CACHE_LIMIT) {
            REJECTED_SKINS.clear();
        }
        REJECTED_SKINS.put(key, Long.valueOf(System.currentTimeMillis()));
    }

    public static boolean hasCustomSkin(AbstractClientPlayer player) {
        return !DefaultPlayerSkin.getDefaultSkin((player).getUniqueID()).equals((player).getLocationSkin());
    }

    private static NativeImage getSkinTexture(AbstractClientPlayer player) {
        return getTexture(player.getLocationSkin());
    }
    
    private static NativeImage getTexture(ResourceLocation resource) {

        // 已经确认烘不了的皮肤直接跳过，不碰 GL
        if(isRejected(resource)) {
        	return null;
        }
        
        TextureManager textureManager = Minecraft.getMinecraft().getTextureManager();
        ITextureObject abstractTexture = textureManager.getTexture(resource);
        
        if(abstractTexture == null) {
        	return null;
        }
        
        int textureId = abstractTexture.getGlTextureId();
        
        // 纹理还没上传完 / 已经被释放时 id 是 -1 或 0，绑上去要么是空纹理，
        // 要么是上一个残留对象 —— 前者读不出东西，后者会掏出完全不相干的尺寸
        if(textureId <= 0) {
        	return null;
        }
        
        NativeImage skin = new NativeImage(64, 64, false);
        
        // 读的是「当前激活纹理单元」上的绑定，所以必须先把激活单元钉到 0。
        // 只调 GlStateManager 会踩缓存短路（缓存认为已经是 unit0 就不发指令，
        // 而真实状态可能被别家客户端 raw 改成 unit1），所以两条路都走一遍。
        int previousUnit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        
        try {
            GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GL13.glActiveTexture(OpenGlHelper.defaultTexUnit);
            
            GlStateManager.bindTexture(textureId);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, textureId);
            
            // 先问驱动这一层到底多大。0 是「还没上传完」——不能当成坏皮肤拉黑，
            // 下载线程下次就好了，所以直接返回、下一帧再说。
            int texWidth = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
            int texHeight = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            
            if(texWidth <= 0 || texHeight <= 0) {
            	skin.close();
            	return null;
            }
            
            if(texWidth != SKIN_SIZE || texHeight != SKIN_SIZE) {
            	// 尺寸对不上（HD 皮肤 / 老的 64×32 / 被别的客户端换过的缓存）。
            	// 硬读会越界写进驱动，记下来别再重试，直接退回 2D 渲染
            	skin.close();
            	reject(resource);
            	return null;
            }
            
            if(!skin.downloadTexture(0, false)) {
            	skin.close();
            	reject(resource);
            	return null;
            }
        } catch (Throwable t) {
            skin.close();
            reject(resource);
            return null;
        } finally {
            GlStateManager.bindTexture(previousTexture);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, previousTexture);
            
            GlStateManager.setActiveTexture(previousUnit);
            GL13.glActiveTexture(previousUnit);
        }
        
        return skin;
    }
    
    public static boolean setup3dLayers(AbstractClientPlayer abstractClientPlayerEntity, IMixinEntityPlayer settings, boolean thinArms, ModelPlayer model) {
    	
        if(!hasCustomSkin(abstractClientPlayerEntity)) {
            return false;
        }
        
        NativeImage skin = getSkinTexture(abstractClientPlayerEntity);
        
        if(skin == null) {
        	return false;
        }
        
        try {
            CustomizableModelPart[] layers = new CustomizableModelPart[5];
            layers[0] = SolidPixelWrapper.wrapBox(skin, 4, 12, 4, 0, 48, true, 0f);
            layers[1] = SolidPixelWrapper.wrapBox(skin, 4, 12, 4, 0, 32, true, 0f);
            
            if(thinArms) {
                layers[2] = SolidPixelWrapper.wrapBox(skin, 3, 12, 4, 48, 48, true, -2.5f);
                layers[3] = SolidPixelWrapper.wrapBox(skin, 3, 12, 4, 40, 32, true, -2.5f);
            } else {
                layers[2] = SolidPixelWrapper.wrapBox(skin, 4, 12, 4, 48, 48, true, -2.5f);
                layers[3] = SolidPixelWrapper.wrapBox(skin, 4, 12, 4, 40, 32, true, -2.5f);
            }
            
            layers[4] = SolidPixelWrapper.wrapBox(skin, 8, 12, 4, 16, 32, true, -0.8f);
            settings.setupSkinLayers(layers);
            settings.setupHeadLayers(SolidPixelWrapper.wrapBox(skin, 8, 8, 8, 32, 0, false, 0.6f));
        } catch (Throwable t) {
        	// 单张皮肤烘失败只放弃这个玩家的 3D 层，绝不能把整个客户端带走
        	return false;
        } finally {
        	skin.close();
        }
        
        return true;
    }
}
