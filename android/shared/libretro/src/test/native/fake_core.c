// The pretend core (fake_core.h): what a real core does with the host, in
// the smallest way that lets a test see it was done.
#define _POSIX_C_SOURCE 200809L

#include "fake_core.h"

#include <stddef.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "libretro.h"
#include "pocket_libretro.h"

static retro_environment_t environment;
static retro_video_refresh_t video_refresh;
static retro_audio_sample_batch_t audio_batch;
static retro_input_poll_t input_poll;
static retro_input_state_t input_state;

static fake_ram ram;
static uint8_t io[FAKE_IO_SIZE];
static uint8_t mirror[FAKE_MIRROR_SIZE];
static char disks[FAKE_MAX_DISKS][512];  // names, or a replaced image's path
static unsigned n_disks, disk_index;
static bool tray_open;
static retro_set_led_state_t set_led;
static int drive_light;  // as last set; -1 before
static bool started;     // the game's first frame has run

// A row is wider than the picture, so the host must follow the pitch.
#define PITCH_PIXELS (FAKE_WIDTH + 4)
static uint32_t picture[FAKE_HEIGHT * PITCH_PIXELS];
static int16_t sound[FAKE_SAMPLES_PER_FRAME * 2];

static void read_option(void) {
    struct retro_variable var = {.key = FAKE_OPTION};
    if (environment(RETRO_ENVIRONMENT_GET_VARIABLE, &var) && var.value)
        snprintf(ram.option, sizeof ram.option, "%s", var.value);
}

static void keyboard_event(bool down, unsigned keycode, uint32_t character, uint16_t modifiers) {
    (void)character;
    (void)modifiers;
    if (ram.n_keys == FAKE_MAX_KEYS) return;
    ram.keys[ram.n_keys++] = (fake_key){.code = (uint16_t)keycode, .down = down, .frame = ram.frames};
}

// ---- disk control ----

static bool set_eject_state(bool ejected) {
    tray_open = ejected;
    return true;
}
static bool get_eject_state(void) { return tray_open; }
static unsigned get_image_index(void) { return disk_index; }
static bool set_image_index(unsigned index) {
    if (!tray_open || index >= n_disks) return false;
    disk_index = index;
    return true;
}
static unsigned get_num_images(void) { return n_disks; }
static void drop_image(unsigned index) {
    memmove(disks[index], disks[index + 1], (n_disks - index - 1) * sizeof disks[0]);
    n_disks--;
}
// A replaced image is named by its file's path; one named FAKE_CRASH crashes the core.
// Like vice, the core keeps one image per file: a file the list already holds
// drops the image being replaced.
static bool replace_image_index(unsigned index, const struct retro_game_info *info) {
    if (!tray_open || index >= n_disks || !info || !info->path) return false;
    const char *slash = strrchr(info->path, '/');
    if (strcmp(slash ? slash + 1 : info->path, FAKE_CRASH) == 0) abort();
    for (unsigned i = 0; i < n_disks; i++) {
        if (i != index && strcmp(disks[i], info->path) == 0) {
            drop_image(index);
            return true;
        }
    }
    snprintf(disks[index], sizeof disks[0], "%s", info->path);
    return true;
}
static bool add_image_index(void) {
    if (!tray_open || n_disks == FAKE_MAX_DISKS) return false;
    disks[n_disks++][0] = '\0';
    return true;
}
static bool set_initial_image(unsigned index, const char *path) {
    (void)index;
    (void)path;
    return false;
}
static bool get_image_path(unsigned index, char *path, size_t len) {
    if (index >= n_disks) return false;
    snprintf(path, len, "%s", disks[index]);
    return true;
}
static bool get_image_label(unsigned index, char *label, size_t len) {
    if (index >= n_disks) return false;
    snprintf(label, len, "%s", disks[index]);
    return true;
}

static const struct retro_disk_control_ext_callback disk_control = {
    .set_eject_state = set_eject_state,
    .get_eject_state = get_eject_state,
    .get_image_index = get_image_index,
    .set_image_index = set_image_index,
    .get_num_images = get_num_images,
    .replace_image_index = replace_image_index,
    .add_image_index = add_image_index,
    .set_initial_image = set_initial_image,
    .get_image_path = get_image_path,
    .get_image_label = get_image_label,
};

// ---- the tape deck (pocket_libretro.h) ----
// A tape is in when the game lists FAKE_TAPE. Its counter moves each frame
// the deck runs: FAKE_TAPE_PLAY_STEP playing, FAKE_TAPE_WIND_STEP winding,
// and rewinding stops the deck at 0, as a real deck's end of tape does.

static bool tape_in;
static enum pocket_tape_motion tape_motion;
static unsigned tape_counter;

static bool press_tape_key(unsigned key) {
    if (!tape_in) return false;
    switch (key) {
    case POCKET_TAPE_STOP: tape_motion = POCKET_TAPE_STOPPED; return true;
    case POCKET_TAPE_PLAY: tape_motion = POCKET_TAPE_PLAYING; return true;
    case POCKET_TAPE_FORWARD: tape_motion = POCKET_TAPE_FORWARDING; return true;
    case POCKET_TAPE_REWIND: tape_motion = POCKET_TAPE_REWINDING; return true;
    case POCKET_TAPE_RESET_COUNTER: tape_counter = 0; return true;
    default: return false;
    }
}
static unsigned get_tape_motion(void) { return tape_in ? tape_motion : POCKET_TAPE_EMPTY; }
static unsigned get_tape_counter(void) { return tape_counter; }

static void run_tape(void) {
    switch (tape_motion) {
    case POCKET_TAPE_PLAYING: tape_counter = (tape_counter + FAKE_TAPE_PLAY_STEP) % 1000; break;
    case POCKET_TAPE_FORWARDING: tape_counter = (tape_counter + FAKE_TAPE_WIND_STEP) % 1000; break;
    case POCKET_TAPE_REWINDING:
        if (tape_counter <= FAKE_TAPE_WIND_STEP) {
            tape_counter = 0;
            tape_motion = POCKET_TAPE_STOPPED;
        } else {
            tape_counter -= FAKE_TAPE_WIND_STEP;
        }
        break;
    default: break;
    }
}

// A cassette put in during play: any file, as the deck takes it; FAKE_CRASH crashes the core.
static bool insert_tape(const char *path) {
    const char *slash = strrchr(path, '/');
    if (strcmp(slash ? slash + 1 : path, FAKE_CRASH) == 0) abort();
    tape_in = true;
    tape_motion = POCKET_TAPE_STOPPED;
    tape_counter = 0;
    return true;
}
static void eject_tape(void) {
    tape_in = false;
    tape_motion = POCKET_TAPE_STOPPED;
}

static const struct pocket_tape_control tape_control = {
    .press = press_tape_key,
    .motion = get_tape_motion,
    .counter = get_tape_counter,
    .insert = insert_tape,
    .eject = eject_tape,
};

// ---- sectors read as given (pocket_libretro.h) ----

static bool read_sector_as(unsigned drive, unsigned sector, const uint8_t *bytes, size_t size) {
    if (drive != 1 || tray_open || sector < 1 || sector > FAKE_SECTORS || size != FAKE_SECTOR_SIZE) return false;
    ram.sector_read_as = sector;
    memcpy(ram.sector_bytes, bytes, size);
    return true;
}

static const struct pocket_disk_reads disk_reads = {.read_as = read_sector_as};

// ---- the drive's head (pocket_libretro.h) ----

static bool drive_head(unsigned drive, unsigned *track, int *side) {
    if (drive != 1 || tray_open) return false;
    *track = FAKE_HEAD_TRACK(ram.frames);
    *side = -1;
    return true;
}

static const struct pocket_drive_heads drive_heads = {.head = drive_head};

// ---- the libretro API ----

RETRO_API unsigned retro_api_version(void) { return RETRO_API_VERSION; }

RETRO_API void retro_set_environment(retro_environment_t cb) {
    environment = cb;
    static const struct retro_variable variables[] = {{FAKE_OPTION, "Colour; red|green"}, {NULL, NULL}};
    environment(RETRO_ENVIRONMENT_SET_VARIABLES, (void *)variables);
}
RETRO_API void retro_set_video_refresh(retro_video_refresh_t cb) { video_refresh = cb; }
RETRO_API void retro_set_audio_sample(retro_audio_sample_t cb) { (void)cb; }
RETRO_API void retro_set_audio_sample_batch(retro_audio_sample_batch_t cb) { audio_batch = cb; }
RETRO_API void retro_set_input_poll(retro_input_poll_t cb) { input_poll = cb; }
RETRO_API void retro_set_input_state(retro_input_state_t cb) { input_state = cb; }

RETRO_API void retro_set_controller_port_device(unsigned port, unsigned device) {
    if (port < FAKE_PORTS) ram.port_device[port] = device;
}

// The system folder's pointer, kept from retro_init as atari800 keeps it.
static const char *system_folder;

RETRO_API void retro_init(void) {
    memset(&ram, 0, sizeof ram);
    system_folder = NULL;
    environment(RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY, &system_folder);
}
RETRO_API void retro_deinit(void) {}

RETRO_API void retro_get_system_info(struct retro_system_info *info) {
    *info = (struct retro_system_info){
        .library_name = "fake", .library_version = "1", .valid_extensions = "txt", .need_fullpath = true};
}

RETRO_API void retro_get_system_av_info(struct retro_system_av_info *info) {
    *info = (struct retro_system_av_info){
        .geometry = {FAKE_WIDTH, FAKE_HEIGHT, FAKE_WIDTH, FAKE_HEIGHT, FAKE_WIDTH * FAKE_PIXEL_ASPECT / FAKE_HEIGHT},
        .timing = {FAKE_FPS, FAKE_SAMPLE_RATE},
    };
}

RETRO_API bool retro_load_game(const struct retro_game_info *game) {
    FILE *f = game && game->path ? fopen(game->path, "r") : NULL;
    if (!f) return false;
    char line[64];
    n_disks = 0;
    while (n_disks < FAKE_MAX_DISKS && fgets(line, sizeof line, f)) {
        line[strcspn(line, "\r\n")] = '\0';
        if (line[0]) snprintf(disks[n_disks++], sizeof disks[0], "%s", line);
    }
    fclose(f);
    if (n_disks > 0 && strcmp(disks[0], "refuse") == 0) return false;
    snprintf(ram.system_dir, sizeof ram.system_dir, "%s", system_folder ? system_folder : "");
    tape_in = false;
    for (unsigned i = 0; i < n_disks; i++) tape_in |= strcmp(disks[i], FAKE_TAPE) == 0;
    tape_motion = POCKET_TAPE_STOPPED;
    tape_counter = 0;

    enum retro_pixel_format format = RETRO_PIXEL_FORMAT_XRGB8888;
    environment(RETRO_ENVIRONMENT_SET_PIXEL_FORMAT, &format);
    struct retro_keyboard_callback keyboard = {keyboard_event};
    environment(RETRO_ENVIRONMENT_SET_KEYBOARD_CALLBACK, &keyboard);
    environment(RETRO_ENVIRONMENT_SET_DISK_CONTROL_EXT_INTERFACE, (void *)&disk_control);
    environment(POCKET_ENVIRONMENT_SET_TAPE_CONTROL, (void *)&tape_control);
    environment(POCKET_ENVIRONMENT_SET_DISK_READS, (void *)&disk_reads);
    environment(POCKET_ENVIRONMENT_SET_DRIVE_HEADS, (void *)&drive_heads);
    struct retro_led_interface led = {0};
    set_led = environment(RETRO_ENVIRONMENT_GET_LED_INTERFACE, &led) ? led.set_led_state : NULL;
    drive_light = -1;
    started = false;
    read_option();

    for (unsigned i = 0; i < FAKE_IO_SIZE; i++) io[i] = FAKE_IO_BYTE(i);
    for (unsigned i = 0; i < FAKE_MIRROR_SIZE; i++) mirror[i] = FAKE_MIRROR_BYTE(i);
    struct retro_memory_descriptor descriptors[] = {
        {0, io, 0, FAKE_IO_START, 0, 0, FAKE_IO_SIZE, "IO"},
        {0, mirror, 0, FAKE_MIRROR_START, (size_t)~(FAKE_MIRROR_END - FAKE_MIRROR_START), 0, FAKE_MIRROR_SIZE, "MIR"},
        {0, mirror, 0, FAKE_DISCONNECTED_START, (size_t)~0x1ff, 0x80, FAKE_MIRROR_SIZE, "DIS"},
    };
    struct retro_memory_map map = {descriptors, sizeof descriptors / sizeof descriptors[0]};
    environment(RETRO_ENVIRONMENT_SET_MEMORY_MAPS, &map);
    return true;
}

RETRO_API void retro_unload_game(void) {}

// Each pixel: the frame's number (12 bits) above its own place in the picture.
static void draw(void) {
    for (unsigned y = 0; y < FAKE_HEIGHT; y++)
        for (unsigned x = 0; x < FAKE_WIDTH; x++)
            picture[y * PITCH_PIXELS + x] = ((ram.frames & 0xfff) << 12) | (y * FAKE_WIDTH + x);
}

_Static_assert(offsetof(fake_ram, frames_fast_forwarded) == FAKE_RAM_FAST_FORWARDED,
               "FakeCore.Ram reads frames_fast_forwarded at FAKE_RAM_FAST_FORWARDED");

RETRO_API void retro_run(void) {
    bool changed = false;
    bool fast_forwarding = false;
    if (environment(RETRO_ENVIRONMENT_GET_FASTFORWARDING, &fast_forwarding) && fast_forwarding)
        ram.frames_fast_forwarded++;
    if (environment(RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE, &changed) && changed) read_option();
    input_poll();
    for (unsigned port = 0; port < FAKE_PORTS; port++) {
        bool joypad = ram.port_device[port] == RETRO_DEVICE_JOYPAD;
        ram.joypad[port] = joypad ? (uint16_t)input_state(port, RETRO_DEVICE_JOYPAD, 0, RETRO_DEVICE_ID_JOYPAD_MASK) : 0;
        for (unsigned stick = 0; stick < 2; stick++)
            for (unsigned axis = 0; axis < 2; axis++)
                ram.analog[port][stick][axis] = joypad ? input_state(port, RETRO_DEVICE_ANALOG, stick, axis) : 0;
    }
    for (unsigned port = 0; port < FAKE_MOUSE_PORTS; port++) {
        ram.mouse_x[port] = input_state(port, RETRO_DEVICE_MOUSE, 0, RETRO_DEVICE_ID_MOUSE_X);
        ram.mouse_y[port] = input_state(port, RETRO_DEVICE_MOUSE, 0, RETRO_DEVICE_ID_MOUSE_Y);
        ram.mouse_x_all[port] += ram.mouse_x[port];
        ram.mouse_y_all[port] += ram.mouse_y[port];
        ram.mouse_buttons[port] = (uint8_t)(input_state(port, RETRO_DEVICE_MOUSE, 0, RETRO_DEVICE_ID_MOUSE_LEFT) |
                                            input_state(port, RETRO_DEVICE_MOUSE, 0, RETRO_DEVICE_ID_MOUSE_RIGHT) << 1 |
                                            input_state(port, RETRO_DEVICE_MOUSE, 0, RETRO_DEVICE_ID_MOUSE_MIDDLE) << 2);
    }
    if (set_led && drive_light != !tray_open) {
        drive_light = !tray_open;
        set_led(FAKE_DRIVE_LIGHT, drive_light);
    }
    if (!started) ram.frames = 0;
    started = true;
    ram.frames++;
    run_tape();
    draw();
    video_refresh(picture, FAKE_WIDTH, FAKE_HEIGHT, PITCH_PIXELS * sizeof picture[0]);
    for (unsigned i = 0; i < FAKE_SAMPLES_PER_FRAME * 2; i++) sound[i] = (int16_t)ram.frames;
    audio_batch(sound, FAKE_SAMPLES_PER_FRAME);
}

RETRO_API void retro_reset(void) { ram.resets++; }

RETRO_API size_t retro_serialize_size(void) { return sizeof ram; }
RETRO_API bool retro_serialize(void *data, size_t size) {
    if (size < sizeof ram) return false;
    memcpy(data, &ram, sizeof ram);
    return true;
}
RETRO_API bool retro_unserialize(const void *data, size_t size) {
    if (size < sizeof ram) return false;
    memcpy(&ram, data, sizeof ram);
    return true;
}

RETRO_API void *retro_get_memory_data(unsigned id) { return id == RETRO_MEMORY_SYSTEM_RAM ? &ram : NULL; }
RETRO_API size_t retro_get_memory_size(unsigned id) { return id == RETRO_MEMORY_SYSTEM_RAM ? sizeof ram : 0; }
