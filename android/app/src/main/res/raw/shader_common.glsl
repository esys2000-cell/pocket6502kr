// Shared by every fragment shader: compiled in front of each shader file,
// since GLSL ES 1.0 has no #include. Each shader file supplies main().
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif

uniform sampler2D uFrame;
// Frame size in texels (560 x 384: the Apple II's 280 x 192, doubled).
uniform vec2 uTextureSize;
// Size of the drawing area on screen, in pixels.
uniform vec2 uOutputSize;
varying vec2 vTexCoord;

const float PI = 3.14159265;

// --- Curve (barrel distortion) -------------------------------------------

// Where the flat picture point shown at uv (0..1) comes from on a curved
// tube. k: 0 is flat; about 0.05 to 0.25 is useful.
vec2 curveUv(vec2 uv, float k) {
    vec2 c = uv * 2.0 - 1.0;          // -1..1, centre at 0
    c *= 1.0 + k * dot(c, c);         // push points out more near the edges
    return (c + 1.0) * 0.5;           // back to 0..1
}

// 1 inside the tube, 0 outside, with slightly rounded, soft-edged corners.
// Sized in proportion to k, so at k = 0 there's no tube edge at all.
float tubeMask(vec2 src, float k) {
    if (k <= 0.0) return 1.0;         // smoothstep is undefined with a zero-width edge
    float corner = 0.4 * k;           // 0.04 at k = 0.10
    float edge = 0.08 * k;            // 0.008 at k = 0.10
    vec2 d = abs(src * 2.0 - 1.0) - vec2(1.0 - corner);
    float outside = length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - corner;
    return 1.0 - smoothstep(-edge, 0.0, outside);
}

// --- Apple II lines and pixels -------------------------------------------

// Number of Apple II lines (192) and pixels per line (280) in the frame.
vec2 appleSize() {
    return uTextureSize * 0.5;
}

// Moves uv to the vertical centre of its Apple line, so each line is one
// solid colour from top to bottom, as on a CRT.
vec2 lineCentreUv(vec2 uv) {
    float lines = appleSize().y;
    return vec2(uv.x, (floor(uv.y * lines) + 0.5) / lines);
}

// Brightness across one Apple line: 1 at its centre, falling to
// 1 - darkness at the gap between lines. Smooth, to avoid shimmer.
float scanline(vec2 uv, float darkness) {
    float f = fract(uv.y * appleSize().y);
    float beam = sin(PI * f);
    return 1.0 - darkness * (1.0 - beam * beam);
}

// --- Sharp pixels ----------------------------------------------------------

// Texture coordinate that keeps texels square and crisp at any scale, with
// only a one-pixel blend at each texel edge (so no shimmer when the scale
// isn't a whole number). Uses the texture's linear filtering.
vec2 sharpUv(vec2 uv) {
    vec2 texel = uv * uTextureSize;
    vec2 scale = max(uOutputSize / uTextureSize, vec2(1.0));
    vec2 regionRange = 0.5 - 0.5 / scale;
    vec2 centreDist = fract(texel) - 0.5;
    vec2 f = (centreDist - clamp(centreDist, -regionRange, regionRange)) * scale + 0.5;
    return (floor(texel) + f) / uTextureSize;
}

bool outsidePicture(vec2 src) {
    return any(lessThan(src, vec2(0.0))) || any(greaterThan(src, vec2(1.0)));
}
