#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
varying vec2 vUv;
uniform sampler2D uTex;
uniform float uBeat;
uniform float uAspect;
void main() {
    vec2 d = (vUv - 0.5);
    float ca = 0.0015 + uBeat * 0.004;
    float r = texture2D(uTex, vUv + d * ca * 2.0).r;
    float g = texture2D(uTex, vUv).g;
    float b = texture2D(uTex, vUv - d * ca * 2.0).b;
    vec3 col = vec3(r, g, b);
    float v = 1.0 - dot(d * vec2(uAspect, 1.0), d * vec2(uAspect, 1.0)) * 0.6;
    gl_FragColor = vec4(col * clamp(v, 0.0, 1.0), 1.0);
}
