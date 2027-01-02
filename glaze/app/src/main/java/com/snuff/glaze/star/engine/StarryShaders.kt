package com.snuff.glaze.star.engine

/**
 * Glaze 专注星空 GLES 3.0 Clean-Room 着色器集合。
 * 所有 Uniform 命名严格与 StarryGlRenderer 一一对应，确保零编译/链接警告。
 */
object StarryShaders {

    /** 通用全屏三角形顶点着色器（无需 VBO 即可覆盖全屏）。 */
    const val FULLSCREEN_VERT = """#version 300 es
precision highp float;
out vec2 vUv;
void main() {
    vec2 pos = vec2((gl_VertexID == 1) ? 3.0 : -1.0, (gl_VertexID == 2) ? 3.0 : -1.0);
    vUv = pos * 0.5 + 0.5;
    gl_Position = vec4(pos, 0.0, 1.0);
}
"""

    /**
     * Pass 1：2D 阻尼波动方程（RGBA8 0.5 偏置编码，兼容所有 Android GPU）。
     * R = 当前高度 (0..1 映射 -1..1)，G = 上一帧高度。
     */
    const val WATER_RIPPLE_STEP_FRAG = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;

uniform sampler2D uPrevTex;
uniform vec2 uTexelSize;
uniform vec2 uDropUv;      // (-1, -1) 表示本帧无新落点
uniform float uDropStrength;
uniform float uTime;

float decodeH(float v) { return v * 2.0 - 1.0; }
float encodeH(float h) { return clamp(h * 0.5 + 0.5, 0.0, 1.0); }

void main() {
    vec2 state = texture(uPrevTex, vUv).rg;
    float cur = decodeH(state.r);
    float prev = decodeH(state.g);

    float n = decodeH(texture(uPrevTex, vUv + vec2(0.0, uTexelSize.y)).r);
    float s = decodeH(texture(uPrevTex, vUv - vec2(0.0, uTexelSize.y)).r);
    float e = decodeH(texture(uPrevTex, vUv + vec2(uTexelSize.x, 0.0)).r);
    float w = decodeH(texture(uPrevTex, vUv - vec2(uTexelSize.x, 0.0)).r);

    float next = ((n + s + e + w) * 0.5 - prev) * 0.968;

    // 柔和微风自激涟漪
    float breeze = sin(vUv.x * 26.0 + uTime * 1.15) * cos(vUv.y * 19.0 - uTime * 0.85) * 0.0022;
    next += breeze;

    // 触摸涟漪注入
    if (uDropUv.x >= 0.0 && uDropUv.y >= 0.0) {
        float d = length(vUv - uDropUv);
        next += exp(-d * d * 950.0) * uDropStrength;
    }

    // 边缘软衰减防反射驻波
    float edge = smoothstep(0.0, 0.05, min(min(vUv.x, 1.0 - vUv.x), min(vUv.y, 1.0 - vUv.y)));
    next *= mix(0.85, 1.0, edge);

    fragColor = vec4(encodeH(clamp(next, -1.0, 1.0)), encodeH(cur), 0.0, 1.0);
}
"""

    /**
     * Pass 2：天穹环境（真实日月星相、3D FBM 银河暗尘埃带、昴星团星云、远山与湖面菲涅尔涟漪反射）。
     * 在 uFocusTrailMode > 0.5 时无缝切换为极轴旋转星轨与周期流星雨模式。
     */
    const val STARRY_ENV_FRAG = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;

uniform vec2 uResolution;
uniform float uTime;
uniform float uYaw;
uniform float uPitch;
uniform float uFov;
uniform float uNightDepth;     // 0.25(暮光) .. 1.0(午夜)
uniform float uSunAltRad;
uniform vec3 uMoonDir;
uniform float uMoonPhase;      // 0=新月, 0.5=满月
uniform float uFocusTrailMode; // 0=星空湖面, 1=专注极轴星轨
uniform float uPlanetMode;     // 0=星空穹顶, 1=行星主舞台背景
uniform sampler2D uWaterTex;

const float PI = 3.14159265359;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float hash31(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise3(vec3 x) {
    vec3 i = floor(x);
    vec3 f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    float n000 = hash31(i + vec3(0, 0, 0));
    float n100 = hash31(i + vec3(1, 0, 0));
    float n010 = hash31(i + vec3(0, 1, 0));
    float n110 = hash31(i + vec3(1, 1, 0));
    float n001 = hash31(i + vec3(0, 0, 1));
    float n101 = hash31(i + vec3(1, 0, 1));
    float n011 = hash31(i + vec3(0, 1, 1));
    float n111 = hash31(i + vec3(1, 1, 1));
    return mix(
        mix(mix(n000, n100, f.x), mix(n010, n110, f.x), f.y),
        mix(mix(n001, n101, f.x), mix(n011, n111, f.x), f.y),
        f.z
    );
}

float fbm3(vec3 p) {
    float v = 0.0;
    float a = 0.5;
    mat3 rot = mat3(0.80, -0.60, 0.0, 0.60, 0.80, 0.0, 0.0, 0.0, 1.0);
    for (int i = 0; i < 4; i++) {
        v += a * noise3(p);
        p = rot * p * 2.04 + vec3(1.7, 9.2, 3.1);
        a *= 0.5;
    }
    return v;
}

vec3 rayFromUv(vec2 uv) {
    vec2 ndc = uv * 2.0 - 1.0;
    float aspect = uResolution.x / max(uResolution.y, 1.0);
    float tanHalf = tan(uFov * 0.5);
    vec3 local = normalize(vec3(ndc.x * aspect * tanHalf, ndc.y * tanHalf, -1.0));

    // 先俯仰 (X)，再偏航 (Y)
    float cp = cos(uPitch);
    float sp = sin(uPitch);
    vec3 p = vec3(local.x, local.y * cp - local.z * sp, local.y * sp + local.z * cp);

    float cy = cos(uYaw);
    float sy = sin(uYaw);
    return normalize(vec3(p.x * cy - p.z * sy, p.y, p.x * sy + p.z * cy));
}

float ridgeHeight(float az) {
    float h = 0.028 + 0.022 * sin(az * 3.0 + 0.4)
            + 0.014 * sin(az * 7.0 - 1.2)
            + 0.008 * sin(az * 15.0 + 2.1);
    return max(0.012, h);
}

vec3 sampleSky(vec3 dir, float time) {
    float elev = clamp(dir.y, 0.0, 1.0);
    float az = atan(dir.x, -dir.z);

    // 基础深空与暮光渐变
    vec3 zenithNight = vec3(0.012, 0.024, 0.068);
    vec3 midNight = vec3(0.026, 0.056, 0.132);
    vec3 horizonNight = vec3(0.072, 0.118, 0.215);

    vec3 zenithDusk = vec3(0.040, 0.062, 0.165);
    vec3 midDusk = vec3(0.115, 0.125, 0.285);
    vec3 horizonDusk = vec3(0.365, 0.220, 0.255);

    float tNight = clamp((uNightDepth - 0.25) / 0.75, 0.0, 1.0);
    vec3 zenith = mix(zenithDusk, zenithNight, tNight);
    vec3 midCol = mix(midDusk, midNight, tNight);
    vec3 horiz = mix(horizonDusk, horizonNight, tNight);

    vec3 sky = mix(horiz, midCol, smoothstep(0.0, 0.30, elev));
    sky = mix(sky, zenith, smoothstep(0.22, 0.88, elev));

    // 低仰角薄雾气辉
    float airglow = exp(-elev * 7.5) * mix(0.22, 0.10, tNight);
    sky += mix(vec3(0.32, 0.18, 0.16), vec3(0.08, 0.22, 0.38), tNight) * airglow;

    // 3D FBM 银河带 + 暗尘埃裂谷
    vec3 galDir = dir;
    float tilt = 0.56;
    float ct = cos(tilt);
    float st = sin(tilt);
    vec3 g = vec3(galDir.x, galDir.y * ct - galDir.z * st, galDir.y * st + galDir.z * ct);
    float band = exp(-abs(g.y - 0.16 * sin(g.x * 2.2)) * 4.8);
    if (band > 0.01 && uPlanetMode < 0.99) {
        float n1 = fbm3(g * 3.4 + vec3(0.0, 0.0, time * 0.002));
        float n2 = fbm3(g * 8.2 + vec3(2.4, -1.3, 0.0));
        float dust = smoothstep(0.40, 0.70, n2);
        float coreMask = smoothstep(-0.3, 0.8, -g.z * 0.7 + g.x * 0.4);
        vec3 mwCold = vec3(0.16, 0.28, 0.54);
        vec3 mwWarm = vec3(0.55, 0.43, 0.34);
        vec3 mwColor = mix(mwCold, mwWarm, coreMask * 0.58);
        float mwStrength = band * smoothstep(0.28, 0.82, n1) * (1.0 - dust * 0.58);
        sky += mwColor * mwStrength * mix(0.22, 0.72, tNight) * (1.0 - uPlanetMode * 0.45);

        // 微弱深空玫瑰/青色发射星云点缀
        float nebula = smoothstep(0.62, 0.88, fbm3(g * 5.2 + vec3(5.1, 2.2, 0.4)));
        sky += vec3(0.12, 0.34, 0.48) * nebula * band * 0.32 * tNight;
    }

    // M45 昴星团淡蓝反射星云
    vec3 m45Dir = normalize(vec3(-0.74, 0.35, -0.57));
    float m45Dot = max(dot(dir, m45Dir), 0.0);
    sky += vec3(0.18, 0.34, 0.65) * pow(m45Dot, 120.0) * 0.65 * tNight;

    // 真实月球与月相 + 大气月晕（非行星近景模式显示）
    if (uPlanetMode < 0.5) {
        vec3 moonDir = normalize(uMoonDir);
        float md = dot(dir, moonDir);
        if (moonDir.y > -0.15) {
            float halo = pow(max(md, 0.0), 42.0) * 0.34 + pow(max(md, 0.0), 6.0) * 0.06;
            float moonVis = smoothstep(-0.1, 0.08, moonDir.y);
            float illum = 0.5 - 0.5 * cos(uMoonPhase * 2.0 * PI);
            sky += vec3(0.58, 0.72, 0.96) * halo * moonVis * (0.35 + 0.65 * illum);

            float angularR = 0.036;
            float cosR = cos(angularR);
            if (md > cosR) {
                vec3 right = normalize(cross(vec3(0.0, 1.0, 0.0), moonDir));
                vec3 up = normalize(cross(moonDir, right));
                vec2 mUv = vec2(dot(dir - moonDir, right), dot(dir - moonDir, up)) / angularR;
                float r2 = dot(mUv, mUv);
                if (r2 < 1.0) {
                    vec3 n = normalize(vec3(mUv, sqrt(1.0 - r2)));
                    float phaseAngle = uMoonPhase * 2.0 * PI;
                    // 光照方向绕 Y 轴随月相角旋转
                    vec3 sunOnMoon = normalize(vec3(sin(phaseAngle), 0.08, -cos(phaseAngle)));
                    float diff = smoothstep(-0.08, 0.16, dot(n, sunOnMoon));
                    float mare = 0.80 + 0.20 * fbm3(n * 3.6 + vec3(1.2, 4.7, 0.0));
                    vec3 moonCol = vec3(0.96, 0.95, 0.90) * mare * (0.08 + 0.92 * diff);
                    float edgeAa = smoothstep(1.0, 0.92, sqrt(r2));
                    sky = mix(sky, moonCol * 1.45, edgeAa * moonVis);
                }
            }
        }
    }

    // 远山剪影（极地静谧质感）
    if (uPlanetMode < 0.5 && uFocusTrailMode < 0.5) {
        float rh = ridgeHeight(az);
        float mtnMask = smoothstep(rh + 0.008, rh - 0.004, dir.y);
        vec3 mtnCol = vec3(0.010, 0.018, 0.036);
        sky = mix(sky, mtnCol, mtnMask * 0.96);
    }

    return sky;
}

/** 专注计时器专用：极轴旋转星轨与柔和流星雨背景。 */
vec3 renderFocusTrail(vec2 uv, float time) {
    vec2 aspect = vec2(uResolution.x / max(uResolution.y, 1.0), 1.0);
    vec2 p = (uv - vec2(0.5, 0.62)) * aspect;
    float r = length(p);
    float ang = atan(p.y, p.x);

    vec3 bg = mix(vec3(0.012, 0.024, 0.062), vec3(0.036, 0.072, 0.155), clamp(1.0 - uv.y * 0.92, 0.0, 1.0));
    // 淡淡极光气辉
    float aurora = exp(-abs(uv.y - 0.18 - 0.06 * sin(uv.x * 5.0 + time * 0.25)) * 7.0);
    bg += vec3(0.05, 0.22, 0.34) * aurora * 0.35;

    // 32 层同心弧形星轨
    vec3 trails = vec3(0.0);
    for (int i = 0; i < 28; i++) {
        float fi = float(i);
        float radius = 0.06 + fi * 0.036 + 0.012 * sin(fi * 3.7);
        float dist = abs(r - radius);
        float ring = exp(-dist * dist * 420000.0);
        if (ring > 0.002) {
            float speed = 0.045 + 0.015 * sin(fi * 2.1);
            float head = fract(fi * 0.618 + time * speed / (2.0 * PI)) * 2.0 * PI - PI;
            float delta = mod(head - ang + 3.0 * PI, 2.0 * PI);
            float arcLen = 0.55 + 1.15 * hash21(vec2(fi, 1.7));
            float tail = smoothstep(arcLen, 0.0, delta) * step(delta, arcLen);
            float headGlow = exp(-delta * delta * 650.0) * 1.4;
            vec3 starHue = mix(vec3(0.65, 0.80, 1.0), vec3(1.0, 0.86, 0.68), hash21(vec2(fi, 9.3)));
            trails += starHue * ring * (tail * 0.52 + headGlow * 0.95);
        }
    }

    // 周期流星雨（每 7 秒划过一颗）
    float meteorPeriod = 7.0;
    float mPhase = fract(time / meteorPeriod);
    float mSeed = floor(time / meteorPeriod);
    vec2 mStart = vec2(hash21(vec2(mSeed, 1.1)) * 0.8 - 0.1, 0.88 - hash21(vec2(mSeed, 2.3)) * 0.25);
    vec2 mDir = normalize(vec2(-0.78, -0.45));
    float mProg = smoothstep(0.0, 0.16, mPhase);
    vec2 mHead = mStart + mDir * mProg * 0.72;
    vec2 toP = uv - mHead;
    float proj = dot(toP, -mDir);
    float perp = length(toP - (-mDir) * proj);
    float meteorFade = smoothstep(0.0, 0.03, mPhase) * smoothstep(0.20, 0.10, mPhase);
    if (proj > 0.0 && proj < 0.22 && meteorFade > 0.01) {
        float streak = exp(-perp * perp * 380000.0) * smoothstep(0.22, 0.0, proj);
        trails += vec3(0.85, 0.94, 1.0) * streak * meteorFade * 2.2;
    }

    // 中心北极星微光
    float polaris = exp(-r * r * 6500.0) * 0.85 + exp(-r * r * 280.0) * 0.16;
    trails += vec3(0.88, 0.93, 1.0) * polaris;

    return bg + trails;
}

void main() {
    if (uFocusTrailMode > 0.5) {
        fragColor = vec4(renderFocusTrail(vUv, uTime), 1.0);
        return;
    }

    vec3 dir = rayFromUv(vUv);

    if (uPlanetMode > 0.5 || dir.y >= 0.0) {
        vec3 sky = sampleSky(vec3(dir.x, max(dir.y, 0.0), dir.z), uTime);
        if (uPlanetMode > 0.5 && dir.y < 0.0) {
            // 行星舞台模式：下半部融入深空星雾而非湖面
            vec3 deepCol = vec3(0.008, 0.015, 0.042);
            sky = mix(sky, deepCol, smoothstep(0.0, -0.55, dir.y));
        }
        fragColor = vec4(sky, 1.0);
        return;
    }

    // 下半部：实时涟漪水面菲涅尔倒影
    float waterDepth = clamp(-dir.y * 2.6, 0.0, 1.0);
    vec2 wUv = vec2(vUv.x, clamp(vUv.y * 2.2, 0.0, 1.0));
    float hC = texture(uWaterTex, wUv).r * 2.0 - 1.0;
    float hR = texture(uWaterTex, wUv + vec2(0.008, 0.0)).r * 2.0 - 1.0;
    float hU = texture(uWaterTex, wUv + vec2(0.0, 0.008)).r * 2.0 - 1.0;

    // 叠加细腻程序化微波纹，避免静止时完全平坦
    float microX = sin(dir.x * 95.0 / (0.18 + waterDepth) + uTime * 1.4) * 0.008;
    float microY = cos(dir.z * 78.0 / (0.18 + waterDepth) - uTime * 1.1) * 0.010;
    vec2 rippleGrad = vec2((hR - hC) * 1.8 + microX, (hU - hC) * 1.8 + microY);

    vec3 reflDir = normalize(vec3(dir.x + rippleGrad.x * 0.25, -dir.y + abs(rippleGrad.y) * 0.22, dir.z));
    vec3 reflSky = sampleSky(reflDir, uTime);

    // 菲涅尔反射 + 水体深蓝吸光
    float fresnel = 0.18 + 0.80 * pow(clamp(1.0 + dir.y, 0.0, 1.0), 3.6);
    vec3 waterTint = vec3(0.014, 0.036, 0.072);
    vec3 water = mix(waterTint, reflSky * vec3(0.76, 0.85, 0.98), fresnel);

    // 月光水面碎金波光长廊
    vec3 moonDir = normalize(uMoonDir);
    if (moonDir.y > 0.02) {
        vec2 mProj = normalize(moonDir.xz + vec2(1e-4));
        vec2 rProj = normalize(dir.xz + vec2(1e-4));
        float align = max(dot(mProj, rProj), 0.0);
        float glitter = pow(align, 42.0) * smoothstep(0.0, 0.12, -dir.y) *
                        (0.45 + 0.55 * sin(wUv.y * 160.0 + uTime * 2.5 + hC * 12.0));
        water += vec3(0.70, 0.82, 1.0) * glitter * 0.55 * (0.4 + 0.6 * (0.5 - 0.5 * cos(uMoonPhase * 2.0 * PI)));
    }

    // 地平线水岸微柔融合
    float seam = smoothstep(-0.016, 0.0, dir.y);
    vec3 shoreGlow = vec3(0.025, 0.048, 0.095);
    water = mix(water, shoreGlow, seam * 0.65);

    fragColor = vec4(water, 1.0);
}
"""

    /** Pass 3A：真彩恒星 + 闪烁 + 十字衍射星芒 + 湖面镜像倒影顶点着色器。 */
    const val STARRY_STARS_VERT = """#version 300 es
precision highp float;

layout(location = 0) in vec3 aDir;
layout(location = 1) in vec3 aColor;
layout(location = 2) in float aMag;
layout(location = 3) in float aPhase;
layout(location = 4) in float aIsHero;
layout(location = 5) in float aLit; // 1.0=已点亮/普通背景星, 0.35=未点亮星座槽位

uniform vec2 uResolution;
uniform float uTime;
uniform float uYaw;
uniform float uPitch;
uniform float uFov;
uniform float uReflectPass;   // 0=天空真星, 1=湖面倒影
uniform float uPointScale;    // 按 DPI 与画质缩放

out vec3 vColor;
out float vAlpha;
out float vIsHero;

void main() {
    vec3 d = aDir;
    if (uReflectPass > 0.5) {
        d.y = -d.y;
        // 轻微水波水平扰动
        d.x += sin(uTime * 1.8 + aPhase * 3.0) * 0.0025;
    }

    // 旋转至相机空间（先 -Yaw，再 -Pitch）
    float cy = cos(-uYaw);
    float sy = sin(-uYaw);
    vec3 p = vec3(d.x * cy - d.z * sy, d.y, d.x * sy + d.z * cy);

    float cp = cos(-uPitch);
    float sp = sin(-uPitch);
    vec3 cam = vec3(p.x, p.y * cp - p.z * sp, p.y * sp + p.z * cp);

    if (cam.z >= -0.02) {
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        gl_PointSize = 0.0;
        vAlpha = 0.0;
        return;
    }

    float aspect = uResolution.x / max(uResolution.y, 1.0);
    float f = 1.0 / tan(uFov * 0.5);
    float ndcX = (cam.x / (-cam.z)) * (f / aspect);
    float ndcY = (cam.y / (-cam.z)) * f;

    gl_Position = vec4(ndcX, ndcY, 0.0, 1.0);

    float twinkle = 0.78 + 0.22 * sin(uTime * (1.2 + fract(aPhase) * 2.1) + aPhase);
    float bright = clamp(exp(-0.42 * (aMag + 0.4)) * 1.65, 0.14, 2.4);
    float baseSize = clamp(bright * 4.8 + aIsHero * 9.5, 2.0, 30.0) * uPointScale;

    if (aLit > 0.99 && aIsHero > 0.9) {
        baseSize *= 1.25;
    }

    gl_PointSize = baseSize;
    vColor = aColor;
    vIsHero = aIsHero;
    float reflectAtten = (uReflectPass > 0.5) ? 0.52 * smoothstep(0.0, -0.35, d.y) : 1.0;
    float horizonFade = smoothstep(0.0, 0.08, abs(aDir.y));
    vAlpha = clamp(bright * twinkle * aLit * reflectAtten * horizonFade, 0.0, 1.5);
}
"""

    const val STARRY_STARS_FRAG = """#version 300 es
precision highp float;
in vec3 vColor;
in float vAlpha;
in float vIsHero;
out vec4 fragColor;

void main() {
    if (vAlpha <= 0.004) discard;
    vec2 uv = gl_PointCoord * 2.0 - 1.0;
    float r = length(uv);
    if (r > 1.0) discard;

    // 致密亮核 + 柔和指数光晕
    float core = exp(-r * r * 22.0);
    float halo = exp(-r * r * 5.2) * 0.45;
    float intensity = core + halo;

    // 亮星十字衍射星芒
    if (vIsHero > 0.45) {
        float sx = exp(-abs(uv.y) * 18.0) * exp(-abs(uv.x) * 2.8);
        float sy = exp(-abs(uv.x) * 18.0) * exp(-abs(uv.y) * 2.8);
        intensity += (sx + sy) * 0.55 * vIsHero;
    }

    vec3 col = mix(vColor, vec3(1.0), core * 0.65) * intensity * vAlpha;
    fragColor = vec4(col, 1.0);
}
"""

    /** Pass 3B：88 星座连线着色器（支持按点亮比例与聚焦高亮柔和发光）。 */
    const val STARRY_LINES_VERT = """#version 300 es
precision highp float;

layout(location = 0) in vec3 aDir;
layout(location = 1) in float aAlpha;

uniform vec2 uResolution;
uniform float uYaw;
uniform float uPitch;
uniform float uFov;
uniform float uReflectPass;

out float vAlpha;

void main() {
    vec3 d = aDir;
    if (uReflectPass > 0.5) d.y = -d.y;

    float cy = cos(-uYaw);
    float sy = sin(-uYaw);
    vec3 p = vec3(d.x * cy - d.z * sy, d.y, d.x * sy + d.z * cy);

    float cp = cos(-uPitch);
    float sp = sin(-uPitch);
    vec3 cam = vec3(p.x, p.y * cp - p.z * sp, p.y * sp + p.z * cp);

    if (cam.z >= -0.04) {
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        vAlpha = 0.0;
        return;
    }

    float aspect = uResolution.x / max(uResolution.y, 1.0);
    float f = 1.0 / tan(uFov * 0.5);
    gl_Position = vec4((cam.x / (-cam.z)) * (f / aspect), (cam.y / (-cam.z)) * f, 0.0, 1.0);
    vAlpha = aAlpha * ((uReflectPass > 0.5) ? 0.34 : 1.0);
}
"""

    const val STARRY_LINES_FRAG = """#version 300 es
precision highp float;
in float vAlpha;
out vec4 fragColor;
void main() {
    if (vAlpha <= 0.005) discard;
    fragColor = vec4(vec3(0.56, 0.78, 1.0) * vAlpha, vAlpha);
}
"""

    /**
     * Pass 4A：解析光线求交太阳系八大行星（含 FBM 湍流云带、大气瑞利散射辉光、土星/天王星带阴影卡西尼光环）。
     */
    const val STARRY_PLANET_FRAG = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;

uniform vec2 uResolution;
uniform float uTime;
uniform float uPlanetBlend;     // 0=完全隐藏, 1=完全呈现
uniform float uPlanetScale;
uniform vec3 uBaseColor;
uniform vec3 uBandColor;
uniform vec3 uAtmoColor;
uniform float uBandFreq;
uniform float uCloudStrength;
uniform float uHasRings;
uniform float uRingInner;
uniform float uRingOuter;
uniform vec3 uRingColor;
uniform float uAxialTiltRad;
uniform float uRotSpeed;

float hash31(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise3(vec3 x) {
    vec3 i = floor(x);
    vec3 f = fract(x);
    f = f * f * (3.0 - 2.0 * f);
    float n000 = hash31(i + vec3(0,0,0));
    float n100 = hash31(i + vec3(1,0,0));
    float n010 = hash31(i + vec3(0,1,0));
    float n110 = hash31(i + vec3(1,1,0));
    float n001 = hash31(i + vec3(0,0,1));
    float n101 = hash31(i + vec3(1,0,1));
    float n011 = hash31(i + vec3(0,1,1));
    float n111 = hash31(i + vec3(1,1,1));
    return mix(
        mix(mix(n000, n100, f.x), mix(n010, n110, f.x), f.y),
        mix(mix(n001, n101, f.x), mix(n011, n111, f.x), f.y),
        f.z
    );
}

float fbm(vec3 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * noise3(p);
        p *= 2.08;
        a *= 0.5;
    }
    return v;
}

mat3 rotX(float a) {
    float c = cos(a), s = sin(a);
    return mat3(1,0,0, 0,c,-s, 0,s,c);
}

mat3 rotZ(float a) {
    float c = cos(a), s = sin(a);
    return mat3(c,-s,0, s,c,0, 0,0,1);
}

mat3 rotY(float a) {
    float c = cos(a), s = sin(a);
    return mat3(c,0,s, 0,1,0, -s,0,c);
}

void main() {
    if (uPlanetBlend <= 0.01) discard;

    float aspect = uResolution.x / max(uResolution.y, 1.0);
    // 将行星略微偏上摆放，避开底部玻璃控制卡
    vec2 p = (vUv - vec2(0.5, 0.57)) * vec2(aspect, 1.0) * 2.0;

    float rad = 0.44 * uPlanetScale * mix(0.65, 1.0, uPlanetBlend);
    vec3 ro = vec3(0.0, 0.0, 3.2);
    vec3 rd = normalize(vec3(p, -2.5));
    vec3 sunDir = normalize(vec3(0.72, 0.36, 0.58));

    // 行星自转与轴倾角矩阵
    mat3 planetTilt = rotX(0.32) * rotZ(uAxialTiltRad);
    mat3 invTilt = transpose(planetTilt);

    // 1. 解析光线-球体求交
    float b = dot(ro, rd);
    float c = dot(ro, ro) - rad * rad;
    float disc = b * b - c;
    float tSphere = (disc >= 0.0) ? (-b - sqrt(disc)) : 1e9;

    // 2. 解析光线-行星环平面求交（带卡西尼环缝与球体遮挡阴影）
    float tRing = 1e9;
    vec4 ringCol = vec4(0.0);
    if (uHasRings > 0.5) {
        vec3 nRing = planetTilt * vec3(0.0, 1.0, 0.0);
        float denom = dot(rd, nRing);
        if (abs(denom) > 1e-4) {
            float tr = -dot(ro, nRing) / denom;
            if (tr > 0.0) {
                vec3 hitR = ro + rd * tr;
                float distR = length(hitR) / rad;
                if (distR >= uRingInner && distR <= uRingOuter) {
                    tRing = tr;
                    float rn = (distR - uRingInner) / max(uRingOuter - uRingInner, 0.001);
                    float fineBands = 0.65 + 0.35 * sin(rn * 48.0) * cos(rn * 17.0);
                    float cassiniGap = 1.0 - 0.78 * exp(-pow((rn - 0.64) / 0.045, 2.0));
                    float ringAlpha = smoothstep(0.0, 0.08, rn) * smoothstep(1.0, 0.88, rn) * cassiniGap * 0.82;
                    // 球体投射到环上的阴影
                    float projSun = dot(hitR, sunDir);
                    float shadow = 1.0;
                    if (projSun < 0.0) {
                        vec3 perpS = hitR - sunDir * projSun;
                        shadow = smoothstep(rad * 0.96, rad * 1.08, length(perpS));
                    }
                    ringCol = vec4(uRingColor * fineBands * (0.20 + 0.95 * shadow), ringAlpha);
                }
            }
        }
    }

    vec3 outRgb = vec3(0.0);
    float outAlpha = 0.0;

    // 环后半段（被球体遮挡）
    bool ringInFront = tRing < tSphere;
    if (!ringInFront && ringCol.a > 0.01) {
        outRgb = ringCol.rgb;
        outAlpha = ringCol.a;
    }

    // 球体着色
    if (disc >= 0.0) {
        vec3 hit = ro + rd * tSphere;
        vec3 n = normalize(hit);
        vec3 localN = rotY(uTime * uRotSpeed) * (invTilt * n);

        float lat = localN.y;
        float turbulence = fbm(localN * 3.8 + vec3(0.0, uTime * 0.012, 0.0));
        float bandWave = 0.5 + 0.5 * sin((lat + (turbulence - 0.5) * 0.34) * uBandFreq * PI);
        vec3 surf = mix(uBaseColor, uBandColor, bandWave * 0.78 + turbulence * 0.22);

        // 细腻云层漩涡
        float cloud = smoothstep(0.45, 0.82, fbm(localN * 5.6 + vec3(1.5, 0.0, -uTime * 0.025)));
        surf = mix(surf, vec3(0.95, 0.97, 1.0), cloud * uCloudStrength * 0.55);

        float ndl = dot(n, sunDir);
        float diffuse = smoothstep(-0.18, 0.88, ndl);
        float rim = pow(clamp(1.0 - max(dot(n, -rd), 0.0), 0.0, 1.0), 3.2);
        float litRim = rim * (0.30 + 0.70 * smoothstep(-0.3, 0.6, ndl));

        vec3 planetLit = surf * (0.04 + 1.08 * diffuse) + uAtmoColor * litRim * 0.95;
        float edgeAa = smoothstep(0.0, 0.008, sqrt(disc));

        outRgb = mix(outRgb, planetLit, edgeAa);
        outAlpha = max(outAlpha, edgeAa);
    } else {
        // 球外大气瑞利光晕
        float closest = length(ro + rd * max(-b, 0.0));
        float glow = exp(-(closest - rad) * 8.5) * 0.52;
        outRgb = mix(outRgb, uAtmoColor * glow + outRgb, clamp(glow, 0.0, 1.0));
        outAlpha = max(outAlpha, clamp(glow * 0.85, 0.0, 1.0));
    }

    // 环前半段（遮挡球体表面）
    if (ringInFront && ringCol.a > 0.01) {
        outRgb = mix(outRgb, ringCol.rgb, ringCol.a);
        outAlpha = max(outAlpha, ringCol.a);
    }

    outAlpha *= uPlanetBlend;
    if (outAlpha <= 0.005) discard;
    fragColor = vec4(outRgb, outAlpha);
}
"""

    /** Pass 4B：行星抵达螺旋粒子特效（160 颗）。 */
    const val STARRY_PARTICLE_VERT = """#version 300 es
precision highp float;
layout(location = 0) in vec2 aSeed; // x=角度相位, y=径向比例

uniform float uProgress; // 0->1 切入爆发收敛
uniform float uTime;
uniform vec2 uResolution;

out float vAlpha;

void main() {
    if (uProgress <= 0.0 || uProgress >= 1.0) {
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        gl_PointSize = 0.0;
        vAlpha = 0.0;
        return;
    }
    float aspect = uResolution.x / max(uResolution.y, 1.0);
    float eased = 1.0 - pow(1.0 - uProgress, 3.0);
    float r = mix(0.95, 0.16, eased) * (0.45 + 0.75 * aSeed.y);
    float ang = aSeed.x + eased * 4.5 + uTime * 0.3;
    vec2 pos = vec2(cos(ang) * r / aspect, sin(ang) * r + 0.14);

    gl_Position = vec4(pos, 0.0, 1.0);
    gl_PointSize = mix(14.0, 4.0, uProgress) * (0.6 + 0.7 * aSeed.y);
    vAlpha = sin(uProgress * 3.14159265) * 0.92;
}
"""

    const val STARRY_PARTICLE_FRAG = """#version 300 es
precision highp float;
in float vAlpha;
uniform vec3 uAtmoColor;
out vec4 fragColor;

void main() {
    if (vAlpha <= 0.005) discard;
    vec2 uv = gl_PointCoord * 2.0 - 1.0;
    float d = dot(uv, uv);
    if (d > 1.0) discard;
    float glow = exp(-d * 4.8);
    fragColor = vec4(mix(uAtmoColor, vec3(1.0), glow * 0.5) * glow * vAlpha * 1.4, 1.0);
}
"""

    /** Pass 5A：HDR 高光提取，供 Bloom 泛光模糊。 */
    const val STARRY_BLOOM_EXTRACT_FRAG = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;
uniform sampler2D uSceneTex;

void main() {
    vec3 col = texture(uSceneTex, vUv).rgb;
    float luma = dot(col, vec3(0.2126, 0.7152, 0.0722));
    float mask = smoothstep(0.42, 0.96, luma);
    fragColor = vec4(col * mask, 1.0);
}
"""

    /** Pass 5B：分离式高斯泛光模糊。 */
    const val STARRY_BLOOM_BLUR_FRAG = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;
uniform sampler2D uTex;
uniform vec2 uDir; // (texelX, 0) 或 (0, texelY)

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

    /** Pass 6：最终合成（Bloom 叠加 + ACES Filmic 色调映射 + 暗角 + 8-bit 抖动去色带）。 */
    const val STARRY_COMPOSITE_FRAG = """#version 300 es
precision highp float;
in vec2 vUv;
out vec4 fragColor;

uniform sampler2D uSceneTex;
uniform sampler2D uBloomTex;
uniform float uBloomStrength;

vec3 acesFilm(vec3 x) {
    float a = 2.51;
    float b = 0.03;
    float c = 2.43;
    float d = 0.59;
    float e = 0.14;
    return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

void main() {
    vec3 scene = texture(uSceneTex, vUv).rgb;
    vec3 bloom = texture(uBloomTex, vUv).rgb;
    vec3 hdr = scene + bloom * uBloomStrength;

    // 柔和暗角增强沉浸感
    vec2 d = vUv - 0.5;
    float vig = 1.0 - dot(d, d) * 0.34;
    hdr *= vig;

    vec3 mapped = acesFilm(hdr);
    // 线性 -> sRGB 近似
    vec3 srgb = pow(max(mapped, vec3(0.0)), vec3(1.0 / 2.2));
    // 微量蓝噪声抖动消除暗部色带
    float dither = (fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) - 0.5) / 255.0;
    fragColor = vec4(clamp(srgb + dither, 0.0, 1.0), 1.0);
}
"""
}
