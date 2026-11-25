#include "sound_stream.h"

#include <aaudio/AAudio.h>
#include <android/log.h>
#include <pthread.h>
#include <stdatomic.h>
#include <stdbool.h>
#include <stdlib.h>
#include <string.h>

#define TAG "pocketsound"

// What one phone stream's callbacks are handed: whose it is, and which of
// its phone streams (they're counted, so a reopen meant for one already
// replaced does nothing). It lives as long as that phone stream.
typedef struct {
    sound_stream *stream;
    uint64_t generation;
} phone_ticket;

struct sound_stream {
    char name[32];
    int32_t sample_rate;
    sound_stream_fill_fn fill;
    void *owner;

    // The rest is under `lock`, but for `reopens_under_way`, which AAudio's
    // error thread counts up without it (that thread mustn't wait on a lock
    // held round AAudioStream_close, which waits for it).
    pthread_mutex_t lock;
    pthread_cond_t reopen_ended;
    AAudioStream *phone;          // null while the phone gives no new stream
    phone_ticket *ticket;
    uint64_t generation;
    bool playing;
    bool closing;
    int32_t closed_glitches;      // of the phone streams closed so far
    atomic_int reopens_under_way;
};

static aaudio_data_callback_result_t play_frames(AAudioStream *phone, void *user, void *audio, int32_t frames) {
    (void)phone;
    const phone_ticket *ticket = user;
    ticket->stream->fill(ticket->stream->owner, audio, frames);
    return AAUDIO_CALLBACK_RESULT_CONTINUE;
}

static void phone_lost(AAudioStream *phone, void *user, aaudio_result_t error);

// Opens a phone stream, started if the stream plays. Under lock.
static bool open_phone(sound_stream *s) {
    AAudioStreamBuilder *builder;
    if (AAudio_createStreamBuilder(&builder) != AAUDIO_OK) return false;
    phone_ticket *ticket = malloc(sizeof *ticket);
    if (!ticket) {
        AAudioStreamBuilder_delete(builder);
        return false;
    }
    *ticket = (phone_ticket){s, ++s->generation};
    AAudioStreamBuilder_setFormat(builder, AAUDIO_FORMAT_PCM_I16);
    AAudioStreamBuilder_setChannelCount(builder, 2);
    AAudioStreamBuilder_setSampleRate(builder, s->sample_rate);
    AAudioStreamBuilder_setPerformanceMode(builder, AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
    AAudioStreamBuilder_setDataCallback(builder, play_frames, ticket);
    AAudioStreamBuilder_setErrorCallback(builder, phone_lost, ticket);
    AAudioStream *phone = NULL;
    aaudio_result_t result = AAudioStreamBuilder_openStream(builder, &phone);
    AAudioStreamBuilder_delete(builder);
    if (result == AAUDIO_OK && AAudioStream_getSampleRate(phone) != s->sample_rate) {
        result = AAUDIO_ERROR_INVALID_RATE;
    }
    if (result == AAUDIO_OK && s->playing) result = AAudioStream_requestStart(phone);
    if (result != AAUDIO_OK) {
        __android_log_print(ANDROID_LOG_WARN, TAG, "%s: no sound stream at %d Hz: %s",
                            s->name, s->sample_rate, AAudio_convertResultToText(result));
        if (phone) AAudioStream_close(phone);
        free(ticket);
        return false;
    }
    s->phone = phone;
    s->ticket = ticket;
    // Which path the phone gave it: a reopened one can get another.
    __android_log_print(ANDROID_LOG_INFO, TAG,
        "%s: sound stream %llu, %d Hz, %s, %s, burst %d frames, buffer %d of %d frames",
        s->name, (unsigned long long)ticket->generation, s->sample_rate,
        AAudioStream_getPerformanceMode(phone) == AAUDIO_PERFORMANCE_MODE_LOW_LATENCY ? "low latency" : "normal latency",
        AAudioStream_getSharingMode(phone) == AAUDIO_SHARING_MODE_EXCLUSIVE ? "exclusive" : "shared",
        AAudioStream_getFramesPerBurst(phone), AAudioStream_getBufferSizeInFrames(phone),
        AAudioStream_getBufferCapacityInFrames(phone));
    return true;
}

// Closes the phone stream, keeping its glitches. Under lock. AAudio's
// close waits for its callbacks to return, so the ticket can go after it.
static void close_phone(sound_stream *s) {
    if (!s->phone) return;
    s->closed_glitches += AAudioStream_getXRunCount(s->phone);
    AAudioStream_requestStop(s->phone);
    AAudioStream_close(s->phone);
    s->phone = NULL;
    free(s->ticket);
    s->ticket = NULL;
}

// A thread of its own: the phone stream [lost] went, so a new one takes
// over, unless it was replaced already or the stream is closing.
static void *reopen(void *lost) {
    phone_ticket ticket = *(phone_ticket *)lost;
    free(lost);
    sound_stream *s = ticket.stream;
    pthread_mutex_lock(&s->lock);
    if (!s->closing && s->phone && s->generation == ticket.generation) {
        close_phone(s);
        open_phone(s);
    }
    atomic_fetch_sub(&s->reopens_under_way, 1);
    pthread_cond_broadcast(&s->reopen_ended);
    pthread_mutex_unlock(&s->lock);
    return NULL;
}

// AAudio's error thread, which mustn't close the phone stream: a new
// thread does. Only a disconnect is the output changing; other errors are
// logged and left.
static void phone_lost(AAudioStream *phone, void *user, aaudio_result_t error) {
    (void)phone;
    const phone_ticket *ticket = user;
    sound_stream *s = ticket->stream;
    __android_log_print(ANDROID_LOG_WARN, TAG, "%s: sound stream %llu: %s", s->name,
                        (unsigned long long)ticket->generation, AAudio_convertResultToText(error));
    if (error != AAUDIO_ERROR_DISCONNECTED) return;
    phone_ticket *copy = malloc(sizeof *copy);
    if (!copy) return;
    *copy = *ticket;
    // Counted before the thread starts, so a close waits for it; a close
    // can't be counting yet, as AAudioStream_close waits for this callback.
    atomic_fetch_add(&s->reopens_under_way, 1);
    pthread_t thread;
    if (pthread_create(&thread, NULL, reopen, copy) == 0) {
        pthread_detach(thread);
    } else {
        atomic_fetch_sub(&s->reopens_under_way, 1);
        free(copy);
    }
}

static void free_stream(sound_stream *s) {
    pthread_cond_destroy(&s->reopen_ended);
    pthread_mutex_destroy(&s->lock);
    free(s);
}

sound_stream *sound_stream_open(const char *name, int32_t sample_rate,
                                sound_stream_fill_fn fill, void *owner) {
    sound_stream *s = calloc(1, sizeof *s);
    if (!s) return NULL;
    strncpy(s->name, name, sizeof s->name - 1);
    s->sample_rate = sample_rate;
    s->fill = fill;
    s->owner = owner;
    pthread_mutex_init(&s->lock, NULL);
    pthread_cond_init(&s->reopen_ended, NULL);
    pthread_mutex_lock(&s->lock);
    bool opened = open_phone(s);
    pthread_mutex_unlock(&s->lock);
    if (opened) return s;
    free_stream(s);
    return NULL;
}

// With no phone stream (the phone gave none after a disconnect), it asks
// for one again: open_phone starts it, as the stream plays now.
void sound_stream_play(sound_stream *s) {
    pthread_mutex_lock(&s->lock);
    s->playing = true;
    if (s->phone) {
        AAudioStream_requestStart(s->phone);
    } else {
        open_phone(s);
    }
    pthread_mutex_unlock(&s->lock);
}

void sound_stream_pause(sound_stream *s) {
    pthread_mutex_lock(&s->lock);
    s->playing = false;
    if (s->phone) AAudioStream_requestPause(s->phone);
    pthread_mutex_unlock(&s->lock);
}

int32_t sound_stream_glitches(sound_stream *s) {
    pthread_mutex_lock(&s->lock);
    int32_t glitches = s->closed_glitches + (s->phone ? AAudioStream_getXRunCount(s->phone) : 0);
    pthread_mutex_unlock(&s->lock);
    return glitches;
}

void sound_stream_close(sound_stream *s) {
    if (!s) return;
    pthread_mutex_lock(&s->lock);
    s->closing = true;
    close_phone(s);
    while (atomic_load(&s->reopens_under_way) > 0) pthread_cond_wait(&s->reopen_ended, &s->lock);
    pthread_mutex_unlock(&s->lock);
    free_stream(s);
}
