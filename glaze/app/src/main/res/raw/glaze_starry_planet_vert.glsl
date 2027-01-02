#version 300 es
precision highp float;
precision highp int;
precision highp sampler2D;
uniform vec4 uMaterial[40];
#define uQuad uMaterial[0]
#define uBodyX uMaterial[1]
#define uBodyY uMaterial[2]
#define uBodyZ uMaterial[3]
#define uLight uMaterial[4]
#define uColorR uMaterial[5]
#define uColorG uMaterial[6]
#define uColorB uMaterial[7]
#define uShadowTint uMaterial[8]
#define uShadowLift uMaterial[9]
#define uLimbTint uMaterial[10]
#define uHazeLit uMaterial[11]
#define uHazeDark uMaterial[12]
#define uRimColor uMaterial[13]
#define uHeightWeights uMaterial[14]
#define uGlowColor uMaterial[15]
#define uGlowWeights uMaterial[16]
#define uGlowAndOpal uMaterial[17]
#define uOpalA uMaterial[18]
#define uOpalB uMaterial[19]
#define uHaloColor uMaterial[20]
#define uHalo uMaterial[21]
#define uRingNormal uMaterial[22]
#define uRing uMaterial[23]
#define uRingShadowTint uMaterial[24]
#define uRingAxisX uMaterial[25]
#define uRingAxisZ uMaterial[26]
#define uRingOrbit uMaterial[27]
#define uRingAges uMaterial[28]
#define uRingSeeds uMaterial[29]
#define uCloudColor uMaterial[30]
#define uCloudShade uMaterial[31]
#define uCloud uMaterial[32]
#define uCloudNoise uMaterial[33]
#define uCloudLayer0 uMaterial[34]
#define uCloudLayer1 uMaterial[35]
#define uCloudLayer2 uMaterial[36]
#define uCloudLook0 uMaterial[37]
#define uCloudLook1 uMaterial[38]
#define uCloudLook2 uMaterial[39]

uniform vec4 uPlacement; // center NDC, body radius px, readback Y sign
uniform vec4 uAxes;      // screen-right and screen-up unit vectors (Y up)
uniform vec2 uViewport;
const vec2 corners[4] = vec2[4](vec2(-1,-1), vec2(1,-1), vec2(-1,1), vec2(1,1));
vec2 screenNdc(vec2 local, vec2 pixelOffset) {
    vec2 delta = (local.x * uAxes.xy + local.y * uAxes.zw) * uPlacement.z + pixelOffset;
    return uPlacement.xy + delta * 2.0 / uViewport;
}
out vec2 vLocal;
out vec2 vNdc;
flat out vec2 vLightOnScreen;
flat out float vRadiusInPixels;
void main() {
    vLocal = corners[gl_VertexID] * uQuad.x;
    vRadiusInPixels = uPlacement.z;
    vec2 light = uLight.x * uAxes.xy + uLight.y * uAxes.zw;
    vLightOnScreen = vec2(light.x, light.y * uPlacement.w);
    vNdc = screenNdc(vLocal, vec2(0.0));
    gl_Position = vec4(vNdc.x, vNdc.y * uPlacement.w, 0.0, 1.0);
}
