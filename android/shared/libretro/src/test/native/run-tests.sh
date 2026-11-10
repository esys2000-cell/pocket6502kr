#!/usr/bin/env bash
# The native code's tests on the PC: builds the host, the shared frame,
# typing and the fake core with the sanitizers, then runs each case in a
# process of its own. HOST_TEST_VERBOSE=1 shows the host's log.
set -euo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
main="$here/../../main/cpp"
out="$here/../../../build/native-tests"
mkdir -p "$out/scratch"

flags=(-std=c11 -g -O1 -Wall -Wextra -Werror -fno-omit-frame-pointer -fsanitize=address,undefined -fno-sanitize-recover=all
       -I"$main/include" -I"$main/host" -I"$main/frames" -I"$main/typing" -I"$here")
cc "${flags[@]}" -fPIC -shared -o "$out/fake_core.so" "$here/fake_core.c"
cc "${flags[@]}" -o "$out/host_test" "$here/host_test.c" "$main/host/lr_host.c" "$main/frames/frame_buffer.c" -ldl -lpthread
cc "${flags[@]}" -o "$out/frame_buffer_test" "$here/frame_buffer_test.c" "$main/frames/frame_buffer.c" -lpthread
cc "${flags[@]}" -o "$out/typing_test" "$here/typing_test.c" "$main/typing/typing.c" -lpthread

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
run_suite "$out/frame_buffer_test"
run_suite "$out/typing_test"
echo "$passed passed, $failed failed"
[ "$failed" -eq 0 ]
