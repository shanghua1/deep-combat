"""Import the AS armor, SAPI inserts, ComTac finishes and tactical workbench."""
import json
from pathlib import Path
import shutil

root = Path(__file__).resolve().parents[1]
gear = root / "assets_src/tarkov-gear-models"
assets = root / "src/main/resources/assets/fieldkit"
loot = root / "src/main/resources/data/fieldkit/loot_table/blocks"


def read(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def copy(path, target):
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(path, target)


def geometry(source, name):
    write(assets / "models/equipment" / (name + ".geo.json"), read(source))


def textures(source, name, directory="equipment"):
    for suffix in (".png", "_n.png", "_s.png"):
        copy(source / (name + suffix), assets / "textures" / directory / (name + suffix))


def inventory_icon(source, name, base=None):
    copy(source / (name + "_64.png"), assets / "textures/item" / (name + ".png"))
    icon = {"parent": "minecraft:item/generated", "textures": {"layer0": "fieldkit:item/" + name}}
    if base is None:
        model = {"loader": "neoforge:separate_transforms", "base": {"parent": "fieldkit:item/bedrock_display"},
                 "perspectives": {"gui": icon}}
    else:
        model = {"loader": "neoforge:separate_transforms", "gui_light": "front",
                 "base": base, "perspectives": {"gui": icon}}
    write(assets / "models/item" / (name + ".json"), model)


armor = next(gear.rglob("as_snow_armor.geo.json")).parent
for piece in ("as_exfil_helmet", "as_iotv_armor", "as_crye_leggings", "as_lowa_boots"):
    geometry(armor / "pieces" / (piece + ".geo.json"), piece)
    inventory_icon(armor / "icons", piece)
textures(armor, "as_snow_armor")

headsets = next(gear.rglob("tactical_headset.geo.json")).parent
geometry(headsets / "tactical_headset.geo.json", "tactical_headset")
for finish in ("olive_drab", "wolf_gray", "snow_camo", "desert_camo"):
    headset = "comtac8_" + finish
    textures(headsets / "skins", headset)
    inventory_icon(headsets / "icons", headset)

plates = next(gear.rglob("sapi_plate.json")).parent
for version in ("lv3_steel", "lv4_ceramic", "lv5_titanium", "lv6_uhmwpe"):
    plate = "sapi_plate_" + version
    model = read(plates / (plate + ".json"))
    model["textures"] = {key: "fieldkit:item/" + plate + "_model" for key in model["textures"]}
    for suffix in (".png", "_n.png", "_s.png"):
        copy(plates / "skins" / (plate + suffix), assets / "textures/item" / (plate + "_model" + suffix))
    # Blockbench allows more angles than the Java JSON loader. Match the nearest supported angle.
    angles = (-45, -22.5, 0, 22.5, 45)
    for element in model["elements"]:
        rotation = element.get("rotation")
        if rotation:
            rotation["angle"] = min(angles, key=lambda angle: abs(angle - rotation["angle"]))
    write(assets / "models/block" / (plate + ".json"), {"parent": "minecraft:block/block", "textures": model["textures"], "elements": model["elements"]})
    inventory_icon(plates / "icons", plate, {"parent": "fieldkit:block/" + plate, "display": model.get("display", {})})
    write(assets / "blockstates" / (plate + ".json"), {"variants": {
        "facing=" + direction: {"model": "fieldkit:block/" + plate, "y": angle}
        for direction, angle in (("north", 0), ("east", 90), ("south", 180), ("west", 270))
    }})
    write(loot / (plate + ".json"), {"type": "minecraft:block", "pools": [{"rolls": 1,
        "conditions": [{"condition": "minecraft:survives_explosion"}],
        "entries": [{"type": "minecraft:item", "name": "fieldkit:" + plate,
                     "functions": [{"function": "minecraft:copy_components", "source": "block_entity"}]}]}]})

name = "deep_combat_workbench"
bench = next((root / "assets_src/tarkov-storage-models").rglob(name + ".geo.json")).parent
geometry(bench / (name + ".geo.json"), name)
copy(assets / "models/equipment" / (name + ".geo.json"), assets / "geo_models/station.json")
textures(bench, name)
inventory_icon(bench / "icons", name)
write(assets / "models/block" / (name + ".json"), {"textures": {"particle": "fieldkit:item/" + name}})
write(assets / "blockstates" / (name + ".json"), {"variants": {"": {"model": "fieldkit:block/" + name}}})
write(loot / (name + ".json"), {"type": "minecraft:block",
      "pools": [{"rolls": 1, "conditions": [{"condition": "minecraft:survives_explosion"}],
                 "entries": [{"type": "minecraft:item", "name": "fieldkit:" + name}]}]})

strings = {
    "item.fieldkit.as_exfil_helmet": ("AS-EXFIL 防弹头盔", "AS-EXFIL Ballistic Helmet"),
    "item.fieldkit.as_iotv_armor": ("AS-IOTV 重型防弹衣", "AS-IOTV Heavy Body Armor"),
    "item.fieldkit.as_crye_leggings": ("AS-Crye 作战护腿", "AS-Crye Combat Leggings"),
    "item.fieldkit.as_lowa_boots": ("AS-Lowa 作战靴", "AS-Lowa Combat Boots"),
    "item.fieldkit.sapi_plate_lv3_steel": ("SAPI 三级钢制插板", "SAPI Level III Steel Plate"),
    "item.fieldkit.sapi_plate_lv4_ceramic": ("SAPI 四级陶瓷插板", "SAPI Level IV Ceramic Plate"),
    "item.fieldkit.sapi_plate_lv5_titanium": ("SAPI 五级钛合金插板", "SAPI Level V Titanium Plate"),
    "item.fieldkit.sapi_plate_lv6_uhmwpe": ("SAPI 六级聚乙烯插板", "SAPI Level VI UHMWPE Plate"),
    "item.fieldkit.comtac8": ("ComTac VIII 战术拾音耳机", "ComTac VIII Tactical Headset"),
    "color.fieldkit.comtac8_olive_drab": ("橄榄绿", "Olive Drab"),
    "color.fieldkit.comtac8_wolf_gray": ("狼灰", "Wolf Gray"),
    "color.fieldkit.comtac8_snow_camo": ("雪地迷彩", "Snow Camo"),
    "color.fieldkit.comtac8_desert_camo": ("沙地迷彩", "Desert Camo"),
    "block.fieldkit.deep_combat_workbench": ("深度作战补给站", "Deep Combat Supply Station"),
    "refit.fieldkit.title": ("装备改装", "Equipment Refit"),
    "refit.fieldkit.front_plate": ("前插板", "Front Plate"),
    "refit.fieldkit.back_plate": ("后插板", "Back Plate"),
    "refit.fieldkit.headset": ("耳机", "Headset"),
    "refit.fieldkit.remove_rig": ("请先卸下弹挂", "Remove the rig first"),
    "refit.fieldkit.plate_profile": ("TaCZ 弹道防护 +%s 护甲 / +%s 韧性", "TaCZ ballistic protection +%s armor / +%s toughness"),
    "refit.fieldkit.durability": ("耐久 %s/%s", "Durability %s/%s"),
    "screen.fieldkit.armor_storage": ("护甲储物", "Armor Storage"),
}
for key, value in list(strings.items()):
    if key.startswith("item.fieldkit.sapi_plate_"):
        strings[key.replace("item.", "block.", 1)] = value
for index, locale in enumerate(("zh_cn", "en_us")):
    path = assets / "lang" / (locale + ".json")
    values = read(path)
    values.update({key: text[index] for key, text in strings.items()})
    write(path, values)
