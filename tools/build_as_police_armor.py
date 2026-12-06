"""
Deep Combat AS Defense Police Tactical Armor Set Builder (AS防务 · 警务特勤套装)
Strictly adheres to MASTER_ACCEPTANCE_STANDARD (Modules B & G):
  - 4 independent sculpted 3D Bedrock armor models (.geo.json + archived .bbmodel):
      1. as_police_helmet   : AS-PASGT 警务防弹头盔 (matte black ballistic shell, brow-mounted dark tactical goggles,
                              dual ARC rails, rear counterweight + "AS" ID placard, Y-chinstrap, headset_pos/nvg_pos/visor_pos)
      2. as_police_vest     : AS-SPC 警务勤务防弹衣 (midnight navy BDU shirt + sleeves + raised "AS" shoulder shield patches,
                              matte black plate carrier with flat-top 45-deg beveled shoulder straps, 5-piece hollow buckles,
                              left shoulder speaker-mic + coiled wire, right chest bodycam, front/back "AS" placards,
                              triple front rifle mag pouches, waist duty belt + rear IFAK + hip police radio w/ whip antenna)
      3. as_police_leggings : AS-BDU 警务战术作训裤 (midnight navy tactical trousers, dual-strapped matte black SWAT knee pads,
                              3D side accordion cargo pockets, right-thigh drop-leg pistol holster + pistol grip)
      4. as_police_boots    : AS-TX 警务高帮战术靴 (matte black leather+nylon high-top SWAT boots, chunky serrated lug soles,
                              reinforced toe caps, speed-lace hooks, ankle collar & rear pull loops)
  - Shared 1024x1024 non-overlapping per-face UV atlas (box_uv: false) with crisp world-space fabric/polymer/metal shading
    + full LabPBR 1.3 normal (_n.png) & specular (_s.png) maps
  - Genuine 3D isometric left-22-deg rendered icons (64/128/item) + full 3-view showcase render
  - Item models (neoforge:separate_transforms) + DC-WS01 workbench recipes
"""

from __future__ import annotations

import json
import math
import random
import uuid
from pathlib import Path
from typing import Dict, List, Tuple

import numpy as np
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
GEO_DIR = ROOT / "src/main/resources/assets/fieldkit/models/equipment"
ITEM_MODEL_DIR = ROOT / "src/main/resources/assets/fieldkit/models/item"
EQ_TEX_DIR = ROOT / "src/main/resources/assets/fieldkit/textures/equipment"
ITEM_TEX_DIR = ROOT / "src/main/resources/assets/fieldkit/textures/item"
ICON_DIR = ROOT / "icons"
SHOWCASE_DIR = ROOT / "docs/showcase"
BB_DIR = ROOT / "models_source/armor"
RECIPE_DIR = ROOT / "src/main/resources/data/fieldkit/recipe/station/armor"

for d in (GEO_DIR, ITEM_MODEL_DIR, EQ_TEX_DIR, ITEM_TEX_DIR, ICON_DIR, SHOWCASE_DIR, BB_DIR, RECIPE_DIR):
    d.mkdir(parents=True, exist_ok=True)


# =============================================================================
# GEOMETRY & UV PACKING ENGINE
# =============================================================================

class ArmorSetBuilder:
    def __init__(self, tex_size: int = 1024, uv_scale: int = 8):
        self.tex_size = tex_size
        self.uv_scale = uv_scale
        self.pieces: Dict[str, dict] = {}
        self.rects: List[dict] = []

    def new_piece(self, piece_id: str, zh_name: str):
        self.pieces[piece_id] = {"id": piece_id, "zh": zh_name, "bones": {}}

    def add_bone(self, piece_id: str, name: str, pivot: Tuple[float, float, float], parent: str | None = None):
        self.pieces[piece_id]["bones"][name] = {
            "name": name,
            "pivot": [round(v, 3) for v in pivot],
            "parent": parent,
            "cubes": [],
        }

    def add_cube(
        self,
        piece_id: str,
        bone: str,
        name: str,
        origin: Tuple[float, float, float],
        size: Tuple[float, float, float],
        mat: str,
        rotation: Tuple[float, float, float] | None = None,
        pivot: Tuple[float, float, float] | None = None,
        decal: str | None = None,
    ):
        cube = {
            "name": name,
            "origin": [round(v, 3) for v in origin],
            "size": [round(v, 3) for v in size],
            "mat": mat,
            "decal": decal,
        }
        if rotation is not None:
            cube["rotation"] = [round(v, 2) for v in rotation]
            cube["pivot"] = [
                round(v, 3)
                for v in (pivot if pivot is not None else [origin[i] + size[i] * 0.5 for i in range(3)])
            ]
        self.pieces[piece_id]["bones"][bone]["cubes"].append(cube)

    def add_hollow_buckle(
        self, piece_id: str, bone: str, prefix: str,
        cx: float, cy: float, cz: float, w: float, h: float, d: float, mat: str = "metal"
    ):
        """5-piece 3D hollow quick-release tactical buckle per MASTER_ACCEPTANCE_STANDARD #8."""
        t = 0.24
        self.add_cube(piece_id, bone, f"{prefix}_top", (cx - w / 2, cy + h / 2 - t, cz - d / 2), (w, t, d), mat)
        self.add_cube(piece_id, bone, f"{prefix}_bot", (cx - w / 2, cy - h / 2, cz - d / 2), (w, t, d), mat)
        self.add_cube(piece_id, bone, f"{prefix}_l", (cx - w / 2, cy - h / 2 + t, cz - d / 2), (t, h - 2 * t, d), mat)
        self.add_cube(piece_id, bone, f"{prefix}_r", (cx + w / 2 - t, cy - h / 2 + t, cz - d / 2), (t, h - 2 * t, d), mat)
        self.add_cube(piece_id, bone, f"{prefix}_bar", (cx - w * 0.14, cy - h / 2 + t, cz - d / 2), (w * 0.28, h - 2 * t, d * 0.85), mat)

    def pack_all_uvs(self) -> List[dict]:
        """Shelf-packs every face of every cube across all 4 armor pieces onto one shared 1024x1024 atlas."""
        S = self.uv_scale
        gutter = 2
        items = []
        for pid, p in self.pieces.items():
            for bname, b in p["bones"].items():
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
                        items.append((fh, fw, pid, bname, ci, fname, c["mat"], c["name"], c.get("decal")))

        items.sort(key=lambda t: (-t[0], -t[1]))
        cx, cy, shelf_h = gutter, gutter, 0
        rects = []
        for fh, fw, pid, bname, ci, fname, mat, cname, decal in items:
            if cx + fw + gutter > self.tex_size:
                cx = gutter
                cy += shelf_h + gutter
                shelf_h = 0
            if cy + fh + gutter > self.tex_size:
                raise RuntimeError(f"1024x1024 atlas overflow at {pid}/{cname}/{fname}! Reduce uv_scale.")
            cube = self.pieces[pid]["bones"][bname]["cubes"][ci]
            cube["_uv"][fname] = {"uv": [cx, cy], "uv_size": [fw, fh]}
            rects.append({
                "x": cx, "y": cy, "w": fw, "h": fh,
                "pid": pid, "bone": bname, "name": cname,
                "mat": mat, "face": fname, "decal": decal,
            })
            cx += fw + gutter
            shelf_h = max(shelf_h, fh)

        self.rects = rects
        used_pct = (cy + shelf_h) / self.tex_size * 100.0
        print(f"  [UV] Packed {len(rects)} unique faces across 4 armor pieces onto {self.tex_size}x{self.tex_size} ({used_pct:.1f}% height)")
        return rects

    def export_geos_and_bbmodels(self):
        for pid, p in self.pieces.items():
            geo_bones = []
            bb_elements = []
            bb_outliner = []
            total_cubes = 0

            for bname, b in p["bones"].items():
                gcubes = []
                g_uuid = str(uuid.uuid5(uuid.NAMESPACE_DNS, f"fieldkit.{pid}.{bname}"))
                children = []
                for idx, c in enumerate(b["cubes"]):
                    total_cubes += 1
                    gc = {"origin": c["origin"], "size": c["size"], "uv": c["_uv"]}
                    if "rotation" in c:
                        gc["rotation"] = c["rotation"]
                        gc["pivot"] = c["pivot"]
                    gcubes.append(gc)

                    c_uuid = str(uuid.uuid5(uuid.NAMESPACE_DNS, f"fieldkit.{pid}.{bname}.{idx}.{c['name']}"))
                    ox, oy, oz = c["origin"]
                    sx, sy, sz = c["size"]
                    faces_bb = {
                        fn: {"uv": [fuv["uv"][0], fuv["uv"][1], fuv["uv"][0] + fuv["uv_size"][0], fuv["uv"][1] + fuv["uv_size"][1]], "texture": 0}
                        for fn, fuv in c["_uv"].items()
                    }
                    bb_elements.append({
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
                    })
                    children.append(c_uuid)

                gb = {"name": bname, "pivot": b["pivot"], "cubes": gcubes}
                if b["parent"]:
                    gb["parent"] = b["parent"]
                geo_bones.append(gb)

                bb_outliner.append({
                    "name": bname,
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

            geo = {
                "format_version": "1.12.0",
                "minecraft:geometry": [{
                    "description": {
                        "identifier": f"geometry.{pid}",
                        "texture_width": self.tex_size,
                        "texture_height": self.tex_size,
                        "visible_bounds_width": 3,
                        "visible_bounds_height": 3.5,
                        "visible_bounds_offset": [0, 1.25, 0],
                    },
                    "bones": geo_bones,
                }],
            }
            (GEO_DIR / f"{pid}.geo.json").write_text(json.dumps(geo, indent=2), encoding="utf-8")

            bb_path = BB_DIR / f"{pid}.bbmodel"
            bb = {
                "meta": {"format_version": "4.10", "model_format": "bedrock", "box_uv": False},
                "name": p["zh"],
                "model_identifier": f"geometry.{pid}",
                "visible_box": [3, 3.5, 0],
                "resolution": {"width": self.tex_size, "height": self.tex_size},
                "elements": bb_elements,
                "outliner": bb_outliner,
                "textures": [],
            }
            bb_path.write_text(json.dumps(bb, indent=2), encoding="utf-8")
            print(f"  [GEO+BB] {pid}: {total_cubes} sculpted cubes")


# =============================================================================
# 4-PIECE SCULPTED AS DEFENSE POLICE TACTICAL SET
# =============================================================================

def define_as_police_set() -> ArmorSetBuilder:
    b = ArmorSetBuilder(tex_size=1024, uv_scale=8)

    # -------------------------------------------------------------------------
    # 1. AS-PASGT 警务防弹头盔 (as_police_helmet)
    #    Matte black police ballistic shell + brow-mounted tilted dark tactical goggles +
    #    dual ARC rails + rear counterweight battery pack w/ "AS" placard + Y-chinstrap
    #    Standard anchor bones: headset_pos, default_headset, nvg_pos, visor_pos
    # -------------------------------------------------------------------------
    p = "as_police_helmet"
    b.new_piece(p, "AS-PASGT 警务防弹头盔")
    b.add_bone(p, "armorHead", (0, 24, 0))
    b.add_bone(p, "headset_pos", (0, 24, 0), parent="armorHead")
    b.add_bone(p, "default_headset", (0, 24, 0), parent="headset_pos")
    b.add_bone(p, "nvg_pos", (0, 30.95, -5.24), parent="armorHead")
    b.add_bone(p, "visor_pos", (0, 29.60, -4.65), parent="armorHead")

    # Stepped dome ballistic shell (leaves clean ear cutout below Y=29.2 for ARC ComTac VIII / GSSh-01!)
    b.add_cube(p, "armorHead", "shell_main_rim", (-4.82, 29.25, -4.88), (9.64, 2.35, 9.76), "shell")
    b.add_cube(p, "armorHead", "shell_dome_mid", (-4.42, 31.55, -4.42), (8.84, 1.35, 8.84), "shell")
    b.add_cube(p, "armorHead", "shell_dome_top", (-3.55, 32.85, -3.55), (7.10, 0.72, 7.10), "shell")
    b.add_cube(p, "armorHead", "shell_visor_lip", (-4.70, 29.05, -5.18), (9.40, 0.65, 0.72), "shell_trim")
    # Rear nape protection shell (classic SWAT drop-back silhouette)
    b.add_cube(p, "armorHead", "shell_rear_upper", (-4.72, 27.10, 3.92), (9.44, 2.30, 1.05), "shell")
    b.add_cube(p, "armorHead", "shell_rear_lower", (-4.28, 25.85, 4.02), (8.56, 1.35, 0.90), "shell_trim")
    # High-cut angled ear arch flares (cleanly clears headset earcups!)
    b.add_cube(p, "armorHead", "shell_temple_r", (-4.92, 27.95, -4.55), (0.72, 1.55, 3.05), "shell")
    b.add_cube(p, "armorHead", "shell_temple_l", (4.20, 27.95, -4.55), (0.72, 1.55, 3.05), "shell")
    b.add_cube(p, "armorHead", "shell_rear_ear_r", (-4.92, 26.75, 1.55), (0.72, 2.65, 3.10), "shell")
    b.add_cube(p, "armorHead", "shell_rear_ear_l", (4.20, 26.75, 1.55), (0.72, 2.65, 3.10), "shell")
    # Inner comfort foam liner (dark charcoal so viewing from below looks solid & realistic)
    b.add_cube(p, "armorHead", "liner_ring", (-4.25, 29.30, -4.25), (8.50, 1.20, 8.50), "cordura_dark")

    # Front NVG shroud mount + brow-mounted tilted dark tactical goggles / riot visor!
    b.add_cube(p, "armorHead", "nvg_shroud", (-1.15, 29.45, -5.32), (2.30, 1.95, 0.58), "polymer")
    b.add_cube(p, "armorHead", "nvg_slot", (-0.65, 29.85, -5.45), (1.30, 1.15, 0.28), "metal")
    # Angled tactical dust/riot goggles sitting cleanly on helmet brow (tilted 18 deg back!)
    b.add_cube(p, "armorHead", "goggle_frame_main", (-3.85, 30.15, -5.72), (7.70, 2.30, 1.15), "polymer", rotation=(-18, 0, 0), pivot=(0, 31.2, -5.15))
    b.add_cube(p, "armorHead", "goggle_frame_top", (-3.55, 32.15, -5.58), (7.10, 0.42, 1.10), "rubber", rotation=(-18, 0, 0), pivot=(0, 31.2, -5.15))
    b.add_cube(p, "armorHead", "goggle_lens", (-3.25, 30.52, -5.88), (6.50, 1.52, 0.36), "goggle_glass", rotation=(-18, 0, 0), pivot=(0, 31.2, -5.15))
    b.add_cube(p, "armorHead", "goggle_nose_bridge", (-0.55, 30.20, -5.85), (1.10, 0.65, 0.42), "polymer", rotation=(-18, 0, 0), pivot=(0, 31.2, -5.15))
    # Goggle side elastic straps anchoring back to ARC rails
    b.add_cube(p, "armorHead", "goggle_strap_r", (-5.02, 30.35, -4.55), (0.38, 1.15, 6.20), "strap")
    b.add_cube(p, "armorHead", "goggle_strap_l", (4.64, 30.35, -4.55), (0.38, 1.15, 6.20), "strap")

    # Dual slotted ARC side rails (exact police SWAT look from concept!)
    for side, sx in (("r", -5.22), ("l", 4.80)):
        b.add_cube(p, "armorHead", f"arc_rail_{side}", (sx, 29.10, -2.55), (0.42, 1.35, 5.45), "polymer")
        b.add_cube(p, "armorHead", f"arc_rail_lip_{side}", (sx + (0.04 if side == "l" else -0.04), 29.55, -2.20), (0.42, 0.48, 4.70), "metal")
        b.add_cube(p, "armorHead", f"arc_clip_{side}", (sx + (0.06 if side == "l" else -0.06), 28.55, 1.25), (0.44, 0.95, 1.25), "polymer")

    # Rear counterweight battery pack + crisp "AS" rear identification placard!
    b.add_cube(p, "armorHead", "rear_counterweight", (-2.45, 27.65, 4.78), (4.90, 2.35, 0.85), "cordura")
    b.add_cube(p, "armorHead", "rear_as_placard", (-1.95, 28.05, 5.50), (3.90, 1.55, 0.25), "patch_bg", decal="AS_BACK_SM")
    b.add_cube(p, "armorHead", "rear_strobe", (-0.85, 32.35, 2.65), (1.70, 0.65, 1.85), "polymer")

    # 3D Y-shaped tactical chinstrap + chin cup hugging jaw cleanly
    b.add_cube(p, "armorHead", "chin_cup", (-2.65, 23.62, -4.42), (5.30, 0.72, 0.82), "strap")
    b.add_cube(p, "armorHead", "chin_strap_rf", (-4.42, 23.90, -3.95), (0.42, 4.35, 0.62), "strap")
    b.add_cube(p, "armorHead", "chin_strap_lf", (4.00, 23.90, -3.95), (0.42, 4.35, 0.62), "strap")
    b.add_cube(p, "armorHead", "chin_strap_rb", (-4.45, 24.30, -3.60), (0.42, 0.58, 7.65), "strap", rotation=(16, 0, 0), pivot=(-4.24, 24.6, 0.0))
    b.add_cube(p, "armorHead", "chin_strap_lb", (4.03, 24.30, -3.60), (0.42, 0.58, 7.65), "strap", rotation=(16, 0, 0), pivot=(4.24, 24.6, 0.0))

    # -------------------------------------------------------------------------
    # 2. AS-SPC 警务勤务防弹衣 (as_police_vest)
    #    Midnight navy police BDU shirt + sleeves + raised "AS" shoulder shields +
    #    matte black tactical plate carrier (45-deg beveled straps, 5-piece hollow buckles,
    #    left shoulder speaker-mic + wire, right chest bodycam, front/back "AS" placards,
    #    triple front rifle mag pouches, waist duty belt + handcuff pouch + rear IFAK + hip radio)
    # -------------------------------------------------------------------------
    p = "as_police_vest"
    b.new_piece(p, "AS-SPC 警务勤务防弹衣")
    b.add_bone(p, "armorBody", (0, 24, 0))
    b.add_bone(p, "armorRightArm", (-5, 22, 0))
    b.add_bone(p, "armorLeftArm", (5, 22, 0))

    # Inner Midnight Navy Police Duty Shirt torso shell (snug around torso X[-4.32..4.32] Y[12.1..24.25] Z[-2.32..2.32])
    b.add_cube(p, "armorBody", "duty_shirt_core", (-4.32, 12.15, -2.32), (8.64, 12.05, 4.64), "navy_bdu")
    b.add_cube(p, "armorBody", "duty_collar_f", (-3.85, 23.65, -2.42), (7.70, 0.92, 0.52), "navy_dark")
    b.add_cube(p, "armorBody", "duty_collar_b", (-3.85, 23.65, 1.92), (7.70, 1.05, 0.52), "navy_dark")
    b.add_cube(p, "armorBody", "duty_collar_r", (-4.12, 23.65, -2.10), (0.48, 0.98, 4.20), "navy_dark")
    b.add_cube(p, "armorBody", "duty_collar_l", (3.64, 23.65, -2.10), (0.48, 0.98, 4.20), "navy_dark")

    # Matte Black Plate Carrier Front & Back Ballistic Panels (with chamfered chest/back silhouettes!)
    b.add_cube(p, "armorBody", "pc_front_main", (-3.85, 14.35, -3.12), (7.70, 8.20, 0.96), "cordura")
    b.add_cube(p, "armorBody", "pc_front_upper", (-3.25, 21.85, -3.06), (6.50, 1.35, 0.90), "cordura")
    b.add_cube(p, "armorBody", "pc_back_main", (-3.85, 14.35, 2.16), (7.70, 8.40, 0.96), "cordura")
    b.add_cube(p, "armorBody", "pc_back_upper", (-3.25, 22.05, 2.16), (6.50, 1.30, 0.90), "cordura")
    # Side cummerbund straps with MOLLE ribs
    b.add_cube(p, "armorBody", "cummerbund_r", (-4.78, 14.65, -2.55), (0.68, 3.85, 5.10), "cordura_dark")
    b.add_cube(p, "armorBody", "cummerbund_l", (4.10, 14.65, -2.55), (0.68, 3.85, 5.10), "cordura_dark")
    for my in (15.15, 16.35, 17.55):
        b.add_cube(p, "armorBody", f"molle_back_{my}", (-3.65, my, 3.04), (7.30, 0.52, 0.24), "strap")
    # Drag handle on upper back
    b.add_cube(p, "armorBody", "rear_drag_handle", (-1.75, 22.75, 3.00), (3.50, 0.65, 0.42), "strap")

    # Flat-Top + 45-deg Beveled Trapezoidal Shoulder Straps (MASTER_ACCEPTANCE_STANDARD #8!)
    for side, sx in (("r", -3.45), ("l", 1.75)):
        b.add_cube(p, "armorBody", f"strap_top_{side}", (sx, 24.08, -2.15), (1.70, 0.62, 4.30), "cordura_dark")
        b.add_cube(p, "armorBody", f"strap_front_bevel_{side}", (sx, 22.80, -3.05), (1.70, 1.55, 0.72), "cordura_dark", rotation=(-28, 0, 0), pivot=(sx + 0.85, 23.6, -2.7))
        b.add_cube(p, "armorBody", f"strap_back_bevel_{side}", (sx, 22.80, 2.35), (1.70, 1.55, 0.72), "cordura_dark", rotation=(28, 0, 0), pivot=(sx + 0.85, 23.6, 2.7))
        b.add_cube(p, "armorBody", f"strap_pad_{side}", (sx - 0.12, 24.48, -1.65), (1.94, 0.34, 3.30), "strap")
        # 5-piece 3D hollow quick-release chest buckle!
        b.add_hollow_buckle(p, "armorBody", f"qrb_{side}", sx + 0.85, 22.30, -3.18, 1.35, 1.15, 0.36, "metal")

    # Crisp Silver-White "AS" Duty Placards (Front Upper Chest w/ iconic AS badge accent & Large Upper Back!)
    b.add_cube(p, "armorBody", "front_as_placard", (-1.85, 19.65, -3.28), (3.70, 1.95, 0.24), "patch_bg", decal="AS_FRONT")
    b.add_cube(p, "armorBody", "front_as_accent", (-2.68, 20.15, -3.32), (0.68, 0.95, 0.28), "police_blue")
    b.add_cube(p, "armorBody", "back_as_placard", (-2.65, 19.25, 3.04), (5.30, 2.65, 0.26), "patch_bg", decal="AS_BACK")
    # Armored front pelvis/groin protector flap (bridges chest rig to duty belt cleanly like AS Snow Armor!)
    b.add_cube(p, "armorBody", "groin_flap_main", (-3.15, 12.65, -3.02), (6.30, 1.90, 0.72), "cordura")
    b.add_cube(p, "armorBody", "groin_flap_trim", (-2.75, 12.15, -3.12), (5.50, 0.58, 0.55), "strap")

    # Right Chest Police Bodycam (with recessed circular lens + tiny status dot!)
    b.add_cube(p, "armorBody", "bodycam_body", (-3.55, 19.45, -3.72), (1.42, 2.05, 0.68), "polymer", decal="BODYCAM")
    b.add_cube(p, "armorBody", "bodycam_lens", (-3.18, 20.32, -3.86), (0.68, 0.68, 0.24), "goggle_glass")

    # Left Shoulder Police Radio Speaker-Mic + Coiled Mic Cable!
    b.add_cube(p, "armorBody", "shoulder_mic", (1.95, 21.15, -3.78), (1.55, 2.25, 0.75), "polymer", decal="SPEAKER_MIC")
    b.add_cube(p, "armorBody", "mic_clip", (2.35, 22.85, -3.45), (0.75, 0.85, 0.45), "metal")
    b.add_cube(p, "armorBody", "mic_wire_1", (2.55, 19.85, -3.46), (0.38, 1.45, 0.38), "rubber")
    b.add_cube(p, "armorBody", "mic_wire_2", (2.82, 18.65, -3.40), (0.38, 1.35, 0.38), "rubber", rotation=(0, 0, -14), pivot=(3.0, 19.3, -3.2))

    # Triple Front Rifle Magazine Pouches (with magazine tops & bungee cord detail!)
    for idx, mx in enumerate((-3.55, -1.12, 1.31)):
        b.add_cube(p, "armorBody", f"mag_pouch_{idx}", (mx, 14.55, -3.95), (2.24, 3.45, 1.02), "cordura_dark")
        b.add_cube(p, "armorBody", f"mag_flap_{idx}", (mx + 0.14, 16.55, -4.08), (1.96, 1.15, 0.26), "strap")
        b.add_cube(p, "armorBody", f"mag_top_{idx}", (mx + 0.32, 17.85, -3.78), (1.60, 0.85, 0.68), "polymer")

    # Police Duty Waist Belt + 5-Piece Hollow Belt Buckle + Front Utility/Cuff Pouch + Rear IFAK + Hip Radio!
    b.add_cube(p, "armorBody", "duty_belt_f", (-4.52, 12.15, -2.62), (9.04, 1.45, 0.56), "strap")
    b.add_cube(p, "armorBody", "duty_belt_b", (-4.52, 12.15, 2.06), (9.04, 1.45, 0.56), "strap")
    b.add_cube(p, "armorBody", "duty_belt_r", (-4.62, 12.15, -2.35), (0.56, 1.45, 4.70), "strap")
    b.add_cube(p, "armorBody", "duty_belt_l", (4.06, 12.15, -2.35), (0.56, 1.45, 4.70), "strap")
    b.add_hollow_buckle(p, "armorBody", "belt_qrb", 0.0, 12.88, -2.72, 1.72, 1.45, 0.38, "metal")
    b.add_cube(p, "armorBody", "cuff_pouch_l", (1.95, 11.75, -3.28), (1.95, 2.15, 0.92), "polymer")
    b.add_cube(p, "armorBody", "rear_ifak_pouch", (-1.95, 11.55, 2.42), (3.90, 2.45, 1.25), "cordura_dark", decal="IFAK_CROSS")
    b.add_cube(p, "armorBody", "rear_police_radio", (-4.05, 11.65, 2.38), (1.65, 2.65, 1.05), "polymer")
    b.add_cube(p, "armorBody", "radio_antenna", (-3.38, 14.25, 2.75), (0.28, 3.25, 0.28), "metal")

    # Right & Left Arms: Midnight Navy Police Long-Sleeve BDU + Sculpted Shoulder Caps + Forearm Strap + "AS" Patches!
    for bone, ax, patch_x in (("armorRightArm", -8.32, -8.62), ("armorLeftArm", 3.68, 8.32)):
        b.add_cube(p, bone, f"{bone}_sleeve", (ax, 14.35, -2.32), (4.64, 9.95, 4.64), "navy_bdu")
        b.add_cube(p, bone, f"{bone}_shoulder_cap", (ax - 0.14, 22.70, -2.44), (4.92, 1.75, 4.88), "navy_dark")
        b.add_cube(p, bone, f"{bone}_forearm_strap", (ax - 0.16, 17.55, -2.46), (4.96, 0.78, 4.92), "strap")
        b.add_cube(p, bone, f"{bone}_cuff", (ax - 0.12, 14.25, -2.42), (4.88, 1.15, 4.84), "navy_dark")
        # Raised Velcro shield patch base + crisp "AS" police shield emblem!
        b.add_cube(p, bone, f"{bone}_shield_base", (patch_x, 19.25, -1.35), (0.36, 2.35, 2.70), "patch_bg", decal="AS_SHIELD")
        b.add_cube(p, bone, f"{bone}_elbow_reinf", (ax - 0.08, 16.25, -0.85), (4.80, 1.65, 3.30), "cordura_dark")

    # -------------------------------------------------------------------------
    # 3. AS-BDU 警务战术作训裤 (as_police_leggings)
    #    Midnight navy tactical trousers + matte black dual-strapped SWAT hard-shell knee pads +
    #    3D side accordion cargo pockets + molded right-thigh drop-leg pistol holster!
    # -------------------------------------------------------------------------
    p = "as_police_leggings"
    b.new_piece(p, "AS-BDU 警务战术作训裤")
    b.add_bone(p, "armorRightLeg", (-2, 12, 0))
    b.add_bone(p, "armorLeftLeg", (2, 12, 0))

    for bone, lx, side_x, pad_x in (("armorRightLeg", -4.30, -4.78, -3.55), ("armorLeftLeg", -0.30, 4.28, 0.55)):
        # Sculpted navy tactical trouser legs (Y=4.45..12.25, cleanly overlapping boots at Y=4.4..5.4!)
        b.add_cube(p, bone, f"{bone}_trouser", (lx, 4.45, -2.30), (4.54, 7.80, 4.60), "navy_bdu")
        b.add_cube(p, bone, f"{bone}_waist_band", (lx - 0.06, 11.25, -2.36), (4.66, 1.05, 4.72), "navy_dark")
        # Side accordion cargo thigh pocket (left leg outer side, right leg sits slightly lower/back of holster)
        if bone == "armorLeftLeg":
            b.add_cube(p, bone, "l_cargo_pocket", (side_x, 6.95, -1.45), (0.56, 3.15, 2.90), "navy_dark")
            b.add_cube(p, bone, "l_cargo_flap", (side_x + 0.06, 9.25, -1.52), (0.56, 0.92, 3.04), "navy_bdu")
        else:
            b.add_cube(p, bone, "r_rear_pocket", (lx + 0.45, 7.20, 2.02), (3.45, 2.65, 0.48), "navy_dark")
        # Matte Black Dual-Strapped Hard-Shell SWAT Knee Pad (with raised outer shell & straps!)
        b.add_cube(p, bone, f"{bone}_knee_strap_hi", (lx - 0.10, 6.95, -2.42), (4.74, 0.65, 4.84), "strap")
        b.add_cube(p, bone, f"{bone}_knee_strap_lo", (lx - 0.10, 5.15, -2.42), (4.74, 0.65, 4.84), "strap")
        b.add_cube(p, bone, f"{bone}_knee_base", (pad_x, 4.85, -2.72), (3.00, 3.00, 0.56), "cordura_dark")
        b.add_cube(p, bone, f"{bone}_knee_shell", (pad_x + 0.25, 5.15, -3.02), (2.50, 2.40, 0.42), "polymer", decal="KNEE_RIVETS")

    # Right-Thigh Molded Drop-Leg Pistol Holster (twin thigh straps + rigid holster + gunmetal pistol grip!)
    b.add_cube(p, "armorRightLeg", "holster_strap_1", (-4.45, 10.15, -2.45), (4.80, 0.68, 4.90), "strap")
    b.add_cube(p, "armorRightLeg", "holster_strap_2", (-4.45, 8.60, -2.45), (4.80, 0.68, 4.90), "strap")
    b.add_cube(p, "armorRightLeg", "holster_plate", (-4.82, 7.85, -1.55), (0.58, 3.45, 3.10), "cordura_dark")
    b.add_cube(p, "armorRightLeg", "holster_shell", (-5.58, 7.65, -1.15), (1.02, 3.40, 2.25), "polymer")
    b.add_cube(p, "armorRightLeg", "pistol_slide", (-5.42, 10.55, -0.95), (0.72, 1.35, 1.10), "metal")
    b.add_cube(p, "armorRightLeg", "pistol_grip", (-5.42, 10.65, 0.05), (0.72, 1.45, 1.20), "polymer", rotation=(-18, 0, 0), pivot=(-5.06, 11.2, 0.45))

    # -------------------------------------------------------------------------
    # 4. AS-TX 警务高帮战术靴 (as_police_boots)
    #    Matte black high-top leather & ballistic-nylon SWAT boots w/ chunky serrated lugged soles,
    #    reinforced toe caps, crisscrossed speed-laces, padded ankle collars & rear pull loops
    # -------------------------------------------------------------------------
    p = "as_police_boots"
    b.new_piece(p, "AS-TX 警务高帮战术靴")
    b.add_bone(p, "armorRightBoot", (-2, 12, 0))
    b.add_bone(p, "armorLeftBoot", (2, 12, 0))

    for bone, bx in (("armorRightBoot", -4.42), ("armorLeftBoot", -0.14)):
        # Chunky serrated rubber lug sole
        b.add_cube(p, bone, f"{bone}_sole_main", (bx - 0.10, 0.00, -3.12), (4.76, 0.88, 5.74), "rubber")
        b.add_cube(p, bone, f"{bone}_sole_toe_lug", (bx - 0.02, 0.00, -3.32), (4.60, 0.72, 0.45), "rubber")
        b.add_cube(p, bone, f"{bone}_heel_lug", (bx - 0.06, 0.00, 1.65), (4.68, 0.96, 1.05), "rubber")
        # High-top boot shaft + reinforced leather toe cap + heel counter
        b.add_cube(p, bone, f"{bone}_shaft", (bx, 0.85, -2.38), (4.56, 4.35, 4.78), "boot_leather")
        b.add_cube(p, bone, f"{bone}_toe_cap", (bx + 0.06, 0.85, -3.18), (4.44, 1.65, 1.35), "boot_leather")
        b.add_cube(p, bone, f"{bone}_heel_counter", (bx + 0.04, 0.88, 1.92), (4.48, 2.20, 0.68), "polymer")
        # Sculpted front speed-lace tongue + side metal lace hooks
        b.add_cube(p, bone, f"{bone}_lace_tongue", (bx + 0.88, 2.25, -2.62), (2.80, 2.85, 0.44), "cordura", decal="BOOT_LACES")
        b.add_cube(p, bone, f"{bone}_hooks_l", (bx + 0.62, 2.45, -2.66), (0.34, 2.45, 0.34), "metal")
        b.add_cube(p, bone, f"{bone}_hooks_r", (bx + 3.60, 2.45, -2.66), (0.34, 2.45, 0.34), "metal")
        # Padded ankle collar + rear pull loop
        b.add_cube(p, bone, f"{bone}_collar", (bx - 0.08, 4.65, -2.44), (4.72, 0.85, 4.88), "cordura_dark")
        b.add_cube(p, bone, f"{bone}_pull_loop", (bx + 1.85, 4.95, 2.25), (0.86, 0.85, 0.42), "strap")

    return b


# =============================================================================
# 1024x1024 DIFFUSE + LABPBR 1.3 (_n / _s) TEXTURE BAKER
# =============================================================================

MATERIALS = {
    # (base_rgb, pattern, smoothness_u8, f0_u8, porosity_u8) — crisp high-contrast SWAT Navy + Slate-Charcoal + Brushed Steel!
    "navy_bdu":     ((42, 64, 102),   "ripstop",     28,  10, 175),  # Rich Midnight Police Navy ripstop
    "navy_dark":    ((28, 44, 74),    "ripstop",     26,  10, 180),  # Darker reinforced navy trim
    "police_blue":  ((66, 134, 214),  "polymer",    120,  26, 10),   # Iconic AS Police thin-blue badge accent
    "shell":        ((52, 57, 66),    "matte_shell", 78,  20, 35),   # Matte slate-black ballistic helmet shell
    "shell_trim":   ((36, 40, 48),    "matte_shell", 82,  22, 30),
    "cordura":      ((58, 63, 72),    "cordura",     24,  10, 185),  # Tactical charcoal-gray 1000D Cordura (pops against webbing!)
    "cordura_dark": ((40, 44, 52),    "cordura",     22,  10, 190),
    "strap":        ((80, 86, 98),    "webbing",     30,  12, 160),  # Crisp slate-gray MOLLE webbing & straps
    "polymer":      ((44, 48, 56),    "polymer",    112,  24, 15),   # Molded SWAT matte-black polymer pads/holster/rails
    "rubber":       ((32, 35, 40),    "rubber",      68,  18, 25),   # Lugged boot rubber & goggle trim
    "boot_leather": ((44, 48, 55),    "leather",     96,  20, 30),   # Satin tactical boot leather
    "goggle_glass": ((68, 96, 122),   "glass",      232,  42, 0),    # Dark-tinted ballistic polycarbonate glass
    "metal":        ((138, 146, 160), "metal",      196, 230, 0),    # Brushed steel buckles, hooks & radio hardware
    "patch_bg":     ((32, 36, 44),    "cordura",     32,  12, 150),  # Deep charcoal Velcro ID placard backing
}


def draw_pixel_as_text(diff: np.ndarray, x: int, y: int, w: int, h: int, color=(226, 232, 240), border=False):
    """Draws razor-sharp block lettering 'AS' centered inside any placard rectangle."""
    im = Image.fromarray(diff[y:y + h, x:x + w], mode="RGBA")
    d = ImageDraw.Draw(im)
    if border and w >= 12 and h >= 12:
        d.rectangle([1, 1, w - 2, h - 2], outline=(108, 124, 148, 255), width=max(1, min(w, h) // 14))
    # 5x7 crisp bitmap for "A" and "S"
    glyph_A = [
        "01110",
        "10001",
        "10001",
        "11111",
        "10001",
        "10001",
        "10001",
    ]
    glyph_S = [
        "01111",
        "10000",
        "10000",
        "01110",
        "00001",
        "00001",
        "11110",
    ]
    gw, gh = 11, 7
    px = max(1, min((w - 6) // gw, (h - 6) // gh))
    ox = (w - gw * px) // 2
    oy = (h - gh * px) // 2
    for row_i in range(7):
        for col_i in range(5):
            if glyph_A[row_i][col_i] == "1":
                d.rectangle([ox + col_i * px, oy + row_i * px, ox + (col_i + 1) * px - 1, oy + (row_i + 1) * px - 1], fill=(*color, 255))
            if glyph_S[row_i][col_i] == "1":
                d.rectangle([ox + (col_i + 6) * px, oy + row_i * px, ox + (col_i + 7) * px - 1, oy + (row_i + 1) * px - 1], fill=(*color, 255))
    diff[y:y + h, x:x + w] = np.array(im, dtype=np.uint8)


def bake_as_police_textures(rects: List[dict], tex_size: int = 1024):
    rng = random.Random(202606)
    diff = np.zeros((tex_size, tex_size, 4), dtype=np.uint8)
    spec = np.zeros((tex_size, tex_size, 4), dtype=np.uint8)
    height = np.full((tex_size, tex_size), 128.0, dtype=np.float32)

    for r in rects:
        x, y, w, h = r["x"], r["y"], r["w"], r["h"]
        rgb, pat, smooth, f0, por = MATERIALS[r["mat"]]
        face_mul = {"up": 1.09, "down": 0.78, "north": 1.03, "south": 0.94, "east": 0.97, "west": 0.97}[r["face"]]

        yy, xx = np.mgrid[y:y + h, x:x + w]
        lx, ly = xx - x, yy - y
        sd = rng.randint(0, 99999)
        n = np.sin(lx * 12.9898 + ly * 78.233 + sd) * 43758.5453
        noise = (n - np.floor(n)) - 0.5

        col = np.zeros((h, w, 3), dtype=np.float32)
        col[:, :, 0] = rgb[0] * face_mul
        col[:, :, 1] = rgb[1] * face_mul
        col[:, :, 2] = rgb[2] * face_mul

        if pat == "ripstop":
            grid = ((lx % 4 == 0) | (ly % 4 == 0)).astype(np.float32)
            col *= (1.0 + noise * 0.055 - grid * 0.045)[:, :, None]
        elif pat == "cordura":
            weave = (((lx + ly) % 2) * 2 - 1).astype(np.float32)
            col *= (1.0 + noise * 0.075 + weave * 0.032)[:, :, None]
        elif pat == "webbing":
            rib = (ly % 2 == 0).astype(np.float32) * 0.06
            col *= (0.97 + rib + noise * 0.04)[:, :, None]
        elif pat == "matte_shell":
            col *= (1.0 + noise * 0.038 + (1.0 - ly / max(1, h)) * 0.06)[:, :, None]
        elif pat == "polymer":
            col *= (1.0 + noise * 0.03 + (1.0 - ly / max(1, h)) * 0.09)[:, :, None]
        elif pat == "leather":
            col *= (1.0 + noise * 0.045 + (1.0 - ly / max(1, h)) * 0.10)[:, :, None]
        elif pat == "metal":
            brush = np.sin(ly * 1.4 + sd) * 0.05 + (1.0 - np.abs(lx / max(1, w) - 0.35)) * 0.16
            col *= (0.92 + brush + noise * 0.04)[:, :, None]
        elif pat == "glass":
            sheen = np.clip(1.0 - np.abs((lx / max(1, w)) - (ly / max(1, h)) * 0.75 - 0.18) * 4.2, 0.0, 1.0)
            col = col * (0.86 + 0.16 * (1.0 - ly / max(1, h)))[:, :, None] + sheen[:, :, None] * 62.0
        else:
            col *= (1.0 + noise * 0.05)[:, :, None]

        # Crisp panel bevel AO along borders (gives sculpted 3D pop in-game!)
        if w >= 5 and h >= 5:
            ex = np.minimum(lx, (w - 1) - lx)
            ey = np.minimum(ly, (h - 1) - ly)
            e = np.minimum(ex, ey)
            bevel = np.where(e == 0, 0.80, np.where(e == 1, 0.94, 1.0)).astype(np.float32)
            col *= bevel[:, :, None]

        diff[y:y + h, x:x + w, :3] = np.clip(col, 0, 255).astype(np.uint8)
        diff[y:y + h, x:x + w, 3] = 255

        # Crisp iconic Police / AS Tactical Decals!
        decal = r.get("decal")
        f = r["face"]
        if decal == "AS_FRONT" and f == "north":
            draw_pixel_as_text(diff, x, y, w, h, color=(232, 236, 242), border=True)
        elif decal in ("AS_BACK", "AS_BACK_SM") and f == "south":
            draw_pixel_as_text(diff, x, y, w, h, color=(232, 236, 242), border=True)
        elif decal == "AS_SHIELD" and f in ("east", "west"):
            draw_pixel_as_text(diff, x, y, w, h, color=(218, 226, 238), border=True)
        elif decal == "BODYCAM" and f == "north" and w >= 8 and h >= 10:
            # Tiny green standby LED dot + lower button on bodycam
            diff[y + h - 4:y + h - 2, x + w // 2 - 1:x + w // 2 + 1] = (72, 188, 118, 255)
        elif decal == "SPEAKER_MIC" and f == "north" and w >= 8 and h >= 10:
            # Horizontal speaker grille slits
            for gy in range(y + 3, y + h - 4, 3):
                diff[gy, x + 2:x + w - 2] = (18, 20, 24, 255)
        elif decal == "IFAK_CROSS" and f == "south" and w >= 12 and h >= 10:
            cx0, cy0 = x + w // 2, y + h // 2
            cw = max(2, w // 7)
            cl = max(4, min(w, h) // 3)
            diff[cy0 - cl:cy0 + cl, cx0 - cw // 2:cx0 + cw // 2 + 1] = (212, 218, 224, 255)
            diff[cy0 - cw // 2:cy0 + cw // 2 + 1, cx0 - cl:cx0 + cl] = (212, 218, 224, 255)
        elif decal == "KNEE_RIVETS" and f == "north" and w >= 10 and h >= 10:
            for rx in (x + 2, x + w - 4):
                for ry in (y + 2, y + h - 4):
                    diff[ry:ry + 2, rx:rx + 2] = (104, 110, 120, 255)
        elif decal == "BOOT_LACES" and f == "north" and w >= 10 and h >= 12:
            im_l = Image.fromarray(diff[y:y + h, x:x + w], mode="RGBA")
            dl = ImageDraw.Draw(im_l)
            for ly0 in range(3, h - 4, 6):
                dl.line([(2, ly0), (w - 3, ly0 + 4)], fill=(78, 82, 90, 255), width=2)
                dl.line([(w - 3, ly0), (2, ly0 + 4)], fill=(66, 70, 78, 255), width=2)
            diff[y:y + h, x:x + w] = np.array(im_l, dtype=np.uint8)

        # LabPBR 1.3 _s channel
        spec[y:y + h, x:x + w, 0] = smooth
        spec[y:y + h, x:x + w, 1] = f0
        spec[y:y + h, x:x + w, 2] = por
        spec[y:y + h, x:x + w, 3] = 255

        # Height from luminance
        lum = 0.299 * diff[y:y + h, x:x + w, 0] + 0.587 * diff[y:y + h, x:x + w, 1] + 0.114 * diff[y:y + h, x:x + w, 2]
        height[y:y + h, x:x + w] = lum

    # True Sobel Normal Map (_n.png)
    gx = np.zeros_like(height)
    gy = np.zeros_like(height)
    gx[:, 1:-1] = (height[:, 2:] - height[:, :-2]) * 0.72
    gy[1:-1, :] = (height[2:, :] - height[:-2, :]) * 0.72
    nz = np.full_like(height, 26.0)
    inv = 1.0 / np.sqrt(gx * gx + gy * gy + nz * nz)
    norm = np.zeros((tex_size, tex_size, 4), dtype=np.uint8)
    norm[:, :, 0] = np.clip((-gx * inv * 0.5 + 0.5) * 255.0, 0, 255).astype(np.uint8)
    norm[:, :, 1] = np.clip((-gy * inv * 0.5 + 0.5) * 255.0, 0, 255).astype(np.uint8)
    norm[:, :, 2] = 242
    norm[:, :, 3] = np.clip(height, 1, 255).astype(np.uint8)

    Image.fromarray(diff, mode="RGBA").save(EQ_TEX_DIR / "as_police_armor.png")
    Image.fromarray(norm, mode="RGBA").save(EQ_TEX_DIR / "as_police_armor_n.png")
    Image.fromarray(spec, mode="RGBA").save(EQ_TEX_DIR / "as_police_armor_s.png")
    print("  [PBR] Baked 1024x1024 as_police_armor.png + _n.png + _s.png (LabPBR 1.3)")
    return diff


# =============================================================================
# CRISP 3D ORTHOGRAPHIC SOFTWARE RASTERIZER FOR LEFT-22-DEG ICONS & SHOWCASE
# =============================================================================

def rot_matrix(rx_deg: float, ry_deg: float, rz_deg: float = 0.0) -> np.ndarray:
    rx, ry, rz = math.radians(rx_deg), math.radians(ry_deg), math.radians(rz_deg)
    Rx = np.array([[1, 0, 0], [0, math.cos(rx), -math.sin(rx)], [0, math.sin(rx), math.cos(rx)]], dtype=np.float64)
    Ry = np.array([[math.cos(ry), 0, math.sin(ry)], [0, 1, 0], [-math.sin(ry), 0, math.cos(ry)]], dtype=np.float64)
    Rz = np.array([[math.cos(rz), -math.sin(rz), 0], [math.sin(rz), math.cos(rz), 0], [0, 0, 1]], dtype=np.float64)
    return Rz @ Ry @ Rx


def collect_quads(builder: ArmorSetBuilder, piece_ids: List[str]):
    """Extracts 3D world-space textured quads (with cube rotations applied) for exact software rendering."""
    quads = []
    for pid in piece_ids:
        for b in builder.pieces[pid]["bones"].values():
            for c in b["cubes"]:
                ox, oy, oz = c["origin"]
                sx, sy, sz = c["size"]
                x0, y0, z0 = ox, oy, oz
                x1, y1, z1 = ox + sx, oy + sy, oz + sz
                R = rot_matrix(*c["rotation"]) if "rotation" in c else np.eye(3)
                piv = np.array(c.get("pivot", [0.0, 0.0, 0.0]), dtype=np.float64)

                def xf(pt):
                    v = np.array(pt, dtype=np.float64)
                    return (R @ (v - piv)) + piv if "rotation" in c else v

                # 6 faces with outward normals & UV corners matching Bedrock
                face_defs = [
                    ("north", [(x0, y1, z0), (x1, y1, z0), (x1, y0, z0), (x0, y0, z0)], (0, 0, -1)),
                    ("south", [(x1, y1, z1), (x0, y1, z1), (x0, y0, z1), (x1, y0, z1)], (0, 0, 1)),
                    ("west",  [(x0, y1, z1), (x0, y1, z0), (x0, y0, z0), (x0, y0, z1)], (-1, 0, 0)),
                    ("east",  [(x1, y1, z0), (x1, y1, z1), (x1, y0, z1), (x1, y0, z0)], (1, 0, 0)),
                    ("up",    [(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)], (0, 1, 0)),
                    ("down",  [(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)], (0, -1, 0)),
                ]
                for fname, pts, nrm in face_defs:
                    u0, v0 = c["_uv"][fname]["uv"]
                    uw, vh = c["_uv"][fname]["uv_size"]
                    tpts = [xf(p) for p in pts]
                    tnrm = R @ np.array(nrm, dtype=np.float64)
                    quads.append((tpts, tnrm, (u0, v0, uw, vh)))
    return quads


def render_quads_ortho(
    quads,
    tex_rgba: np.ndarray,
    out_w: int,
    out_h: int,
    yaw_deg: float,
    pitch_deg: float,
    bg_rgba=(0, 0, 0, 0),
    pad: float = 0.86,
) -> Image.Image:
    """Crisp Z-buffered textured orthographic renderer with studio directional lighting."""
    Rcam = rot_matrix(pitch_deg, yaw_deg, 0.0)
    light_dir = np.array([-0.42, 0.72, -0.55], dtype=np.float64)
    light_dir /= np.linalg.norm(light_dir)

    # Project all vertices to find tight bounding box
    all_pts = []
    proj_quads = []
    for pts, nrm, uv in quads:
        cpts = [Rcam @ p for p in pts]
        cnrm = Rcam @ nrm
        # Backface cull (viewer looks along +Z toward -Z; front-facing has cnrm.z < 0)
        if cnrm[2] >= 0.02:
            continue
        all_pts.extend(cpts)
        proj_quads.append((cpts, cnrm, uv))

    if not all_pts:
        return Image.new("RGBA", (out_w, out_h), bg_rgba)

    arr_p = np.array(all_pts)
    min_x, max_x = arr_p[:, 0].min(), arr_p[:, 0].max()
    min_y, max_y = arr_p[:, 1].min(), arr_p[:, 1].max()
    span = max(max_x - min_x, max_y - min_y, 1e-3)
    cx, cy = (min_x + max_x) * 0.5, (min_y + max_y) * 0.5
    scale = min(out_w, out_h) * pad / span

    fb = np.zeros((out_h, out_w, 4), dtype=np.uint8)
    fb[:, :] = bg_rgba
    zbuf = np.full((out_h, out_w), 1e9, dtype=np.float32)
    TH, TW, _ = tex_rgba.shape

    def sx_fn(vx): return (vx - cx) * scale + out_w * 0.5
    def sy_fn(vy): return out_h * 0.5 - (vy - cy) * scale

    for cpts, cnrm, (u0, v0, uw, vh) in proj_quads:
        ndotl = max(0.0, float(np.dot(cnrm, light_dir)))
        shade_l = 0.58 + 0.50 * ndotl
        # Split quad into 2 triangles: (0,1,2) and (0,2,3)
        uvs = [(u0, v0), (u0 + uw, v0), (u0 + uw, v0 + vh), (u0, v0 + vh)]
        spts = [(sx_fn(p[0]), sy_fn(p[1]), p[2]) for p in cpts]
        for tri in ((0, 1, 2), (0, 2, 3)):
            p0, p1, p2 = spts[tri[0]], spts[tri[1]], spts[tri[2]]
            uv0, uv1, uv2 = uvs[tri[0]], uvs[tri[1]], uvs[tri[2]]
            x_min = max(0, int(math.floor(min(p0[0], p1[0], p2[0]))))
            x_max = min(out_w - 1, int(math.ceil(max(p0[0], p1[0], p2[0]))))
            y_min = max(0, int(math.floor(min(p0[1], p1[1], p2[1]))))
            y_max = min(out_h - 1, int(math.ceil(max(p0[1], p1[1], p2[1]))))
            if x_max < x_min or y_max < y_min:
                continue
            denom = (p1[1] - p2[1]) * (p0[0] - p2[0]) + (p2[0] - p1[0]) * (p0[1] - p2[1])
            if abs(denom) < 1e-6:
                continue
            yy, xx = np.mgrid[y_min:y_max + 1, x_min:x_max + 1]
            px = xx + 0.5
            py = yy + 0.5
            w0 = ((p1[1] - p2[1]) * (px - p2[0]) + (p2[0] - p1[0]) * (py - p2[1])) / denom
            w1 = ((p2[1] - p0[1]) * (px - p2[0]) + (p0[0] - p2[0]) * (py - p2[1])) / denom
            w2 = 1.0 - w0 - w1
            inside = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
            if not np.any(inside):
                continue
            z = (w0 * p0[2] + w1 * p1[2] + w2 * p2[2]).astype(np.float32)
            mask = inside & (z < zbuf[y_min:y_max + 1, x_min:x_max + 1])
            if not np.any(mask):
                continue
            tu = np.clip((w0 * uv0[0] + w1 * uv1[0] + w2 * uv2[0]).astype(np.int32), 0, TW - 1)
            tv = np.clip((w0 * uv0[1] + w1 * uv1[1] + w2 * uv2[1]).astype(np.int32), 0, TH - 1)
            sampled = tex_rgba[tv[mask], tu[mask]].astype(np.float32)
            sampled[:, :3] = np.clip(sampled[:, :3] * shade_l, 0, 255)
            zbuf_sub = zbuf[y_min:y_max + 1, x_min:x_max + 1]
            fb_sub = fb[y_min:y_max + 1, x_min:x_max + 1]
            zbuf_sub[mask] = z[mask]
            fb_sub[mask] = sampled.astype(np.uint8)

    return Image.fromarray(fb, mode="RGBA")


def write_item_models_and_recipes():
    recipes = {
        "as_police_helmet": [
            ({"item": "minecraft:iron_helmet"}, 1),
            ({"item": "fieldkit:as_supply_pack"}, 2),
            ({"tag": "c:ingots/iron"}, 3),
            ({"item": "minecraft:tinted_glass"}, 1),
        ],
        "as_police_vest": [
            ({"item": "minecraft:iron_chestplate"}, 1),
            ({"item": "fieldkit:as_supply_pack"}, 3),
            ({"tag": "c:ingots/iron"}, 5),
            ({"item": "minecraft:blue_wool"}, 3),
        ],
        "as_police_leggings": [
            ({"item": "minecraft:iron_leggings"}, 1),
            ({"item": "fieldkit:as_supply_pack"}, 2),
            ({"item": "minecraft:blue_wool"}, 3),
            ({"item": "minecraft:leather"}, 2),
        ],
        "as_police_boots": [
            ({"item": "minecraft:iron_boots"}, 1),
            ({"item": "fieldkit:as_supply_pack"}, 1),
            ({"item": "minecraft:leather"}, 4),
            ({"item": "minecraft:black_wool"}, 1),
        ],
    }
    for pid, mats in recipes.items():
        # Separate-transforms item model (3D Bedrock in hand/world, crisp 128px icon in GUI)
        imodel = {
            "loader": "neoforge:separate_transforms",
            "base": {"parent": "fieldkit:item/bedrock_display"},
            "perspectives": {
                "gui": {
                    "parent": "minecraft:item/generated",
                    "textures": {"layer0": f"fieldkit:item/{pid}"},
                }
            },
        }
        (ITEM_MODEL_DIR / f"{pid}.json").write_text(json.dumps(imodel, indent=2), encoding="utf-8")

        # DC-WS01 workbench recipe
        rec = {
            "type": "tacz:gun_smith_table_crafting",
            "materials": [{"item": m, "count": cnt} for m, cnt in mats],
            "result": {"type": "custom", "item": {"id": f"fieldkit:{pid}", "count": 1}, "group": "fieldkit:armor"},
        }
        (RECIPE_DIR / f"{pid}.json").write_text(json.dumps(rec, indent=2), encoding="utf-8")
    print("  [JSON] Generated 4 separate_transforms item models + 4 DC-WS01 armor recipes")


def main():
    print("=== Building AS Defense Police Tactical Armor Set (AS防务 · 警务特勤套装) ===")
    builder = define_as_police_set()
    rects = builder.pack_all_uvs()
    builder.export_geos_and_bbmodels()
    diff_rgba = bake_as_police_textures(rects, tex_size=1024)
    write_item_models_and_recipes()

    # Render crisp left-22-deg icons (2x supersampled -> LANCZOS downsample) for all 4 pieces!
    print("  [RENDER] Rendering left-22-deg 3D icons & full 3-view showcase...")
    for pid in ("as_police_helmet", "as_police_vest", "as_police_leggings", "as_police_boots"):
        quads = collect_quads(builder, [pid])
        hi = render_quads_ortho(quads, diff_rgba, 256, 256, yaw_deg=-24.0, pitch_deg=14.0, bg_rgba=(0, 0, 0, 0), pad=0.84)
        ic128 = hi.resize((128, 128), Image.LANCZOS)
        ic64 = hi.resize((64, 64), Image.LANCZOS)
        ic128.save(ITEM_TEX_DIR / f"{pid}.png")
        ic128.save(ICON_DIR / f"{pid}_128.png")
        ic64.save(ICON_DIR / f"{pid}_64.png")

    # Render full assembled 3-view studio showcase (Front, Left-22° 3/4, Back)
    all_quads = collect_quads(builder, ["as_police_helmet", "as_police_vest", "as_police_leggings", "as_police_boots"])
    bg = (232, 235, 240, 255)
    v_front = render_quads_ortho(all_quads, diff_rgba, 360, 520, yaw_deg=0.0, pitch_deg=6.0, bg_rgba=bg, pad=0.88)
    v_34 = render_quads_ortho(all_quads, diff_rgba, 360, 520, yaw_deg=-26.0, pitch_deg=10.0, bg_rgba=bg, pad=0.88)
    v_back = render_quads_ortho(all_quads, diff_rgba, 360, 520, yaw_deg=180.0, pitch_deg=6.0, bg_rgba=bg, pad=0.88)
    showcase = Image.new("RGBA", (1080, 520), bg)
    showcase.paste(v_front, (0, 0))
    showcase.paste(v_34, (360, 0))
    showcase.paste(v_back, (720, 0))
    showcase.save(SHOWCASE_DIR / "showcase_as_police_set.png")
    print("  [OK] Saved docs/showcase/showcase_as_police_set.png and all 64/128/item icons!")


if __name__ == "__main__":
    main()
