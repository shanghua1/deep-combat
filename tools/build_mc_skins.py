"""
Deep Combat Modern 64x64 Minecraft Character Skin Builder
Strictly adheres to MASTER_ACCEPTANCE_STANDARD Module G (Rule 26):
  - Native 64x64 Minecraft voxel resolution (1 pixel = 1 MC pixel, ZERO 256x256 muddy noise)
  - Clean modern MC faces (soft hue-shifted skin ramp, crisp 2x2 eyes with glint, ZERO fake realism/mud)
  - Authentic 3D floating Hat/Overlay hair layer (x=32..63, y=0..15) with layered bangs, side locks & nape volume
  - Minimal clean inner base clothing so all realistic tactical volume comes from true 3D wearable armor/clothing!
"""

from __future__ import annotations

from pathlib import Path
from typing import Dict, List, Tuple

import numpy as np
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
SKIN_DIR = ROOT / "src/main/resources/assets/fieldkit/textures/entity/npc"
PREVIEW_DIR = ROOT / "build/skin_previews"
SKIN_DIR.mkdir(parents=True, exist_ok=True)
PREVIEW_DIR.mkdir(parents=True, exist_ok=True)


def hex_rgba(h: str, a: int = 255) -> Tuple[int, int, int, int]:
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def paint_grid(img: np.ndarray, x0: int, y0: int, rows: List[str], cmap: Dict[str, Tuple[int, int, int, int]]) -> None:
    for dy, row in enumerate(rows):
        for dx, ch in enumerate(row):
            if ch == "." or ch == " ":
                continue
            img[y0 + dy, x0 + dx] = cmap[ch]


def fill_rect(img: np.ndarray, x: int, y: int, w: int, h: int, col: Tuple[int, int, int, int]) -> None:
    img[y:y + h, x:x + w] = col


def build_modern_skin(spec: dict) -> Image.Image:
    """Constructs a crisp, modern 64x64 MC skin with hue-shifted shading and floating Hat-layer hair."""
    img = np.zeros((64, 64, 4), dtype=np.uint8)

    # Color map (clean hue-shifted modern MC palette)
    s0, s1, s2, s3 = [hex_rgba(c) for c in spec["skin"]]   # highlight, base, shadow, blush/mouth
    h0, h1, h2, h3 = [hex_rgba(c) for c in spec["hair"]]   # crown highlight, main, mid-shadow, deep shadow
    e0, e1, e2 = [hex_rgba(c) for c in spec["eye"]]        # dark top iris, mid iris, white glint
    t0, t1, t2 = [hex_rgba(c) for c in spec["shirt"]]      # light, base, shadow
    p0, p1, p2 = [hex_rgba(c) for c in spec["pants"]]      # light, base, shadow
    b0, b1 = [hex_rgba(c) for c in spec["shoes"]]          # top, sole

    cmap = {
        "S": s1, "L": s0, "D": s2, "B": s3,
        "H": h1, "K": h0, "M": h2, "N": h3,
        "E": e0, "I": e1, "W": e2,
        "T": t1, "U": t0, "V": t2,
        "P": p1, "Q": p0, "R": p2,
        "O": b0, "Z": b1,
    }

    # =========================================================================
    # 1. HEAD BASE LAYER (8x8x8 at UV 0,0)
    # =========================================================================
    # Top (8,0, 8x8): smooth hue-shifted crown hair with subtle top sheen
    paint_grid(img, 8, 0, [
        "NNMMMMNN",
        "NMMHHMMN",
        "MMHKKHMM",
        "MHHKKHHM",
        "MHHHHHHM",
        "MMHHHHMM",
        "NMMMMMMN",
        "NNNNNNNN",
    ], cmap)
    # Bottom / chin underside (16,0, 8x8)
    fill_rect(img, 16, 0, 8, 8, s2)
    fill_rect(img, 17, 1, 6, 6, s1)

    # Front Face (8,8, 8x8): clean modern MC face!
    # Style A = clean open modern MC face (2x2 clean shaded eyes, soft brow hair, minimal warm blush/mouth)
    # Style B = sleek modern MC operator with subtle dark tactical half-neck gaiter (Boss)
    if spec.get("gaiter"):
        g0, g1 = hex_rgba("#2f333c"), hex_rgba("#21242b")
        cmap["g"], cmap["G"] = g0, g1
        paint_grid(img, 8, 8, [
            "NNMMMMNN",
            "NMMHHMMN",
            "MLLLLLLM",
            "LWE..EWL",
            "LWI..IWL",
            "gggggggg",
            "gGggggGg",
            "GGGGGGGG",
        ], cmap)
        # Fill skin between eyes cleanly
        img[11, 11] = s0; img[11, 12] = s0
        img[12, 11] = s1; img[12, 12] = s1
    else:
        paint_grid(img, 8, 8, [
            "NNMMMMNN",
            "NMHHHHMN",
            "MLLLLLLM",
            "LWESSEWL",
            "LWISSIWL",
            "DBSSSSBD",
            "DSSSSSSD",
            "DDSSSSDD",
        ], cmap)

    # Right side of head (0,8, 8x8) — front edge is right side of this 8x8 (x=7)
    paint_grid(img, 0, 8, [
        "NNMMMMNN",
        "NMMHHMMN",
        "MMHHHHHM",
        "MMHHMMMS",
        "NMMMMMSS",
        "NNMMMDSS",
        "NNNNDDSS",
        "NNNNDDDS",
    ], cmap)
    # Left side of head (16,8, 8x8) — front edge is left side of this 8x8 (x=0)
    paint_grid(img, 16, 8, [
        "NNMMMMNN",
        "NMMHHMMN",
        "MHHHHHMM",
        "SMMMHHMM",
        "SSMMMMMN",
        "SSDMMMNN",
        "SSDDNNNN",
        "SDDDNNNN",
    ], cmap)
    # Back of head (24,8, 8x8)
    paint_grid(img, 24, 8, [
        "NNMMMMNN",
        "NMMHHMMN",
        "MMHHHHMM",
        "MHHHHHHM",
        "MMHHHHMM",
        "NMMMMMMN",
        "NNMMMMNN",
        "NNNNNNNN",
    ], cmap)
    if spec.get("gaiter"):
        fill_rect(img, 0, 13, 8, 3, cmap["g"])
        fill_rect(img, 16, 13, 8, 3, cmap["g"])
        fill_rect(img, 24, 14, 8, 2, cmap["G"])

    # =========================================================================
    # 2. HEAD FLOATING HAT/OVERLAY LAYER (32..63, 0..15) — 3D FLOATING HAIR!!
    #    Renders +0.5px outward from the skull so hair looks volumetric & larger!
    # =========================================================================
    hair_style = spec.get("hair_style", "swept")
    # Crown top overlay (40,0, 8x8): layered floating strands with open edge cutouts
    paint_grid(img, 40, 0, [
        ".NMMMMN.",
        "NMHKKHMN",
        "MHHKKHHM",
        "MHHHHHHM",
        "MMHHHHMM",
        "NMHHHHMN",
        ".NMMMMN.",
        "..NNNN..",
    ], cmap)

    if hair_style == "swept":
        # Clean asymmetrical modern MC swept bangs (like reference image & AS turnaround!)
        paint_grid(img, 40, 8, [
            "NMHHHHMN",
            "MHHKKHHM",
            "MHM.HMHM",
            "N....M.N",
            "........",
            "........",
            "........",
            "........",
        ], cmap)
    elif hair_style == "parted":
        # Center-parted fluffy bangs framing both sides of the face
        paint_grid(img, 40, 8, [
            "NMHHHHMN",
            "MHHKKHHM",
            "MHN..NHM",
            "MN....NM",
            "N......N",
            "........",
            "........",
            "........",
        ], cmap)
    elif hair_style == "short_tactical":
        # Crisp neat short tactical fringe (fits super cleanly under patrol helmets)
        paint_grid(img, 40, 8, [
            "NMHHHHMN",
            "MMHHHHMM",
            "N.M..M.N",
            "........",
            "........",
            "........",
            "........",
            "........",
        ], cmap)
    else:
        # Fluffy layered bangs (youthful modern MC look)
        paint_grid(img, 40, 8, [
            "NMHHHHMN",
            "MHHKKHHM",
            "MHMMHMMH",
            "M.N..N.M",
            "N......N",
            "........",
            "........",
            "........",
        ], cmap)

    # Floating side locks (Right: 32,8 and Left: 48,8) + puffy layered back hair (56,8)
    paint_grid(img, 32, 8, [
        ".NMMMMN.",
        "NMMHHMMN",
        "MMHHHHHM",
        "MMHHM.MN",
        "NMMM..N.",
        "NNM.....",
        "N.N.....",
        "........",
    ], cmap)
    paint_grid(img, 48, 8, [
        ".NMMMMN.",
        "NMMHHMMN",
        "MHHHHHMM",
        "NM.MHHMM",
        ".N..MMMN",
        ".....MNN",
        ".....N.N",
        "........",
    ], cmap)
    paint_grid(img, 56, 8, [
        ".NMMMMN.",
        "NMMHHMMN",
        "MMHKKHMM",
        "MHHHHHHM",
        "MMHHHHMM",
        "NMMMMMMN",
        "N.NNNN.N",
        "........",
    ], cmap)

    # =========================================================================
    # 3. CLEAN BASE TORSO (16,16 size 8x12x4) — simple modern MC base shirt!
    # =========================================================================
    # Top (20,16 8x4), Bottom (28,16 8x4)
    fill_rect(img, 20, 16, 8, 4, t0)
    fill_rect(img, 22, 16, 4, 3, s1)  # clean neck base
    fill_rect(img, 28, 16, 8, 4, p2)
    # Right side (16,20 4x12), Left side (28,20 4x12)
    for sx in (16, 28):
        fill_rect(img, sx, 20, 4, 12, t2)
        fill_rect(img, sx + 1, 21, 2, 9, t1)
    # Front torso (20,20 8x12): clean shaded crew-neck tactical undershirt
    paint_grid(img, 20, 20, [
        "TTDSSSTT",
        "TUUTTTUT",
        "UUTTTTUU",
        "UTTTTTTU",
        "TTTTTTTT",
        "TTTTTTTT",
        "VTTTTTTV",
        "VTTTTTTV",
        "VVTTTTVV",
        "VVTTTTVV",
        "VVVVVVVV",
        "RRRRRRRR",
    ], cmap)
    # Back torso (32,20 8x12)
    paint_grid(img, 32, 20, [
        "VUUUUUUV",
        "UTTTTTTU",
        "TTTTTTTT",
        "TTTTTTTT",
        "TTTTTTTT",
        "VTTTTTTV",
        "VTTTTTTV",
        "VTTTTTTV",
        "VVTTTTVV",
        "VVTTTTVV",
        "VVVVVVVV",
        "RRRRRRRR",
    ], cmap)
    # Subtle 2nd-layer collar & shirt hem on Body Overlay (16,32)
    paint_grid(img, 20, 36, [
        ".V....V.",
        "..VVVV..",
        "........",
        "........",
        "........",
        "........",
        "........",
        "........",
        "........",
        "........",
        "VVTTTTVV",
        "........",
    ], cmap)

    # =========================================================================
    # 4. CLEAN BASE ARMS (Right: 40,16; Left: 32,48) — short/rolled base tee + clean hands
    # =========================================================================
    short_sleeve = spec.get("short_sleeve", False)
    for ax, ay, ox, oy in ((40, 16, 40, 32), (32, 48, 48, 48)):
        # Top (ax+4, ay 4x4) & Hand underside (ax+8, ay 4x4)
        fill_rect(img, ax + 4, ay, 4, 4, t0)
        fill_rect(img, ax + 8, ay, 4, 4, s2)
        # 4 side faces (x=ax..ax+15, y=ay+4..ay+15)
        sleeve_h = 5 if short_sleeve else 9
        for fx in (ax, ax + 4, ax + 8, ax + 12):
            fill_rect(img, fx, ay + 4, 4, sleeve_h, t1)
            fill_rect(img, fx, ay + 4, 4, 1, t0)
            fill_rect(img, fx, ay + 4 + sleeve_h - 1, 4, 1, t2)
            # Clean smooth skin forearms & hands
            fill_rect(img, fx, ay + 4 + sleeve_h, 4, 12 - sleeve_h, s1)
            fill_rect(img, fx, ay + 4 + sleeve_h, 4, 1, s2)  # soft cast shadow under sleeve cuff
            fill_rect(img, fx, ay + 15, 4, 1, s2)
            # Subtle 2nd-layer floating cuff ring
            fill_rect(img, fx, oy + 4 + sleeve_h - 1, 4, 1, t2)

    # =========================================================================
    # 5. CLEAN BASE LEGS (Right: 0,16; Left: 16,48) — clean tapered trousers + modern sneakers/boots
    # =========================================================================
    for lx, ly, ox, oy in ((0, 16, 0, 32), (16, 48, 0, 48)):
        fill_rect(img, lx + 4, ly, 4, 4, p2)
        fill_rect(img, lx + 8, ly, 4, 4, b1)  # shoe sole
        for fx in (lx, lx + 4, lx + 8, lx + 12):
            fill_rect(img, fx, ly + 4, 4, 9, p1)
            fill_rect(img, fx, ly + 4, 1, 9, p2)
            fill_rect(img, fx + 2, ly + 5, 1, 7, p0)
            # Clean minimalist modern shoe (lower 3px)
            fill_rect(img, fx, ly + 13, 4, 2, b0)
            fill_rect(img, fx, ly + 15, 4, 1, b1)
            # Subtle 2nd-layer pant cuff
            fill_rect(img, fx, oy + 12, 4, 1, p2)

    return Image.fromarray(img, mode="RGBA")


SKINS = {
    # AS Defense Police Tactical Operator (matches our AS Police concept art!)
    "as_defense": {
        "skin":  ["#fbd8bf", "#f2c3a4", "#d9a282", "#c8866c"],
        "hair":  ["#5a4232", "#443024", "#32221a", "#221712"],
        "eye":   ["#2b221e", "#4e3a2f", "#ffffff"],
        "shirt": ["#304260", "#223047", "#182336"],  # clean midnight navy duty tee
        "pants": ["#2a3852", "#1e2a40", "#141d2e"],
        "shoes": ["#2e3238", "#1c1f24"],
        "hair_style": "swept",
        "short_sleeve": False,
    },
    # Refugee (warm approachable modern MC civilian look)
    "refugee": {
        "skin":  ["#fae0c8", "#efc7a8", "#d4a585", "#c48a70"],
        "hair":  ["#4d4644", "#393433", "#292626", "#1d1b1c"],
        "eye":   ["#292d36", "#4b5568", "#ffffff"],
        "shirt": ["#7e8a96", "#64707d", "#4b5561"],
        "pants": ["#8c7f6c", "#736756", "#594f42"],
        "shoes": ["#5e4a3c", "#3e3026"],
        "hair_style": "fluffy",
        "short_sleeve": False,
    },
    # Local Militia (clean steady dark-olive base)
    "militia": {
        "skin":  ["#f8d5b8", "#eab997", "#cf9978", "#be7f66"],
        "hair":  ["#6e503b", "#543b2a", "#3d2a1e", "#2b1d15"],
        "eye":   ["#242d22", "#3e523a", "#ffffff"],
        "shirt": ["#6e785a", "#586147", "#424a35"],
        "pants": ["#6b6852", "#565341", "#403e30"],
        "shoes": ["#4a3c32", "#302620"],
        "hair_style": "short_tactical",
        "short_sleeve": False,
    },
    # Sager Armed (crisp dark-ash hair + ranger tan/olive base tee)
    "sager_armed": {
        "skin":  ["#f7d6ba", "#ebbe9c", "#cf9d7d", "#bf8368"],
        "hair":  ["#52565e", "#3d4047", "#2b2e33", "#1e2024"],
        "eye":   ["#262420", "#4d4539", "#ffffff"],
        "shirt": ["#918468", "#786d55", "#5e5542"],
        "pants": ["#595c48", "#464838", "#343629"],
        "shoes": ["#75654e", "#4f4434"],
        "hair_style": "parted",
        "short_sleeve": True,
    },
    # FX Squad (cool urban steel-gray & indigo-black modern MC operator)
    "fx_squad": {
        "skin":  ["#fce0cb", "#f2c9ac", "#d6a789", "#c78b72"],
        "hair":  ["#464b63", "#31354a", "#232638", "#181a28"],
        "eye":   ["#232c42", "#3e5482", "#ffffff"],
        "shirt": ["#526070", "#3f4b59", "#2e3742"],
        "pants": ["#4a525c", "#39404a", "#292f38"],
        "shoes": ["#2c3038", "#1b1e24"],
        "hair_style": "parted",
        "short_sleeve": True,
    },
    # AI Player (modern MC PMC adventurer look with warm chestnut swept hair)
    "ai_player": {
        "skin":  ["#fce0c8", "#f3c7a6", "#d6a483", "#c6886e"],
        "hair":  ["#855c42", "#694530", "#4f3222", "#382217"],
        "eye":   ["#262d38", "#475c78", "#ffffff"],
        "shirt": ["#6c7075", "#565a5e", "#404347"],
        "pants": ["#736a5c", "#5c5448", "#453f36"],
        "shoes": ["#3d3834", "#262320"],
        "hair_style": "swept",
        "short_sleeve": True,
    },
    # Boss (cool silver-charcoal swept hair + dark crimson-charcoal base + sleek half gaiter)
    "boss": {
        "skin":  ["#f8d9c4", "#ecc1a4", "#cf9e80", "#be826a"],
        "hair":  ["#7d818c", "#5d616b", "#42454d", "#2c2e35"],
        "eye":   ["#381d22", "#752e38", "#ffffff"],
        "shirt": ["#3c383d", "#2c292d", "#1e1c20"],
        "pants": ["#363438", "#272529", "#1a191c"],
        "shoes": ["#262428", "#171619"],
        "hair_style": "fluffy",
        "short_sleeve": False,
        "gaiter": True,
    },
}


def main():
    sheet = Image.new("RGBA", (len(SKINS) * 144, 160), (235, 237, 240, 255))
    for i, (fid, spec) in enumerate(SKINS.items()):
        im = build_modern_skin(spec)
        out = SKIN_DIR / f"{fid}.png"
        im.save(out)
        print(f"  [OK] {out.relative_to(ROOT)} ({im.size[0]}x{im.size[1]})")

        # Composite front head preview (base + floating hat layer) at 12x for instant visual inspection
        head_base = im.crop((8, 8, 16, 16)).resize((96, 96), Image.NEAREST)
        head_hat = im.crop((40, 8, 48, 16)).resize((104, 104), Image.NEAREST)
        card = Image.new("RGBA", (144, 160), (235, 237, 240, 255))
        card.alpha_composite(head_base, (24, 24))
        card.alpha_composite(head_hat, (20, 20))
        sheet.paste(card, (i * 144, 0))

    prev_path = PREVIEW_DIR / "modern_64x64_faces_preview.png"
    sheet.save(prev_path)
    print(f"  [PREVIEW] {prev_path.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
