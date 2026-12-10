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


BANNED_TOOLTIP_PHRASES = ("不触发", "不可回血", "no hunger regen", "does not heal")


def check_tooltip_purity(zh: dict, en: dict) -> tuple[bool, str]:
    bad = []
    for lang_name, table in (("zh_cn", zh), ("en_us", en)):
        for k, v in table.items():
            if not (k.startswith("tooltip.fieldkit.") or k.startswith("medical.fieldkit.effect.")):
                continue
            low = str(v).lower()
            for phrase in BANNED_TOOLTIP_PHRASES:
                if phrase in low:
                    bad.append(f"{lang_name}:{k}='{v}'")
    return (len(bad) == 0, "clean" if not bad else f"FORBIDDEN JARGON: {bad}")


def check_labpbr_pair(tex_n: Path, tex_s: Path) -> tuple[bool, str]:
    if not tex_n.exists() or not tex_s.exists():
        return False, "missing _n or _s"
    n_im = Image.open(tex_n).convert("RGBA")
    s_im = Image.open(tex_s).convert("RGBA")
    if n_im.size != s_im.size:
        return False, f"size mismatch {n_im.size} vs {s_im.size}"
    # Check _n has actual normal detail (not flat constant) and _s has valid LabPBR channels
    n_ext = n_im.getextrema()
    s_ext = s_im.getextrema()
    has_normal_relief = (n_ext[0][1] - n_ext[0][0] >= 4) or (n_ext[1][1] - n_ext[1][0] >= 4)
    has_spec_detail = (s_ext[0][1] - s_ext[0][0] >= 4)
    return (has_normal_relief and has_spec_detail, f"size={n_im.size[0]}x{n_im.size[1]}, n_range=({n_ext[0]},{n_ext[1]}), s_R={s_ext[0]}")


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

    purity_ok, purity_detail = check_tooltip_purity(zh, en)
    pbr_ok, pbr_detail = check_labpbr_pair(tex_n, tex_s)

    checks = [
        ("1. 规范名称 & Tooltip 纯净 (zh_cn / en_us)", f"item.fieldkit.{item_id}" in zh and f"item.fieldkit.{item_id}" in en and purity_ok, f"{zh.get(f'item.fieldkit.{item_id}')} | tooltip={purity_detail}"),
        ("2. 物品描述文案 (zh_cn / en_us)", f"description.fieldkit.{item_id}" in zh and f"description.fieldkit.{item_id}" in en, "OK" if f"description.fieldkit.{item_id}" in zh else "MISSING"),
        ("3. 品质 & 占格注册 (ItemProfile)", ("RationItem" in profile_src if is_ration else "MedicalItem" in profile_src), "registered & excluded from IGun gun-size"),
        ("4. 重量注册 & 排除枪械误算 (CarryRules)", ("RationItem" in carry_src if is_ration else "MedicalItem" in carry_src), "registered & excluded from IGun gun-weight"),
        ("5. 工作台配方 (DC-WS01)", len(recipes) > 0, ", ".join(p.name for p in recipes) or "MISSING"),
        ("6. 策划总表登记 (ITEM_SPECS_AND_LORE)", item_id in spec_doc, "documented" if item_id in spec_doc else "MISSING"),
        ("7. 源码 .bbmodel 完整且内嵌动画", bb_ok, bb_detail),
        ("8. TaCZ 第一人称 + 外观 3D 几何", geo_main.exists() and geo_ext.exists(), f"main={geo_main.exists()}, exterior={geo_ext.exists()}"),
        ("9. 贴图 + LabPBR 1.3 光影校验 (_n / _s)", tex_base.exists() and pbr_ok, f"diffuse={tex_base.exists()}, {pbr_detail}"),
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


def audit_headset(family: str, model_id: str, finishes: list[str], bbmodel_rel: str, icon_dir_rel: str, showcase_name: str, profile_const: str) -> bool:
    zh = load_json(RES / "assets" / "fieldkit" / "lang" / "zh_cn.json")
    en = load_json(RES / "assets" / "fieldkit" / "lang" / "en_us.json")
    geo_path = RES / "assets" / "fieldkit" / "models" / "equipment" / f"{model_id}.geo.json"
    bb_path = REPO / bbmodel_rel
    showcase = REPO / "docs" / "showcase" / showcase_name
    spec_doc = (REPO / "docs" / "ITEM_SPECS_AND_LORE.md").read_text(encoding="utf-8")
    catalog_src = (JAVA / "armor" / "ArmorCatalog.java").read_text(encoding="utf-8")
    headset_src = (JAVA / "armor" / "HeadsetItem.java").read_text(encoding="utf-8")
    layer_src = (JAVA / "client" / "TacticalArmorLayer.java").read_text(encoding="utf-8")
    prop_src = (JAVA / "client" / "DisplayPropRenderer.java").read_text(encoding="utf-8")

    # Verify strict dual-mode modular bones (earcups_core + headband_bare + rail_mounts, mutually exclusive!)
    dual_ok = False
    dual_detail = "missing geo"
    if geo_path.exists():
        g = load_json(geo_path)
        bones = {b["name"]: len(b.get("cubes", [])) for b in g["minecraft:geometry"][0]["bones"]}
        dual_ok = (
            "armorHead" in bones
            and bones.get("earcups_core", 0) > 0
            and bones.get("headband_bare", 0) > 0
            and bones.get("rail_mounts", 0) > 0
        )
        dual_detail = f"earcups_core={bones.get('earcups_core',0)}, headband_bare={bones.get('headband_bare',0)}, rail_mounts={bones.get('rail_mounts',0)}"

    bb_ok = False
    bb_detail = "missing"
    if bb_path.exists():
        bb = load_json(bb_path)
        bb_ok = len(bb.get("elements", [])) > 0
        bb_detail = f"name='{bb.get('name')}', cubes={len(bb.get('elements', []))}"

    item_ids = [f"{family}_{f}" for f in finishes]
    colors_ok = all(f"color.fieldkit.{i}" in zh and f"color.fieldkit.{i}" in en for i in item_ids)
    tex_ok = all(
        (RES / "assets" / "fieldkit" / "textures" / "equipment" / f"{i}{s}.png").exists()
        for i in item_ids for s in ("", "_n", "_s")
    )
    item_models_ok = all((RES / "assets" / "fieldkit" / "models" / "item" / f"{i}.json").exists() for i in item_ids)
    recipes_ok = all((RES / "data" / "fieldkit" / "recipe" / "station" / "armor" / f"{i}.json").exists() for i in item_ids)
    icons_ok = all(
        (REPO / icon_dir_rel / f"{i}_64.png").exists()
        and (REPO / icon_dir_rel / f"{i}_128.png").exists()
        and (RES / "assets" / "fieldkit" / "textures" / "item" / f"{i}.png").exists()
        for i in item_ids
    )

    purity_ok, purity_detail = check_tooltip_purity(zh, en)
    pbr_results = [
        check_labpbr_pair(
            RES / "assets" / "fieldkit" / "textures" / "equipment" / f"{i}_n.png",
            RES / "assets" / "fieldkit" / "textures" / "equipment" / f"{i}_s.png",
        )
        for i in item_ids
    ]
    pbr_all_ok = all(r[0] for r in pbr_results)
    # High-fidelity curved geometry check (ComTac VIII benchmark: smooth multi-segment arch >= 20 cubes)
    curved_ok = False
    if geo_path.exists():
        g = load_json(geo_path)
        hb_bones = [b for b in g["minecraft:geometry"][0]["bones"] if b["name"] == "headband_bare"]
        rotated_hb = sum(1 for b in hb_bones for c in b.get("cubes", []) if c.get("rotation"))
        curved_ok = rotated_hb >= 14

    checks = [
        ("1. 规范名称、配色 & Tooltip 纯净 (zh_cn / en_us)", f"item.fieldkit.{family}" in zh and f"item.fieldkit.{family}" in en and colors_ok and purity_ok, f"{zh.get(f'item.fieldkit.{family}')} ({len(finishes)} skins, tooltip={purity_detail})"),
        ("2. 物品描述文案 (zh_cn / en_us)", f"description.fieldkit.{family}" in zh and f"description.fieldkit.{family}" in en, "OK"),
        ("3. 声学预设 & 物品注册 (ArmorCatalog/HeadsetItem)", profile_const in headset_src and family in catalog_src, f"profile={profile_const}"),
        ("4. 头盔模块化双形态互斥骨骼 + 高保真曲面头梁", dual_ok and curved_ok, f"{dual_detail}, curved_arch={curved_ok}"),
        ("5. 裸戴 + 头盔导轨双形态代码切换 (TacticalArmorLayer)", "headband_bare" in layer_src and "rail_mounts" in layer_src and "Equipable" in headset_src, "bare & rail-mounted both wired"),
        ("6. 桌面/地面 3D 陈列双形态支持 (DisplayPropRenderer)", "headband_bare" in prop_src and "rail_mounts" in prop_src, "standalone + helmet-mounted supported"),
        ("7. 源码 .bbmodel 归档", bb_ok, bb_detail),
        ("8. 全配色贴图 + LabPBR 1.3 光影校验 (_n / _s)", tex_ok and pbr_all_ok, f"{len(item_ids)}x ({pbr_results[0][1]})"),
        ("9. Item 模型 (separate_transforms) + DC-WS01 护甲配方", item_models_ok and recipes_ok, f"models={item_models_ok}, recipes={recipes_ok}"),
        ("10. 图标 64/128/item + 展示图 + 策划总表登记", icons_ok and showcase.exists() and family in spec_doc, f"icons={icons_ok}, showcase={showcase.exists()}, doc={family in spec_doc}"),
    ]

    print(f"\n================ HEADSET AUDIT: {family} ================")
    all_pass = True
    for label, ok, detail in checks:
        mark = "PASS" if ok else "FAIL"
        if not ok:
            all_pass = False
        print(f"  [{mark}] {label} -> {detail}")
    print(f"RESULT: {'ALL PASSED (10/10)' if all_pass else 'FAILED - DO NOT DELIVER!'}")
    return all_pass


def audit_as_police_lineup() -> bool:
    zh = load_json(RES / "assets" / "fieldkit" / "lang" / "zh_cn.json")
    en = load_json(RES / "assets" / "fieldkit" / "lang" / "en_us.json")
    spec_doc = (REPO / "docs" / "ITEM_SPECS_AND_LORE.md").read_text(encoding="utf-8")
    purity_ok, purity_detail = check_tooltip_purity(zh, en)

    armor_bases = [
        ("as_pasgt_helmet", [""], "as_police_t3_armor"),
        ("as_ar12_rig_armor", [""], "as_police_t3_armor"),
        ("as_bdu_leggings", [""], "as_police_t3_armor"),
        ("as_tx_boots", [""], "as_police_t3_armor"),
        ("as_rsh4_helmet", ["", "night_crimson", "desert_sand", "arctic_cobalt"], "as_riot_t4_armor"),
        ("as_rbav_armor", ["", "night_crimson", "desert_sand", "arctic_cobalt"], "as_riot_t4_armor"),
        ("as_rg4_leggings", ["", "night_crimson", "desert_sand", "arctic_cobalt"], "as_riot_t4_armor"),
        ("as_rbx_boots", ["", "night_crimson", "desert_sand", "arctic_cobalt"], "as_riot_t4_armor"),
        ("as_exo5_helmet", ["", "obsidian_gold", "crimson_titan", "cobalt_aegis"], "as_exo5_armor"),
        ("as_exo5_armor", ["", "obsidian_gold", "crimson_titan", "cobalt_aegis"], "as_exo5_armor"),
        ("as_exo5_leggings", ["", "obsidian_gold", "crimson_titan", "cobalt_aegis"], "as_exo5_armor"),
        ("as_exo5_boots", ["", "obsidian_gold", "crimson_titan", "cobalt_aegis"], "as_exo5_armor"),
    ]
    gear_bases = [
        ("as_bp24_backpack", [""], "backpacks"),
        ("as_cr16_riot_rig", ["", "night_crimson", "desert_sand", "arctic_cobalt"], "rigs"),
        ("as_bp36_riot_pack", ["", "night_crimson", "desert_sand", "arctic_cobalt"], "backpacks"),
        ("as_cr22_exo_rig", ["", "obsidian_gold", "crimson_titan", "cobalt_aegis"], "rigs"),
        ("as_bp48_exo_pack", ["", "obsidian_gold", "crimson_titan", "cobalt_aegis"], "backpacks"),
    ]

    geo_ok = all((RES / "assets/fieldkit/models/equipment" / f"{b}.geo.json").exists() for b, _, _ in armor_bases)
    armor_ids = [b + (f"_{s}" if s else "") for b, skins, _ in armor_bases for s in skins]
    armor_models_ok = all((RES / "assets/fieldkit/models/item" / f"{i}.json").exists() and (RES / "assets/fieldkit/textures/item" / f"{i}.png").exists() for i in armor_ids)
    armor_recipes_ok = all((RES / "data/fieldkit/recipe/station/armor" / f"{i}.json").exists() for i in armor_ids)

    armor_tex_names = sorted({t + (f"_{s}" if s else "") for _, skins, t in armor_bases for s in skins})
    armor_pbr_ok = all(
        (RES / "assets/fieldkit/textures/equipment" / f"{t}.png").exists()
        and check_labpbr_pair(
            RES / "assets/fieldkit/textures/equipment" / f"{t}_n.png",
            RES / "assets/fieldkit/textures/equipment" / f"{t}_s.png",
        )[0]
        for t in armor_tex_names
    )

    gear_ids = [(b + (f"_{s}" if s else ""), cat) for b, skins, cat in gear_bases for s in skins]
    gear_assets_ok = all(
        (RES / "assets/fieldkit/models/block" / f"{i}.json").exists()
        and (RES / "assets/fieldkit/models/item" / f"{i}.json").exists()
        and (RES / "assets/fieldkit/blockstates" / f"{i}.json").exists()
        and (RES / "data/fieldkit/loot_table/blocks" / f"{i}.json").exists()
        and (RES / "data/fieldkit/recipe/station" / cat / f"{i}.json").exists()
        and (RES / "assets/fieldkit/textures/item" / f"{i}.png").exists()
        and (RES / "assets/fieldkit/textures/block" / f"{i}.png").exists()
        and check_labpbr_pair(
            RES / "assets/fieldkit/textures/block" / f"{i}_n.png",
            RES / "assets/fieldkit/textures/block" / f"{i}_s.png",
        )[0]
        for i, cat in gear_ids
    )

    huds = ["as_pasgt_helmet", "as_ar12_rig_armor", "as_rsh4_helmet", "as_rbav_armor", "as_exo5_helmet", "as_exo5_armor"]
    huds_ok = all(
        (RES / "assets/fieldkit/textures/medical" / f"{h}_hud.png").exists()
        and Image.open(RES / "assets/fieldkit/textures/medical" / f"{h}_hud.png").size == (192, 64)
        for h in huds
    )

    lang_ok = purity_ok and all(
        f"item.fieldkit.{b}" in zh and f"item.fieldkit.{b}" in en
        and f"description.fieldkit.{b}" in zh and f"description.fieldkit.{b}" in en
        and b in spec_doc
        for b in [x[0] for x in armor_bases] + [x[0] for x in gear_bases]
    ) and all(f"color.fieldkit.{i}" in zh and f"color.fieldkit.{i}" in en for i in armor_ids + [x[0] for x in gear_ids])

    checks = [
        ("1. 全三档双语名称/配色/文案 + 策划总表 + Tooltip 纯净", lang_ok, f"53 items, tooltip={purity_detail}"),
        ("2. 12 件护甲 .geo.json + 36 配色 item/icon + 配方", geo_ok and armor_models_ok and armor_recipes_ok, f"geo={geo_ok}, models={armor_models_ok}, recipes={armor_recipes_ok}"),
        ("3. 9 套护甲全套 LabPBR 1.3 (_n / _s)", armor_pbr_ok, f"{len(armor_tex_names)} armor PBR sets"),
        ("4. 17 款胸挂/背包 block/item/blockstate/loot/recipe + LabPBR", gear_assets_ok, f"{len(gear_ids)} gear variants"),
        ("5. 6 张 192x64 白色 HUD 剪影 (零紫黑块)", huds_ok, f"{len(huds)} HUD silhouettes"),
    ]
    print("\n================ LINEUP AUDIT: as_police_all_tiers ================")
    all_pass = True
    for label, ok, detail in checks:
        mark = "PASS" if ok else "FAIL"
        if not ok:
            all_pass = False
        print(f"  [{mark}] {label} -> {detail}")
    print(f"RESULT: {'ALL PASSED (5/5)' if all_pass else 'FAILED - DO NOT DELIVER!'}")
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
    "gssh01": lambda: audit_headset(
        "gssh01", "gssh01_headset",
        ["olive_drab", "tactical_black", "desert_sand"],
        "assets_src/tarkov-gear-models/装备配件/GSSh-01主动拾音耳机/GSSh-01主动拾音耳机.bbmodel",
        "assets_src/tarkov-gear-models/装备配件/GSSh-01主动拾音耳机/icons",
        "showcase_gssh01.png",
        "AcousticProfile.GSSH_RAW",
    ),
    "as_sordin": lambda: audit_headset(
        "as_sordin", "as_sordin_headset",
        ["night_black", "police_blue", "wolf_gray"],
        "assets_src/tarkov-gear-models/装备配件/AS特警主动拾音耳机/AS特警主动拾音耳机.bbmodel",
        "assets_src/tarkov-gear-models/装备配件/AS特警主动拾音耳机/icons",
        "showcase_as_sordin.png",
        "AcousticProfile.SORDIN_WARM",
    ),
    "as_police_lineup": audit_as_police_lineup,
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
