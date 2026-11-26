#include "screen_settle.h"

static bool same_screen(fb_screen a, fb_screen b) {
    return a.known == b.known && a.x == b.x && a.y == b.y && a.width == b.width && a.height == b.height;
}

fb_screen screen_settle_next(screen_settle *settle, fb_screen seen) {
    if (!seen.known) return settle->settled;
    if (!settle->settled.known || same_screen(seen, settle->settled)) {
        settle->settled = seen;
        settle->held = 0;
        return seen;
    }
    if (same_screen(seen, settle->candidate)) {
        settle->held++;
    } else {
        settle->candidate = seen;
        settle->held = 1;
    }
    if (settle->held >= SCREEN_SETTLE_FRAMES) {
        settle->settled = seen;
        settle->held = 0;
    }
    return settle->settled;
}
