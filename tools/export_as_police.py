"""Deploy finalized Blockbench MCP assets for the 3-tier AS Police Tactical Lineup + AS-Sordin Headset."""
from pathlib import Path
import json
import shutil
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
SRC_GEAR = ROOT / "assets_src/tarkov-gear-models"
SRC_POLICE = SRC_GEAR / "AS警务系列"
SRC_SORDIN = SRC_GEAR / "装备配件/AS特警主动拾音耳机"
PREVIEW_DIR = Path(r"C:\Users\shanghua\.gemini\antigravity\brain\8c5a8d2c-f3e7-48f4-8254-0bee563c5841\preview_renders")

RES = ROOT / "src/main/resources"
ASSETS = RES / "assets/fieldkit"
LOOT = RES / "data/fieldkit/loot_table/blocks"
RECIPES = RES / "data/fieldkit/recipe/station"
SHOWCASE = ROOT / "docs/showcase"


def read_json(path: Path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


def write_json(path: Path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def copy_file(src: Path, dst: Path):
    assert src.exists(), f"Missing source file: {src}"
    dst.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(src, dst)


def write_bedrock_item_model(item_id: str, icon_src: Path):
    copy_file(icon_src, ASSETS / "textures/item" / f"{item_id}.png")
    model = {
        "loader": "neoforge:separate_transforms",
        "base": {"parent": "fieldkit:item/bedrock_display"},
        "perspectives": {
            "gui": {
                "parent": "minecraft:item/generated",
                "textures": {"layer0": f"fieldkit:item/{item_id}"},
            }
        },
    }
    write_json(ASSETS / "models/item" / f"{item_id}.json", model)


def write_station_recipe(subdir: str, item_id: str, group: str, materials: list[dict]):
    recipe = {
        "type": "tacz:gun_smith_table_crafting",
        "materials": materials,
        "result": {
            "type": "custom",
            "item": {"id": f"fieldkit:{item_id}", "count": 1},
            "group": f"fieldkit:{group}",
        },
    }
    write_json(RECIPES / subdir / f"{item_id}.json", recipe)


def mat_item(item_id: str, count: int) -> dict:
    return {"item": {"item": item_id}, "count": count}


def mat_tag(tag_id: str, count: int) -> dict:
    return {"item": {"tag": tag_id}, "count": count}


def cleanup_legacy_as_police():
    legacy_paths = [
        ASSETS / "models/equipment/as_police_helmet.geo.json",
        ASSETS / "models/equipment/as_police_vest.geo.json",
        ASSETS / "models/equipment/as_police_leggings.geo.json",
        ASSETS / "models/equipment/as_police_boots.geo.json",
        ASSETS / "models/item/as_police_helmet.json",
        ASSETS / "models/item/as_police_vest.json",
        ASSETS / "models/item/as_police_leggings.json",
        ASSETS / "models/item/as_police_boots.json",
        ASSETS / "textures/equipment/as_police_armor.png",
        ASSETS / "textures/equipment/as_police_armor_n.png",
        ASSETS / "textures/equipment/as_police_armor_s.png",
        ASSETS / "textures/item/as_police_helmet.png",
        ASSETS / "textures/item/as_police_vest.png",
        ASSETS / "textures/item/as_police_leggings.png",
        ASSETS / "textures/item/as_police_boots.png",
        RECIPES / "armor/as_police_helmet.json",
        RECIPES / "armor/as_police_vest.json",
        RECIPES / "armor/as_police_leggings.json",
        RECIPES / "armor/as_police_boots.json",
        ROOT / "tools/build_as_police_armor.py",
    ]
    removed = 0
    for p in legacy_paths:
        if p.exists():
            p.unlink()
            removed += 1
    print(f"Cleaned {removed} legacy as_police placeholder files.")


def deploy_armor_sets():
    # 1. Blue T3: AS三级警务弹挂甲套装
    t3_dir = SRC_POLICE / "AS三级警务弹挂甲套装"
    for ext in (".png", "_n.png", "_s.png"):
        copy_file(t3_dir / f"as_police_t3_armor{ext}", ASSETS / "textures/equipment" / f"as_police_t3_armor{ext}")
    t3_pieces = [
        ("as_pasgt_helmet", [mat_item("minecraft:iron_helmet", 1), mat_item("fieldkit:fx_supply_pack", 2), mat_tag("c:ingots/iron", 3), mat_item("minecraft:blue_dye", 1)]),
        ("as_ar12_rig_armor", [mat_item("minecraft:iron_chestplate", 1), mat_item("fieldkit:fx_supply_pack", 3), mat_item("minecraft:leather", 4), mat_item("minecraft:blue_dye", 1)]),
        ("as_bdu_leggings", [mat_item("minecraft:iron_leggings", 1), mat_item("fieldkit:fx_supply_pack", 1), mat_item("minecraft:leather", 3), mat_item("minecraft:blue_dye", 1)]),
        ("as_tx_boots", [mat_item("minecraft:iron_boots", 1), mat_item("fieldkit:fx_supply_pack", 1), mat_item("minecraft:leather", 2), mat_item("minecraft:black_dye", 1)]),
    ]
    for piece, mats in t3_pieces:
        write_json(ASSETS / "models/equipment" / f"{piece}.geo.json", read_json(t3_dir / "pieces" / f"{piece}.geo.json"))
        write_bedrock_item_model(piece, t3_dir / "icons" / f"{piece}_64.png")
        write_station_recipe("armor", piece, "armor", mats)

    # 2. Purple T4: AS四级都市防暴套装 (base + 3 skins)
    t4_dir = SRC_POLICE / "AS四级都市防暴套装"
    t4_skins = [
        ("", "minecraft:gray_dye"),
        ("night_crimson", "minecraft:red_dye"),
        ("desert_sand", "minecraft:orange_dye"),
        ("arctic_cobalt", "minecraft:light_blue_dye"),
    ]
    for suffix, _ in t4_skins:
        tex_name = "as_riot_t4_armor" + (f"_{suffix}" if suffix else "")
        src_folder = t4_dir / "skins" if suffix else t4_dir
        for ext in (".png", "_n.png", "_s.png"):
            copy_file(src_folder / f"{tex_name}{ext}", ASSETS / "textures/equipment" / f"{tex_name}{ext}")
    t4_pieces = [
        ("as_rsh4_helmet", [mat_item("minecraft:diamond_helmet", 1), mat_item("fieldkit:as_supply_pack", 2), mat_tag("c:ingots/iron", 4), mat_item("minecraft:tinted_glass", 2)]),
        ("as_rbav_armor", [mat_item("minecraft:diamond_chestplate", 1), mat_item("fieldkit:as_supply_pack", 3), mat_tag("c:ingots/iron", 6), mat_item("minecraft:leather", 4)]),
        ("as_rg4_leggings", [mat_item("minecraft:diamond_leggings", 1), mat_item("fieldkit:as_supply_pack", 2), mat_item("minecraft:leather", 4)]),
        ("as_rbx_boots", [mat_item("minecraft:diamond_boots", 1), mat_item("fieldkit:as_supply_pack", 1), mat_tag("c:ingots/iron", 2), mat_item("minecraft:leather", 3)]),
    ]
    for piece, base_mats in t4_pieces:
        write_json(ASSETS / "models/equipment" / f"{piece}.geo.json", read_json(t4_dir / "pieces" / f"{piece}.geo.json"))
        for suffix, dye in t4_skins:
            item_id = piece + (f"_{suffix}" if suffix else "")
            write_bedrock_item_model(item_id, t4_dir / "icons" / f"{item_id}_64.png")
            write_station_recipe("armor", item_id, "armor", base_mats + [mat_item(dye, 1)])

    # 3. Gold T5: AS五级外骨骼突击套装 (base + 3 skins)
    t5_dir = SRC_POLICE / "AS五级外骨骼突击套装"
    t5_skins = [
        ("", "minecraft:white_dye"),
        ("obsidian_gold", "minecraft:black_dye"),
        ("crimson_titan", "minecraft:red_dye"),
        ("cobalt_aegis", "minecraft:cyan_dye"),
    ]
    for suffix, _ in t5_skins:
        tex_name = "as_exo5_armor" + (f"_{suffix}" if suffix else "")
        src_folder = t5_dir / "skins" if suffix else t5_dir
        for ext in (".png", "_n.png", "_s.png"):
            copy_file(src_folder / f"{tex_name}{ext}", ASSETS / "textures/equipment" / f"{tex_name}{ext}")
    t5_pieces = [
        ("as_exo5_helmet", [mat_item("minecraft:netherite_helmet", 1), mat_item("fieldkit:as_supply_pack", 3), mat_tag("c:ingots/gold", 4), mat_item("minecraft:tinted_glass", 2)]),
        ("as_exo5_armor", [mat_item("minecraft:netherite_chestplate", 1), mat_item("fieldkit:as_supply_pack", 4), mat_tag("c:ingots/gold", 6), mat_item("minecraft:redstone_block", 1)]),
        ("as_exo5_leggings", [mat_item("minecraft:netherite_leggings", 1), mat_item("fieldkit:as_supply_pack", 3), mat_tag("c:ingots/gold", 4)]),
        ("as_exo5_boots", [mat_item("minecraft:netherite_boots", 1), mat_item("fieldkit:as_supply_pack", 2), mat_tag("c:ingots/gold", 2), mat_item("minecraft:leather", 2)]),
    ]
    for piece, base_mats in t5_pieces:
        write_json(ASSETS / "models/equipment" / f"{piece}.geo.json", read_json(t5_dir / "pieces" / f"{piece}.geo.json"))
        for suffix, dye in t5_skins:
            item_id = piece + (f"_{suffix}" if suffix else "")
            write_bedrock_item_model(item_id, t5_dir / "icons" / f"{item_id}_64.png")
            write_station_recipe("armor", item_id, "armor", base_mats + [mat_item(dye, 1)])

    print("Deployed 36 armor variants (T3/T4/T5) + 12 piece .geo.json + 9 LabPBR armor texture sets.")


def deploy_sordin_headset():
    write_json(ASSETS / "models/equipment/as_sordin_headset.geo.json", read_json(SRC_SORDIN / "as_sordin_headset.geo.json"))
    finishes = [
        ("night_black", "minecraft:black_dye"),
        ("police_blue", "minecraft:blue_dye"),
        ("wolf_gray", "minecraft:gray_dye"),
    ]
    for finish, dye in finishes:
        item_id = f"as_sordin_{finish}"
        for ext in (".png", "_n.png", "_s.png"):
            copy_file(SRC_SORDIN / "skins" / f"{item_id}{ext}", ASSETS / "textures/equipment" / f"{item_id}{ext}")
        write_bedrock_item_model(item_id, SRC_SORDIN / "icons" / f"{item_id}_64.png")
        write_station_recipe(
            "armor", item_id, "armor",
            [
                mat_item("fieldkit:fx_supply_pack", 1),
                mat_tag("c:ingots/iron", 2),
                mat_tag("c:ingots/copper", 3),
                mat_item("minecraft:redstone", 3),
                mat_item(dye, 1),
            ],
        )
    print("Deployed AS-Sordin headset (3 finishes + LabPBR + icons + recipes).")


def deploy_bags_and_rigs():
    fallback_rig_display = read_json(SRC_GEAR / "AS精英系列/AS重型医疗胸挂/as_medical_rig.json")["display"]
    fallback_pack_display = read_json(SRC_GEAR / "AS精英系列/AS精英单兵作战背包/as_elite_backpack.json")["display"]
    wrapper_template = read_json(ASSETS / "models/item/basic_rig.json")
    bs_template = read_json(ASSETS / "blockstates/basic_rig.json")
    loot_template = read_json(LOOT / "basic_rig.json")

    t4_skins = [("", "minecraft:gray_dye"), ("night_crimson", "minecraft:red_dye"), ("desert_sand", "minecraft:orange_dye"), ("arctic_cobalt", "minecraft:light_blue_dye")]
    t5_skins = [("", "minecraft:white_dye"), ("obsidian_gold", "minecraft:black_dye"), ("crimson_titan", "minecraft:red_dye"), ("cobalt_aegis", "minecraft:cyan_dye")]

    specs = [
        (
            "as_bp24_backpack", SRC_POLICE / "AS警务突击背包", "backpacks", fallback_pack_display,
            [("", "minecraft:blue_dye")],
            [mat_item("fieldkit:fx_supply_pack", 2), mat_item("minecraft:leather", 4), mat_tag("minecraft:wool", 2)],
        ),
        (
            "as_cr16_riot_rig", SRC_POLICE / "AS都市防暴重型胸挂", "rigs", fallback_rig_display,
            t4_skins,
            [mat_item("fieldkit:basic_rig", 1), mat_item("fieldkit:as_supply_pack", 1), mat_item("minecraft:leather", 4)],
        ),
        (
            "as_bp36_riot_pack", SRC_POLICE / "AS都市防暴破门背包", "backpacks", fallback_pack_display,
            t4_skins,
            [mat_item("fieldkit:as_bp24_backpack", 1), mat_item("fieldkit:as_supply_pack", 1), mat_tag("c:ingots/iron", 2), mat_item("minecraft:leather", 4)],
        ),
        (
            "as_cr22_exo_rig", SRC_POLICE / "AS旗舰外骨骼重型胸挂", "rigs", fallback_rig_display,
            t5_skins,
            [mat_item("fieldkit:as_cr16_riot_rig", 1), mat_item("fieldkit:as_supply_pack", 2), mat_tag("c:ingots/gold", 2)],
        ),
        (
            "as_bp48_exo_pack", SRC_POLICE / "AS旗舰外骨骼重装背囊", "backpacks", fallback_pack_display,
            t5_skins,
            [mat_item("fieldkit:as_bp36_riot_pack", 1), mat_item("fieldkit:as_supply_pack", 2), mat_tag("c:ingots/gold", 3)],
        ),
    ]

    total = 0
    for base, folder, category, fallback_disp, skins, base_mats in specs:
        base_model = read_json(folder / f"{base}.json")
        elements = base_model["elements"]
        display = base_model.get("display", fallback_disp)
        for idx, (suffix, dye) in enumerate(skins):
            name = base + (f"_{suffix}" if suffix else "")
            src_folder = folder / "skins" if suffix else folder
            model = read_json(src_folder / f"{name}.json")
            disp = model.get("display", display)
            block_json = {"textures": {"0": f"fieldkit:block/{name}", "particle": "#0"}}
            if idx == 0:
                block_json["elements"] = elements
            else:
                block_json["parent"] = f"fieldkit:block/{base}"
            write_json(ASSETS / "models/block" / f"{name}.json", block_json)

            item_json = json.loads(json.dumps(wrapper_template))
            item_json["base"] = {"parent": f"fieldkit:block/{name}", "display": disp}
            item_json["perspectives"]["gui"]["textures"]["layer0"] = f"fieldkit:item/{name}"
            write_json(ASSETS / "models/item" / f"{name}.json", item_json)

            bs_json = json.loads(json.dumps(bs_template))
            for v in bs_json["variants"].values():
                v["model"] = f"fieldkit:block/{name}"
            write_json(ASSETS / "blockstates" / f"{name}.json", bs_json)

            loot_json = json.loads(json.dumps(loot_template))
            loot_json["pools"][0]["entries"][0]["name"] = f"fieldkit:{name}"
            write_json(LOOT / f"{name}.json", loot_json)

            for ext in (".png", "_n.png", "_s.png"):
                copy_file(src_folder / f"{name}{ext}", ASSETS / "textures/block" / f"{name}{ext}")
            copy_file(folder / "icons" / f"{name}_64.png", ASSETS / "textures/item" / f"{name}.png")

            write_station_recipe(category, name, category, base_mats + [mat_item(dye, 1)])
            total += 1
    print(f"Deployed {total} GearItem bag/rig variants (models, blockstates, loot tables, LabPBR, icons, recipes).")


def deploy_huds_and_showcases():
    huds = [
        "as_pasgt_helmet_hud.png",
        "as_ar12_rig_armor_hud.png",
        "as_rsh4_helmet_hud.png",
        "as_rbav_armor_hud.png",
        "as_exo5_helmet_hud.png",
        "as_exo5_armor_hud.png",
    ]
    for h in huds:
        src = PREVIEW_DIR / h
        dst = ASSETS / "textures/medical" / h
        copy_file(src, dst)
        sz = Image.open(dst).size
        assert sz == (192, 64), f"HUD {h} has wrong size {sz}, expected (192, 64)"
    print(f"Deployed & verified {len(huds)} 192x64 white HUD silhouettes.")

    showcases = [
        ("as_sordin_night_black_bare.png", "showcase_as_sordin.png"),
        ("armor_full_front.png", "showcase_as_police_t3.png"),
        ("t4_armor_front.png", "showcase_as_riot_t4.png"),
        ("t5_armor_front.png", "showcase_as_exo5_t5.png"),
    ]
    for src_name, dst_name in showcases:
        src = PREVIEW_DIR / src_name
        if src.exists():
            copy_file(src, SHOWCASE / dst_name)
    print("Copied showcase renders to docs/showcase/.")


def sync_lang_files():
    zh_path = ASSETS / "lang/zh_cn.json"
    en_path = ASSETS / "lang/en_us.json"
    zh = read_json(zh_path)
    en = read_json(en_path)

    # Remove legacy placeholder keys
    for old_key in [
        "item.fieldkit.as_police_helmet", "description.fieldkit.as_police_helmet",
        "item.fieldkit.as_police_vest", "description.fieldkit.as_police_vest",
        "item.fieldkit.as_police_leggings", "description.fieldkit.as_police_leggings",
        "item.fieldkit.as_police_boots", "description.fieldkit.as_police_boots",
    ]:
        zh.pop(old_key, None)
        en.pop(old_key, None)

    entries = {
        # Tooltips
        "tooltip.fieldkit.rig_armor_cells": ("内置弹挂  %s格", "Built-in Rig  %s slots"),
        "tooltip.fieldkit.hearing_delta": ("听力  %s", "Hearing  %s"),

        # --- Blue Tier 3: AS Police Duty Armored-Rig 5-Piece Set ---
        "item.fieldkit.as_pasgt_helmet": ("AS-PASGT 警务防弹头盔", "AS-PASGT Police Ballistic Helmet"),
        "color.fieldkit.as_pasgt_helmet": ("警务藏青", "Police Navy"),
        "description.fieldkit.as_pasgt_helmet": (
            "AS 防务警务特勤制式三级防弹盔，配备额前防风护目镜、双侧 ARC 导轨与后脑配重包，可直装主动战术耳机。",
            "Aegis Stratagem Level III police tactical helmet with brow goggles, dual ARC rails for active headsets, and rear counterweight pouch.",
        ),
        "item.fieldkit.as_ar12_rig_armor": ("AS-AR12 警务弹挂甲", "AS-AR12 Police Armored Rig"),
        "color.fieldkit.as_ar12_rig_armor": ("警务藏青", "Police Navy"),
        "description.fieldkit.as_ar12_rig_armor": (
            "AS 防务集三级上胸防护与 12 格分仓弹挂于一体的警务突击携行甲，自带前后插板仓、梯形高拱肩带与立体步枪弹匣包。",
            "Integrated Level III upper-chest ballistic carrier with a 12-slot tactical rig, trapezoidal arched straps, and front/back plate pockets.",
        ),
        "item.fieldkit.as_bdu_leggings": ("AS-BDU 警务作训裤", "AS-BDU Police Duty Pants"),
        "color.fieldkit.as_bdu_leggings": ("警务藏青", "Police Navy"),
        "description.fieldkit.as_bdu_leggings": (
            "藏青耐磨防刮警务作训裤，集成双绑带硬壳护膝与侧腿快拔枪套，行动轻便且防护实用。",
            "Abrasion-resistant police navy duty trousers with dual-strapped hard-shell knee pads and a drop-leg side holster.",
        ),
        "item.fieldkit.as_tx_boots": ("AS-TX 警务高帮战术靴", "AS-TX Police High-Top Boots"),
        "color.fieldkit.as_tx_boots": ("哑光黑灰", "Matte Black & Gray"),
        "description.fieldkit.as_tx_boots": (
            "哑光黑灰拼接高帮警务作战靴，配锯齿防滑厚底与加固靴头，兼顾城市追击机动与脚踝支撑。",
            "Matte black-gray high-top police boots with lugged traction soles and reinforced toes for agile urban pursuit.",
        ),
        "gear.fieldkit.as_bp24_backpack": ("-BP24 警务突击背包", "-BP24 Police Assault Pack"),
        "item.fieldkit.as_bp24_backpack": ("AS-BP24 警务突击背包", "AS-BP24 Police Assault Pack"),
        "block.fieldkit.as_bp24_backpack": ("AS-BP24 警务突击背包", "AS-BP24 Police Assault Pack"),
        "color.fieldkit.as_bp24_backpack": ("警务藏青", "Police Navy"),
        "description.fieldkit.as_bp24_backpack": (
            "AS 防务为警务特勤小队配发的 24 格紧凑突击包，主仓规整且两侧附袋与无线电天线收纳利落贴身。",
            "Compact 24-slot tactical assault pack issued to AS police teams, pairing a structured main bay with snug side utility pouches.",
        ),

        # --- AS-Sordin Dual-Mode Headset (3 Finishes) ---
        "item.fieldkit.as_sordin": ("AS-Sordin 特警主动拾音耳机", "AS-Sordin Police Active Headset"),
        "description.fieldkit.as_sordin": (
            "AS 防务与声学部门联合调校的暖厚低音主动拾音耳机，久戴不累耳，支持裸戴头梁与头盔 ARC 导轨双形态切换。",
            "Warm, fatigue-free active pickup headset tuned by AS Acoustics; switches cleanly between bare headband and helmet ARC rail mounts.",
        ),
        "color.fieldkit.as_sordin_night_black": ("夜影黑", "Night Black"),
        "color.fieldkit.as_sordin_police_blue": ("警务蓝", "Police Blue"),
        "color.fieldkit.as_sordin_wolf_gray": ("狼灰", "Wolf Gray"),

        # --- Purple Tier 4: AS Urban Heavy Riot 6-Piece Set ---
        "item.fieldkit.as_rsh4_helmet": ("AS-RSH4 重型防暴防弹头盔", "AS-RSH4 Heavy Riot Helmet"),
        "description.fieldkit.as_rsh4_helmet": (
            "AS 防务四级全耳包覆式重型防暴盔，配透明防弹面罩与加强护耳，正面抗打击极强但厚重封闭盔壳会略微减弱外界听觉。",
            "Level IV full-ear urban riot ballistic helmet with seamless transparent ballistic visor; heavy enclosed shell trades slight hearing clarity for frontal survivability.",
        ),
        "item.fieldkit.as_rbav_armor": ("AS-RBAV 都市重型防暴护甲", "AS-RBAV Urban Heavy Riot Armor"),
        "description.fieldkit.as_rbav_armor": (
            "AS 防务四级高覆盖防暴重甲，全面包覆胸腹与上臂并预留前后插板仓，净面 MOLLE 结构便于稳固叠穿独立重型胸挂。",
            "Level IV high-coverage urban riot armor shielding chest, abdomen, and upper arms with clean MOLLE mounting for standalone heavy chest rigs.",
        ),
        "item.fieldkit.as_rg4_leggings": ("AS-RG4 重型防暴护腿", "AS-RG4 Heavy Riot Leggings"),
        "description.fieldkit.as_rg4_leggings": (
            "多段式抗冲击防暴作战护腿，配备外置硬质护膝与大腿装甲片，无惧室内破门碎屑与近距流弹。",
            "Segmented anti-impact riot trousers with reinforced knee armor and thigh shields built for close-quarters breaching.",
        ),
        "item.fieldkit.as_rbx_boots": ("AS-RBX 防暴防砸重型战靴", "AS-RBX Heavy Riot Boots"),
        "description.fieldkit.as_rbx_boots": (
            "复合防砸鞋头与加厚防穿刺鞋底的重型防暴战靴，专为建筑碎石与高烈度巷战环境设计。",
            "Reinforced composite-toe, puncture-resistant heavy riot boots engineered for rubble and high-intensity urban engagements.",
        ),
        "gear.fieldkit.as_cr16_riot_rig": ("-CR16 都市防暴重型胸挂", "-CR16 Urban Riot Chest Rig"),
        "description.fieldkit.as_cr16_riot_rig": (
            "AS 防务 16 格防暴突击胸挂，采用梯形高拱肩带与中空快拔弹匣仓，配浅灰透气网布内衬，稳固贴合重甲胸前。",
            "16-slot urban riot chest rig with arched trapezoidal straps, hollowed quick-draw mag bays, and breathable gray mesh lining.",
        ),
        "gear.fieldkit.as_bp36_riot_pack": ("-BP36 都市防暴破门背包", "-BP36 Urban Breaching Pack"),
        "description.fieldkit.as_bp36_riot_pack": (
            "AS 防务 36 格破门攻坚背囊，外挂重型破门撬棍与高增益电台包，足以承载整场城市清剿的破拆与弹药补给。",
            "36-slot urban breaching pack carrying an external Halligan pry bar and comms pouch for sustained room-clearing operations.",
        ),

        # --- Gold Tier 5: AS Flagship Exoskeleton Assault 6-Piece Set ---
        "item.fieldkit.as_exo5_helmet": ("AS-EXO5 外骨骼全包防弹头盔", "AS-EXO5 Exoskeleton Ballistic Helmet"),
        "description.fieldkit.as_exo5_helmet": (
            "AS 防务旗舰级五级全包外骨骼头盔，配备无缝复合光学面罩与内置有源声学传感阵列，无需外挂耳机即可增强战场听觉感知。",
            "Flagship Level V enclosed exoskeleton helmet with seamless armored visor and integrated active acoustic sensor array enhancing battlefield awareness.",
        ),
        "item.fieldkit.as_exo5_armor": ("AS-EXO5 动力外骨骼重型护甲", "AS-EXO5 Powered Exoskeleton Armor"),
        "description.fieldkit.as_exo5_armor": (
            "AS 防务五级动力外骨骼重甲，脊椎与肩部高强度机械连杆有效分担沉重负载，同时提供胸腹上臂全覆盖防弹与双插板仓。",
            "Flagship Level V powered exoskeleton armor whose articulated spine and shoulder struts offset heavy load while shielding chest, abdomen, and upper arms.",
        ),
        "item.fieldkit.as_exo5_leggings": ("AS-EXO5 外骨骼动力护腿", "AS-EXO5 Exoskeleton Leggings"),
        "description.fieldkit.as_exo5_leggings": (
            "外置液压助力连杆与三级陶瓷膝胫护甲结合的旗舰动力护腿，确保重装突击手在掩体间保持迅捷步伐。",
            "Articulated load-bearing exoskeleton trousers fused with Level III knee and shin armor for agile heavy-assault movement.",
        ),
        "item.fieldkit.as_exo5_boots": ("AS-EXO5 外骨骼减震战靴", "AS-EXO5 Exoskeleton Shock Boots"),
        "description.fieldkit.as_exo5_boots": (
            "配金属外框锁扣与缓冲液压后跟的三级旗舰突击战靴，可稳稳吸收重装落地冲击。",
            "Level III assault boots featuring external alloy frames and shock-absorbing heels built for heavy exoskeleton loads.",
        ),
        "gear.fieldkit.as_cr22_exo_rig": ("-CR22 旗舰模块化外骨骼胸挂", "-CR22 Flagship Exoskeleton Chest Rig"),
        "description.fieldkit.as_cr22_exo_rig": (
            "AS 防务 22 格旗舰模块化胸挂，与外骨骼甲前部锁点严丝合缝，中空快拆步枪袋与双医疗方仓一应俱全。",
            "22-slot flagship modular chest rig locking cleanly onto exoskeleton armor with hollowed rifle mag bays and twin utility compartments.",
        ),
        "gear.fieldkit.as_bp48_exo_pack": ("-BP48 旗舰外骨骼重装背囊", "-BP48 Flagship Exoskeleton Pack"),
        "description.fieldkit.as_bp48_exo_pack": (
            "AS 防务 48 格重装外骨骼背囊，外置合金骨架、能量筒与双频通信天线，兼具巨量收纳与轻快背负体验。",
            "48-slot flagship exoskeleton pack framed in structural alloy with external power cell, dual comms antennas, and balanced weight distribution.",
        ),
    }

    t4_colors = [
        ("", "风暴灰", "Storm Gray"),
        ("night_crimson", "夜影红", "Night Crimson"),
        ("desert_sand", "沙暴棕", "Desert Sand"),
        ("arctic_cobalt", "极地蓝", "Arctic Cobalt"),
    ]
    t5_colors = [
        ("", "钛雾白", "Titanium Mist"),
        ("obsidian_gold", "黑曜金", "Obsidian Gold"),
        ("crimson_titan", "猩红刃", "Crimson Blade"),
        ("cobalt_aegis", "苍穹青", "Azure Aegis"),
    ]

    for base in ("as_rsh4_helmet", "as_rbav_armor", "as_rg4_leggings", "as_rbx_boots"):
        for suffix, cz, ce in t4_colors:
            item_id = base + (f"_{suffix}" if suffix else "")
            entries[f"color.fieldkit.{item_id}"] = (cz, ce)
            if suffix:
                entries[f"item.fieldkit.{item_id}"] = entries[f"item.fieldkit.{base}"]

    for base, title_zh, title_en in [
        ("as_cr16_riot_rig", "AS-CR16 都市防暴重型胸挂", "AS-CR16 Urban Riot Chest Rig"),
        ("as_bp36_riot_pack", "AS-BP36 都市防暴破门背包", "AS-BP36 Urban Breaching Pack"),
    ]:
        for suffix, cz, ce in t4_colors:
            item_id = base + (f"_{suffix}" if suffix else "")
            entries[f"item.fieldkit.{item_id}"] = (title_zh, title_en)
            entries[f"block.fieldkit.{item_id}"] = (title_zh, title_en)
            entries[f"color.fieldkit.{item_id}"] = (cz, ce)

    for base in ("as_exo5_helmet", "as_exo5_armor", "as_exo5_leggings", "as_exo5_boots"):
        for suffix, cz, ce in t5_colors:
            item_id = base + (f"_{suffix}" if suffix else "")
            entries[f"color.fieldkit.{item_id}"] = (cz, ce)
            if suffix:
                entries[f"item.fieldkit.{item_id}"] = entries[f"item.fieldkit.{base}"]

    for base, title_zh, title_en in [
        ("as_cr22_exo_rig", "AS-CR22 旗舰模块化外骨骼胸挂", "AS-CR22 Flagship Exoskeleton Chest Rig"),
        ("as_bp48_exo_pack", "AS-BP48 旗舰外骨骼重装背囊", "AS-BP48 Flagship Exoskeleton Pack"),
    ]:
        for suffix, cz, ce in t5_colors:
            item_id = base + (f"_{suffix}" if suffix else "")
            entries[f"item.fieldkit.{item_id}"] = (title_zh, title_en)
            entries[f"block.fieldkit.{item_id}"] = (title_zh, title_en)
            entries[f"color.fieldkit.{item_id}"] = (cz, ce)

    for k, (v_zh, v_en) in entries.items():
        zh[k] = v_zh
        en[k] = v_en

    write_json(zh_path, zh)
    write_json(en_path, en)
    print(f"Synced {len(entries)} bilingual localization entries to zh_cn.json & en_us.json.")


if __name__ == "__main__":
    cleanup_legacy_as_police()
    deploy_armor_sets()
    deploy_sordin_headset()
    deploy_bags_and_rigs()
    deploy_huds_and_showcases()
    sync_lang_files()
    print("ALL AS POLICE ASSETS DEPLOYED SUCCESSFULLY!")
