package me.eldodebug.soar.management.mods;

import java.awt.Color;
import java.io.File;

import me.eldodebug.soar.Soar;
import me.eldodebug.soar.gui.GuiEditHUD;
import me.eldodebug.soar.management.color.AccentColor;
import me.eldodebug.soar.management.color.ColorManager;
import me.eldodebug.soar.management.language.TranslateText;
import me.eldodebug.soar.management.mods.impl.GlobalSettingsMod;
import me.eldodebug.soar.management.mods.settings.impl.ComboSetting;
import me.eldodebug.soar.management.mods.settings.impl.combo.Option;
import me.eldodebug.soar.management.nanovg.NanoVGManager;
import me.eldodebug.soar.management.nanovg.font.Font;
import me.eldodebug.soar.utils.ColorUtils;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.ResourceLocation;

public class HUDMod extends Mod {

	private int x, y, draggingX, draggingY, width, height;
	private float scale;
	private boolean dragging, draggable;

	/**
	 * 位置是否已经有「真实来源」（用户拖过，或者从 profile 里读回来了）。
	 *
	 * <p>构造时 {@code x/y = 100} 是直接赋字段、不走 setter，所以初始为 false。
	 * {@link #setX(int)} / {@link #setY(int)} 一被调用就置 true —— 这两条路正好覆盖
	 * 「GuiEditHUD 拖动」与「ProfileManager.load 读回坐标」两种合法来源。</p>
	 *
	 * <p>存在的意义：{@code DangoIslandMod} / {@code DangoSongCardMod} 原本各自用一个
	 * 私有的 {@code placed} 布尔，在第一次 draw 时把坐标强行改成「顶部居中 / 右下角」。
	 * 那个布尔只看「画过没有」，不看「profile 里有没有坐标」，于是每次重进游戏都会
	 * 把已经保存的位置覆盖成默认值 —— 用户拖完退出重进就回到原位。改成问这里之后，
	 * 只有真的没有来源的第一次才落默认位置。</p>
	 */
	private boolean positionSettled;

	/**
	 * 尺寸变化时要重新夹紧的锚点。
	 *
	 * <p>计分板这类 HUD 的宽高是每帧根据内容现算的（换服务器后条目多少/字串长短都不一样），
	 * 而 x/y 只在拖动那一瞬间被按「当时的宽度」夹过一次。于是用户把小计分板拖到右边缘后，
	 * 去了另一个条目更长的服务器，宽度变大而 x 没动，右边缘就被推出屏幕。
	 * 这里记下「拖完时距离哪个边近」，尺寸变了就按锚点重算坐标。</p>
	 */
	/**
	 * 距离屏幕边超过这个值就不算「贴边」，尺寸变了也不重算。
	 *
	 * <p>原来是 6，在 GUI scale 2 下等于 12 个物理像素 —— 用户眼里「还差一点没贴上」，
	 * 代码却已经认定贴边了，于是拖回来也会被重新算回右边。改成 2 之后只有真正压到
	 * 边缘那一两像素才算锚定。</p>
	 */
	private static final int ANCHOR_SNAP = 2;

	private boolean anchorRight, anchorBottom;

	/** 锚定时距离对应边的像素距离（右/下）。 */
	private int anchorGapX, anchorGapY;

	/**
	 * 上一帧量到的右边距/下边距，用来区分「真的贴边」和「这一帧恰好路过」。
	 */
	private int lastRightGap = Integer.MIN_VALUE;
	private int lastBottomGap = Integer.MIN_VALUE;
	
	public HUDMod(TranslateText nameTranslate, TranslateText descriptionText) {
		super(nameTranslate, descriptionText, ModCategory.HUD);
		
		this.x = 100;
		this.y = 100;
		this.width = 100;
		this.height = 100;
		this.scale = 1.0F;
		this.draggable = true;
	}
	
	public void save() {
		
		Soar instance = Soar.getInstance();
		NanoVGManager nvg = instance.getNanoVGManager();
		
		nvg.save();
	}
	
	public void restore() {
		
		Soar instance = Soar.getInstance();
		NanoVGManager nvg = instance.getNanoVGManager();
		
		nvg.restore();
	}
	
	public void scissor(float addX, float addY, float width, float height) {
		
		Soar instance = Soar.getInstance();
		NanoVGManager nvg = instance.getNanoVGManager();
		
		nvg.scissor(x + (addX * scale), y + (addY * scale), width * scale, height * scale);
	}
	
	public void drawPlayerHead(ResourceLocation location, float addX, float addY, float width, float height, float radius) {
		
		Soar instance = Soar.getInstance();
		NanoVGManager nvg = instance.getNanoVGManager();
		
		nvg.drawPlayerHead(location, x + (addX * scale), y + (addY * scale), width * scale, height * scale, radius * scale);
	}
	
	public void drawRoundedImage(int texture, float addX, float addY, float width, float height, float radius) {
		
		Soar instance = Soar.getInstance();
		NanoVGManager nvg = instance.getNanoVGManager();
		
		nvg.drawRoundedImage(texture, x + (addX * scale), y + (addY * scale), width * scale, height * scale, radius * scale);
	}
	
	public void drawRoundedImage(File file, float addX, float addY, float width, float height, float radius, float alpha) {
		
		Soar instance = Soar.getInstance();
		NanoVGManager nvg = instance.getNanoVGManager();
		
		nvg.drawRoundedImage(file, x + (addX * scale), y + (addY * scale), width * scale, height * scale, radius * scale, alpha);
	}
	
	public void drawRoundedImage(File file, float addX, float addY, float width, float height, float radius) {
		drawRoundedImage(file, addX, addY, width, height, radius, 1.0F);
	}
	
	public void drawRoundedImage(ResourceLocation location, float addX, float addY, float width, float height, float radius) {
		
		Soar instance = Soar.getInstance();
		NanoVGManager nvg = instance.getNanoVGManager();
		
		nvg.drawRoundedImage(location, x + (addX * scale), y + (addY * scale), width * scale, height * scale, radius * scale);
	}
	
	public void drawRoundedTexture(ResourceLocation location, float addX, float addY, float width, float height, float radius) {
		drawRoundedTexture(location, addX, addY, width, height, radius, 1.0F);
	}
	
	public void drawRoundedTexture(ResourceLocation location, float addX, float addY, float width, float height, float radius, float alpha) {
		
		Soar instance = Soar.getInstance();
		NanoVGManager nvg = instance.getNanoVGManager();
		
		nvg.drawRoundedTexture(location, x + (addX * scale), y + (addY * scale), width * scale, height * scale, radius * scale, alpha);
	}
	
	public void drawArc(float addX, float addY, float radius, float startAngle, float endAngle, float strokeWidth, Color color) {
		
		Soar instance = Soar.getInstance();
		NanoVGManager nvg = instance.getNanoVGManager();
		
		nvg.drawArc(x + (addX * scale), y + (addY * scale), radius * scale, startAngle, endAngle, strokeWidth * scale, color);
	}
	
	public void drawArc(float addX, float addY, float radius, float startAngle, float endAngle, float strokeWidth) {
		drawArc(addX, addY, radius, startAngle, endAngle, strokeWidth, this.getFontColor());
	}
	
	public void drawShadow(float addX, float addY, float width, float height, float radius) {
		
		Soar instance = Soar.getInstance();
		NanoVGManager nvg = instance.getNanoVGManager();
		
		nvg.drawShadow(x + (addX * scale), y + (addY * scale), width * scale, height * scale, radius * scale);
	}
	
	public void drawRect(float addX, float addY, float width, float height, Color color) {
		
		Soar instance = Soar.getInstance();
		NanoVGManager nvg = instance.getNanoVGManager();
		
		nvg.drawRect(x + (addX * scale), y + (addY * scale), width * scale, height * scale, color);
	}
	
	public void drawRect(float addX, float addY, float width, float height) {
		drawRect(addX, addY, width, height, this.getFontColor());
	}
	
	public void drawRoundedRect(float addX, float addY, float width, float height, float radius, Color color) {
		
		Soar instance = Soar.getInstance();
		NanoVGManager nvg = instance.getNanoVGManager();
		
		if(width < 0) {
			return;
		}
		
		if(height < 0) {
			return;
		}
		
		nvg.drawRoundedRect(x + (addX * scale), y + (addY * scale), width * scale, height * scale, radius * scale, color);
	}
	
	public void drawRoundedRect(float addX, float addY, float width, float height, float radius) {
		drawRoundedRect(addX, addY, width, height, radius, this.getFontColor());
	}
	
	public void drawBackground(float addX, float addY, float width, float height, float radius) {
		
		Soar instance = Soar.getInstance();
		NanoVGManager nvg = instance.getNanoVGManager();
		ColorManager colorManager = instance.getColorManager();
		AccentColor currentColor = colorManager.getCurrentColor();
		ComboSetting setting = GlobalSettingsMod.getInstance().getModThemeSetting();
		Option theme = setting.getOption();
		
		boolean isNormal = theme.getTranslate().equals(TranslateText.NORMAL);
		boolean isVanilla = theme.getTranslate().equals(TranslateText.VANILLA);
		boolean isGlow = theme.getTranslate().equals(TranslateText.GLOW);
		boolean isVanillaGlow = theme.getTranslate().equals(TranslateText.VANILLA_GLOW);
		boolean isOutline = theme.getTranslate().equals(TranslateText.OUTLINE);
		boolean isOutlineGlow = theme.getTranslate().equals(TranslateText.OUTLINE_GLOW);
		boolean isShadow = theme.getTranslate().equals(TranslateText.SHADOW);
		boolean isDark = theme.getTranslate().equals(TranslateText.DARK);
		boolean isLight = theme.getTranslate().equals(TranslateText.LIGHT);
		
		float lastWidth = width * scale;
		float lastHeight = height * scale;
		float x = this.x + (addX * scale);
		float y = this.y + (addY * scale);
		
		if(isNormal || isVanilla || isShadow || isDark || isLight) {
			nvg.drawShadow(x, y, lastWidth, lastHeight, radius);
		}else if(isGlow || isVanillaGlow) {
			nvg.drawGradientShadow(x, y, lastWidth, lastHeight, radius, currentColor.getColor1(), currentColor.getColor2());
		}else if(isOutline || isOutlineGlow) {
			if(isOutline) {
				nvg.drawShadow(x - 2, y - 2, lastWidth + 4, lastHeight + 4, radius + 2);
			}else if(isOutlineGlow) {
				nvg.drawGradientShadow(x - 2, y - 2, lastWidth + 4, lastHeight + 4, radius + 2, currentColor.getColor1(), currentColor.getColor2());
			}
		}

		if(isOutline || isOutlineGlow) {
			nvg.drawGradientOutlineRoundedRect(x - 1, y - 1, lastWidth + 2, lastHeight + 2, radius + 1, 1.5F, currentColor.getColor1(), currentColor.getColor2());
		}
		
		if(isVanilla || isVanillaGlow || isOutline || isOutlineGlow) {
			nvg.drawRoundedRect(x, y, lastWidth, lastHeight, radius, new Color(0, 0, 0, 100));
		}else if(isNormal || isGlow) {
			nvg.drawGradientRoundedRect(x, y, lastWidth, lastHeight, radius, ColorUtils.applyAlpha(currentColor.getColor1(), 220), ColorUtils.applyAlpha(currentColor.getColor2(), 220));
		} else if(isLight) {
			nvg.drawRoundedRect(x, y, lastWidth, lastHeight, radius, new Color(240, 240, 240, 220));
		} else if(isDark) {
			nvg.drawRoundedRect(x, y, lastWidth, lastHeight, radius, new Color(20, 20, 20, 220));
		}
	}
	
	public void drawBackground(float width, float height) {
		drawBackground(0, 0, width, height, 6 * scale);
	}
	
	public void drawBackground(float addX, float addY, float width, float height) {
		drawBackground(addX, addY, width, height, 6 * scale);
	}
	
	public void drawBackground(float width, float height, float radius) {
		drawBackground(0, 0, width, height, radius);
	}
	
	public void drawText(String text, float addX, float addY, float size, Font font, Color color) {
		
		NanoVGManager nvg = Soar.getInstance().getNanoVGManager();
		float lastSize = size * scale;
		
		nvg.drawText(text, x + (addX * scale), y + (addY * scale), color, lastSize, font);
	}
	
	public void scale(float addX, float addY, float width, float height, float nvgScale) {
		
		NanoVGManager nvg = Soar.getInstance().getNanoVGManager();
		
		nvg.scale(x + (addX * scale), y + (addY * scale), width * scale, height * scale, nvgScale);
	}
	
	public void drawText(String text, float addX, float addY, float size, Font font) {
		drawText(text, addX, addY, size, font, getFontColor());
	}
	
	public void drawCenteredText(String text, float addX, float addY, float size, Font font, Color color) {
		
		NanoVGManager nvg = Soar.getInstance().getNanoVGManager();
		float lastSize = size * scale;
		
		nvg.drawCenteredText(text, x + (addX * scale), y + (addY * scale), color, lastSize, font);
	}
	
	public void drawCenteredText(String text, float addX, float addY, float size, Font font) {
		drawCenteredText(text, addX, addY, size, font, getFontColor());
	}
	
	public float getTextWidth(String text, float size, Font font) {
		
		NanoVGManager nvg = Soar.getInstance().getNanoVGManager();
		
		return nvg.getTextWidth(text, size, font);
	}
	
	public Color getFontColor(int alpha) {
		
		ComboSetting setting = GlobalSettingsMod.getInstance().getModThemeSetting();
		Option theme = setting.getOption();
		
		boolean isDark = theme.getTranslate().equals(TranslateText.DARK);
		boolean isLight = theme.getTranslate().equals(TranslateText.LIGHT);
		
		if(isDark || isLight) {
			return Soar.getInstance().getColorManager().getCurrentColor().getInterpolateColor(alpha);
		}
		
		return new Color(255, 255, 255, alpha);
	}
	
	public Color getFontColor() {
		return getFontColor(255);
	}
	
	public boolean isEditing() {
		return mc.currentScreen instanceof GuiEditHUD;
	}
	
	public int getX() {
		return x;
	}
	
	public void setX(int x) {
		this.x = x;
		this.positionSettled = true;
	}

	/**
	 * 位置是否已经有来源（拖过 / 从 profile 读回）。
	 *
	 * <p>给 {@code DangoIslandMod} / {@code DangoSongCardMod} 这类「首次出现要贴默认角」
	 * 的 HUD 用：它们不能在第一次 draw 时无条件覆盖坐标，否则会把 profile 里读回来的
	 * 位置冲掉。</p>
	 */
	public boolean hasPosition() {
		return positionSettled;
	}

	public int getY() {
		return y;
	}

	public void setY(int y) {
		this.y = y;
		this.positionSettled = true;
	}

	public int getDraggingX() {
		return draggingX;
	}

	public void setDraggingX(int draggingX) {
		this.draggingX = draggingX;
	}

	public int getDraggingY() {
		return draggingY;
	}

	public void setDraggingY(int draggingY) {
		this.draggingY = draggingY;
	}

	public int getWidth() {
		return (int) (width * scale);
	}

	public void setWidth(int width) {
		this.width = width;
		this.reanchor();
	}

	/**
	 * 未乘 scale 的原始宽度/高度。
	 *
	 * <p>写 profile 必须用这两个：{@link #getWidth()} 返回的是已经乘过 scale 的值，
	 * 读回来再走 {@link #setWidth(int)} 与 {@link #setScale(float)} 会被 scale 再乘一次，
	 * 于是每重启一次宽高就按 scale² 膨胀。</p>
	 */
	public int getRawWidth() {
		return this.width;
	}

	public int getHeight() {
		return (int) (height * scale);
	}

	public void setHeight(int height) {
		this.height = height;
		this.reanchor();
	}

	/** 未乘 scale 的原始高度，写 profile 用，理由同 {@link #getRawWidth()}。 */
	public int getRawHeight() {
		return this.height;
	}

	/**
	 * 记下当前位置是「贴哪个边」，以及距离那个边多远。
	 *
	 * <p>调用时机：用户松开鼠标结束拖动时（见 GuiEditHUD.mouseReleased）。
	 * 只有真的贴着边（距离 ≤ {@link #ANCHOR_SNAP} 像素）才算锚定，
	 * 否则就是一个自由坐标，尺寸变了也不该动它。</p>
	 */
	public void captureAnchor() {

		if(mc == null) {
			return;
		}

		ScaledResolution sr = new ScaledResolution(mc);

		int rightGap = sr.getScaledWidth() - (getX() + getWidth());
		int bottomGap = sr.getScaledHeight() - (getY() + getHeight());

		anchorRight = rightGap >= 0 && rightGap <= ANCHOR_SNAP;
		anchorBottom = bottomGap >= 0 && bottomGap <= ANCHOR_SNAP;

		anchorGapX = anchorRight ? rightGap : 0;
		anchorGapY = anchorBottom ? bottomGap : 0;
	}

	/**
	 * 尺寸变了，按锚点重算坐标。
	 *
	 * <p>计分板换服务器后条目数不同，{@code getWidth()/getHeight()} 每帧都会变。
	 * 如果用户当初把它拖到了右下角，宽高一变右边缘就会被推出屏幕。
	 * 这里把「距右边多少像素」作为不变量，重算 x，贴底同理。</p>
	 *
	 * <p>没锚定的一边只做保底夹紧（不让它跑出屏幕），
	 * 不会把用户自己放的位置拉到边上。</p>
	 */
	private void reanchor() {

		// 拖动期间绝不重算坐标。
		//
		// 这是「无论拖多远都会弹回最右边」的真根因：GuiEditHUD 的绘制顺序是
		//   1. 按鼠标位置 setX/setY（拖动的位移生效）
		//   2. 调 EventRender2D，各 HUD 模组在自己的 draw 里每帧调 setWidth/setHeight
		//   3. setWidth -> reanchor，只要 anchorRight 还是 true，就把 x 又算回
		//      "屏幕宽 - 宽度 - 0"，也就是最右边
		// 于是每一帧都「拖过去 -> 被拉回」，看起来就是拖不动。
		// 拖动中直接返回，松手后由 captureAnchor() 重新判定锚点。
		if(dragging || mc == null) {
			return;
		}

		ScaledResolution sr = new ScaledResolution(mc);

		int rightGap = sr.getScaledWidth() - (getX() + getWidth());
		int bottomGap = sr.getScaledHeight() - (getY() + getHeight());

		// 锚点只在结束拖动的那一刻记（GuiEditHUD.mouseReleased -> captureAnchor），
		// 且不进 profile，所以每次重进游戏它都是 false。原来这里直接 return，
		// 于是「以前贴过右边、换了条目更多的服务器、宽度一涨顶出屏幕」只能一直溢出。
		//
		// 现在按帧自愈：
		//   1. 溢出（边距为负）先夹回屏幕内，不认领锚点；
		//   2. 夹回之后边距变成 0，下一帧就落进「贴边」区间，连续两帧都贴边才认领。
		//
		// 要求连续两帧，是因为有的 HUD 会把坐标临时挪去别处再挪回来（TargetInfoMod 为了
		// 烘一张离屏纹理，会临时 setX(PAD_LEFT)/setWidth(panelWidth)，finally 里再还原），
		// 单帧判断会把那一瞬误认成贴边，还原后就被拉去贴边了。
		int prevRightGap = lastRightGap;
		int prevBottomGap = lastBottomGap;

		lastRightGap = rightGap;
		lastBottomGap = bottomGap;

		if(!anchorRight && rightGap >= 0 && rightGap <= ANCHOR_SNAP
			&& prevRightGap != Integer.MIN_VALUE && prevRightGap >= 0 && prevRightGap <= ANCHOR_SNAP) {
			anchorRight = true;
			anchorGapX = rightGap;
		}

		if(!anchorBottom && bottomGap >= 0 && bottomGap <= ANCHOR_SNAP
			&& prevBottomGap != Integer.MIN_VALUE && prevBottomGap >= 0 && prevBottomGap <= ANCHOR_SNAP) {
			anchorBottom = true;
			anchorGapY = bottomGap;
		}

		applyAnchor(sr);
	}

	/**
	 * 按当前缩放分辨率把锚定的边贴回去，没锚定的一边只做保底夹紧。
	 *
	 * <p>抽出来是因为有两个入口要走同一套算术：{@link #reanchor()}（尺寸/缩放变了）
	 * 与 {@link #onScreenResized()}（窗口尺寸变了）。</p>
	 */
	private void applyAnchor(ScaledResolution sr) {

		if(anchorRight) {
			this.x = sr.getScaledWidth() - getWidth() - anchorGapX;
		}

		if(anchorBottom) {
			this.y = sr.getScaledHeight() - getHeight() - anchorGapY;
		}

		// 没锚定的一边也要保底：宽度一涨就把右边缘顶出去了，至少得留在屏幕里。
		// 这一步不写锚点，用户把 HUD 放在屏幕中间时不会被拉到边上。
		this.x = Math.max(0, Math.min(this.x, Math.max(0, sr.getScaledWidth() - getWidth())));
		this.y = Math.max(0, Math.min(this.y, Math.max(0, sr.getScaledHeight() - getHeight())));
	}

	/**
	 * 窗口尺寸变了：按锚点把坐标重算一遍。
	 *
	 * <p>以前只有 {@link #setWidth(int)} / {@link #setHeight(int)} / {@link #setScale(float)}
	 * 会重算，而这些都在 HUD 自己的 draw 里调用 —— HUD 没在绘制（未启用、暂停菜单里、
	 * 当前没有计分板）时，窗口不管怎么缩放都不会修正坐标，重新放大后它还停在旧尺寸的边上。
	 * 现在由 {@code SoarHandler.onUpdateFramebufferSize} 在 resize 那一刻统一调这里。</p>
	 */
	public void onScreenResized() {

		if(dragging || mc == null) {
			return;
		}

		applyAnchor(new ScaledResolution(mc));
	}

	public boolean isAnchorRight() {
		return anchorRight;
	}

	public boolean isAnchorBottom() {
		return anchorBottom;
	}

	public int getAnchorGapX() {
		return anchorGapX;
	}

	public int getAnchorGapY() {
		return anchorGapY;
	}

	/**
	 * 从 profile 恢复锚点，并立刻按当前分辨率重算坐标。
	 *
	 * <p>锚点原来只活在内存里（{@code captureAnchor()} 记、{@code clearAnchor()} 清），
	 * 从不写进 profile，所以每次重进游戏都是「没锚定」。窗口一小一大之后，
	 * 没锚定的 HUD 只会被夹紧、不会被贴回右边 —— 这正是「缩小再放大后停在旧边缘」的成因。</p>
	 */
	public void restoreAnchor(boolean right, boolean bottom, int gapX, int gapY) {

		this.anchorRight = right;
		this.anchorBottom = bottom;
		this.anchorGapX = right ? Math.max(0, gapX) : 0;
		this.anchorGapY = bottom ? Math.max(0, gapY) : 0;

		this.lastRightGap = Integer.MIN_VALUE;
		this.lastBottomGap = Integer.MIN_VALUE;

		if(mc != null) {
			applyAnchor(new ScaledResolution(mc));
		}
	}

	public boolean isDragging() {
		return dragging;
	}

	public void setDragging(boolean dragging) {
		this.dragging = dragging;

		// 一按下就丢掉旧锚点：拖动过程中 setWidth 被调用时 reanchor 已经会因为
		// dragging 而直接返回，但这里再清一次，保证松手时 captureAnchor() 是从
		// 「用户真正放下的位置」重新判定，而不是继承上一次贴边的结论。
		if(dragging) {
			clearAnchor();
		}
	}

	/** 清掉锚点判定。拖动开始、以及用户把 HUD 拖到屏幕中间时都会走到这里。 */
	public void clearAnchor() {
		anchorRight = false;
		anchorBottom = false;
		anchorGapX = 0;
		anchorGapY = 0;
		lastRightGap = Integer.MIN_VALUE;
		lastBottomGap = Integer.MIN_VALUE;
	}

	public float getScale() {
		return scale;
	}

	public void setScale(float scale) {
		
		if(scale > 5.0) {
			scale = 5.0F;
		}
		
		if(scale < 0.2) {
			scale = 0.2F;
		}
		
		this.scale = scale;
		
		// 缩放改的是 getWidth()/getHeight() 的换算比，贴边的 HUD 必须跟着重算，
		// 否则放大后右边缘会被推出屏幕（原来这条路直接 return，一次都不重算）。
		this.reanchor();
	}

	public boolean isDraggable() {
		return draggable;
	}

	public void setDraggable(boolean draggable) {
		this.draggable = draggable;
	}
}
