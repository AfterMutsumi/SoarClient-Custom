package me.eldodebug.soar.injection.mixin.mixins.render;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import me.eldodebug.soar.debug.ParticleCullStats;
import me.eldodebug.soar.management.mods.impl.FPSBoostMod;
import net.minecraft.client.particle.EffectRenderer;
import net.minecraft.client.particle.EntityFX;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.culling.ClippingHelperImpl;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.entity.Entity;

/**
 * 粒子视锥裁剪（移植自 FPSMaster-Edge 的 EffectRendererMixin_ParticleCulling，GPL-3.0，
 * 本项目同样以 GPL-3.0 兼容方式使用，算法本身是公开的视锥剔除）。
 *
 * 原版 renderParticles 会把每一层列表里的粒子全部丢进 tessellator，哪怕它在
 * 视野外。宽粒子场（爆炸、下雨、大量掉落物）时这是白给的顶点开销。
 *
 * 两个注入点：
 *  HEAD   —— 用插值后的相机位置建一次 Frustum，整趟 renderParticles 复用；
 *  Redirect —— 替换唯一的 EntityFX.renderParticle 调用，盒子在视锥外就跳过。
 *
 * 为什么相机位置必须在这里自己算：原版是在 renderParticles 方法体内部才把
 * lastTickPos + delta * partialTicks 写进 EntityFX.interpPosX/Y/Z 的，HEAD 时
 * 读到的还是上一帧的值，直接用会整体偏一帧。
 */
@Mixin(EffectRenderer.class)
public class MixinEffectRenderer {

	/**
	 * 包围盒半边长。故意给宽：漏裁只是多几个顶点，误裁就是粒子凭空消失。
	 *
	 * <p>四边形本身的半边是 {@code 0.1 * particleScale}（EntityFX.renderParticle 里
	 *  {@code fstore 13 = 0.1f * particleScale}），普通粒子远小于 1 格，0.5 是它的数倍。</p>
	 */
	@Unique
	private static final double PARTICLE_CULL_MARGIN = 0.5D;

	/**
	 * 包围盒必须同时罩住上一 tick 和这一 tick 的位置。
	 *
	 * <p>粒子画在 {@code lastTickPos + (pos - lastTickPos) * partialTicks}，
	 * 只拿 {@code pos} 建盒子时，一 tick 位移超过边距的快粒子（爆炸、烟花）
	 * 会在部分 partialTicks 上被判出画面而闪掉。</p>
	 */
	@Unique
	private static double cullMin(double lastTick, double current) {
		return (lastTick < current ? lastTick : current) - PARTICLE_CULL_MARGIN;
	}

	@Unique
	private static double cullMax(double lastTick, double current) {
		return (lastTick > current ? lastTick : current) + PARTICLE_CULL_MARGIN;
	}

	@Unique
	private Frustum particleFrustum;

	@Inject(method = "renderParticles", at = @At("HEAD"))
	public void captureParticleFrustum(Entity camera, float partialTicks, CallbackInfo ci) {

		ParticleCullStats.reset();

		FPSBoostMod mod = FPSBoostMod.getInstance();

		if(mod == null || !mod.isToggled() || !mod.getParticleCullSetting().isToggled()) {
			particleFrustum = null;
			return;
		}

		Frustum frustum = new Frustum(ClippingHelperImpl.getInstance());
		frustum.setPosition(
				camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * partialTicks,
				camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * partialTicks,
				camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * partialTicks);

		particleFrustum = frustum;
	}

	@Redirect(method = "renderParticles", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/particle/EntityFX;renderParticle(Lnet/minecraft/client/renderer/WorldRenderer;Lnet/minecraft/entity/Entity;FFFFFF)V"))
	public void cullParticle(EntityFX particle, WorldRenderer worldRenderer, Entity camera, float partialTicks,
			float rotationX, float rotationXZ, float rotationZ, float rotationYZ, float rotationXY) {

		Frustum frustum = particleFrustum;

		if(frustum != null) {
			ParticleCullStats.tested++;
			ParticleCullStats.totalTested++;
		}

		if(frustum != null && !frustum.isBoxInFrustum(
				cullMin(particle.lastTickPosX, particle.posX), cullMin(particle.lastTickPosY, particle.posY), cullMin(particle.lastTickPosZ, particle.posZ),
				cullMax(particle.lastTickPosX, particle.posX), cullMax(particle.lastTickPosY, particle.posY), cullMax(particle.lastTickPosZ, particle.posZ))) {
			ParticleCullStats.culled++;
			ParticleCullStats.totalCulled++;
			return;
		}

		particle.renderParticle(worldRenderer, camera, partialTicks, rotationX, rotationXZ, rotationZ, rotationYZ, rotationXY);
	}
}
