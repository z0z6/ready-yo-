// Plazma basowa: płynne pola barw "oddychające" z muzyką
vec3 preset(vec2 uv) {
    vec2 p = (uv - 0.5) * vec2(uAspect, 1.0) * (3.2 - uBass * 1.2);
    float t = uTime * 0.45;
    float v = sin(p.x * 2.0 + t) + sin(p.y * 3.0 - t * 1.3)
            + sin((p.x + p.y) * 2.5 + t * 0.7)
            + sin(length(p * vec2(1.3, 0.8)) * 4.0 - t * 2.0 - uBass * 5.0);
    v += spec(fract(length(p) * 0.18)) * 2.5;
    vec3 c = pal(v * 0.16 + uTime * 0.03, vec3(0.5), vec3(0.55), vec3(1.0, 0.9, 0.8), vec3(0.0, 0.25, 0.55));
    c = pow(c, vec3(1.6));
    c *= 0.45 + uLevel * 1.0;
    c += uBeat * 0.12;
    vec3 pv = texture2D(uPrev, (uv - 0.5) * 0.995 + 0.5).rgb;
    return mix(c, pv, 0.35);
}
