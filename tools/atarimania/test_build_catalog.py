"""The catalog builder's rules on file names and requirement lines (build_catalog.py).

    (cd tools/atarimania && python3 -m unittest test_build_catalog)
"""
import unittest

from build_catalog import boot_file, label_of, merge_reprints, model
from crawl import dumps_of


class Labels(unittest.TestCase):
    def test_a_files_label_is_what_follows_the_titles_underscore(self):
        self.assertEqual("side A", label_of("Tass Times in Tonetown _ side A.atr"))
        self.assertEqual("source code (1)", label_of("3-D Noughts and Crosses _ source code (1).cas"))
        self.assertIsNone(label_of("3-D Pac.xex"), "the game's own file has none")


class Boot(unittest.TestCase):
    def test_the_games_own_file_boots_not_an_extra_first_in_the_zip(self):
        files = ["3-D Noughts and Crosses _ source code (2).cas", "3-D Noughts and Crosses.cas",
                 "3-D Noughts and Crosses _ source code (1).cas"]
        self.assertEqual("3-D Noughts and Crosses.cas", boot_file(files))

    def test_with_sides_only_side_a_boots(self):
        files = ["Tass Times in Tonetown _ side B.atr", "Tass Times in Tonetown _ side A.atr"]
        self.assertEqual("Tass Times in Tonetown _ side A.atr", boot_file(files))

    def test_with_only_extras_the_first_boots(self):
        self.assertEqual("X _ docs.atr", boot_file(["X _ docs.atr", "X _ manual.atr"]))


class Models(unittest.TestCase):
    def test_a_requirement_line_names_the_model(self):
        self.assertEqual("130XE", model(["Requires Atari 130XE."]))
        self.assertEqual("130XE", model(["Requires 128K of memory"]))
        self.assertEqual("400/800", model(["Requires OS-B (emulator users: attach as cartridge)."]))
        self.assertIsNone(model([]))

    def test_an_xl_or_64k_line_names_none_the_130xe_and_800xl_both_meet_it(self):
        self.assertIsNone(model(["Requires an Atari XL/XE computer."]))
        self.assertIsNone(model(["needs 64k not 48k"]))
        self.assertEqual("130XE", model(["needs 128K RAM but as a quirk it also runs on a 64K model 800XL"]))

    def test_the_most_demanding_wins(self):
        self.assertEqual("130XE", model(["Requires XL/XE", "Requires 130XE for music"]))


class Dumps(unittest.TestCase):
    def test_a_dumps_name_is_read_as_the_site_means_it(self):
        page = '<a href="https://www.atarimania.com/8bit/dumps/Aztek&#x27;s_Revenge.zip">'
        self.assertEqual(["Aztek's_Revenge.zip"], dumps_of(page))

    def test_a_link_in_the_pages_json_is_decoded_and_counted_once(self):
        page = ('<a href="https://www.atarimania.com/8bit/dumps/Air_Attack_Computer_&amp;_Video_Games.zip">'
                '"https://www.atarimania.com/8bit/dumps/Air_Attack_Computer_\\u0026_Video_Games.zip"')
        self.assertEqual(["Air_Attack_Computer_&_Video_Games.zip"], dumps_of(page))


def page(number, title="Ultima IV", year=None, publisher=None, dumps=("Ultima_IV.zip",), requires=()):
    return {"page": str(number), "title": title, "year": year, "publisher": publisher,
            "dumps": list(dumps), "requires": list(requires)}


class Reprints(unittest.TestCase):
    def test_a_game_sold_again_with_the_same_download_is_one_game_from_its_first_release(self):
        us_gold = page(6030, publisher="US Gold", requires=["Requires 64K"])
        origin = page(5599, year="1985", publisher="Origin Systems", requires=["Requires 64K", "Requires 130XE"])
        [game] = merge_reprints([us_gold, origin])
        self.assertEqual("5599", game["page"], "the first release's page names the game")
        self.assertEqual("1985", game["year"])
        self.assertEqual("Origin Systems / US Gold", game["publisher"], "every publisher, the first release's first")
        self.assertEqual(["Requires 64K", "Requires 130XE"], game["requires"], "every page's lines, once each")

    def test_the_same_title_with_other_downloads_is_another_game(self):
        games = merge_reprints([page(1, dumps=["Ultima_II.zip"]), page(2, dumps=["Ultima_II_Sierra.zip"])])
        self.assertEqual(["1", "2"], [g["page"] for g in games])

    def test_another_title_on_the_same_download_stays_findable_by_its_own_name(self):
        games = merge_reprints([page(1, "[COMP] Adventure Pak", dumps=["Compilation_Adventure_Pak.zip"]),
                                page(2, "Moon Survival", dumps=["Compilation_Adventure_Pak.zip"])])
        self.assertEqual(["[COMP] Adventure Pak", "Moon Survival"], [g["title"] for g in games])

    def test_pages_without_a_download_are_no_games_releases(self):
        games = merge_reprints([page(1, dumps=[]), page(2, dumps=[])])
        self.assertEqual(["1", "2"], [g["page"] for g in games], "two pages with nothing to download aren't one game")

    def test_a_reprint_with_no_publisher_adds_none(self):
        [game] = merge_reprints([page(1, year="1983", publisher="Synapse Software"), page(2)])
        self.assertEqual("Synapse Software", game["publisher"])


if __name__ == "__main__":
    unittest.main()
