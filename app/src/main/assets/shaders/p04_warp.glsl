// Hipernapęd: gwiezdne smugi przyspieszają z basem
vec3 preset(vec2 uv) {
    vec2 p = (uv - 0.5) * vec2(uAspect, 1.0);
    float a = atan(p.y, p.x);
    float r = length(p);
    vec3 col = vec3(0.0);
    float speed = 0.5 + uBass * 2.2 + uBeat * 1.2;
    for (int i = 0; i < 5; i++) {
        float fi = float(i);
        float n = 70.0 + fi * 30.0;
        float ca = a / 6.2831853 * n + fi * 13.7;
        float cell = floor(ca);
        float h = hash(vec2(cell, fi));
        float h2 = hash(vec2(cell, fi + 7.0));
        float fa = fract(ca) - 0.5;
        float pos = fract(h + uTime * (0.08 + 0.18 * h2) * speed);
        float sr = pos * pos * 1.1;
        float len = 0.01 + 0.12 * pos * speed;
        float d = smoothstep(len, 0.0, abs(r - sr)) * smoothstep(0.18, 0.0, abs(fa));
        vec3 sc = mix(vec3(0.7, 0.85, 1.0), rainbow(h + uTime * 0.05), 0.55);
        col += sc * d * pos * 1.8 * (0.4 + spec(h) * 1.5);
    }
    col += vec3(0.5, 0.3, 1.0) * 0.35 * uBeat * exp(-r * 4.0);
    col += vec3(0.2, 0.1, 0.4) * 0.15 * exp(-r * 2.0);
    vec3 pv = texture2D(uPrev, (uv - 0.5) * 0.97 + 0.5).rgb * 0.75;
    return max(col, pv) + col * 0.25;
}
