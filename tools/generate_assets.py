#!/usr/bin/env python3
"""Regenerate the original Stellar Remote textures, models and sound effects."""
import io
import json
import math
from pathlib import Path
import random
import subprocess
import wave

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources"
ASSETS = ROOT / "assets/stellar_remote"
DATA = ROOT / "data/stellar_remote"
FACES = ("north", "south", "west", "east", "up", "down")


def dump(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def png(path, image):
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


def plate():
    rng = random.Random(1601)
    image = Image.new("RGBA", (64, 64))
    for y in range(64):
        for x in range(64):
            grain = rng.randint(-7, 7) + (4 if y % 4 == 0 else 0)
            edge = max(0, 9 - min(x, 63 - x, y, 63 - y))
            image.putpixel((x, y), (25 + grain + 5 * edge, 23 + grain + 4 * edge, 39 + grain + 7 * edge, 255))
    draw = ImageDraw.Draw(image)
    draw.polygon([(3, 10), (11, 3), (53, 3), (60, 10), (60, 53), (53, 60), (11, 60), (3, 53)],
                 outline=(115, 99, 147), width=2)
    draw.line([(7, 18), (14, 11), (23, 11), (28, 17), (37, 17), (42, 11), (51, 11), (56, 17)],
              fill=(107, 73, 156), width=2)
    for x in (11, 20, 43, 52):
        draw.line([(x, 43), (x, 53), (x + 3, 56)], fill=(103, 91, 137), width=2)
        draw.point((x, 49), fill=(214, 171, 246))
    for x, y in ((9, 8), (54, 8), (9, 54), (54, 54)):
        draw.rectangle((x, y, x + 3, y + 3), fill=(128, 117, 153), outline=(24, 21, 33))
        draw.point((x + 1, y + 1), fill=(210, 204, 229))
    draw.line([(26, 29), (32, 24), (38, 29), (38, 38), (32, 44), (26, 38), (26, 29)],
              fill=(118, 79, 159), width=2)
    draw.line([(28, 35), (36, 35)], fill=(172, 119, 239), width=2)
    return image


def metal():
    rng = random.Random(51)
    image = Image.new("RGBA", (32, 32))
    for y in range(32):
        for x in range(32):
            grit = rng.randint(-5, 6)
            bevel = 98 if min(x, 31 - x, y, 31 - y) < 2 else 35 if x in (3, 28) else 12
            image.putpixel((x, y), (31 + bevel + grit, 26 + bevel + grit, 46 + bevel + grit, 255))
    return image


def luminous_texture():
    result = Image.new("RGBA", (32, 32 * 16))
    for frame in range(16):
        for y in range(32):
            for x in range(32):
                distance = math.hypot((x - 15.5) / 18, (y - 15.5) / 20)
                wave = 0.5 + 0.5 * math.sin(x * 0.37 - y * 0.26 - frame * math.tau / 16)
                pulse = 0.5 + 0.5 * math.cos(frame * math.tau / 16)
                band = max(0, min(1, (1 - distance) * 0.72 + wave * 0.38 + pulse * 0.19))
                rgb = (int(130 + band * 125), int(60 + band * 187), int(224 + band * 31), 255)
                result.putpixel((x, y + frame * 32), rgb)
    path = ASSETS / "textures/item/lumen.png"
    png(path, result)
    dump(path.with_suffix(".png.mcmeta"), {"animation": {"frametime": 2, "interpolate": True}})


def cuboid(bounds, texture, *, rotation=None):
    value = {"from": list(bounds[:3]), "to": list(bounds[3:]),
             "faces": {face: {"texture": f"#{texture}", "uv": [0, 0, 16, 16]} for face in FACES}}
    if rotation:
        value["rotation"] = dict(zip(("origin", "axis", "angle"), rotation))
    return value


def item_models():
    out = ASSETS / "models/item"
    display = {
        "gui": {"rotation": [20, 30, -28], "translation": [0, 0, 0], "scale": [1.01, 1.01, 1.01]},
        "ground": {"translation": [0, 3, 0], "scale": [0.65, 0.65, 0.65]},
        "fixed": {"rotation": [0, 180, 0], "scale": [1, 1, 1]},
        "firstperson_righthand": {"rotation": [0, -31, 16], "translation": [1, 0, 1.0], "scale": [0.68, 0.68, 0.68]},
        "firstperson_lefthand": {"rotation": [0, 31, -16], "translation": [1, 0, 1.0], "scale": [0.68, 0.68, 0.68]},
        "thirdperson_righthand": {"rotation": [65, 0, 0], "translation": [0, 2.5, 0], "scale": [0.62, 0.62, 0.62]},
        "thirdperson_lefthand": {"rotation": [65, 0, 0], "translation": [0, 2.5, 0], "scale": [0.62, 0.62, 0.62]},
    }
    dump(out / "remote.json", {"parent": "builtin/entity", "textures": {"particle": "stellar_remote:item/plate"},
                              "gui_light": "front", "display": display})
    textures = {name: "stellar_remote:item/" + name for name in ("metal", "plate", "lumen")}
    body = [
        cuboid((4.6, 1.4, 6.05, 11.4, 8.7, 9.95), "plate"),
        cuboid((5.15, 2.2, 5.65, 10.85, 8.6, 10.35), "plate"),
        cuboid((5.45, 0.75, 6.35, 10.55, 2.6, 9.65), "metal"),
        cuboid((4.1, 3, 6.4, 5.1, 12.3, 9.6), "metal"),
        cuboid((10.9, 3, 6.4, 11.9, 12.3, 9.6), "metal"),
        cuboid((5.0, 11.65, 6.5, 6.05, 14.45, 9.5), "metal", rotation=([5.0, 11.65, 8], "z", -22.5)),
        cuboid((9.95, 11.65, 6.5, 11.0, 14.45, 9.5), "metal", rotation=([11.0, 11.65, 8], "z", 22.5)),
        cuboid((5.4, 7.65, 6.35, 10.6, 8.85, 9.65), "metal"),
        cuboid((6.3, 4.65, 10.32, 9.7, 6.1, 10.7), "metal"),
    ]
    lights = [
        cuboid((6.6, 5.02, 10.7, 9.4, 5.67, 10.82), "lumen"),
        cuboid((6.6, 5.02, 5.5, 9.4, 5.67, 5.65), "lumen"),
        cuboid((4.16, 7.9, 9.62, 4.88, 11.52, 9.69), "lumen"),
        cuboid((11.12, 7.9, 9.62, 11.84, 11.52, 9.69), "lumen"),
        cuboid((4.16, 7.9, 6.31, 4.88, 11.52, 6.38), "lumen"),
        cuboid((11.12, 7.9, 6.31, 11.84, 11.52, 6.38), "lumen"),
    ]
    core = [
        cuboid((6.75, 9.47, 6.75, 9.25, 12.0, 9.25), "lumen", rotation=([8, 10.72, 8], "z", 45)),
        cuboid((7.25, 9.98, 6.35, 8.75, 11.5, 9.65), "lumen", rotation=([8, 10.72, 8], "y", 45)),
    ]
    for name, elements in (("body", body), ("lights", lights), ("core", core)):
        dump(out / f"remote_{name}.json", {"textures": {"particle": textures["plate"], **textures},
                                          "elements": elements})


def stone(kind, colors):
    rng = random.Random(kind * 203 + 7)
    image = Image.new("RGBA", (32, 32))
    cells = [(rng.uniform(-5, 37), rng.uniform(-5, 37), rng.uniform(-1, 1)) for _ in range(24)]
    for y in range(32):
        for x in range(32):
            distance = sorted((((x-a)**2 + (y-b)**2, h) for a,b,h in cells))
            edge = max(0, 1 - (math.sqrt(distance[1][0]) - math.sqrt(distance[0][0])) * 0.65)
            grit = rng.randint(-10, 10) + int(distance[0][1] * 19)
            glow = edge**4 * (0.45 if kind == 3 else 0.13)
            rgb = tuple(max(0, min(255, int(low + grit + glow * (high - low)))) for low, high in zip(*colors))
            image.putpixel((x, y), (*rgb, 255))
    draw = ImageDraw.Draw(image)
    if kind == 3:
        line = [(0, 8), (8, 12), (13, 9), (19, 16), (20, 22), (26, 24), (29, 29), (32, 30)]
        draw.line(line, fill=(93, 24, 162), width=6)
        draw.line(line, fill=(173, 92, 255), width=3)
        draw.line(line, fill=(235, 182, 255), width=1)
        draw.line([(11, 10), (9, 4), (13, 0)], fill=(162, 85, 237), width=1)
        draw.line([(20, 20), (12, 23), (9, 28), (1, 31)], fill=(196, 128, 255), width=1)
    return image


def block_assets():
    colors = {
        "umbral_stone": ((24, 21, 32), (100, 84, 127)),
        "pale_stone": ((174, 170, 192), (248, 238, 255)),
        "violet_stone": ((82, 43, 125), (220, 133, 255)),
        "fracture": ((29, 21, 52), (219, 114, 255)),
        "spire": ((112, 65, 170), (246, 212, 255)),
    }
    for i, (name, palette) in enumerate(colors.items()):
        texture = "stellar_remote:block/" + name
        model = "stellar_remote:block/" + name
        png(ASSETS / f"textures/block/{name}.png", stone(i, palette))
        dump(ASSETS / f"blockstates/{name}.json", {"variants": {"": {"model": model}}})
        if name == "spire":
            shape = [cuboid((3, 0, 3, 13, 11, 13), "all", rotation=([8, 0, 8], "y", 45)),
                     cuboid((4.5, 11, 4.5, 11.5, 14.5, 11.5), "all", rotation=([8, 11, 8], "y", 45)),
                     cuboid((6, 14.5, 6, 10, 16, 10), "all", rotation=([8, 14.5, 8], "y", 45))]
            dump(ASSETS / f"models/block/{name}.json", {"textures": {"particle": texture, "all": texture},
                 "elements": shape})
        else:
            dump(ASSETS / f"models/block/{name}.json", {"parent": "minecraft:block/cube_all", "textures": {"all": texture}})
        dump(ASSETS / f"models/item/{name}.json", {"parent": model})
        dump(DATA / f"loot_tables/blocks/{name}.json", {
            "type": "minecraft:block", "pools": [{"rolls": 1,
                "conditions": [{"condition": "minecraft:survives_explosion"}],
                "entries": [{"type": "minecraft:item", "name": f"stellar_remote:{name}"}]}]
        })
    dump(DATA / "tags/blocks/crater_replaceable.json", {"replace": False, "values": ["minecraft:" + name for name in (
        "stone", "deepslate", "tuff", "calcite", "andesite", "diorite", "granite", "dirt", "coarse_dirt",
        "grass_block", "podzol", "mycelium", "rooted_dirt", "moss_block", "clay", "sandstone", "red_sandstone",
        "terracotta", "netherrack", "basalt", "blackstone", "end_stone", "dripstone_block", "mud"
    )]})
    for key in ("pickaxe",):
        dump(ROOT / f"data/minecraft/tags/blocks/mineable/{key}.json",
             {"replace": False, "values": [f"stellar_remote:{name}" for name in colors]})


def icon():
    image = Image.new("RGBA", (128, 128), (12, 8, 25, 255))
    rng = random.Random(45)
    draw = ImageDraw.Draw(image)
    for _ in range(110):
        x, y = rng.randrange(128), rng.randrange(128)
        shade = rng.randint(55, 135)
        draw.point((x, y), (shade, shade - 13, min(255, shade + 45), 255))
    for i in range(4):
        draw.ellipse((18 + 5*i, 18 + 8*i, 110 - 5*i, 110 - 8*i), outline=(60+i*26, 30+i*12, 110+i*34), width=2)
    draw.polygon([(64, 20), (72, 54), (108, 64), (73, 72), (64, 108), (55, 73), (20, 64), (54, 55)],
                 fill=(170, 95, 255))
    draw.polygon([(64, 33), (69, 58), (93, 64), (69, 69), (64, 95), (59, 70), (33, 64), (59, 58)],
                 fill=(248, 228, 255))
    png(ASSETS / "icon.png", image)


RATE = 32000


def sound_bank():
    rng = np.random.default_rng(7443)
    durations = {"activate": 0.82, "charge": 2.62, "space": 15.2, "transit": 3.05,
                 "star": 2.35, "beam": 3.9, "residual": 4.9}
    for name, duration in durations.items():
        t = np.arange(round(duration * RATE)) / RATE
        sine = lambda f: np.sin(math.tau * f)
        white = rng.normal(0, 1, t.size)
        spectrum = np.fft.rfft(white)
        frequencies = np.fft.rfftfreq(t.size, 1.0 / RATE)
        dark = np.fft.irfft(spectrum / (1 + (frequencies / 420)**1.4), t.size)
        airy = np.fft.irfft(spectrum * (frequencies / (90 + frequencies)) /
                            (1 + (frequencies / 2400)**1.6), t.size)
        u = t / duration
        if name == "activate":
            body = .54 * sine(493*t + 149*t*t) * np.exp(-5*t) + .42 * sine(739*t) * np.exp(-6*t)
            body += .18 * airy * np.exp(-60*t) + .23 * sine(172*t) * np.exp(-15*t)
        elif name == "charge":
            body = (sine(45*t + 16*t*t) * .34 + sine(90*t + 32*t*t + .13*sine(3.2*t)) * .2)
            body += .28 * airy + .16 * sine(185*t + 31*t*t)
            body *= u**.62 * np.sin(math.pi*u)**.38 * (.73 + .27*sine(3.4*t + 3.8*t*t))
        elif name == "space":
            body = .30*sine(38*t + .19*sine(.28*t)) + .24*sine(57.1*t + .17*sine(.42*t))
            body += .15*sine(92.1*t + .08*sine(.36*t)) + .12*sine(138.5*t) + .48*dark
            body *= (.51 + .49*np.sin(math.pi*u)**.31) * (.83 + .17*sine(.36*t))
        elif name == "transit":
            body = (.56*airy + .40*sine(48*t + 31*t*t) + .22*sine(106*t + 48*t*t))
            body *= np.sin(math.pi*u)**1.8 * (0.76 + .24*sine(0.7*t + 1.4*t*t))
        elif name == "star":
            body = sum(.25*sine(f*t + .017*sine(2.6*t))*np.exp(-1.6*t) for f in (293.66, 440., 587.33, 880.))
            body += .16*sine(1174.66*t)*np.exp(-5.4*t) + .14*airy*np.exp(-3.3*t)
        elif name == "beam":
            body = (.62*dark + .41*airy) * np.exp(-2.2*t) + .50*sine(58*t - 3.7*t*t)*np.exp(-1.37*t)
            body += .25*sine(107*t + .65*sine(34*t))*np.exp(-2.7*t)
            body += .36*sine(34*t)*np.exp(-.8*t)
        else:
            body = .23*sine(58*t + .13*sine(.67*t))*np.exp(-.58*t) + .29*dark*np.exp(-.91*t)
            for hit in (.18, .66, 1.38, 2.64, 3.89):
                elapsed = np.maximum(0, t-hit)
                body += (.25*airy + .19*sine(390*elapsed)) * (t > hit) * np.exp(-18*elapsed) * (1-u)

        envelope = np.minimum(1, t / (0.014 if name == "beam" else .053)) * np.minimum(1, (duration-t) / .16)
        body *= envelope
        body *= (0.70 if name == "beam" else 0.50) / max(0.001, np.max(np.abs(body)))
        pcm = np.clip(body * 32767, -32767, 32767).astype("<i2")
        stream = io.BytesIO()
        with wave.open(stream, "wb") as file:
            file.setparams((1, 2, RATE, 0, "NONE", "not compressed"))
            file.writeframes(pcm.tobytes())
        target = ASSETS / "sounds" / f"{name}.ogg"
        target.parent.mkdir(parents=True, exist_ok=True)
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "wav", "-i", "pipe:0",
                        "-c:a", "libvorbis", "-q:a", "5", str(target)], input=stream.getvalue(), check=True)
    dump(ASSETS / "sounds.json", {
        name: {"subtitle": f"subtitles.stellar_remote.{name}", "sounds": [
            {"name": f"stellar_remote:{name}", "attenuation_distance": 192}]}
        for name in durations
    })


def main():
    png(ASSETS / "textures/item/plate.png", plate())
    png(ASSETS / "textures/item/metal.png", metal())
    luminous_texture()
    item_models()
    block_assets()
    icon()
    sound_bank()


if __name__ == "__main__":
    main()
