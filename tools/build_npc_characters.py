"""
Deep Combat NPC Character & 3D Volumetric Outfit Builder
Generates:
  1. 7 high-fidelity 256x256 (4x HD) Minecraft humanoid skins under:
       src/main/resources/assets/fieldkit/textures/entity/npc/<faction>.png
  2. 4 sculpted 3D Bedrock clothing/gear detail overlays (.geo.json) + .bbmodel sources:
       src/main/resources/assets/fieldkit/models/equipment/npc_<arch>_outfit.geo.json
       models_source/npc/npc_<arch>_outfit.bbmodel
  3. 7 512x512 diffuse + LabPBR 1.3 (_n.png / _s.png) 3D outfit textures:
       src/main/resources/assets/fieldkit/textures/equipment/npc_<faction>_outfit{,_n,_s}.png
"""

from __future__ import annotations

import json
import math
import os
import random
import uuid
from pathlib import Path
from typing import Dict, List, Tuple

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
SKIN_DIR = ROOT / "src/main/resources/assets/fieldkit/textures/entity/npc"
GEO_DIR = ROOT / "src/main/resources/assets/fieldkit/models/equipment"
EQ_TEX_DIR = ROOT / "src/main/resources/assets/fieldkit/textures/equipment"
BB_DIR = ROOT / "models_source/npc"

for d in (SKIN_DIR, GEO_DIR, EQ_TEX_DIR, BB_DIR):
    d.mkdir(parents=True, exist_ok=True)


# =============================================================================
# COLOR & TEXTURE SYNTHESIS HELPERS
# =============================================================================

def clamp_u8(v: float) -> int:
    return max(0, min(255, int(round(v))))


def shade(rgb: Tuple[int, int, int], factor: float, bias: int = 0) -> Tuple[int, int, int, int]:
    return (
        clamp_u8(rgb[0] * factor + bias),
        clamp_u8(rgb[1] * factor + bias),
        clamp_u8(rgb[2] * factor + bias),
        255,
    )


def mix_rgb(a: Tuple[int, int, int], b: Tuple[int, int, int], t: float) -> Tuple[int, int, int]:
    return (
        clamp_u8(a[0] * (1 - t) + b[0] * t),
        clamp_u8(a[1] * (1 - t) + b[1] * t),
        clamp_u8(a[2] * (1 - t) + b[2] * t),
    )


def fill_fabric_rect(
    arr: np.ndarray,
    x: int,
    y: int,
    w: int,
    h: int,
    base: Tuple[int, int, int],
    rng: random.Random,
    pattern: str = "ripstop",
    grain: float = 0.06,
    ao_edges: bool = True,
    dirt_bottom: float = 0.0,
) -> None:
    """Paints realistic high-density fabric / camo / leather / metal onto an RGBA numpy buffer."""
    H, W, _ = arr.shape
    x0, y0 = max(0, x), max(0, y)
    x1, y1 = min(W, x + w), min(H, y + h)
    if x1 <= x0 or y1 <= y0:
        return

    yy, xx = np.mgrid[y0:y1, x0:x1]
    lx = xx - x
    ly = yy - y
    seed = rng.randint(0, 99999)
    n1 = np.sin(lx * 12.9898 + ly * 78.233 + seed) * 43758.5453
    noise = (n1 - np.floor(n1)) - 0.5  # [-0.5, 0.5]

    col = np.zeros((y1 - y0, x1 - x0, 3), dtype=np.float32)
    col[:, :, 0] = base[0]
    col[:, :, 1] = base[1]
    col[:, :, 2] = base[2]

    if pattern == "ripstop":
        grid = ((lx % 4 == 0) | (ly % 4 == 0)).astype(np.float32)
        weave = (((lx + ly) % 2) * 2 - 1).astype(np.float32)
        mod = 1.0 + noise * grain * 1.4 + weave * 0.022 - grid * 0.045
        col *= mod[:, :, None]
    elif pattern == "canvas":
        diag = (((lx + ly * 2) % 3) == 0).astype(np.float32)
        mod = 1.0 + noise * grain * 1.8 - diag * 0.055
        col *= mod[:, :, None]
    elif pattern == "knit":
        rib = (lx % 2 == 0).astype(np.float32) * 0.08 - (ly % 3 == 0).astype(np.float32) * 0.06
        mod = 1.0 + rib + noise * grain * 1.4
        col *= mod[:, :, None]
    elif pattern == "mesh":
        hole = ((lx % 2 == 0) & (ly % 2 == 0)).astype(np.float32)
        mod = 1.0 - hole * 0.32 + noise * 0.03
        col *= mod[:, :, None]
    elif pattern == "metal":
        brush = np.sin(ly * 1.7 + seed) * 0.04 + (1.0 - np.abs(lx / max(1, w) - 0.35)) * 0.14
        col *= (0.94 + brush + noise * 0.04)[:, :, None]
    elif pattern == "glass":
        diag = np.clip(1.0 - np.abs((lx / max(1, w)) - (ly / max(1, h)) * 0.8 - 0.15) * 4.5, 0, 1)
        col = col * (0.85 + 0.15 * (1.0 - ly / max(1, h)))[:, :, None] + diag[:, :, None] * 65.0
    elif pattern == "camo_dark":
        bx = (lx // 3)
        by = (ly // 2)
        hval = np.sin(bx * 19.1 + by * 47.3 + seed) * 14321.7
        hval = hval - np.floor(hval)
        c_dark = np.array([max(0, base[0] - 28), max(0, base[1] - 26), max(0, base[2] - 22)], dtype=np.float32)
        c_tan = np.array([min(255, base[0] + 34), min(255, base[1] + 28), min(255, base[2] + 10)], dtype=np.float32)
        c_olive = np.array([max(0, base[0] - 8), min(255, base[1] + 16), max(0, base[2] - 12)], dtype=np.float32)
        col = np.where((hval < 0.28)[:, :, None], c_dark, col)
        col = np.where(((hval >= 0.28) & (hval < 0.52))[:, :, None], c_tan, col)
        col = np.where(((hval >= 0.52) & (hval < 0.72))[:, :, None], c_olive, col)
        col *= (1.0 + noise * 0.08)[:, :, None]
    elif pattern == "skin":
        # Subtle warm organic shading + vertical face gradient
        grad = 1.03 - 0.08 * (ly / max(1, h))
        col *= (grad + noise * 0.045)[:, :, None]
    else:
        col *= (1.0 + noise * grain)[:, :, None]

    # Subtle ambient occlusion darkening along perimeter seams
    if ao_edges and w >= 6 and h >= 6:
        edge_x = np.minimum(lx, (w - 1) - lx)
        edge_y = np.minimum(ly, (h - 1) - ly)
        edge = np.minimum(edge_x, edge_y)
        ao = np.where(edge == 0, 0.84, np.where(edge == 1, 0.93, 1.0)).astype(np.float32)
        col *= ao[:, :, None]

    # Ground/mud weathering near bottom hem or boots
    if dirt_bottom > 0.0:
        t = np.clip((ly / max(1, h) - (1.0 - dirt_bottom)) / max(0.05, dirt_bottom), 0.0, 1.0)
        mud = np.array([76.0, 66.0, 52.0], dtype=np.float32)
        blend = (t * (0.45 + np.clip(noise + 0.5, 0, 1) * 0.45))[:, :, None]
        col = col * (1.0 - blend) + mud * blend

    arr[y0:y1, x0:x1, :3] = np.clip(col, 0, 255).astype(np.uint8)
    arr[y0:y1, x0:x1, 3] = 255


def draw_stitch_line(arr: np.ndarray, x0: int, y0: int, x1: int, y1: int, col: Tuple[int, int, int], step: int = 3):
    H, W, _ = arr.shape
    dx, dy = x1 - x0, y1 - y0
    steps = max(abs(dx), abs(dy), 1)
    for i in range(0, steps + 1, step):
        px = int(round(x0 + dx * i / steps))
        py = int(round(y0 + dy * i / steps))
        if 0 <= px < W and 0 <= py < H:
            arr[py, px] = (col[0], col[1], col[2], 255)


def draw_box_faces(
    arr: np.ndarray,
    uv_x: int,
    uv_y: int,
    w: int,
    h: int,
    d: int,
    scale: int,
    color: Tuple[int, int, int],
    rng: random.Random,
    pattern: str = "ripstop",
    dirt_bottom: float = 0.0,
) -> None:
    """Fills all 6 faces of a standard Minecraft skin UV box (in 64x64 units scaled by `scale`)."""
    S = scale
    # Top, Bottom
    fill_fabric_rect(arr, (uv_x + d) * S, uv_y * S, w * S, d * S, shade(color, 1.06)[:3], rng, pattern)
    fill_fabric_rect(arr, (uv_x + d + w) * S, uv_y * S, w * S, d * S, shade(color, 0.82)[:3], rng, pattern)
    # Right, Front, Left, Back
    fill_fabric_rect(arr, uv_x * S, (uv_y + d) * S, d * S, h * S, shade(color, 0.94)[:3], rng, pattern, dirt_bottom=dirt_bottom)
    fill_fabric_rect(arr, (uv_x + d) * S, (uv_y + d) * S, w * S, h * S, color, rng, pattern, dirt_bottom=dirt_bottom)
    fill_fabric_rect(arr, (uv_x + d + w) * S, (uv_y + d) * S, d * S, h * S, shade(color, 0.94)[:3], rng, pattern, dirt_bottom=dirt_bottom)
    fill_fabric_rect(arr, (uv_x + d * 2 + w) * S, (uv_y + d) * S, w * S, h * S, shade(color, 0.90)[:3], rng, pattern, dirt_bottom=dirt_bottom)


# =============================================================================
# PART 1: 7 HIGH-FIDELITY 256x256 MINECRAFT HUMANOID SKINS
# =============================================================================

SKIN_SPECS = {
    "refugee": {
        "seed": 101,
        "skin": (196, 158, 132),
        "hair": (46, 42, 38),
        "beard": False,
        "balaclava": None,
        "grime": True,
        "shirt": (92, 108, 122),      # faded slate-blue winter parka
        "shirt_pat": "canvas",
        "undershirt": (88, 86, 78),
        "sleeve": (88, 104, 118),
        "sleeve_patch": (74, 78, 82),
        "rolled_forearm": False,
        "glove": (118, 112, 92),
        "fingerless": True,
        "pants": (122, 110, 88),      # dusty khaki cargo pants
        "pants_pat": "canvas",
        "boot": (92, 68, 50),
        "belt": (132, 124, 96),
        "zipper": True,
        "open_jacket": True,
        "armband": None,
    },
    "militia": {
        "seed": 202,
        "skin": (198, 154, 126),
        "hair": (54, 44, 36),
        "beard": True,
        "balaclava": None,
        "grime": False,
        "shirt": (126, 122, 92),      # Gorka khaki-olive canvas
        "shirt_pat": "canvas",
        "shoulder_accent": (68, 84, 58),  # Gorka dark olive shoulder/elbow reinforcement
        "undershirt": (74, 82, 62),
        "sleeve": (122, 118, 88),
        "sleeve_patch": (64, 80, 56),
        "rolled_forearm": False,
        "glove": (52, 54, 56),
        "fingerless": True,
        "pants": (114, 110, 84),
        "pants_pat": "canvas",
        "boot": (68, 52, 40),
        "belt": (106, 102, 74),
        "zipper": False,
        "open_jacket": False,
        "armband": ("left", (78, 148, 62)),  # moss-green militia band
    },
    "sager_armed": {
        "seed": 303,
        "skin": (196, 152, 124),
        "hair": (44, 42, 40),
        "beard": False,
        "balaclava": (74, 77, 80),    # full charcoal-gray balaclava with eye slit
        "grime": False,
        "shirt": (136, 124, 96),      # coyote-tan combat torso
        "shirt_pat": "ripstop",
        "shoulder_accent": (98, 110, 74),  # ranger-olive sleeves
        "undershirt": (54, 56, 54),
        "sleeve": (98, 110, 74),
        "sleeve_patch": (82, 92, 62),
        "rolled_forearm": True,       # rolled forearm sleeves showing tan skin + dark gloves
        "glove": (48, 50, 52),
        "fingerless": False,
        "pants": (84, 86, 62),
        "pants_pat": "camo_dark",     # dark multicam / digital field camo
        "boot": (124, 108, 82),       # desert combat boots
        "belt": (44, 46, 44),
        "zipper": True,
        "open_jacket": False,
        "armband": ("right", (204, 118, 36)),  # burnt-orange Sager brassard
    },
    "fx_squad": {
        "seed": 404,
        "skin": (200, 158, 132),
        "hair": (36, 36, 38),
        "beard": False,
        "balaclava": "half_mesh",     # half-face dark mesh mask + clean hair/eyes
        "grime": False,
        "shirt": (76, 86, 98),        # slate navy-gray Crye G3 torso
        "shirt_pat": "ripstop",
        "shoulder_accent": (52, 56, 60),  # charcoal ripstop sleeves
        "undershirt": (48, 52, 58),
        "sleeve": (56, 60, 64),
        "sleeve_patch": (46, 50, 54),
        "rolled_forearm": True,
        "glove": (38, 40, 42),
        "fingerless": False,
        "pants": (88, 96, 104),       # slate-gray tactical pants
        "pants_pat": "ripstop",
        "boot": (38, 40, 44),         # matte black Gore-Tex tactical boots
        "belt": (46, 48, 52),
        "zipper": True,
        "open_jacket": False,
        "armband": ("both_patch", (92, 128, 162)),  # steel-blue FX Velcro patch
    },
    "as_defense": {
        "seed": 505,
        "skin": (196, 154, 128),
        "hair": (34, 34, 36),
        "beard": False,
        "balaclava": (44, 46, 48),    # elite matte-black balaclava
        "grime": False,
        "shirt": (54, 58, 54),        # dark charcoal-olive Aegis elite BDU
        "shirt_pat": "ripstop",
        "shoulder_accent": (42, 45, 43),
        "undershirt": (36, 38, 38),
        "sleeve": (48, 52, 48),
        "sleeve_patch": (38, 40, 38),
        "rolled_forearm": False,
        "glove": (36, 38, 40),
        "fingerless": False,
        "pants": (52, 56, 52),
        "pants_pat": "ripstop",
        "boot": (34, 36, 38),
        "belt": (42, 44, 42),
        "zipper": True,
        "open_jacket": False,
        "armband": ("both_patch", (184, 156, 78)),  # muted gold AS defense emblem
    },
    "ai_player": {
        "seed": 606,
        "skin": (200, 158, 130),
        "hair": (52, 44, 38),
        "beard": True,
        "balaclava": "half_mesh",     # PMC half-mask operator
        "grime": False,
        "shirt": (106, 108, 106),     # wolf-gray PMC combat shirt
        "shirt_pat": "ripstop",
        "shoulder_accent": (84, 82, 74),
        "undershirt": (52, 54, 56),
        "sleeve": (88, 86, 78),
        "sleeve_patch": (70, 68, 62),
        "rolled_forearm": True,
        "glove": (44, 44, 46),
        "fingerless": False,
        "pants": (96, 88, 72),        # field coyote-khaki tactical pants
        "pants_pat": "ripstop",
        "boot": (68, 58, 46),
        "belt": (48, 46, 44),
        "zipper": True,
        "open_jacket": False,
        "armband": ("both_patch", (134, 108, 158)),  # subtle operator patch
    },
    "boss": {
        "seed": 707,
        "skin": (192, 150, 126),
        "hair": (30, 30, 32),
        "beard": False,
        "balaclava": "skull_boss",    # dark charcoal balaclava with muted bone-white skull print
        "grime": False,
        "shirt": (42, 40, 42),        # matte obsidian commander coat/BDU
        "shirt_pat": "ripstop",
        "shoulder_accent": (98, 36, 36),  # dark crimson commander pauldrons
        "undershirt": (30, 30, 32),
        "sleeve": (46, 42, 44),
        "sleeve_patch": (96, 34, 34),
        "rolled_forearm": False,
        "glove": (32, 32, 34),
        "fingerless": False,
        "pants": (44, 42, 44),
        "pants_pat": "ripstop",
        "boot": (30, 30, 32),
        "belt": (38, 36, 38),
        "zipper": True,
        "open_jacket": False,
        "armband": ("both_patch", (188, 56, 52)),  # crimson boss insignia
    },
}


def build_hd_skin(faction_id: str, spec: dict) -> Path:
    S = 4  # 256x256 HD skin (4x vanilla 64x64)
    arr = np.zeros((64 * S, 64 * S, 4), dtype=np.uint8)
    rng = random.Random(spec["seed"])

    skin_col = spec["skin"]
    hair_col = spec["hair"]

    # 1. HEAD (base UV 0,0 size 8x8x8)
    draw_box_faces(arr, 0, 0, 8, 8, 8, S, skin_col, rng, "skin")

    # Hair cap / Balaclava on head
    bala = spec["balaclava"]
    if isinstance(bala, tuple):
        # Full balaclava covering all head faces, leaving clean eye slit on front face (8..16, 8..16)
        draw_box_faces(arr, 0, 0, 8, 8, 8, S, bala, rng, "knit")
        # Eye opening on front face: x in [9*S..15*S], y in [10.5*S..12.8*S]
        fill_fabric_rect(arr, 9 * S, int(10.5 * S), 6 * S, int(2.3 * S), skin_col, rng, "skin", ao_edges=True)
    elif bala == "skull_boss":
        draw_box_faces(arr, 0, 0, 8, 8, 8, S, (38, 38, 42), rng, "knit")
        fill_fabric_rect(arr, 9 * S, int(10.5 * S), 6 * S, int(2.3 * S), skin_col, rng, "skin", ao_edges=True)
        # Subtle weathered bone-gray jaw/teeth motif on lower face (x=9..15, y=13.2..15.6)
        bone = (196, 190, 180)
        for tx in range(10 * S, 14 * S + 1, 3):
            fill_fabric_rect(arr, tx, int(13.6 * S), 2, 7, bone, rng, "canvas", ao_edges=False)
        fill_fabric_rect(arr, int(11.4 * S), int(12.8 * S), 5, 3, (165, 160, 152), rng, "canvas", ao_edges=False)
    else:
        # Realistic hair top, back, and sides
        fill_fabric_rect(arr, 8 * S, 0, 8 * S, 8 * S, hair_col, rng, "knit")           # Top
        fill_fabric_rect(arr, 24 * S, 8 * S, 8 * S, 6 * S, hair_col, rng, "knit")      # Back
        fill_fabric_rect(arr, 0, 8 * S, 8 * S, 3 * S, hair_col, rng, "knit")           # Right side upper
        fill_fabric_rect(arr, 0, 11 * S, 4 * S, 3 * S, hair_col, rng, "knit")          # Right side temple/back
        fill_fabric_rect(arr, 16 * S, 8 * S, 8 * S, 3 * S, hair_col, rng, "knit")      # Left side upper
        fill_fabric_rect(arr, 20 * S, 11 * S, 4 * S, 3 * S, hair_col, rng, "knit")     # Left side back
        fill_fabric_rect(arr, 8 * S, 8 * S, 8 * S, 2 * S, hair_col, rng, "knit")       # Forehead bangs
        # Half-mesh lower mask painted cleanly onto lower face as backing behind 3D mask
        if bala == "half_mesh":
            fill_fabric_rect(arr, 8 * S, 13 * S, 8 * S, 3 * S, (46, 48, 52), rng, "mesh")
            fill_fabric_rect(arr, 0, 13 * S, 8 * S, 2 * S, (42, 44, 48), rng, "ripstop")
            fill_fabric_rect(arr, 16 * S, 13 * S, 8 * S, 2 * S, (42, 44, 48), rng, "ripstop")

    # Eyes (crisp 4x HD eyes with sclera, iris, brow!)
    eye_y = int(11.2 * S)
    for ex in (int(9.4 * S), int(13.0 * S)):
        fill_fabric_rect(arr, ex, eye_y - 3, 6, 2, shade(hair_col, 0.85)[:3], rng, "knit", ao_edges=False)  # brow
        fill_fabric_rect(arr, ex, eye_y, 6, 4, (226, 224, 218), rng, "skin", ao_edges=False)  # sclera
        iris_x = ex + (2 if ex < 12 * S else 1)
        fill_fabric_rect(arr, iris_x, eye_y, 3, 4, (58, 48, 42), rng, "skin", ao_edges=False)  # iris
        arr[eye_y + 1, iris_x + 1] = (28, 24, 22, 255)  # pupil
        arr[eye_y, iris_x] = (230, 232, 236, 255)       # specular glint

    # Nose, mouth, beard, or refugee grime (only when lower face is visible)
    if bala is None:
        fill_fabric_rect(arr, int(11.5 * S), int(12.6 * S), 4, 4, shade(skin_col, 0.88)[:3], rng, "skin", ao_edges=False)
        fill_fabric_rect(arr, int(10.8 * S), int(14.2 * S), 10, 2, shade(skin_col, 0.72)[:3], rng, "skin", ao_edges=False)
        if spec["beard"]:
            beard_col = shade(hair_col, 1.15)[:3]
            fill_fabric_rect(arr, 8 * S, int(13.5 * S), 8 * S, int(2.5 * S), beard_col, rng, "knit", ao_edges=False)
            fill_fabric_rect(arr, int(10.8 * S), int(14.3 * S), 10, 2, shade(skin_col, 0.78)[:3], rng, "skin", ao_edges=False)
            fill_fabric_rect(arr, 4 * S, 13 * S, 4 * S, 3 * S, beard_col, rng, "knit", ao_edges=False)
            fill_fabric_rect(arr, 16 * S, 13 * S, 4 * S, 3 * S, beard_col, rng, "knit", ao_edges=False)
        if spec["grime"]:
            fill_fabric_rect(arr, int(8.6 * S), int(13.2 * S), 6, 6, mix_rgb(skin_col, (92, 82, 68), 0.35), rng, "canvas", ao_edges=False)
            fill_fabric_rect(arr, int(13.4 * S), int(13.8 * S), 7, 5, mix_rgb(skin_col, (88, 78, 66), 0.38), rng, "canvas", ao_edges=False)

    # 2. TORSO (UV 16,16 size 8x12x4)
    draw_box_faces(arr, 16, 16, 8, 12, 4, S, spec["shirt"], rng, spec["shirt_pat"])
    # Upper shoulder reinforcement (Gorka / Crye yoke)
    if "shoulder_accent" in spec:
        sa = spec["shoulder_accent"]
        fill_fabric_rect(arr, 20 * S, 20 * S, 8 * S, 2 * S, sa, rng, spec["shirt_pat"])
        fill_fabric_rect(arr, 32 * S, 20 * S, 8 * S, 2 * S, sa, rng, spec["shirt_pat"])
    # Open jacket undershirt or quarter-zip tactical collar
    if spec["open_jacket"]:
        fill_fabric_rect(arr, int(22.6 * S), 20 * S, int(2.8 * S), 11 * S, spec["undershirt"], rng, "knit")
        draw_stitch_line(arr, int(22.3 * S), 20 * S, int(22.3 * S), 31 * S, (165, 168, 172), step=2)
        draw_stitch_line(arr, int(25.6 * S), 20 * S, int(25.6 * S), 31 * S, (165, 168, 172), step=2)
    elif spec["zipper"]:
        fill_fabric_rect(arr, int(23.3 * S), 20 * S, int(1.4 * S), int(1.5 * S), spec["undershirt"], rng, "knit")
        draw_stitch_line(arr, 24 * S, int(21.2 * S), 24 * S, int(25.5 * S), (42, 44, 48), step=2)
    # Chest pocket seam details
    draw_stitch_line(arr, int(20.8 * S), int(23.5 * S), int(23.0 * S), int(23.5 * S), shade(spec["shirt"], 0.72)[:3], step=2)
    draw_stitch_line(arr, int(25.0 * S), int(23.5 * S), int(27.2 * S), int(23.5 * S), shade(spec["shirt"], 0.72)[:3], step=2)
    # Waist belt painted cleanly onto base torso skin (backed by 3D belt!)
    fill_fabric_rect(arr, 16 * S, int(30.2 * S), 24 * S, int(1.8 * S), spec["belt"], rng, "canvas")
    fill_fabric_rect(arr, int(23.2 * S), int(30.1 * S), int(1.6 * S), int(1.9 * S), (128, 130, 134), rng, "metal")

    # 3. RIGHT ARM (UV 40,16 size 4x12x4) & LEFT ARM (UV 32,48 size 4x12x4)
    for ax, ay, is_left in ((40, 16, False), (32, 48, True)):
        draw_box_faces(arr, ax, ay, 4, 12, 4, S, spec["sleeve"], rng, spec["shirt_pat"])
        # Elbow patch on outer/back side
        fill_fabric_rect(arr, (ax + 8) * S, (ay + 8) * S, 4 * S, 3 * S, spec["sleeve_patch"], rng, "canvas")
        fill_fabric_rect(arr, (ax + 12) * S, (ay + 8) * S, 4 * S, 3 * S, spec["sleeve_patch"], rng, "canvas")
        if spec["rolled_forearm"]:
            # Rolled cuff ring + exposed forearm skin + tactical glove
            fill_fabric_rect(arr, ax * S, (ay + 10) * S, 16 * S, int(1.2 * S), shade(spec["sleeve"], 0.78)[:3], rng, "ripstop")
            fill_fabric_rect(arr, ax * S, int((ay + 11.2) * S), 16 * S, int(2.2 * S), skin_col, rng, "skin")
        # Tactical glove on lower 2.6 units
        fill_fabric_rect(arr, ax * S, int((ay + 13.4) * S), 16 * S, int(2.6 * S), spec["glove"], rng, "canvas")
        fill_fabric_rect(arr, (ax + 8) * S, ay * S, 4 * S, 4 * S, spec["glove"], rng, "canvas")  # hand bottom
        if spec["fingerless"]:
            fill_fabric_rect(arr, ax * S, int((ay + 15.1) * S), 16 * S, int(0.9 * S), skin_col, rng, "skin", ao_edges=False)
        # Faction armband / Velcro morale patch
        ab = spec["armband"]
        if ab is not None:
            side, acol = ab
            if (side == "left" and is_left) or (side == "right" and not is_left):
                fill_fabric_rect(arr, ax * S, (ay + 6) * S, 16 * S, 2 * S, acol, rng, "canvas")
                if faction_id == "sager_armed":
                    # Dark mercenary stripe across orange brassard
                    fill_fabric_rect(arr, ax * S, int((ay + 6.7) * S), 16 * S, 2, (36, 36, 38), rng, "canvas", ao_edges=False)
            elif side == "both_patch":
                px = (ax + 8) if is_left else ax
                fill_fabric_rect(arr, (px + 1) * S, (ay + 6) * S, 2 * S, 2 * S, acol, rng, "ripstop")

    # 4. RIGHT LEG (UV 0,16 size 4x12x4) & LEFT LEG (UV 16,48 size 4x12x4)
    for lx_uv, ly_uv in ((0, 16), (16, 48)):
        draw_box_faces(arr, lx_uv, ly_uv, 4, 12, 4, S, spec["pants"], rng, spec["pants_pat"], dirt_bottom=0.22)
        # Tactical boot on lower 3.5 units (y = 12.5..16)
        fill_fabric_rect(arr, lx_uv * S, int((ly_uv + 12.5) * S), 16 * S, int(3.5 * S), spec["boot"], rng, "canvas", dirt_bottom=0.35)
        fill_fabric_rect(arr, (lx_uv + 8) * S, ly_uv * S, 4 * S, 4 * S, shade(spec["boot"], 0.65)[:3], rng, "canvas")  # sole
        # Boot laces on front face
        for ly_lace in range(int((ly_uv + 13.0) * S), int((ly_uv + 15.2) * S), 3):
            fill_fabric_rect(arr, int((lx_uv + 5.2) * S), ly_lace, 6, 1, shade(spec["boot"], 0.52)[:3], rng, "canvas", ao_edges=False)
        # Knee strap base shading
        fill_fabric_rect(arr, lx_uv * S, int((ly_uv + 8.5) * S), 16 * S, int(1.2 * S), shade(spec["pants"], 0.72)[:3], rng, "ripstop")

    # 5. SECOND-LAYER SKIN OVERLAY (subtle collar/cuff/hem crispness even at long LOD)
    # Jacket lower hem on Body2 (UV 16,32)
    fill_fabric_rect(arr, 16 * S, int(46.2 * S), 24 * S, int(1.8 * S), shade(spec["shirt"], 0.92)[:3], rng, spec["shirt_pat"])
    # Frayed refugee hem notch
    if faction_id == "refugee":
        for nx in range(16 * S, 40 * S, 5):
            arr[48 * S - 2:48 * S, nx:nx + 2, 3] = 0

    out_path = SKIN_DIR / f"{faction_id}.png"
    Image.fromarray(arr, mode="RGBA").save(out_path)
    return out_path


# =============================================================================
# PART 2: 4 SCULPTED 3D VOLUMETRIC OUTFIT MODELS (.geo.json + .bbmodel)
#         + 7x 512x512 DIFFUSE + LABPBR 1.3 (_n / _s) TEXTURES
# =============================================================================

class OutfitBuilder:
    """Packs non-overlapping per-face UVs on a 512x512 atlas & exports both Bedrock .geo.json and .bbmodel."""

    def __init__(self, model_name: str, tex_size: int = 512, uv_scale: int = 8):
        self.model_name = model_name
        self.tex_size = tex_size
        self.uv_scale = uv_scale  # 8 texels per Minecraft pixel -> razor-sharp fabric & patch detail!
        self.bones: Dict[str, dict] = {}
        self.rects: List[dict] = []

    def add_bone(self, name: str, pivot: Tuple[float, float, float]):
        self.bones[name] = {"name": name, "pivot": list(pivot), "cubes": []}

    def add_cube(
        self,
        bone: str,
        name: str,
        origin: Tuple[float, float, float],
        size: Tuple[float, float, float],
        mat: str,
        rotation: Tuple[float, float, float] | None = None,
        pivot: Tuple[float, float, float] | None = None,
    ):
        cube = {
            "name": name,
            "origin": [round(v, 3) for v in origin],
            "size": [round(v, 3) for v in size],
            "mat": mat,
        }
        if rotation is not None:
            cube["rotation"] = [round(v, 2) for v in rotation]
            cube["pivot"] = [round(v, 3) for v in (pivot if pivot else [origin[i] + size[i] * 0.5 for i in range(3)])]
        self.bones[bone]["cubes"].append(cube)

    def pack_and_export(self) -> Tuple[Path, Path, List[dict]]:
        # Allocate unique per-face UV rectangles with 2px gutter to prevent mip bleeding
        S = self.uv_scale
        gutter = 2
        items = []
        for bname, b in self.bones.items():
            for ci, c in enumerate(b["cubes"]):
                sx, sy, sz = c["size"]
                faces = {
                    "north": (max(2, int(round(sx * S))), max(2, int(round(sy * S)))),
                    "south": (max(2, int(round(sx * S))), max(2, int(round(sy * S)))),
                    "east":  (max(2, int(round(sz * S))), max(2, int(round(sy * S)))),
                    "west":  (max(2, int(round(sz * S))), max(2, int(round(sy * S)))),
                    "up":    (max(2, int(round(sx * S))), max(2, int(round(sz * S)))),
                    "down":  (max(2, int(round(sx * S))), max(2, int(round(sz * S)))),
                }
                c["_uv"] = {}
                for fname, (fw, fh) in faces.items():
                    items.append((fh, fw, bname, ci, fname, c["mat"], c["name"]))

        # Shelf-pack tallest first
        items.sort(key=lambda t: (-t[0], -t[1]))
        cx, cy, shelf_h = gutter, gutter, 0
        packed_rects = []
        for fh, fw, bname, ci, fname, mat, cname in items:
            if cx + fw + gutter > self.tex_size:
                cx = gutter
                cy += shelf_h + gutter
                shelf_h = 0
            if cy + fh + gutter > self.tex_size:
                raise RuntimeError(f"Atlas overflow in {self.model_name}: increase tex_size or reduce uv_scale")
            cube = self.bones[bname]["cubes"][ci]
            # Bedrock UP/DOWN face orientation works identically with standard positive uv_size
            cube["_uv"][fname] = {"uv": [cx, cy], "uv_size": [fw, fh]}
            packed_rects.append({
                "x": cx, "y": cy, "w": fw, "h": fh,
                "mat": mat, "face": fname, "name": cname, "bone": bname,
            })
            cx += fw + gutter
            shelf_h = max(shelf_h, fh)

        # Build Bedrock 1.12.0 .geo.json
        geo_bones = []
        for b in self.bones.values():
            gcubes = []
            for c in b["cubes"]:
                gc = {
                    "origin": c["origin"],
                    "size": c["size"],
                    "uv": c["_uv"],
                }
                if "rotation" in c:
                    gc["rotation"] = c["rotation"]
                    gc["pivot"] = c["pivot"]
                gcubes.append(gc)
            geo_bones.append({"name": b["name"], "pivot": b["pivot"], "cubes": gcubes})

        geo = {
            "format_version": "1.12.0",
            "minecraft:geometry": [{
                "description": {
                    "identifier": f"geometry.{self.model_name}",
                    "texture_width": self.tex_size,
                    "texture_height": self.tex_size,
                    "visible_bounds_width": 3,
                    "visible_bounds_height": 3.5,
                    "visible_bounds_offset": [0, 1.25, 0],
                },
                "bones": geo_bones,
            }],
        }
        geo_path = GEO_DIR / f"{self.model_name}.geo.json"
        geo_path.write_text(json.dumps(geo, indent=2), encoding="utf-8")

        # Build matching Blockbench .bbmodel archive so artist can inspect/edit in Blockbench!
        bb_elements = []
        bb_outliner = []
        for b in self.bones.values():
            g_uuid = str(uuid.uuid5(uuid.NAMESPACE_DNS, f"{self.model_name}.{b['name']}"))
            children = []
            for idx, c in enumerate(b["cubes"]):
                c_uuid = str(uuid.uuid5(uuid.NAMESPACE_DNS, f"{self.model_name}.{b['name']}.{idx}.{c['name']}"))
                ox, oy, oz = c["origin"]
                sx, sy, sz = c["size"]
                faces_bb = {}
                for fn, fuv in c["_uv"].items():
                    u0, v0 = fuv["uv"]
                    uw, vh = fuv["uv_size"]
                    faces_bb[fn] = {"uv": [u0, v0, u0 + uw, v0 + vh], "texture": 0}
                el = {
                    "name": c["name"],
                    "box_uv": False,
                    "rescale": False,
                    "locked": False,
                    "from": [ox, oy, oz],
                    "to": [round(ox + sx, 3), round(oy + sy, 3), round(oz + sz, 3)],
                    "origin": c.get("pivot", b["pivot"]),
                    "rotation": c.get("rotation", [0, 0, 0]),
                    "faces": faces_bb,
                    "type": "cube",
                    "uuid": c_uuid,
                }
                bb_elements.append(el)
                children.append(c_uuid)
            bb_outliner.append({
                "name": b["name"],
                "origin": b["pivot"],
                "color": 0,
                "uuid": g_uuid,
                "export": True,
                "mirror_uv": False,
                "isOpen": True,
                "locked": False,
                "visibility": True,
                "autouv": 0,
                "children": children,
            })

        bb = {
            "meta": {"format_version": "4.10", "model_format": "bedrock", "box_uv": False},
            "name": self.model_name,
            "model_identifier": f"geometry.{self.model_name}",
            "visible_box": [3, 3.5, 0],
            "resolution": {"width": self.tex_size, "height": self.tex_size},
            "elements": bb_elements,
            "outliner": bb_outliner,
            "textures": [],
        }
        bb_path = BB_DIR / f"{self.model_name}.bbmodel"
        bb_path.write_text(json.dumps(bb, indent=2), encoding="utf-8")
        return geo_path, bb_path, packed_rects


def paint_outfit_pbr(
    tex_name: str,
    rects: List[dict],
    palette: Dict[str, Tuple[Tuple[int, int, int], str, int, int]],
    seed: int,
    tex_size: int = 512,
) -> Path:
    """
    Paints 512x512 diffuse + LabPBR 1.3 (_n.png Sobel height normal, _s.png roughness/F0) for 3D outfit.
    palette[mat] = (rgb, pattern, smoothness_u8, f0_u8)
    """
    rng = random.Random(seed)
    diff = np.zeros((tex_size, tex_size, 4), dtype=np.uint8)
    spec = np.zeros((tex_size, tex_size, 4), dtype=np.uint8)
    height = np.full((tex_size, tex_size), 128.0, dtype=np.float32)

    for r in rects:
        x, y, w, h = r["x"], r["y"], r["w"], r["h"]
        rgb, pat, smooth, f0 = palette[r["mat"]]
        face_mul = {"up": 1.07, "down": 0.78, "north": 1.02, "south": 0.94, "east": 0.96, "west": 0.96}[r["face"]]
        col = shade(rgb, face_mul)[:3]
        fill_fabric_rect(diff, x, y, w, h, col, rng, pat, ao_edges=True)

        # Extra insignia / buckle / cross / chevron graphic detail on signature parts
        cname = r["name"]
        if "ifak" in cname and r["face"] == "south" and w >= 12 and h >= 10:
            # Crisp white medical cross on rear IFAK trauma pouch
            cx, cy = x + w // 2, y + h // 2
            cw = max(2, w // 6)
            cl = max(4, min(w, h) // 3)
            fill_fabric_rect(diff, cx - cw // 2, cy - cl, cw, cl * 2, (220, 224, 228), rng, "canvas", ao_edges=False)
            fill_fabric_rect(diff, cx - cl, cy - cw // 2, cl * 2, cw, (220, 224, 228), rng, "canvas", ao_edges=False)
        elif "brassard" in cname and r["face"] in ("east", "west") and w >= 12 and h >= 10:
            # Sager dark double-chevron stripe on burnt-orange brassard
            for dy in (h // 3, (h * 2) // 3):
                fill_fabric_rect(diff, x + 2, y + dy, w - 4, max(2, h // 8), (34, 34, 36), rng, "canvas", ao_edges=False)
        elif "watch_face" in cname and r["face"] in ("east", "west", "north"):
            # Subtle tactical digital LCD screen inside GPS watch bezel
            fill_fabric_rect(diff, x + 2, y + 2, max(2, w - 4), max(2, h - 4), (42, 62, 54), rng, "glass", ao_edges=False)
        elif "knee_pad" in cname and r["face"] == "north" and w >= 12 and h >= 12:
            # Molded articulation grooves on polymer knee pad
            draw_stitch_line(diff, x + 3, y + h // 3, x + w - 4, y + h // 3, shade(rgb, 0.55)[:3], step=1)
            draw_stitch_line(diff, x + 3, y + (h * 2) // 3, x + w - 4, y + (h * 2) // 3, shade(rgb, 0.55)[:3], step=1)
        elif "pouch" in cname and r["face"] in ("north", "south", "east", "west") and h >= 10:
            # Flap seam line across top third of utility pouch
            draw_stitch_line(diff, x + 2, y + h // 3, x + w - 3, y + h // 3, shade(rgb, 0.62)[:3], step=1)

        # LabPBR 1.3 _s channel: R=perceptual smoothness, G=F0/metalness, B=porosity, A=emission(255=none)
        spec[y:y + h, x:x + w, 0] = smooth
        spec[y:y + h, x:x + w, 1] = f0
        spec[y:y + h, x:x + w, 2] = 180 if pat in ("canvas", "knit", "ripstop") else 20
        spec[y:y + h, x:x + w, 3] = 255

        # Height from luminance + beveled frame border for crisp Sobel normals
        lum = (0.299 * diff[y:y + h, x:x + w, 0] + 0.587 * diff[y:y + h, x:x + w, 1] + 0.114 * diff[y:y + h, x:x + w, 2])
        height[y:y + h, x:x + w] = lum

    # True Sobel normal map (_n.png, LabPBR 1.3: R=Nx, G=Ny, B=AO, A=height)
    gx = np.zeros_like(height)
    gy = np.zeros_like(height)
    gx[:, 1:-1] = (height[:, 2:] - height[:, :-2]) * 0.65
    gy[1:-1, :] = (height[2:, :] - height[:-2, :]) * 0.65
    nz = np.full_like(height, 28.0)
    inv_len = 1.0 / np.sqrt(gx * gx + gy * gy + nz * nz)
    nx = np.clip((-gx * inv_len * 0.5 + 0.5) * 255.0, 0, 255).astype(np.uint8)
    ny = np.clip((-gy * inv_len * 0.5 + 0.5) * 255.0, 0, 255).astype(np.uint8)
    norm = np.zeros((tex_size, tex_size, 4), dtype=np.uint8)
    norm[:, :, 0] = nx
    norm[:, :, 1] = ny
    norm[:, :, 2] = 240  # clean AO
    norm[:, :, 3] = np.clip(height, 1, 255).astype(np.uint8)

    out_diff = EQ_TEX_DIR / f"{tex_name}.png"
    Image.fromarray(diff, mode="RGBA").save(out_diff)
    Image.fromarray(norm, mode="RGBA").save(EQ_TEX_DIR / f"{tex_name}_n.png")
    Image.fromarray(spec, mode="RGBA").save(EQ_TEX_DIR / f"{tex_name}_s.png")
    return out_diff


# --- 4 SCULPTED 3D OUTFIT GEOMETRY DEFINITIONS ---

def build_refugee_outfit() -> List[dict]:
    b = OutfitBuilder("npc_refugee_outfit", tex_size=512, uv_scale=8)
    for bn, pv in [
        ("outfitHeadTop", (0, 24, 0)),
        ("outfitHeadFace", (0, 24, 0)),
        ("outfitBodyCollar", (0, 24, 0)),
        ("outfitBodyBelt", (0, 24, 0)),
        ("outfitRightArm", (-5, 22, 0)),
        ("outfitLeftArm", (5, 22, 0)),
        ("outfitRightLeg", (-2, 12, 0)),
        ("outfitLeftLeg", (2, 12, 0)),
    ]:
        b.add_bone(bn, pv)

    # 3D messy dark hair crown + bangs (hides when wearing helmet/headset)
    b.add_cube("outfitHeadTop", "hair_crown", (-4.35, 30.8, -4.35), (8.7, 1.55, 8.7), "hair")
    b.add_cube("outfitHeadTop", "hair_bangs_l", (-3.8, 29.5, -4.55), (4.4, 1.4, 0.65), "hair")
    b.add_cube("outfitHeadTop", "hair_bangs_r", (0.8, 29.8, -4.5), (3.1, 1.1, 0.55), "hair")
    b.add_cube("outfitHeadTop", "hair_back", (-4.3, 25.8, 3.85), (8.6, 5.2, 0.6), "hair")

    # 3D knitted olive-gray scarf wrapped around neck + dangling front tail + 3D folded winter hood behind shoulders!
    b.add_cube("outfitBodyCollar", "scarf_front", (-4.4, 21.8, -2.95), (8.8, 2.35, 1.15), "scarf")
    b.add_cube("outfitBodyCollar", "scarf_side_r", (-4.6, 22.0, -2.5), (0.85, 2.15, 5.0), "scarf")
    b.add_cube("outfitBodyCollar", "scarf_side_l", (3.75, 22.0, -2.5), (0.85, 2.15, 5.0), "scarf")
    b.add_cube("outfitBodyCollar", "scarf_tail", (1.2, 17.6, -3.05), (1.75, 4.4, 0.65), "scarf")
    # Stepped 3D folded winter parka hood behind neck
    b.add_cube("outfitBodyCollar", "hood_upper", (-4.1, 21.6, 1.95), (8.2, 2.6, 1.85), "parka")
    b.add_cube("outfitBodyCollar", "hood_fold", (-3.5, 20.1, 2.15), (7.0, 1.6, 2.2), "parka_dark")
    b.add_cube("outfitBodyCollar", "hood_tip", (-2.6, 19.2, 2.35), (5.2, 1.0, 1.55), "parka_dark")

    # 3D worn canvas belt + metal buckle + right-hip sling pouch
    b.add_cube("outfitBodyBelt", "belt_front", (-4.35, 12.6, -2.42), (8.7, 1.35, 0.52), "belt")
    b.add_cube("outfitBodyBelt", "belt_back", (-4.35, 12.6, 1.90), (8.7, 1.35, 0.52), "belt")
    b.add_cube("outfitBodyBelt", "belt_r", (-4.42, 12.6, -2.1), (0.52, 1.35, 4.2), "belt")
    b.add_cube("outfitBodyBelt", "belt_l", (3.90, 12.6, -2.1), (0.52, 1.35, 4.2), "belt")
    b.add_cube("outfitBodyBelt", "belt_buckle", (-0.95, 12.45, -2.65), (1.9, 1.65, 0.4), "metal")
    b.add_cube("outfitBodyBelt", "hip_sling_pouch", (-4.65, 10.6, -2.85), (2.7, 3.1, 1.65), "pouch")
    b.add_cube("outfitBodyBelt", "hip_sling_flap", (-4.75, 12.3, -2.95), (2.9, 1.4, 1.75), "pouch_dark")

    # 3D Parka cuffs + patched elbows
    b.add_cube("outfitRightArm", "r_cuff", (-8.38, 14.3, -2.38), (4.76, 1.35, 4.76), "parka_dark")
    b.add_cube("outfitRightArm", "r_elbow_patch", (-8.35, 16.6, -1.2), (0.45, 2.3, 2.6), "patch")
    b.add_cube("outfitLeftArm", "l_cuff", (3.62, 14.3, -2.38), (4.76, 1.35, 4.76), "parka_dark")
    b.add_cube("outfitLeftArm", "l_elbow_patch", (7.90, 16.6, -1.2), (0.45, 2.3, 2.6), "patch")

    # 3D Cargo leg pockets, stitched right knee patch & leather boot cuffs
    b.add_cube("outfitRightLeg", "r_cargo_pouch", (-4.42, 6.2, -1.35), (0.52, 2.9, 2.7), "pants_dark")
    b.add_cube("outfitRightLeg", "r_knee_patch", (-3.3, 4.8, -2.32), (2.5, 1.8, 0.4), "patch")
    b.add_cube("outfitRightLeg", "r_boot_cuff", (-4.32, 2.7, -2.32), (4.64, 1.1, 4.64), "boot")
    b.add_cube("outfitLeftLeg", "l_cargo_pouch", (3.90, 6.2, -1.35), (0.52, 2.9, 2.7), "pants_dark")
    b.add_cube("outfitLeftLeg", "l_boot_cuff", (-0.32, 2.7, -2.32), (4.64, 1.1, 4.64), "boot")

    _, _, rects = b.pack_and_export()
    return rects


def build_militia_outfit() -> List[dict]:
    b = OutfitBuilder("npc_militia_outfit", tex_size=512, uv_scale=8)
    for bn, pv in [
        ("outfitHeadTop", (0, 24, 0)),
        ("outfitHeadFace", (0, 24, 0)),
        ("outfitBodyCollar", (0, 24, 0)),
        ("outfitBodyBelt", (0, 24, 0)),
        ("outfitRightArm", (-5, 22, 0)),
        ("outfitLeftArm", (5, 22, 0)),
        ("outfitRightLeg", (-2, 12, 0)),
        ("outfitLeftLeg", (2, 12, 0)),
    ]:
        b.add_bone(bn, pv)

    # 3D Sculpted ribbed knit charcoal beanie (hides cleanly when wearing helmet/headset)
    b.add_cube("outfitHeadTop", "beanie_rib_band", (-4.5, 29.4, -4.5), (9.0, 1.65, 9.0), "beanie_rim")
    b.add_cube("outfitHeadTop", "beanie_dome", (-4.25, 31.0, -4.25), (8.5, 1.4, 8.5), "beanie")
    b.add_cube("outfitHeadTop", "beanie_crown", (-3.5, 32.35, -3.5), (7.0, 0.55, 7.0), "beanie")

    # 3D Gorka upturned collar + folded rear hood
    b.add_cube("outfitBodyCollar", "gorka_collar_f", (-4.3, 22.3, -2.55), (8.6, 1.85, 0.75), "gorka_olive")
    b.add_cube("outfitBodyCollar", "gorka_hood_back", (-3.9, 21.4, 1.95), (7.8, 2.65, 1.75), "gorka_khaki")
    b.add_cube("outfitBodyCollar", "gorka_hood_fold", (-3.1, 20.1, 2.2), (6.2, 1.4, 1.95), "gorka_olive")

    # 3D Heavy canvas battle belt with 4 front/side ammo pouches + rear buttpack
    b.add_cube("outfitBodyBelt", "belt_f", (-4.35, 12.6, -2.42), (8.7, 1.45, 0.52), "belt")
    b.add_cube("outfitBodyBelt", "belt_b", (-4.35, 12.6, 1.90), (8.7, 1.45, 0.52), "belt")
    b.add_cube("outfitBodyBelt", "belt_r", (-4.42, 12.6, -2.1), (0.52, 1.45, 4.2), "belt")
    b.add_cube("outfitBodyBelt", "belt_l", (3.90, 12.6, -2.1), (0.52, 1.45, 4.2), "belt")
    b.add_cube("outfitBodyBelt", "buckle", (-0.85, 12.45, -2.68), (1.7, 1.7, 0.4), "metal")
    b.add_cube("outfitBodyBelt", "mag_pouch_fr", (-3.9, 11.7, -3.2), (2.2, 2.9, 1.1), "pouch")
    b.add_cube("outfitBodyBelt", "mag_pouch_fl", (1.7, 11.7, -3.2), (2.2, 2.9, 1.1), "pouch")
    b.add_cube("outfitBodyBelt", "rear_buttpack", (-2.6, 11.6, 2.15), (5.2, 2.9, 1.5), "pouch")
    b.add_cube("outfitBodyBelt", "side_canteen", (3.95, 11.5, -0.6), (1.25, 2.8, 1.9), "gorka_olive")

    # 3D Bright moss-green identification armband on left upper bicep + reinforced olive elbow pads
    b.add_cube("outfitLeftArm", "militia_armband", (3.55, 18.8, -2.45), (4.9, 2.1, 4.9), "armband")
    b.add_cube("outfitLeftArm", "l_elbow_pad", (7.88, 16.4, -1.2), (0.5, 2.3, 2.5), "gorka_olive")
    b.add_cube("outfitRightArm", "r_shoulder_pocket", (-8.38, 18.7, -1.2), (0.52, 2.5, 2.4), "gorka_olive")
    b.add_cube("outfitRightArm", "r_elbow_pad", (-8.38, 16.4, -1.2), (0.5, 2.3, 2.5), "gorka_olive")

    # 3D Strapped dark rubber knee pads (both legs) + cargo pockets
    for bone, x_off, x_side in [("outfitRightLeg", -3.45, -4.42), ("outfitLeftLeg", 0.55, 3.90)]:
        b.add_cube(bone, f"{bone}_knee_pad", (x_off, 4.6, -2.65), (2.9, 2.75, 0.8), "rubber")
        b.add_cube(bone, f"{bone}_strap_top", (x_off - 0.8, 6.45, -2.28), (4.5, 0.65, 4.56), "strap")
        b.add_cube(bone, f"{bone}_strap_bot", (x_off - 0.8, 4.75, -2.28), (4.5, 0.65, 4.56), "strap")
        b.add_cube(bone, f"{bone}_cargo_pouch", (x_side, 7.2, -1.3), (0.52, 2.7, 2.6), "gorka_khaki")

    _, _, rects = b.pack_and_export()
    return rects


def build_sager_outfit() -> List[dict]:
    b = OutfitBuilder("npc_sager_outfit", tex_size=512, uv_scale=8)
    for bn, pv in [
        ("outfitHeadTop", (0, 24, 0)),
        ("outfitHeadFace", (0, 24, 0)),
        ("outfitBodyCollar", (0, 24, 0)),
        ("outfitBodyBelt", (0, 24, 0)),
        ("outfitRightArm", (-5, 22, 0)),
        ("outfitLeftArm", (5, 22, 0)),
        ("outfitRightLeg", (-2, 12, 0)),
        ("outfitLeftLeg", (2, 12, 0)),
    ]:
        b.add_bone(bn, pv)

    # 3D Forehead ballistic dust goggles + wraparound strap (hides when wearing helmet/headset)
    b.add_cube("outfitHeadTop", "goggle_strap_b", (-4.35, 29.7, 3.85), (8.7, 1.3, 0.55), "strap")
    b.add_cube("outfitHeadTop", "goggle_strap_r", (-4.42, 29.7, -4.1), (0.55, 1.3, 8.2), "strap")
    b.add_cube("outfitHeadTop", "goggle_strap_l", (3.87, 29.7, -4.1), (0.55, 1.3, 8.2), "strap")
    b.add_cube("outfitHeadTop", "goggle_frame", (-3.85, 29.2, -4.95), (7.7, 2.35, 1.15), "goggle_frame")
    b.add_cube("outfitHeadTop", "goggle_lens_r", (-3.3, 29.65, -5.08), (2.9, 1.45, 0.35), "goggle_lens")
    b.add_cube("outfitHeadTop", "goggle_lens_l", (0.4, 29.65, -5.08), (2.9, 1.45, 0.35), "goggle_lens")

    # 3D Standing combat shirt collar
    b.add_cube("outfitBodyCollar", "collar_f", (-4.25, 22.8, -2.42), (8.5, 1.45, 0.55), "tan")
    b.add_cube("outfitBodyCollar", "collar_b", (-4.25, 22.8, 1.88), (8.5, 1.65, 0.55), "tan")
    b.add_cube("outfitBodyCollar", "collar_r", (-4.35, 22.8, -2.1), (0.5, 1.55, 4.2), "olive")
    b.add_cube("outfitBodyCollar", "collar_l", (3.85, 22.8, -2.1), (0.5, 1.55, 4.2), "olive")

    # 3D Tactical gun belt + rear dump pouch + Cobra metal buckle
    b.add_cube("outfitBodyBelt", "belt_f", (-4.35, 12.6, -2.42), (8.7, 1.35, 0.52), "strap")
    b.add_cube("outfitBodyBelt", "belt_b", (-4.35, 12.6, 1.90), (8.7, 1.35, 0.52), "strap")
    b.add_cube("outfitBodyBelt", "belt_r", (-4.42, 12.6, -2.1), (0.52, 1.35, 4.2), "strap")
    b.add_cube("outfitBodyBelt", "belt_l", (3.90, 12.6, -2.1), (0.52, 1.35, 4.2), "strap")
    b.add_cube("outfitBodyBelt", "cobra_buckle", (-0.85, 12.5, -2.66), (1.7, 1.55, 0.38), "metal")
    b.add_cube("outfitBodyBelt", "dump_pouch", (1.2, 11.2, 2.15), (2.8, 3.2, 1.45), "olive")
    b.add_cube("outfitBodyBelt", "rear_med_pouch", (-2.6, 11.8, 2.15), (2.4, 2.3, 1.15), "tan")

    # 3D Burnt-orange Sager chevron brassard on right upper bicep + rolled sleeve cuffs + armored knuckle guards
    b.add_cube("outfitRightArm", "sager_brassard", (-8.46, 18.6, -2.46), (4.92, 2.45, 4.92), "brassard")
    b.add_cube("outfitRightArm", "r_rolled_cuff", (-8.38, 16.5, -2.38), (4.76, 1.2, 4.76), "olive")
    b.add_cube("outfitRightArm", "r_knuckle_guard", (-8.32, 13.0, -2.32), (4.64, 0.85, 4.64), "rubber")
    b.add_cube("outfitLeftArm", "l_shoulder_pouch", (7.88, 18.8, -1.2), (0.55, 2.6, 2.4), "olive")
    b.add_cube("outfitLeftArm", "l_rolled_cuff", (3.62, 16.5, -2.38), (4.76, 1.2, 4.76), "olive")
    b.add_cube("outfitLeftArm", "l_knuckle_guard", (3.68, 13.0, -2.32), (4.64, 0.85, 4.64), "rubber")

    # 3D Molded drop-leg holster on right thigh + hard-shell coyote knee pads on both legs!
    b.add_cube("outfitRightLeg", "drop_leg_strap1", (-4.32, 9.2, -2.32), (4.64, 0.7, 4.64), "strap")
    b.add_cube("outfitRightLeg", "drop_leg_strap2", (-4.32, 7.6, -2.32), (4.64, 0.7, 4.64), "strap")
    b.add_cube("outfitRightLeg", "drop_leg_holster", (-5.25, 6.9, -1.25), (1.15, 3.6, 2.45), "rubber")
    b.add_cube("outfitRightLeg", "pistol_grip_top", (-5.05, 10.2, -0.35), (0.85, 1.2, 1.45), "metal")
    for bone, x_off in [("outfitRightLeg", -3.4), ("outfitLeftLeg", 0.6)]:
        b.add_cube(bone, f"{bone}_knee_pad", (x_off, 4.5, -2.62), (2.8, 2.8, 0.78), "tan_hard")
        b.add_cube(bone, f"{bone}_boot_collar", (x_off - 0.9, 3.1, -2.3), (4.6, 0.85, 4.6), "tan")

    _, _, rects = b.pack_and_export()
    return rects


def build_operator_outfit() -> List[dict]:
    b = OutfitBuilder("npc_operator_outfit", tex_size=512, uv_scale=8)
    for bn, pv in [
        ("outfitHeadTop", (0, 24, 0)),
        ("outfitHeadFace", (0, 24, 0)),
        ("outfitBodyCollar", (0, 24, 0)),
        ("outfitBodyBelt", (0, 24, 0)),
        ("outfitRightArm", (-5, 22, 0)),
        ("outfitLeftArm", (5, 22, 0)),
        ("outfitRightLeg", (-2, 12, 0)),
        ("outfitLeftLeg", (2, 12, 0)),
    ]:
        b.add_bone(bn, pv)

    # 3D Clean-cut hair crown (auto-hides under helmets/headsets)
    b.add_cube("outfitHeadTop", "op_hair_top", (-4.2, 31.3, -4.2), (8.4, 0.95, 8.4), "hair")

    # 3D Ballistic shooting glasses + contoured 3D half-face tactical mesh mask (STAYS ON cleanly under AS-EXFIL helmet!)
    b.add_cube("outfitHeadFace", "glasses_bridge", (-3.95, 28.0, -4.52), (7.9, 0.55, 0.6), "rubber")
    b.add_cube("outfitHeadFace", "glasses_lens_r", (-3.65, 26.85, -4.62), (3.1, 1.35, 0.45), "goggle_lens")
    b.add_cube("outfitHeadFace", "glasses_lens_l", (0.55, 26.85, -4.62), (3.1, 1.35, 0.45), "goggle_lens")
    b.add_cube("outfitHeadFace", "glasses_arm_r", (-4.32, 27.65, -4.2), (0.42, 0.55, 5.4), "rubber")
    b.add_cube("outfitHeadFace", "glasses_arm_l", (3.90, 27.65, -4.2), (0.42, 0.55, 5.4), "rubber")
    b.add_cube("outfitHeadFace", "mesh_mask_front", (-3.4, 24.15, -4.68), (6.8, 2.55, 0.85), "mesh")
    b.add_cube("outfitHeadFace", "mesh_mask_nose", (-1.1, 25.4, -4.92), (2.2, 1.45, 0.55), "rubber")
    b.add_cube("outfitHeadFace", "mesh_mask_cheek_r", (-4.28, 24.3, -4.2), (0.55, 2.1, 3.6), "mesh")
    b.add_cube("outfitHeadFace", "mesh_mask_cheek_l", (3.73, 24.3, -4.2), (0.55, 2.1, 3.6), "mesh")

    # 3D Zippered standing Crye G3 combat collar
    b.add_cube("outfitBodyCollar", "crye_collar_f", (-4.25, 22.9, -2.38), (8.5, 1.35, 0.52), "shirt")
    b.add_cube("outfitBodyCollar", "crye_collar_b", (-4.25, 22.9, 1.88), (8.5, 1.5, 0.52), "shirt")
    b.add_cube("outfitBodyCollar", "crye_collar_r", (-4.32, 22.9, -2.05), (0.48, 1.4, 4.1), "sleeve")
    b.add_cube("outfitBodyCollar", "crye_collar_l", (3.84, 22.9, -2.05), (0.48, 1.4, 4.1), "sleeve")

    # 3D Low-profile battle belt + twin pistol mag pouches (left hip) + rear IFAK trauma pouch + compact right holster
    b.add_cube("outfitBodyBelt", "battle_belt_f", (-4.32, 12.6, -2.4), (8.64, 1.3, 0.5), "strap")
    b.add_cube("outfitBodyBelt", "battle_belt_b", (-4.32, 12.6, 1.9), (8.64, 1.3, 0.5), "strap")
    b.add_cube("outfitBodyBelt", "battle_belt_r", (-4.4, 12.6, -2.05), (0.5, 1.3, 4.1), "strap")
    b.add_cube("outfitBodyBelt", "battle_belt_l", (3.9, 12.6, -2.05), (0.5, 1.3, 4.1), "strap")
    b.add_cube("outfitBodyBelt", "belt_buckle", (-0.8, 12.5, -2.62), (1.6, 1.5, 0.35), "metal")
    b.add_cube("outfitBodyBelt", "pistol_mag_1", (1.6, 12.0, -3.15), (1.1, 2.5, 0.9), "rubber")
    b.add_cube("outfitBodyBelt", "pistol_mag_2", (2.95, 12.0, -3.15), (1.1, 2.5, 0.9), "rubber")
    b.add_cube("outfitBodyBelt", "rear_ifak", (-2.25, 11.75, 2.15), (4.5, 2.7, 1.35), "pouch")
    b.add_cube("outfitBodyBelt", "compact_holster", (-5.0, 10.6, -0.7), (0.95, 3.1, 1.9), "rubber")

    # 3D Crye shoulder Velcro pockets + faction morale patches + rolled cuffs + left-wrist tactical GPS watch!
    b.add_cube("outfitRightArm", "r_shoulder_pocket", (-8.42, 18.6, -1.45), (0.55, 3.3, 2.9), "sleeve")
    b.add_cube("outfitRightArm", "r_velcro_patch", (-8.62, 19.3, -1.1), (0.3, 1.8, 2.2), "insignia")
    b.add_cube("outfitRightArm", "r_cuff_roll", (-8.34, 16.5, -2.34), (4.68, 1.1, 4.68), "sleeve")
    b.add_cube("outfitLeftArm", "l_shoulder_pocket", (7.87, 18.6, -1.45), (0.55, 3.3, 2.9), "sleeve")
    b.add_cube("outfitLeftArm", "l_velcro_patch", (8.32, 19.3, -1.1), (0.3, 1.8, 2.2), "insignia")
    b.add_cube("outfitLeftArm", "l_cuff_roll", (3.66, 16.5, -2.34), (4.68, 1.1, 4.68), "sleeve")
    b.add_cube("outfitLeftArm", "gps_watch_strap", (3.68, 14.75, -2.32), (4.64, 0.72, 4.64), "strap")
    b.add_cube("outfitLeftArm", "gps_watch_face", (7.95, 14.55, -0.85), (0.62, 1.15, 1.65), "watch")

    # 3D Articulated polymer knee pads + dual thigh cargo pockets + boot rims
    for bone, x_pad, x_side in [("outfitRightLeg", -3.4, -4.4), ("outfitLeftLeg", 0.6, 3.9)]:
        b.add_cube(bone, f"{bone}_knee_pad", (x_pad, 4.65, -2.62), (2.8, 2.75, 0.78), "rubber")
        b.add_cube(bone, f"{bone}_knee_band", (x_pad - 0.9, 5.2, -2.26), (4.6, 1.35, 4.52), "strap")
        b.add_cube(bone, f"{bone}_front_pocket", (x_pad - 0.1, 8.2, -2.42), (2.9, 2.4, 0.55), "pants")
        b.add_cube(bone, f"{bone}_side_pocket", (x_side, 6.8, -1.3), (0.52, 2.9, 2.6), "pants")
        b.add_cube(bone, f"{bone}_boot_rim", (x_pad - 0.9, 2.75, -2.3), (4.6, 0.85, 4.6), "rubber")

    _, _, rects = b.pack_and_export()
    return rects


def main():
    print("=== 1. Building 7x 256x256 HD Minecraft Character Skins ===")
    for fid, spec in SKIN_SPECS.items():
        p = build_hd_skin(fid, spec)
        print(f"  [OK] {p.relative_to(ROOT)} (256x256)")

    print("\n=== 2. Building 4x 3D Bedrock Volumetric Outfits + .bbmodel + 7x LabPBR 1.3 Textures ===")
    refugee_rects = build_refugee_outfit()
    paint_outfit_pbr("npc_refugee_outfit", refugee_rects, {
        "hair":       ((44, 40, 36),   "knit",    20, 10),
        "scarf":      ((116, 120, 104),"knit",    18, 8),
        "parka":      ((92, 108, 122), "canvas",  28, 12),
        "parka_dark": ((72, 86, 98),   "canvas",  26, 12),
        "belt":       ((134, 126, 98), "canvas",  24, 10),
        "metal":      ((148, 152, 156),"metal",  185, 235),
        "pouch":      ((128, 122, 98), "canvas",  24, 10),
        "pouch_dark": ((104, 98, 78),  "canvas",  22, 10),
        "patch":      ((78, 82, 86),   "canvas",  22, 10),
        "pants_dark": ((106, 94, 74),  "canvas",  24, 10),
        "boot":       ((88, 64, 46),   "canvas",  52, 16),
    }, seed=1001)
    print(f"  [OK] npc_refugee_outfit ({len(refugee_rects)//6} cubes)")

    militia_rects = build_militia_outfit()
    paint_outfit_pbr("npc_militia_outfit", militia_rects, {
        "beanie":     ((58, 62, 66),   "knit",    18, 8),
        "beanie_rim": ((48, 52, 56),   "knit",    16, 8),
        "gorka_olive":((70, 84, 58),   "canvas",  26, 10),
        "gorka_khaki":((126, 122, 92), "canvas",  26, 10),
        "belt":       ((110, 106, 78), "canvas",  24, 10),
        "metal":      ((142, 146, 150),"metal",  180, 232),
        "pouch":      ((120, 116, 86), "canvas",  24, 10),
        "armband":    ((78, 152, 62),  "canvas",  32, 10),
        "rubber":     ((48, 50, 52),   "ripstop", 92, 24),
        "strap":      ((40, 42, 40),   "canvas",  30, 12),
    }, seed=2002)
    print(f"  [OK] npc_militia_outfit ({len(militia_rects)//6} cubes)")

    sager_rects = build_sager_outfit()
    paint_outfit_pbr("npc_sager_armed_outfit", sager_rects, {
        "strap":        ((42, 44, 42),   "canvas",  30, 12),
        "goggle_frame": ((50, 52, 54),   "ripstop", 95, 24),
        "goggle_lens":  ((34, 40, 44),   "glass",  225, 38),
        "tan":          ((138, 126, 98), "ripstop", 28, 12),
        "tan_hard":     ((134, 120, 90), "ripstop", 96, 24),
        "olive":        ((94, 106, 72),  "ripstop", 28, 12),
        "metal":        ((130, 134, 138),"metal",  185, 235),
        "brassard":     ((206, 118, 36), "canvas",  34, 12),
        "rubber":       ((44, 46, 48),   "ripstop", 98, 24),
    }, seed=3003)
    print(f"  [OK] npc_sager_outfit ({len(sager_rects)//6} cubes)")

    op_rects = build_operator_outfit()
    op_variants = {
        "npc_fx_squad_outfit": (
            (36, 36, 38), (76, 86, 98), (54, 58, 62), (88, 96, 104), (92, 128, 162), (68, 72, 76), 4004
        ),
        "npc_as_defense_outfit": (
            (34, 34, 36), (54, 58, 54), (44, 48, 44), (52, 56, 52), (186, 158, 78), (58, 62, 56), 5005
        ),
        "npc_ai_player_outfit": (
            (52, 44, 38), (106, 108, 106), (86, 84, 76), (96, 88, 72), (134, 108, 158), (82, 78, 68), 6006
        ),
        "npc_boss_outfit": (
            (28, 28, 30), (42, 40, 42), (96, 36, 36), (44, 42, 44), (196, 56, 52), (48, 38, 40), 7007
        ),
    }
    for tname, (hair, shirt, sleeve, pants, insig, pouch, sd) in op_variants.items():
        paint_outfit_pbr(tname, op_rects, {
            "hair":        (hair,           "knit",    20, 10),
            "rubber":      ((40, 42, 46),   "ripstop", 98, 24),
            "goggle_lens": ((32, 38, 44),   "glass",  230, 40),
            "mesh":        ((50, 52, 56),   "mesh",    45, 16),
            "shirt":       (shirt,          "ripstop", 28, 12),
            "sleeve":      (sleeve,         "ripstop", 28, 12),
            "pants":       (pants,          "ripstop", 28, 12),
            "strap":       ((38, 40, 42),   "canvas",  32, 12),
            "metal":       ((136, 140, 144),"metal",  190, 235),
            "pouch":       (pouch,          "canvas",  26, 12),
            "insignia":    (insig,          "ripstop", 38, 14),
            "watch":       ((44, 48, 52),   "metal",  195, 225),
        }, seed=sd)
    print(f"  [OK] npc_operator_outfit ({len(op_rects)//6} cubes x 4 faction textures)")


if __name__ == "__main__":
    main()
