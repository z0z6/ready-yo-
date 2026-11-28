// Synthwave: neonowa siatka, zachodzące słońce i góry z widma
vec3 preset(vec2 uv) {
    vec2 p = uv - vec2(0.5, 0.42);
    p.x *= uAspect;
    vec3 col = mix(vec3(0.95, 0.3, 0.55), vec3(0.08, 0.01, 0.2), clamp(p.y * 2.0, 0.0, 1.0));
    float sr = 0.2 + uBass * 0.025;
    vec2 sp = p - vec2(0.0, 0.15);
    float sd = length(sp);
    float sun = smoothstep(sr, sr - 0.006, sd);
    float stripes = step(0.42, fract(sp.y * 26.0 - uTime * 0.4));
    stripes = mix(1.0, stripes, smoothstep(0.04, -0.12, sp.y));
    vec3 sunc = mix(vec3(1.0, 0.9, 0.25), vec3(1.0, 0.15, 0.55), clamp(0.55 - sp.y * 2.6, 0.0, 1.0));
    col = mix(col, sunc, sun * stripes);
    col += vec3(1.0, 0.3, 0.6) * 0.22 * exp(-sd * 4.0) * (0.6 + uBass);
    float hx = clamp(abs(p.x) / (uAspect * 0.55), 0.0, 1.0);
    float h = spec(1.0 - hx) * 0.16 + 0.015;
    if (p.y > 0.0 && p.y < h) {
        col = vec3(0.07, 0.0, 0.14) + vec3(0.25, 0.9, 1.0) * smoothstep(0.006, 0.0, h - p.y) * 0.9;
    }
    if (p.y < 0.0) {
        float z = 0.25 / (-p.y + 0.002);
        float x = p.x * z;
        float zz = z + uTime * (1.4 + uBass * 3.0);
        float gx = abs(fract(x * 0.9) - 0.5);
        float gz = abs(fract(zz * 0.45) - 0.5);
        float lw = 0.03 + z * 0.004;
        float grid = smoothstep(lw, 0.0, gx) + smoothstep(lw * 0.8, 0.0, gz);
        float fade = exp(-z * 0.07);
        col = vec3(0.08, 0.0, 0.16) + vec3(0.2, 0.85, 1.0) * grid * fade * (0.6 + spec(clamp(abs(x) * 0.05, 0.0, 1.0)) * 1.6);
        col += vec3(1.0, 0.25, 0.7) * exp(p.y * 22.0) * 0.55;
    }
    col *= 0.9 + uBeat * 0.2;
    return col;
}
