#!/usr/bin/env python3
"""Generate the original phone and monitor props bundled with both Fabric targets."""
import json
from pathlib import Path

from PIL import Image, ImageDraw

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/vaporworks"
COLORS = {
    "ivory": "#b7ad8e",
    "gray": "#444e52",
    "dark": "#252d31",
    "black": "#11151a",
    "glass": "#070a0d",
    "lcd": "#778663",
    "brass": "#bb8544",
    "key": "#879093",
    "light_key": "#a4987d",
    "indicator": "#72aa83",
}
FACES = ("north", "south", "east", "west", "up", "down")
DISPLAY = {
    "gui": {"rotation": [14, 152, 0], "scale": [0.86, 0.86, 0.86]},
    "fixed": {"translation": [0, 0, -7], "scale": [1.25, 1.25, 1.25]},
    "ground": {"scale": [0.45, 0.45, 0.45], "translation": [0, 3, 0]},
}
for side, direction in (("right", 1), ("left", -1)):
    DISPLAY[f"firstperson_{side}hand"] = {
        "rotation": [12, direction * 160, 0], "translation": [1, 2, 0],
        "scale": [0.63, 0.63, 0.63],
    }
    DISPLAY[f"thirdperson_{side}hand"] = {
        "rotation": [0, direction * 180, 0], "translation": [0, 3, 0],
        "scale": [0.58, 0.58, 0.58],
    }


def box(start, end, material):
    index = tuple(COLORS).index(material)
    x, y = 4 * (index % 4), 4 * (index // 4)
    return {"from": start, "to": end,
            "faces": {face: {"texture": "#surface", "uv": [x + 1, y + 1, x + 3, y + 3]}
                      for face in FACES}}


def keypad(x, y, width, height, z, material):
    return [box([x + col * width, y + row * height, z],
                [x + (col + 0.77) * width, y + (row + 0.72) * height, z + 0.25], material)
            for col in range(3) for row in range(4)]


def rotary_phone(body, handset, trim):
    dial = [
        box([5, 3, 4.75], [11, 9, 5.1], trim),
        box([6, 2.5, 4.75], [10, 9.5, 5.1], trim),
        box([4.5, 4, 4.75], [11.5, 8, 5.1], trim),
        box([7.3, 5.3, 4.5], [8.7, 6.7, 4.75], "dark"),
    ]
    # The inserts sit on top of the stepped dial ring.
    for x, y in ((6.4, 8.0), (8, 8.4), (9.6, 8.0), (10.1, 6.5),
                 (9.9, 4.8), (8.8, 3.8), (7.2, 3.8), (6, 4.7), (5.7, 6.5)):
        dial.append(box([x - 0.38, y - 0.38, 4.48], [x + 0.38, y + 0.38, 4.75], "black"))
    # Give each piece of the rim a different depth so the front faces never overlap.
    dial[1]["from"][2] = 4.70
    dial[2]["from"][2] = 4.65
    return [
        box([2, 1.5, 5.1], [14, 11.5, 10.3], body),
        box([2.4, 10, 5.7], [13.6, 12.2, 9.5], trim),
        box([2.3, 11, 4.6], [5.2, 14.1, 9.2], handset),
        box([5.2, 12.1, 5.7], [10.8, 14.1, 8.3], handset),
        box([10.8, 11, 4.6], [13.7, 14.1, 9.2], handset),
        *dial,
    ]


def monitor(old, keyboard):
    base = 4 if keyboard else 2.5
    material = "ivory" if old else "dark"
    if old:
        parts = [
            box([2, base, 5], [14, base + 10, 11.5], material),
            box([3.25, base + 1, 4.7], [12.75, base + 9.1, 5], "gray"),
            box([4, base + 1.65, 4.45], [12, base + 8.4, 4.7], "glass"),
            box([3, base + 1, 11.5], [13, base + 9, 13], material),
            box([11.6, base + 0.35, 4.8], [12.4, base + 0.73, 5], "indicator"),
        ]
    else:
        parts = [
            box([0.6, base + 2, 6], [15.4, base + 10.6, 8.4], material),
            box([1.3, base + 2.65, 5.8], [14.7, base + 10, 6], "glass"),
            box([7.15, base + 0.6, 6.75], [8.85, base + 2, 8.5], "gray"),
            box([4.9, base, 5.25], [11.1, base + 0.6, 10.25], material),
            box([13.3, base + 2.18, 5.8], [14.0, base + 2.43, 6], "indicator"),
        ]
    if keyboard:
        parts.append(box([1.8, 0.8, 0.6], [14.2, 1.6, 4.9], material))
        for row in range(3):
            for col in range(11):
                x, z = 2.35 + col * 1.03, 1.16 + row * 1.05
                parts.append(box([x, 1.6, z], [x + 0.76, 1.78, z + 0.73],
                                 "light_key" if old else "key"))
    return parts


def main():
    atlas = Image.new("RGB", (16, 16), COLORS["glass"])
    draw = ImageDraw.Draw(atlas)
    for index, color in enumerate(COLORS.values()):
        x, y = 4 * (index % 4), 4 * (index // 4)
        draw.rectangle((x, y, x + 3, y + 3), fill=color)
    atlas.save(ASSETS / "textures/item/neutral/furniture_devices.png")

    devices = {
        "phone": [
            box([2, 1.5, 5.5], [14, 14.5, 10.5], "ivory"),
            box([2.6, 2.4, 4.8], [6.2, 13.6, 5.5], "gray"),
            box([2.7, 2.6, 4.1], [6.1, 5.65, 5.0], "dark"),
            box([3.5, 5.65, 4.2], [5.3, 10.35, 4.8], "dark"),
            box([2.7, 10.35, 4.1], [6.1, 13.4, 5.0], "dark"),
            box([7, 10.7, 5.22], [13, 13, 5.5], "dark"),
            box([7.45, 11.1, 5.05], [12.55, 12.6, 5.22], "lcd"),
            *keypad(7.2, 3.5, 1.9, 1.63, 5.25, "key"),
        ],
        "old_phone": rotary_phone("gray", "dark", "key"),
        "antique_phone": rotary_phone("dark", "brass", "brass"),
        "cellphone": [
            box([5.0, 1.0, 5.6], [11.0, 13.25, 9.9], "gray"),
            box([5.45, 1.4, 5.1], [10.55, 12.8, 5.6], "dark"),
            box([5.5, 12.8, 6.0], [7.1, 15.7, 7.75], "black"),
            box([6.05, 10.65, 4.9], [9.95, 10.95, 5.1], "black"),
            box([6.05, 11.3, 4.9], [9.95, 11.6, 5.1], "black"),
            box([5.9, 7.75, 4.8], [10.1, 10.25, 5.1], "black"),
            box([6.3, 8.15, 4.6], [9.7, 9.85, 4.8], "lcd"),
            *keypad(6.0, 2.3, 1.43, 1.19, 4.85, "key"),
        ],
        "monitor": monitor(False, False),
        "monitor_with_keyboard": monitor(False, True),
        "monitor_old": monitor(True, False),
        "monitor_old_with_keyboard": monitor(True, True),
    }
    texture = "vaporworks:item/neutral/furniture_devices"
    for name, parts in devices.items():
        model = {
            "textures": {"surface": texture, "particle": texture},
            "elements": parts,
            "display": DISPLAY,
        }
        (ASSETS / f"models/item/furniture_{name}.json").write_text(
            json.dumps(model, separators=(",", ":")) + "\n")
        definition = {"model": {"type": "minecraft:model", "model": f"vaporworks:item/furniture_{name}"}}
        (ASSETS / f"items/furniture_{name}.json").write_text(json.dumps(definition, indent=2) + "\n")


if __name__ == "__main__":
    main()
