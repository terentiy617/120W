#version 150

uniform sampler2D Scene;
uniform sampler2D Emission;
uniform sampler2D SceneDepth;
uniform vec2 Resolution;
uniform vec4 Presentation;
uniform vec4 Orbit;
uniform vec2 Eye;
uniform vec4 Impact;
uniform vec4 PointLight;
uniform float LightRadius;
uniform mat4 InvProjection;
in vec2 uv;
out vec4 fragColor;

const float PI = 3.14159265;
const vec3 VIOLET = vec3(0.52, 0.20, 1.0);
const vec3 ICE = vec3(0.61, 0.76, 1.0);
const vec3 PEARL = vec3(1.0, 0.88, 1.0);

float hash(vec2 p) {
    vec3 k = fract(p.xyx * 0.1031);
    k += dot(k, k.yzx + 33.33);
    return fract((k.x + k.y) * k.z);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x),
               mix(hash(i + vec2(0, 1)), hash(i + 1.0), f.x), f.y);
}

float clouds(vec2 p) {
    float acc = 0.0;
    float w = 0.5;
    mat2 roll = mat2(1.61, 1.42, -1.42, 1.61);
    for (int i = 0; i < 5; i++) {
        if (i > int(Orbit.w) + 1) break;
        acc += noise(p) * w;
        p = roll * p + 7.1;
        w *= 0.49;
    }
    return acc;
}

mat2 rotation(float a) {
    return mat2(cos(a), sin(a), -sin(a), cos(a));
}

float lineDistance(vec2 p, vec2 a, vec2 b) {
    return length(p - a - (b - a) * clamp(dot(p - a, b - a) / max(0.00001, dot(b - a, b - a)), 0.0, 1.0));
}

float pointLight(vec2 p, float radius) {
    float r = length(p) / radius;
    return exp(-r * r);
}

vec3 sparkle(vec2 p, float intensity, float scale) {
    float r = length(p);
    float core = pointLight(p, 0.010 * scale);
    float halo = exp(-r / (0.032 * scale));
    float flare = (exp(-abs(p.x) / (0.0040 * scale)) * exp(-abs(p.y) / (0.105 * scale))
        + exp(-abs(p.y) / (0.0045 * scale)) * exp(-abs(p.x) / (0.19 * scale))) * 0.23;
    return (PEARL * (core + flare) + VIOLET * halo * 0.7) * intensity;
}

vec3 farStars(vec2 p, float travel) {
    vec3 color = vec3(0.0);
    for (int i = 0; i < 3; i++) {
        if (i == 2 && Orbit.w < 1.0) break;
        float level = float(i);
        vec2 st = p * (38.0 + 51.0 * level) / (1.0 + travel * (0.85 + level * 0.49));
        vec2 cell = floor(st);
        float seed = hash(cell + level * 9.0 + Orbit.z * 41.0);
        vec2 loc = fract(st) - vec2(0.24 + 0.55 * hash(cell + 17.0), 0.24 + 0.53 * hash(cell + 43.0));
        float star = pointLight(loc, 0.045 + 0.055 * seed);
        float halo = pointLight(loc, 0.23) * pow(seed, 8.0) * 0.30;
        float scint = 0.8 + 0.20 * sin(Orbit.y * (1.69 + seed * 2.0) + seed * 82.0);
        color += mix(ICE, PEARL, seed) * (star * 0.85 + halo) * smoothstep(0.57, 0.99, seed) * scint;
    }
    return color;
}

vec3 lightSpeed(vec2 p, float travel) {
    float r = max(0.005, length(p));
    float a = atan(p.y, p.x) / (2.0 * PI) + 0.5;
    float bands = 132.0;
    float ring = fract(a * bands + Orbit.z);
    float column = floor(a * bands + Orbit.z);
    float speed = smoothstep(0.05, 0.39, travel) * (1.0 - smoothstep(0.64, 0.96, travel));
    float result = 0.0;
    for (int i = 0; i < 3; i++) {
        if (i == 2 && Orbit.w < 2.0) break;
        float rnd = hash(vec2(column, float(i) + Orbit.z));
        float z = fract(-log(r) * (0.51 + rnd * 0.6) + rnd * 11.0 + travel * (5.0 + rnd * 12.0));
        float trail = smoothstep(0.42, 0.99, z) * (1.0 - smoothstep(0.978, 1.0, z));
        float width = mix(0.018, 0.084, rnd);
        float beam = exp(-abs(ring - 0.66 * rnd - 0.16) / width);
        result += beam * trail * pow(rnd, 2.0);
    }
    return mix(VIOLET, ICE, clamp(r, 0.0, 1.0)) * result * speed * smoothstep(0.04, 0.35, r);
}

vec3 galaxy(vec2 p, float t) {
    vec2 g = rotation(0.47) * (p - vec2(0.53, 0.20));
    g.y *= 2.36;
    float r = length(g);
    float arm = 0.5 + 0.5 * cos(2.0 * atan(g.y, g.x) - 7.9 * log(0.05 + r) + t * 1.4);
    float wisps = exp(-r * 4.5) * pow(arm, 4.0) * clouds(g * 25.0 + 12.0) * 1.45;
    return wisps * mix(ICE, VIOLET, smoothstep(0.0, 0.32, r))
        + vec3(0.72, 0.52, 0.91) * exp(-19.0 * r);
}

vec3 constellation(vec2 p, float time) {
    vec2 stars[7] = vec2[7](vec2(-0.74, 0.26), vec2(-0.54, 0.42), vec2(-0.35, 0.30),
        vec2(-0.14, 0.46), vec2(0.10, 0.42), vec2(0.23, 0.32), vec2(-0.22, 0.09));
    int a[8] = int[8](0, 1, 2, 3, 4, 5, 2, 6);
    int b[8] = int[8](1, 2, 3, 4, 5, 2, 6, 0);
    vec3 light = vec3(0);
    float appear = smoothstep(0.20, 0.51, time) * (1.0 - smoothstep(0.78, 0.99, time));
    p = rotation(time * -0.52) * (p + vec2(0.03, -0.04));
    for (int i = 0; i < 7; i++) {
        light += sparkle(p - stars[i], 0.58 * smoothstep(0.22 + 0.025 * float(i), 0.51, time), 0.78);
    }
    for (int i = 0; i < 8; i++) {
        float draw = smoothstep(0.38 + 0.015 * float(i), 0.67, time);
        if (draw > 0.0) {
            vec2 end = mix(stars[a[i]], stars[b[i]], draw);
            float dist = lineDistance(p, stars[a[i]], end);
            light += (ICE * exp(-dist * 780.0) * 0.52 + VIOLET * exp(-dist * 103.0) * 0.37) * draw;
        }
    }
    return light * appear;
}

vec3 core(vec2 p, float time) {
    float strength = smoothstep(0.38, 0.88, time);
    float grow = smoothstep(0.58, 0.95, time);
    vec2 pos = p - vec2(0.05, -0.09);
    vec3 color = sparkle(pos, 1.8 * strength, 0.60 + grow * 2.0);
    float radius = length(pos);
    color += VIOLET * exp(-radius / (0.12 + grow * 0.18)) * strength * 0.62;
    for (int i = 0; i < 4; i++) {
        float layer = float(i);
        vec2 ring = rotation(layer * 1.18 + Orbit.y * (0.20 + layer * 0.05)) * pos;
        ring.y *= 1.4 + 0.9 * sin(layer + Orbit.y * 0.43);
        ring.y *= 1.4;
        float theta = atan(ring.y, ring.x);
        float wave = 0.5 + 0.5 * sin(theta * (3.0 + layer) + Orbit.y * (3.1 + layer));
        float d = abs(length(ring) - ((0.082 + layer * 0.044) * (0.72 + grow * 0.78) + wave * 0.009));
        color += (VIOLET * exp(-d * 106.0) * 0.35 + PEARL * exp(-d * 360.0) * 0.51)
            * strength * (0.12 + 0.88 * wave);
    }
    return color;
}

vec3 spaceScene(vec2 p) {
    float t = Orbit.x;
    vec2 drift = vec2(sin(Eye.x), sin(Eye.y)) * 0.14;
    vec2 fly = rotation(0.28 + t * 0.58) * (p + drift);
    vec2 n = fly * (2.9 + 1.7 * t) + vec2(Orbit.z * 7.0 - t * 1.9, t * 0.61);
    vec2 flow = vec2(clouds(n * 0.89 + 5.3), clouds(n * 1.1 + 11.0));
    float gas = clouds(n * 2.2 + flow * 2.1);
    float band = exp(-pow(abs(0.57 * fly.x + fly.y + 0.10 + 0.43 * (flow.x - 0.5)), 1.2) * 3.4);
    float billow = pow(max(0.0, gas - 0.14), 2.34) * band;
    vec3 nebula = mix(vec3(0.19, 0.08, 0.55), vec3(0.78, 0.26, 0.85), smoothstep(0.15, 0.66, flow.y)) * billow * 3.3;
    nebula += ICE * pow(max(0.0, gas - 0.40), 2.0) * band * 1.9;
    vec3 color = vec3(0.012, 0.007, 0.035) + nebula + farStars(fly, t) + galaxy(fly, t);
    color += lightSpeed(fly, t) * 1.45 + constellation(p, t) + core(p, t);
    color *= 1.0 - 0.28 * smoothstep(0.35, 1.05, length(p));
    return 1.0 - exp(-color * (0.56 + 0.83 * Presentation.z));
}

vec3 emissionBloom(vec2 sampleUV) {
    vec2 pixel = 1.0 / Resolution;
    float radius = mix(2.5, 6.0, Orbit.w / 3.0) * clamp(Resolution.y / 720.0, 0.7, 2.4);
    vec3 glow = vec3(0);
    for (int i = 0; i < 12; i++) {
        if (i >= 4 && Orbit.w < 1.0) break;
        if (i >= 8 && Orbit.w < 2.0) break;
        float theta = float(i) * 2.399963;
        float d = 0.5 + sqrt(float(i) + 0.5);
        vec2 offset = vec2(cos(theta), sin(theta)) * pixel * radius * d;
        vec3 sampleGlow = texture(Emission, clamp(sampleUV + offset, 0.0, 1.0)).rgb;
        glow += (sampleGlow * sampleGlow + sampleGlow * 0.25) / (1.6 + 0.53 * d);
    }
    return glow * (0.34 - 0.052 * Orbit.w) * Presentation.z;
}

void main() {
    float aspect = Resolution.x / max(1.0, Resolution.y);
    vec2 p = (uv - 0.5) * vec2(aspect, 1.0);
    float cosmos = Presentation.x;
    float shade = Presentation.y * (0.28 + 0.28 * smoothstep(0.1, 0.93, length(p)));
    if (Presentation.w < 0.5) {
        vec3 color = vec3(0.015, 0.003, 0.042);
        if (cosmos > 0.001) color = mix(color, spaceScene(p), cosmos / max(0.001, cosmos + shade * (1.0 - cosmos)));
        fragColor = vec4(color, cosmos + shade * (1.0 - cosmos));
        return;
    }
    if (cosmos > 0.999) {
        fragColor = vec4(spaceScene(p), 1.0);
        return;
    }

    vec2 axis = (uv - Impact.xy) * vec2(aspect, 1.0);
    float dist = length(axis);
    float ring = Impact.z > 0.0 ? exp(-pow((dist - Impact.z * 1.05) * 34.0, 2.0)) * (1.0 - Impact.z) : 0.0;
    vec2 sampleUV = clamp(uv + normalize(axis + vec2(0.00001)) * vec2(1.0 / aspect, 1.0) * ring * 0.016, 0.0, 1.0);
    vec3 color = texture(Scene, sampleUV).rgb;
    if (PointLight.w > 0.001 && Orbit.w >= 1.0) {
        float depth = texture(SceneDepth, sampleUV).r;
        if (depth < 0.99999) {
            vec4 view = InvProjection * vec4(sampleUV * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
            float distanceToLight = length(view.xyz / view.w - PointLight.xyz);
            float bounce = PointLight.w * pow(max(0.0, 1.0 - distanceToLight / LightRadius), 1.7);
            color += (0.25 + 0.62 * color) * mix(VIOLET, PEARL, bounce) * bounce * 0.82;
        }
    }
    color = mix(color, vec3(0.012, 0.004, 0.034), shade);
    color += texture(Emission, sampleUV).rgb + emissionBloom(sampleUV);
    color += VIOLET * ring * 0.078 * Presentation.z + PEARL * Impact.w;
    if (cosmos > 0.001) color = mix(color, spaceScene(p), cosmos);
    fragColor = vec4(color, 1.0);
}
