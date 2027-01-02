#version 300 es
// Semi-implicit Euler step of dispersive water waves — port of
// starryWaterRippleStep in StarrySkyWaterRippleShaders.metal.
// state.rg = height, velocity. Full-field pass (tile dispatch is Metal-specific).
precision highp float;
precision highp sampler2D;
uniform sampler2D state;
uniform sampler2D rows; // one texel per simulation row: c^2, beta/16, nu
uniform vec4 drops[8];
uniform vec4 parameters; // x=dt, y=damping, z=activityThreshold, w=dropCount
out vec4 fragColor;

float dropHeight(ivec2 cell, int width, int height, int dropCount) {
    float h = 0.0;
    vec2 size = vec2(float(width), float(height));
    vec2 uv = (vec2(cell) + 0.5) / size;
    for (int index = 0; index < 8; index++) {
        if (index >= dropCount) break;
        vec4 drop = drops[index];
        vec2 delta = uv - drop.xy;
        delta.x -= floor(delta.x + 0.5);
        vec2 cells = delta * size;
        float q = dot(cells, cells) / (2.0 * drop.w * drop.w);
        if (q < 8.0) h += drop.z * (1.0 - q) * exp(-q);
    }
    return h;
}

ivec2 wrapCell(ivec2 cell, int width, int height) {
    cell.x = cell.x & (width - 1);
    cell.y = clamp(cell.y, 0, height - 1);
    return cell;
}

vec2 fetch(ivec2 cell, int width, int height) {
    return texelFetch(state, wrapCell(cell, width, height), 0).rg;
}

void main() {
    ivec2 gid = ivec2(gl_FragCoord.xy);
    int width = textureSize(state, 0).x;
    int height = textureSize(state, 0).y;

    float dt = parameters.x;
    float damping = parameters.y;
    int dropCount = int(parameters.w + 0.5);
    vec4 row = texelFetch(rows, ivec2(gid.y, 0), 0);

    vec2 s = fetch(gid, width, height);
    vec2 e = fetch(gid + ivec2(1, 0), width, height);
    vec2 w = fetch(gid + ivec2(-1, 0), width, height);
    vec2 n = fetch(gid + ivec2(0, 1), width, height);
    vec2 so = fetch(gid + ivec2(0, -1), width, height);
    float laplacian = e.x + w.x + n.x + so.x - 4.0 * s.x;
    float velocityLaplacian = e.y + w.y + n.y + so.y - 4.0 * s.y;
    float biharmonic = 0.0;
    if (row.y > 0.0) {
        float axis2 = fetch(gid + ivec2(2, 0), width, height).x
            + fetch(gid + ivec2(-2, 0), width, height).x
            + fetch(gid + ivec2(0, 2), width, height).x
            + fetch(gid + ivec2(0, -2), width, height).x;
        float diagonal2 = fetch(gid + ivec2(2, 2), width, height).x
            + fetch(gid + ivec2(2, -2), width, height).x
            + fetch(gid + ivec2(-2, 2), width, height).x
            + fetch(gid + ivec2(-2, -2), width, height).x;
        float axis4 = fetch(gid + ivec2(4, 0), width, height).x
            + fetch(gid + ivec2(-4, 0), width, height).x
            + fetch(gid + ivec2(0, 4), width, height).x
            + fetch(gid + ivec2(0, -4), width, height).x;
        biharmonic = 20.0 * s.x - 8.0 * axis2 + 2.0 * diagonal2 + axis4;
    }
    s.y = (s.y + (laplacian * row.x - biharmonic * row.y + velocityLaplacian * row.z) * dt) * damping;
    s.x += s.y * dt;
    if (dropCount > 0) {
        s.x += dropHeight(gid, width, height, dropCount);
    }
    fragColor = vec4(s, 0.0, 1.0);
}
