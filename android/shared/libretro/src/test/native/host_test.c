// The host's tests, against the fake core (fake_core.h).
//
//     host_test <fake core library> <scratch folder> <case>
//     host_test --list
//
// One case per process: the host takes one game per process, as the app
// does (lr_host.h). run-tests.sh runs every case.
#define _POSIX_C_SOURCE 200809L

#include <stdio.h>
#include <stdlib.h>
#include <string.h>

#include "fake_core.h"
#include "libretro.h"
#include "lr_host.h"

#define CHECK(cond)                                                     \
    do {                                                                \
        if (!(cond)) {                                                  \
            fprintf(stderr, "%s:%d: failed: %s\n", __FILE__, __LINE__, #cond); \
            exit(1);                                                    \
        }                                                               \
    } while (0)

static const char *core_path;
static const char *scratch;

static void log_message(lr_log_level level, const char *message) {
    (void)level;
    if (getenv("HOST_TEST_VERBOSE")) fprintf(stderr, "  host: %s\n", message);
}

static size_t sound_frames;
static int16_t last_sample;

static void play(const int16_t *samples, size_t frames) {
    sound_frames += frames;
    if (frames) last_sample = samples[2 * frames - 1];
}

// A game file in the scratch folder: its lines, one per disk image.
static const char *game(const char *name, const char *lines) {
    static char path[512];
    snprintf(path, sizeof path, "%s/%s", scratch, name);
    FILE *f = fopen(path, "w");
    CHECK(f != NULL);
    fputs(lines, f);
    fclose(f);
    return path;
}

static lr_result open_with(const char *library, const lr_option *options, size_t n_options) {
    lr_config config = {
        .core_path = library,
        .system_dir = scratch,
        .save_dir = scratch,
        .log = log_message,
        .audio = play,
        .options = options,
        .n_options = n_options,
    };
    return lr_open(&config);
}

static void start(const char *lines) {
    CHECK(open_with(core_path, NULL, 0) == LR_OK);
    CHECK(lr_load_game(game("game.txt", lines)) == LR_OK);
}

static const fake_ram *ram(void) {
    size_t size = 0;
    const uint8_t *data = lr_system_ram(&size);
    CHECK(data != NULL && size == sizeof(fake_ram));
    return (const fake_ram *)data;
}

// ---- the cases ----

static void opens_and_loads(void) {
    start("disk-a\n");
    CHECK(lr_fps() == FAKE_FPS);
    CHECK(lr_sample_rate() == FAKE_SAMPLE_RATE);
}

static void a_missing_core_is_no_core(void) {
    CHECK(open_with("/nowhere/fake_core.so", NULL, 0) == LR_NO_CORE);
}

static void a_library_that_is_not_a_core_is_said_so(void) {
    CHECK(open_with("libm.so.6", NULL, 0) == LR_NOT_A_CORE);
}

static void a_missing_game_is_unreadable(void) {
    CHECK(open_with(core_path, NULL, 0) == LR_OK);
    CHECK(lr_load_game("/nowhere/game.txt") == LR_UNREADABLE);
}

static void a_game_the_core_refuses_is_refused(void) {
    CHECK(open_with(core_path, NULL, 0) == LR_OK);
    CHECK(lr_load_game(game("game.txt", "refuse\n")) == LR_REFUSED);
}

static void a_process_has_one_game(void) {
    start("disk-a\n");
    CHECK(lr_load_game(game("other.txt", "disk-b\n")) == LR_ALREADY_LOADED);
}

static void a_frame_is_written_as_rgba_following_the_cores_pitch(void) {
    start("disk-a\n");
    size_t size = lr_frame_region_size();
    CHECK(size == fb_region_size(FAKE_WIDTH, FAKE_HEIGHT));
    void *memory = malloc(size);
    fb_region *region = fb_init(memory, size);
    fb_reader *reader = fb_reader_open(region);
    CHECK(region != NULL && reader != NULL);

    lr_run_frame();  // no region yet: dropped
    lr_set_frame_region(region);
    enum { STRIDE = FAKE_WIDTH * 4 + 8 };  // rows wider than the picture, as a bitmap's may be
    static uint8_t bitmap[FAKE_HEIGHT * STRIDE];
    unsigned w = 0, h = 0;
    CHECK(fb_read(reader, bitmap, FAKE_WIDTH, FAKE_HEIGHT, STRIDE, true, &w, &h) == FB_NO_NEW_FRAME);

    lr_run_frame();
    lr_run_frame();
    CHECK(fb_read(reader, bitmap, FAKE_WIDTH, FAKE_HEIGHT, STRIDE, false, &w, &h) == FB_COPIED);
    CHECK(w == FAKE_WIDTH && h == FAKE_HEIGHT);
    for (unsigned y = 0; y < FAKE_HEIGHT; y++) {
        for (unsigned x = 0; x < FAKE_WIDTH; x++) {
            uint32_t want = (3u << 12) | (y * FAKE_WIDTH + x);
            const uint8_t *p = bitmap + y * STRIDE + x * 4;
            CHECK(p[0] == ((want >> 16) & 0xff) && p[1] == ((want >> 8) & 0xff) && p[2] == (want & 0xff));
            CHECK(p[3] == 0xff);
        }
    }
    lr_close();
    fb_reader_close(reader);
    free(memory);
}

static void the_cores_sound_is_played(void) {
    start("disk-a\n");
    lr_run_frame();
    lr_run_frame();
    CHECK(sound_frames == 2 * FAKE_SAMPLES_PER_FRAME);
    CHECK(last_sample == 2);
}

static void keys_reach_the_core_in_order_before_the_next_frame(void) {
    start("disk-a\n");
    lr_key(RETROK_a, true);
    lr_key(RETROK_LSHIFT, true);
    lr_key(0, true);            // not a key
    lr_key(RETROK_LAST, true);  // nor this
    lr_run_frame();
    lr_key(RETROK_a, false);
    lr_run_frame();
    const fake_ram *r = ram();
    CHECK(r->n_keys == 3);
    CHECK(r->keys[0].code == RETROK_a && r->keys[0].down && r->keys[0].frame == 0);
    CHECK(r->keys[1].code == RETROK_LSHIFT && r->keys[1].down && r->keys[1].frame == 0);
    CHECK(r->keys[2].code == RETROK_a && !r->keys[2].down && r->keys[2].frame == 1);
}

static void every_port_is_a_joypad_once_the_game_is_in(void) {
    start("disk-a\n");
    for (unsigned port = 0; port < FAKE_PORTS; port++) CHECK(ram()->port_device[port] == RETRO_DEVICE_JOYPAD);
}

static void a_joypads_buttons_reach_the_core(void) {
    start("disk-a\n");
    uint16_t held = (1 << RETRO_DEVICE_ID_JOYPAD_UP) | (1 << RETRO_DEVICE_ID_JOYPAD_B);
    lr_set_joypad(1, held);
    lr_set_joypad(FAKE_PORTS, 0xffff);  // no such port
    lr_run_frame();
    CHECK(ram()->joypad[1] == held);
    CHECK(ram()->joypad[0] == 0);
    lr_set_joypad(1, 0);
    lr_run_frame();
    CHECK(ram()->joypad[1] == 0);
}

static void options_start_with_the_game_and_change_during_it(void) {
    lr_option green = {FAKE_OPTION, "green"};
    CHECK(open_with(core_path, &green, 1) == LR_OK);
    CHECK(lr_load_game(game("game.txt", "disk-a\n")) == LR_OK);
    CHECK(strcmp(ram()->option, "green") == 0);
    lr_set_option(FAKE_OPTION, "red");
    lr_run_frame();
    CHECK(strcmp(ram()->option, "red") == 0);
}

static void an_option_not_given_is_the_cores_default(void) {
    start("disk-a\n");
    CHECK(strcmp(ram()->option, "red") == 0);
}

static void a_state_puts_the_machine_back(void) {
    start("disk-a\n");
    for (int i = 0; i < 5; i++) lr_run_frame();
    size_t size = lr_state_size();
    CHECK(size == sizeof(fake_ram));
    static uint8_t state[sizeof(fake_ram)];
    CHECK(lr_save_state(state, size) == LR_OK);
    for (int i = 0; i < 3; i++) lr_run_frame();
    CHECK(ram()->frames == 8);
    CHECK(lr_load_state(state, size) == LR_OK);
    CHECK(ram()->frames == 5);
    CHECK(lr_load_state(state, size - 1) == LR_REFUSED);
}

static void a_games_disks_can_be_swapped(void) {
    start("disk-a\ndisk-b\ndisk-c\n");
    CHECK(lr_disk_count() == 3);
    CHECK(lr_disk_index() == 0);
    char label[16];
    lr_disk_label(1, label, sizeof label);
    CHECK(strcmp(label, "disk-b") == 0);
    CHECK(lr_insert_disk(2) == LR_OK);
    CHECK(lr_disk_index() == 2);
    CHECK(lr_insert_disk(3) == LR_NO_SUCH_DISK);
    CHECK(lr_disk_index() == 2);
}

typedef struct {
    const char *name;
    void (*run)(void);
} test_case;

#define CASE(f) {#f, f}
static const test_case cases[] = {
    CASE(opens_and_loads),
    CASE(a_missing_core_is_no_core),
    CASE(a_library_that_is_not_a_core_is_said_so),
    CASE(a_missing_game_is_unreadable),
    CASE(a_game_the_core_refuses_is_refused),
    CASE(a_process_has_one_game),
    CASE(a_frame_is_written_as_rgba_following_the_cores_pitch),
    CASE(the_cores_sound_is_played),
    CASE(keys_reach_the_core_in_order_before_the_next_frame),
    CASE(every_port_is_a_joypad_once_the_game_is_in),
    CASE(a_joypads_buttons_reach_the_core),
    CASE(options_start_with_the_game_and_change_during_it),
    CASE(an_option_not_given_is_the_cores_default),
    CASE(a_state_puts_the_machine_back),
    CASE(a_games_disks_can_be_swapped),
};

int main(int argc, char **argv) {
    size_t n = sizeof cases / sizeof cases[0];
    if (argc == 2 && strcmp(argv[1], "--list") == 0) {
        for (size_t i = 0; i < n; i++) puts(cases[i].name);
        return 0;
    }
    if (argc != 4) {
        fprintf(stderr, "usage: %s <fake core library> <scratch folder> <case> | --list\n", argv[0]);
        return 2;
    }
    core_path = argv[1];
    scratch = argv[2];
    for (size_t i = 0; i < n; i++) {
        if (strcmp(cases[i].name, argv[3]) == 0) {
            cases[i].run();
            lr_close();
            return 0;
        }
    }
    fprintf(stderr, "no case %s\n", argv[3]);
    return 2;
}
