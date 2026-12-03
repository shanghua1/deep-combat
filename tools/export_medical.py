"""Export the IFAK's Blockbench cubes and bind its four medication mounts for TaCZ."""
import copy
import json
import shutil
from pathlib import Path
from PIL import Image

project = Path(__file__).resolve().parents[1]
source = project / "assets_src/tarkov-medical-models"
resources = project / "src/main/resources"
assets = resources / "assets/fieldkit"
data = resources / "data/fieldkit"
pack_id, pill_id = "ifak_medkit", "painkillers"


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")


def read(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


folders = {i:next(source.rglob(i+".geo.json")).parent for i in (pack_id,pill_id)}
pack = read(folders[pack_id]/(pack_id+".geo.json"))
pills = read(folders[pill_id]/(pill_id+".geo.json"))
pack_bones=pack["minecraft:geometry"][0]["bones"]
pill_bones=pills["minecraft:geometry"][0]["bones"]
# Exclude the standalone hover outline by default; create a separately driven outline on each mount.
original_pills=copy.deepcopy(pill_bones)
pill_bones[:]=[b for b in pill_bones if b["name"]!="hover_outline"]
for b in pack_bones:
    if b.get("parent")=="root" and b["name"] not in {"camera"}: b["parent"]="bag_body"
pack_bones.append({"name":"bag_body","parent":"root","pivot":[0,0,0]})
anchors={b["name"]:b["pivot"] for b in pack_bones}
paths={}
for ident in (pack_id,pill_id):
    folder=folders[ident]
    paths[ident]=read(folder/(ident+".animation.json"))
pack_anim=paths[pack_id]["animations"]
pill_anim=paths[pill_id]["animations"]
for slot in range(5):
    prefix="dose_" if slot==0 else f"s{slot}_"
    pivot=[0,3.6,0] if slot==0 else anchors[f"slot_{slot}_pos"]
    scale=1 if slot==0 else .42
    parent="root" if slot==0 else f"slot_{slot}_pos"
    def point(v):
        return [round(p+(x-o)*scale,6) for p,x,o in zip(pivot,v,[0,3.6,0])]
    pack_bones.append({"name":prefix+"mount","parent":parent,"pivot":pivot})
    for base in original_pills:
        name=base["name"]
        drug_hand = slot==0 and name in {"left_hand","right_hand","lefthand_pos","righthand_pos"}
        if not drug_hand and name not in {"blister_pack","hover_outline",*(f"pill_{i}" for i in range(1,7))}: continue
        b=copy.deepcopy(base); b["name"]=prefix+name
        b["parent"]=prefix+"mount" if base["parent"]=="root" else prefix+base["parent"]
        b["pivot"]=point(b["pivot"])
        for cube in b.get("cubes",[]):
            cube["origin"]=point(cube["origin"])
            cube["size"]=[round(x*scale,6) for x in cube["size"]]
            if "pivot" in cube: cube["pivot"]=point(cube["pivot"])
            for face in cube["uv"].values():
                u,v = face["uv"]
                face["uv"] = [256+2*u,2*v]
                face["uv_size"] = [2*x for x in face["uv_size"]]
        pack_bones.append(b)
for name in ("use_from_container_novice","use_from_container_veteran","discard_empty"):
    anim=copy.deepcopy(pill_anim[name])
    anim["bones"]={("dose_"+k if k=="blister_pack" or k.startswith("pill_") or k in {"left_hand","right_hand"} else k):v for k,v in anim["bones"].items()}
    pack_anim[name]=anim

def mask(animations,name,bones):
    animations[name]={"loop":True,"animation_length":1,"bones":{b:{"scale":[0,0,0]} for b in bones}}
for ident in (pack_id,pill_id):
    is_pack=ident==pack_id
    model=pack if is_pack else pills
    # Keep the animated attachment points. The local player's renderer supplies the arms.
    for bone in model["minecraft:geometry"][0]["bones"]:
        for side in ("left", "right"):
            locator = side + "hand_pos"
            if bone["name"] in (locator, "dose_" + locator):
                bone["name"] = bone["name"].replace(locator, side + "_wrist")
                bone.pop("cubes", None)
    for node in ("idle_view","iron_view","refit_view"):
        model["minecraft:geometry"][0]["bones"].append({"name":node,"pivot":[0,8.8,-14.8] if is_pack else [0,7.6,-13.6],"rotation":[19.15 if is_pack else 17.10,180,0]})
    if is_pack:
        for node,pivot,pitch in [("closed_view",[0,9.2,-16.8],18.33),("selection_view",[0,8.8,-14.8],19.15),("dose_view",[0,7.6,-13.6],17.10)]:
            model["minecraft:geometry"][0]["bones"].append({"name":node,"pivot":pivot,"rotation":[pitch,180,0]})
    animations=paths[ident]["animations"]
    for clip in (("use_from_container_novice","use_from_container_veteran") if is_pack else ("use_standalone","use_veteran")):
        prefix = "dose_" if is_pack else ""
        for remaining in range(1,7):
            action = copy.deepcopy(animations[clip])
            action["bones"][prefix+"pill_"+str(7-remaining)] = action["bones"].pop(prefix+"pill_1")
            animations[clip+"_"+str(remaining)] = action
    if is_pack:
        mask(animations,"hide_bag",["bag_body"])
        mask(animations,"hide_dose",["dose_mount"])
        for i in range(1,5):
            pulse = copy.deepcopy(pill_anim["hover_pulse"])
            pulse["bones"] = {f"s{i}_hover_outline":pulse["bones"]["hover_outline"]}
            animations[f"hover_{i}"] = pulse
            mask(animations,f"outline_off_{i}",[f"s{i}_hover_outline"])
            for n in range(7):
                mask(animations,f"count_{i}_{n}",[f"s{i}_mount"] if n==0 else [f"s{i}_pill_{j}" for j in range(1,7-n)])
        mask(animations,"hide_dose_outline",["dose_hover_outline"])
    for n in range(7):
        mask(animations,f"dose_count_{n}",[("dose_" if is_pack else "")+f"pill_{j}" for j in range(1,7-n)])
    folder=folders[ident]
    for suffix in ("","_n","_s"):
        dest=assets/"textures/medical"/(ident+suffix+".png");dest.parent.mkdir(parents=True,exist_ok=True)
        if is_pack:
            a=Image.open(folder/(ident+suffix+".png")).convert("RGBA")
            b=Image.open(folders[pill_id]/(pill_id+suffix+".png")).convert("RGBA")
            desc=model["minecraft:geometry"][0]["description"]
            assert a.size==(512,512) and b.size==(256,256)
            atlas=Image.new("RGBA",(1024,512));atlas.paste(a,(0,0));atlas.paste(b.resize((512,512),Image.Resampling.NEAREST),(512,0));atlas.save(dest)
            desc.update(texture_width=512,texture_height=256)
        else: shutil.copyfile(folder/(ident+suffix+".png"),dest)
    icon=assets/"textures/item"/(ident+".png");shutil.copyfile(folder/"icons"/(ident+"_64.png"),icon)
    # TaCZ draws the HUD sprite in a 3:1 rectangle.
    silhouette=Image.new("RGBA",(192,64))
    glyph=Image.new("RGBA",(64,64),"white");glyph.putalpha(Image.open(icon).convert("RGBA").getchannel("A"))
    silhouette.paste(glyph,(64,0))
    silhouette.save(assets/"textures/medical"/(ident+"_hud.png"))
    exterior = copy.deepcopy(model)
    skeleton = exterior["minecraft:geometry"][0]
    parts = {bone["name"]:bone for bone in skeleton["bones"]}
    excluded = {"left_hand","right_hand","dose_mount",*(f"s{i}_mount" for i in range(1,5))}
    def visible_outside(bone):
        while bone is not None:
            if bone["name"] in excluded:
                return False
            bone = parts.get(bone.get("parent"))
        return True
    skeleton["bones"] = [bone for bone in parts.values() if visible_outside(bone)]
    write(assets/"geo_models/medical"/(ident+"_exterior.json"),exterior)
    write(assets/"geo_models/medical"/(ident+".json"),model)
    # GeckoLib wraps vectors in an object. TaCZ's Bedrock decoder reads the array itself.
    for animation in animations.values():
        for channels in animation.get("bones",{}).values():
            for name,keys in list(channels.items()):
                if not isinstance(keys,dict): continue
                if "vector" in keys:
                    channels[name]=keys["vector"]
                    continue
                for t,value in list(keys.items()):
                    if not isinstance(value,dict): continue
                    if "vector" in value: keys[t]=value["vector"]
                    else:
                        for side in ("pre","post"):
                            if isinstance(value.get(side),dict): value[side]=value[side]["vector"]
    write(assets/"animations"/(ident+".animation.json"),paths[ident])
    write(assets/"models/item"/(ident+".json"),{"parent":"builtin/entity"})
    write(assets/"display/guns"/(ident+".json"),{"model":"fieldkit:medical/"+ident,"texture":"fieldkit:medical/"+ident,
        "model_fov":50,"ammo_count_style":"percent" if is_pack else "normal","hud":"fieldkit:medical/"+ident+"_hud","slot":"fieldkit:item/"+ident,"animation":"fieldkit:"+ident,
        "state_machine":"fieldkit:medical","state_machine_param":{"kit":is_pack},"transform":{"scale":{"thirdperson":[.75]*3,"ground":[.8]*3,"fixed":[1]*3}}})
    write(data/"index/guns"/(ident+".json"),{"name":"item.fieldkit."+ident,"display":"fieldkit:"+ident,"data":"fieldkit:"+ident,
        "item_type":"fieldkit_"+ident,"type":"medical","sort":1 if is_pack else 2})
    write(data/"data/guns"/(ident+".json"),{"ammo":"fieldkit:painkillers","ammo_amount":4 if is_pack else 6,
        "fire_mode":["semi"],"bolt":"open_bolt","bullet":{"damage":0,"bullet_amount":0},"draw_time":.7,"put_away_time":.6,
        "recoil":{axis:[{"time":0,"value":[0,0]}] for axis in ("pitch","yaw")},
        "inaccuracy":{pose:0 for pose in ("stand","move","sneak","lie","aim")},
        "allow_attachment_types":[],"weight":0})

from export_consumables import export
export(source, assets, data, read, write)
