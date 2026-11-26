"""Tests for models.py: (cd tools/asimov/appleii && python3 -m unittest test_models)."""
import unittest

from models import AnyModel, MonitorOnly, NoCommonModel, Needs, decide

EVERY = ["A2", "A2P", "A2E", "A2EE", "A2C", "A2GS"]


class OneReleaseTest(unittest.TestCase):
    def test_a_game_for_every_model_gets_none(self):
        self.assertEqual(AnyModel(), decide([EVERY]))

    def test_the_ii_alone_missing_still_means_any_model_since_the_ii_starts_no_disk(self):
        self.assertEqual(AnyModel(), decide([["A2P", "A2E", "A2EE", "A2C", "A2GS"]]),
                         "a II player gets the Monitor whatever the game: it isn't the game's to fix")

    def test_a_game_that_needs_a_iie_starts_on_the_enhanced_one(self):
        self.assertEqual(Needs("IIe Enhanced"), decide([["A2E", "A2EE", "A2C", "A2GS"]]),
                         "Prince of Persia's machines: the latest IIe")

    def test_a_game_the_enhanced_iie_breaks_starts_on_the_original(self):
        self.assertEqual(Needs("IIe Original"), decide([["A2", "A2P", "A2E"]]))

    def test_a_game_no_iie_runs_starts_on_the_ii_plus(self):
        self.assertEqual(Needs("II Plus"), decide([["A2", "A2P"]]))

    def test_a_game_only_the_ii_runs_needs_the_monitor(self):
        self.assertEqual(MonitorOnly(), decide([["A2"]]))

    def test_machines_the_app_has_no_model_for_change_nothing(self):
        self.assertEqual(decide([["A2E", "A2EE"]]), decide([["A2E", "A2EE", "A2C", "A2GS"]]),
                         "the IIc and IIgs aren't AppleWin's models")


class ReleasesTest(unittest.TestCase):
    def test_a_later_release_that_needs_a_iie_moves_the_whole_game(self):
        self.assertEqual(Needs("IIe Enhanced"), decide([EVERY, ["A2E", "A2EE"]]),
                         "Planetfall: the 1988 release needs 128K, and the older ones run on the enhanced IIe too")

    def test_an_original_its_crack_outruns_keeps_the_game_on_the_original_s_machines(self):
        self.assertEqual(Needs("II Plus"), decide([["A2", "A2P"], ["A2P", "A2E", "A2EE"]]),
                         "Choplifter: the II Plus runs both the original and the crack")

    def test_a_release_for_the_ii_alone_says_nothing_about_the_others(self):
        self.assertEqual(AnyModel(), decide([["A2"], EVERY]),
                         "Beneath Apple Manor 1.1 needs the Monitor on any model; its Special Edition runs anywhere")

    def test_releases_with_no_model_in_common_are_left_for_review(self):
        self.assertEqual(NoCommonModel(), decide([["A2E", "A2EE"], ["A2", "A2P"]]),
                         "Labyrinth: two different games of one name")

    def test_a_game_with_no_entry_is_a_mistake_to_decide(self):
        with self.assertRaises(ValueError):
            decide([])


if __name__ == "__main__":
    unittest.main()
