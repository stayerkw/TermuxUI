#!/usr/bin/env python3
"""Repack a `docker export` tar into the archive the HamedOS app installs.

- hard links become regular copies (Android apps cannot create hard links),
- device nodes / FIFOs are dropped (proot binds the host /dev),
- contents of dev/ proc/ sys/ are dropped (only the empty dirs are kept),
- docker-only files are removed.
Usage: pack.py <docker-export.tar> <output.tar.gz>
"""
import sys
import tarfile

SKIP_FILES = {".dockerenv"}
EMPTY_DIRS = ("dev/", "proc/", "sys/")


def norm(name: str) -> str:
    while name.startswith("./"):
        name = name[2:]
    return name.lstrip("/")


def main(src: str, dst: str) -> None:
    kept = links = skipped = 0
    with tarfile.open(src) as tin, tarfile.open(
        dst, "w:gz", compresslevel=6, format=tarfile.PAX_FORMAT
    ) as tout:
        members = tin.getmembers()
        by_name = {norm(m.name): m for m in members}
        for m in members:
            name = norm(m.name)
            if not name or name in SKIP_FILES:
                continue
            if m.ischr() or m.isblk() or m.isfifo():
                skipped += 1
                continue
            if name.startswith(EMPTY_DIRS) and not m.isdir():
                skipped += 1
                continue
            m.uid = m.gid = 0
            m.uname = m.gname = "root"
            if m.islnk():
                target = by_name.get(norm(m.linkname))
                if target is None or not target.isfile():
                    skipped += 1
                    continue
                copy = tarfile.TarInfo(m.name)
                copy.size = target.size
                copy.mode = target.mode
                copy.mtime = target.mtime
                copy.type = tarfile.REGTYPE
                tout.addfile(copy, tin.extractfile(target))
                links += 1
                continue
            tout.addfile(m, tin.extractfile(m) if m.isfile() else None)
            kept += 1
    print(f"kept={kept} hardlinks_copied={links} skipped={skipped}")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
