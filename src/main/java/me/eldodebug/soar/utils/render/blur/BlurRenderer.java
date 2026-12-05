package me.eldodebug.soar.utils.render.blur;

import java.io.IOException;

import me.eldodebug.soar.injection.interfaces.IMixinShaderGroup;
import me.eldodebug.soar.logger.SoarLogger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.shader.Shader;
import net.minecraft.client.shader.ShaderGroup;
import net.minecraft.client.shader.ShaderManager;
import net.minecraft.client.shader.ShaderUniform;
import net.minecraft.util.ResourceLocation;

/**
 * 模糊后处理的 GPU 资源与 uniform 下发。
 *
 * <p>只做三件事：建/换 ShaderGroup、把参数写进 uniform、尺寸变了重建绑定。</p>
 *
 * <p>分辨率变化不重新编译 shader——{@code ShaderGroup.createBindFramebuffers} 会按主
 * framebuffer 的新尺寸重建所有交换目标，Shader 对象本身不用换。</p>
 */
public final class BlurRenderer {

	private static final ResourceLocation SHADER = new ResourceLocation("shaders/post/blurArea.json");

	private static ShaderGroup group;

	private static int builtWidth = -1;
	private static int builtHeight = -1;

	/** 已经写进 shader 的值，避免每帧重复下发。 */
	private static float appliedRadius = Float.NaN;
	private static float appliedMaskStart = Float.NaN;
	private static float appliedMaskEnd = Float.NaN;
	private static float appliedMaskStrength = Float.NaN;
	private static boolean appliedMaskInvert;

	/** 建失败过一次就不再每帧重试，避免刷屏。 */
	private static boolean failed;

	private static boolean firstFrameLogged;

	private BlurRenderer() {
	}

	/** 拿到可以立刻执行的 group，拿不到返回 null。 */
	public static ShaderGroup acquire(Minecraft mc) {

		if (group == null) {
			if (failed) {
				return null;
			}
			if (!create(mc)) {
				return null;
			}
		} else if (builtWidth != mc.displayWidth || builtHeight != mc.displayHeight) {
			resize(mc);
		}

		return group;
	}

	private static boolean create(Minecraft mc) {

		try {

			ShaderGroup created = new ShaderGroup(mc.getTextureManager(), mc.getResourceManager(), mc.getFramebuffer(), SHADER);
			created.createBindFramebuffers(mc.displayWidth, mc.displayHeight);

			group = created;
			builtWidth = mc.displayWidth;
			builtHeight = mc.displayHeight;
			appliedRadius = Float.NaN;
			failed = false;

			SoarLogger.info("blur group ready " + builtWidth + "x" + builtHeight);

			return true;

		} catch (IOException | RuntimeException error) {

			failed = true;
			group = null;

			SoarLogger.error("blur group failed: " + error);

			return false;
		}
	}

	private static void resize(Minecraft mc) {

		builtWidth = mc.displayWidth;
		builtHeight = mc.displayHeight;

		try {
			group.createBindFramebuffers(builtWidth, builtHeight);
			// 记一行：分辨率换了以后到底有没有真的重建，只能靠这条日志判断。
			// 不是每帧都打——resize() 只在 builtWidth/Height 与当前显示尺寸不一致时进得来。
			SoarLogger.info("blur group rebuilt " + builtWidth + "x" + builtHeight);
		} catch (RuntimeException error) {
			SoarLogger.error("blur resize failed: " + error);
			dispose();
		}
	}

	/** 把这一帧的参数写进 shader。 */
	public static void applyUniforms() {

		if (group == null) {
			return;
		}

		float radius = BlurController.getRadius();
		float maskStart = BlurController.getMaskStart();
		float maskEnd = BlurController.getMaskEnd();
		float maskStrength = BlurController.getMaskStrength();
		boolean maskInvert = BlurController.isMaskInverted();

		if (radius == appliedRadius && maskStart == appliedMaskStart && maskEnd == appliedMaskEnd
				&& maskStrength == appliedMaskStrength && maskInvert == appliedMaskInvert) {
			return;
		}

		appliedRadius = radius;
		appliedMaskStart = maskStart;
		appliedMaskEnd = maskEnd;
		appliedMaskStrength = maskStrength;
		appliedMaskInvert = maskInvert;

		for (Shader shader : ((IMixinShaderGroup) group).getListShaders()) {

			ShaderManager manager = shader.getShaderManager();

			if (manager == null) {
				continue;
			}

			ShaderUniform radiusUniform = manager.getShaderUniform("Radius");

			if (radiusUniform != null) {
				radiusUniform.set(radius);
			}

			ShaderUniform maskUniform = manager.getShaderUniform("MaskY");

			if (maskUniform != null) {
				maskUniform.set(maskStart, maskEnd);
			}

			ShaderUniform strengthUniform = manager.getShaderUniform("MaskStrength");

			if (strengthUniform != null) {
				strengthUniform.set(maskStrength);
			}

			ShaderUniform invertUniform = manager.getShaderUniform("MaskInvert");

			if (invertUniform != null) {
				invertUniform.set(maskInvert ? 1.0F : 0.0F);
			}
		}
	}

	public static void logFirstFrame(Minecraft mc) {

		if (firstFrameLogged) {
			return;
		}

		firstFrameLogged = true;

		SoarLogger.info("blur first frame, radius=" + BlurController.getRadius()
				+ " mask=" + BlurController.getMaskStrength()
				+ " screen=" + (mc.currentScreen == null ? "null" : mc.currentScreen.getClass().getSimpleName()));
	}

	/** 释放显存。关模组、重新加载资源、退出世界都走这里。 */
	public static void dispose() {

		if (group != null) {
			try {
				group.deleteShaderGroup();
			} catch (RuntimeException error) {
				SoarLogger.error("blur dispose failed: " + error);
			}
		}

		group = null;
		builtWidth = -1;
		builtHeight = -1;
		appliedRadius = Float.NaN;
		firstFrameLogged = false;
	}

	/** 资源重载后旧 program 已经失效，扔掉重建。 */
	public static void reload() {
		dispose();
		failed = false;
	}
}