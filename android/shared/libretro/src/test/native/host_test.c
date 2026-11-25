// The host's tests, against the fake core (fake_core.h).
//
//     host_test <fake core library> <scratch folder> <case>
//     host_test --list
//
// One case per process: the host takes one game per process, as the app
// does (lr_host.h). run-tests.sh runs every case.
#define _POSIX_C_SOURCE 200809L

#include <pthread.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

#include "fake_core.h"
#include "libretro.h"
#include "lr_host.h"
#include "runner.h"
#include "typing.h"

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
    CHECK(lr_pixel_aspect() == FAKE_PIXEL_ASPECT);
}

// The core keeps the system folder's pointer from retro_init and reads it as
// the game loads; the caller's string is gone by then.
static void the_core_reads_its_system_folder_after_the_callers_string_is_gone(void) {
    char folder[128];
    snprintf(folder, sizeof folder, "%s", scratch);
    lr_config config = {.core_path = core_path, .system_dir = folder, .save_dir = folder, .log = log_message, .audio = play};
    CHECK(lr_open(&config) == LR_OK);
    memset(folder, 'x', sizeof folder - 1);
    CHECK(lr_load_game(game("game.txt", "disk-a\n")) == LR_OK);
    CHECK(strcmp(ram()->system_dir, scratch) == 0);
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
    CHECK(fb_read(reader, bitmap, FAKE_WIDTH, FAKE_HEIGHT, STRIDE, (fb_crop){FB_CROP_EDGES, 0, 0, 0, 0}, true, &w, &h) == FB_NO_NEW_FRAME);

    lr_run_frame();
    lr_run_frame();
    CHECK(fb_read(reader, bitmap, FAKE_WIDTH, FAKE_HEIGHT, STRIDE, (fb_crop){FB_CROP_EDGES, 0, 0, 0, 0}, false, &w, &h) == FB_COPIED);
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

static void the_cores_lights_are_kept_beside_the_frame(void) {
    start("disk-a\n");
    size_t size = lr_frame_region_size();
    void *memory = malloc(size);
    fb_region *region = fb_init(memory, size);
    fb_reader *reader = fb_reader_open(region);
    CHECK(region != NULL && reader != NULL);

    lr_run_frame();  // the light goes on with no region to keep it in yet
    lr_set_frame_region(region);
    CHECK(fb_lights(reader) == 1u << FAKE_DRIVE_LIGHT);
    CHECK(lr_eject() == LR_OK);
    lr_run_frame();
    CHECK(fb_lights(reader) == 0);
    lr_close();
    fb_reader_close(reader);
    free(memory);
}

static void the_drives_heads_are_kept_beside_the_frame(void) {
    start("disk-a\n");
    size_t size = lr_frame_region_size();
    void *memory = malloc(size);
    fb_region *region = fb_init(memory, size);
    fb_reader *reader = fb_reader_open(region);
    CHECK(region != NULL && reader != NULL);
    lr_set_frame_region(region);

    for (int i = 0; i < 3; i++) lr_run_frame();
    fb_head head = fb_head_of(reader, 1);
    CHECK(head.known && head.side == -1);
    CHECK(head.track == FAKE_HEAD_TRACK(ram()->frames));  // after the frame, where the core left it
    CHECK(!fb_head_of(reader, 2).known);                       // a drive it doesn't report
    CHECK(lr_eject() == LR_OK);
    lr_run_frame();
    CHECK(!fb_head_of(reader, 1).known);  // no disk: no head to show
    lr_close();
    fb_reader_close(reader);
    free(memory);
}

// What the deck's doing, after the frames run since the last look.
static enum pocket_tape_motion deck(unsigned *counter) {
    enum pocket_tape_motion motion;
    CHECK(lr_tape_deck(&motion, counter));
    return motion;
}

static void the_tape_deck_takes_its_keys(void) {
    start("tape\n");
    CHECK(lr_has_tape_deck());
    unsigned counter = 99;
    CHECK(deck(&counter) == POCKET_TAPE_STOPPED && counter == 0);

    CHECK(lr_press_tape_key(POCKET_TAPE_PLAY) == LR_OK);
    for (int i = 0; i < 3; i++) lr_run_frame();
    CHECK(deck(&counter) == POCKET_TAPE_PLAYING && counter == 3 * FAKE_TAPE_PLAY_STEP);

    CHECK(lr_press_tape_key(POCKET_TAPE_FORWARD) == LR_OK);
    lr_run_frame();
    CHECK(deck(&counter) == POCKET_TAPE_FORWARDING && counter == 3 * FAKE_TAPE_PLAY_STEP + FAKE_TAPE_WIND_STEP);

    CHECK(lr_press_tape_key(POCKET_TAPE_REWIND) == LR_OK);
    for (int i = 0; i < 4; i++) lr_run_frame();
    CHECK(deck(&counter) == POCKET_TAPE_STOPPED && counter == 0);  // the tape's start stops it

    CHECK(lr_press_tape_key(POCKET_TAPE_PLAY) == LR_OK);
    lr_run_frame();
    CHECK(lr_press_tape_key(POCKET_TAPE_RESET_COUNTER) == LR_OK);
    CHECK(deck(&counter) == POCKET_TAPE_PLAYING && counter == 0);
    CHECK(lr_press_tape_key(POCKET_TAPE_STOP) == LR_OK);
    CHECK(deck(&counter) == POCKET_TAPE_STOPPED);
}

static void a_deck_with_no_tape_in_refuses_its_keys(void) {
    start("disk-a\n");
    CHECK(lr_has_tape_deck());
    CHECK(lr_press_tape_key(POCKET_TAPE_PLAY) == LR_REFUSED);
    unsigned counter;
    CHECK(deck(&counter) == POCKET_TAPE_EMPTY);
}

static void a_cassette_goes_in_and_out_during_play(void) {
    start("disk-a\n");
    unsigned counter;
    CHECK(deck(&counter) == POCKET_TAPE_EMPTY);
    CHECK(lr_insert_tape(game("level2.tap", "")) == LR_OK);
    CHECK(deck(&counter) == POCKET_TAPE_STOPPED && counter == 0);  // no key pressed for it
    CHECK(lr_press_tape_key(POCKET_TAPE_PLAY) == LR_OK);
    lr_run_frame();
    CHECK(deck(&counter) == POCKET_TAPE_PLAYING && counter == FAKE_TAPE_PLAY_STEP);
    CHECK(lr_eject_tape() == LR_OK);
    CHECK(deck(&counter) == POCKET_TAPE_EMPTY);
    CHECK(lr_insert_tape("/nowhere/level3.tap") == LR_UNREADABLE);
}

static void a_core_without_a_deck_has_none(void) {
    CHECK(open_with(core_path, NULL, 0) == LR_OK);  // the fake core hands its deck over with a game
    CHECK(!lr_has_tape_deck());
    unsigned counter = 7;
    enum pocket_tape_motion motion = POCKET_TAPE_PLAYING;
    CHECK(!lr_tape_deck(&motion, &counter) && counter == 7 && motion == POCKET_TAPE_PLAYING);
    CHECK(lr_press_tape_key(POCKET_TAPE_PLAY) == LR_REFUSED);
    CHECK(lr_insert_tape(game("level2.tap", "")) == LR_REFUSED);
    CHECK(lr_eject_tape() == LR_REFUSED);
}

static void a_drives_sector_reads_as_given(void) {
    start("disk-a\n");
    uint8_t bytes[FAKE_SECTOR_SIZE];
    for (unsigned i = 0; i < sizeof bytes; i++) bytes[i] = (uint8_t)(i ^ 0x5a);
    CHECK(lr_read_sector_as(1, 361, bytes, sizeof bytes) == LR_OK);
    CHECK(ram()->sector_read_as == 361);
    CHECK(memcmp(ram()->sector_bytes, bytes, sizeof bytes) == 0);
    // Refused: another drive, a sector of another size, or with the tray open.
    CHECK(lr_read_sector_as(2, 361, bytes, sizeof bytes) == LR_REFUSED);
    CHECK(lr_read_sector_as(1, 361, bytes, sizeof bytes - 1) == LR_REFUSED);
    CHECK(lr_eject() == LR_OK);
    CHECK(lr_read_sector_as(1, 361, bytes, sizeof bytes) == LR_REFUSED);
}

static void a_core_without_sector_reads_refuses_them(void) {
    CHECK(open_with(core_path, NULL, 0) == LR_OK);  // the fake core hands its drive over with a game
    uint8_t bytes[FAKE_SECTOR_SIZE] = {0};
    CHECK(lr_read_sector_as(1, 361, bytes, sizeof bytes) == LR_REFUSED);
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

static void a_sticks_position_reaches_the_core_and_stays(void) {
    start("disk-a\n");
    lr_set_analog(1, RETRO_DEVICE_INDEX_ANALOG_LEFT, -32768, 12345);
    lr_set_analog(1, RETRO_DEVICE_INDEX_ANALOG_BUTTON, 1, 1);  // not a stick
    lr_set_analog(FAKE_PORTS, RETRO_DEVICE_INDEX_ANALOG_LEFT, 1, 1);  // no such port
    lr_run_frame();
    lr_run_frame();
    CHECK(ram()->analog[1][RETRO_DEVICE_INDEX_ANALOG_LEFT][RETRO_DEVICE_ID_ANALOG_X] == -32768);
    CHECK(ram()->analog[1][RETRO_DEVICE_INDEX_ANALOG_LEFT][RETRO_DEVICE_ID_ANALOG_Y] == 12345);
    CHECK(ram()->analog[1][RETRO_DEVICE_INDEX_ANALOG_RIGHT][RETRO_DEVICE_ID_ANALOG_X] == 0);
    CHECK(ram()->analog[0][RETRO_DEVICE_INDEX_ANALOG_LEFT][RETRO_DEVICE_ID_ANALOG_X] == 0);
    lr_set_analog(1, RETRO_DEVICE_INDEX_ANALOG_LEFT, 0, 0);
    lr_run_frame();
    CHECK(ram()->analog[1][RETRO_DEVICE_INDEX_ANALOG_LEFT][RETRO_DEVICE_ID_ANALOG_Y] == 0);
}

static void options_start_with_the_game(void) {
    lr_option green = {FAKE_OPTION, "green"};
    CHECK(open_with(core_path, &green, 1) == LR_OK);
    CHECK(lr_load_game(game("game.txt", "disk-a\n")) == LR_OK);
    CHECK(strcmp(ram()->option, "green") == 0);
}

static void an_option_not_given_is_the_cores_default(void) {
    start("disk-a\n");
    CHECK(strcmp(ram()->option, "red") == 0);
}

static void a_changed_option_reaches_the_core_before_its_next_frame(void) {
    start("disk-a\n");
    lr_run_frame();
    CHECK(lr_set_options(&(lr_option){FAKE_OPTION, "green"}, 1) == LR_OK);
    CHECK(strcmp(ram()->option, "red") == 0);
    lr_run_frame();
    CHECK(strcmp(ram()->option, "green") == 0);
}

static void options_with_one_the_core_never_declared_change_none(void) {
    start("disk-a\n");
    const lr_option options[] = {{FAKE_OPTION, "green"}, {"fake_size", "big"}};
    CHECK(lr_set_options(options, 2) == LR_REFUSED);
    lr_run_frame();
    CHECK(strcmp(ram()->option, "red") == 0);
}

static void mouse_moves_add_up_until_the_next_frame(void) {
    start("disk-a\n");
    lr_move_mouse(3, 4);
    lr_move_mouse(-1, 2);
    lr_run_frame();
    CHECK(ram()->mouse_x[0] == 2 && ram()->mouse_y[0] == 6);
    CHECK(ram()->mouse_x[1] == 0 && ram()->mouse_y[1] == 0);  // one mouse, on port 0
    lr_run_frame();
    CHECK(ram()->mouse_x[0] == 0 && ram()->mouse_y[0] == 0);
}

static void a_move_too_big_for_one_frame_goes_on_in_the_next(void) {
    start("disk-a\n");
    lr_move_mouse(40000, -40000);
    lr_run_frame();
    CHECK(ram()->mouse_x[0] == INT16_MAX && ram()->mouse_y[0] == -INT16_MAX);
    lr_run_frame();
    CHECK(ram()->mouse_x[0] == 40000 - INT16_MAX && ram()->mouse_y[0] == INT16_MAX - 40000);
}

static void mouse_buttons_reach_the_core(void) {
    start("disk-a\n");
    lr_set_mouse_buttons(LR_MOUSE_LEFT | LR_MOUSE_MIDDLE);
    lr_run_frame();
    CHECK(ram()->mouse_buttons[0] == (1 | 4));
    CHECK(ram()->mouse_buttons[1] == 0);
    lr_set_mouse_buttons(0);
    lr_run_frame();
    CHECK(ram()->mouse_buttons[0] == 0);
}

static void a_click_between_two_frames_is_held_for_one(void) {
    start("disk-a\n");
    lr_set_mouse_buttons(LR_MOUSE_LEFT);
    lr_set_mouse_buttons(0);
    lr_run_frame();
    CHECK(ram()->mouse_buttons[0] == 1);
    lr_run_frame();
    CHECK(ram()->mouse_buttons[0] == 0);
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

static void a_new_file_goes_in_the_tray_as_a_new_image(void) {
    start("disk-a\n");
    const char *path = game("disk-new.txt", "");
    CHECK(lr_insert_file(path) == LR_OK);
    CHECK(lr_disk_count() == 2);
    CHECK(lr_disk_index() == 1);
    char label[512];
    lr_disk_label(1, label, sizeof label);
    CHECK(strcmp(label, path) == 0);
    CHECK(lr_insert_file("/nowhere/disk.txt") == LR_UNREADABLE);
    CHECK(lr_disk_count() == 2);
}

static void a_file_the_list_holds_goes_in_as_that_image(void) {
    start("disk-a\n");
    const char *path = game("disk-new.txt", "");
    CHECK(lr_insert_file(path) == LR_OK);
    CHECK(lr_insert_disk(0) == LR_OK);
    CHECK(lr_insert_file(path) == LR_OK);
    CHECK(lr_disk_count() == 2);
    CHECK(lr_disk_index() == 1);
}

static void ejecting_opens_the_tray(void) {
    start("disk-a\ndisk-b\n");
    CHECK(lr_eject() == LR_OK);
    CHECK(lr_insert_disk(1) == LR_OK);
    CHECK(lr_disk_index() == 1);
}

static void memory_is_read_by_address_space(void) {
    start("disk-a\n");
    uint8_t out[4];
    CHECK(lr_read_memory("IO", FAKE_IO_START + 2, out, sizeof out) == LR_OK);
    for (unsigned i = 0; i < sizeof out; i++) CHECK(out[i] == FAKE_IO_BYTE(2 + i));
}

static void mirrored_addresses_read_the_same_memory(void) {
    start("disk-a\n");
    uint8_t first, again;
    CHECK(lr_read_memory("MIR", FAKE_MIRROR_START + 5, &first, 1) == LR_OK);
    CHECK(lr_read_memory("MIR", FAKE_MIRROR_END - FAKE_MIRROR_SIZE + 1 + 5, &again, 1) == LR_OK);
    CHECK(first == FAKE_MIRROR_BYTE(5) && again == FAKE_MIRROR_BYTE(5));
}

static void memory_outside_the_map_is_refused(void) {
    start("disk-a\n");
    uint8_t out[4];
    CHECK(lr_read_memory("IO", FAKE_IO_START + FAKE_IO_SIZE - 2, out, sizeof out) == LR_REFUSED);
    CHECK(lr_read_memory("", FAKE_IO_START, out, 1) == LR_REFUSED);
    CHECK(lr_read_memory("MIR", FAKE_MIRROR_END + 1, out, 1) == LR_REFUSED);
}

static void memory_with_disconnected_address_lines_is_refused(void) {
    start("disk-a\n");
    uint8_t out;
    CHECK(lr_read_memory("DIS", FAKE_DISCONNECTED_START, &out, 1) == LR_REFUSED);
}

static void a_reset_reaches_the_core(void) {
    start("disk-a\n");
    lr_reset();
    CHECK(ram()->resets == 1);
}

// ---- the emulator thread (runner.h) ----

static void sleep_ms(long ms) {
    nanosleep(&(struct timespec){ms / 1000, (ms % 1000) * 1000000L}, NULL);
}

typedef struct {
    uint32_t frames;
    pthread_t thread;
} looked;

static void look(void *context) {
    looked *seen = context;
    seen->frames = ram()->frames;
    seen->thread = pthread_self();
}

static uint32_t frames_now(void) {
    looked seen;
    runner_call(look, &seen);
    return seen.frames;
}

static void frames_run_at_the_cores_rate(void) {
    start("disk-a\n");
    runner_start();
    sleep_ms(400);
    runner_stop();
    uint32_t frames = frames_now();
    CHECK(frames >= 14 && frames <= 26);  // 20 at 50 a second
}

static void a_faster_speed_runs_more_frames(void) {
    start("disk-a\n");
    runner_set_speed(200);
    runner_start();
    sleep_ms(400);
    runner_stop();
    uint32_t frames = frames_now();
    CHECK(frames >= 30 && frames <= 50);  // 40
}

static void paused_it_runs_no_frames_but_still_does_jobs(void) {
    start("disk-a\n");
    runner_set_paused(true);
    runner_start();
    sleep_ms(200);
    looked seen;
    runner_call(look, &seen);
    CHECK(seen.frames == 0);
    CHECK(!pthread_equal(seen.thread, pthread_self()));
    runner_set_paused(false);
    sleep_ms(200);
    CHECK(frames_now() > 0);
    runner_stop();
}

static void a_job_runs_on_the_emulator_thread_and_here_when_none_runs(void) {
    start("disk-a\n");
    looked seen;
    runner_call(look, &seen);
    CHECK(pthread_equal(seen.thread, pthread_self()));
    runner_start();
    runner_call(look, &seen);
    CHECK(!pthread_equal(seen.thread, pthread_self()));
    runner_stop();
    runner_call(look, &seen);
    CHECK(pthread_equal(seen.thread, pthread_self()));
}

static void typing_moves_on_a_step_before_each_frame(void) {
    start("disk-a\n");
    static typing_stroke table[TYPING_TABLE_SIZE];
    table['a'] = (typing_stroke){RETROK_a, 0};
    typing_init(table, lr_key);
    CHECK(typing_start((const uint8_t *)"a", 1) == 1);
    runner_start();
    sleep_ms(300);
    runner_stop();
    const fake_ram *r = ram();
    CHECK(r->n_keys == 2);
    CHECK(r->keys[0].code == RETROK_a && r->keys[0].down);
    CHECK(r->keys[1].code == RETROK_a && !r->keys[1].down && r->keys[1].frame - r->keys[0].frame == 3);
    typing_close();
}

typedef struct {
    const char *name;
    void (*run)(void);
} test_case;

#define CASE(f) {#f, f}
static const test_case cases[] = {
    CASE(the_core_reads_its_system_folder_after_the_callers_string_is_gone),
    CASE(opens_and_loads),
    CASE(a_missing_core_is_no_core),
    CASE(a_library_that_is_not_a_core_is_said_so),
    CASE(a_missing_game_is_unreadable),
    CASE(a_game_the_core_refuses_is_refused),
    CASE(a_process_has_one_game),
    CASE(a_frame_is_written_as_rgba_following_the_cores_pitch),
    CASE(the_cores_lights_are_kept_beside_the_frame),
    CASE(the_drives_heads_are_kept_beside_the_frame),
    CASE(the_cores_sound_is_played),
    CASE(keys_reach_the_core_in_order_before_the_next_frame),
    CASE(every_port_is_a_joypad_once_the_game_is_in),
    CASE(a_joypads_buttons_reach_the_core),
    CASE(a_sticks_position_reaches_the_core_and_stays),
    CASE(options_start_with_the_game),
    CASE(an_option_not_given_is_the_cores_default),
    CASE(a_changed_option_reaches_the_core_before_its_next_frame),
    CASE(options_with_one_the_core_never_declared_change_none),
    CASE(mouse_moves_add_up_until_the_next_frame),
    CASE(a_move_too_big_for_one_frame_goes_on_in_the_next),
    CASE(mouse_buttons_reach_the_core),
    CASE(the_tape_deck_takes_its_keys),
    CASE(a_deck_with_no_tape_in_refuses_its_keys),
    CASE(a_cassette_goes_in_and_out_during_play),
    CASE(a_core_without_a_deck_has_none),
    CASE(a_drives_sector_reads_as_given),
    CASE(a_core_without_sector_reads_refuses_them),
    CASE(a_click_between_two_frames_is_held_for_one),
    CASE(a_state_puts_the_machine_back),
    CASE(a_games_disks_can_be_swapped),
    CASE(a_new_file_goes_in_the_tray_as_a_new_image),
    CASE(a_file_the_list_holds_goes_in_as_that_image),
    CASE(ejecting_opens_the_tray),
    CASE(memory_is_read_by_address_space),
    CASE(mirrored_addresses_read_the_same_memory),
    CASE(memory_outside_the_map_is_refused),
    CASE(memory_with_disconnected_address_lines_is_refused),
    CASE(a_reset_reaches_the_core),
    CASE(frames_run_at_the_cores_rate),
    CASE(a_faster_speed_runs_more_frames),
    CASE(paused_it_runs_no_frames_but_still_does_jobs),
    CASE(a_job_runs_on_the_emulator_thread_and_here_when_none_runs),
    CASE(typing_moves_on_a_step_before_each_frame),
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
