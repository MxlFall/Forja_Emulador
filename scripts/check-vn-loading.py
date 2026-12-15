"""Recognize a rendered Forja VN loading screen on the Android 10 test device."""
import sys
from PIL import Image

def pixels(region, target):
    colors = region.getcolors(65536) or []
    return sum(n for n, rgb in colors if all(abs(a-b) <= 3 for a, b in zip(rgb, target)))

with Image.open(sys.argv[1]) as frame:
    w, h = frame.size
    if w <= h:
        sys.exit(1)
    # The approved symbol occupies the upper half. The live Android progress
    # label and bar use a different gold below it. Ignore transitional frames.
    rgb = frame.convert("RGB")
    logo = rgb.crop((w//4, 0, 3*w//4, h//2))
    progress = rgb.crop((0, 2*h//3, w, h))
    if pixels(logo, (214, 178, 90)) < 300 or pixels(progress, (215, 182, 109)) < 30:
        sys.exit(1)
    print(f"VN {w}x{h}")
