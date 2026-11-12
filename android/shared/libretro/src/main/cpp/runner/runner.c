#define _POSIX_C_SOURCE 200809L

#include "runner.h"

#include <pthread.h>
#include <stdint.h>
#include <time.h>

#include "lr_host.h"
#include "strokes.h"
#include "typing.h"

// Further behind than this, the pace starts again from now rather than
// running frames flat out to catch up.
#define MAX_BEHIND_NS 100000000LL

static pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;
// Signalled for a job, a pause or speed change, a stop, and a job done.
static pthread_cond_t changed;
static pthread_once_t made = PTHREAD_ONCE_INIT;
// One caller's job at a time.
static pthread_mutex_t calling = PTHREAD_MUTEX_INITIALIZER;

static pthread_t thread;
static bool running, stopping, paused;
static int speed = 100;
static uint32_t loading_lights;
static runner_fast_loading fast_loading = RUNNER_NO_LOAD_FAST;
// Frames run since a loading light was last on, counted up to the first
// load's end.
static int64_t quiet_frames;
static bool first_load_over;
static bool loading;
static runner_job job;
static void *job_context;
static uint64_t jobs_done;

static void make_cond(void) {
    pthread_condattr_t attr;
    pthread_condattr_init(&attr);
    pthread_condattr_setclock(&attr, CLOCK_MONOTONIC);
    pthread_cond_init(&changed, &attr);
    pthread_condattr_destroy(&attr);
}

static int64_t now_ns(void) {
    struct timespec t;
    clock_gettime(CLOCK_MONOTONIC, &t);
    return (int64_t)t.tv_sec * 1000000000LL + t.tv_nsec;
}

static struct timespec at(int64_t ns) {
    return (struct timespec){.tv_sec = ns / 1000000000LL, .tv_nsec = ns % 1000000000LL};
}

static int64_t frame_ns(void) {
    double fps = lr_fps() * speed / 100.0;
    return fps > 0 ? (int64_t)(1e9 / fps) : 20000000LL;
}

static bool lit(void) { return (lr_lights() & loading_lights) != 0; }

// Whether the next frame runs straight after this one.
static bool flat_out(void) {
    switch (fast_loading) {
    case RUNNER_EVERY_LOAD_FAST: return lit();
    case RUNNER_FIRST_LOAD_FAST: return !first_load_over && lit();
    default: return false;
    }
}

// Once for each frame run, whatever the setting, so the first load ends
// when it does however often the setting changes.
static void count_frame(void) {
    if (lit()) {
        quiet_frames = 0;
    } else if (!first_load_over && ++quiet_frames >= (int64_t)(RUNNER_FIRST_LOAD_QUIET_S * lr_fps())) {
        first_load_over = true;
    }
}

// Under the lock throughout, but for the frame itself.
static void *emulate(void *unused) {
    (void)unused;
    pthread_mutex_lock(&lock);
    int64_t next = now_ns();
    for (;;) {
        // A job asked for before a stop is still done: its caller waits for it.
        if (job) {
            job(job_context);
            job = NULL;
            jobs_done++;
            pthread_cond_broadcast(&changed);
            continue;
        }
        if (stopping) break;
        if (paused) {
            pthread_cond_wait(&changed, &lock);
            next = now_ns();
            continue;
        }
        int64_t now = now_ns();
        loading = flat_out();
        if (loading) next = now;
        if (now < next) {
            struct timespec until = at(next);
            pthread_cond_timedwait(&changed, &lock, &until);
            continue;
        }
        if (now - next > MAX_BEHIND_NS) next = now;
        next += frame_ns();
        count_frame();
        pthread_mutex_unlock(&lock);
        strokes_step();
        typing_step();
        lr_run_frame();
        pthread_mutex_lock(&lock);
    }
    pthread_mutex_unlock(&lock);
    return NULL;
}

void runner_start(void) {
    pthread_once(&made, make_cond);
    pthread_mutex_lock(&lock);
    if (!running) {
        stopping = false;
        running = pthread_create(&thread, NULL, emulate, NULL) == 0;
    }
    pthread_mutex_unlock(&lock);
}

void runner_stop(void) {
    pthread_once(&made, make_cond);
    pthread_mutex_lock(&lock);
    if (!running) {
        pthread_mutex_unlock(&lock);
        return;
    }
    stopping = true;
    pthread_cond_broadcast(&changed);
    pthread_mutex_unlock(&lock);
    pthread_join(thread, NULL);
    pthread_mutex_lock(&lock);
    running = false;
    pthread_cond_broadcast(&changed);
    pthread_mutex_unlock(&lock);
}

void runner_set_paused(bool on) {
    pthread_once(&made, make_cond);
    pthread_mutex_lock(&lock);
    paused = on;
    pthread_cond_broadcast(&changed);
    pthread_mutex_unlock(&lock);
}

void runner_set_speed(int percent) {
    pthread_once(&made, make_cond);
    pthread_mutex_lock(&lock);
    speed = percent > 0 ? percent : 100;
    pthread_cond_broadcast(&changed);
    pthread_mutex_unlock(&lock);
}

void runner_set_loading_lights(uint32_t lights) {
    pthread_once(&made, make_cond);
    pthread_mutex_lock(&lock);
    loading_lights = lights;
    quiet_frames = 0;
    first_load_over = false;
    pthread_cond_broadcast(&changed);
    pthread_mutex_unlock(&lock);
}

void runner_set_fast_loading(runner_fast_loading loads) {
    pthread_once(&made, make_cond);
    pthread_mutex_lock(&lock);
    fast_loading = loads;
    pthread_cond_broadcast(&changed);
    pthread_mutex_unlock(&lock);
}

bool runner_loading(void) { return loading; }

void runner_call(runner_job work, void *context) {
    pthread_once(&made, make_cond);
    pthread_mutex_lock(&calling);
    pthread_mutex_lock(&lock);
    // A thread on its way out may be mid-frame: the job waits until it's gone.
    while (running && stopping) pthread_cond_wait(&changed, &lock);
    if (!running) {
        pthread_mutex_unlock(&lock);
        work(context);
        pthread_mutex_unlock(&calling);
        return;
    }
    job = work;
    job_context = context;
    uint64_t done = jobs_done;
    pthread_cond_broadcast(&changed);
    while (jobs_done == done) pthread_cond_wait(&changed, &lock);
    pthread_mutex_unlock(&lock);
    pthread_mutex_unlock(&calling);
}
