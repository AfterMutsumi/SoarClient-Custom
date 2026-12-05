package me.eldodebug.soar.integration.dango;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import org.lwjgl.opengl.GL11;

/**
 * 给 dango 的 CJK 字形图集加一个容量上限。
 *
 * <p><b>为什么需要这个类</b>：{@code me.sorihiko.dango.font.CjkFont} 是动态烘字体的，
 * 每个汉字第一次出现时用 {@code java.awt.Font} 渲染成一张小位图，塞进一张 1024x1024 的
 * 图集页；当前页塞满了就 {@code newPage()} 再开一张。问题在于：</p>
 *
 * <ul>
 *   <li>{@code pages}（{@code ArrayList<Integer>}，每项是一个 GL 纹理 id）没有上限</li>
 *   <li>{@code dirty}（{@code ArrayList<Boolean>}）跟着一起长</li>
 *   <li>{@code glyphs}（{@code HashMap<Integer, Glyph>}）只增不减</li>
 * </ul>
 *
 * <p>每一页是 1024×1024 RGBA = <b>4MB 显存</b>。歌词是逐字蹦出来的（WordPop / TextFlash
 * 这些特效），一首歌几百个不同汉字，连着听几小时就能堆出几十页。到某个点
 * {@code glGenTextures()} 返回 0（显存耗尽），{@code glTexImage2D} 静默失败，
 * 于是 {@code pages.add(0)}，之后所有 {@code bindPage(0)} 都绑到纹理 0 上 ——
 * 在 OpenGL 里纹理 0 表示「未启用纹理」，采样结果是<b>纯白</b>。
 * 这就是用户反馈的「用久了 dango 界面变成纯白」。</p>
 *
 * <p><b>为什么做成反射而不是改 CjkFont 源码</b>：CjkFont 是第三方作品的反编译产物，
 * 我们没有它的 Kotlin 源码，只能对字节码打补丁。这里用反射读写它的私有静态字段，
 * 在 {@code newPage()} 入口由 ASM 注入调用，避免整体替换那个 20KB 的类。</p>
 *
 * <p><b>淘汰策略</b>：页数达到 {@link #MAX_PAGES} 时，把<b>所有</b>页纹理删掉、
 * 清空 {@code glyphs}/{@code pages}/{@code dirty}、把 {@code px}/{@code py}/{@code rowH}
 * 归零，然后让 {@code newPage()} 照常开一张新的第 0 页。所有字形会在后续帧里按需重烘
 * —— 代价是那一瞬间掉几帧，换来的是显存恒定在 {@code MAX_PAGES × 4MB}。</p>
 *
 * <p>不选 LRU 是因为每条 {@code Glyph} 只存 UV，不持有页引用；按页淘汰之后仍然活着
 * 的字形会指向已删除的纹理，必须整体重建才能保证一致。整体清空只有一帧的代价，
 * 逻辑也简单到不会出错。</p>
 */
public final class DangoFontCache {

    /**
     * 图集页数上限。<b>6 页 = 24MB 显存</b>。
     *
     * <p>取 6 的理由：一个 1024×1024 页面在常见字号（每字 40~60px 见方）下能放下
     * 约 200~300 个汉字，6 页够覆盖 1000+ 个不同汉字 —— 远超一首歌不重复的字数，
     * 也远超界面文案的字数。真到 6 页说明确实是长期累积，该清了。</p>
     */
    private static final int MAX_PAGES = 6;

    /** 一旦反射失败就永久跳过，不要在渲染线程上每帧抛异常。 */
    private static boolean disabled;

    private DangoFontCache() {
    }

    /**
     * 由 ASM 注入到 {@code CjkFont.newPage()V} 的第一条指令。
     *
     * <p>签名与返回值刻意做成 {@code ()V}：注入时不需要考虑栈上已有的内容，
     * 也不需要 {@code COMPUTE_FRAMES}。</p>
     */
    public static void limit() {

        if (disabled) {
            return;
        }

        try {

            Class<?> cjkFont = Class.forName("me.sorihiko.dango.font.CjkFont", true,
                    DangoFontCache.class.getClassLoader());

            Field pagesField = cjkFont.getDeclaredField("pages");
            pagesField.setAccessible(true);
            Object pagesValue = pagesField.get(null);

            if (!(pagesValue instanceof List)) {
                disabled = true;
                return;
            }

            List<?> pages = (List<?>) pagesValue;

            if (pages.size() < MAX_PAGES) {
                return;
            }

            // ── 到这里才真正淘汰 ──
            // 先把纹理删掉：每页一张 1024x1024，漏删一张就白省 4MB。
            for (Object page : pages) {

                if (page instanceof Number) {

                    int texture = ((Number) page).intValue();

                    if (texture > 0) {
                        GL11.glDeleteTextures(texture);
                    }
                }
            }

            pages.clear();

            clearList(cjkFont, "dirty");
            clearMap(cjkFont, "glyphs");

            setInt(cjkFont, "px", 4);
            setInt(cjkFont, "py", 4);
            setInt(cjkFont, "rowH", 0);

        } catch (Throwable t) {
            // 反射拿不到字段（dango 换了版本、字段改名、混淆了）就永久关掉这个补丁。
            // 宁可回到「没有上限」的老行为，也不能让渲染线程每帧抛一次异常。
            disabled = true;
        }
    }

    private static void clearList(Class<?> owner, String name) throws Exception {

        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        Object value = field.get(null);

        if (value instanceof List) {
            ((List<?>) value).clear();
        }
    }

    private static void clearMap(Class<?> owner, String name) throws Exception {

        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        Object value = field.get(null);

        if (value instanceof Map) {
            ((Map<?, ?>) value).clear();
        }
    }

    private static void setInt(Class<?> owner, String name, int value) throws Exception {

        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.setInt(null, value);
    }
}
