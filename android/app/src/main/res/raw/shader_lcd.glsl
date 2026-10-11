// LCD: a faint grid between pixels, like a handheld LCD screen. The grid
// follows the Apple II's 280 x 192 hi-res pixels, so its cells are square.
// (Declarations and helpers are in shader_common.glsl.)

// How dark the grid lines are: 0 is none.
uniform float uGrid;

void main() {
    vec2 cells = appleSize();
    // Screen pixels per Apple pixel, and this point's position inside its cell.
    vec2 cellPx = uOutputSize / cells;
    vec2 pos = fract(vTexCoord * cells) * cellPx;
    // Grid line along the right and bottom of each cell: at least one screen
    // pixel, softened over a pixel so it stays even at any scale.
    vec2 gapPx = max(vec2(1.0), cellPx * 0.12);
    vec2 edge = smoothstep(cellPx - gapPx - 0.5, cellPx - gapPx + 0.5, pos);
    float line = max(edge.x, edge.y);

    vec3 color = texture2D(uFrame, sharpUv(vTexCoord)).rgb;
    gl_FragColor = vec4(color * (1.0 - uGrid * line), 1.0);
}
