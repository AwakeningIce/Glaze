#version 300 es
precision highp float;
uniform sampler2D video;
uniform bool lightAppearance;
uniform float fade;
in vec2 uv;
out vec4 outputColor;
vec3 srgbToLinear(vec3 color) {
    return mix(color/12.92,pow((color+.055)/1.055,vec3(2.4)),step(vec3(.04045),color));
}
void main() {
    vec3 tex = texture(video,uv).rgb;
    float luminance = dot(tex,vec3(.299,.587,.114));
    float alpha = smoothstep(.05,.24,luminance);
    float rimMask = smoothstep(.60,.92,luminance);
    float haloMask = 1.0-smoothstep(.12,.45,luminance);
    vec3 lifted = tex/max(max(max(tex.r,tex.g),tex.b),.0001);
    float pale = lightAppearance ? 1.0 : 0.0;
    float rim = lightAppearance ? .8 : 0.0;
    alpha *= smoothstep(0.0,.02,1.0-uv.x)*(1.0-smoothstep(.98,1.0,1.0-uv.x))*smoothstep(0.0,.02,uv.y);
    alpha *= fade;
    if (alpha < .003) discard;
    vec3 styled = mix(tex,lifted,pale*(1.0-rimMask)*(1.0-haloMask));
    styled += rim*(rimMask*.85+haloMask*.6)*vec3(.70,.85,1.0);
    vec3 color = mix(srgbToLinear(tex),styled,max(pale,rim))*(lightAppearance ? .8 : 1.0);
    color = mix(color,vec3(1),.14*alpha*(1.0-pale));
    outputColor = vec4(color,alpha);
}
