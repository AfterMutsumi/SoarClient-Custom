package me.eldodebug.soar.integration.dango;

import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL20;

/**
 * 把 GlStateManager 的 cap 缓存与真实 GL 状态重新对齐到 dango 想用的基线。
 *
 * <p>为什么需要这个类：1.8.9 的 {@code GlStateManager$BooleanState.setState(boolean)} 字节码是
 *
 * <pre>
 *   0: iload_1
 *   1: aload_0
 *   2: getfield currentState
 *   5: if_icmpeq 34      // 目标值 == 缓存值 就直接 return
 * </pre>
 *
 * 也就是说：<b>缓存认为状态已经是目标值时，它一条 GL 指令都不会发</b>。
 *
 * <p>dango 自己在渲染入口大量使用 raw GL（{@code GL11.glEnable/glDisable}），这些调用绕过了
 * GlStateManager，真实状态被改了但缓存没变。之后 dango 内部的 {@code LegacyGfx} /
 * {@code LegacyHud} / {@code LegacyText} 只要走 GlStateManager 去 enable 什么东西，
 * 就会因为「缓存已经是 true」而静默失效 —— 表现就是半透明面板退化成不透明实心块（整片白）、
 * 或者纹理没被启用导致采样到纯白。
 *
 * <p>别的客户端（vape / Meowlist 之类）注入进来之后，这种分叉是必然发生的：
 * 它们同样用 raw GL 渲染 ESP / 贴图透视，改完不还原，也不管 GlStateManager 的缓存。
 *
 * <p>修法：<b>成对翻转</b>。先设到目标值的反面，再设到目标值 —— 两次调用里至少有一次
 * 目标值与缓存不等，于是真的发出 GL 指令，缓存和真实状态一起收敛到目标值。
 * 比「raw glEnable + 事后 GlStateManager 还原」稳，因为后者的还原那一步可能被缓存吞掉。
 *
 * <p>这个方法只碰 <b>cap 开关</b>，不碰 FBO / viewport / scissor box / colorMask /
 * depthMask / client-state / activeTexture 缓存 / 矩阵栈。上一版把那些也一起重置，
 * 结果把玻璃后处理的离屏目标打乱，dango 界面整个消失 —— 所以这里刻意收窄到最小面。
 */
public final class DangoGlCaps {

    private DangoGlCaps() {
    }

    /**
     * 对齐到 {@code GlassRenderContext.begin()} / {@code LegacyGfx.guarded()} 想要的基线：
     * 混合开、纹理开、深度关、剔除关、alpha 测试关、光照关、雾关。
     *
     * <p>注意调用时机：必须放在 dango 自己拍完 {@code GlStateSnapshot} <b>之后</b>。
     * 它会把状态推到一个固定基线，放在快照之前的话，快照记下的就是基线，
     * 收尾 restore 时还原不回调用方原本的状态，出去之后原版界面会继承 dango 的基线。
     */
    public static void sync() {

        // dango 全程走 glBegin/glVertex2f 固定管线，留着 program 会污染顶点处理
        GL20.glUseProgram(0);

        flipBlend(true);
        flipTexture2D(true);
        flipDepth(false);
        flipCull(false);
        flipAlpha(false);
        flipLighting(false);
        flipFog(false);
    }

    /**
     * {@code LegacyHud.begin()} 专用：只对齐 {@code prepareTextState$DangoMusic()}
     * 实际会碰的那四个 cap（混合、纹理、光照、雾），不多关深度 / 剔除 / alpha 测试。
     *
     * <p>这样在行为上和 dango 原本的意图是 1:1 的，只是把「靠缓存、可能被吞掉」换成
     * 「强制真发指令」，不会额外泄漏任何状态给后续的原版渲染。
     */
    public static void syncText() {

        flipBlend(true);
        flipTexture2D(true);
        flipLighting(false);
        flipFog(false);
    }

    /**
     * {@code LegacyText.beginScreen()} 专用：它在方法体里自己已经 raw 关了
     * alpha/深度/光照/雾/剔除，也自己 raw 开了混合和纹理，所以这里只补最关键的
     * 混合 + 纹理两项 —— 这两项决定「半透明面板是不是变成实心白块」。
     */
    public static void syncScreen() {

        flipBlend(true);
        flipTexture2D(true);
    }

    // ---- 成对翻转 ------------------------------------------------
    //
    // 先设到 !on（此时缓存若已等于 !on 就什么都不发，无所谓 —— 因为下一步 on 一定
    // 与缓存不等，必然会发真指令），再设到 on。净效果：
    // 真实状态 == on，GlStateManager 缓存 == on，两者一致。

    private static void flipBlend(boolean on) {
        if (on) {
            GlStateManager.disableBlend();
            GlStateManager.enableBlend();
        } else {
            GlStateManager.enableBlend();
            GlStateManager.disableBlend();
        }
    }

    private static void flipTexture2D(boolean on) {
        if (on) {
            GlStateManager.disableTexture2D();
            GlStateManager.enableTexture2D();
        } else {
            GlStateManager.enableTexture2D();
            GlStateManager.disableTexture2D();
        }
    }

    private static void flipDepth(boolean on) {
        if (on) {
            GlStateManager.disableDepth();
            GlStateManager.enableDepth();
        } else {
            GlStateManager.enableDepth();
            GlStateManager.disableDepth();
        }
    }

    private static void flipCull(boolean on) {
        if (on) {
            GlStateManager.disableCull();
            GlStateManager.enableCull();
        } else {
            GlStateManager.enableCull();
            GlStateManager.disableCull();
        }
    }

    private static void flipAlpha(boolean on) {
        if (on) {
            GlStateManager.disableAlpha();
            GlStateManager.enableAlpha();
        } else {
            GlStateManager.enableAlpha();
            GlStateManager.disableAlpha();
        }
    }

    private static void flipLighting(boolean on) {
        if (on) {
            GlStateManager.disableLighting();
            GlStateManager.enableLighting();
        } else {
            GlStateManager.enableLighting();
            GlStateManager.disableLighting();
        }
    }

    private static void flipFog(boolean on) {
        if (on) {
            GlStateManager.disableFog();
            GlStateManager.enableFog();
        } else {
            GlStateManager.enableFog();
            GlStateManager.disableFog();
        }
    }
}
