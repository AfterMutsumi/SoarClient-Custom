package me.eldodebug.soar.management.mods.impl;

import java.awt.Color;

import org.lwjgl.opengl.GL11;

import me.eldodebug.soar.management.event.EventTarget;
import me.eldodebug.soar.management.event.impl.EventRender3D;
import me.eldodebug.soar.management.language.TranslateText;
import me.eldodebug.soar.management.mods.Mod;
import me.eldodebug.soar.management.mods.ModCategory;
import me.eldodebug.soar.management.mods.settings.impl.ColorSetting;
import me.eldodebug.soar.management.mods.settings.impl.NumberSetting;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;

/**
 * 自定义天空。
 *
 * <p>在天上盖一层会慢慢流动的渐变天穹，把原版那片蓝天换掉。</p>
 *
 * <p>没有去改原版的 renderSky，是因为那要新加一条注入进 RenderGlobal，
 * 一旦和光影、别的天空模组撞车就是整屏黑。这里改成在世界画完之后
 * 补一个巨大的球壳：深度测试开着、深度写入关掉，靠地形把它挡住，
 * 于是只有天空那块被覆盖，是「盖上去」而不是「换掉」。</p>
 */
public class CustomSkyMod extends Mod {

	/** 天穹半径（方块）。要比常规视距大，太近会把远处地形糊掉。 */
	private NumberSetting sizeSetting = new NumberSetting(TranslateText.SCALE, this, 180, 80, 200, false);

	/** 颜色流动速度。0 就是完全静止。 */
	private NumberSetting speedSetting = new NumberSetting(TranslateText.SPEED, this, 0.35, 0, 3, false);

	/** 整体不透明度。 */
	private NumberSetting alphaSetting = new NumberSetting(TranslateText.ALPHA, this, 230, 0, 255, true);

	/** 天顶颜色（头顶那一片）。 */
	private ColorSetting topColorSetting = new ColorSetting(TranslateText.COLOR, this, new Color(34, 88, 186), true);

	/** 地平线颜色（靠近视线尽头那一片）。 */
	private ColorSetting bottomColorSetting = new ColorSetting(TranslateText.CUSTOM_COLOR, this, new Color(178, 212, 246), true);

	public CustomSkyMod() {
		super(TranslateText.CUSTOM_SKY, TranslateText.CUSTOM_SKY_DESCRIPTION, ModCategory.RENDER);
	}

	@EventTarget
	public void onRender3D(EventRender3D event) {

		Entity view = mc.getRenderViewEntity();

		if (view == null || mc.theWorld == null) {
			return;
		}

		double radius = Math.min(sizeSetting.getValue(), 200D);
		double speed = speedSetting.getValue();
		float alpha = alphaSetting.getValueFloat() / 255F;

		Color top = topColorSetting.getColor();
		Color bottom = bottomColorSetting.getColor();

		float topR = top.getRed() / 255F;
		float topG = top.getGreen() / 255F;
		float topB = top.getBlue() / 255F;

		float bottomR = bottom.getRed() / 255F;
		float bottomG = bottom.getGreen() / 255F;
		float bottomB = bottom.getBlue() / 255F;

		double time = (System.currentTimeMillis() % 1000000L) / 1000D * speed;

		float partialTicks = event.getPartialTicks();

		double camX = view.lastTickPosX + (view.posX - view.lastTickPosX) * partialTicks - mc.getRenderManager().viewerPosX;
		double camY = view.lastTickPosY + (view.posY - view.lastTickPosY) * partialTicks - mc.getRenderManager().viewerPosY;
		double camZ = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * partialTicks - mc.getRenderManager().viewerPosZ;

		GL11.glPushMatrix();
		GL11.glTranslated(camX, camY, camZ);

		GL11.glDisable(3553);
		GL11.glDisable(2884);
		GL11.glEnable(3042);
		GL11.glBlendFunc(770, 771);
		GL11.glEnable(2929);
		GL11.glDepthMask(false);
		GL11.glShadeModel(7425);

		int segments = 48;
		int rings = 24;

		GL11.glBegin(GL11.GL_TRIANGLE_STRIP);

		for (int ring = 0; ring < rings; ring++) {

			double phi1 = Math.PI * ring / rings;
			double phi2 = Math.PI * (ring + 1) / rings;

			for (int seg = 0; seg <= segments; seg++) {

				double theta = 2D * Math.PI * seg / segments;

				drawVertex(phi1, theta, radius, time, topR, topG, topB, bottomR, bottomG, bottomB, alpha);
				drawVertex(phi2, theta, radius, time, topR, topG, topB, bottomR, bottomG, bottomB, alpha);
			}
		}

		GL11.glEnd();

		GL11.glShadeModel(7424);
		GL11.glDepthMask(true);
		GL11.glDisable(3042);
		GL11.glEnable(2884);
		GL11.glEnable(3553);
		GL11.glPopMatrix();
		GlStateManager.resetColor();
	}

	private void drawVertex(double phi, double theta, double radius, double time,
			float topR, float topG, float topB, float bottomR, float bottomG, float bottomB, float alpha) {

		double sinPhi = Math.sin(phi);

		double x = Math.sin(theta) * sinPhi * radius;
		double y = Math.cos(phi) * radius;
		double z = Math.cos(theta) * sinPhi * radius;

		double vertical = (Math.cos(phi) + 1D) * 0.5D;
		double wave = Math.sin(phi * 4D + time) * 0.10D;
		double mix = Math.max(0D, Math.min(1D, vertical + wave));

		float r = (float) (bottomR + (topR - bottomR) * mix);
		float g = (float) (bottomG + (topG - bottomG) * mix);
		float b = (float) (bottomB + (topB - bottomB) * mix);

		GL11.glColor4f(r, g, b, alpha);
		GL11.glVertex3d(x, y, z);
	}
}
