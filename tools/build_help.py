#!/usr/bin/env python3
"""Builds the help site from docs/help into OUT/help.

Each page is docs/help/<slug>.md, in the order and groups site.json gives,
put into template.html. index.md (optional) opens the contents page,
OUT/help/index.html. In a page's Markdown:

  - another page is <slug>.md, or <slug>.md#<id> for one of its headings;
  - a screenshot is screenshots/<name> (docs/screenshots, copied whole to
    OUT/screenshots, so a local preview has every picture the site has);
  - links and sources are written in double quotes in raw HTML.

The build stops, saying where, at a link to a page, heading or screenshot
that isn't there.

It also writes OUT/help.html, where the help was one page: installed apps
up to 0.10.0 open it and its #sections, and it sends each to the page that
has that section now (the contents page for any other). A section renamed
since is in site.json's old_anchors, old id to <slug>.md#<id>.

  pip install -r tools/requirements-help.txt
  python3 tools/build_help.py OUT
"""

import html
import json
import re
import shutil
import sys
from dataclasses import dataclass
from pathlib import Path
from string import Template

import markdown

REPO = Path(__file__).resolve().parent.parent
EXTENSIONS = ["tables", "attr_list", "md_in_html"]
# The contents page's own Markdown (optional), opening it before the list of pages.
INDEX = "index"

PAGE_LINK = re.compile(r"(?P<slug>[a-z0-9-]+)\.md(?:#(?P<id>[\w-]+))?")
ATTRIBUTE = re.compile(r'\b(?P<name>href|src)=(?P<quote>["\']?)(?P<value>[^"\'\s>]*)(?P=quote)')
ELEMENT_ID = re.compile(r'\bid="([^"]+)"')
HEADING = re.compile(r'<h2\b[^>]*\bid="([^"]+)"[^>]*>(.*?)</h2>', re.S)
TAG = re.compile(r"<[^>]+>")


@dataclass(frozen=True)
class Page:
    slug: str
    title: str
    button: str | None = None


@dataclass(frozen=True)
class Group:
    title: str
    pages: list[Page]


@dataclass(frozen=True)
class Site:
    title: str
    subtitle: str
    groups: list[Group]
    # The one-page help's ids that are now another, to where they went (<slug>.md#<id>).
    old_anchors: dict[str, str]

    @property
    def pages(self) -> list[Page]:
        return [page for group in self.groups for page in group.pages]


def load_site(source: Path) -> Site:
    data = json.loads((source / "site.json").read_text(encoding="utf-8"))
    groups = [Group(g["title"], [Page(**p) for p in g["pages"]]) for g in data["groups"]]
    site = Site(data["title"], data["subtitle"], groups, data.get("old_anchors", {}))
    slugs = [page.slug for page in site.pages]
    if len(set(slugs)) != len(slugs) or INDEX in slugs:
        raise ValueError(f"site.json: each page's slug once, and none is \"{INDEX}\": {slugs}")
    return site


class Links:
    """Resolves a page's links to pages and screenshots, noting what's missing.

    A heading another page links to can only be checked once every page is
    rendered: [check_headings] does that, with each page's ids.
    """

    def __init__(self, site: Site, screenshots: Path):
        self.slugs = {page.slug for page in site.pages}
        self.screenshots = screenshots
        self.problems: list[str] = []
        self.headings_wanted: list[tuple[str, str, str]] = []  # (from, to, id)

    def resolve(self, body: str, at: str) -> str:
        return ATTRIBUTE.sub(lambda m: self._attribute(m, at), body)

    def page_link(self, value: str, at: str) -> str:
        """A link to a page, or a heading on it, written outside a page's Markdown."""
        return self._target("href", value, at)

    def _attribute(self, m: re.Match, at: str) -> str:
        name, value = m["name"], m["value"]
        if m["quote"] != '"':
            self.problems.append(f"{at}: {name}={m['quote']}{value}{m['quote']} isn't in double quotes")
            return m[0]
        return f'{name}="{self._target(name, value, at)}"'

    def _target(self, name: str, value: str, at: str) -> str:
        if "://" in value or value.startswith("mailto:"):
            return value
        if name == "src":
            if not value.startswith("screenshots/"):
                self.problems.append(f"{at}: src=\"{value}\" isn't a screenshots/ file")
            elif not (self.screenshots / value.removeprefix("screenshots/")).is_file():
                self.problems.append(f"{at}: no screenshot {value}")
            return "../" + value
        if value.startswith("#"):
            self.headings_wanted.append((at, at, value[1:]))
            return value
        page = PAGE_LINK.fullmatch(value)
        if page is None:
            self.problems.append(f"{at}: link to \"{value}\": link pages as <slug>.md")
            return value
        if page["slug"] not in self.slugs:
            self.problems.append(f"{at}: no page {page['slug']}.md")
        if page["id"]:
            self.headings_wanted.append((at, page["slug"], page["id"]))
            return f"{page['slug']}.html#{page['id']}"
        return f"{page['slug']}.html"

    def check_headings(self, ids: dict[str, set[str]]) -> None:
        for at, to, wanted in self.headings_wanted:
            if to in ids and wanted not in ids[to]:
                self.problems.append(f"{at}: no #{wanted} on {to}.md")


def contents_of(body: str) -> str:
    """The page's own contents box: a link to each of its sections (h2 with an id)."""
    sections = HEADING.findall(body)
    if len(sections) < 2:
        return ""
    items = "".join(f'<li><a href="#{id_}">{TAG.sub("", text).strip()}</a></li>' for id_, text in sections)
    return f'<div class="toc"><strong>On this page</strong><ul>{items}</ul></div>'


def site_contents(site: Site) -> str:
    """Every page, by group, for the contents page."""
    parts = []
    for group in site.groups:
        items = "".join(
            f'<li><a href="{page.slug}.html">{html.escape(page.title)}</a>{button_note(page)}</li>'
            for page in group.pages
        )
        parts.append(f'<div class="group">{html.escape(group.title)}</div><ul>{items}</ul>')
    return f'<div class="toc">{"".join(parts)}</div>'


def button_note(page: Page) -> str:
    return f' <span class="kbd">{html.escape(page.button)}</span>' if page.button else ""


def navigation(site: Site) -> str:
    return f'<div class="site-nav"><a href="index.html">← {html.escape(site.title)}</a></div>'


def pager(previous: Page | None, following: Page | None) -> str:
    left = f'<a href="{previous.slug}.html">← {html.escape(previous.title)}</a>' if previous else "<span></span>"
    right = f'<a href="{following.slug}.html">{html.escape(following.title)} →</a>' if following else "<span></span>"
    return f'<div class="pager">{left}{right}</div>'


def old_address(site: Site, ids: dict[str, set[str]], renamed: dict[str, str]) -> str:
    """help.html: sends its #section where [renamed] says, or to the first page in order with that id."""
    targets = dict(renamed)
    for page in site.pages:
        for id_ in sorted(ids[page.slug]):
            targets.setdefault(id_, f"{page.slug}.html#{id_}")
    return f"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>{html.escape(site.title)}</title>
<script>
const targets = {json.dumps(targets, sort_keys=True)};
const id = decodeURIComponent(location.hash.slice(1));
location.replace("help/" + (targets[id] || ""));
</script>
<meta http-equiv="refresh" content="0; url=help/">
</head>
<body><p><a href="help/">{html.escape(site.title)}</a></p></body>
</html>
"""


def build(source: Path, screenshots: Path, out: Path) -> list[str]:
    """Writes the site into [out]/help, and [out]/help.html; the problems found, none when it's whole."""
    site = load_site(source)
    template = Template((source / "template.html").read_text(encoding="utf-8"))
    links = Links(site, screenshots)
    rendered: dict[str, str] = {}
    for slug in [page.slug for page in site.pages] + [INDEX]:
        path = source / f"{slug}.md"
        if path.is_file():
            body = markdown.markdown(path.read_text(encoding="utf-8"), extensions=EXTENSIONS)
            rendered[slug] = links.resolve(body, slug)
        elif slug == INDEX:
            rendered[slug] = ""
        else:
            links.problems.append(f"{slug}: no {path.name}")
    renamed = {old: links.page_link(new, "site.json old_anchors") for old, new in site.old_anchors.items()}
    ids = {slug: set(ELEMENT_ID.findall(body)) for slug, body in rendered.items()}
    links.check_headings(ids)
    if links.problems:
        return links.problems

    target = out / "help"
    target.mkdir(parents=True, exist_ok=True)
    pages = site.pages
    for i, page in enumerate(pages):
        body = rendered[page.slug]
        heading = f"<h1>{html.escape(page.title)}</h1>"
        if page.button:
            heading += f'<p class="button-label">In the toolbar:{button_note(page)}</p>'
        (target / f"{page.slug}.html").write_text(template.substitute(
            title=html.escape(page.title),
            site_title=html.escape(site.title),
            nav=navigation(site),
            body=heading + contents_of(body) + body,
            pager=pager(pages[i - 1] if i > 0 else None, pages[i + 1] if i + 1 < len(pages) else None),
        ), encoding="utf-8")
    (target / "index.html").write_text(template.substitute(
        title="Contents",
        site_title=html.escape(site.title),
        nav="",
        body=(f"<h1>{html.escape(site.title)}</h1><p class=\"subtitle\">{html.escape(site.subtitle)}</p>"
              + rendered[INDEX] + site_contents(site)),
        pager="",
    ), encoding="utf-8")
    (out / "help.html").write_text(old_address(site, ids, renamed), encoding="utf-8")
    publish_screenshots(screenshots, out / "screenshots")
    return []


def publish_screenshots(screenshots: Path, target: Path) -> None:
    """[target] made a copy of [screenshots]' pictures, and only them: one retaken shows new, one dropped goes."""
    if target.exists():
        shutil.rmtree(target)
    target.mkdir(parents=True)
    for shot in screenshots.glob("*.jpg"):
        shutil.copy2(shot, target / shot.name)


def main(argv: list[str]) -> int:
    if len(argv) != 2:
        print(__doc__, file=sys.stderr)
        return 2
    problems = build(REPO / "docs" / "help", REPO / "docs" / "screenshots", Path(argv[1]))
    for problem in problems:
        print(f"help: {problem}", file=sys.stderr)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
