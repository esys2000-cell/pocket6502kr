"""A zip's file names read over HTTP without downloading it: two range
requests at most, for the end of the file and its central directory (the
zip's own table of contents). Shared by the archive tools (asimov/zips.py,
atarimania/crawl.py).
"""
import struct
import urllib.request

EOCD = b"PK\x05\x06"            # end of central directory record
ENTRY = b"PK\x01\x02"           # one central directory entry
TAIL = 22 + 0xFFFF              # the EOCD record plus the longest zip comment
UTF8 = 0x800                    # general purpose flag: names are UTF-8, not CP437


def fetch(url, first=None, last=None, headers=None):
    """Bytes first..last of url (both inclusive); the last `-last` bytes if first is None."""
    span = f"-{last}" if first is None else f"{first}-{last}"
    request = urllib.request.Request(url, headers={**(headers or {}), "Range": f"bytes={span}"})
    with urllib.request.urlopen(request, timeout=60) as response:
        return response.read()


def central_directory(url, headers=None):
    """The zip's central directory: from the tail if it's there, else a second request."""
    tail = fetch(url, last=TAIL, headers=headers)
    at = tail.rfind(EOCD)
    if at < 0:
        raise ValueError("no end of central directory record (not a zip, or zip64)")
    size, offset = struct.unpack_from("<II", tail, at + 12)
    if offset == 0xFFFFFFFF:
        raise ValueError("zip64 is not read")
    # The directory sits right before the EOCD record; if the tail has it, use it.
    start = at - size
    if start >= 0:
        return tail[start:at]
    return fetch(url, offset, offset + size - 1, headers=headers)


def entries(directory):
    """The files in a central directory, in order, folders left out: (name, uncompressed size)."""
    out, at = [], 0
    while directory.startswith(ENTRY, at):
        flags, = struct.unpack_from("<H", directory, at + 8)
        size, = struct.unpack_from("<I", directory, at + 24)
        name_len, extra_len, comment_len = struct.unpack_from("<HHH", directory, at + 28)
        raw = directory[at + 46: at + 46 + name_len]
        name = raw.decode("utf-8" if flags & UTF8 else "cp437")
        if not name.endswith("/"):
            out.append((name, size))
        at += 46 + name_len + extra_len + comment_len
    return out


def names(directory):
    """The file names in a central directory, in order, folders left out."""
    return [name for name, _ in entries(directory)]
