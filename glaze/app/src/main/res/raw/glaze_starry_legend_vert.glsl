#version 300 es
precision highp float;
out vec2 ndc;
void main() {
    const vec2 corners[6]=vec2[6](vec2(0,0),vec2(1,0),vec2(0,1),vec2(1,0),vec2(1,1),vec2(0,1));
    ndc=corners[gl_VertexID]*2.0-1.0;
    gl_Position=vec4(ndc,0,1);
}
