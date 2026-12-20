"""Build a local import file from reviewed UMA1 rows and optional two-frame samples.

Never publishes files or extracts text. Require identical mask digests from distinct
files. The owner verifies that the UI, complete labels and order match the data.
"""
import argparse
from hashlib import sha256
from pathlib import Path


REGIONS = ((113, 209, 263, 234), (113, 239, 544, 282),
           (73, 686, 637, 750), (73, 798, 637, 862))


def pattern(path):
    from PIL import Image
    with Image.open(path) as source:
        if source.size != (720, 1280):
            raise ValueError("expected a 720 x 1280 screenshot")
        frame = source.convert("RGBA")
    key = sha256()
    for index, bounds in enumerate(REGIONS):
        mask = bytearray()
        band = frame.crop(bounds)
        for r, g, b, a in band.get_flattened_data() if hasattr(band, "get_flattened_data") else band.getdata():
            if a != 255:
                raise ValueError("transparent sample")
            mask.append(min(r, g, b) > 215 if index < 2 else g < 125 and r - g > 15 and b < 93)
        if not 300 <= sum(mask) <= len(mask) // 2:
            raise ValueError("check the banner, title and both option areas")
        key.update(mask)
    return "TW2." + key.hexdigest()


def pack(source, pairs):
    rows = [line.split("\t") for line in source.read_text(encoding="utf-8").splitlines()]
    if not rows or rows[0][:2] != ["UMA1", "LOCAL"] or len(rows[0]) != 4:
        raise ValueError("expected UMA1 LOCAL body, without a checksum")
    records = {}
    for row in rows[1:]:
        if len(row) < 4 or row[1] in records:
            raise ValueError("incomplete or duplicate record")
        records[row[1]] = row
    used = set()
    for ident, one, two in pairs:
        row = records.get(ident)
        if not row or row[0] != "event" or len(row) != 8 or row[4] != "-":
            raise ValueError("require a reviewed two-option row without another context")
        if Path(one).samefile(two):
            raise ValueError("provide two separate captures")
        signature = pattern(one)
        if signature != pattern(two) or signature in used:
            raise ValueError("sample pair differs or duplicates another event")
        row[4] = signature
        used.add(signature)
    body = "".join("\t".join(row) + "\n" for row in rows).encode("utf-8")
    return sha256(body).hexdigest().encode("ascii") + b"\n" + body


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--pair", nargs=3, action="append", default=[],
                        metavar=("EVENT_ID", "FIRST_PNG", "SECOND_PNG"))
    args = parser.parse_args()
    payload = pack(args.source, args.pair)
    with args.output.open("xb") as stream:
        stream.write(payload)
    print("Local file written. Validate through Android import before use.")
