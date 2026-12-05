package me.eldodebug.soar.injection.mixin.mixins.entity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import me.eldodebug.soar.injection.interfaces.IMixinEntityPlayer;
import me.eldodebug.soar.management.event.impl.EventAttackEntity;
import me.eldodebug.soar.management.event.impl.EventJump;
import me.eldodebug.soar.management.event.impl.EventSelfSound;
import me.eldodebug.soar.management.mods.impl.skin3d.render.CustomizableModelPart;
import me.eldodebug.soar.management.mods.impl.waveycapes.sim.StickSimulation;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

@Mixin(EntityPlayer.class)
public class MixinEntityPlayer implements IMixinEntityPlayer {

    private CustomizableModelPart headLayer;
	private CustomizableModelPart[] skinLayer;
	
    private StickSimulation stickSimulation = new StickSimulation();
    
	@Inject(method = "attackTargetEntityWithCurrentItem", at = @At("HEAD"))
	public void attackEntity(Entity entity, CallbackInfo ci) {
		if(entity.canAttackWithItem()) {
			new EventAttackEntity(entity).call();
		}
	}
	
	@Inject(method = "jump", at = @At("HEAD"))
    public void preJump(CallbackInfo ci) {
		new EventJump().call();
	}

	/**
	 * 本地音效拦截点 —— 1.8.9 的近战打击声走这里，不走服务端。
	 *
	 * <p>插在 HEAD 且 cancellable：命中特效要"静音原版打击声"时必须真的能把
	 * 这次播放掐掉，而不是把音量改成 0（那样还会占一个声道）。</p>
	 */
	@Inject(method = "playSound", at = @At("HEAD"), cancellable = true)
	public void prePlaySound(String name, float volume, float pitch, CallbackInfo ci) {

		EventSelfSound event = new EventSelfSound(name);
		event.call();

		if(event.isCancelled()) {
			ci.cancel();
		}
	}
	
    @Inject(method = "onUpdate", at = @At("HEAD"))
    private void moveCloakUpdate(CallbackInfo info) {
        if((Object)this instanceof EntityPlayer) {
            simulate((EntityPlayer)(Object)this);
        }
    }
    
    @Override
    public StickSimulation getSimulation() {
        return stickSimulation;
    }
    
	@Override
	public CustomizableModelPart[] getSkinLayers() {
		return skinLayer;
	}
	
	@Override
	public void setupSkinLayers(CustomizableModelPart[] box) {
		this.skinLayer = box;
	}
	
	@Override
	public CustomizableModelPart getHeadLayers() {
		return headLayer;
	}
	
	@Override
	public void setupHeadLayers(CustomizableModelPart box) {
		this.headLayer = box;
	}
}
