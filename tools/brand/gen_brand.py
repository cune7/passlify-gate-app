"""Regenerates the brand VectorDrawables from passlify-spec/shared/brand/logo/ (the masters)."""
import re, sys, os
sys.path.insert(0, os.path.dirname(__file__))
from svg2vd import convert

# Run from anywhere: python3 tools/brand/gen_brand.py  (repos side by side, as documented)
HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.abspath(os.path.join(HERE, "..", ".."))
BRAND = os.path.join(REPO, "..", "passlify-spec", "shared", "brand", "logo")
OUT = os.path.join(REPO, "app", "src", "main", "res", "drawable")
SRC = "Generated from passlify-spec/shared/brand/logo/{} (Orchid, with speed lines). Do not hand-edit; regenerate."
MARK_BOX = [8.6, 9.9, 316.6, 148.2]   # the mark's content box, as the brand app icon crops it

def write(name, text):
    open(os.path.join(OUT, name), "w").write(text)
    print(name, len(text))

write("ic_passlify_mark.xml", convert(f"{BRAND}/passlify-mark.svg", 96, viewbox=MARK_BOX,
      comment=SRC.format("passlify-mark.svg")))
write("ic_passlify_mark_white.xml", convert(f"{BRAND}/passlify-mark-white.svg", 96, viewbox=MARK_BOX,
      comment=SRC.format("passlify-mark-white.svg") + " For colour grounds."))
write("ic_passlify_logo.xml", convert(f"{BRAND}/passlify-logo-dark-tight.svg", 28 * 632 / 142, 28,
      comment=SRC.format("passlify-logo-dark-tight.svg") + " Tight lockup for dark grounds."))

# Adaptive icon foreground: 108dp canvas, 66dp safe circle. The mark is wide, so size it by its
# half-diagonal: 56dp wide keeps every corner inside the circle with a little air.
s = 56 / MARK_BOX[2]
cx = MARK_BOX[0] + MARK_BOX[2] / 2
cy = MARK_BOX[1] + MARK_BOX[3] / 2
wrap = [("translate", [54, 54]), ("scale", [s]), ("translate", [-cx, -cy])]
write("ic_launcher_foreground.xml", convert(f"{BRAND}/passlify-mark.svg", 108, 108, viewbox=[0, 0, 108, 108],
      wrap=wrap, comment=SRC.format("passlify-mark.svg") + " Adaptive-icon foreground, sized for the 66dp safe zone."))

# Themed (monochrome) icon: the launcher tints by alpha alone, so a filled ticket would swallow the
# face. Outline the ticket instead, and pull the speed lines back so they don't touch the outline.
def mono(attrs, i):
    a = dict(attrs)
    if i <= 2:   # speed lines
        a["d"] = a["d"].replace("-112 ", "-119 ")
        a["fill"] = "#FFFFFF"
    elif i == 3:  # ticket body
        a["fill"] = "none"; a["stroke"] = "#FFFFFF"; a["stroke-width"] = "10"; a["stroke-linejoin"] = "round"
    else:
        for k in ("fill", "stroke"):
            if a.get(k) not in (None, "none"):
                a[k] = "#FFFFFF"
    return a
write("ic_launcher_monochrome.xml", convert(f"{BRAND}/passlify-mark.svg", 108, 108, viewbox=[0, 0, 108, 108],
      wrap=wrap, style=mono, comment=SRC.format("passlify-mark.svg") + " Themed-icon layer: outlined ticket, single colour."))
