"""Downloads an even spread of WHDownload's games into the cache
(sites.WHDLOAD_SAMPLE), for the Amiga's tests to read as the app does
(AmigaWhdloadSampleTest: every archive's icons, programs and the arguments
WHDLoad gets). Run after build_catalog.py; skips what's already there:

    python3 tools/amiga/sample_whdload.py --count 100
"""
import argparse
import json
import urllib.parse

import sites

HERE = sites.Path(__file__).resolve().parent


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--count", type=int, default=100)
    count = parser.parse_args().count
    index = json.loads((HERE / "build" / "amiga_online_index.json").read_text())
    paths = [path for game in index["games"] for path in game["whdload"]]
    step = max(1, len(paths) // count)
    chosen = paths[::step][:count]
    sites.WHDLOAD_SAMPLE.mkdir(parents=True, exist_ok=True)
    for n, path in enumerate(chosen, start=1):
        target = sites.WHDLOAD_SAMPLE / path.rsplit("/", 1)[-1]
        if not target.exists():
            url = sites.WHDOWNLOAD + "/".join(urllib.parse.quote(part) for part in path.split("/"))
            sites.write_atomically(target, sites.pace.fetch(url))
        if n % 10 == 0:
            print(f"{n} of {len(chosen)}", flush=True)
    print(f"{len(chosen)} games in {sites.WHDLOAD_SAMPLE}")


if __name__ == "__main__":
    main()
