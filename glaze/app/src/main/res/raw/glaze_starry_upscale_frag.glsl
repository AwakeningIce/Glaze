#version 300 es
precision highp float;
precision highp sampler2D;
in vec2 vUV;
out vec4 fragColor;
uniform sampler2D sourceTexture;
void main() { fragColor = texture(sourceTexture, vUV); }
