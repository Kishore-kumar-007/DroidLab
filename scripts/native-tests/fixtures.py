"""Generate synthetic TAR fixtures and unpack upstream RAR regression vectors."""
import binascii
import gzip
import io
from pathlib import Path
import sys
import tarfile

upstream, out = map(Path, sys.argv[1:])
out.mkdir(parents=True, exist_ok=True)
for dest, name in {
    "rar4.rar": "rar_subblock",
    "rar5.rar": "rar5_compressed",
    "multi.rar": "rar5_multiple_files",
    "encrypted.rar": "rar4_encrypted",
    "solid.rar": "rar5_multiple_files_solid",
    "volume.rar": "rar5_multiarchive.part01",
}.items():
    lines = (upstream / "libarchive/test" / f"test_read_format_{name}.rar.uu").read_bytes().splitlines()
    start = next(i for i, line in enumerate(lines) if line.startswith(b"begin "))
    (out / dest).write_bytes(b"".join(binascii.a2b_uu(line) for line in lines[start + 1:] if line != b"end"))

# Ordinary interrupted copies end inside a valid member payload.
assets = Path(__file__).resolve().parents[2] / "app/src/androidTest/assets/filelab"
for name in ("rar4-compressed", "rar5"):
    sample = (assets / f"{name}.rar").read_bytes()
    (out / f"{name}-incomplete.rar").write_bytes(sample[:len(sample) // 2])

with tarfile.open(out / "plain.tar", "w") as archive:
    directory = tarfile.TarInfo("dir")
    directory.type = tarfile.DIRTYPE
    archive.addfile(directory)
    for filename, data in [("nested/é.txt", b"synthetic"), ("empty", b"")]:
        member = tarfile.TarInfo(filename)
        member.size = len(data)
        archive.addfile(member, io.BytesIO(data))

with tarfile.open(out / "linked.tar", "w") as archive:
    link = tarfile.TarInfo("symbolic")
    link.type = tarfile.SYMTYPE
    link.linkname = "synthetic-target"
    archive.addfile(link)
packed = gzip.compress((out / "plain.tar").read_bytes(), mtime=0)
(out / "packed.tar.gz").write_bytes(packed)
(out / "packed-truncated.tar.gz").write_bytes(packed[:-5])
(out / "wrapped-rar.gz").write_bytes(gzip.compress((out / "rar5.rar").read_bytes(), mtime=0))
