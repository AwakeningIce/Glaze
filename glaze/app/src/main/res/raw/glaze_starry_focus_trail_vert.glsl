#version 300 es
// Native ES3 port of iOS starryFocusTrailVertex (StarrySkyShaders.metal).
// Expects a VAO bound to kind == FOCUS or kind == SCATTER stars, matching
// StarryForegroundRenderer's packed attribute layout (locations 0, 1, 2, divisor 1).
precision highp float;

layout(location = 0) in vec4 data0; // direction.xyz, kind
layout(location = 1) in vec4 data1; // size, brightness, seed, order
layout(location = 2) in vec4 data2; // style, opacity, rewardIndex, demoRank

uniform vec3 cameraRight, cameraUp, cameraForward;
uniform vec2 projectionScale, viewport;
uniform float lensBlend;
uniform float animationTime, pixelScale;
uniform float focusSizeScale;
uniform float scatterSizeScale;
uniform bool glassStars;
uniform highp int glassPaletteOverride;
uniform vec4 worldRotation;
uniform int rewardBirthCount;
uniform vec4 rewardBirths[64]; // signed identity, birth, landing age, swing
uniform vec4 rewardOptions;    // target kind, target reward index, birth progress, unused
uniform vec4 orbit;            // focusSpinAxis.xyz, signed sweep radians
uniform vec4 trailOptions;     // 1/steps, constellationOpacity, exposure.amount, widthMultiplier

out vec4 profile; // cross-track radius, exposure, head distance (cap < 0), diagonal weight
out vec3 tail;    // tip progress, radius in pixels, neck limit
out vec4 light;   // normalized tint rgb, intensity

const float kConstellationSpriteScale = 0.7;

vec3 rotateSky(vec3 value) {
    return value + 2.0 * cross(worldRotation.xyz, cross(worldRotation.xyz, value) + worldRotation.w * value);
}

vec3 cameraSpace(vec3 d) {
    return vec3(dot(d, cameraRight), dot(d, cameraUp), dot(d, cameraForward));
}

float skyLensMinimumCameraZ(float blend) {
    return 0.001 * (1.0 - blend) - 0.35 * blend;
}

float constellationSizePulse(bool glass, float phase, float time) {
    float amount = glass ? 0.37 : 0.16;
    float clock = time * 2.5;
    return 1.0 + amount * 0.35 * (
        sin(clock * 0.62 + phase) * 0.75 + sin(clock * 1.13 + phase * 2.3) * 0.25
    );
}

float constellationPixelRadius(float size, float pulse, bool glass) {
    float presentationScale = glass ? focusSizeScale : 1.0;
    float source = size * presentationScale * (glass ? 40.0 / 65.0 : 1.0);
    float radius = source * pulse * viewport.y
        / (4.0 * 470.0 * max(projectionScale.y, 0.001));
    return max(radius, 0.75) * (glass ? 0.84 : 1.0);
}

vec3 linearize(vec3 c) {
    return mix(pow((c + 0.055) / 1.055, vec3(2.4)), c / 12.92, lessThanEqual(c, vec3(0.04045)));
}

vec3 web(vec3 c) {
    return linearize(linearize(c / 255.0));
}

vec3 sourceConstellationCore(float style) {
    if (style < 0.5) return web(vec3(214.0, 229.0, 248.0));
    if (style < 1.5) return web(vec3(242.0, 230.0, 200.0));
    if (style < 2.5) return web(vec3(243.0, 214.0, 226.0));
    if (style < 3.5) return web(vec3(221.0, 210.0, 238.0));
    return web(vec3(207.0, 233.0, 220.0));
}

vec3 sourceConstellationTip(float style) {
    if (style < 0.5) return web(vec3(155.0, 186.0, 226.0));
    if (style < 1.5) return web(vec3(217.0, 189.0, 134.0));
    if (style < 2.5) return web(vec3(216.0, 159.0, 184.0));
    if (style < 3.5) return web(vec3(172.0, 151.0, 207.0));
    return web(vec3(147.0, 198.0, 172.0));
}

vec3 glassStarCore(float slot) {
    if (slot < 0.5) return web(vec3(221.0, 210.0, 238.0));
    if (slot < 1.5) return web(vec3(242.0, 230.0, 200.0));
    if (slot < 2.5) return web(vec3(214.0, 229.0, 248.0));
    if (slot < 3.5) return web(vec3(207.0, 233.0, 220.0));
    return web(vec3(242.0, 216.0, 224.0));
}

vec3 glassStarTip(float slot) {
    if (slot < 0.5) return web(vec3(172.0, 151.0, 207.0));
    if (slot < 1.5) return web(vec3(217.0, 189.0, 134.0));
    if (slot < 2.5) return web(vec3(155.0, 186.0, 226.0));
    if (slot < 3.5) return web(vec3(147.0, 198.0, 172.0));
    return web(vec3(217.0, 156.0, 174.0));
}

void main() {
    profile = vec4(0.0);
    tail = vec3(0.0);
    light = vec4(0.0);
    gl_Position = vec4(2.0, 2.0, 2.0, 1.0);

    bool isScatter = data0.w > 1.5 && data0.w < 2.5;
    // Incoming reward stars have no exposure prior to landing.
    // On Android, FOCUS stars store positive rewardIndex in data2.z.
    if (!isScatter) {
        float key = data2.z;
        if (rewardOptions.x > 0.5 && rewardOptions.x < 1.5 && abs(key - rewardOptions.y) < 0.25) return;
        for (int i = 0; i < rewardBirthCount; ++i) {
            if (abs(key - rewardBirths[i].x) < 0.25) return;
        }
    }

    // Reconstruct the past arc in world space from the live rotated head so trails
    // stay attached across pan, zoom, wraparound, and occlusion-avoidance rotations.
    vec3 head = rotateSky(normalize(data0.xyz));
    vec3 axis = orbit.xyz;
    vec3 radial = head - axis * dot(axis, head);

    // First vertex pair extends a rounded cap beyond the sprite center.
    bool cap = gl_VertexID < 2;
    float age = clamp((float(gl_VertexID / 2) - 1.0) * trailOptions.x, 0.0, 1.0);
    float angle = -orbit.w * age;
    vec3 direction = head + radial * (cos(angle) - 1.0) + cross(axis, radial) * sin(angle);
    vec3 camera = cameraSpace(direction);
    vec3 velocity = cameraSpace(cross(axis, direction));

    float blend = lensBlend;
    vec2 lensScale = (1.0 + blend) / projectionScale;
    float w = camera.z + blend;
    // Differentiate the stereographic projection in pixels; clip in homogeneous space
    // so arcs crossing behind the camera never stretch across the screen.
    vec2 tangent = (velocity.xy * w - camera.xy * velocity.z) * lensScale * viewport;
    vec2 normal = vec2(-tangent.y, tangent.x) * inversesqrt(max(dot(tangent, tangent), 1e-8));

    bool glass = !isScatter && (glassStars || mod(data2.x, 16.0) >= 8.0);
    float phase = data1.w * 2.39996;
    float pulse = constellationSizePulse(glass, phase, animationTime);
    float radius = isScatter
        ? max(data1.x * scatterSizeScale * viewport.y / (4.0 * 470.0 * max(projectionScale.y, 0.001)), 0.75 * pixelScale)
        : constellationPixelRadius(
            data1.x,
            mix(pulse, 1.0, smoothstep(0.0, 0.4, age)),
            glass
        );
    float tip = isScatter
        ? radius * 1.1
        : radius * (glass ? 1.65 * kConstellationSpriteScale * 0.834 : 0.98);
    float arcPixels = abs(orbit.w) * length(tangent) / max(2.0 * w * w, 1e-5);
    float distance = age * arcPixels / max(tip, 0.001);
    float diagonal = abs(2.0 * normal.x * normal.y);

    float swept = abs(orbit.w);
    float closure = smoothstep(0.97, 1.0, trailOptions.z);
    float history = smoothstep(0.0, 0.48, swept * age);
    float spread = (1.0 + 0.27 * exp2(-distance)) * (1.0 - 0.24 * history);

    // Conservative strip bound; sharp taper is evaluated per fragment.
    float projected = tip * spread * trailOptions.w;
    float filtered = sqrt(projected * projected + 2.25);
    float side = (gl_VertexID & 1) != 0 ? 1.12 : -1.12;
    vec2 clip = camera.xy * lensScale;
    float neck = min(1.0, 0.95 * tip / max(projected, 0.001));
    if (cap) {
        vec2 travel = vec2(normal.y, -normal.x) * sign(orbit.w);
        clip += travel * min(filtered, 0.72 * tip) * 1.12 * 2.0 * w / viewport;
    }
    clip += normal * side * filtered * 2.0 * w / viewport;

    // Metal clip Z [0, w] = 0.45 * (camera.z - minDepth) maps to GLES [-w, w] via 2*z - w.
    float minDepth = skyLensMinimumCameraZ(blend);
    float z = 0.9 * (camera.z - minDepth) - w;
    gl_Position = vec4(clip, z, w);

    float taperSpan = max(0.32 * arcPixels, 3.6 * projected) * (1.0 - closure);
    float fromStart = (1.0 - age) * arcPixels;
    tail = vec3(trailOptions.z >= 1.0 ? 1.0 : fromStart / max(taperSpan, 0.001), projected, neck);
    float exposure = mix(1.0, 0.42, history);
    profile = vec4(side, exposure, cap ? -1.12 : distance, diagonal);

    float explicitSlot = data2.x >= 16.0 ? floor(data2.x / 16.0) - 1.0 : -1.0;
    float slot = explicitSlot >= 0.0
        ? mod(explicitSlot, 5.0)
        : (glassPaletteOverride >= 0
            ? float(glassPaletteOverride)
            : (data2.z >= 1.0 ? mod(data2.z - 1.0, 5.0) : 4.0));
    float style = mod(data2.x, 8.0);
    vec3 tint = isScatter
        ? mix(web(vec3(214.0, 229.0, 248.0)), web(vec3(168.0, 196.0, 232.0)), 0.45)
        : (glass ? mix(glassStarCore(slot), glassStarTip(slot), 0.55)
                 : mix(sourceConstellationCore(style), sourceConstellationTip(style), 0.4));
    tint /= max(0.01, max(tint.r, max(tint.g, tint.b)));

    float intensity = trailOptions.y * data2.y
        * smoothstep(0.1, 1.35, arcPixels / max(tip, 0.001));
    float gain = mix(0.36, 0.23, smoothstep(3.0, 38.0, tip));
    float brightnessNorm = isScatter ? (data1.y / 2.2) * 0.6 : (data1.y / 3.55);
    light = vec4(tint, intensity * gain * brightnessNorm);
}
