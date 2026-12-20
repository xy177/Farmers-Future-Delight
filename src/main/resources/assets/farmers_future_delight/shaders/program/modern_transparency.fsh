#version 120

uniform int Phase;
uniform int FogMode;
uniform sampler2D BlockAtlas;
uniform sampler2D Lightmap;
uniform sampler2D Sky;
uniform sampler2D Bounds;
uniform sampler2D Transmittance0;
uniform sampler2D Transmittance1;
uniform sampler2D Accumulation;
uniform sampler2D CloudsColor;
uniform sampler2D CloudsDepth;
uniform vec2 TargetSize;
uniform vec2 ProjectionDepth;
uniform vec2 CloudsProjection;
uniform vec4 FogRange;
uniform vec2 SkySize;
uniform bool CloudGeometry;
uniform bool HasClouds;
varying float EnvironmentalDistance;
varying float RenderDistance;
varying float SectionVisibility;
varying vec4 VertexColor;
varying vec2 AtlasUV;
varying vec2 LightmapUV;

float linearDepth(float deviceDepth) {
    return ProjectionDepth.x / (deviceDepth * 2.0 - 1.0 + ProjectionDepth.y);
}

float fogAmount(float distance, float start, float end) {
    return clamp((distance - start) / max(end - start, 0.0001), 0.0, 1.0);
}

vec3 fogColor(vec3 color, float deviceDepth) {
    if (FogMode == 0) return color;
    float fog = 0.0;
    float backgroundFog = 0.0;
    vec3 target = gl_Fog.color.rgb;
    if (FogMode == 1) {
        float environmental = fogAmount(EnvironmentalDistance, FogRange.x, FogRange.y);
        float renderDistance = fogAmount(RenderDistance, FogRange.z, FogRange.w);
        fog = max(environmental, renderDistance);
        backgroundFog = max(smoothstep(0.9, 1.0, environmental), renderDistance);
    } else if (FogMode == 2) {
        fog = fogAmount(abs(linearDepth(deviceDepth)), gl_Fog.start, gl_Fog.end);
    } else if (FogMode == 3 || FogMode == 4) {
        float density = max(0.0, linearDepth(deviceDepth)) * gl_Fog.density;
        fog = 1.0 - exp(FogMode == 4 ? -density * density : -density);
    }
    vec3 background = target;
    if (SkySize.x > 0.0 && (backgroundFog > 0.0 || SectionVisibility < 1.0)) {
        vec2 uv = gl_FragCoord.xy / SkySize;
        background = texture2D(Sky, uv).rgb;
        if (HasClouds) {
            vec4 clouds = texture2D(CloudsColor, uv);
            float cloudDepth = texture2D(CloudsDepth, uv).r;
            float cloudDistance = CloudsProjection.x / (2.0 * cloudDepth - 1.0 + CloudsProjection.y);
            if (cloudDistance > linearDepth(deviceDepth) && clouds.a > 0.0) {
                background = mix(background, clouds.rgb / clouds.a, clouds.a);
            }
        }
        target = mix(target, background, backgroundFog);
    }
    return mix(background, mix(color, target, fog), SectionVisibility);
}

float absorbance(float alpha) {
    return clamp(-log(max(1.0 - alpha, 0.0001)), 0.0, 4.0);
}

float normalizedDepth(vec4 bounds, float depth) {
    float nearest = -bounds.r;
    float furthest = min(bounds.g, linearDepth(-bounds.a));
    float range = max(furthest - nearest, 0.0001);
    float offset = clamp(depth - nearest, 0.0, range);
    if (range <= 10.0 / 0.75) return offset / range;
    if (offset <= 10.0) return offset * 0.075;
    return 0.75 + (offset - 10.0) * 0.25 / (range - 10.0);
}

vec4 binContribution(vec4 indices, float depthBin, float alpha) {
    return clamp(indices - depthBin + 1.0, 0.0, 1.0) * absorbance(alpha);
}

float precedingAbsorbance(vec2 uv, float depthBin, float current) {
    vec4 bins0 = texture2D(Transmittance0, uv);
    vec4 bins1 = texture2D(Transmittance1, uv);
    float fraction = fract(depthBin);
    int index = int(floor(depthBin));
    float bins[8];
    bins[0] = bins0.x;
    bins[1] = bins0.y;
    bins[2] = bins0.z;
    bins[3] = bins0.w;
    bins[4] = bins1.x;
    bins[5] = bins1.y;
    bins[6] = bins1.z;
    bins[7] = bins1.w;
    float previous = index > 0 ? bins[index - 1] : 0.0;
    return max(0.0, mix(previous, bins[index] - current * (1.0 - fraction), fraction));
}

void main() {
    vec2 uv = gl_FragCoord.xy / TargetSize;
    vec4 bounds = texture2D(Bounds, uv);
    if (Phase == 3) {
        float transmission = exp(-texture2D(Transmittance1, uv).w);
        float coverage = 1.0 - (transmission < 0.02 ? 0.0 : transmission);
        vec4 color = texture2D(Accumulation, uv);
        if (coverage < 0.00001 || color.a <= 0.0) discard;
        gl_FragDepth = gl_FragCoord.z;
        gl_FragData[0] = vec4(color.rgb * (coverage / color.a), coverage);
        return;
    }

    float deviceDepth = gl_FragCoord.z;
    vec4 color;
    if (CloudGeometry) {
        color = texture2D(CloudsColor, uv);
        if (color.a < 0.01) discard;
        float cloudDepth = texture2D(CloudsDepth, uv).r;
        float cloudDistance = CloudsProjection.x / (cloudDepth * 2.0 - 1.0 + CloudsProjection.y);
        deviceDepth = min((ProjectionDepth.x / cloudDistance - ProjectionDepth.y + 1.0) * 0.5, 0.99999994);
        color.rgb /= color.a;
    } else {
        color = texture2D(BlockAtlas, AtlasUV) * VertexColor;
        if (FogMode == 0) color.a *= SectionVisibility;
        if (color.a < 0.01) discard;
    }
    gl_FragDepth = deviceDepth;
    float depth = linearDepth(deviceDepth);
    if (Phase == 0) {
        gl_FragData[0] = vec4(-depth, depth, -deviceDepth, color.a > 0.99 ? -deviceDepth : -1.0);
        return;
    }
    if (deviceDepth > -bounds.a) discard;
    float depthBin = normalizedDepth(bounds, depth) * 7.0;
    if (Phase == 1) {
        gl_FragData[0] = binContribution(vec4(0.0, 1.0, 2.0, 3.0), depthBin, color.a);
        gl_FragData[1] = binContribution(vec4(4.0, 5.0, 6.0, 7.0), depthBin, color.a);
        return;
    }

    if (!CloudGeometry) {
        color.rgb *= texture2D(Lightmap, LightmapUV).rgb;
        color.rgb = fogColor(color.rgb, deviceDepth);
    }
    float transmission = exp(-precedingAbsorbance(uv, depthBin, absorbance(color.a)));
    gl_FragData[0] = vec4(color.rgb * color.a, color.a) * transmission;
}
