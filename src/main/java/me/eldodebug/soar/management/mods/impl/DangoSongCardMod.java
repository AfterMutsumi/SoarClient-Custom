package me.eldodebug.soar.management.mods.impl;

import java.awt.Color;

import me.eldodebug.soar.Soar;
import me.eldodebug.soar.gui.modmenu.ModMenuTheme;
import me.eldodebug.soar.integration.dango.DangoMusicApi;
import me.eldodebug.soar.management.event.EventTarget;
import me.eldodebug.soar.management.event.impl.EventRender2D;
import me.eldodebug.soar.management.language.TranslateText;
import me.eldodebug.soar.management.mods.HUDMod;
import me.eldodebug.soar.management.mods.settings.impl.BooleanSetting;
import me.eldodebug.soar.management.nanovg.NanoVGManager;
import me.eldodebug.soar.management.nanovg.font.Fonts;
import me.eldodebug.soar.management.nanovg.font.Icon;
import me.eldodebug.soar.utils.animation.simple.SimpleAnimation;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.ResourceLocation;

/**
 * 歌曲卡片——DangoMusic 那张 320x104 的 SongCard 在 Soar HUD 里的重画版本。
 *
 * <p>原版卡片走 Dango 自己的 canvas 与 glass 着色器，位置固定在「屏幕百分比」上，
 * 既不能在 Soar 的 HUD 编辑器里拖动，也会和 Soar 主题脱节。这里把它做成标准 HUDMod：
 * 坐标由 {@code x / y} 决定、可在 GuiEditHUD 里拖动、样式跟随 Soar 主题，
 * 只在有曲目时出现（与原版 {@code Show when paused=false} 的行为一致）。</p>
 *
 * <p><b>动画</b>：本类维护两套互相独立的动画值——</p>
 * <ul>
 *   <li>{@link #appearanceAnimation} 控制整张卡片的出现/消失（淡入淡出 + 6px 上浮）；</li>
 *   <li>{@link #switchAnimation} 控制换歌时的内容交叉淡入（旧歌淡出、新歌淡入 + 轻微右滑）。</li>
 * </ul>
 * <p>最终 alpha = 两者相乘，所以「卡片正在淡入时又换了歌」也不会糊成一团。</p>
 */
public class DangoSongCardMod extends HUDMod {

	private BooleanSetting coverSetting = new BooleanSetting(TranslateText.DANGO_COVER, this, true);
	private BooleanSetting progressSetting = new BooleanSetting(TranslateText.DANGO_PROGRESS, this, true);
	private BooleanSetting waveSetting = new BooleanSetting(TranslateText.DANGO_WAVE, this, true);

	/** Dango 原生歌曲卡片的类名；开着本模块时把它关掉，避免两张卡片叠在一起。 */
	private static final String DANGO_MODULE = "SongCardModule";

	private static boolean suppressed;
	private boolean placed;

	/** 卡片的设计尺寸（会被 HUDMod 的 scale 统一放大）。 */
	private static final float CARD_WIDTH = 178F;
	private static final float CARD_HEIGHT = 58F;
	private static final float COVER_SIZE = 44F;

	// ---- 动画参数 ----

	/** 出现/消失：0 = 完全隐藏，1 = 完全显示。 */
	private final SimpleAnimation appearanceAnimation = new SimpleAnimation(0.0F);
	/** 换歌交叉淡入：0 = 只有旧内容，1 = 只有新内容。 */
	private final SimpleAnimation switchAnimation = new SimpleAnimation(1.0F);

	/**
	 * SimpleAnimation 的「速度」是每帧插值量的一部分（见 AnimationUtils.calculateCompensation），
	 * 越大越快、内部封顶 28。20 时剩余差值每帧乘约 0.77，整段淡入淡出约 200ms，配 6px 位移刚好。
	 */
	private static final float APPEAR_SPEED = 20.0F;
	/**
	 * 换歌用最快的曲线（SimpleAnimation 内部封顶 28）：约 130ms 走到 0.95、150ms 饱和，
	 * 观感就是需求要的 120~160ms 交叉淡出。再慢就能看出「两层字叠着」的中间态。
	 */
	private static final float SWITCH_SPEED = 28.0F;
	/** 超过这个间隔没渲染过（模块关了一阵、Dango 掉线）就先补一次时间基准，理由见 {@link #tick}。 */
	private static final long STALL_MS = 250L;
	/** 隐藏状态下沉多少像素，出现时上浮回原位。 */
	private static final float APPEAR_RISE = 6.0F;
	/** 换歌时新内容从右侧滑入的距离。 */
	private static final float SWITCH_SLIDE = 4.0F;
	/** 小于这个透明度就当它完全看不见：不画，省掉一堆 0 alpha 的图元。 */
	private static final float HIDDEN_EPSILON = 0.004F;
	/**
	 * 只有卡片已经「基本显形」时才开始交叉淡入。
	 *
	 * <p>卡片自己还在淡入（appear 很小）时再叠一层交叉淡入，两套 alpha 相乘会把新内容压到
	 * 几乎看不见，看起来像「先黑一下再出来」。这种场景用整体淡入就够了。</p>
	 */
	private static final float CROSSFADE_MIN_APPEAR = 0.6F;

	/** 无曲目时的 key（真实曲目的 key 一定带分隔符，不会撞上）。 */
	private static final String KEY_NONE = "";

	/** 上一帧的内容 key，用来判断「换歌」。 */
	private String lastKey;

	/** 上次驱动动画的时刻，只用于识别长时间没渲染的空档。 */
	private long lastTickMs;

	// ---- 上一首的快照（只在交叉淡入期间使用）----
	// 这些值全部来自「上一帧实际画出来的那份内容」，所以换歌的瞬间自然就是旧内容。
	private String previousTitle;
	private String previousArtists;
	private ResourceLocation previousCover;
	private boolean previousHasTrack;
	private float previousProgress;
	private long previousPosition;
	private long previousDuration;

	// ---- 本帧内容 ----
	// 放在字段里而不是塞进 lambda 参数表：drawCard 与这里的赋值在同一线程、同一帧内同步执行，
	// 字段天然就是「本帧快照」。cover/progress 等要进 NanoVG 帧内才能取（见 drawCard 注释）。
	/** 本帧播放器里是否真的有曲目（淡出期间为 false，但 shown* 还保留着最后一首的内容）。 */
	private boolean liveHasTrack;
	private Object shownTrack;
	private boolean shownHasTrack;
	private String shownTitle;
	private String shownArtists;
	private ResourceLocation shownCover;
	private float shownProgress;
	private long shownPosition;
	private long shownDuration;

	public DangoSongCardMod() {
		super(TranslateText.DANGO_SONG_CARD, TranslateText.DANGO_SONG_CARD_DESCRIPTION);
		// 默认开着：原版卡片会被顶掉，用户看到的是 Soar 这套；不想要就在 HUD 列表里关掉
		this.setToggled(true);
	}

	@Override
	public void onEnable() {
		super.onEnable();
		// 用户选的是 Soar 这套卡片，就把 Dango 原生的那张让位
		if(!suppressed && DangoMusicApi.isAvailable() && DangoMusicApi.setModuleEnabled(DANGO_MODULE, false)) {
			suppressed = true;
		}
	}

	@Override
	public void onDisable() {
		super.onDisable();
		// 同 DangoIslandMod：关掉就是真的关掉，不把 Dango 原生卡片还回去。
		// 否则用户会在 Soar 这边关完，一转头发现 Dango 自己那张卡又冒出来了。
	}	

	@EventTarget
	public void onRender2D(EventRender2D event) {

		if(!DangoMusicApi.isAvailable()) {
			return;
		}

		if(!suppressed) {
			// ModManager.init() 早于 DangoBridge.init()，onEnable 时可能还绑不上，这里补一次
			if(DangoMusicApi.setModuleEnabled(DANGO_MODULE, false)) {
				suppressed = true;
			}
		}

		Object track = DangoMusicApi.current();
		boolean hasTrack = track != null;
		liveHasTrack = hasTrack;

		// A. 出现/消失：原来这里是 if(track == null && !isEditing()) return;，直接把淡出掐死了。
		// 现在只把目标值降到 0——动画没走到 0 之前照常绘制，透明度趋近 0 就是淡出；
		// 真贴到 0 之后再 return，省掉整帧的绘制开销（见下面 HIDDEN_EPSILON 那段）。
		tick(appearanceAnimation, (hasTrack || isEditing()) ? 1.0F : 0.0F, APPEAR_SPEED);
		float appear = appearanceAnimation.getValue();

		// B. 只有「现在真的要显示」时才更新内容与换歌判定。
		// 曲目刚结束时不能把内容改成「无歌曲」——那样淡出的是空状态，最后一首歌反而在消失瞬间被抽走。
		// 这里保持 shown* 不动，卡片就带着最后一首歌的内容一路淡到透明；
		// 编辑模式下仍然显示空状态（和改动前「编辑时永远显示卡片」的行为一致）。
		if(hasTrack || isEditing()) {

			// key 只用曲名 + 歌手，取不到封面也不影响判定，所以可以在 NanoVG 帧外算（字符串反射，不碰 GL）
			String key = keyOf(track);

			if(lastKey == null || !key.equals(lastKey)) {

				// 首帧没有旧内容可淡出；卡片还没显形时也不做交叉淡入（理由见 CROSSFADE_MIN_APPEAR）
				boolean crossFade = lastKey != null && shownTitle != null && appear >= CROSSFADE_MIN_APPEAR;

				if(crossFade) {
					// 此刻 shown* 里还是上一帧画出来的旧内容，直接存成快照给 drawCard 淡出用
					previousTitle = shownTitle;
					previousArtists = shownArtists;
					previousCover = shownCover;
					previousHasTrack = shownHasTrack;
					previousProgress = shownProgress;
					previousPosition = shownPosition;
					previousDuration = shownDuration;
					switchAnimation.setValue(0.0F);
				}else {
					switchAnimation.setValue(1.0F);
				}

				lastKey = key;
			}

			shownTrack = track;
			shownHasTrack = hasTrack;
			shownTitle = hasTrack ? DangoMusicApi.nameOf(track) : TranslateText.DANGO_EMPTY.getText();
			shownArtists = hasTrack ? DangoMusicApi.artistsOf(track) : "";

			if(!hasTrack) {
				// 编辑模式下没有曲目：保持改动前的外观（空状态、无封面、无进度），
				// 而不是把上一首歌的封面留在占位位置上。
				shownCover = null;
				shownProgress = 0.0F;
				shownPosition = 0L;
				shownDuration = 0L;
			}
		}

		tick(switchAnimation, 1.0F, SWITCH_SPEED);
		float t = switchAnimation.getValue();

		if(appear < HIDDEN_EPSILON) {
			// 已经看不见了：把值钉回 0。SimpleAnimation 是渐近的，永远差一点点，
			// 不钉住的话 getValue() 会一直是 0.0001 这种数，靠 epsilon 判断「隐藏」很脆。
			appearanceAnimation.setValue(0.0F);
			// 注意：上面的 tick 每帧照跑。SimpleAnimation 的 lastMS 必须保持新鲜，
			// 否则「隐藏了多久」会变成下一次 setAnimation 的 delta，淡入第一帧就直接跳满。
			return;
		}

		final float appearValue = appear;
		final float switchValue = t;

		NanoVGManager nvg = Soar.getInstance().getNanoVGManager();
		nvg.setupAndDraw(() -> drawCard(nvg, appearValue, switchValue));
	}

	/**
	 * 驱动一次动画，并处理「很久没渲染过」这个坑。
	 *
	 * <p>{@link SimpleAnimation} 用「距上次调用的毫秒数」当步长。模块被关掉、Dango 没绑上、
	 * 或者游戏卡了一大下之后再回来，第一次调用拿到的 delta 会非常大，动画一步跳到终点——
	 * 于是重新打开模块时看不到淡入，直接从全透明蹦到全不透明。</p>
	 *
	 * <p>处理办法：空档超过 {@link #STALL_MS} 时，先用「目标 = 当前值」调一次。
	 * 此时差值为 0、deltaValue 也是 0，值一点不会变，只是把内部的 lastMS 刷新到当下，
	 * 紧接着的真正调用就只走一帧的步长。</p>
	 */
	private void tick(SimpleAnimation animation, float target, float speed) {

		long now = System.currentTimeMillis();

		if(lastTickMs != 0L && now - lastTickMs > STALL_MS) {
			animation.setAnimation(animation.getValue(), speed);
		}

		lastTickMs = now;
		animation.setAnimation(target, speed);
	}

	/**
	 * 内容 key：曲名 + 歌手拼串。
	 *
	 * <p>不用对象引用：Dango 的 {@code getCurrent()} 是反射取回的 Kotlin 对象，
	 * 同一个逻辑曲目不保证每次都是同一个实例，引用比较会把「同一首歌」误判成换歌而反复闪。
	 * 曲名 + 歌手足够区分换歌；同一首歌重播本来也没有视觉变化需要过渡。</p>
	 */
	private String keyOf(Object track) {

		if(track == null) {
			return KEY_NONE;
		}

		String name = DangoMusicApi.nameOf(track);
		String artists = DangoMusicApi.artistsOf(track);

		// 用换行当分隔符：曲名/歌手不含换行，拼出来的串不会有歧义
		return (name == null ? "" : name) + "\n" + (artists == null ? "" : artists);
	}

	private void drawCard(NanoVGManager nvg, float appear, float t) {

		boolean dark = ModMenuTheme.isDark();
		// 「画什么」看 shown*（淡出期间仍是最后一首），「要不要刷新」看播放器当下状态 liveHasTrack
		boolean refresh = liveHasTrack;

		Color fill = dark ? new Color(26, 28, 34, 232) : new Color(255, 255, 255, 235);
		Color edge = dark ? new Color(255, 255, 255, 32) : new Color(20, 30, 44, 26);
		Color ink = dark ? new Color(246, 248, 250) : new Color(24, 26, 30);
		Color subInk = dark ? new Color(168, 174, 184) : new Color(120, 128, 140);

		// 封面 / 进度必须在帧内取：coverOf 会顺带把 Dango 封面 worker 的产物推到 GL 上，
		// 而 drawRoundedTexture 又要进 NanoVG 帧内的 AssetManager；跟着原来的绘制时机走最稳。
		// 播放器里已经没有曲目（正在淡出）时沿用上一次的值——否则封面临时变成占位块、
		// 进度条整根消失，卡片一边淡出、内容一边碎掉，看起来像闪烁。
		ResourceLocation cover = shownCover;
		float progress = shownProgress;
		long position = shownPosition;
		long duration = shownDuration;

		if(refresh) {
			cover = DangoMusicApi.coverOf(shownTrack);
			progress = DangoMusicApi.progress();
			position = DangoMusicApi.positionMs();
			duration = DangoMusicApi.durationMs();

			// 存回字段：下一帧换歌时，快照拿到的就是这一帧真正画出去的内容
			shownCover = cover;
			shownProgress = progress;
			shownPosition = position;
			shownDuration = duration;
		}

		setWidth((int) Math.ceil(CARD_WIDTH));
		setHeight((int) Math.ceil(CARD_HEIGHT));

		// 同 DangoIslandMod：判「位置有没有来源」，而不是判「画过没有」。
		// 否则每次重进游戏都会把 ProfileManager 读回来的右下角坐标覆盖成默认值。
		if(!hasPosition()) {
			// 首次出现时贴到右下角，之后跟随用户在 GuiEditHUD 里拖出来的位置
			ScaledResolution sr = new ScaledResolution(mc);
			setX(Math.round(sr.getScaledWidth() - (CARD_WIDTH * getScale()) - 8F));
			setY(Math.round(sr.getScaledHeight() - (CARD_HEIGHT * getScale()) - 8F));
			placed = true;
		}

		// 整体上浮：隐藏时下沉 APPEAR_RISE，淡入过程里浮回原位。
		// 用 nvg 的 translate 而不是给十几个坐标手工加偏移——卡片里的绘制点太多，
		// 漏掉任何一个（尤其 shadow / outline 这种向外扩的）都会立刻看出错位。
		float rise = (1.0F - appear) * APPEAR_RISE;

		nvg.save();

		try {

			nvg.translate(0F, rise);

			// 阴影没有 alpha 参数（内部就是一圈圈固定 alpha 的描边），不能靠改颜色淡出：
			// 用 strength 重载把圈数按 appear 缩下来，淡出时阴影一起收细直到不画，
			// 否则卡片面已经透明了、底下还留一圈灰边。
			int shadowStrength = Math.round(7F * appear);
			if(shadowStrength > 0) {
				nvg.drawShadow(getX(), getY(), CARD_WIDTH * getScale(), CARD_HEIGHT * getScale(), 12F * getScale(), shadowStrength);
			}

			drawRoundedRect(0F, 0F, CARD_WIDTH, CARD_HEIGHT, 12F, fade(fill, appear));
			nvg.drawOutlineRoundedRect(getX(), getY(), CARD_WIDTH * getScale(), CARD_HEIGHT * getScale(), 12F * getScale(), 1.0F, fade(edge, appear));

			float textX = 10F;

			if(coverSetting.isToggled()) {

				float coverY = (CARD_HEIGHT - COVER_SIZE) / 2F;

				// 封面交叉淡入：旧封面按 (1-t) 淡出、新封面按 t 淡入。
				// 纹理走 NVGPaint 那条路，必须用 drawRoundedTexture 的 alpha 重载，给 Color 调 alpha 无效。
				if(t < 1.0F) {
					drawCoverSlot(nvg, previousCover, dark, subInk, coverY, appear * (1.0F - t));
				}

				drawCoverSlot(nvg, cover, dark, subInk, coverY, appear * t);

				textX = 7F + COVER_SIZE + 9F;
			}

			float rightEdge = CARD_WIDTH - 10F;
			float waveReserve = waveSetting.isToggled() ? 20F : 0F;
			float textMax = Math.max(40F, rightEdge - textX - waveReserve);
			float slide = (1.0F - t) * SWITCH_SLIDE;

			// 文本交叉淡入：旧标题向左滑出、新标题从右侧滑入（位移只有 4px，只给方向感）
			if(t < 1.0F) {
				drawTitleBlock(nvg, previousTitle, previousArtists, textX - slide, textMax, ink, subInk, appear * (1.0F - t));
			}

			drawTitleBlock(nvg, shownTitle, shownArtists, textX + slide, textMax, ink, subInk, appear * t);

			if(waveSetting.isToggled()) {
				// 波形是「现在是否在播」的实时状态，没有旧/新之分，只跟整体出现动画一起淡。
				// 淡出期间（refresh 为 false）按暂停态画，别在消失过程里还跳着。
				boolean playing = refresh && DangoMusicApi.isPlaying();
				drawWave(rightEdge - 18F, 11F, 12F, playing, fade(playing ? ink : subInk, appear));
			}

			if(progressSetting.isToggled()) {

				float barX = textX;
				float barWidth = Math.max(40F, rightEdge - barX);

				// 进度也做交叉：旧曲目的条/时间按 (1-t) 淡出，新曲目的按 t 淡入。
				// 底槽跟着各自的 alpha 画，重叠的 150ms 里两段同位置矩形只会略深一点，看不出来。
				if(t < 1.0F && previousHasTrack) {
					drawProgressBlock(nvg, dark, subInk, barX, barWidth, previousProgress, previousPosition, previousDuration, appear * (1.0F - t));
				}

				// 用 shownHasTrack 而不是播放器当下状态：淡出过程中曲目已经没了，
				// 但进度条要跟着卡片一起淡走，而不是先一步整根消失。
				if(shownHasTrack) {
					drawProgressBlock(nvg, dark, subInk, barX, barWidth, progress, position, duration, appear * t);
				}
			}

		} finally {
			// translate 只在 drawCard 内部生效，必须成对 restore，
			// 否则偏移会漏到后面画的 HUD 模块上（它们共用同一套 nvg 上下文）。
			nvg.restore();
		}
	}

	/**
	 * 画一个封面槽位。
	 *
	 * <p>没有封面时画占位底 + 音符图标，让「旧歌无封面 -&gt; 新歌有封面」也走同一条淡入路径，
	 * 不会出现占位块瞬间消失的空洞。</p>
	 */
	private void drawCoverSlot(NanoVGManager nvg, ResourceLocation cover, boolean dark, Color subInk, float coverY, float alpha) {

		if(alpha <= HIDDEN_EPSILON) {
			return;
		}

		if(cover != null) {
			nvg.drawRoundedTexture(cover, getX() + (7F * getScale()), getY() + (coverY * getScale()), COVER_SIZE * getScale(), COVER_SIZE * getScale(), 10F * getScale(), alpha);
		}else {
			drawRoundedRect(7F, coverY, COVER_SIZE, COVER_SIZE, 10F, fade(dark ? new Color(255, 255, 255, 22) : new Color(20, 30, 44, 18), alpha));
			drawCenteredText(Icon.MUSIC, 7F + (COVER_SIZE / 2F), coverY + 15F, 15F, Fonts.ICON, fade(subInk, alpha));
		}
	}

	private void drawTitleBlock(NanoVGManager nvg, String title, String artists, float textX, float textMax, Color ink, Color subInk, float alpha) {

		if(alpha <= HIDDEN_EPSILON || title == null) {
			return;
		}

		String limitedTitle = nvg.getLimitText(title, 11F, Fonts.MEDIUM, textMax);
		String limitedArtists = nvg.getLimitText(artists == null ? "" : artists, 9F, Fonts.REGULAR, textMax);

		drawText(limitedTitle, textX, 11F, 11F, Fonts.MEDIUM, fade(ink, alpha));
		drawText(limitedArtists, textX, 27F, 9F, Fonts.REGULAR, fade(subInk, alpha));
	}

	private void drawProgressBlock(NanoVGManager nvg, boolean dark, Color subInk, float barX, float barWidth, float progress, long position, long duration, float alpha) {

		if(alpha <= HIDDEN_EPSILON) {
			return;
		}

		drawRoundedRect(barX, 41F, barWidth, 3F, 1.5F, fade(dark ? new Color(255, 255, 255, 30) : new Color(20, 30, 44, 24), alpha));

		float filled = barWidth * clamp01(progress);
		if(filled > 0.5F) {
			// 渐变条走颜色路径，直接把 alpha 压进两个端点色
			nvg.drawGradientRoundedRect(getX() + (barX * getScale()), getY() + (41F * getScale()), filled * getScale(), 3F * getScale(), 1.5F * getScale(),
					fade(ModMenuTheme.primary(), alpha), fade(ModMenuTheme.secondary(), alpha));
		}

		drawText(format(position), barX, 47F, 7.5F, Fonts.REGULAR, fade(subInk, alpha));

		String remain = "-" + format(Math.max(0L, duration - position));
		drawText(remain, barX + barWidth - getTextWidth(remain, 7.5F, Fonts.REGULAR), 47F, 7.5F, Fonts.REGULAR, fade(subInk, alpha));
	}

	private void drawWave(float addX, float addY, float maxHeight, boolean playing, Color color) {

		long now = System.currentTimeMillis();
		float barWidth = 2.2F;
		float gap = 3.0F;

		for(int i = 0; i < 4; i++) {
			double phase = (now / 190.0) + (i * 0.9);
			float factor = playing ? (0.35F + (float) ((Math.sin(phase) + 1.0) * 0.325)) : 0.22F;
			float barHeight = Math.max(1.8F, maxHeight * factor);
			drawRoundedRect(addX + (i * (barWidth + gap)), addY + (maxHeight - barHeight), barWidth, barHeight, barWidth / 2F, color);
		}
	}

	/** 把颜色的 alpha 再乘一个 0~1 系数；动画透明度必须真的落到绘制上，只挪几何是没用的。 */
	private static Color fade(Color color, float alpha) {

		int a = Math.round(color.getAlpha() * clamp01(alpha));

		if(a < 0) {
			a = 0;
		}

		if(a > 255) {
			a = 255;
		}

		return new Color(color.getRed(), color.getGreen(), color.getBlue(), a);
	}

	private static float clamp01(float value) {

		if(value < 0.0F) {
			return 0.0F;
		}

		return value > 1.0F ? 1.0F : value;
	}

	private String format(long ms) {

		long total = ms / 1000L;
		long minutes = total / 60L;
		long seconds = total % 60L;

		return minutes + ":" + (seconds < 10L ? "0" : "") + seconds;
	}
}
