package me.eldodebug.soar.utils.render.blur;

/**
 * 每帧的模糊请求状态。
 *
 * <p>界面在 drawScreen 里喊一句「这一帧要糊」，后处理链在下一帧开头取用——两边的先后
 * 顺序天然错开一帧，视觉上无感，但界面一关就能立刻停。</p>
 *
 * <p>这里只存状态，不碰任何 OpenGL。</p>
 */
public final class BlurController {

	/** 半径上限，和界面滑条的上限保持一致。 */
	public static final float MAX_RADIUS = 40.0F;

	/** 后处理链每帧开头加一。请求只在「本帧」和「上一帧」有效。 */
	private static long frame;

	private static long requestFrame = Long.MIN_VALUE;

	private static float radius;

	/** 本帧调用方设置、由 request 一次性收下的遮罩参数。 */
	private static float pendingMaskStart;
	private static float pendingMaskEnd;
	private static float pendingMaskStrength;
	private static boolean pendingMaskInvert;

	/** request 收下的、供后处理实际使用的遮罩参数。 */
	private static float maskStart;
	private static float maskEnd;
	private static float maskStrength;
	private static boolean maskInvert;

	private BlurController() {
	}

	/** 由后处理注入点每帧调一次。 */
	public static void newFrame() {
		frame++;
	}

	public static long getFrame() {
		return frame;
	}

	/**
	 * 界面喊一帧「要糊」。
	 *
	 * @param radius 模糊半径（像素），小于等于 0 表示这一帧不要糊
	 */
	public static void request(float radius) {

		if (radius <= 0.01F) {
			requestFrame = Long.MIN_VALUE;
			pendingMaskStrength = 0.0F;
			return;
		}

		BlurController.radius = radius > MAX_RADIUS ? MAX_RADIUS : radius;

		maskStart = pendingMaskStart;
		maskEnd = pendingMaskEnd;
		maskStrength = pendingMaskStrength;
		maskInvert = pendingMaskInvert;

		pendingMaskStrength = 0.0F;

		requestFrame = frame;
	}

	/**
	 * 设置纵向遮罩：从屏幕 top 到 bottom，模糊由强转弱。
	 *
	 * @param from     起始位置，0 = 屏幕顶部，1 = 屏幕底部
	 * @param to       结束位置
	 * @param strength 0 表示不启用（整屏均匀模糊）
	 */
	public static void setMask(float from, float to, float strength) {
		pendingMaskStart = clamp01(from);
		pendingMaskEnd = clamp01(to);
		pendingMaskStrength = strength < 0.0F ? 0.0F : (strength > 1.0F ? 1.0F : strength);
	}

	public static void clearMask() {
		pendingMaskStrength = 0.0F;
	}

	public static void setInvert(boolean invert) {
		pendingMaskInvert = invert;
	}

	/** 后处理链这一帧该不该跑。 */
	public static boolean hasRequest() {
		return requestFrame != Long.MIN_VALUE && frame - requestFrame <= 1L;
	}

	/** 彻底清空（关模组 / 重新加载资源时用）。 */
	public static void reset() {
		requestFrame = Long.MIN_VALUE;
		radius = 0.0F;
		pendingMaskStrength = 0.0F;
		maskStrength = 0.0F;
	}

	public static float getRadius() {
		return radius;
	}

	public static float getMaskStart() {
		return maskStart;
	}

	public static float getMaskEnd() {
		return maskEnd;
	}

	public static float getMaskStrength() {
		return maskStrength;
	}

	public static boolean isMaskInverted() {
		return maskInvert;
	}

	private static float clamp01(float value) {
		if (value < 0.0F) {
			return 0.0F;
		}
		if (value > 1.0F) {
			return 1.0F;
		}
		return value;
	}
}