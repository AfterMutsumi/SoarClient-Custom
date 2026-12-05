package me.eldodebug.soar.debug;

/**
 * 粒子视锥裁剪的计数。
 *
 * <p>只服务于无人值守的验收流程（-Dsoar.uicapture=true）。裁剪本身没有日志，
 * 光看「游戏没崩」无法区分「注入生效」和「注入静默失败」，所以把测试数/裁掉数
 * 记成计数器，由 {@link UiCapture} 在序列里打出来。正常游玩时只是几次自增。</p>
 */
public class ParticleCullStats {

	/** 本帧进入视锥测试的粒子数。裁剪关闭时保持 0。 */
	public static int tested;

	/** 本帧被判在视锥外、跳过渲染的粒子数。 */
	public static int culled;

	/** 自上次 {@link #resetTotals()} 以来的累计值，跨帧保留。 */
	public static int totalTested;
	public static int totalCulled;

	/** 每帧 renderParticles 开头调用，只清帧计数。 */
	public static void reset() {
		tested = 0;
		culled = 0;
	}

	public static void resetTotals() {
		totalTested = 0;
		totalCulled = 0;
		tested = 0;
		culled = 0;
	}
}
