#version 300 es
// Native ES3 port of iOS starryResolveFocusTrails (StarrySkyShaders.metal).
// Reads cubic-weighted exposure texture via texelFetch (no float linear filtering required).
precision highp float;
precision highp sampler2D;

uniform sampler2D exposureTexture;
uniform float trailOpacity;

out vec4 fragColor;

void main() {
    vec4 sampleData = texelFetch(exposureTexture, ivec2(gl_FragCoord.xy), 0);
    vec3 energy = sampleData.rgb;
    float peak = max(energy.r, max(energy.g, energy.b));
    float alpha = clamp(2.0 * trailOpacity - 1.0, 0.0, 1.0) * clamp(sampleData.a, 0.0, 1.0);
    if (peak <= 0.0) {
        fragColor = vec4(0.0, 0.0, 0.0, alpha);
        return;
    }
    float intensity = pow(peak, 1.0 / 3.0) * 0.125;
    // Soft shoulder for dense overlapping arcs without desaturating individual channels.
    float excess = max(0.0, intensity - 0.31);
    float bounded = min(0.31, intensity) + excess / (1.0 + 5.0 * excess);
    vec3 hue = energy / peak;
    float glow = bounded * clamp(2.0 * trailOpacity, 0.0, 1.0);
    fragColor = vec4(hue * mix(glow, 1.0, alpha), alpha);
}
