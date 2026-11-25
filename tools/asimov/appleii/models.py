"""The model an Apple II game starts on, from the machines MAME says it runs on.

The catalog's "model" is what a game starts on unless the player turns its
page's MODEL drum: it overrides SYS → MODEL. So a game gets one only when
some model the player may have chosen can't run it, and then the latest one
that can: the least change from the default, the enhanced IIe.

A game is all its releases (originals, cracks, versions; MAME has an entry
for each it knows), and one model covers them all, so it's the latest model
that **every** entry runs on: whichever release the player boots runs.

Only the models that start a disk by themselves count: the II's ROM waits at
the Monitor, so the app starts no disk on it, and "runs on all but the II"
is "runs on everything" here. An entry for the II alone (or for machines the
app hasn't) says nothing about the models that start disks, so it's left out.

    decide(entries)   each entry's machines (["A2P", "A2E", ...]) -> a Decision
"""
from dataclasses import dataclass

# The models that start a disk, in SYS → MODEL's order, by MAME's name for
# each. The labels are the app's (AppleModel.label, which is its
# MachineModel.catalogName).
STARTS_DISKS = (("A2P", "II Plus"), ("A2E", "IIe Original"), ("A2EE", "IIe Enhanced"))
LABELS = tuple(label for _, label in STARTS_DISKS)


@dataclass(frozen=True)
class Needs:
    """Every release runs on [model], the latest such, but not on every model: it starts on [model]."""
    model: str


@dataclass(frozen=True)
class AnyModel:
    """Every release runs on every model that starts a disk: no model, the player's stands."""


@dataclass(frozen=True)
class MonitorOnly:
    """No release runs on a model that starts a disk (the II alone): no model; listed for review."""


@dataclass(frozen=True)
class NoCommonModel:
    """Releases run on models with none in common (often two games of one name): no model; listed for review."""


def runs_on(machines):
    """The models that start a disk which one entry's machines name, in SYS → MODEL's order."""
    return [label for mame, label in STARTS_DISKS if mame in machines]


def decide(entries):
    """A game's decision from its entries' machines: the latest model every one of them runs on."""
    if not entries:
        raise ValueError("a game with no MAME entry has no decision")
    known = [set(models) for models in map(runs_on, entries) if models]
    if not known:
        return MonitorOnly()
    common = [label for label in LABELS if all(label in models for models in known)]
    if not common:
        return NoCommonModel()
    return AnyModel() if len(common) == len(LABELS) else Needs(common[-1])
