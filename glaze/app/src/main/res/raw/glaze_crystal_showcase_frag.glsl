// StarPause iOS glassShowcaseCrystalFragment: diamondTrace against shape + studio cubes.
in vec3 vNormal,vView,vLocal,vBarycentric;
flat in vec3 vLocalNormal,vEdgeMask,vFaceNormal;
out vec4 fragColor;

vec3 glassShowcaseSample(CrystalStarOut s, vec2 offset) {
    s.local += dFdx(s.local) * offset.x + dFdy(s.local) * offset.y;
    s.view += dFdx(s.view) * offset.x + dFdy(s.view) * offset.y;
    vec3 color = max(diamondTrace(s), 0.0);
    return color / (1.0 + max3(color.r, color.g, color.b));
}

void main() {
    if(dot(vFaceNormal,vView)>=0.0) discard;
    CrystalStarOut s=CrystalStarOut(vNormal,vView,vLocal,vLocalNormal,vBarycentric,vEdgeMask);
    // Two diagonal rays match iOS when projection.z > 1.5; Android showcase always uses 2.
    vec3 compressed = 0.5 * (
        glassShowcaseSample(s, vec2(-0.25, -0.25)) +
        glassShowcaseSample(s, vec2(0.25, 0.25)));
    fragColor = vec4(compressed, 1.0);
}
