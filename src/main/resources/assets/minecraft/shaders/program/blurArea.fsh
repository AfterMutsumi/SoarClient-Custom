#version 120

uniform sampler2D DiffuseSampler;

varying vec2 texCoord;
varying vec2 oneTexel;

uniform vec2 InSize;
uniform vec2 BlurDir;
uniform float Radius;

// MaskY.x / MaskY.y：屏幕纵向比例（0 顶 / 1 底），遮罩在这段区间内由强转弱。
// MaskStrength <= 0 表示不启用，行为就是整屏均匀模糊。
uniform vec2 MaskY;
uniform float MaskStrength;

// 1 = 上下翻转（纠正不同 vertex shader 的 texCoord 朝向）。
uniform float MaskInvert;

// 13 点高斯拆成 7 次取样：每对对称点共用一次双线性插值。
// 采样次数固定，和半径无关，所以半径拉到 40 也不会变慢。
const float O1 = 1.411764705882353;
const float O2 = 3.294117647058824;
const float O3 = 5.176470588235295;

const float W0 = 0.1964825501511404;
const float W1 = 0.2969069646728344;
const float W2 = 0.09447039785044732;
const float W3 = 0.010381362401148057;

vec4 gauss(sampler2D source, vec2 uv, vec2 stepVec) {

    vec4 color = texture2D(source, uv) * W0;

    color += (texture2D(source, uv + stepVec * O1) + texture2D(source, uv - stepVec * O1)) * W1;
    color += (texture2D(source, uv + stepVec * O2) + texture2D(source, uv - stepVec * O2)) * W2;
    color += (texture2D(source, uv + stepVec * O3) + texture2D(source, uv - stepVec * O3)) * W3;

    return color;
}

void main() {

    vec4 source = texture2D(DiffuseSampler, texCoord);

    // 最外一圈采样点落在 Radius 个像素外：这里除 O3，gauss 里再乘 O3，正好抵消。
    vec2 stepVec = vec2(oneTexel.x * BlurDir.x, oneTexel.y * BlurDir.y) * (Radius / O3);
    vec4 blurred = gauss(DiffuseSampler, texCoord, stepVec);

    if (MaskStrength <= 0.0001) {
        gl_FragColor = vec4(blurred.rgb, 1.0);
        return;
    }

    // 两趟都混：横向那趟先把「清晰区」保住，纵向那趟再保一次。
    // 只在这一趟混会让清晰区变成「横向糊过、纵向没糊」的半糊状态。
    float fromTop = texCoord.y;

    if (MaskInvert < 0.5) {
        fromTop = 1.0 - fromTop;
    }

    float t = smoothstep(MaskY.x, MaskY.y, fromTop);

    gl_FragColor = vec4(mix(blurred.rgb, source.rgb, clamp(t * MaskStrength, 0.0, 1.0)), 1.0);
}
