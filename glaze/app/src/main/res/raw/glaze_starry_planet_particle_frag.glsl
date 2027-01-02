#version 300 es
precision highp float;

in vec2 local, ndc;
flat in vec4 appearance;

uniform vec3 cameraForward, cameraRight, cameraUp;
uniform vec2 projectionScale;
uniform float lensBlend, mirror;
uniform int srgbOutput;
uniform vec4 tipColor;

out vec4 fragColor;

vec3 skyPlanetToSRGB(vec3 linear) {
    vec3 c = clamp(linear, 0.0, 1.0);
    vec3 encoded = 1.055 * pow(c, vec3(1.0 / 2.4)) - 0.055;
    return mix(encoded, c * 12.92, lessThanEqual(c, vec3(0.0031308)));
}

void main() {
    float opacity = appearance.x;
    if (mirror < 0.0) {
        vec2 plane = ndc * projectionScale;
        float b = lensBlend;
        float k = 1.0 + b;
        float q = dot(plane, plane) / (k * k);
        float disc = max(1.0 + q * (1.0 - b * b), 0.0);
        float z = (-q * b + sqrt(disc)) / (1.0 + q);
        float t = (z + b) / k;
        vec3 ray = normalize(cameraForward * z + cameraRight * (plane.x * t) + cameraUp * (plane.y * t));
        opacity *= smoothstep(-0.002, 0.004, ray.y);
    }
    if (opacity <= 0.001) discard;

    float radiusSquared = dot(local, local);
    float kind = appearance.z;
    if (kind > 6.5) {
        // Soft glowing orb: bright white core inside a wide shallow-focus halo (Jupiter).
        float dist = sqrt(radiusSquared);
        if (dist > 5.5) discard;
        float core = exp(-radiusSquared * 1.5);
        float halo = 0.75 * exp(-dist * 0.45) * (1.0 - smoothstep(4.0, 5.5, dist));
        float glow = min(core + halo, 1.0) * opacity;
        if (glow <= 0.002) discard;
        vec3 tint = mix(tipColor.rgb, vec3(1.0), clamp(core / max(core + halo, 1e-4), 0.0, 1.0));
        fragColor = vec4(srgbOutput != 0 ? skyPlanetToSRGB(tint) : tint, glow);
        return;
    }
    if (kind < 5.5) {
        float dist = sqrt(radiusSquared);
        if (dist > 1.6) discard;
        float aa = max(fwidth(dist), 0.04);
        float core = 1.0 - smoothstep(1.0 - aa, 1.0 + aa, dist);
        float halo = exp(-radiusSquared * 2.2) * 0.18;
        float alpha = clamp(core + halo, 0.0, 1.0) * opacity;
        if (alpha <= 0.002) discard;
        vec3 tint = mix(tipColor.rgb, vec3(1.0), clamp(core * 0.85 + 0.15, 0.0, 1.0));
        vec3 rgb = tint * (core * 1.15 + halo * 0.9);
        fragColor = vec4(srgbOutput != 0 ? skyPlanetToSRGB(rgb) : rgb, alpha);
        return;
    }

    vec2 p = abs(local);
    if (max(p.x, p.y) > 1.6) discard;
    float s = pow(max(p.x, 1e-4), 0.54) + pow(max(p.y, 1e-4), 0.54);
    float aa = max(fwidth(s), 0.035);
    float star = 1.0 - smoothstep(1.0 - aa, 1.0 + aa, s);
    float glow = exp(-radiusSquared * 2.2) * 0.48;
    float alpha = clamp(star + glow, 0.0, 1.0) * opacity;
    if (alpha <= 0.002) discard;
    vec3 tint = mix(tipColor.rgb, vec3(1.0), clamp(star * 0.9 + 0.1, 0.0, 1.0));
    vec3 rgb = tint * (star * 1.35 + glow * 1.1);
    fragColor = vec4(srgbOutput != 0 ? skyPlanetToSRGB(rgb) : rgb, alpha);
}
