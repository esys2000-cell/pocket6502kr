// FULL CRT: CURVED CRT plus scanlines, with the edges of the tube slightly
// darker, for the look of a complete CRT monitor. Scanlines follow the curve.
// (Declarations and helpers are in shader_common.glsl.)

uniform float uCurve;
// How dark the gaps between lines are: 0 is none.
uniform float uDarkness;

// How much darker the tube's corners are than its centre.
const float VIGNETTE = 0.15;

void main() {
    vec2 src = curveUv(vTexCoord, uCurve);
    vec2 inside = clamp(src, 0.0, 1.0);
    vec3 color = texture2D(uFrame, lineCentreUv(inside)).rgb;
    color *= scanline(inside, uDarkness);

    vec2 c = inside * 2.0 - 1.0;
    color *= 1.0 - VIGNETTE * dot(c, c) * 0.5;

    gl_FragColor = vec4(color * tubeMask(src, uCurve), 1.0);
}
