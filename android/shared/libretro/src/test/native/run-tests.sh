#!/usr/bin/env bash
# The native host's tests on the PC: builds the host and the fake core
# with the sanitizers, then runs each case in a process of its own.
# HOST_TEST_VERBOSE=1 shows the host's log.
set -euo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
main="$here/../../main/cpp"
out="$here/../../../build/native-tests"
mkdir -p "$out/scratch"

flags=(-std=c11 -g -O1 -Wall -Wextra -Werror -fno-omit-frame-pointer -fsanitize=address,undefined -I"$main/include")
cc "${flags[@]}" -fPIC -shared -o "$out/fake_core.so" "$here/fake_core.c"
cc "${flags[@]}" -I"$main/host" -I"$here" -o "$out/host_test" "$here/host_test.c" "$main/host/lr_host.c" -ldl -lpthread

passed=0 failed=0
while read -r name; do
    if "$out/host_test" "$out/fake_core.so" "$out/scratch" "$name"; then
        passed=$((passed + 1))
    else
        echo "FAILED: $name"
        failed=$((failed + 1))
    fi
done < <("$out/host_test" --list)
echo "$passed passed, $failed failed"
[ "$failed" -eq 0 ]
