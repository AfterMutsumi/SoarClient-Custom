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
 * 屏幕顶部那颗「网易云岛」——DangoMusic 胶囊在 Soar 侧的重画版本。
 *
 * <p>为什么不在 Dango 那套 canvas 上修：胶囊的玻璃来自 {@code glass.frag}，
 * 整个 shader 里没有任何轮廓描边，只有 {@code rim = 1-smoothstep(0,1.4,-d)}
 * 乘一个 0.30 的 highlight，边缘亮度增量不到 0.33；在浅色天空上胶囊面与
 * 背后被磨砂糊开的背景只差十几个灰度，于是读成「只剩一圈过渡动画、没有背景」。
 * 换成 Soar 的 NanoVG 直接画一块实心白面 + 一圈 1px 描边，颜色与背景的
 * 色差由我们自己决定，浅色场景也有实体。</p>
 *
 * <p>同时这也是「岛可自选开关」的落点：本模块出现在 Soar 的 HUD 模块列表里，
 * 关掉它就不会画；开启时顺手把 Dango 自己那颗 DynamicIsland 关掉，避免两套胶囊重叠，
 * 关掉本模块时再把它还原，用户仍然可以选择用 Dango 原生那颗。</p>
 *
 * <p><b>动画</b>：胶囊永远在画（没有曲目时显示「没有正在播放」），所以这里不做整块显隐，
 * 只做内容切换的交叉淡入：曲目变了就重播一次 0-&gt;1 的过渡，旧内容按 (1-t) 淡出、
 * 新内容按 t 淡入，胶囊宽度同时在这两个宽度之间插值——否则标题长短不同的两首歌之间，
 * 盒子会在一帧里突然变宽/变窄。</p>
 */
public class DangoIslandMod extends HUDMod {

	/** Dango 原生胶囊的类名（{@code Module.getClass().getSimpleName()}）。 */
	private static final String DANGO_MODULE = "DynamicIslandModule";

	private BooleanSetting coverSetting = new BooleanSetting(TranslateText.DANGO_COVER, this, true);
	private BooleanSetting waveSetting = new BooleanSetting(TranslateText.DANGO_WAVE, this, true);

	private static boolean suppressed;
	private static boolean toggledOnce;
	private static boolean loggedMissing;
	private boolean placed;

	// ---- 动画参数 ----

	/** 换歌交叉淡入：0 = 只有旧内容，1 = 只有新内容。 */
	private final SimpleAnimation switchAnimation = new SimpleAnimation(1.0F);

	/**
	 * 28 是 SimpleAnimation 内部上限：约 130ms 走到 0.95、150ms 饱和，
	 * 观感就是需求要的 120~160ms 交叉淡入；再慢就能看出「两层字叠着」的中间态。
	 */
	private static final float SWITCH_SPEED = 28.0F;
	/** 超过这个间隔没渲染过（模块被关、Dango 掉线）就先补一次时间基准，理由见 {@link #tick}。 */
	private static final long STALL_MS = 250L;
	/** 旧标题向上滑、新标题从下方滑入的距离；胶囊只有 26px 高，再大就越界了。 */
	private static final float SWITCH_SLIDE = 2.5F;
	/** 小于这个透明度就不画，省掉一堆可见度为零的图元。 */
	private static final float HIDDEN_EPSILON = 0.004F;

	private static final float TEXT_SIZE = 10.5F;
	private static final float TEXT_LIMIT = 170F;
	private static final float COVER_SIZE = 20F;
	private static final float HEIGHT = 26F;
	private static final float WAVE_WIDTH = 22F;

	/** 无曲目时的 key（真实曲目的 key 一定带分隔符，不会撞上）。 */
	private static final String KEY_NONE = "";

	/** 上一次的曲目 key，用来判断「换歌」。 */
	private String lastKey;

	/** 上次驱动动画的时刻，只用于识别长时间没渲染的空档。 */
	private long lastTickMs;

	// ---- 上一帧画出去的内容（交叉淡入时当「旧内容」用）----
	private String previousText;
	private ResourceLocation previousCover;
	private float previousTextWidth;

	// ---- 本帧内容 ----
	private String shownText;
	private ResourceLocation shownCover;
	private float shownTextWidth;

	public DangoIslandMod() {
		super(TranslateText.DANGO_ISLAND, TranslateText.DANGO_ISLAND_DESCRIPTION);
		// 默认开着：用户升级后立刻就能看到修好的胶囊，不想要就在 HUD 列表里关掉
		this.setToggled(true);
	}

	@Override
	public void onEnable() {
		super.onEnable();
		toggledOnce = true;
	}

	@Override
	public void onDisable() {
		super.onDisable();
		// 关掉本模块**不再**把 Dango 原生胶囊还回去。
		//
		// 以前这里会 setModuleEnabled(DANGO_MODULE, true)，本意是「Soar 关了就退回 Dango 原生，
		// 屏幕上不会两个都没有」。但用户的实际感受是：在 Soar 这边关掉网易云岛之后，
		// Dango 那颗原生的岛又冒出来了 —— 看起来像开关没生效，还得再进 Dango 的设置里关一遍。
		// 所以现在关掉就是真的关掉：两边都不画。想用 Dango 原生那颗，去 Dango 自己的设置里开。
	}	

	@EventTarget
	public void onRender2D(EventRender2D event) {

		if(!DangoMusicApi.isAvailable()) {
			if(!loggedMissing) {
				loggedMissing = true;
			}
			return;
		}

		if(!suppressed) {
			// 只在用户确实开了这个 HUD 时才顶掉 Dango 原生的那颗
			// 首帧时 DangoMusic 可能还没 start，必须看返回值，否则两颗胶囊叠在一起
			if(DangoMusicApi.setModuleEnabled(DANGO_MODULE, false)) {
				suppressed = true;
			}
		}

		NanoVGManager nvg = Soar.getInstance().getNanoVGManager();
		nvg.setupAndDraw(() -> drawIsland(nvg));
	}

	private void drawIsland(NanoVGManager nvg) {

		Object track = DangoMusicApi.current();
		boolean hasTrack = track != null;

		// 文本与宽度的测量必须留在 NanoVG 帧内（和改动前一致）：getLimitText / getTextWidth
		// 走的是 nvgTextBounds，依赖帧内的字体图集状态。
		String title = hasTrack ? DangoMusicApi.nameOf(track) : TranslateText.NOTHING_IS_PLAYING.getText();
		String limited = nvg.getLimitText(title == null ? "" : title, TEXT_SIZE, Fonts.MEDIUM, TEXT_LIMIT);
		float textWidth = getTextWidth(limited, TEXT_SIZE, Fonts.MEDIUM);

		// 换歌判定：曲名 + 歌手。无曲目 <-> 有曲目 也是一次 key 变化，同样走交叉淡入，
		// 这样「没有正在播放」和第一首歌之间也不会再硬切。
		String key = keyOf(track);

		if(lastKey == null || !key.equals(lastKey)) {

			// 换歌这一刻，shown* 里还是上一帧真正画出去的内容——原样搬进 previous* 当「旧层」。
			// 只在 key 变化时搬，淡入淡出期间 previous* 保持不变，旧层才不会中途被换成新内容。
			if(lastKey != null) {
				previousText = shownText;
				previousCover = shownCover;
				previousTextWidth = shownTextWidth;
				switchAnimation.setValue(0.0F);
			}else {
				// 首帧没有旧内容可淡出，直接把过渡拉满
				switchAnimation.setValue(1.0F);
			}

			lastKey = key;
		}

		tick(switchAnimation, 1.0F, SWITCH_SPEED);
		float t = switchAnimation.getValue();

		boolean dark = ModMenuTheme.isDark();
		Color fill = dark ? new Color(26, 28, 34, 236) : new Color(255, 255, 255, 238);
		Color ink = dark ? new Color(246, 248, 250) : new Color(24, 26, 30);
		Color edge = dark ? new Color(255, 255, 255, 34) : new Color(20, 30, 44, 30);

		float coverBlock = coverSetting.isToggled() ? COVER_SIZE + 6F : 0F;
		float waveBlock = waveSetting.isToggled() ? 10F + WAVE_WIDTH : 0F;

		// 胶囊宽度跟着文本宽度走。换歌时在「旧宽度 -> 新宽度」之间插值，
		// 否则标题长短不同的两首歌之间，盒子会在一帧里突然变宽/变窄。
		float width = 6F + coverBlock + textWidth + waveBlock + 10F;

		if(t < 1.0F) {
			float previousWidth = 6F + coverBlock + previousTextWidth + waveBlock + 10F;
			width = previousWidth + ((width - previousWidth) * t);
		}

		setWidth((int) Math.ceil(width));
		setHeight((int) Math.ceil(HEIGHT));

		// 只有「位置真的没有来源」时才落默认位置。
		// 原来这里看的是本地 placed 布尔，它只表示「画过没有」，不表示「profile 里有没有坐标」——
		// 于是每次重进游戏都会先把 ProfileManager.load() 读回来的坐标覆盖成顶部居中。
		// 现在问 HUDMod.hasPosition()：拖动过、或从 profile 读回过，就不再动它。
		if(!hasPosition()) {
			// 首次出现时贴到顶部正中央（原版悬浮岛的位置），之后用户拖动就记住新位置
			ScaledResolution sr = new ScaledResolution(mc);
			setX(Math.round((sr.getScaledWidth() - (width * getScale())) / 2F));
			setY(4);
			placed = true;
		}

		float radius = HEIGHT / 2F;

		// 实心面 + 一圈描边：这是「胶囊没有背景」的正解，不依赖 backdrop 纹理
		nvg.drawShadow(getX(), getY(), width * getScale(), HEIGHT * getScale(), radius * getScale());
		drawRoundedRect(0F, 0F, width, HEIGHT, radius, fill);
		nvg.drawOutlineRoundedRect(getX(), getY(), width * getScale(), HEIGHT * getScale(), radius * getScale(), 1.0F, edge);

		float cursorX = 6F;
		float coverY = (HEIGHT - COVER_SIZE) / 2F;
		float textY = (HEIGHT - TEXT_SIZE) / 2F;
		float slide = (1.0F - t) * SWITCH_SLIDE;

		ResourceLocation cover = hasTrack ? DangoMusicApi.coverOf(track) : null;

		if(coverSetting.isToggled()) {

			// 封面交叉淡入：纹理走 NVGPaint 那条路，必须用 drawRoundedTexture 的 alpha 重载，
			// 给 Color 调 alpha 对纹理无效。
			if(t < 1.0F) {
				drawCoverSlot(nvg, previousCover, ink, cursorX, coverY, 1.0F - t);
			}

			drawCoverSlot(nvg, cover, ink, cursorX, coverY, t);

			cursorX += COVER_SIZE + 6F;
		}

		// 文本交叉淡入 + 轻微纵向位移：旧标题向上滑出、新标题从下方滑入，
		// 让「换歌」有方向感，而不是两层字在原地叠着换透明度。
		if(t < 1.0F) {
			drawText(previousText == null ? "" : previousText, cursorX, textY - slide, TEXT_SIZE, Fonts.MEDIUM, fade(ink, 1.0F - t));
		}

		drawText(limited, cursorX, textY + slide, TEXT_SIZE, Fonts.MEDIUM, fade(ink, t));

		if(waveSetting.isToggled()) {
			// 波形是「现在是否在播」的实时状态，不属于旧/新内容，不参与交叉淡入；
			// 无曲目时 isPlaying() 本来就是 false，会自动落到静息高度
			float waveX = cursorX + textWidth + 10F;
			boolean playing = DangoMusicApi.isPlaying();
			drawWave(waveX, (HEIGHT - 12F) / 2F, 12F, playing, ink);
		}

		// 存下本帧真正画出去的内容：下一次 key 变化时，它们会被搬进 previous* 当旧层
		shownText = limited;
		shownCover = cover;
		shownTextWidth = textWidth;
	}

	/**
	 * 驱动一次动画，并处理「很久没渲染过」这个坑。
	 *
	 * <p>{@link SimpleAnimation} 用「距上次调用的毫秒数」当步长。模块关掉一阵、或 Dango 没绑上
	 * 之后再回来，第一次调用拿到的 delta 会非常大，动画一步跳到终点——重新看到胶囊时就没有
	 * 淡入，内容直接硬切。空档超过 {@link #STALL_MS} 时先用「目标 = 当前值」调一次：
	 * 差值为 0 时步长也是 0，值不变，只把内部 lastMS 刷新到当下。</p>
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
	 * <p>不用对象引用判断：Dango 的 {@code getCurrent()} 是反射取回的 Kotlin 对象，
	 * 同一个逻辑曲目不保证每次都是同一实例，引用比较会把「同一首歌」误判成换歌而反复闪。
	 * 曲名 + 歌手足以区分换歌；同一首歌重播本来也没有视觉变化需要过渡。</p>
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

	private void drawCoverSlot(NanoVGManager nvg, ResourceLocation cover, Color ink, float cursorX, float coverY, float alpha) {

		if(alpha <= HIDDEN_EPSILON) {
			return;
		}

		if(cover != null) {
			nvg.drawRoundedTexture(cover, getX() + (cursorX * getScale()), getY() + (coverY * getScale()), COVER_SIZE * getScale(), COVER_SIZE * getScale(), (COVER_SIZE / 2F) * getScale(), alpha);
		}else {
			// 没有封面时的占位块也按同一个 alpha 淡，避免「有封面 -> 无封面」时占位块凭空跳出
			drawRoundedRect(cursorX, coverY, COVER_SIZE, COVER_SIZE, COVER_SIZE / 2F, fade(new Color(0, 0, 0, 28), alpha));
			drawCenteredText(Icon.MUSIC, cursorX + (COVER_SIZE / 2F), coverY + 4F, 11F, Fonts.ICON, fade(ink, alpha));
		}
	}

	private void drawWave(float addX, float addY, float maxHeight, boolean playing, Color color) {

		long now = System.currentTimeMillis();
		float barWidth = 2.5F;
		float gap = 3.0F;

		for(int i = 0; i < 5; i++) {
			double phase = (now / 190.0) + (i * 0.85);
			float factor = playing ? (0.35F + (float) ((Math.sin(phase) + 1.0) * 0.325)) : 0.22F;
			float barHeight = Math.max(2.0F, maxHeight * factor);
			float offset = maxHeight - barHeight;
			drawRoundedRect(addX + (i * (barWidth + gap)), addY + offset, barWidth, barHeight, barWidth / 2F, color);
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
}
