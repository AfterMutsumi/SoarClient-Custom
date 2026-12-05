package me.eldodebug.soar.utils.render;

import org.lwjgl.opengl.GL11;

import me.eldodebug.soar.management.event.impl.EventShader;
import me.eldodebug.soar.logger.SoarLogger;
import me.eldodebug.soar.utils.render.blur.BlurController;
import me.eldodebug.soar.utils.render.blur.BlurRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.shader.ShaderGroup;

/**
 * 磨砂对外的唯一入口。
 *
 * <p>界面只跟这个薄壳打交道：{@code drawBlurScreen} 喊一帧「要糊」，
 * {@code setFrostMask} / {@code setFrostInvert} 给纵向渐变参数。
 * 真正干活的分在 {@link BlurController}（状态）与 {@link BlurRenderer}（GPU）。</p>
 */
public class BlurUtils {

	/** 记录过一次的错误码，同码只报一次，避免刷屏。 */
	private static final java.util.Set<Integer> reportedGlErrors = new java.util.HashSet<Integer>();

	/**
	 * 每帧由后处理注入点调一次：推进帧号，并把队列里挂着的 GL 错误取干净。
	 *
	 * <p>为什么要取：GL 的错误队列是全局的，某处留下一个 GL_INVALID_OPERATION，
	 * 要等别处调 {@code Util.checkGLError} 才炸，炸出来的是别人的名字，很难查
	 * （典型现场：VSync 的 setSwapInterval 在某些驱动上抛错，最后算到纹理上传头上）。</p>
	 *
	 * <p>为什么不能只取一个：错误是累积的，只取一个会让下一个错误继续挂着，
	 * 换个地方炸。所以仍然取空，但每次取到都记一条日志——以前是静默清掉，
	 * 等于把证据一起扔了。</p>
	 */
	public static void onFrameStart() {

		BlurController.newFrame();

		int guard = 0;

		while (true) {

			int error = GL11.glGetError();

			if (error == GL11.GL_NO_ERROR) {
				break;
			}

			if (reportedGlErrors.add(error)) {
				SoarLogger.warn("gl error " + error + " (" + glErrorName(error) + ") drained at frame start");
			}

			if (++guard > 16) {
				break;
			}
		}
	}

	private static String glErrorName(int error) {

		switch (error) {
		case GL11.GL_INVALID_ENUM:
			return "GL_INVALID_ENUM";
		case GL11.GL_INVALID_VALUE:
			return "GL_INVALID_VALUE";
		case GL11.GL_INVALID_OPERATION:
			return "GL_INVALID_OPERATION";
		case GL11.GL_STACK_OVERFLOW:
			return "GL_STACK_OVERFLOW";
		case GL11.GL_STACK_UNDERFLOW:
			return "GL_STACK_UNDERFLOW";
		case GL11.GL_OUT_OF_MEMORY:
			return "GL_OUT_OF_MEMORY";
		default:
			return "unknown";
		}
	}

	/**
	 * 画界面时调用：记下这一帧要糊。
	 *
	 * @param radius 模糊半径（像素），小于等于 0 表示这一帧不要糊
	 */
	public static void drawBlurScreen(float radius) {
		BlurController.request(radius);
	}

	/** 纵向渐变：从 from 到 to，模糊由强转弱。strength 为 0 表示整屏均匀。 */
	public static void setFrostMask(float from, float to, float strength) {
		BlurController.setMask(from, to, strength);
	}

	public static void clearFrostMask() {
		BlurController.clearMask();
	}

	public static void setFrostInvert(boolean invert) {
		BlurController.setInvert(invert);
	}

	/** 后处理链每帧到这里取一次要跑的 group。 */
	public static void appendShader(EventShader event) {

		if (!BlurController.hasRequest()) {
			return;
		}

		Minecraft mc = Minecraft.getMinecraft();

		// 界面一关就立刻停，不等时间窗过期。
		if (mc.currentScreen == null) {
			return;
		}

		ShaderGroup blurGroup = BlurRenderer.acquire(mc);

		if (blurGroup == null) {
			return;
		}

		BlurRenderer.applyUniforms();
		BlurRenderer.logFirstFrame(mc);

		event.getGroups().add(blurGroup);
	}

	/** 模组关掉 / 界面全部退出时释放显存。 */
	public static void dispose() {
		BlurController.reset();
		BlurRenderer.dispose();
	}

	/** 资源重载后调用。 */
	public static void reload() {
		BlurController.reset();
		BlurRenderer.reload();
	}
}