"""Generate the extra rename-based handset models and their matching GUI frames."""
from copy import deepcopy
import json
from pathlib import Path
import subprocess

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/vaporworks"
CATALOG = ROOT / "src/clientOnly/resources/assets/vaporworks/client_catalog.json"
SHELLS = ASSETS / "textures/gui/phone"

PHONES = (
    ("handset_008", "iPhone Duo", "handset_001", 0xB7B6C9, 37, 33, "side"),
    ("handset_009", "Samsung Galaxy Z Flip", "handset_002", 0x9683BB, 25, 16, "cross"),
    ("handset_010", "Samsung Galaxy Z Fold", "handset_002", 0x8594A7, 22, 16, "side"),
    ("handset_011", "OPPO Find X", "handset_007", 0x6D9B86, 31, 27, ""),
    ("handset_012", "HONOR Magic", "handset_006", 0xC6A165, 30, 25, ""),
    ("handset_013", "iPhone 13", "handset_001", 0x416B85, 32, 28, ""),
)


def load(path):
    return json.loads(path.read_text())


def save(path, data):
    path.write_text(json.dumps(data, separators=(",", ":"), ensure_ascii=False) + "\n")


def box(model, reference, name, start, end, texture=None):
    element = deepcopy(model[reference])
    element.update(name=name, **{"from": start, "to": end})
    if texture:
        for face in element["faces"].values():
            face["texture"] = texture
    return element


def front_surface(element, uv, texture="#display"):
    element["faces"] = {"north": {"uv": uv, "texture": texture}}


def handset_models(device, source, color, hinge):
    models = ASSETS / "models/item"
    model = load(models / f"{source}.json")
    elements = model["elements"]
    if hinge == "side":
        elements.extend((
            box(elements, 0, "rear folded panel", [3.4, -.2, 9], [12.6, 16.2, 10.15]),
            box(elements, 0, "vertical hinge", [2.85, -.16, 7], [3.55, 16.16, 10.1]),
        ))
        for element in elements[4:-2]:
            element["from"][2] += 1.05
            element["to"][2] += 1.05
        if device == "handset_008":
            body, glass, display = elements[:3]
            rear, pivot = elements[-2:]
            elements[:] = [
                body, glass, display,
                box(elements, 3, "outer selfie camera", [4.41, 14.8, 6.55], [4.79, 15.18, 6.57]),
                rear, pivot,
                box(elements, 0, "rear camera bar", [4.05, 12.8, 10.12], [11.95, 15.4, 10.60]),
                box(elements, 5, "rear wide lens", [4.75, 13.12, 10.59], [6.35, 15.12, 10.86]),
                box(elements, 5, "rear ultra-wide lens", [7.02, 13.12, 10.59], [8.62, 15.12, 10.86]),
            ]
            for part in elements:
                for side in ("from", "to"):
                    part[side][0] = 8 + (part[side][0] - 8) * 1.15
                    part[side][1] = 8 + (part[side][1] - 8) * .8
    elif hinge == "cross":
        elements[:] = [
            box(elements, 0, "lower folded half", [3.7, 3.8, 7.6], [12.3, 12.2, 8.8]),
            box(elements, 0, "upper folded half", [3.7, 3.8, 6.3], [12.3, 12.2, 7.48]),
            box(elements, 0, "horizontal hinge", [3.65, 3.55, 6.55], [12.35, 4.05, 8.55]),
            box(elements, 4, "cover glass", [4.03, 4.2, 6.14], [11.97, 11.85, 6.32]),
            box(elements, 2, "single outer display", [4.27, 5.76, 6.09], [11.73, 11.63, 6.17]),
            box(elements, 5, "wide camera", [4.57, 4.49, 5.97], [5.57, 5.49, 6.15]),
            box(elements, 5, "ultra-wide camera", [5.91, 4.49, 5.97], [6.91, 5.49, 6.15]),
        ]
    elif device == "handset_011":
        for part in elements[4:]:
            for side in ("from", "to"):
                part[side][0] = 8 + .83 * (part[side][0] - 8)
                part[side][1] -= .55
    elif device == "handset_013":
        elements[3:] = [
            box(elements, 0, "colour matched dual camera island", [3.95, 11.4, 9.05], [8.05, 15.45, 9.52]),
            box(elements, 5, "upper lens", [4.45, 13.64, 9.52], [5.8, 14.99, 9.75]),
            box(elements, 5, "lower lens", [6.16, 11.9, 9.52], [7.51, 13.25, 9.75]),
            box(elements, 3, "Face ID notch", [6.45, 15.05, 6.55], [9.55, 15.8, 6.57]),
        ]
    elif device == "handset_012":
        for part in elements[4:]:
            for side in ("from", "to"):
                part[side][0] += 1.55
        elements[4]["name"] = "centered camera island"

    if device in {"handset_011", "handset_012"}:
        model["textures"]["display"] = "vaporworks:item/neutral/handset_screen_off"
        glass, display = elements[1:3]
        front_surface(glass, [0, 0, 16, 16])
        front_surface(display, [0, 0, 16, 16])
    elif device in {"handset_008", "handset_009", "handset_010", "handset_013"}:
        # The inherited display image includes a colored island and cannot be
        # reused across different camera and notch positions.
        model["textures"]["display"] = "vaporworks:item/neutral/handset_screen_off"
        model["textures"]["camera"] = "vaporworks:item/neutral/handset_009_cover"
        glass, display = elements[3:5] if hinge == "cross" else elements[1:3]
        front_surface(glass, [3, 0, 4, 1])
        front_surface(display, [0, 0, 16, 16])
        if device in {"handset_008", "handset_010", "handset_013"}:
            camera = elements[-1] if device == "handset_013" else elements[3]
            front_surface(camera, [3, 0, 4, 1], "#camera")
        if hinge == "cross":
            for lens in elements[-2:]:
                front_surface(lens, [5, 1, 7, 3], "#camera")

    case = load(models / f"{source}_case.json")
    if hinge == "side":
        for part in case["elements"]:
            part["from"][2] += 1 if part["name"].startswith("back ") else 0
            part["to"][2] += 1
            if device == "handset_008":
                for side in ("from", "to"):
                    part[side][0] = 8 + (part[side][0] - 8) * 1.15
                    part[side][1] = 8 + (part[side][1] - 8) * .8
    if hinge == "cross":
        case["elements"] = [
            box(elements, 0, "case back", [3.63, 3.7, 8.8], [12.37, 12.3, 8.95]),
            box(elements, 0, "case left rail", [3.48, 3.7, 6.25], [3.7, 12.3, 8.9]),
            box(elements, 0, "case right rail", [12.3, 3.7, 6.25], [12.52, 12.3, 8.9]),
        ]
        for part in case["elements"]:
            for face in part["faces"].values():
                face["texture"] = "#all"
    if device in {"handset_008", "handset_009", "handset_013"}:
        for pose, transform in model["display"].items():
            if pose.startswith(("firstperson", "thirdperson")):
                transform["scale"] = [round(n * .74, 3) for n in transform["scale"]]
    cased = deepcopy(model)
    for part in deepcopy(case["elements"]):
        for face in part["faces"].values():
            face["tintindex"] = 1
        cased["elements"].append(part)
    for suffix, data in (("", model), ("_case", case), ("_cased", cased)):
        save(models / f"{device}{suffix}.json", data)
    item = load(ASSETS / "items" / f"{source}.json")

    def update_models(value):
        if isinstance(value, list):
            for child in value:
                update_models(child)
        if isinstance(value, dict):
            if value.get("type") == "minecraft:model":
                suffix = "_cased" if value["model"].endswith("_cased") else ""
                value["model"] = f"vaporworks:item/{device}{suffix}"
                value["tints"][0]["default"] = color
            else:
                for child in value.values():
                    update_models(child)

    update_models(item)
    save(ASSETS / "items" / f"{device}.json", item)


def draw_shell(device, color, outer_radius, screen_radius, hinge):
    # The glass starts at (6,6). The frame covers an extra pixel to avoid
    # compositing two antialiased edges over a transparent game background.
    color = f"#{color:06x}"
    svg = f"""<svg xmlns="http://www.w3.org/2000/svg" width="1488" height="2712" viewBox="0 0 248 452">
<defs><mask id="ring" maskUnits="userSpaceOnUse" x="0" y="0" width="248" height="452">
<rect x="2" y="2" width="244" height="448" rx="{outer_radius}" fill="white"/>
<rect x="7" y="7" width="234" height="438" rx="{screen_radius - 1}" fill="black"/>
</mask></defs>
<rect width="248" height="452" fill="#090b10" mask="url(#ring)"/>
<rect x="2.5" y="2.5" width="243" height="447" rx="{outer_radius}" fill="none" stroke="{color}"/>
"""
    if hinge == "side":
        svg += f'<rect x="0" y="42" width="5" height="368" rx="2" fill="{color}"/>'
    elif hinge == "cross":
        svg += f'<path d="M0 223h7v6H0zm241 0h7v6h-7z" fill="{color}"/>'
    if device in {"handset_001", "handset_013"}:
        for y, height in ((78, 18), (115, 27), (153, 27)):
            svg += f'<rect x="0" y="{y}" width="2" height="{height}" rx="1" fill="{color}"/>'
    svg += f'<rect x="245" y="121" width="3" height="41" rx="1" fill="{color}"/></svg>'
    output = SHELLS / f"shell_{device}.png"
    subprocess.run(["rsvg-convert", "-o", str(output)], input=svg.encode(), check=True)
    overlay = svg[svg.index('<rect x="2.5"'):].replace(color, "#ffffff")
    trim = SHELLS / f"trim_{device}.png"
    subprocess.run(["rsvg-convert", "-o", str(trim)], input=(svg.split("<defs>")[0] + overlay).encode(), check=True)
    trim.with_suffix(".png.mcmeta").write_text('{"texture":{"blur":true,"clamp":true}}')
    output.with_suffix(".png.mcmeta").write_text('{"texture":{"blur":true,"clamp":true}}')


def main():
    catalog = load(CATALOG)
    entries = [entry for entry in catalog["models"] if entry["id"] not in {p[0] for p in PHONES}]
    for device, label, source, color, outer, inner, hinge in PHONES:
        entries.append(dict(id=device, label=label, alias=device, kind="phone", min=0, max=0, watts=0))
        handset_models(device, source, color, hinge)
        draw_shell(device, color, outer, inner, hinge)
    catalog["models"] = entries
    save(CATALOG, catalog)
    for path in sorted((ASSETS / "items").glob("phone_case_*.json")):
        item = load(path)
        cases = item["model"]["cases"]
        for device, *_ in PHONES:
            if not any(case["when"] == device for case in cases):
                model = deepcopy(item["model"]["fallback"])
                model["model"] = f"vaporworks:item/{device}_case"
                cases.append(dict(when=device, model=model))
        path.write_text(json.dumps(item, indent=2, ensure_ascii=False) + "\n")
    for language in ("ru_ru", "en_us"):
        path = ASSETS / "lang" / f"{language}.json"
        names = load(path)
        for device, label, *_ in PHONES:
            names[f"item.vaporworks.{device}"] = label
        save(path, names)
    draw_shell("handset_001", 0xB6A99B, 37, 33, "")


if __name__ == "__main__":
    main()
