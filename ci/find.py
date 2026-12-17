"""Prints the centre "x y" of the first on-screen element in a uiautomator dump that matches.

Usage: find.py ui.xml PATTERN
  PATTERN is a regular expression searched in each element's text and content-desc,
  or "@attr=regex&&attr=regex" to match element attributes (class, checked, package ...).
Exit code 1 when nothing matches.
"""
import re
import sys
import xml.etree.ElementTree as ET


def matches(node, pattern):
    if pattern.startswith("@"):
        for part in pattern[1:].split("&&"):
            key, _, rx = part.partition("=")
            if not re.search(rx, node.get(key, "")):
                return False
        return True
    rx = re.compile(pattern)
    return any(rx.search(node.get(a) or "") for a in ("text", "content-desc"))


def main():
    path, pattern = sys.argv[1], sys.argv[2]
    root = ET.parse(path).getroot()
    for node in root.iter("node"):
        if not matches(node, pattern):
            continue
        m = re.match(r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", node.get("bounds", ""))
        if not m:
            continue
        x1, y1, x2, y2 = map(int, m.groups())
        if x2 - x1 > 2 and y2 - y1 > 2 and x1 >= 0 and y1 >= 0:
            print((x1 + x2) // 2, (y1 + y2) // 2)
            return 0
    return 1


if __name__ == "__main__":
    sys.exit(main())
