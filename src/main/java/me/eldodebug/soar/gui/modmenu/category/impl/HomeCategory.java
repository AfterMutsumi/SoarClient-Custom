package me.eldodebug.soar.gui.modmenu.category.impl;

import java.awt.Color;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import me.eldodebug.soar.Soar;
import me.eldodebug.soar.gui.modmenu.GuiModMenu;
import me.eldodebug.soar.gui.modmenu.ModMenuTheme;
import me.eldodebug.soar.gui.modmenu.category.Category;
import me.eldodebug.soar.management.account.Account;
import me.eldodebug.soar.management.account.AccountManager;
import me.eldodebug.soar.management.account.AvatarManager;
import me.eldodebug.soar.integration.dango.DangoMusicApi;
import me.eldodebug.soar.management.color.AccentColor;
import me.eldodebug.soar.management.color.ColorManager;
import me.eldodebug.soar.management.language.TranslateText;
import me.eldodebug.soar.management.mods.Mod;
import me.eldodebug.soar.management.mods.ModCategory;
import me.eldodebug.soar.management.nanovg.NanoVGManager;
import me.eldodebug.soar.management.nanovg.font.Fonts;
import me.eldodebug.soar.management.nanovg.font.Icon;
import me.eldodebug.soar.management.nanovg.font.MaterialIcons;
import me.eldodebug.soar.management.music.Music;
import me.eldodebug.soar.management.music.MusicManager;
import me.eldodebug.soar.management.profile.MenuPrefs;
import me.eldodebug.soar.utils.ColorUtils;
import me.eldodebug.soar.utils.animation.simple.SimpleAnimation;
import me.eldodebug.soar.utils.mouse.MouseUtils;
import net.minecraft.util.ResourceLocation;

public class HomeCategory extends Category {

	private static final float MARGIN = 24F;
	private static final float GAP = 14F;
	private static final float FAVORITE_HEADER = 38F;
	private static final float FAVORITE_ROW_HEIGHT = 30F;
	private static final float FAVORITE_ROW_GAP = 6F;
	private static final float FAVORITE_COLUMN_GAP = 12F;

	// 换歌时封面淡入用；key 是「音源 + 歌名」，暂停/恢复不会触发重放
	private final SimpleAnimation musicCardAnimation = new SimpleAnimation(1.0F);
	private String musicCardKey;

	public HomeCategory(GuiModMenu parent) {
		super(parent, TranslateText.HOME, Icon.HOME, false);
	}

	@Override
	public void drawScreen(int mouseX, int mouseY, float partialTicks) {

		Soar instance = Soar.getInstance();
		NanoVGManager nvg = instance.getNanoVGManager();
		ColorManager colorManager = instance.getColorManager();
		AccountManager accountManager = instance.getAccountManager();
		AccentColor currentColor = colorManager.getCurrentColor();

		float contentX = getX() + MARGIN;
		float contentY = getY() + 16F;
		float contentWidth = getWidth() - (MARGIN * 2F);
		float contentBottom = getY() + getHeight() - 16F;
		float contentHeight = contentBottom - contentY;
		float heroHeight = clamp(contentHeight * 0.42F, 148F, 196F);
		float heroWidth = Math.max(300F, Math.min(contentWidth - 260F, (contentWidth - GAP) * 0.58F));
		float sideWidth = contentWidth - heroWidth - GAP;

		// Welcome hero
		File headFile = AvatarManager.getInstance().getAvatarFile(accountManager.getCurrentAccount());

		nvg.drawRoundedRect(contentX, contentY, heroWidth, heroHeight, 14, ModMenuTheme.surfaceContainer());
		nvg.drawGradientRoundedRect(contentX, contentY, 6, heroHeight, 3, currentColor.getColor1(), currentColor.getColor2());

		float avatarSize = clamp(heroHeight * 0.40F, 52F, 76F);
		float avatarY = contentY + ((heroHeight - avatarSize) / 2F);
		float textX = contentX + 22F + avatarSize + 18F;

		if(headFile == null || !headFile.exists()) {
			nvg.drawPlayerHead(new ResourceLocation("textures/entity/steve.png"), contentX + 22F, avatarY, avatarSize, avatarSize, 14);
		}else {
			nvg.drawRoundedImage(headFile, contentX + 22F, avatarY, avatarSize, avatarSize, 14);
		}

		Account account = accountManager.getCurrentAccount();
		float textY = contentY + (heroHeight / 2F) - 38F;

		nvg.drawText(TranslateText.WELCOME_TO_SOAR.getText(), textX, textY, ModMenuTheme.onSurface(), 16, Fonts.DEMIBOLD);
		nvg.drawText(account == null ? "-" : account.getName(), textX, textY + 24F, ModMenuTheme.primary(), 12, Fonts.MEDIUM);

		// 版本胶囊兼作「查看全部更新」的入口：右侧那张更新卡片已经换成播放卡，
		// 更新内容本身没有消失（GuiModMenu 仍然有完整的悬浮窗和滚动），只是收进这里。
		String version = "SoarClient-Custom";
		float versionWidth = nvg.getTextWidth(version, 9.5F, Fonts.MEDIUM) + 22F;
		float pillX = textX;
		float pillY = textY + 46F;
		boolean pillHovered = MouseUtils.isInside(mouseX, mouseY, pillX, pillY, versionWidth, 22F);

		nvg.drawRoundedRect(pillX, pillY, versionWidth, 22, 11,
				pillHovered ? ModMenuTheme.surfaceContainerHighest() : ModMenuTheme.surfaceContainerHigh());

		if(pillHovered) {
			nvg.drawOutlineRoundedRect(pillX, pillY, versionWidth, 22, 11, 1F,
					ColorUtils.applyAlpha(currentColor.getColor1(), 120));
		}

		nvg.drawCenteredText(version, pillX + (versionWidth / 2F), pillY + 6F,
				pillHovered ? ModMenuTheme.primary() : ModMenuTheme.onSurfaceVariant(), 9.5F, Fonts.MEDIUM);

		// 右侧卡片：以前是更新日志列表，现在是播放卡。
		//
		// 只显示「谁在出声」：网易云在播就显示网易云，本地在播就显示本地。
		// 音量与拖动进度不在这里做——那两件事需要拖动状态和每帧取样，
		// 音乐页已经有完整实现，点卡片的空白处跳过去就是了。
		drawMusicCard(nvg, mouseX, mouseY, getMusicCardLayout());

		// Favourites: the mods the user starred are listed right here and can be
		// toggled without opening the module browser.  (The music player stays
		// hidden until the NetEase player works again, its category is still in
		// the navigation rail.)
		FavoriteLayout layout = getFavoriteLayout();
		ArrayList<Mod> favoriteMods = getFavoriteMods();
		int favoriteCount = MenuPrefs.getInstance().getFavoriteCount();
		int totalMods = getTotalMods();

		nvg.drawRoundedRect(contentX, layout.top, contentWidth, layout.height, 14, ModMenuTheme.surfaceContainer());

		float headerY = layout.top + 14F;
		boolean headerHovered = MouseUtils.isInside(mouseX, mouseY, contentX, layout.top, contentWidth, 34F);
		float arrowSize = 22F;
		float arrowX = contentX + contentWidth - 18F - arrowSize;
		float arrowY = headerY - 4F;

		nvg.drawText(TranslateText.FAVORITE.getText(), contentX + 18F, headerY, ModMenuTheme.onSurface(), 13, Fonts.DEMIBOLD);

		nvg.drawRoundedRect(arrowX, arrowY, arrowSize, arrowSize, arrowSize / 2F,
				headerHovered ? ModMenuTheme.surfaceContainerHigh() : ModMenuTheme.applyAlpha(ModMenuTheme.surfaceContainerLow(), 160));
		nvg.drawCenteredText(Icon.ARROW_RIGHT, arrowX + (arrowSize / 2F), arrowY + 5.5F,
				headerHovered ? ModMenuTheme.primary() : ModMenuTheme.onSurfaceVariant(), 12, Fonts.ICON);

		String counter = favoriteCount + " / " + totalMods + "  " + TranslateText.MODULE.getText();
		nvg.drawText(counter, arrowX - 12F - nvg.getTextWidth(counter, 9.5F, Fonts.REGULAR), headerY + 3F,
				ModMenuTheme.onSurfaceVariant(), 9.5F, Fonts.REGULAR);

		if(favoriteMods.isEmpty()) {

			float centerY = layout.listTop + (layout.listHeight / 2F);

			nvg.drawCenteredText(Icon.STAR, contentX + (contentWidth / 2F), centerY - 44F,
					ModMenuTheme.applyAlpha(ModMenuTheme.onSurfaceVariant(), 55), 30F, Fonts.ICON);
			nvg.drawCenteredText(TranslateText.FAVORITE_EMPTY.getText(), contentX + (contentWidth / 2F), centerY - 6F,
					ModMenuTheme.onSurfaceVariant(), 10.5F, Fonts.MEDIUM);
			nvg.drawCenteredText(TranslateText.FAVORITE_EMPTY_HINT.getText(), contentX + (contentWidth / 2F), centerY + 12F,
					ModMenuTheme.applyAlpha(ModMenuTheme.onSurfaceVariant(), 150), 9F, Fonts.REGULAR);

		}else {

			int capacity = layout.columns * layout.rowsPerColumn;

			for(int i = 0; i < favoriteMods.size() && i < capacity; i++) {

				Mod m = favoriteMods.get(i);
				float rowX = layout.rowX(i);
				float rowY = layout.rowY(i);
				float animation = m.getAnimation().getValue();
				boolean hovered = MouseUtils.isInside(mouseX, mouseY, rowX, rowY, layout.rowWidth, FAVORITE_ROW_HEIGHT);

				m.getAnimation().setAnimation(m.isToggled() ? 1.0F : 0.0F, 11);

				nvg.drawRoundedRect(rowX, rowY, layout.rowWidth, FAVORITE_ROW_HEIGHT, 8,
						hovered ? ModMenuTheme.surfaceContainerHigh() : ModMenuTheme.surfaceContainerLow());

				if(hovered) {
					nvg.drawOutlineRoundedRect(rowX, rowY, layout.rowWidth, FAVORITE_ROW_HEIGHT, 8, 1F,
							ColorUtils.applyAlpha(currentColor.getColor1(), 130));
				}

				nvg.drawRoundedRect(rowX + 8F, rowY + 7F, 16F, 16F, 5F,
						ModMenuTheme.mix(ModMenuTheme.surfaceContainerHigh(), ModMenuTheme.primaryContainer(), animation));
				// 与模组卡片同一套居中约定：drawCenteredTextMid 按字形包围盒居中，
				// 换 Material Symbols 字体后不需要再手调 y 偏移。
				nvg.drawCenteredTextMid(getModIcon(m), rowX + 16F, rowY + 15F,
						ModMenuTheme.mix(ModMenuTheme.onSurfaceVariant(), ModMenuTheme.onPrimaryContainer(), animation), 11F, Fonts.MATERIAL);

				nvg.drawText(nvg.getLimitText(m.getName(), 10.5F, Fonts.MEDIUM, layout.rowWidth - 110F), rowX + 32F, rowY + 10F,
						ModMenuTheme.onSurface(), 10.5F, Fonts.MEDIUM);

				nvg.drawCenteredTextMid(MaterialIcons.STAR, rowX + layout.rowWidth - 44F, rowY + 15F,
						ModMenuTheme.primary(), 14F, Fonts.MATERIAL);

				float switchX = rowX + layout.rowWidth - 34F;
				float switchY = rowY + 6F;

				nvg.drawRoundedRect(switchX, switchY, 30, 16, 8,
						ModMenuTheme.mix(ModMenuTheme.surfaceContainerHighest(), ModMenuTheme.primary(), animation));
				nvg.drawRoundedRect(switchX + 2 + (animation * 14), switchY + 2, 12, 12, 6, Color.WHITE);
			}
		}
	}

	@Override
	public void mouseClicked(int mouseX, int mouseY, int mouseButton) {

		if(mouseButton != 0) {
			return;
		}

		FavoriteLayout layout = getFavoriteLayout();
		float contentX = getX() + MARGIN;
		float contentWidth = getWidth() - (MARGIN * 2F);

		// 版本胶囊：打开全部更新内容的悬浮窗
		float pillClickY = getY() + 16F;
		float pillContentWidth = getWidth() - (MARGIN * 2F);
		float pillHeroHeight = clamp((getHeight() - 32F) * 0.42F, 148F, 196F);
		float pillHeroWidth = Math.max(300F, Math.min(pillContentWidth - 260F, (pillContentWidth - GAP) * 0.58F));
		float pillAvatarSize = clamp(pillHeroHeight * 0.40F, 52F, 76F);
		float pillTextX = getX() + MARGIN + 22F + pillAvatarSize + 18F;
		float pillTextY = pillClickY + (pillHeroHeight / 2F) - 38F;
		float pillWidth = Soar.getInstance().getNanoVGManager().getTextWidth("SoarClient-Custom", 9.5F, Fonts.MEDIUM) + 22F;

		if(MouseUtils.isInside(mouseX, mouseY, pillTextX, pillTextY + 46F, pillWidth, 22F)) {
			getParent().openChangelogOverlay();
			return;
		}

		// 右上播放卡：三个控制按钮各自吃掉点击，其余位置跳去音乐页
		MusicCardLayout music = getMusicCardLayout();

		if(MouseUtils.isInside(mouseX, mouseY, music.x, music.y, music.width, music.height)) {
			handleMusicCardClick(mouseX, mouseY, music);
			return;
		}

		if(!MouseUtils.isInside(mouseX, mouseY, contentX, layout.top, contentWidth, layout.height)) {
			return;
		}

		ArrayList<Mod> favoriteMods = getFavoriteMods();
		int capacity = layout.columns * layout.rowsPerColumn;

		for(int i = 0; i < favoriteMods.size() && i < capacity; i++) {

			Mod m = favoriteMods.get(i);
			float rowX = layout.rowX(i);
			float rowY = layout.rowY(i);

			if(!MouseUtils.isInside(mouseX, mouseY, rowX, rowY, layout.rowWidth, FAVORITE_ROW_HEIGHT)) {
				continue;
			}

			if(MouseUtils.isInside(mouseX, mouseY, rowX + layout.rowWidth - 54F, rowY + 3F, 22F, FAVORITE_ROW_HEIGHT - 6F)) {
				MenuPrefs.getInstance().toggleFavorite(m.getNameKey());
			}else {
				m.toggle();
			}

			return;
		}

		// Header or empty space: open the complete favourite list.
		openFavoriteList();
	}

	private void openFavoriteList() {

		Category moduleCategory = getParent().getCategoryByClass(ModuleCategory.class);

		if(moduleCategory instanceof ModuleCategory) {
			((ModuleCategory) moduleCategory).setFilterCategory(ModCategory.FAVORITE);
			getParent().setCurrentCategory(moduleCategory);
			moduleCategory.scroll.setScrollPosition(0);
		}
	}

	private ArrayList<Mod> getFavoriteMods() {

		ArrayList<Mod> result = new ArrayList<Mod>();
		List<String> favorites = MenuPrefs.getInstance().getFavorites();
		ArrayList<Mod> mods = Soar.getInstance().getModManager().getMods();

		for(String nameKey : favorites) {

			if(nameKey == null) {
				continue;
			}

			for(Mod m : mods) {

				if(nameKey.equals(m.getNameKey()) && !m.isHide()) {
					result.add(m);
					break;
				}
			}
		}

		return result;
	}

	private String getModIcon(Mod m) {

		Category moduleCategory = getParent().getCategoryByClass(ModuleCategory.class);

		if(moduleCategory instanceof ModuleCategory) {
			return ((ModuleCategory) moduleCategory).getModIconFor(m);
		}

		return Icon.SLIDERS;
	}

	private FavoriteLayout getFavoriteLayout() {

		FavoriteLayout layout = new FavoriteLayout();

		float contentY = getY() + 16F;
		float contentWidth = getWidth() - (MARGIN * 2F);
		float contentBottom = getY() + getHeight() - 16F;
		float contentHeight = contentBottom - contentY;
		float heroHeight = clamp(contentHeight * 0.42F, 148F, 196F);

		layout.top = contentY + heroHeight + GAP;
		layout.height = contentBottom - layout.top;
		layout.listTop = layout.top + FAVORITE_HEADER;
		layout.listHeight = Math.max(0F, layout.top + layout.height - 10F - layout.listTop);
		layout.columns = Math.max(1, (int) ((contentWidth - 36F + FAVORITE_COLUMN_GAP) / 220F));
		layout.rowsPerColumn = Math.max(1, (int) ((layout.listHeight + FAVORITE_ROW_GAP) / (FAVORITE_ROW_HEIGHT + FAVORITE_ROW_GAP)));
		layout.rowWidth = (contentWidth - 36F - (FAVORITE_COLUMN_GAP * (layout.columns - 1))) / layout.columns;
		layout.contentX = getX() + MARGIN;

		return layout;
	}

	// ══════════════════════════════════════════════════════════════════
	//  右侧播放卡（原更新日志卡片的位置）
	// ══════════════════════════════════════════════════════════════════

	/**
	 * 播放卡该显示哪一路音源。
	 *
	 * <p>判断依据是「现在谁在出声」：网易云在播显示网易云，本地在播显示本地。
	 * 两边都在播或都停着时，谁有内容显示谁；都有内容时优先网易云——音乐页有
	 * {@code lastStartedDango} 记最后一次开播，这里拿不到那个状态，就不假装知道。</p>
	 */
	private boolean isDangoActive(MusicManager musicManager) {

		boolean dangoHas = DangoMusicApi.isAvailable() && DangoMusicApi.hasTrack();
		boolean localHas = musicManager.getCurrentMusic() != null;
		boolean dangoPlaying = dangoHas && DangoMusicApi.isPlaying();
		boolean localPlaying = localHas && musicManager.isPlaying();

		if(dangoPlaying != localPlaying) {
			return dangoPlaying;
		}

		if(dangoHas != localHas) {
			return dangoHas;
		}

		return dangoHas;
	}

	private void drawMusicCard(NanoVGManager nvg, int mouseX, int mouseY, MusicCardLayout layout) {

		Soar instance = Soar.getInstance();
		AccentColor accent = instance.getColorManager().getCurrentColor();
		MusicManager musicManager = instance.getMusicManager();

		float x = layout.x;
		float y = layout.y;
		float width = layout.width;
		float height = layout.height;

		boolean dango = isDangoActive(musicManager);
		Object dangoTrack = dango ? DangoMusicApi.current() : null;
		Music localTrack = dango ? null : musicManager.getCurrentMusic();
		boolean hasTrack = dango ? dangoTrack != null : localTrack != null;
		boolean playing = dango ? DangoMusicApi.isPlaying() : musicManager.isPlaying();

		boolean hovered = MouseUtils.isInside(mouseX, mouseY, x, y, width, height);

		nvg.drawRoundedRect(x, y, width, height, 14, ModMenuTheme.surfaceContainer());

		if(hovered) {
			nvg.drawOutlineRoundedRect(x, y, width, height, 14, 1F,
					ColorUtils.applyAlpha(accent.getColor1(), 140));
		}

		// ── 标题行 ────────────────────────────────────────────────────
		nvg.drawCenteredTextMid(MaterialIcons.LIBRARY_MUSIC, x + 24F, y + 22F,
				ModMenuTheme.primary(), 13F, Fonts.MATERIAL);
		nvg.drawText(TranslateText.MUSIC.getText(), x + 36F, y + 14F, ModMenuTheme.onSurface(), 13, Fonts.DEMIBOLD);
		nvg.drawRect(x + 16F, y + 36F, width - 32F, 1, ModMenuTheme.outlineVariant());

		// ── 封面 ──────────────────────────────────────────────────────
		String trackName = dango
				? (dangoTrack == null ? TranslateText.NOTHING_IS_PLAYING.getText() : DangoMusicApi.nameOf(dangoTrack))
				: (localTrack == null ? TranslateText.NOTHING_IS_PLAYING.getText() : localTrack.getName());
		String artists = dango
				? (dangoTrack == null ? "" : DangoMusicApi.artistsOf(dangoTrack))
				: "";

		// 换歌时封面淡入：key 带上音源，本地与网易云的同名歌不会互相顶掉动画
		String key = (dango ? "d:" : "l:") + trackName;
		if(!key.equals(musicCardKey)) {
			musicCardKey = key;
			musicCardAnimation.setValue(0F);
		}
		musicCardAnimation.setAnimation(1.0F, 14);
		float coverAlpha = Math.max(0.25F, Math.min(1.0F, musicCardAnimation.getValue()));

		float coverSize = 72F;
		float coverX = x + 16F;
		float coverY = y + 44F;

		ResourceLocation dangoCover = (dango && dangoTrack != null) ? DangoMusicApi.coverOf(dangoTrack) : null;
		File localCover = (!dango && localTrack != null) ? localTrack.getIcon() : null;

		if(dangoCover != null) {
			nvg.drawRoundedTexture(dangoCover, coverX, coverY, coverSize, coverSize, 12, coverAlpha);
		}else if(localCover != null) {
			nvg.drawRoundedImage(localCover, coverX, coverY, coverSize, coverSize, 12, coverAlpha);
		}else {
			nvg.drawRoundedImage(new ResourceLocation("soar/music.png"), coverX, coverY, coverSize, coverSize, 12);
		}

		// ── 歌名 / 歌手 / 音源 ────────────────────────────────────────
		float textX = coverX + coverSize + 12F;
		float textWidth = Math.max(60F, x + width - 16F - textX);

		nvg.drawText(nvg.getLimitText(trackName, 11.5F, Fonts.MEDIUM, textWidth), textX, y + 48F,
				hasTrack ? ModMenuTheme.onSurface() : ModMenuTheme.onSurfaceVariant(), 11.5F, Fonts.MEDIUM);

		if(!artists.isEmpty()) {
			nvg.drawText(nvg.getLimitText(artists, 9.5F, Fonts.REGULAR, textWidth), textX, y + 68F,
					ModMenuTheme.onSurfaceVariant(), 9.5F, Fonts.REGULAR);
		}

		if(!hasTrack) {
			nvg.drawText(nvg.getLimitText(TranslateText.MUSIC_CARD_HINT.getText(), 9F, Fonts.REGULAR, textWidth),
					textX, y + 68F, ModMenuTheme.applyAlpha(ModMenuTheme.onSurfaceVariant(), 160), 9F, Fonts.REGULAR);
		}

		if(hasTrack) {
			String source = dango ? TranslateText.DANGO_SOURCE.getText() : TranslateText.DANGO_NAV_LOCAL.getText();
			float sourceWidth = nvg.getTextWidth(source, 8.5F, Fonts.MEDIUM) + 16F;
			float sourceHeight = 16F;
			float sourceY = y + 88F;
			nvg.drawRoundedRect(textX, sourceY, sourceWidth, sourceHeight, 8F, ModMenuTheme.surfaceContainerHigh());
			nvg.drawCenteredText(source, textX + (sourceWidth / 2F), sourceY + 3.5F,
					ModMenuTheme.onSurfaceVariant(), 8.5F, Fonts.MEDIUM);
		}

		// ── 进度 ──────────────────────────────────────────────────────
		long total = dango ? DangoMusicApi.durationMs()
				: (long) (musicManager.getEndTime() * 1000F);
		long now = dango ? DangoMusicApi.positionMs()
				: (long) (musicManager.getCurrentTime() * 1000F);
		total = Math.max(0L, total);
		now = Math.max(0L, Math.min(total, now));

		float barX = x + 16F;
		float barWidth = width - 32F;
		float barY = y + 120F;

		nvg.drawRoundedRect(barX, barY, barWidth, 4, 2, ModMenuTheme.surfaceContainerHighest());
		if(total > 0L) {
			float filled = Math.max(3F, barWidth * ((float) now / (float) total));
			nvg.drawGradientRoundedRect(barX, barY, filled, 4, 2, accent.getColor1(), accent.getColor2());
		}

		if(total > 0L) {
			nvg.drawText(formatDuration(now), barX, barY + 8F, ModMenuTheme.onSurfaceVariant(), 8.5F, Fonts.REGULAR);
			String totalText = formatDuration(total);
			nvg.drawText(totalText, x + width - 16F - nvg.getTextWidth(totalText, 8.5F, Fonts.REGULAR), barY + 8F,
					ModMenuTheme.onSurfaceVariant(), 8.5F, Fonts.REGULAR);
		}

		// ── 控制 ──────────────────────────────────────────────────────
		float centerX = layout.centerX;
		float playSize = layout.playSize;
		float playX = layout.playX;
		float playY = layout.playY;

		int controlAlpha = hasTrack ? 255 : 70;

		nvg.drawRoundedRect(layout.prevX, layout.sideY, layout.sideSize, layout.sideSize, layout.sideSize / 2F,
				ModMenuTheme.applyAlpha(ModMenuTheme.surfaceContainerHigh(), controlAlpha));
		nvg.drawCenteredTextMid(Icon.BACK, layout.prevX + (layout.sideSize / 2F), layout.sideY + (layout.sideSize / 2F),
				ModMenuTheme.applyAlpha(ModMenuTheme.onSurface(), controlAlpha), 12F, Fonts.ICON);

		nvg.drawRoundedRect(layout.nextX, layout.sideY, layout.sideSize, layout.sideSize, layout.sideSize / 2F,
				ModMenuTheme.applyAlpha(ModMenuTheme.surfaceContainerHigh(), controlAlpha));
		nvg.drawCenteredTextMid(Icon.FORWARD, layout.nextX + (layout.sideSize / 2F), layout.sideY + (layout.sideSize / 2F),
				ModMenuTheme.applyAlpha(ModMenuTheme.onSurface(), controlAlpha), 12F, Fonts.ICON);

		if(hasTrack && playing) {
			nvg.drawGradientRoundedRect(playX, playY, playSize, playSize, playSize / 2F,
					accent.getColor1(), accent.getColor2());
			nvg.drawCenteredTextMid(Icon.PAUSE, centerX, playY + (playSize / 2F), Color.WHITE, 14F, Fonts.ICON);
		}else if(hasTrack) {
			nvg.drawGradientRoundedRect(playX, playY, playSize, playSize, playSize / 2F,
					accent.getColor1(), accent.getColor2());
			nvg.drawCenteredTextMid(Icon.PLAY, centerX, playY + (playSize / 2F), Color.WHITE, 14F, Fonts.ICON);
		}else {
			nvg.drawRoundedRect(playX, playY, playSize, playSize, playSize / 2F,
					ModMenuTheme.applyAlpha(ModMenuTheme.surfaceContainerHigh(), controlAlpha));
			nvg.drawCenteredTextMid(Icon.PLAY, centerX, playY + (playSize / 2F),
					ModMenuTheme.applyAlpha(ModMenuTheme.onSurfaceVariant(), controlAlpha), 14F, Fonts.ICON);
		}

		// ── 右下角入口 ────────────────────────────────────────────────
		String open = TranslateText.MUSIC.getText();
		float openWidth = nvg.getTextWidth(open, 8.5F, Fonts.MEDIUM);
		float openX = x + width - 16F - openWidth - 10F;
		Color openColor = hovered ? ModMenuTheme.primary() : ModMenuTheme.applyAlpha(ModMenuTheme.onSurfaceVariant(), 170);
		nvg.drawText(open, openX, y + height - 30F, openColor, 8.5F, Fonts.MEDIUM);
		nvg.drawCenteredTextMid(Icon.ARROW_RIGHT, openX + openWidth + 7F, y + height - 25F, openColor, 8F, Fonts.ICON);
	}

	private void handleMusicCardClick(int mouseX, int mouseY, MusicCardLayout layout) {

		MusicManager musicManager = Soar.getInstance().getMusicManager();
		boolean dango = isDangoActive(musicManager);
		boolean hasTrack = dango ? DangoMusicApi.hasTrack() : musicManager.getCurrentMusic() != null;

		if(hasTrack) {

			if(MouseUtils.isInside(mouseX, mouseY, layout.playX, layout.playY, layout.playSize, layout.playSize)) {
				if(dango) {
					DangoMusicApi.togglePlayPause();
				}else {
					musicManager.switchPlayBack();
				}
				return;
			}

			if(MouseUtils.isInside(mouseX, mouseY, layout.prevX, layout.sideY, layout.sideSize, layout.sideSize)) {
				if(dango) {
					DangoMusicApi.playPrev();
				}else {
					musicManager.back();
				}
				return;
			}

			if(MouseUtils.isInside(mouseX, mouseY, layout.nextX, layout.sideY, layout.sideSize, layout.sideSize)) {
				if(dango) {
					DangoMusicApi.playNext();
				}else {
					musicManager.next();
				}
				return;
			}
		}

		// 其余位置（含没有歌的时候整个卡片）都跳去音乐页
		Category musicCategory = getParent().getCategoryByClass(MusicCategory.class);

		if(musicCategory != null) {
			getParent().setCurrentCategory(musicCategory);
		}
	}

	private MusicCardLayout getMusicCardLayout() {

		MusicCardLayout layout = new MusicCardLayout();

		float contentY = getY() + 16F;
		float contentWidth = getWidth() - (MARGIN * 2F);
		float contentBottom = getY() + getHeight() - 16F;
		float contentHeight = contentBottom - contentY;
		float heroHeight = clamp(contentHeight * 0.42F, 148F, 196F);
		float heroWidth = Math.max(300F, Math.min(contentWidth - 260F, (contentWidth - GAP) * 0.58F));

		layout.x = getX() + MARGIN + heroWidth + GAP;
		layout.y = contentY;
		layout.width = contentWidth - heroWidth - GAP;
		layout.height = heroHeight;

		// 控件矩形在小窗（heroHeight 148）到宽屏（196）之间都不与封面/进度条重叠：
		// 进度条固定在 y+120，按钮从底边往上 46，两个极值下都还留着 10 以上的间距。
		layout.centerX = layout.x + (layout.width / 2F);
		layout.playSize = 34F;
		layout.playX = layout.centerX - (layout.playSize / 2F);
		layout.playY = layout.y + layout.height - 46F;
		layout.prevX = layout.centerX - 58F;
		layout.nextX = layout.centerX + 32F;
		layout.sideY = layout.y + layout.height - 42F;
		layout.sideSize = 26F;

		return layout;
	}

	/** 毫秒转 m:ss；音乐页有一份同名实现，但那边是实例方法，这里只需要一个纯函数。 */
	private static String formatDuration(long ms) {

		long total = Math.max(0L, ms) / 1000L;

		return (total / 60L) + ":" + ((total % 60L) < 10L ? "0" : "") + (total % 60L);
	}

	private class MusicCardLayout {

		private float x;
		private float y;
		private float width;
		private float height;

		// 命中区，绘制与点击共用同一份，避免两处各推一遍
		private float centerX;
		private float playX;
		private float playY;
		private float playSize;
		private float prevX;
		private float nextX;
		private float sideY;
		private float sideSize;
	}

	private static float clamp(float value, float min, float max) {
		return Math.max(min, Math.min(max, value));
	}

	private int getTotalMods() {

		Category moduleCategory = getParent().getCategoryByClass(ModuleCategory.class);

		if(moduleCategory instanceof ModuleCategory) {
			return ((ModuleCategory) moduleCategory).getTotalMods();
		}

		return Soar.getInstance().getModManager().getMods().size();
	}

	private class FavoriteLayout {

		private float contentX;
		private float top;
		private float height;
		private float listTop;
		private float listHeight;
		private int columns;
		private int rowsPerColumn;
		private float rowWidth;

		private float rowX(int index) {
			return contentX + 18F + ((index / rowsPerColumn) * (rowWidth + FAVORITE_COLUMN_GAP));
		}

		private float rowY(int index) {
			return listTop + ((index % rowsPerColumn) * (FAVORITE_ROW_HEIGHT + FAVORITE_ROW_GAP));
		}
	}
}
