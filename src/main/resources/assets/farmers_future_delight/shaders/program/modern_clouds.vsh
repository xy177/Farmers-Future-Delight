#version 120

uniform vec3 CloudOffset;
uniform vec4 CloudColor;
varying float CloudDistance;
varying vec4 VertexColor;

void main() {
    vec4 position = gl_ModelViewMatrix * vec4(gl_Vertex.xyz + CloudOffset, 1.0);
    gl_Position = gl_ProjectionMatrix * position;
    CloudDistance = length(position.xyz);
    float face = floor(gl_Color.r * 255.0 + 0.5);
    float shade = face == 0.0 ? 0.7 : face == 1.0 ? 1.0 : face < 4.0 ? 0.8 : 0.9;
    VertexColor = vec4(CloudColor.rgb * shade, CloudColor.a);
}
