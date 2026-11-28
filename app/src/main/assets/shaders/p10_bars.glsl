// Analizator Pro: klasyczne słupki z lat 90. w nowoczesnej odsłonie (szczyty, odbicie, dym)
vec3 preset(vec2 uv) {
    float n = 40.0;
    float x = uv.x * n;
    float i = floor(x);
    float fx = fract(x);
    float fi = (i + 0.5) / n;
    float s = spec(fi);
    float pk = peak(fi);
    float base = 0.3;
    float h = s * 0.6;
    float y = uv.y - base;
    vec3 c = mix(vec3(0.15, 0.9, 1.0), vec3(1.0, 0.25, 0.6), clamp(y / 0.5, 0.0, 1.0));
    c = mix(c, rainbow(fi * 0.7 + uTime * 0.03), 0.35);
    float bar = step(0.12, fx) * step(fx, 0.88);
    float body = step(0.0, y) * step(y, h);
    float seg = step(0.3, fract(y * 70.0));
    float refl = step(y, 0.0) * step(-h * 0.45, y) * (1.0 + y / (h * 0.45 + 0.001)) * 0.3;
    vec3 col = c * bar * (body * seg + refl);
    float pky = pk * 0.6;
    col += vec3(1.0) * bar * smoothstep(0.006, 0.0, abs(y - pky - 0.008)) * step(0.0, y);
    col += c * bar * 0.003 / (abs(y - h) + 0.01) * step(0.0, y);
    vec3 pv = texture2D(uPrev, uv + vec2(0.0, 0.004)).rgb * 0.82;
    return max(col, pv * vec3(0.85, 0.9, 1.0));
}
