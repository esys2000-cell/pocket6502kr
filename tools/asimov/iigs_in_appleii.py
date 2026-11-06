"""The Apple IIgs disks in Asimov's Apple II areas (images/games,
images/educational). Each machine's games have one home: the Apple II
catalog leaves these out and the IIgs catalog takes them in, as releases
of the IIgs games of the same name.

    from iigs_in_appleii import is_iigs
    is_iigs("/ftp.apple.asimov.net/images/games/collections/san_inc_gs/", "hostage gs prodos (san inc pack).po")
"""
import re

# San Inc's IIgs packs.
FOLDERS = ("/images/games/collections/san_inc_gs/",)
# Marked "GS PRODOS" / "PRODOS GS" by San Inc, whatever the folder.
GS_PRODOS = re.compile(r"(?i)\bgs\s+prodos\b|\bprodos\s+gs\b")
# Named like the 8-bit game, checked by hand: LemminGS, not Lemmings.
FILES = {"lemmings.po", "lemmings1.po", "lemmings2.po", "lemmings3.po"}


def is_iigs(folder, file_name):
    """Is file_name, in this crawl folder (its path on the mirror), a IIgs disk?"""
    return folder.endswith(FOLDERS) or bool(GS_PRODOS.search(file_name)) or file_name.lower() in FILES
