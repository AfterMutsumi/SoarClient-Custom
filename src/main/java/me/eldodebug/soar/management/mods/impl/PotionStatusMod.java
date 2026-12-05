package me.eldodebug.soar.management.mods.impl;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import me.eldodebug.soar.Soar;
import me.eldodebug.soar.management.event.EventTarget;
import me.eldodebug.soar.management.event.impl.EventRender2D;
import me.eldodebug.soar.management.event.impl.EventUpdate;
import me.eldodebug.soar.management.language.TranslateText;
import me.eldodebug.soar.management.mods.HUDMod;
import me.eldodebug.soar.management.mods.settings.impl.BooleanSetting;
import me.eldodebug.soar.management.nanovg.NanoVGManager;
import me.eldodebug.soar.management.nanovg.font.Fonts;
import me.eldodebug.soar.utils.GlUtils;
import me.eldodebug.soar.utils.render.RenderUtils;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ResourceLocation;

public class PotionStatusMod extends HUDMod {

	// 进场 0.42 秒、退场 0.28 秒：快了才不拖沓，退场比进场短是视觉习惯。
	private static final float FADE_IN_TIME = 0.42F;
	private static final float FADE_OUT_TIME = 0.28F;

	// 进场时从左边滑进来的距离（HUD 原始单位，会被 scale 放大）。
	private static final float ENTRY_SLIDE = 13F;

	// 进场时额外放大到 1.08 倍。原来 1.24 倍太夸张，会跟相邻那行撞在一起。
	private static final float ENTRY_EXTRA_SCALE = 0.08F;

	private int maxString;

	private BooleanSetting compactSetting = new BooleanSetting(TranslateText.COMPACT, this, false);

	private Collection<PotionEffect> potions;

	private final Map<String, PotionAnim> anims = new LinkedHashMap<String, PotionAnim>();
	private long lastFrameTime;

	// 当前动画状态下整个面板应该有多高（不取整，跟着动画连续变）。
	private float panelHeight;

	public PotionStatusMod() {
		super(TranslateText.POTION_STATUS, TranslateText.POTION_STATUS_DESCRIPTION);
	}

	@EventTarget
	public void onUpdate(EventUpdate event) {

		if(this.isEditing() || mc.thePlayer == null) {
			potions = Arrays.asList(new PotionEffect(1, 0), new PotionEffect(10, 0));
		}else {
			potions = mc.thePlayer.getActivePotionEffects();
		}
	}

	@EventTarget
	public void onRender2D(EventRender2D event) {

		List<Row> rows = updateAnimations();

		float panelAlpha = 0F;

		for(Row row : rows) {
			if(row.alpha > panelAlpha) {
				panelAlpha = row.alpha;
			}
		}

		NanoVGManager nvg = Soar.getInstance().getNanoVGManager();

		final List<Row> drawRows = rows;
		final float drawPanelAlpha = panelAlpha;

		nvg.setupAndDraw(() -> drawNanoVG(nvg, drawRows, drawPanelAlpha));

		drawIcons(rows);
	}

	private List<Row> updateAnimations() {

		long now = System.currentTimeMillis();
		float delta = lastFrameTime == 0L ? 0.016F : (now - lastFrameTime) / 1000F;

		lastFrameTime = now;

		if(delta < 0F) {
			delta = 0F;
		}

		if(delta > 0.1F) {
			delta = 0.1F;
		}

		for(PotionAnim anim : anims.values()) {
			anim.targetActive = false;
		}

		if(potions != null) {

			for(PotionEffect effect : potions) {

				if(effect == null) {
					continue;
				}

				String key = effect.getPotionID() + ":" + effect.getAmplifier();
				PotionAnim anim = anims.get(key);

				if(anim == null) {
					anim = new PotionAnim();
					anims.put(key, anim);
				}

				anim.effect = effect;
				anim.targetActive = true;
			}
		}

		int ySize = compactSetting.isToggled() ? 16 : 23;
		List<Row> rows = new ArrayList<Row>();
		Iterator<Map.Entry<String, PotionAnim>> iterator = anims.entrySet().iterator();
		float cursor = 0F;

		while(iterator.hasNext()) {

			PotionAnim anim = iterator.next().getValue();

			if(anim.targetActive) {
				anim.time += delta / FADE_IN_TIME;
			}else {
				anim.time -= delta / FADE_OUT_TIME;
			}

			if(anim.time > 1F) {
				anim.time = 1F;
			}

			if(anim.time < 0F) {
				anim.time = 0F;
			}

			if(!anim.targetActive && anim.time <= 0F) {
				iterator.remove();
				continue;
			}

			Row row = new Row(anim.effect, easeOut(anim.time));

			// 行高也按进度走：一行刚出现时只占半个位置，后面的行跟着往上顶，
			// 面板高度因此是连续变化的，背景板才会跟着一起长出来、缩回去。
			row.offsetY = 16F + cursor;

			rows.add(row);

			cursor += ySize * anim.time;
		}

		panelHeight = cursor + 2F;

		return rows;
	}

	// 先快后慢：开头变化猛，尾巴慢慢收，眼睛才跟得上。
	private static float easeOut(float t) {

		float inverse = 1F - t;

		return 1F - inverse * inverse * inverse;
	}

	private void drawNanoVG(NanoVGManager nvg, List<Row> rows, float panelAlpha) {

		int ySize = compactSetting.isToggled() ? 16 : 23;
		float scale = this.getScale();
		float baseX = this.getX();
		float baseY = this.getY();

		float widest = 0F;

		for(Row row : rows) {

			String name = getPotionName(row.effect);
			String time = Potion.getDurationString(row.effect);
			float width;

			if(compactSetting.isToggled()) {
				width = nvg.getTextWidth(name + " | " + time, 9F, Fonts.REGULAR);
			}else {
				width = Math.max(nvg.getTextWidth(name, 9F, Fonts.REGULAR), nvg.getTextWidth(time, 9F, Fonts.REGULAR));
			}

			if(width > widest) {
				widest = width;
			}
		}

		maxString = (int) widest;

		if(compactSetting.isToggled()) {
			maxString -= 4;
		}

		if(maxString < 0) {
			maxString = 0;
		}

		if(rows.isEmpty()) {
			// 没有效果就不该占两行的高度：按一行算，面板缩到最小，视觉上直接消失。
			this.setWidth(maxString + 29);
			this.setHeight(ySize + 4);
			return;
		}

		float panelWidth = maxString + 29;

		// 高度跟着实际行数走：只有一个效果时就只有一行的底，不能留出第二行的空位。
		float drawHeight = Math.max(panelHeight, ySize + 4F);

		this.save();
		nvg.setAlpha(panelAlpha);
		this.drawBackground(panelWidth, drawHeight);
		nvg.setAlpha(1F);
		this.restore();

		float scaledWidth = panelWidth * scale;
		float centerX = baseX + (scaledWidth * 0.5F);

		for(Row row : rows) {

			String name = getPotionName(row.effect);
			String time = Potion.getDurationString(row.effect);

			float centerY = baseY + ((row.offsetY - 6F) * scale);
			float slide = row.slide;

			this.save();
			nvg.scale(centerX, centerY, row.scale);

			if(compactSetting.isToggled()) {
				drawRowText(nvg, name + " | " + time, baseX + ((20F - slide) * scale), baseY + ((row.offsetY - 10.5F) * scale), 9F * scale, row.alpha);
			}else {
				drawRowText(nvg, name, baseX + ((25F - slide) * scale), baseY + ((row.offsetY - 12F) * scale), 9F * scale, row.alpha);
				drawRowText(nvg, time, baseX + ((25F - slide) * scale), baseY + ((row.offsetY - 1F) * scale), 8F * scale, row.alpha);
			}

			nvg.setAlpha(1F);
			this.restore();
		}

		this.setWidth(maxString + 29);
		this.setHeight((int) drawHeight);
	}

	private void drawRowText(NanoVGManager nvg, String text, float x, float y, float size, float alpha) {

		nvg.setAlpha(alpha);
		nvg.drawText(text, x, y, this.getFontColor(), size, Fonts.REGULAR);
	}

	private void drawIcons(List<Row> rows) {

		if(rows.isEmpty()) {
			return;
		}

		float scale = this.getScale();

		GlStateManager.enableBlend();
		mc.getTextureManager().bindTexture(new ResourceLocation("textures/gui/container/inventory.png"));

		for(Row row : rows) {

			Potion potion = Potion.potionTypes[row.effect.getPotionID()];

			if(potion != null && row.alpha > 0.02F) {

				int index = potion.getStatusIconIndex();
				float iconAlpha = Math.min(1F, row.alpha * 1.6F);

				GlStateManager.color(1.0F, 1.0F, 1.0F, iconAlpha);

				GlUtils.startScale(this.getX(), this.getY(), scale);

				if(compactSetting.isToggled()) {

					float iconX = (this.getX() + 21) - 20;
					float iconY = (this.getY() + row.offsetY) - 11;

					GlUtils.startScale(iconX, iconY, 18, 18, 0.72F * row.scale);
					RenderUtils.drawTexturedModalRect((int) iconX, (int) iconY, 0 + index % 8 * 18, 198 + index / 8 * 18, 18, 18);
					GlUtils.stopScale();
				}else {

					float iconX = (this.getX() + 21) - 17;
					float iconY = (this.getY() + row.offsetY) - 12;

					GlUtils.startScale(iconX, iconY, 18, 18, row.scale);
					RenderUtils.drawTexturedModalRect((int) iconX, (int) iconY, 0 + index % 8 * 18, 198 + index / 8 * 18, 18, 18);
					GlUtils.stopScale();
				}

				GlUtils.stopScale();
			}
		}

		GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
	}

	private String getPotionName(PotionEffect effect) {

		Potion potion = Potion.potionTypes[effect.getPotionID()];
		String name = I18n.format(potion.getName(), new Object[0]);

		if(effect.getAmplifier() == 1) {
			name = name + " " + I18n.format("enchantment.level.2", new Object[0]);
		}else if(effect.getAmplifier() == 2) {
			name = name + " " + I18n.format("enchantment.level.3", new Object[0]);
		}else if(effect.getAmplifier() == 3) {
			name = name + " " + I18n.format("enchantment.level.4", new Object[0]);
		}

		return name;
	}

	private static class PotionAnim {

		private PotionEffect effect;
		private float time;
		private boolean targetActive;
	}

	private static class Row {

		private final PotionEffect effect;
		private final float alpha;
		private final float scale;
		private final float slide;

		// 这一行在面板里的纵向位置，由 updateAnimations 边算边填。
		private float offsetY;

		private Row(PotionEffect effect, float progress) {

			this.effect = effect;
			this.alpha = progress;
			this.scale = 1F + (ENTRY_EXTRA_SCALE * (1F - progress));

			float inverse = 1F - progress;
			this.slide = ENTRY_SLIDE * inverse * inverse;
		}
	}
}
