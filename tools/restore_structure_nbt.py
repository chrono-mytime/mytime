#!/usr/bin/env python3
"""Recreate the binary GameTest structure template (empty.nbt) from embedded base64."""
from pathlib import Path
import base64

ROOT = Path(__file__).resolve().parent.parent
TARGET = ROOT / "src/main/resources/data/mytime/structure/empty.nbt"
DATA = "H4sIAIc0MmsC/zXKwQ5AMBCE4RFCWxHv4+zs6L5kJRuUtHvy9NqIwxy+zO+AEu1ISjOHKJcH+mhRRXm4RD4B+8+iuelgVXaJhUE10cnoTvG8Btp0IAkprZfjWveYoyTDXkWFP+MFBVavM3IAAAA="


def main():
    TARGET.parent.mkdir(parents=True, exist_ok=True)
    TARGET.write_bytes(base64.b64decode(DATA))


if __name__ == "__main__":
    main()
