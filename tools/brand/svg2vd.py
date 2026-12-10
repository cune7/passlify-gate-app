"""Minimal SVG -> Android VectorDrawable converter for the Passlify brand SVGs.

Handles exactly what the brand masters use: viewBox, nested <g transform="translate/rotate/scale">,
<path> with solid fill, url(#linearGradient) fill (objectBoundingBox units), stroke + caps/joins.
Each transform op becomes its own nested <group>, so the result is exact rather than approximated.
"""
import re
import sys
import xml.etree.ElementTree as ET

NS = "{http://www.w3.org/2000/svg}"
TOKEN = re.compile(r"[MmLlHhVvCcSsQqTtAaZz]|-?(?:\d+\.?\d*|\.\d+)(?:[eE][-+]?\d+)?")


def path_bbox(d):
    """Rough bbox over end and control points — enough to place an objectBoundingBox gradient."""
    toks = TOKEN.findall(d)
    xs, ys = [], []
    i, cmd, cx, cy, sx, sy = 0, None, 0.0, 0.0, 0.0, 0.0
    argc = dict(M=2, L=2, H=1, V=1, C=6, S=4, Q=4, T=2, A=7, Z=0)
    while i < len(toks):
        t = toks[i]
        if t.isalpha():
            cmd = t
            i += 1
            if cmd in "Zz":
                cx, cy = sx, sy
                continue
        n = argc[cmd.upper()]
        args = [float(v) for v in toks[i:i + n]]
        i += n
        rel = cmd.islower()
        u = cmd.upper()
        if u == "H":
            cx = cx + args[0] if rel else args[0]
        elif u == "V":
            cy = cy + args[0] if rel else args[0]
        elif u == "A":
            nx, ny = args[5], args[6]
            cx, cy = (cx + nx, cy + ny) if rel else (nx, ny)
        else:
            pts = list(zip(args[0::2], args[1::2]))
            for px, py in pts[:-1]:
                xs.append(cx + px if rel else px)
                ys.append(cy + py if rel else py)
            px, py = pts[-1]
            cx, cy = (cx + px, cy + py) if rel else (px, py)
        if u == "M":
            sx, sy = cx, cy
            cmd = "l" if rel else "L"
        xs.append(cx)
        ys.append(cy)
    return min(xs), min(ys), max(xs), max(ys)


def color(c):
    c = c.strip()
    if c.startswith("#") and len(c) == 4:
        c = "#" + "".join(ch * 2 for ch in c[1:])
    return c.upper()


def parse_transform(t):
    ops = []
    for name, args in re.findall(r"(\w+)\(([^)]*)\)", t or ""):
        nums = [float(v) for v in re.split(r"[ ,]+", args.strip()) if v]
        ops.append((name, nums))
    return ops


def fmt(v):
    s = ("%.4f" % v).rstrip("0").rstrip(".")
    return "0" if s in ("-0", "") else s


class Converter:
    def __init__(self, root, style=None):
        self.gradients = {}
        self.style = style or (lambda attrs, ctx: attrs)
        for lg in root.iter(NS + "linearGradient"):
            stops = [(float(s.get("offset")), color(s.get("stop-color"))) for s in lg.findall(NS + "stop")]
            self.gradients[lg.get("id")] = (
                float(lg.get("x1", 0)), float(lg.get("y1", 0)),
                float(lg.get("x2", 1)), float(lg.get("y2", 0)), stops,
            )
        self.index = 0

    def group_open(self, ops, indent):
        out = []
        for name, n in ops:
            if name == "translate":
                tx, ty = n[0], (n[1] if len(n) > 1 else 0)
                if tx == 0 and ty == 0:
                    continue
                out.append(f'{indent}<group android:translateX="{fmt(tx)}" android:translateY="{fmt(ty)}">')
            elif name == "rotate":
                out.append(f'{indent}<group android:rotation="{fmt(n[0])}">')
            elif name == "scale":
                sx = n[0]
                sy = n[1] if len(n) > 1 else sx
                if sx == 1 and sy == 1:
                    continue
                out.append(f'{indent}<group android:scaleX="{fmt(sx)}" android:scaleY="{fmt(sy)}">')
            else:
                raise ValueError(name)
        return out

    def walk(self, el, indent="    "):
        lines = []
        for child in el:
            tag = child.tag.replace(NS, "")
            if tag == "g":
                opened = self.group_open(parse_transform(child.get("transform")), indent)
                lines += opened
                lines += self.walk(child, indent)
                lines += [f"{indent}</group>"] * len(opened)
            elif tag == "path":
                lines += self.path(child, indent)
        return lines

    def path(self, p, indent):
        attrs = dict(p.attrib)
        attrs = self.style(attrs, self.index)
        self.index += 1
        if attrs is None:
            return []
        d = attrs["d"]
        fill = attrs.get("fill", "#000000")
        out = [f'{indent}<path android:pathData="{d}"']
        grad = None
        if fill.startswith("url("):
            grad = self.gradients[fill[5:-1]]
        elif fill != "none":
            out.append(f'{indent}    android:fillColor="{color(fill)}"')
        stroke = attrs.get("stroke")
        if stroke and stroke != "none":
            out.append(f'{indent}    android:strokeColor="{color(stroke)}"')
            out.append(f'{indent}    android:strokeWidth="{attrs.get("stroke-width", "1")}"')
            if "stroke-linecap" in attrs:
                out.append(f'{indent}    android:strokeLineCap="{attrs["stroke-linecap"]}"')
            if "stroke-linejoin" in attrs:
                out.append(f'{indent}    android:strokeLineJoin="{attrs["stroke-linejoin"]}"')
        if grad is None:
            out[-1] += " />"
            return out
        out[-1] += ">"
        x1, y1, x2, y2, stops = grad
        bx0, by0, bx1, by1 = path_bbox(d)
        w, h = bx1 - bx0, by1 - by0
        out += [
            f'{indent}    <aapt:attr name="android:fillColor">',
            f'{indent}        <gradient android:type="linear"',
            f'{indent}            android:startX="{fmt(bx0 + x1 * w)}" android:startY="{fmt(by0 + y1 * h)}"',
            f'{indent}            android:endX="{fmt(bx0 + x2 * w)}" android:endY="{fmt(by0 + y2 * h)}">',
        ]
        for off, c in stops:
            out.append(f'{indent}            <item android:offset="{fmt(off)}" android:color="{c}" />')
        out += [f"{indent}        </gradient>", f"{indent}    </aapt:attr>", f"{indent}</path>"]
        return out


def convert(svg_path, width_dp, height_dp=None, viewbox=None, wrap=None, style=None, comment=None):
    root = ET.parse(svg_path).getroot()
    vb = viewbox or [float(v) for v in root.get("viewBox").split()]
    if height_dp is None:
        height_dp = width_dp * vb[3] / vb[2]
    conv = Converter(root, style)
    body = conv.walk(root, "        ")
    head = [
        '<?xml version="1.0" encoding="utf-8"?>',
    ]
    if comment:
        head.append(f"<!-- {comment} -->")
    head += [
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
        '    xmlns:aapt="http://schemas.android.com/aapt"',
        f'    android:width="{fmt(width_dp)}dp"',
        f'    android:height="{fmt(height_dp)}dp"',
        f'    android:viewportWidth="{fmt(vb[2])}"',
        f'    android:viewportHeight="{fmt(vb[3])}">',
    ]
    inner = body
    if wrap:
        opened = Converter(root).group_open(wrap, "    ")
        inner = opened + inner + ["    </group>"] * len(opened)
    else:
        inner = [f'    <group android:translateX="{fmt(-vb[0])}" android:translateY="{fmt(-vb[1])}">'] + body + ["    </group>"]
    return "\n".join(head + inner + ["</vector>", ""])


if __name__ == "__main__":
    print(convert(sys.argv[1], float(sys.argv[2])))
