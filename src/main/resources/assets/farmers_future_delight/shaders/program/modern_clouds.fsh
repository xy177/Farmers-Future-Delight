#version 120

uniform float CloudEnd;
uniform bool CaptureClouds;
varying float CloudDistance;
varying vec4 VertexColor;

void main() {
    float coverage = VertexColor.a * max(1.0 - CloudDistance / CloudEnd, 0.0);
    if (coverage <= 0.0) discard;
    gl_FragColor = vec4(VertexColor.rgb * (CaptureClouds ? coverage : 1.0), coverage);
}
