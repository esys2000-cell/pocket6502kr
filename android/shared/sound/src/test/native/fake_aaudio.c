// The PC tests' phone: AAudio's functions over streams kept in memory
// (fake_aaudio.h).
#define _POSIX_C_SOURCE 200809L

#include "fake_aaudio.h"

#include <aaudio/AAudio.h>
#include <pthread.h>
#include <stdlib.h>
#include <string.h>
#include <time.h>

#define MAX_STREAMS 32
#define MAX_REPORTS 8

struct AAudioStreamBuilderStruct {
    int32_t rate;
    AAudioStream_dataCallback data;
    void *data_user;
    AAudioStream_errorCallback error;
    void *error_user;
};

struct AAudioStreamStruct {
    int32_t rate;
    AAudioStream_dataCallback data;
    void *data_user;
    AAudioStream_errorCallback error;
    void *error_user;
    fake_state state;
    int32_t xruns;
    // Held while a data callback runs: close waits on it.
    pthread_mutex_t calling;
    pthread_t reports[MAX_REPORTS];
    int report_count;
};

typedef struct {
    AAudioStream *stream;
    aaudio_result_t error;
} report;

// `streams` and the settings are under `lock`; each stream's state is too.
static pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;
static pthread_cond_t opened_one = PTHREAD_COND_INITIALIZER;
static AAudioStream *streams[MAX_STREAMS];
static int opened;
static int32_t given_rate;
static bool refusing;
static int open_ms;

void fake_reset(void) {
    pthread_mutex_lock(&lock);
    for (int i = 0; i < opened; i++) {
        pthread_mutex_destroy(&streams[i]->calling);
        free(streams[i]);
        streams[i] = NULL;
    }
    opened = 0;
    given_rate = 0;
    refusing = false;
    open_ms = 0;
    pthread_mutex_unlock(&lock);
}

void fake_give_rate(int32_t rate) {
    pthread_mutex_lock(&lock);
    given_rate = rate;
    pthread_mutex_unlock(&lock);
}

void fake_refuse_opens(bool refuse) {
    pthread_mutex_lock(&lock);
    refusing = refuse;
    pthread_mutex_unlock(&lock);
}

void fake_slow_opens(int ms) {
    pthread_mutex_lock(&lock);
    open_ms = ms;
    pthread_mutex_unlock(&lock);
}

int fake_opened(void) {
    pthread_mutex_lock(&lock);
    int n = opened;
    pthread_mutex_unlock(&lock);
    return n;
}

AAudioStream *fake_newest(void) {
    pthread_mutex_lock(&lock);
    AAudioStream *newest = opened ? streams[opened - 1] : NULL;
    pthread_mutex_unlock(&lock);
    return newest;
}

fake_state fake_state_of(AAudioStream *stream) {
    pthread_mutex_lock(&lock);
    fake_state state = stream->state;
    pthread_mutex_unlock(&lock);
    return state;
}

bool fake_wait_opened(int count) {
    struct timespec deadline;
    clock_gettime(CLOCK_REALTIME, &deadline);
    deadline.tv_sec += 2;
    pthread_mutex_lock(&lock);
    while (opened < count) {
        if (pthread_cond_timedwait(&opened_one, &lock, &deadline) != 0) break;
    }
    bool reached = opened >= count;
    pthread_mutex_unlock(&lock);
    return reached;
}

void fake_pull(AAudioStream *stream, int16_t *out, int32_t frames) {
    pthread_mutex_lock(&stream->calling);
    stream->data(stream, stream->data_user, out, frames);
    pthread_mutex_unlock(&stream->calling);
}

static void *run_report(void *arg) {
    report r = *(report *)arg;
    free(arg);
    r.stream->error(r.stream, r.stream->error_user, r.error);
    return NULL;
}

void fake_report(AAudioStream *stream, int32_t error) {
    report *r = malloc(sizeof *r);
    *r = (report){stream, error};
    pthread_mutex_lock(&lock);
    pthread_create(&stream->reports[stream->report_count++], NULL, run_report, r);
    pthread_mutex_unlock(&lock);
}

void fake_set_xruns(AAudioStream *stream, int32_t xruns) {
    pthread_mutex_lock(&lock);
    stream->xruns = xruns;
    pthread_mutex_unlock(&lock);
}

// --- AAudio ---

const char *AAudio_convertResultToText(aaudio_result_t result) {
    switch (result) {
    case AAUDIO_OK: return "AAUDIO_OK";
    case AAUDIO_ERROR_DISCONNECTED: return "AAUDIO_ERROR_DISCONNECTED";
    case AAUDIO_ERROR_INVALID_RATE: return "AAUDIO_ERROR_INVALID_RATE";
    case AAUDIO_ERROR_UNAVAILABLE: return "AAUDIO_ERROR_UNAVAILABLE";
    default: return "AAUDIO_ERROR";
    }
}

aaudio_result_t AAudio_createStreamBuilder(AAudioStreamBuilder **builder) {
    *builder = calloc(1, sizeof **builder);
    return AAUDIO_OK;
}

void AAudioStreamBuilder_setFormat(AAudioStreamBuilder *b, aaudio_format_t f) { (void)b; (void)f; }
void AAudioStreamBuilder_setChannelCount(AAudioStreamBuilder *b, int32_t c) { (void)b; (void)c; }
void AAudioStreamBuilder_setSampleRate(AAudioStreamBuilder *b, int32_t rate) { b->rate = rate; }
void AAudioStreamBuilder_setPerformanceMode(AAudioStreamBuilder *b, aaudio_performance_mode_t m) { (void)b; (void)m; }

void AAudioStreamBuilder_setDataCallback(AAudioStreamBuilder *b, AAudioStream_dataCallback callback, void *user) {
    b->data = callback;
    b->data_user = user;
}

void AAudioStreamBuilder_setErrorCallback(AAudioStreamBuilder *b, AAudioStream_errorCallback callback, void *user) {
    b->error = callback;
    b->error_user = user;
}

aaudio_result_t AAudioStreamBuilder_openStream(AAudioStreamBuilder *b, AAudioStream **out) {
    pthread_mutex_lock(&lock);
    int ms = open_ms;
    pthread_mutex_unlock(&lock);
    if (ms) nanosleep(&(struct timespec){0, (long)ms * 1000000L}, NULL);
    pthread_mutex_lock(&lock);
    if (refusing || opened == MAX_STREAMS) {
        pthread_mutex_unlock(&lock);
        *out = NULL;
        return AAUDIO_ERROR_UNAVAILABLE;
    }
    AAudioStream *s = calloc(1, sizeof *s);
    s->rate = given_rate ? given_rate : b->rate;
    s->data = b->data;
    s->data_user = b->data_user;
    s->error = b->error;
    s->error_user = b->error_user;
    s->state = FAKE_OPEN;
    pthread_mutex_init(&s->calling, NULL);
    streams[opened++] = s;
    pthread_cond_broadcast(&opened_one);
    pthread_mutex_unlock(&lock);
    *out = s;
    return AAUDIO_OK;
}

aaudio_result_t AAudioStreamBuilder_delete(AAudioStreamBuilder *b) {
    free(b);
    return AAUDIO_OK;
}

static aaudio_result_t set_state(AAudioStream *s, fake_state state) {
    pthread_mutex_lock(&lock);
    if (s->state != FAKE_CLOSED) s->state = state;
    pthread_mutex_unlock(&lock);
    return AAUDIO_OK;
}

aaudio_result_t AAudioStream_requestStart(AAudioStream *s) { return set_state(s, FAKE_STARTED); }
aaudio_result_t AAudioStream_requestPause(AAudioStream *s) { return set_state(s, FAKE_PAUSED); }
aaudio_result_t AAudioStream_requestStop(AAudioStream *s) { return set_state(s, FAKE_STOPPED); }

// As AAudio's: waits for the stream's callbacks to return. Its memory stays
// until fake_reset, so the tests can still ask its state.
aaudio_result_t AAudioStream_close(AAudioStream *s) {
    pthread_mutex_lock(&lock);
    int reports = s->report_count;
    pthread_mutex_unlock(&lock);
    for (int i = 0; i < reports; i++) pthread_join(s->reports[i], NULL);
    pthread_mutex_lock(&s->calling);
    set_state(s, FAKE_CLOSED);
    pthread_mutex_unlock(&s->calling);
    return AAUDIO_OK;
}

int32_t AAudioStream_getSampleRate(AAudioStream *s) { return s->rate; }
aaudio_performance_mode_t AAudioStream_getPerformanceMode(AAudioStream *s) { (void)s; return AAUDIO_PERFORMANCE_MODE_LOW_LATENCY; }
aaudio_sharing_mode_t AAudioStream_getSharingMode(AAudioStream *s) { (void)s; return AAUDIO_SHARING_MODE_SHARED; }
int32_t AAudioStream_getFramesPerBurst(AAudioStream *s) { (void)s; return 192; }
int32_t AAudioStream_getBufferSizeInFrames(AAudioStream *s) { (void)s; return 384; }
int32_t AAudioStream_getBufferCapacityInFrames(AAudioStream *s) { (void)s; return 3072; }

int32_t AAudioStream_getXRunCount(AAudioStream *s) {
    pthread_mutex_lock(&lock);
    int32_t xruns = s->xruns;
    pthread_mutex_unlock(&lock);
    return xruns;
}
