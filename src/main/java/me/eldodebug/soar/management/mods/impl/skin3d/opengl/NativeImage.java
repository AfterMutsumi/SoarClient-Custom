package me.eldodebug.soar.management.mods.impl.skin3d.opengl;

import java.nio.ByteBuffer;

import org.lwjgl.opengl.GL11;

import me.eldodebug.soar.utils.GlUtils;

public final class NativeImage implements AutoCloseable {
    
    private final Format format;

    private final int width;

    private final int height;

    private ByteBuffer buffer;

    private final int size;

    public NativeImage(int i, int j, boolean bl) {
        this(Format.RGBA, i, j, bl);
    }

    public NativeImage(Format format, int i, int j, boolean bl) {
    	
        if (i <= 0 || j <= 0) {
            throw new IllegalArgumentException("Invalid texture size: " + i + "x" + j);
        }
        
        this.format = format;
        this.width = i;
        this.height = j;
        this.size = i * j * format.components();
        buffer = ByteBuffer.allocateDirect(this.size);
    }

    public void close() {}

    public int getWidth() {
        return this.width;
    }

    public int getHeight() {
        return this.height;
    }

    public Format format() {
        return this.format;
    }

    public int getPixelRGBA(int i, int j) {
        int l = (i + j * this.width) * 4;
        return buffer.getInt(l);
    }

    public void setPixelRGBA(int i, int j, int k) {
        int l = (i + j * this.width) * 4;
        buffer.putInt(l, k);
    }

    public byte getLuminanceOrAlpha(int i, int j) {
        int k = (i + j * this.width) * this.format.components() + this.format.luminanceOrAlphaOffset() / 8;
        return buffer.get(k);
    }


    /**
     * 把当前绑定的 GL_TEXTURE_2D 读进这个 image 的缓冲区。
     *
     * <p><b>这条路上曾经崩过六次显卡驱动级 AV（atio6axx.dll+0x216c2xx），
     * Java 帧固定是 NativeImage.downloadTexture → GlUtils.getTexImage → nglGetTexImage。</b>
     *
     * <p>原因是 glGetTexImage 按<b>纹理对象的真实尺寸</b>往驱动给的原生指针里写，
     * 完全不看 Java 端 ByteBuffer 的 capacity。这里缓冲区是按构造参数（64×64）
     * 分配的 16KB，一旦绑上去的纹理是 128×128 或更大（HD 皮肤、被别的客户端
     * 换过的皮肤缓存、指向非皮肤纹理的 id），驱动就会往 16KB 之外写 64KB 以上，
     * 直接踩坏堆或驱动内部分配 —— 表现出来就是驱动 DLL 里的 EXCEPTION_ACCESS_VIOLATION。
     *
     * <p>所以下载前必须先用 glGetTexLevelParameteri 问清楚这一层纹理到底多大，
     * 装不下就不下载，让调用方退回 2D 皮肤渲染。
     *
     * @return 纹理尺寸放得进缓冲区、且确实下载了才返回 true
     */
    public boolean downloadTexture(int i, boolean bl) {

        // 0 / 负数都是无效纹理名（0 = 未启用纹理），读它只会读到垃圾尺寸
        int bound = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        if (bound <= 0) {
            return false;
        }

        int texWidth = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, i, GL11.GL_TEXTURE_WIDTH);
        int texHeight = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, i, GL11.GL_TEXTURE_HEIGHT);

        // 驱动没给出可用尺寸（未定义/未上传），当作不可读
        if (texWidth <= 0 || texHeight <= 0) {
            return false;
        }

        // 尺寸必须和本 image 完全一致才读。
        //
        // 上面三个调用方（SolidPixelWrapper.wrapBox 六次）用的 UV 是写死的 64×64 布局：
        // 大图（HD 皮肤 128×128）读进来 UV 全错、且必然溢出；小图（老 64×32）读进来
        // 下半部分全是未初始化内存，烘出来是空白。两种都不该继续，交给调用方退回 2D。
        if (texWidth != this.width || texHeight != this.height) {
            return false;
        }

        // GL_PACK_ALIGNMENT 会把每行补齐到 4 字节。RGBA 每像素 4 字节本来就对齐，
        // 但 RGB/LUMINANCE_ALPHA 这类 3/2 字节的格式每行可能被补齐，
        // 所以不能简单用 width*height*components 判定，得按行跨距算。
        int components = this.format.components();
        int rowStride = texWidth * components;
        int alignment = 4;
        rowStride = (rowStride + alignment - 1) / alignment * alignment;
        long needed = (long) rowStride * texHeight;

        if (needed > this.buffer.capacity()) {
            return false;
        }

        this.format.setPackPixelStoreState();
        GlUtils.getTexImage(3553, i, this.format.glFormat(), 5121, this.buffer);

        if (bl && this.format.hasAlpha()) {
            for (int j = 0; j < getHeight(); j++) {
                for (int k = 0; k < getWidth(); k++) {
                    setPixelRGBA(k, j, getPixelRGBA(k, j) | 255 << this.format.alphaOffset());
                }
            }
        }

        return true;
    }

    public static int getA(int i) {
        return i >> 24 & 0xFF;
    }

    public static int getR(int i) {
        return i >> 0 & 0xFF;
    }

    public static int getG(int i) {
        return i >> 8 & 0xFF;
    }

    public static int getB(int i) {
        return i >> 16 & 0xFF;
    }

    public static int combine(int i, int j, int k, int l) {
        return (i & 0xFF) << 24 | (j & 0xFF) << 16 | (k & 0xFF) << 8 | (l & 0xFF) << 0;
    }

    public enum InternalGlFormat {
        RGBA(6408), RGB(6407), RG(33319), RED(6403);

        private final int glFormat;

        InternalGlFormat(int j) {
            this.glFormat = j;
        }

        public int glFormat() {
            return this.glFormat;
        }
    }

    public enum Format {
        RGBA(4, 6408, true, true, true, false, true, 0, 8, 16, 255, 24, true), RGB(3, 6407, true, true, true, false,
                false, 0, 8, 16, 255, 255, true), LUMINANCE_ALPHA(2, 33319, false, false, false, true, true, 255, 255,
                        255, 0, 8, true), LUMINANCE(1, 6403, false, false, false, true, false, 0, 0, 0, 0, 255, true);

        final int components;

        private final int glFormat;

        private final boolean hasRed;

        private final boolean hasGreen;

        private final boolean hasBlue;

        private final boolean hasLuminance;

        private final boolean hasAlpha;

        private final int redOffset;

        private final int greenOffset;

        private final int blueOffset;

        private final int luminanceOffset;

        private final int alphaOffset;

        private final boolean supportedByStb;

        Format(int j, int k, boolean bl, boolean bl2, boolean bl3, boolean bl4, boolean bl5, int l, int m, int n, int o,
                int p, boolean bl6) {
            this.components = j;
            this.glFormat = k;
            this.hasRed = bl;
            this.hasGreen = bl2;
            this.hasBlue = bl3;
            this.hasLuminance = bl4;
            this.hasAlpha = bl5;
            this.redOffset = l;
            this.greenOffset = m;
            this.blueOffset = n;
            this.luminanceOffset = o;
            this.alphaOffset = p;
            this.supportedByStb = bl6;
        }

        public int components() {
            return this.components;
        }

        public void setPackPixelStoreState() {
            GlUtils.pixelStore(3333, components());
        }

        public void setUnpackPixelStoreState() {
        	GlUtils.pixelStore(3317, components());
        }

        public int glFormat() {
            return this.glFormat;
        }

        public boolean hasRed() {
            return this.hasRed;
        }

        public boolean hasGreen() {
            return this.hasGreen;
        }

        public boolean hasBlue() {
            return this.hasBlue;
        }

        public boolean hasLuminance() {
            return this.hasLuminance;
        }

        public boolean hasAlpha() {
            return this.hasAlpha;
        }

        public int redOffset() {
            return this.redOffset;
        }

        public int greenOffset() {
            return this.greenOffset;
        }

        public int blueOffset() {
            return this.blueOffset;
        }

        public int luminanceOffset() {
            return this.luminanceOffset;
        }

        public int alphaOffset() {
            return this.alphaOffset;
        }

        public boolean hasLuminanceOrRed() {
            return (this.hasLuminance || this.hasRed);
        }

        public boolean hasLuminanceOrGreen() {
            return (this.hasLuminance || this.hasGreen);
        }

        public boolean hasLuminanceOrBlue() {
            return (this.hasLuminance || this.hasBlue);
        }

        public boolean hasLuminanceOrAlpha() {
            return (this.hasLuminance || this.hasAlpha);
        }

        public int luminanceOrRedOffset() {
            return this.hasLuminance ? this.luminanceOffset : this.redOffset;
        }

        public int luminanceOrGreenOffset() {
            return this.hasLuminance ? this.luminanceOffset : this.greenOffset;
        }

        public int luminanceOrBlueOffset() {
            return this.hasLuminance ? this.luminanceOffset : this.blueOffset;
        }

        public int luminanceOrAlphaOffset() {
            return this.hasLuminance ? this.luminanceOffset : this.alphaOffset;
        }

        public boolean supportedByStb() {
            return this.supportedByStb;
        }

        static Format getStbFormat(int i) {
            switch (i) {
                case 1 :
                    return LUMINANCE;
                case 2 :
                    return LUMINANCE_ALPHA;
                case 3 :
                    return RGB;
            }
            return RGBA;
        }
    }
}