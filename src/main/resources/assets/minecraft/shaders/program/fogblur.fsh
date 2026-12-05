#version 120

uniform sampler2D DiffuseSampler;

varying vec2 texCoord;
varying vec2 oneTexel;

uniform vec2 InSize;
uniform vec2 BlurDir;
uniform float Radius;
uniform float FogAmount;

void main() {

    vec4 base = texture2D(DiffuseSampler, texCoord);

    float sigma = max(Radius * 0.5, 1.0);
    float denom = 2.0 * sigma * sigma;

    vec4 sum = vec4(0.0);
    float total = 0.0;

    for (int i = -24; i <= 24; i++) {

        float fi = float(i);

        if (abs(fi) > Radius) {
            continue;
        }

        float w = exp(-(fi * fi) / denom);

        sum += texture2D(DiffuseSampler, texCoord + BlurDir * oneTexel * fi) * w;
        total += w;
    }

    vec4 blurred = sum / max(total, 0.0001);

    gl_FragColor = mix(base, blurred, clamp(FogAmount, 0.0, 1.0));
    gl_FragColor.a = 1.0;
}
