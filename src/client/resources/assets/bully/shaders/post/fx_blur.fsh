#version 330
#extension GL_ARB_separate_shader_objects : require

// 9 tap separable blur along an axis; the vertical pass can add 8 god-ray taps towards a light.
uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform BlurConfig {
    vec4 AxisAndCenter;
    vec4 BurstAndStep;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 axis = AxisAndCenter.xy;
    vec2 step = axis * BurstAndStep.y / max(InSize, vec2(1.0));
    vec3 color = texture(InSampler, texCoord).rgb * 0.227027;
    for (int i = 1; i <= 4; i++) {
        float w = i == 1 ? 0.194595 : i == 2 ? 0.121622 : i == 3 ? 0.054054 : 0.016216;
        vec2 o = step * float(i);
        color += (texture(InSampler, clamp(texCoord + o, 0.001, 0.999)).rgb + texture(InSampler, clamp(texCoord - o, 0.001, 0.999)).rgb) * w;
    }
    float burst = BurstAndStep.x;
    if (axis.y > 0.5 && burst > 0.001) {
        vec2 delta = (AxisAndCenter.zw - texCoord) * 0.04;
        vec2 uv = texCoord;
        vec3 shafts = vec3(0.0);
        float w = 1.0;
        for (int i = 0; i < 8; i++) {
            uv += delta;
            shafts += texture(InSampler, clamp(uv, 0.001, 0.999)).rgb * w;
            w *= 0.86;
        }
        color += shafts * burst * 0.10;
    }
    fragColor = vec4(color, 1.0);
}
