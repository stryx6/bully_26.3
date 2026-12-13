#version 330
#extension GL_ARB_separate_shader_objects : require

// Scene + blurred light. Look = (bloom strength, dim, 0, 0); Frame = (ink 0/1/2, white flash, 0, 0).
// Ink turns the frame into two tones for a decisive hit: white on black, then black on white.
uniform sampler2D InSampler;
uniform sampler2D BloomSampler;

layout(std140) uniform CompositeConfig {
    vec4 Look;
    vec4 Frame;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec3 scene = texture(InSampler, texCoord).rgb;
    vec3 bloom = texture(BloomSampler, texCoord).rgb;
    vec2 centred = texCoord - 0.5;
    float vignette = smoothstep(0.15, 0.75, dot(centred, centred) * 2.0);
    vec3 c = scene * (1.0 - Look.y * (0.4 + 0.6 * vignette)) + bloom * Look.x;
    if (Frame.x > 0.5) {
        float energy = min(scene.r, min(scene.g, scene.b)) + dot(bloom, vec3(0.33));
        float tone = step(0.8, energy);
        c = vec3(Frame.x < 1.5 ? tone : 1.0 - tone);
    }
    c += Frame.y * vec3(1.0, 0.98, 0.94);
    fragColor = vec4(c, 1.0);
}
