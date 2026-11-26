"""Tests for mame_match.py: (cd tools/asimov/appleii && python3 -m unittest test_mame_match)."""
import unittest

from mame_match import entries_by_game


def entry(title, machines=("A2P",)):
    return {"list": "apple2_flop_orig", "name": title.lower(), "title": title, "machines": list(machines)}


class EntriesByGameTest(unittest.TestCase):
    def test_notes_in_brackets_and_spelling_dont_stop_a_match(self):
        games = {"prince-of-persia": {"title": "Prince of Persia"}}
        found = entries_by_game(games, [entry("Prince of Persia (800K 3.5\")"), entry("Prince Of Persia (4am crack)")])
        self.assertEqual(2, len(found["prince-of-persia"]), "both releases are Prince of Persia's")

    def test_a_subtitle_matches_a_game_named_without_one(self):
        found = entries_by_game({"pitfall-ii": {"title": "Pitfall II"}}, [entry("Pitfall II: Lost Caverns")])
        self.assertIn("pitfall-ii", found)

    def test_a_game_with_the_whole_title_wins_over_one_without_the_subtitle(self):
        games = {"zork-i": {"title": "Zork I"}, "zork-i-tgue": {"title": "Zork I: The Great Underground Empire"}}
        found = entries_by_game(games, [entry("Zork I: The Great Underground Empire")])
        self.assertEqual(["zork-i-tgue"], list(found))

    def test_a_compilation_takes_no_game_s_entries(self):
        games = {"neptune-pack": {"title": "Neptune", "contains": ["Neptune", "Jellyfish"]}}
        self.assertEqual({}, entries_by_game(games, [entry("Neptune")]), "a disk of several games has no one game's needs")

    def test_a_game_mame_doesnt_have_isnt_in_the_result(self):
        self.assertEqual({}, entries_by_game({"x": {"title": "Not In Mame"}}, [entry("Something Else")]))


if __name__ == "__main__":
    unittest.main()
