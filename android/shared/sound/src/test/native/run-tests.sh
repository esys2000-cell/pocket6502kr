#!/usr/bin/env bash
# The sound stream's tests on the PC (sound_stream.h): sound_stream.c on a
# fake phone (fake_aaudio.c, with the fake aaudio/ and android/ headers
# here), built with the address and undefined-behaviour sanitizers and again
# with the thread sanitizer (the two can't share a build), each case in a
# process of its own. SOUND_TEST_VERBOSE=1 shows the stream's log.
set -euo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
main="$here/../../main/cpp"
out="$here/../../../build/native-tests"
mkdir -p "$out"

common=(-std=c11 -g -O1 -Wall -Wextra -Werror -fno-omit-frame-pointer -I"$main/include" -I"$here")
sources=("$here/sound_stream_test.c" "$main/sound_stream.c" "$here/fake_aaudio.c")
cc "${common[@]}" -fsanitize=address,undefined -fno-sanitize-recover=all -o "$out/sound_stream_test" "${sources[@]}" -lpthread
cc "${common[@]}" -fsanitize=thread -o "$out/sound_stream_test_threads" "${sources[@]}" -lpthread

passed=0 failed=0
run_suite() {
    local program="$1"
    while read -r name; do
        if "$program" "$name"; then
            passed=$((passed + 1))
        else
            echo "FAILED: $(basename "$program") $name"
            failed=$((failed + 1))
        fi
    done < <("$program" --list)
}
run_suite "$out/sound_stream_test"
run_suite "$out/sound_stream_test_threads"
echo "$passed passed, $failed failed"
[ "$failed" -eq 0 ]
