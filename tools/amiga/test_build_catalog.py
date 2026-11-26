"""The Amiga catalog builder on a small made-up crawl (python3 -m unittest test_build_catalog)."""
import unittest

import build_catalog as bc


def row(href, name, size="600.59 KB"):
    return (f'<tr>\n<td><a href="{href}">{name}</a></td>\n<td align="right">-</td>\n<td align="right">-</td>\n'
            f'<td align="right">1.0</td>\n<td align="right">{size}</td>\n<td align="center">2017-02-28</td>\n</tr>')


PAGE = "\n".join([
    row("games/A/ATrain_v1.2_1010.lha", "A-Train"),
    row("games/A/ATrain_v1.2_De.lha", "A-Train (De)"),
    row("games/A/ATrain_v1.2_512k.lha", "A-Train (512 KB)"),
    row("games/C/CrazyCars2_v1.0.lha", "Crazy Cars II"),
    row("games/L/Lemmings2_v1.0.lha", "Lemmings 2: The Tribes"),
    row("games/L/Lemmings2_v1.0_CD32.lha", "Lemmings 2: The Tribes (CD32)"),
    row("games/S/Superfrog_v1.0_AGA.lha", "Superfrog (AGA)", "1.5 MB"),
    row("games/S/SyndicateAmericanRevolt_v1.0.lha", "Syndicate: American Revolt Mission Disk"),
])
NAMES = [
    "A-Train (Maxis + Artdink + Ocean).zip",
    "Crazy Cars 2 (Titus).zip",
    "Lemmings 2 (DMA + Psygnosis).zip",
    "Hyperion (Offence + Kompart).zip",
    "Unread (Nobody).zip",
    "Syndicate (Bullfrog + EA).zip",
]
DISKS = {
    "A-Train (Maxis + Artdink + Ocean).zip": [["A-Train (Maxis + Artdink + Ocean) A.adf", 901120],
                                              ["A-Train (Maxis + Artdink + Ocean) B.adf", 901120]],
    "Crazy Cars 2 (Titus).zip": [["Crazy Cars 2 (Titus).adf", 901120]],
    "Lemmings 2 (DMA + Psygnosis).zip": [["Lemmings 2 (DMA + Psygnosis) A intro.adf", 901120],
                                         ["Lemmings 2 (DMA + Psygnosis) savedisk.adf", 901120]],
    "Hyperion (Offence + Kompart).zip": [["Hyperion (Offence + Kompart).adf", 901120]],
    "Syndicate (Bullfrog + EA).zip": [["Syndicate (Bullfrog + EA) A.adf", 901120]],
}


class KeyTest(unittest.TestCase):
    def test_both_sites_names_of_a_game_meet(self):
        for a500a, whd in [("Beyond Ice Palace", "Beyond The Ice Palace"), ("Crazy Cars 2", "Crazy Cars II"),
                           ("Barbarian 1", "Barbarian"), ("1943 Battle of Midway", "1943: The Battle Of Midway"),
                           ("Alien 3", "Alien³"), ("A-Train", "A-Train (512 KB) (De)"),
                           ("Aventures de Moktar", "Aventures de Moktar, Les"), ("Skaermtrolden Hugo", "Skærmtrolden Hugo")]:
            self.assertEqual(bc.key(a500a), bc.key(whd), f"{a500a} / {whd}")

    def test_different_games_stay_apart(self):
        self.assertNotEqual(bc.key("Theme Park"), bc.key("Park"), "only the word 'the' goes, not a word starting with it")
        self.assertNotEqual(bc.key("Crazy Cars 3"), bc.key("Crazy Cars II"))


class PartsTest(unittest.TestCase):
    def test_a_rows_name_is_its_title_and_its_tags(self):
        self.assertEqual(("A-Train", ["512 KB", "De"]), bc.split_tags("A-Train (512 KB) (De)"))

    def test_sizes_are_bytes(self):
        self.assertEqual(615004, bc.size_bytes("600.59 KB"))
        self.assertEqual(1572864, bc.size_bytes("1.5 MB"))

    def test_a_disks_label_is_what_follows_its_games_name(self):
        zip_name = "Lemmings 2 (DMA + Psygnosis).zip"
        self.assertEqual("Disk A intro", bc.disk_label(zip_name, "Lemmings 2 (DMA + Psygnosis) A intro.adf"))
        self.assertEqual("Save disk", bc.disk_label(zip_name, "Lemmings 2 (DMA + Psygnosis) savedisk.adf"))
        self.assertIsNone(bc.disk_label("Hyperion (Offence + Kompart).zip", "Hyperion (Offence + Kompart).adf"))


class BuildTest(unittest.TestCase):
    def setUp(self):
        self.index, self.catalog, self.review = bc.build(PAGE, NAMES, DISKS.get, review={})
        self.games = {g["title"]: g for g in self.index["games"]}

    def test_a_game_on_both_sites_is_listed_once_with_both_downloads(self):
        train = self.games["A-Train"]
        self.assertEqual([{"zip": "A-Train (Maxis + Artdink + Ocean).zip", "credits": "Maxis + Artdink + Ocean"}], train["floppy"])
        self.assertEqual(["games/A/ATrain_v1.2_1010.lha", "games/A/ATrain_v1.2_512k.lha", "games/A/ATrain_v1.2_De.lha"],
                         [w["file"] for w in train["whdload"]], "the game's own version first, a language last")
        self.assertEqual(["512 KB", "De"], [w["version"] for w in train["whdload"][1:]])

    def test_sequels_and_subtitles_join(self):
        self.assertEqual("Crazy Cars 2 (Titus).zip", self.games["Crazy Cars II"]["floppy"][0]["zip"])
        self.assertEqual("Lemmings 2 (DMA + Psygnosis).zip", self.games["Lemmings 2: The Tribes"]["floppy"][0]["zip"],
                         "A500A leaves the subtitle out")

    def test_an_add_on_isnt_its_game(self):
        self.assertEqual([], self.games["Syndicate"]["whdload"], "a mission disk's subtitle doesn't make it the game")

    def test_a_floppy_game_alone_is_its_own_game_and_an_unread_one_waits(self):
        self.assertEqual([], self.games["Hyperion"]["whdload"])
        self.assertNotIn("Unread", self.games)

    def test_cd_versions_are_left_out(self):
        self.assertEqual(["games/L/Lemmings2_v1.0.lha"], [w["file"] for w in self.games["Lemmings 2: The Tribes"]["whdload"]])

    def test_the_catalog_names_each_file_and_keeps_floppy_and_whdload_apart(self):
        disks, games = self.catalog["disks"], self.catalog["games"]
        lha = disks["atrain_v1.2_de.lha"]
        adf = disks["a-train (maxis + artdink + ocean) a.adf"]
        self.assertNotEqual(lha["game"], adf["game"], "the A1200's game and the A500's, apart")
        self.assertEqual("A-Train", games[lha["game"]]["title"])
        self.assertEqual("A-Train", games[adf["game"]]["title"])
        self.assertEqual(["WHDLoad", "512 KB", "De"], games[lha["game"]]["releases"])
        self.assertEqual(3, lha["set"])
        self.assertTrue(adf["boot"])
        self.assertEqual("Disk B", disks["a-train (maxis + artdink + ocean) b.adf"]["label"])
        self.assertNotIn("boot", disks["a-train (maxis + artdink + ocean) b.adf"])
        self.assertEqual("A1200", games[disks["superfrog_v1.0_aga.lha"]["game"]]["model"], "AGA only: the A1200")

    def test_two_floppy_releases_of_a_game_are_one_game_with_two_sets(self):
        names = NAMES + ["Hyperion (Another Cracker).zip"]
        disks = {**DISKS, "Hyperion (Another Cracker).zip": [["Hyperion (Another Cracker).adf", 901120]]}
        index, catalog, _ = bc.build(PAGE, names, disks.get, review={})
        hyperion = [g for g in index["games"] if g["title"] == "Hyperion"]
        self.assertEqual(1, len(hyperion), "listed once")
        self.assertEqual(["Offence + Kompart", "Another Cracker"], [f["credits"] for f in hyperion[0]["floppy"]])
        second = catalog["disks"]["hyperion (another cracker).adf"]
        self.assertEqual(2, second["set"])
        self.assertEqual(["Offence + Kompart", "Another Cracker"], catalog["games"][second["game"]]["releases"])

    def test_a_hand_decision_joins_or_parts(self):
        index, _, _ = bc.build(PAGE, NAMES, DISKS.get, review={"Hyperion": "A-Train", "Crazy Cars 2": None})
        games = {g["title"]: g for g in index["games"]}
        self.assertEqual(["A-Train (Maxis + Artdink + Ocean).zip", "Hyperion (Offence + Kompart).zip"],
                         [f["zip"] for f in games["A-Train"]["floppy"]], "joined by hand: a second floppy release")
        self.assertIn("Crazy Cars 2", games, "kept apart by hand: a game of its own")


if __name__ == "__main__":
    unittest.main()
