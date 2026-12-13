#version 330
#extension GL_ARB_separate_shader_objects : require

// Bright pass: keeps what is white-hot (the cores of the spell lights), drops the rest.
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    // white-hot means every channel is high: the glowing cores qualify, a bright sky or sunlit grass does not
    float white = smoothstep(0.80, 1.0, min(c.r, min(c.g, c.b)));
    vec3 hot = max(c - 0.9, vec3(0.0)) * 2.0;
    fragColor = vec4(c * white + hot, 1.0);
}
