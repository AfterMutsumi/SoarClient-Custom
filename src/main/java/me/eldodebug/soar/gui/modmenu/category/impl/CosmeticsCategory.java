package me.eldodebug.soar.gui.modmenu.category.impl;
import java.awt.Color;
import me.eldodebug.soar.Soar;
import me.eldodebug.soar.SoarAPI;
import me.eldodebug.soar.gui.modmenu.CategoryIslandRenderer;
import me.eldodebug.soar.gui.modmenu.GuiModMenu;
import me.eldodebug.soar.gui.modmenu.ModMenuTheme;
import me.eldodebug.soar.gui.modmenu.category.Category;
import me.eldodebug.soar.management.cape.CapeCategory;
import me.eldodebug.soar.management.cape.CapeManager;
import me.eldodebug.soar.management.cape.impl.Cape;
import me.eldodebug.soar.management.cape.impl.CustomCape;
import me.eldodebug.soar.management.cape.impl.NormalCape;
import me.eldodebug.soar.management.color.AccentColor;
import me.eldodebug.soar.management.language.TranslateText;
import me.eldodebug.soar.management.nanovg.NanoVGManager;
import me.eldodebug.soar.management.nanovg.font.Fonts;
import me.eldodebug.soar.management.nanovg.font.Icon;
import me.eldodebug.soar.management.notification.NotificationType;
import me.eldodebug.soar.utils.ColorUtils;
import me.eldodebug.soar.utils.SearchUtils;
import me.eldodebug.soar.utils.mouse.MouseUtils;
public class CosmeticsCategory extends Category {
	// 分类标签外面那座悬浮小岛，逻辑在 CategoryIslandRenderer 里，四个页面共用
	private final CategoryIslandRenderer chipIsland = new CategoryIslandRenderer();
	private static final float MARGIN = 24F;
	private static final float CARD_GAP = 14F;
	private static final float CHIP_HEIGHT = 26F;
	private static final float CARD_TARGET_WIDTH = 160F;
	private CapeCategory currentCategory;
	public CosmeticsCategory(GuiModMenu parent) {
		super(parent, TranslateText.COSMETICS, Icon.SHOPPING, true);
	}
	@Override
	public void onShown() {
		// 从左侧栏切回这个分类时重播一次圆环入场动画
		chipIsland.reset();
	}
	@Override
	public void initGui() {
		currentCategory = CapeCategory.ALL;
	}
	@Override
	public void initCategory() {
		// 滚动位置由 GuiModMenu 按分类记忆并恢复
	}
	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		Soar instance = Soar.getInstance();
		NanoVGManager nvg = instance.getNanoVGManager();
		AccentColor accent = instance.getColorManager().getCurrentColor();
		CapeManager capeManager = instance.getCapeManager();
		float chipStartX = getX() + MARGIN;
		float chipX = chipStartX;
		float chipY = getY() + 10F;
		// 小岛宽度完全由标签本身决定：先量一遍总宽。绘制放到列表之后，
		// 小岛才会浮在卡片上层，而不是被卡片顶边拼成一条横栏。
		float chipRowWidth = 0F;
		for(CapeCategory category : CapeCategory.values()) {
			chipRowWidth += nvg.getTextWidth(category.getName(), 10.5F, Fonts.MEDIUM) + 26F + 8F;
		}
		chipRowWidth -= 8F;
		int columns = getColumns();
		float cardWidth = (getWidth() - MARGIN * 2F - CARD_GAP * (columns - 1)) / columns;
		float cardHeight = getCardHeight(cardWidth);
		// 视口上沿 = 小岛顶边：列表整体延伸到胶囊顶部，小岛只是浮在左上角。
		float listTop = CategoryIslandRenderer.viewportTop(chipY, CHIP_HEIGHT);
		// 内容顶端留一段与胶囊等高的空白，它会随内容一起滚走。
		float cardsTop = CategoryIslandRenderer.contentTop(chipY, CHIP_HEIGHT);
		float viewportHeight = getY() + getHeight() - 12F - listTop;
		int visible = 0;
		for(Cape cape : capeManager.getCapes()) {
			if(!filterCape(cape)) {
				visible++;
			}
		}
		int rows = (visible + columns - 1) / columns;
		float contentHeight = CategoryIslandRenderer.topSpacer(CHIP_HEIGHT)
				+ (rows == 0 ? 0 : rows * (cardHeight + CARD_GAP) - CARD_GAP);
		scroll.setMaxScroll(Math.max(0, contentHeight - viewportHeight));
		// 裁剪上沿严格等于视口上沿，卡片向上滚时被小岛盖住，而不是在
		// 视口上沿被硬切成一条横贯内容区的水平分界。
		nvg.save();
		nvg.scissor(getX(), listTop, getWidth(), viewportHeight);
		nvg.translate(0, scroll.getValue());
		int index = 0;
		for(Cape cape : capeManager.getCapes()) {
			if(filterCape(cape)) {
				continue;
			}
			int column = index % columns;
			int row = index / columns;
			float cardX = getX() + MARGIN + column * (cardWidth + CARD_GAP);
			float cardY = cardsTop + row * (cardHeight + CARD_GAP);
			if(cardY + scroll.getValue() + cardHeight < listTop || cardY + scroll.getValue() > listTop + viewportHeight) {
				index++;
				continue;
			}
			boolean selected = cape.equals(capeManager.getCurrentCape());
			boolean hovered = MouseUtils.isInside(mouseX, mouseY, cardX, cardY + scroll.getValue(), cardWidth, cardHeight)
					&& !CategoryIslandRenderer.overIsland(mouseX, mouseY, chipStartX, chipY, chipRowWidth, CHIP_HEIGHT);
			cape.getAnimation().setAnimation(selected ? 1.0F : 0.0F, 16);
			nvg.drawRoundedRect(cardX, cardY, cardWidth, cardHeight, 14,
					hovered ? ModMenuTheme.surfaceContainerHigh() : ModMenuTheme.surfaceContainerLow());
			float selectedValue = cape.getAnimation().getValue();
			if(selectedValue > 0.01F) {
				int alpha = (int) (selectedValue * 255);
				nvg.drawGradientOutlineRoundedRect(cardX, cardY, cardWidth, cardHeight, 14, 2F,
						ColorUtils.applyAlpha(accent.getColor1(), alpha),
						ColorUtils.applyAlpha(accent.getColor2(), alpha));
			}
			float sampleWidth = Math.min(cardWidth - 24F, (cardHeight - 46F) * (2F / 3F));
			float sampleHeight = sampleWidth * 1.5F;
			float sampleX = cardX + (cardWidth - sampleWidth) / 2F;
			float sampleY = cardY + 10F;
			if(cape instanceof NormalCape) {
				NormalCape normalCape = (NormalCape) cape;
				if(normalCape.getSample() != null) {
					nvg.drawRoundedImage(normalCape.getSample(), sampleX, sampleY, sampleWidth, sampleHeight, 10F);
				}
			}else if(cape instanceof CustomCape) {
				CustomCape customCape = (CustomCape) cape;
				if(customCape.getSample() != null) {
					nvg.drawRoundedImage(customCape.getSample(), sampleX, sampleY, sampleWidth, sampleHeight, 10F);
				}
			}
			nvg.drawCenteredText(nvg.getLimitText(cape.getName(), 10.5F, Fonts.MEDIUM, cardWidth - 20F),
					cardX + cardWidth / 2F, cardY + cardHeight - 28F,
					ModMenuTheme.onSurface(), 10.5F, Fonts.MEDIUM);
			if(selectedValue > 0.01F) {
				float checkX = cardX + cardWidth - 30F;
				nvg.drawRoundedRect(checkX, cardY + 10F, 20F, 20F, 10F,
						ModMenuTheme.applyAlpha(accent.getColor1(), (int) (selectedValue * 230)));
				nvg.drawCenteredText(Icon.CHECK, checkX + 10F, cardY + 14F,
						new Color(255, 255, 255, (int) (selectedValue * 255)), 11, Fonts.ICON);
			}
			index++;
		}
		nvg.restore();
		// 列表画完再画小岛：它是浮在列表头上的独立胶囊，卡片从它背后滚过去。
		// 渐隐带铺满内容区全宽：它盖的是行被裁切的那一段，只糊中间会在左右留白。
		CategoryIslandRenderer.drawScrollFade(nvg, getX(), getWidth(), chipY, CHIP_HEIGHT, ModMenuTheme.surface());
		chipIsland.draw(nvg, chipStartX, chipY, chipRowWidth, CHIP_HEIGHT, getX() + getWidth() - MARGIN);
		for(CapeCategory category : CapeCategory.values()) {
			String name = category.getName();
			float chipWidth = nvg.getTextWidth(name, 10.5F, Fonts.MEDIUM) + 26F;
			boolean selected = category.equals(currentCategory);
			boolean hovered = MouseUtils.isInside(mouseX, mouseY, chipX, chipY, chipWidth, CHIP_HEIGHT);
			if(selected) {
				nvg.drawGradientRoundedRect(chipX, chipY, chipWidth, CHIP_HEIGHT, CHIP_HEIGHT / 2F,
						accent.getColor1(), accent.getColor2());
				nvg.drawText(name, chipX + 13F, chipY + 8F, Color.WHITE, 10.5F, Fonts.MEDIUM);
			}else {
				nvg.drawRoundedRect(chipX, chipY, chipWidth, CHIP_HEIGHT, CHIP_HEIGHT / 2F,
						hovered ? ModMenuTheme.surfaceContainerHigh() : ModMenuTheme.surfaceContainer());
				nvg.drawText(name, chipX + 13F, chipY + 8F, ModMenuTheme.onSurfaceVariant(), 10.5F, Fonts.MEDIUM);
			}
			chipX += chipWidth + 8F;
		}
	}
	@Override
	public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
		Soar instance = Soar.getInstance();
		NanoVGManager nvg = instance.getNanoVGManager();
		SoarAPI api = instance.getApi();
		CapeManager capeManager = instance.getCapeManager();
		if(mouseButton != 0) {
			return;
		}
		float chipX = getX() + MARGIN;
		float chipY = getY() + 10F;
		for(CapeCategory category : CapeCategory.values()) {
			float chipWidth = nvg.getTextWidth(category.getName(), 10.5F, Fonts.MEDIUM) + 26F;
			if(MouseUtils.isInside(mouseX, mouseY, chipX, chipY, chipWidth, CHIP_HEIGHT)) {
				currentCategory = category;
				scroll.setScrollPosition(0);
				return;
			}
			chipX += chipWidth + 8F;
		}
		int columns = getColumns();
		float cardWidth = (getWidth() - MARGIN * 2F - CARD_GAP * (columns - 1)) / columns;
		float cardHeight = getCardHeight(cardWidth);
		float listTop = CategoryIslandRenderer.viewportTop(getY() + 10F, CHIP_HEIGHT);
		float cardsTop = CategoryIslandRenderer.contentTop(getY() + 10F, CHIP_HEIGHT);
		float viewportHeight = getY() + getHeight() - 12F - listTop;
		if(!MouseUtils.isInside(mouseX, mouseY, getX(), cardsTop, getWidth(), listTop + viewportHeight - cardsTop)) {
			return;
		}
		int index = 0;
		for(Cape cape : capeManager.getCapes()) {
			if(filterCape(cape)) {
				continue;
			}
			int column = index % columns;
			int row = index / columns;
			float cardX = getX() + MARGIN + column * (cardWidth + CARD_GAP);
			float cardY = cardsTop + row * (cardHeight + CARD_GAP) + scroll.getValue();
			if(MouseUtils.isInside(mouseX, mouseY, cardX, cardY, cardWidth, cardHeight)) {
				if(cape.isPremium()) {
					if(api.isSpecialUser()) {
						capeManager.setCurrentCape(cape);
					} else {
						instance.getNotificationManager().post(TranslateText.ERROR, TranslateText.PREMIUM_ONLY, NotificationType.ERROR);
					}
				} else {
					capeManager.setCurrentCape(cape);
				}
				return;
			}
			index++;
		}
	}
	private int getColumns() {
		return Math.max(1, (int) ((getWidth() - MARGIN * 2F + CARD_GAP) / CARD_TARGET_WIDTH));
	}
	private float getCardHeight(float cardWidth) {
		return cardWidth * 1.26F + 40F;
	}
	private boolean filterCape(Cape cape) {
		if(!currentCategory.equals(CapeCategory.ALL) && !currentCategory.equals(cape.getCategory())) {
			return true;
		}
		String search = this.getSearchBox().getText();
		if(!search.isEmpty() && !SearchUtils.isSimillar(cape.getName(), search)) {
			return true;
		}
		return false;
	}}