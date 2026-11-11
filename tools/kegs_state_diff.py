#!/usr/bin/env python3
"""Diff two kegs_relaunch state dumps by global variable.

Usage: kegs_state_diff.py <kegs_relaunch binary> <a.bin> <b.bin>

Run both dumps under `setarch -R` (no address randomisation), so pointers
held in globals match when nothing else differs.
"""
import struct
import subprocess
import sys


def load(path):
    with open(path, "rb") as f:
        base, n = struct.unpack("<QQ", f.read(16))
        data = f.read(n)
        (ram_n,) = struct.unpack("<Q", f.read(8))
        ram = f.read(ram_n)
        (slow_n,) = struct.unpack("<Q", f.read(8))
        slow = f.read(slow_n)
    return base, data, ram, slow


def symbols(binary):
    out = subprocess.run(["nm", "-S", "--defined-only", binary],
                         capture_output=True, text=True, check=True).stdout
    syms = []
    for line in out.splitlines():
        parts = line.split()
        if len(parts) == 4 and parts[2] in "dDbBC":
            syms.append((int(parts[0], 16), int(parts[1], 16), parts[3]))
    return sorted(syms)


def show(b):
    if len(b) in (4, 8):
        return hex(int.from_bytes(b, "little"))
    return b[:16].hex() + ("..." if len(b) > 16 else "")


def main():
    binary, pa, pb = sys.argv[1:4]
    base_a, da, ram_a, slow_a = load(pa)
    base_b, db, ram_b, slow_b = load(pb)
    if base_a != base_b:
        print(f"WARNING: data base differs ({base_a:#x} vs {base_b:#x}); run under setarch -R")
    syms = symbols(binary)
    # nm addresses are link-time; the dump base is __data_start at run time.
    data_start = next(a for a, s, n in syms if n == "__data_start") if any(
        n == "__data_start" for _, _, n in syms) else None
    if data_start is None:
        out = subprocess.run(["nm", binary], capture_output=True, text=True).stdout
        data_start = next(int(l.split()[0], 16) for l in out.splitlines() if l.endswith(" __data_start"))

    rows = []
    for addr, size, name in syms:
        off = addr - data_start
        if off < 0 or off + size > len(da) or size == 0:
            continue
        a, b = da[off:off + size], db[off:off + size]
        if a != b:
            ndiff = sum(1 for x, y in zip(a, b) if x != y)
            rows.append((name, size, ndiff, show(a), show(b)))
    print(f"{len(rows)} globals differ:")
    for name, size, ndiff, a, b in rows:
        print(f"  {name:40s} size {size:8d}  {ndiff:6d} bytes differ   {a}  ->  {b}")

    def ram_diff(label, x, y, bank_size):
        if len(x) != len(y):
            print(f"{label}: sizes differ {len(x)} vs {len(y)}")
            return
        banks = {}
        for i in range(0, len(x), 256):
            if x[i:i + 256] != y[i:i + 256]:
                banks.setdefault(i // bank_size, []).append(i)
        total = sum(1 for i in range(len(x)) if x[i] != y[i]) if banks else 0
        print(f"{label}: {total} bytes differ" + "".join(
            f"\n  bank {k:02x}: {len(v)} pages, first {v[0]:06x}" for k, v in sorted(banks.items())))

    ram_diff("RAM (banks 00-..)", ram_a, ram_b, 0x10000)
    ram_diff("slow RAM (E0/E1)", slow_a, slow_b, 0x10000)


if __name__ == "__main__":
    main()
