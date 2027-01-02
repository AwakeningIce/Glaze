#version 300 es
precision highp float;
precision highp int;
precision highp sampler2D;

uniform int face;
uniform int size;
uniform int triCount;
uniform sampler2D triData;

out vec4 fragColor;

vec4 fetchTri(int idx) {
    return texelFetch(triData, ivec2(idx % 1024, idx / 1024), 0);
}

vec3 cubeDirection(int f, vec2 uv) {
    vec2 c = uv * 2.0 - 1.0;
    if (f == 0) return vec3(1.0, -c.y, -c.x);
    if (f == 1) return vec3(-1.0, -c.y, c.x);
    if (f == 2) return vec3(c.x, 1.0, c.y);
    if (f == 3) return vec3(c.x, -1.0, -c.y);
    if (f == 4) return vec4(c.x, -c.y, 1.0, 0.0).xyz;
    return vec3(-c.x, -c.y, -1.0);
}

void main() {
    vec2 uv = gl_FragCoord.xy / float(size);
    vec3 dir = normalize(cubeDirection(face, uv));
    int dirQuadMask = 0;
    if (dir.x >= -0.02 && dir.y >= -0.02) dirQuadMask |= 1;
    if (dir.x <= 0.02 && dir.y >= -0.02) dirQuadMask |= 2;
    if (dir.x <= 0.02 && dir.y <= 0.02) dirQuadMask |= 4;
    if (dir.x >= -0.02 && dir.y <= 0.02) dirQuadMask |= 8;

    float bestDist = 1e8;
    vec3 bestN = dir;
    for (int t = 0; t < triCount; ++t) {
        int base = t * 4;
        vec4 d0 = fetchTri(base);
        if ((int(d0.w + 0.5) & dirQuadMask) == 0) continue;
        vec3 v0 = d0.xyz;
        vec3 v1 = fetchTri(base + 1).xyz;
        vec3 v2 = fetchTri(base + 2).xyz;
        vec3 e1 = v1 - v0;
        vec3 e2 = v2 - v0;
        vec3 p = cross(dir, e2);
        float det = dot(e1, p);
        if (abs(det) < 1e-9) continue;
        vec3 offset = -v0;
        float u = dot(offset, p) / det;
        if (u < -1e-5 || u > 1.00001) continue;
        vec3 q = cross(offset, e1);
        float v = dot(dir, q) / det;
        if (v < -1e-5 || u + v > 1.00001) continue;
        float d = dot(e2, q) / det;
        if (d < 1e-4 || d >= bestDist) continue;
        bestDist = d;
        bestN = fetchTri(base + 3).xyz;
    }

    vec4 plane = vec4(dir, 1.0);
    if (bestDist < 1e7) {
        vec3 n = dot(bestN, dir) < 0.0 ? -bestN : bestN;
        plane = vec4(n, dot(n, dir * bestDist));
    }
    fragColor = plane;
}
