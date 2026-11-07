"""MECC's disks, one card per product.

MECC numbered its products (A170 is Number Munchers). The two MECC
folders name the same products many ways, "MECC-A170 Number
Munchers v1.3.dsk", "mecc_a-170_number_munchers.dsk", "Number
Munchers (1986).dsk", so the usual name matching splits one product
over several cards. Here a product's disks go together by their code,
or by their cleaned name when they have none. Within a product, the
disks named one way make a set; each other naming is another release.
"""
import re
from collections import Counter, defaultdict

NFU = re.compile(r"(?i)\s*--\s*not for use by mecc\.co\s*")
CODE = re.compile(
    r"(?i)(?:^(?:the\s+)?mecc[\s_.-]*|\()"
    r"([athgz])[\s_-]?(\d{3,4})([a-z]{0,3}?)(?:v\d+)?(?=[^0-9a-z]|$)")
LEAD = re.compile(
    r"(?i)^(?:the\s+)?mecc(?:[\s_.-]+|(?=[athgz][\s_-]?\d))"
    r"(?:[athgz][\s_-]?\d{3,4}[a-z]{0,3}?(?:v\d+)?(?![0-9a-z])|z-(?=[a-z]))?[\s_.-]*")
VERSION = re.compile(
    r"(?i)(?<![0-9a-z])(?:version\s*|vers\.\s*)?v?(\d+\.\d+(?:\.\d+)?[a-z]?)(?![0-9a-z])")
CANONICAL = re.compile(r"(?i)^mecc-[athgz]\d{3,4}[a-z]{0,3}[ -]")
BARE_V = re.compile(r"(?i)(?<![0-9a-z])v(\d+)(?![0-9a-z])")
NOISE = re.compile(
    r"(?i)crack|alt\b|8-bit|^data|^program|n-d-n|^mecc$|no boot|clean"
    r"|^disk|^side|^\d|k\)?$")
DISK = re.compile(
    r"(?i)(?<![0-9a-z])(?:disk|side)[\s_-]*(?:\d{1,2}|[a-h])(?![0-9a-z])"
    r"(?:\s*of\s*\d+)?")


def _paren_tags(stem):
    """The (...) and [...] notes in a name."""
    return re.findall(r"[(\[]([^()\[\]]*)[)\]]", stem)


def code_of(f):
    """('A170', 'b') for "MECC-A170B ...", or None."""
    m = CODE.search(f)
    if not m:
        return None
    part = m.group(3).lower().lstrip("z")[:1]
    return (m.group(1).upper() + m.group(2), part)


def clean_name(f):
    """The product's name, without MECC, code, version, disk or notes."""
    s = re.sub(r"\.[A-Za-z0-9]{1,4}$", "", f.strip())
    s = NFU.sub(" ", s)
    s = LEAD.sub("", s)
    if " " not in s and "_" not in s:
        s = re.sub(r"(?<=[A-Za-z])\.(?=[A-Za-z])", " ", s)   # Chemistry.Equations
    keep = []
    for t in _paren_tags(s):
        if t.strip() and not re.search(r"\d", t) and not NOISE.search(t.strip()):
            keep.append(t.strip())
    s = re.sub(r"\s*[(\[][^()\[\]]*[)\]]", " ", s)
    s = re.sub(r"(?i)[\s_]+cracked(?:_cleanidinfo)?\b", " ", s)
    s = VERSION.sub(" ", s)
    s = BARE_V.sub(" ", s)
    s = re.sub(r"(?i)(?<![0-9a-z])(?:64|128)k(?![0-9a-z])", " ", s)
    s = DISK.sub(" ", s)
    plain = s.islower() or s.isupper()
    s = s.replace("_", " ")
    if plain:
        s = s.replace("-", " ")
    s = re.sub(r"\s+", " ", s).strip(" -_.,:")
    # "MECC-A163 MECC Dataquest - The Fifty States": once is enough, but
    # "MECC Graph" is the product's name
    s = re.sub(r"(?i)^mecc\s+(?=\S+\s+\S)", "", s)
    if plain:
        s = " ".join(w[:1].upper() + w[1:].lower() for w in s.split())
    if keep:
        s += " (" + ") (".join(keep) + ")"
    return s


def squash(s):
    s = s.lower().replace("&", "and")
    s = re.sub(r"\bvolume\b", "vol", s)
    s = re.sub(r"^the\s+", "", s)
    return re.sub(r"[^0-9a-z]", "", s)


def _rank(f):
    """How well a file's name gives the product's title.

    "MECC-A170 Number Munchers" names are the most careful; a main
    disk (A, or no letter) names the product better than its B disk.
    """
    stem = re.sub(r"\.[A-Za-z0-9]{1,4}$", "", f)
    body = LEAD.sub("", NFU.sub(" ", stem))
    plain = body.islower() or body.isupper()
    c = code_of(f)
    return (bool(CANONICAL.match(f)) and not plain,
            not plain,
            not c or c[1] in ("", "a"))


def _names(files):
    """Each file's clean name. A lowercase name's last digit is its disk
    when a sibling differs only there ('oregon-trail-1', '-2'), but not
    after 'volume' ('elementary-volume-2', '-4')."""
    out = {f: clean_name(f) for f in files}
    tail = re.compile(r"^(.*\S)\s+(\d)$")
    heads = defaultdict(set)
    for f, n in out.items():
        m = tail.match(n)
        if m and not re.search(r"(?i)\b(?:vol|volume|part|grade|level)\.?$", m.group(1)):
            heads[(code_of(f) or ("",))[0], m.group(1)].add(m.group(2))
    for f, n in out.items():
        m = tail.match(n)
        if m and len(heads.get(((code_of(f) or ("",))[0], m.group(1)), ())) > 1:
            out[f] = m.group(1)
    return out


def plan(files):
    """Group every MECC file by product.

    Returns (key_of, title_of): file -> product key, key -> title.
    """
    name = _names(files)
    key_of = {}
    coded = {}
    for f in files:
        c = code_of(f)
        if c:
            key_of[f] = c[0]
            coded.setdefault(c[0], []).append(f)
    by_name = {}
    for k, fs in sorted(coded.items()):
        for f in fs:
            n = squash(name[f])
            if n:
                by_name.setdefault(n, k)
    # "Special Needs Vol 1" is A727 "Special Needs Volume 1 - Spelling".
    for k, fs in sorted(coded.items()):
        for f in fs:
            head = name[f].split(" - ")[0]
            if head != name[f] and squash(head):
                by_name.setdefault(squash(head), k)
    for f in files:
        if f in key_of:
            continue
        n = squash(name[f]) or squash(f)
        key_of[f] = by_name.get(n) or by_name.get("mecc" + n) or "~" + n
    names = defaultdict(dict)
    for f, k in key_of.items():
        n = name[f]
        if n:
            r, c = names[k].get(n, ((), 0))
            names[k][n] = (max(r, _rank(f)), c + 1)
    title_of = {}
    for k in set(key_of.values()):
        c = names.get(k)
        if not c:
            title_of[k] = k.lstrip("~")
            continue
        # The best named, then the most used, then the shortest.
        title_of[k] = max(sorted(c), key=lambda n: (c[n][0], c[n][1], -len(n)))
    return key_of, title_of


def _style(f, version=True):
    """How a file is named: its set-mates are named the same way."""
    stem = re.sub(r"\.[A-Za-z0-9]{1,4}$", "", f)
    ext = f[len(stem):].lower()
    lead = re.match(r"(?i)((?:the\s+)?mecc)([^a-z0-9]*)", stem)
    v = VERSION.search(NFU.sub(" ", stem)) if version else None
    return (bool(NFU.search(f)),
            ".dsk" if ext in (".do", ".dsk") else ext,
            lead.group(2) if lead else None,
            stem[:4].isupper(), stem[:4].islower(),
            bool(re.search(r"\(v?\d[^)]*\)", stem)) if version else None,
            v.group(1).lower() if v else None,
            "crack" in stem.lower())


def _part(f):
    return (code_of(f) or ("", ""))[1]


def _pair_lettered(fs):
    """The lettered disks of fs that make a set (A231A + A231B), and the rest."""
    lettered = [f for f in fs if _part(f)]
    if len(lettered) >= 2 and len({_part(f) for f in lettered}) == len(lettered):
        return sorted(lettered, key=_part), [f for f in fs if not _part(f)]
    return None, fs


def sets_for(files, sets_of):
    """One product's files as sets of disks."""
    buckets = defaultdict(list)
    for f in files:
        buckets[_style(f)].append(f)
    out, rest, loose = [], [], []
    for _, fs in sorted(buckets.items(), key=lambda kv: min(kv[1]).lower()):
        s, left = _pair_lettered(fs)
        if s:
            out.append(s)
        elif len(fs) == 2 and len([f for f in fs if not _part(f)]) == 1 and \
                max(map(_part, fs)) != "a":
            # A231 v1.0 + A231B v1.0: the plain one is the A disk
            out.append(sorted(fs, key=_part))
            left = []
        loose.extend(f for f in left if _part(f))
        rest.append([f for f in left if not _part(f)])
    # lettered disks left over pair up whatever their versions:
    # a252a_..._program_v1.0 + a252b_..._system
    again = defaultdict(list)
    for f in loose:
        again[_style(f, version=False)].append(f)
    for _, fs in sorted(again.items(), key=lambda kv: min(kv[1]).lower()):
        s, left = _pair_lettered(fs)
        if s:
            out.append(s)
        rest.append(left)
    left = defaultdict(list)
    for fs in rest:
        for f in fs:
            left[_style(f, version=False)].append(f)
    # Littletown Zoo (v1.0) side A + side B: only one side says its version
    for _, fs in sorted(left.items(), key=lambda kv: min(kv[1]).lower()):
        out.extend(sets_of(sorted(fs)))
    return out


def is_lettered(s):
    """A set made from lettered disks: A231A + A231B (not A339B side 1, side 2)."""
    parts = [_part(f) for f in s]
    return len(s) > 1 and any(parts) and len(set(parts)) == len(parts)


def _past_title(name, title):
    """'Instant Survey Sampler' past 'Instant Survey' is 'Sampler'."""
    words = name.split()
    want = squash(title)
    for i in range(len(words) + 1):
        if squash(" ".join(words[:i])) == want:
            return " ".join(words[i:]).strip(" -:,")
    return name


def set_labels(s, title):
    """Labels for a lettered set: each disk's own name past the product's
    ('Spelling List Editor'), else 'Disk A', 'Disk B'."""
    rest = [_past_title(clean_name(f), title) for f in s]
    if any(rest) and len(set(rest)) == len(rest):
        return [r or title for r in rest]
    return ["Disk " + (_part(f).upper() or "A") for f in s]


def tags_of(f):
    """What tells one release of a product from another."""
    stem = re.sub(r"\.[A-Za-z0-9]{1,4}$", "", f)
    tags = []
    v = VERSION.search(NFU.sub(" ", stem)) or BARE_V.search(LEAD.sub("", stem))
    if v:
        tags.append("v" + v.group(1))
    for t in _paren_tags(stem):
        t = t.strip()
        if not t:
            continue
        if re.search(r"\d", t):
            for bit in re.split(r"[-,\s]+", t):
                if re.fullmatch(r"(?i)v?\d+\.\d+[a-z]?", bit):
                    if not v:
                        tags.append("v" + bit.lstrip("vV"))
                elif re.fullmatch(r"(?i)\d+k|19\d\d", bit):
                    tags.append(bit.upper() if bit.lower().endswith("k") else bit)
        elif NOISE.search(t) and not re.match(r"(?i)disk|side|mecc$", t):
            tags.append(t)
    if re.search(r"(?i)[\s_]cracked", stem):
        tags.append("cracked")
    if NFU.search(f):
        tags.append("not for use by MECC.CO")
    return tags
