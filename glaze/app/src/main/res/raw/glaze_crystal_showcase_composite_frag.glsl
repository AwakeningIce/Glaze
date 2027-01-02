#version 300 es
precision highp float;
uniform highp sampler2D scene, narrow, wide, pageImage;
uniform vec2 viewport, tileOrigin, screenSize;
uniform vec4 pageParams;
uniform vec4 imageParams;
uniform float layerOpacity;
uniform float isLinearHDR;
out vec4 fragColor;
vec3 expand(vec3 c){
 float peak=max(max(c.r,c.g),c.b);
 return c/max(1.0-peak,.001);
}
vec3 aces(vec3 c){
 mat3 inputMatrix=mat3(.59719,.07600,.02840,.35458,.90834,.13383,.04823,.01566,.83777);
 mat3 outputMatrix=mat3(1.60475,-.10208,-.00327,-.53108,1.10813,-.07276,-.07367,-.00605,1.07602);
 c=inputMatrix*(c/.6);return clamp(outputMatrix*((c*(c+.0245786)-.000090537)/(c*(.983729*c+.4329510)+.238081)),0.0,1.0);
}
// Match starry_composite_frag: window surfaces need encoded sRGB. ACES alone left the
// showcase looking murky against the same page the sky encodes for.
vec3 encodeSrgb(vec3 c){
 return mix(1.055*pow(max(c,0.0),vec3(1.0/2.4))-.055,c*12.92,lessThanEqual(c,vec3(.0031308)));
}
vec3 decodeSrgb(vec3 c){
 return mix(pow((max(c,0.0)+.055)/1.055,vec3(2.4)),c/12.92,lessThanEqual(c,vec3(.04045)));
}
void main(){
 vec2 uv=(gl_FragCoord.xy-tileOrigin)/viewport;
 bool inTile=uv.x>=0.0&&uv.x<=1.0&&uv.y>=0.0&&uv.y<=1.0;
 float starOpacity=imageParams.w;
 vec4 star=vec4(0.0);
 vec3 glow=vec3(0.0);
 if(inTile&&starOpacity>0.0){
  ivec2 texel=clamp(ivec2(gl_FragCoord.xy)-ivec2(tileOrigin),ivec2(0),textureSize(scene,0)-1);
  vec4 raw=texelFetch(scene,texel,0);
  vec3 expanded=isLinearHDR>0.5?raw.rgb:expand(raw.rgb);
  star=vec4(expanded,raw.a)*starOpacity;
  float glowWindow=smoothstep(0.0,0.12,0.5-length(uv-vec2(0.5)));
  glow=(texture(narrow,uv).rgb*.55+texture(wide,uv).rgb*.35)*starOpacity*glowWindow;
 }
 vec3 light=aces(star.rgb+glow);
 float pageOpacity=pageParams.a;
 vec3 pageLinear=pageParams.rgb;
 if(pageOpacity>0.0&&imageParams.x>.5){
  vec2 screenUv=vec2(gl_FragCoord.x/screenSize.x,1.0-gl_FragCoord.y/screenSize.y);
  vec2 imgUv=(screenUv-.5)*imageParams.yz+.5;
  pageLinear=decodeSrgb(texture(pageImage,imgUv).rgb);
 }
 if(pageOpacity>=1.0){
  fragColor=vec4(encodeSrgb(pageLinear*(1.0-star.a)+light),1.0);
 }else{
  vec3 color=pageLinear*(1.0-star.a)+light;
  vec3 overSky=mix(light,encodeSrgb(light),star.a);
  vec3 encoded=mix(overSky,encodeSrgb(color),pageOpacity);
  float alpha=pageOpacity*(1.0-star.a)+star.a;
  fragColor=vec4(encoded,alpha);
 }
 fragColor *= layerOpacity;
}
