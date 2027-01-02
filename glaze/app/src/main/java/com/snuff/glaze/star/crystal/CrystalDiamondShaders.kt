package com.snuff.glaze.star.crystal

/**
 * 物理折射切面水晶/稀有宝石 GLES 3.0 着色器集合。
 * 使用精确凸多面体切面数组做最多 6 次内部全内反射 + RGB 三通道色散 + Beer-Lambert 吸收 +
 * 薄膜干涉微彩 + 棚拍软箱反射 + HDR Bloom + ACES Filmic 色调映射。
 */
object CrystalDiamondShaders {

    const val FULLSCREEN_VERT = """#version 300 es
precision highp float;
out vec2 vUv;
void main() {
    vec2 pos = vec2((gl_VertexID == 1) ? 3.0 : -1.0, (gl_VertexID == 2) ? 3.0 : -1.0);
    vUv = pos * 0.5 + 0.5;
    gl_Position = vec4(pos, 0.0, 1.0);
}
"""

    /** 展示台深空背景 + 柔和聚光舞台光晕。 */
    const val SHOWCASE_BG_FRAG = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;

uniform vec2 uResolution;
uniform float uTime;
uniform vec3 uAccentColor;
uniform vec3 uBodyColor;
uniform float uPulse; // 点击闪耀脉冲 0..1
uniform float uTransparentBg;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

void main() {
    if (uTransparentBg > 0.5) {
        fragColor = vec4(0.0);
        return;
    }
    vec2 aspect = vec2(uResolution.x / max(uResolution.y, 1.0), 1.0);
    vec2 p = (vUv - vec2(0.5, 0.52)) * aspect;
    float d = length(p);

    vec3 deepTop = vec3(0.015, 0.022, 0.052);
    vec3 deepBot = vec3(0.006, 0.009, 0.024);
    vec3 bg = mix(deepBot, deepTop, clamp(vUv.y, 0.0, 1.0));

    // 柔和宝石呼吸光晕
    float halo = exp(-d * d * 4.2) * (0.28 + 0.08 * sin(uTime * 1.4) + 0.35 * uPulse);
    float ring = exp(-pow((d - 0.36) / 0.018, 2.0)) * (0.14 + 0.25 * uPulse);
    bg += mix(uBodyColor, uAccentColor, 0.55) * halo;
    bg += uAccentColor * ring;

    // 细腻悬浮星尘
    vec2 cell = floor(vUv * 42.0);
    vec2 f = fract(vUv * 42.0) - 0.5;
    float rnd = hash21(cell);
    if (rnd > 0.962) {
        float star = exp(-dot(f, f) * 58.0) * (0.4 + 0.6 * sin(uTime * 1.9 + rnd * 25.0));
        bg += mix(vec3(0.85, 0.92, 1.0), uAccentColor, 0.35) * star * 0.72;
    }

    fragColor = vec4(bg, 1.0);
}
"""

    /** 宝石本体顶点着色器。 */
    const val GEM_VERT = """#version 300 es
precision highp float;

layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aFaceNormal;
layout(location = 2) in vec3 aSmoothNormal;
layout(location = 3) in vec3 aBary;

uniform mat4 uMvp;
uniform mat3 uRot;
uniform vec3 uCamPos;

out vec3 vLocalPos;
out vec3 vLocalFaceN;
out vec3 vWorldNormal;
out vec3 vViewDir;
out vec3 vBary;

void main() {
    vLocalPos = aPos;
    vLocalFaceN = normalize(aFaceNormal);
    vec3 worldPos = uRot * aPos;
    vWorldNormal = normalize(uRot * mix(aFaceNormal, aSmoothNormal, 0.08));
    vViewDir = normalize(worldPos - uCamPos);
    vBary = aBary;
    gl_Position = uMvp * vec4(aPos, 1.0);
}
"""

    /**
     * 宝石本体片元着色器：
     * - 精确凸多面体切面数组追踪（最多 6 次内部全内反射 + RGB 三通道色散）；
     * - Beer-Lambert 体内色吸收；
     * - Schlick Fresnel + 薄膜干涉 + 棱边火彩抗锯齿高光。
     */
    const val GEM_FRAG = """#version 300 es
precision highp float;

in vec3 vLocalPos;
in vec3 vLocalFaceN;
in vec3 vWorldNormal;
in vec3 vViewDir;
in vec3 vBary;

out vec4 fragColor;

uniform mat3 uRot;
uniform float uTime;
uniform vec3 uBodyColor;
uniform vec3 uAccentColor;
uniform float uIor;
uniform float uDispersion;
uniform float uAbsorption;
uniform float uRimStrength;
uniform float uIridescence;
uniform int uBounces;
uniform int uPlaneCount;
uniform vec4 uPlanes[32];
uniform float uPulse;
uniform float uLocked; // 1.0=未解锁雾面水晶, 0.0=全彩满血宝石

const float PI = 3.14159265359;

float schlick(float cosTheta, float f0) {
    float m = clamp(1.0 - cosTheta, 0.0, 1.0);
    float m2 = m * m;
    return f0 + (1.0 - f0) * m2 * m2 * m;
}

vec3 thinFilm(float cosTheta) {
    return 0.62 + 0.38 * cos(6.28318 * (vec3(0.0, 0.33, 0.67) + cosTheta * 1.45 + 0.08));
}

/** 棚拍软箱HDR环境光（模拟顶柔光条、双侧高对比冷暖灯条与细腻深空星点）。 */
vec3 studioEnv(vec3 dir, float time) {
    vec3 d = normalize(dir);
    float yaw = time * 0.14;
    float c = cos(yaw), s = sin(yaw);
    d = vec3(d.x * c + d.z * s, d.y, -d.x * s + d.z * c);

    // 深邃底色
    vec3 env = mix(vec3(0.04, 0.05, 0.10), vec3(0.14, 0.20, 0.34), clamp(d.y * 0.5 + 0.5, 0.0, 1.0));

    // 主顶柔光灯箱
    float topStrip = smoothstep(0.62, 0.94, d.y) * smoothstep(0.75, 0.10, abs(d.x));
    env += vec3(2.8, 2.9, 3.2) * topStrip;

    // 左暖右冷侧灯条（增强宝石切面明暗反差与火彩）
    float leftKey = pow(max(dot(d, normalize(vec3(-0.88, 0.34, 0.32))), 0.0), 18.0);
    float rightCool = pow(max(dot(d, normalize(vec3(0.84, 0.18, 0.52))), 0.0), 22.0);
    float backRim = pow(max(dot(d, normalize(vec3(0.08, -0.35, -0.92))), 0.0), 14.0);
    env += vec3(2.6, 2.0, 1.65) * leftKey;
    env += mix(vec3(1.1, 2.0, 3.0), uAccentColor * 2.4, 0.45) * rightCool;
    env += mix(uAccentColor, vec3(1.0), 0.3) * backRim * 1.45;

    // 高频锐利闪点灯阵（制造钻石火彩火花）
    float sparkA = pow(max(dot(d, normalize(vec3(-0.42, 0.72, 0.55))), 0.0), 96.0);
    float sparkB = pow(max(dot(d, normalize(vec3(0.58, -0.60, 0.55))), 0.0), 96.0);
    float sparkC = pow(max(dot(d, normalize(vec3(0.25, 0.65, -0.71))), 0.0), 96.0);
    env += vec3(3.8) * (sparkA + sparkB + sparkC);

    return env;
}

/** 精确射线与凸多面体内部最近退出切面求交。 */
float traceExitPlane(vec3 p, vec3 d, out vec3 exitN) {
    float bestT = 2.4;
    exitN = normalize(p + d * 0.1);
    for (int i = 0; i < 32; i++) {
        if (i >= uPlaneCount) break;
        vec4 pl = uPlanes[i];
        float denom = dot(pl.xyz, d);
        if (denom > 0.0005) {
            float t = (pl.w - dot(pl.xyz, p)) / denom;
            if (t > 0.0008 && t < bestT) {
                bestT = t;
                exitN = pl.xyz;
            }
        }
    }
    return bestT;
}

void main() {
    vec3 worldN = normalize(vWorldNormal);
    vec3 worldV = normalize(vViewDir);
    if (dot(worldN, worldV) > 0.0) {
        worldN = -worldN;
    }

    mat3 invRot = transpose(uRot);
    vec3 localD = normalize(invRot * worldV);
    vec3 localN = normalize(vLocalFaceN);
    if (dot(localN, localD) > 0.0) localN = -localN;

    float facing = max(-dot(localN, localD), 0.04);
    float ior = max(uIor, 1.05);
    float f0 = pow((ior - 1.0) / (ior + 1.0), 2.0);
    float fresnel = schlick(facing, f0);

    vec3 bodyTint = mix(uBodyColor, vec3(0.72, 0.78, 0.88), uLocked * 0.72);
    vec3 sigma = -log(clamp(bodyTint, vec3(0.05), vec3(0.98))) * mix(uAbsorption, 0.55, uLocked);

    // 外表面镜面反射 + 薄膜干涉微彩
    vec3 reflRay = uRot * reflect(localD, localN);
    vec3 outerRefl = studioEnv(reflRay, uTime) * mix(vec3(1.0), thinFilm(facing), uIridescence * (1.0 - uLocked * 0.7));

    // 内部多次全内反射 + RGB 色散追踪
    vec3 d = refract(localD, localN, 1.0 / ior);
    if (dot(d, d) < 0.001) d = reflect(localD, localN);
    vec3 p = vLocalPos;
    vec3 throughput = vec3(1.0);
    vec3 innerLight = vec3(0.0);

    for (int bounce = 0; bounce < 6; bounce++) {
        if (bounce >= uBounces) break;
        vec3 exitN;
        float dist = traceExitPlane(p, d, exitN);
        p += d * dist;
        throughput *= exp(-sigma * dist);

        vec3 outG = refract(d, -exitN, ior);
        if (dot(outG, outG) > 0.0001) {
            float exitF = schlick(max(dot(outG, exitN), 0.02), f0);
            vec3 exitEnv;
            if (uDispersion > 0.0 && uLocked < 0.5) {
                vec3 outR = refract(d, -exitN, max(1.01, ior - uDispersion));
                vec3 outB = refract(d, -exitN, ior + uDispersion);
                if (dot(outR, outR) < 0.0001) outR = outG;
                if (dot(outB, outB) < 0.0001) outB = outG;
                exitEnv = vec3(
                    studioEnv(uRot * outR, uTime).r,
                    studioEnv(uRot * outG, uTime).g,
                    studioEnv(uRot * outB, uTime).b
                );
            } else {
                exitEnv = studioEnv(uRot * outG, uTime);
            }
            innerLight += throughput * (1.0 - exitF) * exitEnv;
            throughput *= exitF;
        }
        d = reflect(d, -exitN);
    }
    innerLight += throughput * studioEnv(uRot * d, uTime) * bodyTint;

    // 切面锐利棱边火彩抗锯齿描边
    vec3 fw = fwidth(vBary);
    vec3 edgeA = smoothstep(vec3(0.0), fw * 1.9, vBary);
    float edgeMask = 1.0 - min(edgeA.x, min(edgeA.y, edgeA.z));
    vec3 edgeCol = mix(uAccentColor, vec3(1.0), 0.65) * edgeMask * (0.48 + 0.65 * uPulse) * (1.0 - uLocked * 0.55);

    // 菲涅尔边缘通透高光
    float rim = pow(clamp(1.0 - facing, 0.0, 1.0), 2.8) * uRimStrength;
    vec3 rimCol = mix(uAccentColor, vec3(1.0), 0.45) * rim * (0.36 + 0.35 * uPulse);

    vec3 finalRgb = mix(innerLight, outerRefl, clamp(fresnel * 1.15, 0.08, 0.88)) + edgeCol + rimCol;
    // 未解锁时呈优雅磨砂星尘质感
    if (uLocked > 0.5) {
        finalRgb = mix(finalRgb, vec3(0.45, 0.50, 0.62) * (0.35 + 0.65 * facing) + rimCol * 0.6, 0.48);
    }
    // 点击闪耀脉冲提亮
    finalRgb *= (1.0 + 0.32 * uPulse);

    fragColor = vec4(finalRgb, 1.0);
}
"""

    const val BLOOM_EXTRACT_FRAG = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;
uniform sampler2D uSceneTex;
void main() {
    vec4 s = texture(uSceneTex, vUv);
    float luma = dot(s.rgb, vec3(0.2126, 0.7152, 0.0722));
    float mask = smoothstep(0.50, 0.98, luma);
    fragColor = vec4(s.rgb * mask, 1.0);
}
"""

    const val BLOOM_BLUR_FRAG = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;
uniform sampler2D uTex;
uniform vec2 uDir;
void main() {
    vec3 sum = texture(uTex, vUv).rgb * 0.227027;
    vec2 o1 = uDir * 1.384615;
    vec2 o2 = uDir * 3.230769;
    sum += texture(uTex, vUv + o1).rgb * 0.316216;
    sum += texture(uTex, vUv - o1).rgb * 0.316216;
    sum += texture(uTex, vUv + o2).rgb * 0.070270;
    sum += texture(uTex, vUv - o2).rgb * 0.070270;
    fragColor = vec4(sum, 1.0);
}
"""

    const val COMPOSITE_FRAG = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;
uniform sampler2D uSceneTex;
uniform sampler2D uBloomTex;
uniform float uBloomStrength;

vec3 aces(vec3 x) {
    return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
}

void main() {
    vec4 scene = texture(uSceneTex, vUv);
    vec3 bloom = texture(uBloomTex, vUv).rgb;
    vec3 hdr = scene.rgb + bloom * uBloomStrength;
    vec3 mapped = pow(max(aces(hdr), vec3(0.0)), vec3(1.0 / 2.2));
    fragColor = vec4(mapped, scene.a);
}
"""
}
