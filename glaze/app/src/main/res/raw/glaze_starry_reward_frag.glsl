#version 300 es
precision highp float;
precision highp sampler2D;
in vec2 local,ndc;
flat in vec4 appearance;
uniform vec3 cameraForward,cameraRight,cameraUp,landingDirection;
uniform vec2 viewport;
uniform vec2 projectionScale,glow;
uniform float starStyle,brightness,landingAge,mirror,chartOpacity;
uniform sampler2D starTexture;
uniform bool onboardingFocus;
out vec4 fragColor;
vec3 linearize(vec3 c) { return mix(pow((c+.055)/1.055,vec3(2.4)),c/12.92,lessThanEqual(c,vec3(.04045))); }
vec3 web(vec3 c) { return linearize(linearize(c/255.0)); }
vec3 hue(vec3 c) { float m=max(max(c.r,c.g),c.b); return m>1.0?c/mix(1.0,m,.82):c; }
vec3 core(float style) {
    if(style<.5) return web(vec3(214,229,248)); if(style<1.5) return web(vec3(242,230,200));
    if(style<2.5) return web(vec3(243,214,226)); if(style<3.5) return web(vec3(221,210,238)); return web(vec3(207,233,220));
}
vec3 tip(float style) {
    if(style<.5) return web(vec3(155,186,226)); if(style<1.5) return web(vec3(217,189,134));
    if(style<2.5) return web(vec3(216,159,184)); if(style<3.5) return web(vec3(172,151,207)); return web(vec3(147,198,172));
}

vec3 haloProfile(float kind) { return kind<.5?vec3(.24,.01,.025):(kind<1.5?vec3(.95,.26,.5):(kind>2.5?vec3(1.25,.08,.12):vec3(2.6,.55,.85))); }
vec3 boundRadiance(vec3 color,float kind) {
    if(!onboardingFocus && kind>=.5 && kind<2.5) {
        vec3 exposed=max(color,vec3(0))*.62;
        return .90*clamp((exposed*(2.51*exposed+.03))/(exposed*(2.43*exposed+.59)+.14),0.0,1.0);
    }
    float peak=max(max(color.r,color.g),color.b),ceiling=kind<.5?2.0:(kind<1.5?3.0:4.0);
    float excess=max(peak-1.0,0.0),shoulder=1.0+excess/(1.0+excess/(ceiling-1.0));
    return color*(peak>1.0?shoulder/peak:1.0);
}
void main() {
    vec3 ray=normalize(cameraForward+ndc.x*projectionScale.x*cameraRight+ndc.y*projectionScale.y*cameraUp);
    float opacity=appearance.x*chartOpacity*(mirror<0.0?smoothstep(-.002,.004,ray.y):1.0),kind=appearance.z;
    if(opacity<=.001) discard;
    if(kind>3.5) {
        float progress=clamp(landingAge/.55,0.0,1.0);
        float ringRadius=mix(1.0,1.6,1.0-pow(1.0-progress,2.0));
        float distance=abs(length(local)-ringRadius),width=max(.055,fwidth(length(local)));
        float ring=(exp(-.5*pow(distance/width,2.0))+.22*exp(-.5*pow(distance/.18,2.0)))*(1.0-smoothstep(2.0,2.5,length(local)));
        float fade=1.0-smoothstep(0.0,1.0,progress);
        fragColor=vec4(mix(core(starStyle),vec3(1),.55),opacity*.45*fade*ring);return;
    }
    float radiusSquared=dot(local,local),variance=clamp(glow.x,.25,1.0);
    vec3 warmCore=mix(core(starStyle),vec3(1),.35),profile=haloProfile(kind);
    float sigma=profile.x*sqrt(variance),emission=max(appearance.w,0.0);
    emission/=1.0+emission/4.0;
    float peak=clamp(glow.y,0.0,1.0)*emission*profile.y/variance;peak/=1.0+peak/profile.z;
    float wide=exp(-radiusSquared/(2.0*sigma*sigma)),tight=exp(-radiusSquared/(2.0*sigma*sigma*.09));
    float halo=(kind>=1.5&&kind<2.5?mix(tight,wide,.18):wide)*peak;
    vec3 light=warmCore*halo*(1.0-smoothstep(1.8*sigma,3.0*sigma,length(local)));
    if(kind>2.5) {
        float flash=smoothstep(.10,.25,landingAge)*(1.0-smoothstep(.45,1.25,landingAge));
        vec2 axes=abs(local);float along=max(axes.x,axes.y),across=min(axes.x,axes.y);
        float rayLength=mix(1.0,1.4,smoothstep(.10,.30,landingAge));
        float rays=exp(-.5*pow(across/.028,2.0))+.18*exp(-.5*pow(across/.075,2.0));
        rays*=smoothstep(.35,.80,along)*(1.0-smoothstep(.80,rayLength,along));
        fragColor=vec4(light+warmCore*rays*flash*.8,opacity);return;
    }
    if(kind<.5) { float dustWindow=1.0-smoothstep(1.1,1.5,length(local));fragColor=vec4(boundRadiance((warmCore*exp(-radiusSquared*3.0)*emission+light)*dustWindow,kind),opacity);return; }
    vec3 gem=mix(tip(starStyle),core(starStyle),1.0-smoothstep(0.0,.34,length(local)*.5));
    if(kind<1.5) gem=mix(gem,vec3(1),.55);
    vec3 sampledStar=texture(starTexture,local*.5+.5).rgb;
    vec3 textureValue=all(lessThanEqual(abs(local),vec2(1)))?sampledStar:vec3(0);
    fragColor=vec4(boundRadiance(textureValue*gem*brightness*1.35*emission+light,kind),opacity);
}
