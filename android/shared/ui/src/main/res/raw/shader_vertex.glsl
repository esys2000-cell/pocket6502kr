// Draws one rectangle covering the display area.
// aPosition: -1..1 (clip space). aTexCoord: 0..1, with (0,0) at the top left
// of the picture, matching the bitmap's row order.
attribute vec2 aPosition;
attribute vec2 aTexCoord;
varying vec2 vTexCoord;

void main() {
    vTexCoord = aTexCoord;
    gl_Position = vec4(aPosition, 0.0, 1.0);
}
