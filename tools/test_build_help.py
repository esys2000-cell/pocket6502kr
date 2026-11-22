"""Tests for build_help.py: python3 -m unittest tools/test_build_help.py"""

import json
import tempfile
import unittest
from pathlib import Path

from build_help import build

TEMPLATE = "<title>$title - $site_title</title>$nav$body$pager"


class BuildHelpTest(unittest.TestCase):
    def setUp(self):
        workspace = tempfile.TemporaryDirectory()
        self.addCleanup(workspace.cleanup)
        self.root = Path(workspace.name)
        self.source = self.root / "help"
        self.screenshots = self.root / "screenshots"
        self.out = self.root / "public"
        self.source.mkdir()
        self.screenshots.mkdir()
        (self.screenshots / "shot.jpg").write_bytes(b"")
        (self.source / "template.html").write_text(TEMPLATE)
        (self.source / "site.json").write_text(json.dumps({
            "title": "Help", "subtitle": "For tests",
            "groups": [{"title": "Using", "pages": [
                {"slug": "one", "title": "One", "button": "SYS"},
                {"slug": "two", "title": "Two"},
            ]}],
        }))

    def write(self, slug: str, text: str) -> None:
        (self.source / f"{slug}.md").write_text(text)

    def page(self, name: str) -> str:
        return (self.out / "help" / name).read_text()

    def test_pages_link_each_other_and_their_screenshots(self):
        self.write("one", "## First {#first}\n\nSee [two](two.md#later).\n\n"
                          '<div class="screenshot"><img src="screenshots/shot.jpg" alt=""></div>\n\n'
                          "## Second {#second}\n")
        self.write("two", "## Later {#later}\n\nBack to [one](one.md) or [here](#later).\n")
        self.assertEqual([], build(self.source, self.screenshots, self.out))
        one = self.page("one.html")
        self.assertIn('href="two.html#later"', one)
        self.assertIn('src="../screenshots/shot.jpg"', one)
        self.assertIn('href="#first"', one)  # its own contents, two sections
        self.assertIn('<span class="kbd">SYS</span>', one)
        self.assertIn('href="two.html">Two →', one)
        two = self.page("two.html")
        self.assertIn('href="one.html"', two)
        self.assertNotIn("On this page", two)  # one section: no contents box
        self.assertIn('href="one.html">One</a> <span class="kbd">SYS</span>', self.page("index.html"))

    def test_the_screenshots_are_published_beside_the_help_as_they_are_now(self):
        self.write("one", "One.\n")
        self.write("two", "Two.\n")
        (self.out / "screenshots").mkdir(parents=True)
        (self.out / "screenshots" / "dropped.jpg").write_bytes(b"old")
        (self.screenshots / "shot.jpg").write_bytes(b"retaken")
        self.assertEqual([], build(self.source, self.screenshots, self.out))
        published = self.out / "screenshots"
        self.assertEqual(["shot.jpg"], sorted(p.name for p in published.iterdir()), "a shot no longer in the help goes")
        self.assertEqual(b"retaken", (published / "shot.jpg").read_bytes(), "a retaken shot shows new")

    def site_with_old_anchors(self, old_anchors: dict[str, str]) -> None:
        site = json.loads((self.source / "site.json").read_text())
        (self.source / "site.json").write_text(json.dumps(site | {"old_anchors": old_anchors}))

    def test_the_old_one_page_address_sends_each_section_to_its_page(self):
        self.site_with_old_anchors({"was-later": "two.md#later"})
        self.write("one", "## Shared {#shared}\n\n## First {#first}\n")
        self.write("two", "## Shared {#shared}\n\n## Later {#later}\n")
        self.assertEqual([], build(self.source, self.screenshots, self.out))
        old = (self.out / "help.html").read_text()
        self.assertIn('{"first": "one.html#first", "later": "two.html#later", "shared": "one.html#shared", '
                      '"was-later": "two.html#later"}', old)
        self.assertIn('url=help/"', old)

    def test_what_isnt_there_stops_the_build(self):
        self.site_with_old_anchors({"was": "two.md#gone"})
        self.write("one", "[gone](three.md) [nowhere](two.md#missing) [own](#absent) "
                          '<img src="screenshots/none.jpg"> <a href=\'two.md\'>quoted</a> [old](help.html)\n')
        self.write("two", "No headings.\n")
        problems = build(self.source, self.screenshots, self.out)
        self.assertEqual(sorted([
            "one: no page three.md",
            "one: no #missing on two.md",
            "one: no #absent on one.md",
            "one: no screenshot screenshots/none.jpg",
            "one: href='two.md' isn't in double quotes",
            'one: link to "help.html": link pages as <slug>.md',
            "site.json old_anchors: no #gone on two.md",
        ]), sorted(problems))
        self.assertFalse((self.out / "help").exists())
        self.assertFalse((self.out / "help.html").exists())

    def test_a_listed_page_needs_its_markdown(self):
        self.write("one", "Hello.\n")
        self.assertEqual(["two: no two.md"], build(self.source, self.screenshots, self.out))


if __name__ == "__main__":
    unittest.main()
