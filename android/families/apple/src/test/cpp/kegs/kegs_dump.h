// Dumps of the whole KEGS state for the PC tests: every global of the test
// executable (.data and .bss, from the linker's __data_start to _end)
// and both RAM areas, so two runs can be diffed by symbol with
// tools/kegs-spike/kegs_state_diff.py <test binary> <a> <b>. Run both
// under `setarch -R` (no address randomisation) so that pointers held in
// globals match when nothing else differs.
#ifndef KEGS_DUMP_H
#define KEGS_DUMP_H

void kegs_dump_state(const char *path);

#endif
