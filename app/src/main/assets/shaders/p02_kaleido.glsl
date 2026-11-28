// Kalejdoskop z feedbackiem (w duchu klasycznych presetów Milkdrop)
vec3 preset(vec2 uv) {
    vec2 p = (uv - 0.5) * vec2(uAspect, 1.0);
    float r = length(p);
    float a = atan(p.y, p.x);
    float seg = 6.2831853 / 8.0;
    a = mod(a + uTime * 0.08, seg);
    a = abs(a - seg * 0.5);
    vec2 k = vec2(cos(a), sin(a)) * r;

    vec2 w = rot(0.012 + uMid * 0.03) * (uv - 0.5);
    w *= 0.965 - uBass * 0.035;
    w += 0.003 * vec2(sin(uTime + uv.y * 9.0), cos(uTime * 1.3 + uv.x * 9.0));
    vec3 pv = texture2D(uPrev, w + 0.5).rgb;
    pv = mix(pv, pv.gbr, 0.03) * 0.9 - 0.004;

    float s = spec(fract(k.x * 1.6));
    float d = abs(k.y - s * 0.16 - 0.015 * sin(uTime * 3.0 + k.x * 22.0));
    float line = 0.0012 / (d + 0.003);
    vec3 c = rainbow(r * 1.4 + uTime * 0.07) * line * (0.35 + uLevel * 1.2);
    c += rainbow(uTime * 0.2 + 0.5) * uBeat * 0.8 * exp(-r * 10.0);
    return max(pv, vec3(0.0)) + c * 0.8;
}
