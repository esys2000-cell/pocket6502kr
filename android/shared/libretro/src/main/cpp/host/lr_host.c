#define _POSIX_C_SOURCE 200809L

#include "lr_host.h"

#include <dlfcn.h>
#include <limits.h>
#include <pthread.h>
#include <stdarg.h>
#include <stdatomic.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>

#include "frame_buffer.h"
#include "screen_settle.h"
#include "libretro.h"

// ---- the core's entry points ----

typedef struct {
    void *lib;
    unsigned (*api_version)(void);
    void (*set_environment)(retro_environment_t);
    void (*set_video_refresh)(retro_video_refresh_t);
    void (*set_audio_sample)(retro_audio_sample_t);
    void (*set_audio_sample_batch)(retro_audio_sample_batch_t);
    void (*set_input_poll)(retro_input_poll_t);
    void (*set_input_state)(retro_input_state_t);
    void (*set_controller_port_device)(unsigned, unsigned);
    void (*init)(void);
    void (*deinit)(void);
    void (*get_system_info)(struct retro_system_info *);
    void (*get_system_av_info)(struct retro_system_av_info *);
    bool (*load_game)(const struct retro_game_info *);
    void (*unload_game)(void);
    void (*run)(void);
    void (*reset)(void);
    size_t (*serialize_size)(void);
    bool (*serialize)(void *, size_t);
    bool (*unserialize)(const void *, size_t);
    void *(*get_memory_data)(unsigned);
    size_t (*get_memory_size)(unsigned);
} core_api;

static core_api core;
static lr_config config;
// The folders the core is given (GET_SYSTEM_DIRECTORY, GET_SAVE_DIRECTORY):
// the host's own copies, kept until lr_close. A core may keep the pointer as
// long as it runs (atari800 searches its system folder for ROMs as the game
// loads), after the caller's strings are gone.
static char *system_dir, *save_dir;
static bool game_loaded;
// The game has run a frame since it was loaded.
static bool game_ran;
static struct retro_system_av_info av;
static enum retro_pixel_format pixel_format = RETRO_PIXEL_FORMAT_0RGB1555;
static struct retro_keyboard_callback keyboard_cb;
// The core's disk control; a core with only the older interface fills the
// first seven callbacks.
static struct retro_disk_control_ext_callback disk_cb;
// The core's tape deck (pocket_libretro.h); all NULL when it has none.
static struct pocket_tape_control tape_cb;
// The core's sectors read as given (pocket_libretro.h); NULL when it has none.
static struct pocket_disk_reads disk_reads_cb;
static struct pocket_drive_heads heads_cb;

static void logf_(lr_log_level level, const char *fmt, ...) {
    char buf[1024];
    va_list ap;
    va_start(ap, fmt);
    vsnprintf(buf, sizeof buf, fmt, ap);
    va_end(ap);
    config.log(level, buf);
}

// ---- core options ----
// The core declares its options with SET_VARIABLES ("Description; default|
// other|..."); GET_VARIABLE answers with the machine's own (lr_config's
// options, and lr_set_options') or else that default. The strings live
// until lr_close, even one replaced: a core may keep what GET_VARIABLE gave.

#define MAX_OPTIONS 512

typedef struct {
    char *key;
    char *value;
} option;

static option defaults[MAX_OPTIONS];
static size_t n_defaults;
static option overrides[MAX_OPTIONS];
static size_t n_overrides;
// Values replaced since lr_open, kept until lr_close.
static char **retired;
static size_t n_retired;
// An option changed since the core last asked (GET_VARIABLE_UPDATE).
static bool options_changed;

static void retire(char *value) {
    char **more = realloc(retired, (n_retired + 1) * sizeof *retired);
    if (!more) {
        logf_(LR_LOG_WARN, "out of memory: a replaced option value is kept, not freed");
        return;
    }
    retired = more;
    retired[n_retired++] = value;
}

static void set_in(option *list, size_t *n, const char *key, const char *value) {
    for (size_t i = 0; i < *n; i++) {
        if (strcmp(list[i].key, key) == 0) {
            retire(list[i].value);
            list[i].value = strdup(value);
            return;
        }
    }
    if (*n == MAX_OPTIONS) {
        logf_(LR_LOG_WARN, "too many core options; %s dropped", key);
        return;
    }
    list[*n].key = strdup(key);
    list[*n].value = strdup(value);
    (*n)++;
}

static const char *find_in(const option *list, size_t n, const char *key) {
    for (size_t i = 0; i < n; i++)
        if (strcmp(list[i].key, key) == 0) return list[i].value;
    return NULL;
}

static void free_options(option *list, size_t *n) {
    for (size_t i = 0; i < *n; i++) {
        free(list[i].key);
        free(list[i].value);
    }
    *n = 0;
}

static void free_retired(void) {
    for (size_t i = 0; i < n_retired; i++) free(retired[i]);
    free(retired);
    retired = NULL;
    n_retired = 0;
}

static void set_option(const char *key, const char *value) {
    const char *now = find_in(overrides, n_overrides, key);
    if (!now) now = find_in(defaults, n_defaults, key);
    if (strcmp(now, value) == 0) return;
    set_in(overrides, &n_overrides, key, value);
    options_changed = true;
}

lr_result lr_set_options(const lr_option *options, size_t n) {
    for (size_t i = 0; i < n; i++) {
        if (!find_in(defaults, n_defaults, options[i].key)) {
            logf_(LR_LOG_ERROR, "the core has no option %s", options[i].key);
            return LR_REFUSED;
        }
    }
    for (size_t i = 0; i < n; i++) set_option(options[i].key, options[i].value);
    return LR_OK;
}

static void declare_variables(const struct retro_variable *vars) {
    for (; vars && vars->key; vars++) {
        const char *values = strstr(vars->value, "; ");
        if (!values) continue;
        values += 2;
        size_t len = strcspn(values, "|");
        char first[256];
        if (len >= sizeof first) len = sizeof first - 1;
        memcpy(first, values, len);
        first[len] = '\0';
        set_in(defaults, &n_defaults, vars->key, first);
    }
}

// ---- frames ----

static fb_region *frames;
static bool told_frame_too_big;
static uint32_t lights;
static bool fast_forwarding;

static void to_rgba(uint8_t *out, const void *row, unsigned width) {
    switch (pixel_format) {
    case RETRO_PIXEL_FORMAT_XRGB8888: {
        const uint32_t *p = row;
        for (unsigned x = 0; x < width; x++, out += 4) {
            uint32_t c = p[x];
            out[0] = (uint8_t)(c >> 16);
            out[1] = (uint8_t)(c >> 8);
            out[2] = (uint8_t)c;
            out[3] = 0xff;
        }
        break;
    }
    case RETRO_PIXEL_FORMAT_RGB565: {
        const uint16_t *p = row;
        for (unsigned x = 0; x < width; x++, out += 4) {
            uint16_t c = p[x];
            out[0] = (uint8_t)(((c >> 11) & 0x1f) * 255 / 31);
            out[1] = (uint8_t)(((c >> 5) & 0x3f) * 255 / 63);
            out[2] = (uint8_t)((c & 0x1f) * 255 / 31);
            out[3] = 0xff;
        }
        break;
    }
    default: {  // 0RGB1555
        const uint16_t *p = row;
        for (unsigned x = 0; x < width; x++, out += 4) {
            uint16_t c = p[x];
            out[0] = (uint8_t)(((c >> 10) & 0x1f) * 255 / 31);
            out[1] = (uint8_t)(((c >> 5) & 0x1f) * 255 / 31);
            out[2] = (uint8_t)((c & 0x1f) * 255 / 31);
            out[3] = 0xff;
        }
        break;
    }
    }
}

// Where the core reports its screen in each frame (POCKET_ENVIRONMENT_SET_SCREEN_WINDOW),
// settled (screen_settle); nothing for a core that doesn't. Emulation thread.
static struct pocket_screen_window screen_cb;
static screen_settle screen;

// The screen of the frame the core is handing over, settled.
static fb_screen frame_screen(void) {
    fb_screen seen = FB_SCREEN_UNKNOWN;
    if (screen_cb.window) seen.known = screen_cb.window(&seen.x, &seen.y, &seen.width, &seen.height);
    return screen_settle_next(&screen, seen);
}

static void video_refresh(const void *data, unsigned width, unsigned height, size_t pitch) {
    if (!data || !frames) return;  // the same frame again, or nowhere to put it
    uint8_t *out = fb_begin_write(frames, width, height);
    if (!out) {
        if (!told_frame_too_big) logf_(LR_LOG_ERROR, "a %ux%u frame is bigger than the core said it would be", width, height);
        told_frame_too_big = true;
        return;
    }
    for (unsigned y = 0; y < height; y++)
        to_rgba(out + (size_t)y * width * 4, (const uint8_t *)data + y * pitch, width);
    fb_end_write(frames, frame_screen());
}

size_t lr_frame_region_size(void) {
    return fb_region_size(av.geometry.max_width, av.geometry.max_height);
}

void lr_set_frame_region(fb_region *region) {
    frames = region;
    if (frames) fb_set_lights(frames, lights);
}

// ---- lights ----
// The core's LEDs, kept beside the frame for the app's process to read.

uint32_t lr_lights(void) { return lights; }

void lr_set_fast_forwarding(bool on) { fast_forwarding = on; }

static void set_led_state(int led, int state) {
    if (led < 0 || led >= 32) return;
    uint32_t bit = 1u << led;
    lights = state ? lights | bit : lights & ~bit;
    if (frames) fb_set_lights(frames, lights);
}

// ---- sound ----

// The frame running drops its sound (lr_redraw_in_place). Emulation thread.
static bool silent;

static void audio_sample(int16_t left, int16_t right) {
    int16_t s[2] = {left, right};
    if (config.audio && !silent) config.audio(s, 1);
}

static size_t audio_sample_batch(const int16_t *data, size_t frames) {
    if (config.audio && !silent) config.audio(data, frames);
    return frames;
}

// ---- input ----
// Keys arrive from any thread into a queue; lr_run_frame hands them to the
// core (its keyboard callback) on the emulation thread before each frame,
// and keeps each key's state for the core's polling (its hotkeys).

#define KEY_QUEUE 256

static pthread_mutex_t key_lock = PTHREAD_MUTEX_INITIALIZER;
static struct { unsigned code; bool down; } key_queue[KEY_QUEUE];
static size_t key_head, key_count;
static bool key_state[RETROK_LAST];
#define JOYPAD_PORTS 4
static _Atomic uint16_t joypad[JOYPAD_PORTS];
// Each RetroPad's analog sticks, [port][stick][x, y], held as they're set.
static _Atomic int16_t analog[JOYPAD_PORTS][2][2];

void lr_key(unsigned retrok, bool down) {
    if (retrok == 0 || retrok >= RETROK_LAST) return;
    pthread_mutex_lock(&key_lock);
    if (key_count < KEY_QUEUE) {
        size_t tail = (key_head + key_count) % KEY_QUEUE;
        key_queue[tail].code = retrok;
        key_queue[tail].down = down;
        key_count++;
    }
    pthread_mutex_unlock(&key_lock);
}

void lr_set_joypad(unsigned port, uint16_t buttons) {
    if (port < JOYPAD_PORTS) atomic_store(&joypad[port], buttons);
}

void lr_set_analog(unsigned port, unsigned stick, int16_t x, int16_t y) {
    if (port >= JOYPAD_PORTS || stick > RETRO_DEVICE_INDEX_ANALOG_RIGHT) return;
    atomic_store(&analog[port][stick][RETRO_DEVICE_ID_ANALOG_X], x);
    atomic_store(&analog[port][stick][RETRO_DEVICE_ID_ANALOG_Y], y);
}

static void deliver_keys(void) {
    pthread_mutex_lock(&key_lock);
    while (key_count > 0) {
        unsigned code = key_queue[key_head].code;
        bool down = key_queue[key_head].down;
        key_head = (key_head + 1) % KEY_QUEUE;
        key_count--;
        key_state[code] = down;
        if (keyboard_cb.callback) keyboard_cb.callback(down, code, 0, 0);
    }
    pthread_mutex_unlock(&key_lock);
}

// The mouse: moves and presses arrive from any thread; each poll takes
// what came since the last as the frame's.
static _Atomic int32_t mouse_dx_since, mouse_dy_since;
static _Atomic unsigned mouse_held, mouse_pressed_since;
static int16_t mouse_dx, mouse_dy;  // the frame's, on the emulator thread
static unsigned mouse_buttons;

void lr_move_mouse(int dx, int dy) {
    atomic_fetch_add(&mouse_dx_since, dx);
    atomic_fetch_add(&mouse_dy_since, dy);
}

void lr_set_mouse_buttons(unsigned held) {
    atomic_store(&mouse_held, held);
    atomic_fetch_or(&mouse_pressed_since, held);
}

// What has come of a move since the last poll, as far as one frame's move
// goes (16 bits); the rest is the next frame's.
static int16_t take_move(_Atomic int32_t *since) {
    int32_t all = atomic_exchange(since, 0);
    int32_t now = all > INT16_MAX ? INT16_MAX : all < -INT16_MAX ? -INT16_MAX : all;
    if (now != all) atomic_fetch_add(since, all - now);
    return (int16_t)now;
}

static void input_poll(void) {
    mouse_dx = take_move(&mouse_dx_since);
    mouse_dy = take_move(&mouse_dy_since);
    mouse_buttons = atomic_load(&mouse_held) | atomic_exchange(&mouse_pressed_since, 0);
}

static int16_t mouse_state(unsigned port, unsigned id) {
    if (port != 0) return 0;
    switch (id) {
    case RETRO_DEVICE_ID_MOUSE_X: return mouse_dx;
    case RETRO_DEVICE_ID_MOUSE_Y: return mouse_dy;
    case RETRO_DEVICE_ID_MOUSE_LEFT: return (mouse_buttons & LR_MOUSE_LEFT) != 0;
    case RETRO_DEVICE_ID_MOUSE_RIGHT: return (mouse_buttons & LR_MOUSE_RIGHT) != 0;
    case RETRO_DEVICE_ID_MOUSE_MIDDLE: return (mouse_buttons & LR_MOUSE_MIDDLE) != 0;
    default: return 0;
    }
}

static int16_t input_state(unsigned port, unsigned device, unsigned index, unsigned id) {
    switch (device) {
    case RETRO_DEVICE_JOYPAD: {
        uint16_t buttons = port < JOYPAD_PORTS ? atomic_load(&joypad[port]) : 0;
        if (id == RETRO_DEVICE_ID_JOYPAD_MASK) return (int16_t)buttons;
        return id < 16 ? (buttons >> id) & 1 : 0;
    }
    case RETRO_DEVICE_ANALOG:
        if (port >= JOYPAD_PORTS || index > RETRO_DEVICE_INDEX_ANALOG_RIGHT || id > RETRO_DEVICE_ID_ANALOG_Y) return 0;
        return atomic_load(&analog[port][index][id]);
    case RETRO_DEVICE_KEYBOARD:
        return id < RETROK_LAST && key_state[id];
    case RETRO_DEVICE_MOUSE:
        return mouse_state(port, id);
    default:
        return 0;
    }
}

// ---- memory map ----
// The core's descriptors (RETRO_ENVIRONMENT_SET_MEMORY_MAPS), as libretro.h
// maps an address through them: the first whose `select` bits match claims
// it. A descriptor with no memory claims its addresses all the same, and so
// does one with `disconnect` bits, which the host doesn't follow: frontends
// differ on where its bytes are.

#define MAX_REGIONS 64

typedef struct {
    const uint8_t *ptr;
    size_t offset, start, select, len;
    char space[9];  // libretro.h: at most 8 characters
} region;

static region regions[MAX_REGIONS];
static size_t n_regions;

static void set_memory_map(const struct retro_memory_map *map) {
    n_regions = 0;
    for (unsigned i = 0; i < map->num_descriptors; i++) {
        const struct retro_memory_descriptor *d = &map->descriptors[i];
        if (n_regions == MAX_REGIONS) {
            logf_(LR_LOG_WARN, "too many memory descriptors; the rest are dropped");
            return;
        }
        // A zero select: start and len, a power of two, are the whole mapping.
        size_t select = d->select ? d->select : d->len ? ~(d->len - 1) : 0;
        if (!select) continue;
        if (d->disconnect) logf_(LR_LOG_WARN, "memory at %zx has disconnected address lines; it isn't read", d->start);
        region *r = &regions[n_regions++];
        *r = (region){d->disconnect ? NULL : d->ptr, d->offset, d->start, select, d->len, ""};
        snprintf(r->space, sizeof r->space, "%s", d->addrspace ? d->addrspace : "");
    }
}

// Where `address` in `space` is in the host's memory, or NULL.
static const uint8_t *memory_at(const char *space, size_t address) {
    for (size_t i = 0; i < n_regions; i++) {
        const region *r = &regions[i];
        if (strcmp(r->space, space) != 0 || ((address ^ r->start) & r->select) != 0) continue;
        if (!r->ptr) return NULL;
        size_t at = address - r->start;
        // Past len, the address's highest bits are cleared, one at a time.
        for (size_t bit = (size_t)1 << (sizeof bit * CHAR_BIT - 1); r->len && at >= r->len; bit >>= 1) at &= ~bit;
        return r->ptr + r->offset + at;
    }
    return NULL;
}

lr_result lr_read_memory(const char *space, size_t address, uint8_t *out, size_t size) {
    for (size_t i = 0; i < size; i++) {
        const uint8_t *byte = memory_at(space, address + i);
        if (!byte) return LR_REFUSED;
        out[i] = *byte;
    }
    return LR_OK;
}

// ---- what the core asks for ----

static void core_log(enum retro_log_level level, const char *fmt, ...) {
    char buf[1024];
    va_list ap;
    va_start(ap, fmt);
    vsnprintf(buf, sizeof buf, fmt, ap);
    va_end(ap);
    size_t n = strlen(buf);
    if (n > 0 && buf[n - 1] == '\n') buf[n - 1] = '\0';
    static const lr_log_level levels[] = {LR_LOG_DEBUG, LR_LOG_INFO, LR_LOG_WARN, LR_LOG_ERROR};
    config.log(level <= RETRO_LOG_ERROR ? levels[level] : LR_LOG_ERROR, buf);
}

// Commands the host doesn't answer, each logged once.
static unsigned unanswered[64];
static size_t n_unanswered;

static void note_unanswered(unsigned cmd) {
    for (size_t i = 0; i < n_unanswered; i++)
        if (unanswered[i] == cmd) return;
    if (n_unanswered < sizeof unanswered / sizeof unanswered[0]) unanswered[n_unanswered++] = cmd;
    logf_(LR_LOG_DEBUG, "not answered: environment command %u%s", cmd & 0xffff,
          (cmd & RETRO_ENVIRONMENT_EXPERIMENTAL) ? " (experimental)" : "");
}

static bool environment(unsigned cmd, void *data) {
    switch (cmd) {
    case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:
        ((struct retro_log_callback *)data)->log = core_log;
        return true;
    case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT: {
        enum retro_pixel_format f = *(const enum retro_pixel_format *)data;
        if (f != RETRO_PIXEL_FORMAT_XRGB8888 && f != RETRO_PIXEL_FORMAT_RGB565 && f != RETRO_PIXEL_FORMAT_0RGB1555)
            return false;
        pixel_format = f;
        return true;
    }
    case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
        *(const char **)data = config.system_dir;
        return true;
    case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
        *(const char **)data = config.save_dir;
        return true;
    case RETRO_ENVIRONMENT_SET_VARIABLES:
        declare_variables(data);
        return true;
    case RETRO_ENVIRONMENT_GET_VARIABLE: {
        struct retro_variable *var = data;
        const char *v = find_in(overrides, n_overrides, var->key);
        if (!v) v = find_in(defaults, n_defaults, var->key);
        var->value = v;
        return v != NULL;
    }
    case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE:
        *(bool *)data = options_changed;
        options_changed = false;
        return true;
    case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_DISPLAY:
    case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS:
    case RETRO_ENVIRONMENT_SET_CONTROLLER_INFO:
    case RETRO_ENVIRONMENT_SET_SUPPORT_NO_GAME:
        return true;
    case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS:
        return true;
    case RETRO_ENVIRONMENT_SET_MEMORY_MAPS:
        set_memory_map(data);
        return true;
    case RETRO_ENVIRONMENT_GET_LED_INTERFACE:
        ((struct retro_led_interface *)data)->set_led_state = set_led_state;
        return true;
    case RETRO_ENVIRONMENT_GET_LANGUAGE:
        *(unsigned *)data = RETRO_LANGUAGE_ENGLISH;
        return true;
    case RETRO_ENVIRONMENT_GET_FASTFORWARDING:
        *(bool *)data = fast_forwarding;
        return true;
    case RETRO_ENVIRONMENT_SET_KEYBOARD_CALLBACK:
        keyboard_cb = *(const struct retro_keyboard_callback *)data;
        return true;
    case RETRO_ENVIRONMENT_GET_DISK_CONTROL_INTERFACE_VERSION:
        *(unsigned *)data = 1;
        return true;
    case RETRO_ENVIRONMENT_SET_DISK_CONTROL_EXT_INTERFACE:
        disk_cb = *(const struct retro_disk_control_ext_callback *)data;
        return true;
    case RETRO_ENVIRONMENT_SET_DISK_CONTROL_INTERFACE: {
        const struct retro_disk_control_callback *old = data;
        disk_cb = (struct retro_disk_control_ext_callback){
            .set_eject_state = old->set_eject_state,
            .get_eject_state = old->get_eject_state,
            .get_image_index = old->get_image_index,
            .set_image_index = old->set_image_index,
            .get_num_images = old->get_num_images,
            .replace_image_index = old->replace_image_index,
            .add_image_index = old->add_image_index,
        };
        return true;
    }
    case POCKET_ENVIRONMENT_SET_TAPE_CONTROL:
        tape_cb = *(const struct pocket_tape_control *)data;
        return true;
    case POCKET_ENVIRONMENT_SET_DISK_READS:
        disk_reads_cb = *(const struct pocket_disk_reads *)data;
        return true;
    case POCKET_ENVIRONMENT_SET_DRIVE_HEADS:
        heads_cb = *(const struct pocket_drive_heads *)data;
        return true;
    case POCKET_ENVIRONMENT_SET_SCREEN_WINDOW:
        screen_cb = *(const struct pocket_screen_window *)data;
        return true;
    case RETRO_ENVIRONMENT_SET_MESSAGE:
        logf_(LR_LOG_INFO, "core message: %s", ((const struct retro_message *)data)->msg);
        return true;
    case RETRO_ENVIRONMENT_SET_MESSAGE_EXT:
        logf_(LR_LOG_INFO, "core message: %s", ((const struct retro_message_ext *)data)->msg);
        return true;
    case RETRO_ENVIRONMENT_SET_GEOMETRY:
        av.geometry = *(const struct retro_game_geometry *)data;
        return true;
    case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO:
        av = *(const struct retro_system_av_info *)data;
        logf_(LR_LOG_INFO, "machine timing now %.4f fps, %.0f Hz", av.timing.fps, av.timing.sample_rate);
        return true;
    case RETRO_ENVIRONMENT_SHUTDOWN:
        logf_(LR_LOG_WARN, "the core asked to shut down");
        return true;
    default:
        note_unanswered(cmd);
        return false;
    }
}

// ---- open, load, run ----

static void *must_find(const char *name, int *missing) {
    void *f = dlsym(core.lib, name);
    if (!f) {
        logf_(LR_LOG_ERROR, "the core has no %s", name);
        (*missing)++;
    }
    return f;
}

// A copy of [path] the host keeps until lr_close; NULL, said in the log, when
// there's no memory for it (the core then has no such folder).
static char *owned_path(const char *path, const char *what) {
    if (!path) return NULL;
    char *copy = strdup(path);
    if (!copy) logf_(LR_LOG_WARN, "out of memory: the core is given no %s", what);
    return copy;
}

lr_result lr_open(const lr_config *c) {
    config = *c;
    config.options = NULL;
    config.n_options = 0;
    core.lib = dlopen(config.core_path, RTLD_NOW | RTLD_LOCAL);
    if (!core.lib) {
        logf_(LR_LOG_ERROR, "can't open %s: %s", config.core_path, dlerror());
        return LR_NO_CORE;
    }
    int missing = 0;
    core.api_version = must_find("retro_api_version", &missing);
    core.set_environment = must_find("retro_set_environment", &missing);
    core.set_video_refresh = must_find("retro_set_video_refresh", &missing);
    core.set_audio_sample = must_find("retro_set_audio_sample", &missing);
    core.set_audio_sample_batch = must_find("retro_set_audio_sample_batch", &missing);
    core.set_input_poll = must_find("retro_set_input_poll", &missing);
    core.set_input_state = must_find("retro_set_input_state", &missing);
    core.set_controller_port_device = must_find("retro_set_controller_port_device", &missing);
    core.init = must_find("retro_init", &missing);
    core.deinit = must_find("retro_deinit", &missing);
    core.get_system_info = must_find("retro_get_system_info", &missing);
    core.get_system_av_info = must_find("retro_get_system_av_info", &missing);
    core.load_game = must_find("retro_load_game", &missing);
    core.unload_game = must_find("retro_unload_game", &missing);
    core.run = must_find("retro_run", &missing);
    core.reset = must_find("retro_reset", &missing);
    core.serialize_size = must_find("retro_serialize_size", &missing);
    core.serialize = must_find("retro_serialize", &missing);
    core.unserialize = must_find("retro_unserialize", &missing);
    core.get_memory_data = must_find("retro_get_memory_data", &missing);
    core.get_memory_size = must_find("retro_get_memory_size", &missing);
    if (missing) {
        dlclose(core.lib);
        core.lib = NULL;
        return LR_NOT_A_CORE;
    }
    if (core.api_version() != RETRO_API_VERSION) {
        logf_(LR_LOG_ERROR, "the core speaks libretro API %u, the host %u", core.api_version(), RETRO_API_VERSION);
        dlclose(core.lib);
        core.lib = NULL;
        return LR_NOT_A_CORE;
    }
    struct retro_system_info info = {0};
    core.get_system_info(&info);
    logf_(LR_LOG_INFO, "core: %s %s", info.library_name, info.library_version);

    for (size_t i = 0; i < c->n_options; i++) set_in(overrides, &n_overrides, c->options[i].key, c->options[i].value);
    config.system_dir = system_dir = owned_path(c->system_dir, "system folder");
    config.save_dir = save_dir = owned_path(c->save_dir, "save folder");
    core.set_environment(environment);
    core.set_video_refresh(video_refresh);
    core.set_audio_sample(audio_sample);
    core.set_audio_sample_batch(audio_sample_batch);
    core.set_input_poll(input_poll);
    core.set_input_state(input_state);
    core.init();
    return LR_OK;
}

static void *read_file(const char *path, size_t *size) {
    FILE *f = fopen(path, "rb");
    if (!f) return NULL;
    fseek(f, 0, SEEK_END);
    long n = ftell(f);
    fseek(f, 0, SEEK_SET);
    void *buf = n > 0 ? malloc((size_t)n) : NULL;
    if (buf && fread(buf, 1, (size_t)n, f) != (size_t)n) {
        free(buf);
        buf = NULL;
    }
    fclose(f);
    *size = buf ? (size_t)n : 0;
    return buf;
}

lr_result lr_load_game(const char *path) {
    if (game_loaded) {
        logf_(LR_LOG_ERROR, "a game is already loaded; a new game needs a new process");
        return LR_ALREADY_LOADED;
    }
    if (access(path, R_OK) != 0) {
        logf_(LR_LOG_ERROR, "can't read %s", path);
        return LR_UNREADABLE;
    }
    struct retro_system_info info = {0};
    core.get_system_info(&info);
    struct retro_game_info game = {.path = path};
    void *data = NULL;
    if (!info.need_fullpath) {
        data = read_file(path, &game.size);
        if (!data) {
            logf_(LR_LOG_ERROR, "can't read %s", path);
            return LR_UNREADABLE;
        }
        game.data = data;
    }
    bool ok = core.load_game(&game);
    free(data);
    if (!ok) {
        logf_(LR_LOG_ERROR, "the core didn't load %s", path);
        return LR_REFUSED;
    }
    game_loaded = true;
    game_ran = false;
    // A core reads no controller on a port until it's told what's plugged
    // in (vice-libretro starts every port at RETRO_DEVICE_NONE).
    for (unsigned port = 0; port < JOYPAD_PORTS; port++) core.set_controller_port_device(port, RETRO_DEVICE_JOYPAD);
    core.get_system_av_info(&av);
    logf_(LR_LOG_INFO, "loaded %s: %ux%u (max %ux%u), %.4f fps, %.0f Hz", path, av.geometry.base_width,
          av.geometry.base_height, av.geometry.max_width, av.geometry.max_height, av.timing.fps,
          av.timing.sample_rate);
    return LR_OK;
}

double lr_fps(void) { return av.timing.fps; }
double lr_sample_rate(void) { return av.timing.sample_rate; }

double lr_pixel_aspect(void) {
    const struct retro_game_geometry *picture = &av.geometry;
    if (picture->aspect_ratio <= 0 || picture->base_width == 0 || picture->base_height == 0) return 1;
    return picture->aspect_ratio * picture->base_height / picture->base_width;
}

static uint64_t frames_run;

// Where each drive's head is after the frame, beside its lights, for a
// core that reports it (POCKET_ENVIRONMENT_SET_DRIVE_HEADS).
static void note_heads(void) {
    if (!heads_cb.head || !frames) return;
    for (unsigned drive = 1; drive <= FB_DRIVES; drive++) {
        unsigned track = 0;
        int side = -1;
        bool known = heads_cb.head(drive, &track, &side);
        fb_set_head(frames, drive, (fb_head){.known = known, .track = track, .side = side});
    }
}

// The state the machine paused in, while a redraw has saved it
// (lr_redraw_in_place); gone once the machine runs again. Emulation thread.
static void *paused_state;
static size_t paused_state_size;

static void forget_paused_state(void) {
    free(paused_state);
    paused_state = NULL;
    paused_state_size = 0;
}

void lr_redraw_in_place(void) {
    if (!paused_state) {
        size_t size = core.serialize_size();
        void *state = size ? malloc(size) : NULL;
        if (state && core.serialize(state, size)) {
            paused_state = state;
            paused_state_size = size;
        } else {
            free(state);
        }
    }
    silent = true;
    core.run();
    silent = false;
    if (paused_state) core.unserialize(paused_state, paused_state_size);
}

void lr_run_frame(void) {
    // Running again: a core that puts the paused state back as this frame
    // starts has it already; one that did at once, before.
    forget_paused_state();
    deliver_keys();
    core.run();
    note_heads();
    frames_run++;
    game_ran = true;
}

uint64_t lr_frames_run(void) { return frames_run; }

void lr_finish_start(void) {
    if (!game_ran) lr_run_frame();
}

void lr_reset(void) {
    core.reset();
}

// ---- media, save states, memory ----

unsigned lr_disk_count(void) {
    return disk_cb.get_num_images ? disk_cb.get_num_images() : 0;
}

int lr_disk_index(void) {
    return disk_cb.get_image_index && lr_disk_count() > 0 ? (int)disk_cb.get_image_index() : -1;
}

lr_result lr_insert_disk(unsigned index) {
    if (index >= lr_disk_count()) return LR_NO_SUCH_DISK;
    if (!disk_cb.set_eject_state || !disk_cb.set_image_index || !disk_cb.set_eject_state(true) ||
        !disk_cb.set_image_index(index) || !disk_cb.set_eject_state(false)) {
        logf_(LR_LOG_ERROR, "the core didn't insert disk %u", index);
        return LR_REFUSED;
    }
    return LR_OK;
}

// The image the core's list holds for `path`, or the list's size if none.
static unsigned image_of(const char *path) {
    unsigned n = disk_cb.get_num_images();
    char listed[PATH_MAX];
    for (unsigned i = 0; disk_cb.get_image_path && i < n; i++)
        if (disk_cb.get_image_path(i, listed, sizeof listed) && strcmp(listed, path) == 0) return i;
    return n;
}

lr_result lr_insert_file(const char *path) {
    if (access(path, R_OK) != 0) {
        logf_(LR_LOG_ERROR, "can't read %s", path);
        return LR_UNREADABLE;
    }
    if (!disk_cb.set_eject_state || !disk_cb.add_image_index || !disk_cb.replace_image_index ||
        !disk_cb.set_image_index || !disk_cb.get_num_images) {
        logf_(LR_LOG_ERROR, "the core can't take a new image");
        return LR_REFUSED;
    }
    struct retro_game_info info = {.path = path};
    if (!disk_cb.set_eject_state(true) || !disk_cb.add_image_index()) {
        logf_(LR_LOG_ERROR, "the core didn't add an image for %s", path);
        return LR_REFUSED;
    }
    unsigned added = disk_cb.get_num_images() - 1;
    if (!disk_cb.replace_image_index(added, &info)) {
        logf_(LR_LOG_ERROR, "the core didn't take %s", path);
        return LR_REFUSED;
    }
    // A core may keep one image per file, dropping the new one when its list
    // already holds the file.
    unsigned index = disk_cb.get_num_images() > added ? added : image_of(path);
    if (index == disk_cb.get_num_images() || !disk_cb.set_image_index(index) ||
        !disk_cb.set_eject_state(false)) {
        logf_(LR_LOG_ERROR, "the core didn't insert %s", path);
        return LR_REFUSED;
    }
    return LR_OK;
}

lr_result lr_eject(void) {
    if (!disk_cb.set_eject_state || !disk_cb.set_eject_state(true)) {
        logf_(LR_LOG_ERROR, "the core didn't eject");
        return LR_REFUSED;
    }
    return LR_OK;
}

void lr_disk_label(unsigned index, char *out, size_t size) {
    if (size == 0) return;
    out[0] = '\0';
    if (disk_cb.get_image_label) disk_cb.get_image_label(index, out, size);
}

// ---- the tape deck ----

bool lr_has_tape_deck(void) {
    return tape_cb.press && tape_cb.motion && tape_cb.counter && tape_cb.insert && tape_cb.eject;
}

lr_result lr_press_tape_key(enum pocket_tape_key key) {
    if (!lr_has_tape_deck()) {
        logf_(LR_LOG_ERROR, "the core has no tape deck");
        return LR_REFUSED;
    }
    if (!tape_cb.press(key)) {
        logf_(LR_LOG_ERROR, "the tape deck didn't take key %d: no tape in", (int)key);
        return LR_REFUSED;
    }
    return LR_OK;
}

bool lr_tape_deck(enum pocket_tape_motion *motion, unsigned *counter) {
    if (!lr_has_tape_deck()) return false;
    *motion = (enum pocket_tape_motion)tape_cb.motion();
    *counter = tape_cb.counter();
    return true;
}

lr_result lr_insert_tape(const char *path) {
    if (access(path, R_OK) != 0) {
        logf_(LR_LOG_ERROR, "can't read %s", path);
        return LR_UNREADABLE;
    }
    if (!lr_has_tape_deck()) {
        logf_(LR_LOG_ERROR, "the core has no tape deck");
        return LR_REFUSED;
    }
    if (!tape_cb.insert(path)) {
        logf_(LR_LOG_ERROR, "the tape deck didn't take %s", path);
        return LR_REFUSED;
    }
    return LR_OK;
}

lr_result lr_eject_tape(void) {
    if (!lr_has_tape_deck()) {
        logf_(LR_LOG_ERROR, "the core has no tape deck");
        return LR_REFUSED;
    }
    tape_cb.eject();
    return LR_OK;
}

// ---- sectors read as given ----

lr_result lr_read_sector_as(unsigned drive, unsigned sector, const uint8_t *bytes, size_t size) {
    if (!disk_reads_cb.read_as) {
        logf_(LR_LOG_ERROR, "the core can't read a sector as given");
        return LR_REFUSED;
    }
    if (!disk_reads_cb.read_as(drive, sector, bytes, size)) {
        logf_(LR_LOG_ERROR, "drive %u didn't take sector %u as given (%zu bytes)", drive, sector, size);
        return LR_REFUSED;
    }
    return LR_OK;
}

size_t lr_state_size(void) {
    return paused_state ? paused_state_size : core.serialize_size();
}

// Paused after a redraw, the machine's state is the one it paused in
// (lr_redraw_in_place), not the redrawn frame's, which a core may not have
// put back yet.
lr_result lr_save_state(void *data, size_t size) {
    if (paused_state) {
        if (size < paused_state_size) return LR_REFUSED;
        memcpy(data, paused_state, paused_state_size);
        return LR_OK;
    }
    return core.serialize(data, size) ? LR_OK : LR_REFUSED;
}

// A state loaded is the machine's from now on: the paused one is gone.
lr_result lr_load_state(const void *data, size_t size) {
    forget_paused_state();
    return core.unserialize(data, size) ? LR_OK : LR_REFUSED;
}

const uint8_t *lr_system_ram(size_t *size) {
    *size = core.get_memory_size(RETRO_MEMORY_SYSTEM_RAM);
    return *size ? core.get_memory_data(RETRO_MEMORY_SYSTEM_RAM) : NULL;
}

void lr_close(void) {
    forget_paused_state();
    if (!core.lib) return;
    if (game_loaded) core.unload_game();
    game_loaded = false;
    core.deinit();
    dlclose(core.lib);
    core.lib = NULL;
    keyboard_cb = (struct retro_keyboard_callback){0};
    screen_cb = (struct pocket_screen_window){0};
    screen = (screen_settle){0};
    disk_cb = (struct retro_disk_control_ext_callback){0};
    tape_cb = (struct pocket_tape_control){0};
    disk_reads_cb = (struct pocket_disk_reads){0};
    heads_cb = (struct pocket_drive_heads){0};
    free_options(defaults, &n_defaults);
    free_options(overrides, &n_overrides);
    free_retired();
    free(system_dir);
    free(save_dir);
    system_dir = save_dir = NULL;
    config.system_dir = config.save_dir = NULL;
    options_changed = false;
    atomic_store(&mouse_dx_since, 0);
    atomic_store(&mouse_dy_since, 0);
    atomic_store(&mouse_held, 0);
    atomic_store(&mouse_pressed_since, 0);
    mouse_dx = mouse_dy = 0;
    mouse_buttons = 0;
    frames = NULL;
    told_frame_too_big = false;
    lights = 0;
    fast_forwarding = false;
    frames_run = 0;
    n_regions = 0;
}
