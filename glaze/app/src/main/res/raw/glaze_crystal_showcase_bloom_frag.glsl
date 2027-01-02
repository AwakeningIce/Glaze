#version 300 es
precision highp float;
uniform highp sampler2D source;
uniform int mode,radius;
uniform ivec2 direction;
uniform float weights[97],total;
uniform vec4 bloomParams; // x: threshold, y: smoothing, z: isLinearHDR (1.0 special, 0.0 regular)
out vec4 fragColor;
// Inverse of the showcase compress (c / (1 + max3)).
vec3 expand(vec3 c){
 float peak=max(max(c.r,c.g),c.b);
 return c/max(1.0-peak,.001);
}
void main(){
 ivec2 p=ivec2(gl_FragCoord.xy),size=textureSize(source,0);vec3 sum=vec3(0);
 if(mode==0){
  float edge0 = bloomParams.x > 0.0 ? bloomParams.x : 0.85;
  float edge1 = edge0 + (bloomParams.y > 0.0 ? bloomParams.y : 0.25);
  for(int y=0;y<4;y++)for(int x=0;x<4;x++){
   ivec2 q=p*4+ivec2(x,y);if(any(greaterThanEqual(q,size)))continue;
   vec3 raw=texelFetch(source,q,0).rgb;
   vec3 c=bloomParams.z>0.5?max(raw,0.0):expand(raw);
   sum+=c*smoothstep(edge0,edge1,dot(c,vec3(.2126,.7152,.0722)));
  }
  sum/=16.0;
 }else{
  for(int i=-radius;i<=radius;i++) {ivec2 q=p+direction*i;if(any(lessThan(q,ivec2(0)))||any(greaterThanEqual(q,size)))continue;sum+=texelFetch(source,q,0).rgb*weights[i+radius]/total;}
 }
 fragColor=vec4(sum,0);
}
