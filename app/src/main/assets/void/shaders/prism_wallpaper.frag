precision highp float;
uniform vec2 uResolution;
uniform float uHue;
uniform float uScale;
uniform float uRotation;
uniform float uBend;
uniform float uThickness;
uniform float uGlass;
uniform float uLight;
uniform float uDepth;
uniform float uGrain;
uniform float uDark;

mat2 rotate(float a) { return mat2(cos(a), -sin(a), sin(a), cos(a)); }
vec3 palette(float t) {
    return 0.52 + 0.46 * cos(6.2831853 * (t + uHue + vec3(0.0, 0.16, 0.34)));
}
vec3 backdrop(vec2 p) {
    float wash = smoothstep(-1.2, 1.1, p.y + p.x * 0.45);
    vec3 a = mix(vec3(0.91, 0.94, 0.97), palette(0.12), 0.24);
    vec3 b = mix(vec3(0.72, 0.81, 0.90), palette(0.30), 0.40);
    vec3 c = mix(a, b, wash);
    c += 0.11 * exp(-2.0 * dot(p - vec2(-0.4, 0.55), p - vec2(-0.4, 0.55)));
    return mix(c, c * 0.10 + palette(0.05) * 0.055, uDark);
}

// An elliptical, gently warped tube. Its circular cross-section gives a
// continuous surface normal without a ray marcher or a mesh.
vec3 ribbon(vec3 under, vec2 p, vec2 center, vec2 axes, float angle, float tint, float width) {
    mat2 rot = rotate(angle);
    vec2 q = rot * (p - center);
    q.x += uBend * 0.15 * sin(q.y * 2.7 + tint * 6.0);
    vec2 e = q / axes;
    float theta = atan(e.y, e.x);
    float len = max(length(e), 0.001);
    float wave = 0.055 * uBend * sin(theta * 3.0 + tint * 9.0);
    float d = (len - 1.0 - wave) * min(axes.x, axes.y);
    float thick = width * uThickness * (1.0 + 0.20 * sin(theta + tint * 4.0));
    float aa = 2.0 / uResolution.y / uScale;
    float coverage = 1.0 - smoothstep(thick - aa, thick + aa, abs(d));
    float shadow = exp(-max(abs(d) - thick, 0.0) * 17.0 / (0.5 + uDepth));
    under *= 1.0 - shadow * 0.20 * uDepth * (1.0 - coverage);
    if (coverage < 0.001) return under;

    float crossSection = clamp(d / thick, -0.999, 0.999);
    float z = sqrt(max(1.0 - crossSection * crossSection, 0.001));
    vec2 radial = normalize(e / axes);
    vec2 worldNormal = vec2(rot[0][0] * radial.x + rot[0][1] * radial.y,
                            rot[1][0] * radial.x + rot[1][1] * radial.y);
    vec3 n = normalize(vec3(worldNormal * crossSection, z / max(uDepth, 0.1)));
    vec3 light = normalize(vec3(cos(uLight), sin(uLight), 1.3));
    float diffuse = max(dot(n, light), 0.0);
    float fresnel = pow(1.0 - n.z, 2.3);
    vec3 hue = palette(tint + sin(theta) * 0.055 + cos(theta) * 0.025);
    vec3 ceramic = hue * (0.40 + 0.62 * diffuse);
    ceramic += vec3(0.75, 0.87, 1.0) * pow(max(dot(reflect(-light, n), vec3(0, 0, 1)), 0.0), 30.0) * 0.8;

    vec2 refracted = p - n.xy * (0.15 + 0.24 * uDepth);
    vec3 glass = mix(backdrop(refracted), under, 0.35);
    glass = mix(glass, hue, 0.20 + fresnel * 0.40);
    float softbox = pow(max(dot(n, normalize(vec3(cos(uLight), sin(uLight), 0.65))), 0.0), 18.0);
    float strip = pow(max(1.0 - abs(dot(n, normalize(vec3(0.85, 0.25, 0.45)))), 0.0), 34.0);
    glass += (softbox * 0.60 + strip * 0.23) * mix(vec3(1.0), palette(tint + 0.25), 0.25);
    glass += fresnel * 0.25 * palette(tint + crossSection * 0.13);
    float rim = pow(abs(crossSection), 18.0);
    glass += rim * (0.10 + 0.24 * diffuse);
    vec3 material = mix(ceramic, glass, uGlass);
    material += pow(z, 10.0) * 0.055;
    return mix(under, material, coverage);
}

void main() {
    vec2 p = (gl_FragCoord.xy - uResolution * 0.5) / uResolution.y * 2.0;
    vec3 color = backdrop(p);
    vec2 q = rotate(uRotation) * p / uScale;
    color = ribbon(color, q, vec2(0.27, 0.38), vec2(0.66, 0.91), -0.62, 0.04, 0.14);
    color = ribbon(color, q, vec2(-0.27, -0.49), vec2(0.59, 0.87), -0.64, 0.22, 0.18);
    color = ribbon(color, q, vec2(0.50, -1.08), vec2(0.58, 0.76), 0.55, 0.40, 0.10);
    float noise = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) - 0.5;
    color += noise * uGrain * 0.018;
    color *= 1.0 - 0.09 * smoothstep(0.3, 1.6, length(p));
    gl_FragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
