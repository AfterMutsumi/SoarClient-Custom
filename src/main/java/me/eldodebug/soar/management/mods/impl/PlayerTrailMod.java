package me.eldodebug.soar.management.mods.impl;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

import org.lwjgl.opengl.GL11;

import me.eldodebug.soar.Soar;
import me.eldodebug.soar.management.color.AccentColor;
import me.eldodebug.soar.management.event.EventTarget;
import me.eldodebug.soar.management.event.impl.EventLoadWorld;
import me.eldodebug.soar.management.event.impl.EventRender3D;
import me.eldodebug.soar.management.event.impl.EventUpdate;
import me.eldodebug.soar.management.language.TranslateText;
import me.eldodebug.soar.management.mods.Mod;
import me.eldodebug.soar.management.mods.ModCategory;
import me.eldodebug.soar.management.mods.settings.impl.NumberSetting;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.Vec3;

public class PlayerTrailMod extends Mod {

	private List<Vec3> path = new ArrayList<Vec3>();

	private NumberSetting lengthSetting = new NumberSetting(TranslateText.DISTANCE, this, 40, 5, 120, true);
	private NumberSetting widthSetting = new NumberSetting(TranslateText.WIDTH, this, 3, 1, 8, false);
	private NumberSetting alphaSetting = new NumberSetting(TranslateText.ALPHA, this, 200, 30, 255, true);

	public PlayerTrailMod() {
		super(TranslateText.PLAYER_TRAIL, TranslateText.PLAYER_TRAIL_DESCRIPTION, ModCategory.RENDER);
	}

	@EventTarget
	public void onUpdate(EventUpdate event) {

		if(mc.thePlayer == null || mc.theWorld == null) {
			path.clear();
			return;
		}

		Vec3 current = new Vec3(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ);

		if(path.isEmpty() || path.get(path.size() - 1).distanceTo(current) > 0.12D) {
			path.add(current);
		} else {
			path.set(path.size() - 1, current);
		}

		while(path.size() > lengthSetting.getValueInt()) {
			path.remove(0);
		}
	}

	@EventTarget
	public void onLoadWorld(EventLoadWorld event) {
		path.clear();
	}

	@EventTarget
	public void onRender3D(EventRender3D event) {

		if(path.size() < 2) {
			return;
		}

		AccentColor accentColor = Soar.getInstance().getColorManager().getCurrentColor();
		Color base = accentColor.getInterpolateColor();

		float red = base.getRed() / 255F;
		float green = base.getGreen() / 255F;
		float blue = base.getBlue() / 255F;
		float alpha = alphaSetting.getValueFloat() / 255F;
		float width = widthSetting.getValueFloat();
		float partialTicks = event.getPartialTicks();

		double viewerX = mc.getRenderManager().viewerPosX;
		double viewerY = mc.getRenderManager().viewerPosY;
		double viewerZ = mc.getRenderManager().viewerPosZ;

		GL11.glPushMatrix();
		GL11.glDisable(3553);
		GL11.glEnable(3042);
		GL11.glBlendFunc(770, 771);
		GL11.glDisable(2929);
		GL11.glEnable(2848);
		GL11.glShadeModel(7425);

		for(int pass = 0; pass < 2; pass++) {

			float passWidth = pass == 0 ? width * 2.6F : width;
			float passAlpha = pass == 0 ? alpha * 0.18F : alpha;

			GL11.glLineWidth(passWidth);
			GL11.glBegin(GL11.GL_LINE_STRIP);

			for(int i = 0; i < path.size(); i++) {

				Vec3 point = path.get(i);
				float fade = (float) i / (path.size() - 1);

				double px = point.xCoord;
				double py = point.yCoord;
				double pz = point.zCoord;

				if(i == path.size() - 1) {
					px = mc.thePlayer.lastTickPosX + (mc.thePlayer.posX - mc.thePlayer.lastTickPosX) * partialTicks;
					py = mc.thePlayer.lastTickPosY + (mc.thePlayer.posY - mc.thePlayer.lastTickPosY) * partialTicks;
					pz = mc.thePlayer.lastTickPosZ + (mc.thePlayer.posZ - mc.thePlayer.lastTickPosZ) * partialTicks;
				}

				GL11.glColor4f(red, green, blue, passAlpha * fade);
				GL11.glVertex3d(px - viewerX, py - viewerY + 0.15D, pz - viewerZ);
			}

			GL11.glEnd();
		}

		GL11.glShadeModel(7424);
		GL11.glDisable(2848);
		GL11.glEnable(2929);
		GL11.glDisable(3042);
		GL11.glEnable(3553);
		GL11.glPopMatrix();
		GlStateManager.resetColor();
	}
}
