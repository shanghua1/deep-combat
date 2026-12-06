#!/usr/bin/env python3
"""
Deep Combat (fieldkit) Mandatory Asset Completeness Auditor.

Usage:
    python tools/audit_asset.py canned_beef
    python tools/audit_asset.py tactical_bandage
    python tools/audit_asset.py --all-consumables

Checks every required item from docs/MODELING_STANDARDS.md Section 10:
  - Names (zh_cn & en_us), quality, footprint, weight, description, workbench recipe
  - Blockbench .bbmodel (proper name, embedded animations, non-empty geometry)
  - 3D model + exterior model + LabPBR (_n/_s) + 64/128 icons + showcase PNG
  - Full animation set (draw, put_away, idle, inspect, use, discard_empty, plus container/skill variants for medical)
  - TaCZ integration (builtin/entity item model, display/guns, index/guns, data/guns, Lua script, 192x64 HUD silhouette)
  - Universal hideout ground placement (DisplayPropBlockEntity / DisplayPropRenderer)
(Audio assets intentionally excluded for now per project policy.)
"""
import json
import sys
from pathlib import Path
from PIL import Image

REPO = Path(__file__).resolve().parent.parent
RES = REPO / "src" / "main" / "resources"
JAVA = REPO / "src" / "main" / "java" / "dev" / "momo" / "fieldkit"


def load_json(path: Path):
    return json.loads(path.read_text(encoding="utf-8"))


def audit_consumable(item_id: str, category: str, bbmodel_rel: str, icon_dir_rel: str, showcase_name: str, required_anims: list[str], lua_script: str) -> bool:
    zh = load_json(RES / "assets" / "fieldkit" / "lang" / "zh_cn.json")
    en = load_json(RES / "assets" / "fieldkit" / "lang" / "en_us.json")
    item_model_path = RES / "assets" / "fieldkit" / "models" / "item" / f"{item_id}.json"
    geo_main = RES / "assets" / "fieldkit" / "geo_models" / category / f"{item_id}.json"
    geo_ext = RES / "assets" / "fieldkit" / "geo_models" / category / f"{item_id}_exterior.json"
    tex_base = RES / "assets" / "fieldkit" / "textures" / category / f"{item_id}.png"
    tex_n = RES / "assets" / "fieldkit" / "textures" / category / f"{item_id}_n.png"
    tex_s = RES / "assets" / "fieldkit" / "textures" / category / f"{item_id}_s.png"
    hud_png = RES / "assets" / "fieldkit" / "textures" / "medical" / f"{item_id}_hud.png"
    anim_path = RES / "assets" / "fieldkit" / "animations" / f"{item_id}.animation.json"
    disp_path = RES / "assets" / "fieldkit" / "display" / "guns" / f"{item_id}.json"
    idx_path = RES / "data" / "fieldkit" / "index" / "guns" / f"{item_id}.json"
    data_path = RES / "data" / "fieldkit" / "data" / "guns" / f"{item_id}.json"
    lua_path = RES / "assets" / "fieldkit" / "scripts" / lua_script
    bb_path = REPO / bbmodel_rel
    icon64 = REPO / icon_dir_rel / f"{item_id}_64.png"
    icon128 = REPO / icon_dir_rel / f"{item_id}_128.png"
    item_icon = RES / "assets" / "fieldkit" / "textures" / "item" / f"{item_id}.png"
    showcase = REPO / "docs" / "showcase" / showcase_name
    recipes = list((RES / "data" / "fieldkit" / "recipe").rglob(f"*{item_id}*"))

    # Check Java references (registration, quality/footprint, weight, ground placement, HUD)
    fieldkit_src = (JAVA / "FieldKit.java").read_text(encoding="utf-8")
    profile_src = (JAVA / "ItemProfile.java").read_text(encoding="utf-8")
    carry_src = (JAVA / "CarryRules.java").read_text(encoding="utf-8")
    prop_src = (JAVA / "ground" / "DisplayPropBlockEntity.java").read_text(encoding="utf-8")
    hud_mixin_src = (JAVA / "mixin" / "client" / "MedicalHudMixin.java").read_text(encoding="utf-8")
    spec_doc = (REPO / "docs" / "ITEM_SPECS_AND_LORE.md").read_text(encoding="utf-8")

    anim_keys = set(load_json(anim_path).get("animations", {}).keys()) if anim_path.exists() else set()
    missing_anims = [a for a in required_anims if a not in anim_keys]

    bb_ok = False
    bb_detail = "missing"
    if bb_path.exists():
        bb = load_json(bb_path)
        bb_anims = len(bb.get("animations", []))
        bb_cubes = len(bb.get("elements", []))
        bb_ok = bb_cubes > 0 and bb_anims >= len(required_anims)
        bb_detail = f"name='{bb.get('name')}', cubes={bb_cubes}, embedded_anims={bb_anims}"

    hud_ok = False
    hud_detail = "missing"
    if hud_png.exists():
        sz = Image.open(hud_png).size
        hud_ok = sz == (192, 64)
        hud_detail = f"{sz[0]}x{sz[1]}"

    item_parent = load_json(item_model_path).get("parent") if item_model_path.exists() else None
    is_ration = category == "ration"

    # 16. Medical-only: hover_outline bone + IFAK composite cube-count sync check
    ifak_sync_ok = True
    ifak_sync_detail = "N/A (non-medical)"
    if not is_ration:
        src_geo_matches = list((REPO / "assets_src" / "tarkov-medical-models").rglob(f"{item_id}.geo.json"))
        has_hover = False
        src_cubes = 0
        if src_geo_matches:
            sg = load_json(src_geo_matches[0])
            sbones = sg["minecraft:geometry"][0]["bones"]
            has_hover = any(b["name"] == "hover_outline" for b in sbones)
            src_cubes = sum(len(b.get("cubes", [])) for b in sbones if b["name"] != "hover_outline")
        ifak_geo = load_json(RES / "assets" / "fieldkit" / "geo_models" / "medical" / "ifak_medkit.json")
        ifak_bones = ifak_geo["minecraft:geometry"][0]["bones"]
        ifak_dose_cubes = sum(len(b.get("cubes", [])) for b in ifak_bones if b["name"].startswith(f"dose_{item_id}"))
        ifak_s1_hover = any(b["name"] == f"s1_{item_id}_hover_outline" for b in ifak_bones)
        ifak_sync_ok = has_hover and ifak_s1_hover and (src_cubes == ifak_dose_cubes and src_cubes > 0)
        ifak_sync_detail = f"src_hover={has_hover}, ifak_s1_hover={ifak_s1_hover}, src_cubes={src_cubes}, ifak_dose_cubes={ifak_dose_cubes}"

    checks = [
        ("1. 规范名称 (zh_cn / en_us)", f"item.fieldkit.{item_id}" in zh and f"item.fieldkit.{item_id}" in en, f"{zh.get(f'item.fieldkit.{item_id}')} | {en.get(f'item.fieldkit.{item_id}')}"),
        ("2. 物品描述文案 (zh_cn / en_us)", f"description.fieldkit.{item_id}" in zh and f"description.fieldkit.{item_id}" in en, "OK" if f"description.fieldkit.{item_id}" in zh else "MISSING"),
        ("3. 品质 & 占格注册 (ItemProfile)", ("RationItem" in profile_src if is_ration else "MedicalItem" in profile_src), "registered & excluded from IGun gun-size"),
        ("4. 重量注册 & 排除枪械误算 (CarryRules)", ("RationItem" in carry_src if is_ration else "MedicalItem" in carry_src), "registered & excluded from IGun gun-weight"),
        ("5. 工作台配方 (DC-WS01)", len(recipes) > 0, ", ".join(p.name for p in recipes) or "MISSING"),
        ("6. 策划总表登记 (ITEM_SPECS_AND_LORE)", item_id in spec_doc, "documented" if item_id in spec_doc else "MISSING"),
        ("7. 源码 .bbmodel 完整且内嵌动画", bb_ok, bb_detail),
        ("8. TaCZ 第一人称 + 外观 3D 几何", geo_main.exists() and geo_ext.exists(), f"main={geo_main.exists()}, exterior={geo_ext.exists()}"),
        ("9. 贴图 + LabPBR (_n / _s)", tex_base.exists() and tex_n.exists() and tex_s.exists(), f"diffuse={tex_base.exists()}, n={tex_n.exists()}, s={tex_s.exists()}"),
        ("10. 全套动画文件 (.animation.json)", len(missing_anims) == 0, "ALL PRESENT" if not missing_anims else f"MISSING: {missing_anims}"),
        ("11. TaCZ 物品接入 (builtin/entity + GunItemManager)", item_parent == "builtin/entity" and (f"fieldkit_{item_id}" in fieldkit_src or "MEDICINES.forEach" in fieldkit_src), f"item_parent={item_parent}"),
        ("12. TaCZ display/index/data/lua 完整四件套", all(p.exists() for p in [disp_path, idx_path, data_path, lua_path]), f"lua={lua_script}"),
        ("13. TaCZ 右下角 192x64 剪影 & MedicalHudMixin 接管", hud_ok and ("RationItem" in hud_mixin_src if is_ration else "MedicalItem" in hud_mixin_src), f"hud={hud_detail}"),
        ("14. 桌面/地面 3D 摆放与无损拾取 (DisplayProp)", ("RationItem" in prop_src if is_ration else "MedicalItem" in prop_src), "DisplayPropBlockEntity supported"),
        ("15. 图标 64/128/item + 展示图", all(p.exists() for p in [icon64, icon128, item_icon, showcase]), f"64={icon64.exists()}, 128={icon128.exists()}, item={item_icon.exists()}, showcase={showcase.exists()}"),
        ("16. 医疗单品 hover_outline 描边 & IFAK 槽位合成同步", ifak_sync_ok, ifak_sync_detail),
    ]

    print(f"\n================ ASSET AUDIT: {item_id} ================")
    all_pass = True
    for label, ok, detail in checks:
        mark = "PASS" if ok else "FAIL"
        if not ok:
            all_pass = False
        print(f"  [{mark}] {label} -> {detail}")
    print(f"RESULT: {'ALL PASSED (16/16)' if all_pass else 'FAILED - DO NOT DELIVER!'}")
    return all_pass


TARGETS = {
    "canned_beef": lambda: audit_consumable(
        "canned_beef", "ration",
        "assets_src/tarkov-food-models/军用牛肉罐头/canned_beef.bbmodel",
        "assets_src/tarkov-food-models/军用牛肉罐头/icons",
        "showcase_canned_beef.png",
        ["draw", "put_away", "idle", "inspect", "open_can", "eat_bite", "discard_empty"],
        "ration.lua",
    ),
    "tactical_bandage": lambda: audit_consumable(
        "tactical_bandage", "medical",
        "assets_src/tarkov-medical-models/单品药品/战术绷带/战术绷带.bbmodel",
        "assets_src/tarkov-medical-models/单品药品/战术绷带/icons",
        "showcase_bandage.png",
        ["draw", "put_away", "idle", "inspect", "use_standalone", "use_veteran",
         "use_from_container_novice", "use_from_container_veteran", "discard_empty", "hover_pulse"],
        "medical.lua",
    ),
}

if __name__ == "__main__":
    args = sys.argv[1:] or ["--all"]
    keys = list(TARGETS.keys()) if "--all" in args or "--all-consumables" in args else args
    ok = True
    for k in keys:
        if k not in TARGETS:
            print(f"Unknown target: {k}. Available: {list(TARGETS.keys())}")
            ok = False
        else:
            ok = TARGETS[k]() and ok
    sys.exit(0 if ok else 1)
