// VIEW → MAGNIFIER's lens: a strip of the frame (the quad's texture
// coordinates), drawn with sharp pixels whatever the shader around it, in a
// rectangle with rounded corners and a border.
// (Declarations and helpers are in shader_common.glsl: sharpUv reads
// uOutputSize as the size the whole frame would have at this magnification.)
uniform vec4 uLensRect;      // left, bottom, width, height in window pixels
uniform float uCornerRadius; // pixels
uniform float uBorderWidth;  // pixels
uniform vec4 uBorderColor;
// 1: each of the frame's lines is a row of picture then a dark row (FrameLines.PICTURE_THEN_GAP):
// read each line from its picture row, so the dark rows don't cut through the letters.
uniform float uLineGap;

void main() {
    vec2 halfSize = uLensRect.zw * 0.5;
    vec2 fromCentre = gl_FragCoord.xy - uLensRect.xy - halfSize;
    // Distance outside the rounded rectangle: negative inside it.
    vec2 d = abs(fromCentre) - (halfSize - vec2(uCornerRadius));
    float outside = length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - uCornerRadius;
    if (outside > 0.5) discard;
    vec2 uv = sharpUv(vTexCoord);
    if (uLineGap > 0.5) uv.y = (floor(vTexCoord.y * uTextureSize.y * 0.5) * 2.0 + 0.5) / uTextureSize.y;
    vec3 picture = texture2D(uFrame, uv).rgb;
    float border = smoothstep(-uBorderWidth - 0.5, -uBorderWidth + 0.5, outside);
    gl_FragColor = vec4(mix(picture, uBorderColor.rgb, border), clamp(0.5 - outside, 0.0, 1.0));
}
