#version 120

uniform sampler2D BlockAtlas;
uniform sampler2D Lightmap;
uniform sampler2D Sky;
uniform sampler2D CloudsColor;
uniform sampler2D CloudsDepth;
uniform vec4 FogRange;
uniform vec2 SkySize;
uniform vec2 TerrainProjection;
uniform vec2 CloudsProjection;
uniform bool HasClouds;
uniform int FogMode;
varying float EnvironmentalDistance;
varying float RenderDistance;
varying float LegacyFogDepth;
varying float SectionVisibility;
varying vec4 VertexColor;
varying vec2 AtlasUV;
varying vec2 LightmapUV;

float linearFog(float distance, float start, float end) {
    if (distance <= start) return 0.0;
    if (distance >= end) return 1.0;
    return (distance - start) / (end - start);
}

vec3 sampleBackground(vec2 uv) {
    vec3 sky = texture2D(Sky, uv).rgb;
    if (HasClouds) {
        vec4 clouds = texture2D(CloudsColor, uv);
        float cloudDepth = texture2D(CloudsDepth, uv).r;
        float cloudDistance = CloudsProjection.x / (2.0 * cloudDepth - 1.0 + CloudsProjection.y);
        float terrainDistance = TerrainProjection.x / (2.0 * gl_FragCoord.z - 1.0 + TerrainProjection.y);
        if (cloudDistance > terrainDistance && clouds.a > 0.0) {
            sky = mix(sky, clouds.rgb / clouds.a, clouds.a);
        }
    }
    return sky;
}

float bayer2(vec2 pixel) {
    vec2 cell = mod(pixel, 2.0);
    return 2.0 * cell.x + 3.0 * cell.y - 4.0 * cell.x * cell.y;
}

void main() {
    vec4 color = texture2D(BlockAtlas, AtlasUV) * VertexColor;
    color.rgb *= texture2D(Lightmap, LightmapUV).rgb;
    if (FogMode == 0) {
        if (SectionVisibility < 1.0) {
            vec2 pixel = floor(gl_FragCoord.xy);
            float threshold = (4.0 * bayer2(pixel) + bayer2(floor(pixel * 0.5)) + 0.5) / 16.0;
            if (SectionVisibility < threshold) discard;
        }
        gl_FragColor = color;
        return;
    }
    float fog = 0.0;
    float backgroundFog = 0.0;
    if (FogMode == 1) {
        float environmental = linearFog(EnvironmentalDistance, FogRange.x, FogRange.y);
        float renderDistance = linearFog(RenderDistance, FogRange.z, FogRange.w);
        fog = max(environmental, renderDistance);
        backgroundFog = max(smoothstep(0.9, 1.0, environmental), renderDistance);
    } else if (FogMode == 2) {
        fog = linearFog(LegacyFogDepth, gl_Fog.start, gl_Fog.end);
    } else if (FogMode == 3 || FogMode == 4) {
        float density = LegacyFogDepth * gl_Fog.density;
        fog = 1.0 - exp(FogMode == 4 ? -density * density : -density);
    }
    vec3 target = gl_Fog.color.rgb;
    vec3 background = target;
    if (SkySize.x > 0.0 && (backgroundFog > 0.0 || SectionVisibility < 1.0)) {
        background = sampleBackground(gl_FragCoord.xy / SkySize);
        target = mix(target, background, backgroundFog);
    }
    gl_FragColor = vec4(mix(background, mix(color.rgb, target, fog), SectionVisibility), color.a);
}
