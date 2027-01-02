#version 300 es
// Native ES3 port of iOS starryFocusTrailFragment (StarrySkyShaders.metal).
// Outputs cubic-weighted HDR energy (RGB) and independent optical coverage (A) into GL_RGBA16F.
precision highp float;
precision highp sampler2D;

in vec4 profile; // cross-track radius, exposure, head distance (cap < 0), diagonal weight
in vec3 tail;    // tip progress, radius in pixels, neck limit
in vec4 light;   // normalized tint rgb, intensity

uniform vec3 cameraRight, cameraUp, cameraForward;
uniform vec2 projectionScale, viewport;
uniform vec4 trailTimer; // (minX, minY, canvasW/boxW, canvasH/boxH); .z <= 0 disables mask
uniform vec3 trailStyle; // (horizonFadeFraction, glowMultiplier, reflectionScale)
uniform vec4 solarDisc, solarMoonDisc, solarLunarLimb, solarSkySun;
uniform int reflectedPass;
uniform sampler2D clockInk;

out vec4 fragColor;

float solarDiscClearance(vec3 ray) {
    if (solarDisc.w <= 0.0) return 1.0;
    float sunRadius = solarDisc.w;
    float clear = mix(1.0, smoothstep(sunRadius, sunRadius * 3.8, length(ray - solarDisc.xyz)), solarSkySun.w);
    if (solarMoonDisc.w > 0.0) {
        float behind = 1.0 - smoothstep(solarMoonDisc.w * 0.96, solarMoonDisc.w * 1.18, length(ray - solarMoonDisc.xyz));
        clear *= 1.0 - behind * solarLunarLimb.w;
    }
    return clear;
}

void main() {
    // Match Android's straight-horizon clearance formula in starry_foreground_frag.glsl.
    vec2 ndc = (gl_FragCoord.xy / viewport) * 2.0 - 1.0;
    vec2 p = ndc * projectionScale;
    float clearance = (cameraForward.y + cameraUp.y * p.y) * inversesqrt(1.0 + dot(p, p));
    float perPixel = length(vec2(dFdx(clearance), dFdy(clearance)));
    float fadePixels = max(1.0, trailStyle.x * viewport.y);
    float mask = smoothstep(0.0, max(1e-7, perPixel * fadePixels), clearance);
    vec3 ray = normalize(cameraForward + cameraRight * p.x + cameraUp * p.y);
    mask *= solarDiscClearance(ray);

    // Water reflection attenuates trails directly; main pass suppresses behind focus clock ink.
    if (reflectedPass != 0) {
        mask *= trailStyle.z;
    } else if (trailTimer.z > 0.0) {
        // Flip Y from GL bottom-left gl_FragCoord to top-row-first clockInk mask.
        vec2 uvTopLeft = vec2(gl_FragCoord.x / viewport.x, 1.0 - gl_FragCoord.y / viewport.y);
        vec2 local = (uvTopLeft - trailTimer.xy) * trailTimer.zw;
        if (all(greaterThanEqual(local, vec2(0.0))) && all(lessThanEqual(local, vec2(1.0)))) {
            mask *= 1.0 - 0.88 * texture(clockInk, local).r;
        }
    }

    // Monotonic Hermite taper: narrow core, wings and bloom together BEFORE pixel filtering.
    float t = clamp(tail.x, 0.0, 1.0);
    float taper = t * (0.65 + t * (1.70 - 1.35 * t));
    float distance = max(0.0, profile.z);
    float neck = mix(tail.z, 1.0, smoothstep(0.0, 1.65, distance));
    float width = tail.y * taper * neck;
    float invRadius = inversesqrt(width * width + 2.25);
    float x2 = profile.x * profile.x * (tail.y * tail.y + 2.25) * invRadius * invRadius;
    float fade = profile.y * width * invRadius;
    float capDistance = min(0.0, profile.z);
    x2 += capDistance * capDistance;

    float diagonal = profile.w;
    float waist = mix(0.135, 0.205, diagonal);
    float core = exp2(-x2 / (waist * waist));
    float wings = exp2(-x2 * mix(9.0, 12.0, diagonal));
    float bloom = exp2(-x2 * 4.5);
    float fresh = exp2(-distance * 0.84);
    vec3 hot = mix(light.rgb, vec3(1.0), 0.25 + 0.32 * fresh);

    float glow = trailStyle.y;
    float haloGain = 1.0 + (glow - 1.0) * (1.0 - sqrt(core));
    vec3 lit = hot * core * (0.64 + 0.18 * fresh)
        + light.rgb * (wings * (0.28 + 0.15 * fresh) + bloom * (0.065 + 0.1 * fresh)) * haloGain;

    float coverage = mask * smoothstep(0.02, 0.80, core + 0.16 * wings)
        * smoothstep(0.0, 0.65, width) * clamp(light.a * 9.0, 0.0, 1.0);

    // Store energy weighted by peak squared so n overlapping paths resolve as n^(1/3).
    vec3 signal = lit * (8.0 * mask * light.a * fade);
    float peak = max(signal.r, max(signal.g, signal.b));
    fragColor = vec4(signal * (peak * peak), coverage);
}
