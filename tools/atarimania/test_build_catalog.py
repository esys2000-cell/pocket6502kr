"""The catalog builder's rules on file names and requirement lines (build_catalog.py).

    (cd tools/atarimania && python3 -m unittest test_build_catalog)
"""
import unittest

import build_catalog
from build_catalog import boot_file, boot_of, label_of, merge_reprints, model
from crawl import dumps_of


class Labels(unittest.TestCase):
    def test_a_files_label_is_what_follows_the_titles_underscore(self):
        self.assertEqual("side A", label_of("Tass Times in Tonetown _ side A.atr"))
        self.assertEqual("source code (1)", label_of("3-D Noughts and Crosses _ source code (1).cas"))
        self.assertIsNone(label_of("3-D Pac.xex"), "the game's own file has none")

    def test_other_archives_marks_for_a_side_or_a_job_are_labels_too(self):
        self.assertEqual("side B", label_of("[PREV] Menace [side B].atr"))
        self.assertEqual("disk 2", label_of("usa_construction_set_disk_2.atr"))
        self.assertEqual("main program", label_of("Questron [main program].atr"))
        self.assertEqual("program", label_of("Ultima IV - Program.ATR"))


class Boot(unittest.TestCase):
    def test_the_games_own_file_boots_not_an_extra_first_in_the_zip(self):
        files = ["3-D Noughts and Crosses _ source code (2).cas", "3-D Noughts and Crosses.cas",
                 "3-D Noughts and Crosses _ source code (1).cas"]
        self.assertEqual("3-D Noughts and Crosses.cas", boot_file(files))

    def test_with_sides_only_side_a_boots(self):
        files = ["Tass Times in Tonetown _ side B.atr", "Tass Times in Tonetown _ side A.atr"]
        self.assertEqual("Tass Times in Tonetown _ side A.atr", boot_file(files))

    def test_a_download_of_only_extras_has_nothing_to_boot(self):
        self.assertIsNone(boot_file(["X _ docs.atr", "X _ manual.atr"]), "docs and a manual are no game")

    def test_side_a_boots_whatever_way_the_archive_marks_it_and_wherever_it_is_in_the_zip(self):
        self.assertEqual("[PREV] Z-Force [side A].atr", boot_file(["[PREV] Z-Force [side B].atr", "[PREV] Z-Force [side A].atr"]))
        self.assertEqual("Mars_SideA.ATR", boot_file(["Mars_SideB.ATR", "Mars_SideA.ATR"]))
        self.assertEqual("Jupiter Mission 1999 _ 1.atr",
                         boot_file(["Jupiter Mission 1999 _ 3.atr", "Jupiter Mission 1999 _ 1.atr", "Jupiter Mission 1999 _ 2.atr"]))
        self.assertEqual("Essex [side A] [drive 1].ATR",
                         boot_file(["Essex [side A] [drive 2].ATR", "Essex [side B] [drive 1].ATR", "Essex [side A] [drive 1].ATR"]))

    def test_a_disk_named_for_starting_boots_in_the_apps_order(self):
        ultima_iv = ["Ultima IV - Underworld.ATR", "Ultima IV - Program.ATR", "Ultima IV - Britannia.ATR", "Ultima IV - Towne.ATR"]
        self.assertEqual("Ultima IV - Program.ATR", boot_file(ultima_iv))
        self.assertEqual("Ultima II _ Program Disk.atx",
                         boot_file(["Ultima II _ Player Disk.atr", "Ultima II _ Galactic Disk.atr", "Ultima II _ Program Disk.atx"]),
                         "Program before Player, as the app's own names do")
        self.assertEqual("Questron [main program].atr", boot_file(["Questron [disk 2].atr", "Questron [main program].atr"]))

    def test_what_follows_a_sides_mark_is_about_the_side(self):
        self.assertEqual("Nam _ V1.0 _ side A _ Game.atx", boot_file(["Nam _ V1.0 _ side B _ Scenarios.atx", "Nam _ V1.0 _ side A _ Game.atx"]))


class Copies(unittest.TestCase):
    def test_a_whole_game_disk_boots_before_a_tapes_sides(self):
        self.assertEqual("Ace of Aces.atr", boot_file(["Ace of Aces [side A].cas", "Ace of Aces [side B].cas", "Ace of Aces.atr"]))

    def test_the_soonest_format_boots_a_plain_disk_before_a_protected_one(self):
        self.assertEqual("Choplifter!.car", boot_file(["Choplifter!.atx", "Choplifter!.car"]))
        self.assertEqual("Bruce Lee.atx", boot_file(["Bruce Lee.cas", "Bruce Lee.atx"]))
        self.assertEqual("Gumball.atr", boot_file(["Gumball.atx", "Gumball.atr"]))

    def test_the_newest_version_boots_and_one_without_a_number_comes_after(self):
        self.assertEqual("Deadline [Release 27] _ side A.atr", boot_file(
            ["Deadline [Release 18] _ side A.atr", "Deadline [Release 21] _ side A.atx", "Deadline [Release 27] _ side A.atr",
             "Deadline [Release 27] _ side B.atr"]))
        self.assertEqual("Typo Attack + V1.2.atr", boot_file(["Typo Attack.cas", "Typo Attack + V1.2.atr"]))

    def test_not_an_ntsc_copy_as_the_apps_first_models_are_pal(self):
        self.assertEqual("1nvas0r [PAL].xex", boot_file(["1nvas0r [NTSC].xex", "1nvas0r [PAL].xex"]))
        self.assertEqual("River Raid - Cold Winter.xex", boot_file(
            ["River Raid - Cold Winter _ PAL.cas", "River Raid - Cold Winter _ NTSC.cas", "River Raid - Cold Winter.xex"]),
            "a copy for either TV is as good as the PAL one")

    def test_the_most_memory_and_no_size_named_is_the_whole_game(self):
        self.assertEqual("Cavern Commander _ 32K.cas", boot_file(["Cavern Commander _ 16K.cas", "Cavern Commander _ 32K.cas"]))
        self.assertEqual("Wall Street Challenge.ATR", boot_file(["Wall Street Challenge [16K].ATR", "Wall Street Challenge.ATR"]))

    def test_several_programs_have_no_boot_so_boot_asks(self):
        self.assertIsNone(boot_file(["bowler.cas", "roadrace.cas"]))


class Reviewed(unittest.TestCase):
    def test_a_download_decided_by_hand_boots_its_file_or_none(self):
        reviewed = {"Zork_Trilogy.zip": None, "Pungoland.zip": "Pungoland_SideA.ATR"}
        self.assertIsNone(boot_of("Zork_Trilogy.zip", ["a.atx", "b.atx"], reviewed))
        self.assertEqual("Pungoland_SideA.ATR", boot_of("Pungoland.zip", ["Pungoland_Save.atr", "Pungoland_SideA.ATR"], reviewed))
        self.assertEqual("X [side A].atr", boot_of("X.zip", ["X [side B].atr", "X [side A].atr"], reviewed), "others by the rules")

    def test_a_reviewed_file_no_longer_in_its_download_stops_the_build(self):
        with self.assertRaises(SystemExit):
            boot_of("Pungoland.zip", ["Pungoland_Save.atr"], {"Pungoland.zip": "Pungoland_SideA.ATR"})

    def test_every_hand_decision_names_why(self):
        import json
        downloads = json.loads(build_catalog.REVIEW.read_text())["downloads"]
        self.assertTrue(all(d.get("why") for d in downloads.values()), "each decision says why")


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
