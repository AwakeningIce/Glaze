#version 300 es
// One step of the bloom collapse, from the coarsest level up: the coarser result, spread by a
// 3x3 tent one coarse texel wide, mixed into this level by the bloom radius (iOS b7ba03e46).
precision highp float;
precision highp sampler2D;
in vec2 vUV;
out vec4 fragColor;
uniform sampler2D coarseTexture;
uniform sampler2D levelTexture;
uniform vec2 texel;
uniform float bloomMix;

vec3 safeColor(vec3 c) {
    if (any(isnan(c)) || any(isinf(c))) return vec3(0.0);
    return max(c, vec3(0.0));
}

void main() {
    vec3 center = safeColor(texture(coarseTexture, vUV).rgb);
    vec3 edges = safeColor(texture(coarseTexture, vUV + texel * vec2(-1.0, 0.0)).rgb)
        + safeColor(texture(coarseTexture, vUV + texel * vec2(1.0, 0.0)).rgb)
        + safeColor(texture(coarseTexture, vUV + texel * vec2(0.0, -1.0)).rgb)
        + safeColor(texture(coarseTexture, vUV + texel * vec2(0.0, 1.0)).rgb);
    vec3 corners = safeColor(texture(coarseTexture, vUV + texel * vec2(-1.0, -1.0)).rgb)
        + safeColor(texture(coarseTexture, vUV + texel * vec2(1.0, -1.0)).rgb)
        + safeColor(texture(coarseTexture, vUV + texel * vec2(-1.0, 1.0)).rgb)
        + safeColor(texture(coarseTexture, vUV + texel * vec2(1.0, 1.0)).rgb);
    vec3 coarse = (center * 4.0 + edges * 2.0 + corners) * 0.0625;
    vec3 level = safeColor(texture(levelTexture, vUV).rgb);
    fragColor = vec4(mix(level, coarse, clamp(bloomMix, 0.0, 1.0)), 1.0);
}
