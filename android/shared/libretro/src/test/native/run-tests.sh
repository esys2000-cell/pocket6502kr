#!/usr/bin/env bash
# The native code's tests on the PC: builds the host, the shared frame,
# typing, the keys' strokes, the settled screen, the emulator thread, the sound ring and the fake core with the
# address and undefined-behaviour sanitizers, and the host's and sound
# ring's suites again with the thread sanitizer (the two can't share a build), then runs each case in a
# process of its own. HOST_TEST_VERBOSE=1 shows the host's log.
set -euo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
main="$here/../../main/cpp"
out="$here/../../../build/native-tests"
mkdir -p "$out/scratch"

common=(-std=c11 -g -O1 -Wall -Wextra -Werror -fno-omit-frame-pointer
        -I"$main/include" -I"$main/extensions" -I"$main/host" -I"$main/frames" -I"$main/typing" -I"$main/strokes" -I"$main/runner" -I"$main/sound" -I"$here")
flags=("${common[@]}" -fsanitize=address,undefined -fno-sanitize-recover=all)
threads=("${common[@]}" -fsanitize=thread)
host_sources=("$here/host_test.c" "$main/host/lr_host.c" "$main/host/screen_settle.c" "$main/frames/frame_buffer.c" "$main/runner/runner.c" "$main/typing/typing.c" "$main/strokes/strokes.c")
cc "${flags[@]}" -fPIC -shared -o "$out/fake_core.so" "$here/fake_core.c"
cc "${flags[@]}" -o "$out/host_test" "${host_sources[@]}" -ldl -lpthread
cc "${threads[@]}" -fPIC -shared -o "$out/fake_core_threads.so" "$here/fake_core.c"
cc "${threads[@]}" -o "$out/host_test_threads" "${host_sources[@]}" -ldl -lpthread
cc "${flags[@]}" -o "$out/sound_ring_test" "$here/sound_ring_test.c" "$main/sound/sound_ring.c" -lpthread
cc "${threads[@]}" -o "$out/sound_ring_test_threads" "$here/sound_ring_test.c" "$main/sound/sound_ring.c" -lpthread
cc "${flags[@]}" -o "$out/frame_buffer_test" "$here/frame_buffer_test.c" "$main/frames/frame_buffer.c" -lpthread
cc "${flags[@]}" -o "$out/typing_test" "$here/typing_test.c" "$main/typing/typing.c" -lpthread
cc "${flags[@]}" -o "$out/strokes_test" "$here/strokes_test.c" "$main/strokes/strokes.c" -lpthread
cc "${flags[@]}" -o "$out/screen_settle_test" "$here/screen_settle_test.c" "$main/host/screen_settle.c"

passed=0 failed=0
# A suite: its program, then what each case needs before its name.
run_suite() {
    local program="$1"
    shift
    while read -r name; do
        if "$program" "$@" "$name"; then
            passed=$((passed + 1))
        else
            echo "FAILED: $(basename "$program") $name"
            failed=$((failed + 1))
        fi
    done < <("$program" --list)
}
run_suite "$out/host_test" "$out/fake_core.so" "$out/scratch"
run_suite "$out/host_test_threads" "$out/fake_core_threads.so" "$out/scratch"
run_suite "$out/frame_buffer_test"
run_suite "$out/typing_test"
run_suite "$out/strokes_test"
run_suite "$out/screen_settle_test"
run_suite "$out/sound_ring_test"
run_suite "$out/sound_ring_test_threads"
echo "$passed passed, $failed failed"
[ "$failed" -eq 0 ]
