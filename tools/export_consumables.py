"""Export authored consumables and attach each skin to the four IFAK sockets."""
import copy
import json
import shutil

from PIL import Image

DRUGS = {
    "tactical_bandage": ("tactical_bandage", 3, "战术绷带", "Tactical Bandage"),
    "adrenaline_injector": ("auto_injector", 1, "肾上腺素", "Adrenaline"),
    "morphine_injector": ("auto_injector", 1, "吗啡", "Morphine"),
    "artificial_blood_injector": ("auto_injector", 1, "人造血", "Artificial Blood"),
}


def vectors(value):
    if isinstance(value, dict):
        if "vector" in value:
            return value["vector"]
        return {k: vectors(v) for k, v in value.items()}
    return value


def export(source, assets, data, read, write):
    mesh_dir = assets / "geo_models/medical"
    anim_dir = assets / "animations"
    textures = assets / "textures/medical"
    pack_path = mesh_dir / "ifak_medkit.json"
    pack = read(pack_path)
    skeleton = pack["minecraft:geometry"][0]
    bones = skeleton["bones"]
    pack_anim_path = anim_dir / "ifak_medkit.animation.json"
    clips = read(pack_anim_path)
    animations = clips["animations"]
    pivots = {b["name"]: b["pivot"] for b in bones}
    # The top half is the original atlas. New medicines each get one 256 UV tile.
    atlases = {}
    for suffix in ("", "_n", "_s"):
        atlas = Image.new("RGBA", (2048, 1024))
        atlas.paste(Image.open(textures / ("ifak_medkit"+suffix+".png")), (0, 0))
        atlases[suffix] = atlas
    for file in (pack_path, mesh_dir / "ifak_medkit_exterior.json"):
        model = read(file)
        model["minecraft:geometry"][0]["description"].update(texture_width=1024, texture_height=512)
        if file == pack_path:
            skeleton["description"].update(texture_width=1024, texture_height=512)
        else:
            write(file, model)
    prefixes = ["dose_"] + [f"s{i}_" for i in range(1, 5)]
    for prefix in prefixes:
        parent = prefix+"mount"
        pivot = pivots[parent]
        for b in bones:
            if b.get("parent") == parent:
                b["parent"] = prefix+"painkillers"
        bones.append(dict(name=prefix+"painkillers", parent=parent, pivot=pivot))
    for tile, (ident, (base, capacity, zh, en)) in enumerate(DRUGS.items()):
        geo = next(source.rglob(base+".geo.json"))
        folder = geo.parent
        standalone = read(geo)
        shape = standalone["minecraft:geometry"][0]
        shape["description"]["identifier"] = "geometry."+ident
        original = copy.deepcopy(shape["bones"])
        authored = read(folder / (base+".animation.json"))
        acts = vectors(authored["animations"])
        names = {b["name"]: b.get("parent") for b in original}
        def arm_part(name):
            while name:
                if name in ("left_hand","right_hand"):
                    return True
                name = names.get(name)
            return False
        def wrist(name):
            return {"lefthand_pos":"left_wrist", "righthand_pos":"right_wrist"}.get(name,name)
        def rename(b):
            if b["name"] in ("lefthand_pos","righthand_pos"):
                b.pop("cubes",None)
            b["name"] = wrist(b["name"])
            if "parent" in b:
                b["parent"] = wrist(b["parent"])
        shape["bones"] = [b for b in shape["bones"] if b["name"]!="hover_outline"]
        for b in shape["bones"]:
            rename(b)
        existing_views = {b["name"] for b in shape["bones"]}
        for view in ("idle_view","iron_view","refit_view"):
            if view not in existing_views:
                shape["bones"].append(dict(name=view,pivot=[0,7.6,-13.6],rotation=[17.1,180,0]))
        write(mesh_dir/(ident+".json"),standalone)
        shape["bones"] = [b for b in shape["bones"] if not arm_part(b["name"]) and "wrist" not in b["name"] and b["name"] not in ("wrap_ribbon","arm_wrap_1","arm_wrap_2","arm_wrap_3","idle_view","iron_view","refit_view")]
        write(mesh_dir/(ident+"_exterior.json"),standalone)
        for action in acts.values():
            action["bones"].pop("hover_outline",None)
        write(anim_dir/(ident+".animation.json"),dict(format_version=authored["format_version"],animations=acts))
        src_tw = shape["description"].get("texture_width", 256)
        src_th = shape["description"].get("texture_height", 256)
        uv_sx = 256.0 / src_tw
        uv_sy = 256.0 / src_th
        for suffix,atlas in atlases.items():
            tex = (folder/"skins" if base=="auto_injector" else folder)/(ident+suffix+".png")
            shutil.copyfile(tex,textures/tex.name)
            im = Image.open(tex).convert("RGBA")
            resample = Image.Resampling.LANCZOS if (im.width > 512 and suffix == "") else Image.Resampling.NEAREST
            atlas.paste(im.resize((512,512),resample),(tile*512,512))
        icon = folder/"icons"/(ident+"_64.png")
        shutil.copyfile(icon,assets/"textures/item"/(ident+".png"))
        hud=Image.new("RGBA",(192,64))
        glyph=Image.new("RGBA",(64,64),"white")
        glyph.putalpha(Image.open(icon).convert("RGBA").getchannel("A"))
        hud.paste(glyph,(64,0))
        hud.save(textures/(ident+"_hud.png"))
        for template in (assets/"display/guns",assets/"models/item",data/"index/guns",data/"data/guns"):
            obj=json.loads((template/"painkillers.json").read_text().replace("painkillers",ident))
            if template==assets/"display/guns":
                obj["state_machine_param"].update(kind=ident)
            if template==data/"data/guns":
                obj.update(ammo="fieldkit:painkillers",ammo_amount=capacity)
            write(template/(ident+".json"),obj)
        for prefix in prefixes:
            held = prefix=="dose_"
            scale = 1 if held else .42
            pivot = pivots[prefix+"mount"]
            group = prefix+ident
            pre = group+"_"
            bones.append(dict(name=group,parent=prefix+"mount",pivot=pivot))
            def point(vec):
                return [round(p+(v-o)*scale,6) for p,v,o in zip(pivot,vec,[0,3.6,0])]
            for original_bone in original:
                key=original_bone["name"]
                if key in ("root","camera","idle_view","iron_view","refit_view") or (held and key=="hover_outline") or (not held and (arm_part(key) or key=="wrap_ribbon")):
                    continue
                b=copy.deepcopy(original_bone)
                rename(b)
                b.update(name=pre+b["name"],parent=group if b["parent"]=="root" else pre+b["parent"],pivot=point(b["pivot"]))
                for cube in b.get("cubes",[]):
                    cube.update(origin=point(cube["origin"]),size=[round(x*scale,6) for x in cube["size"]])
                    if "pivot" in cube:
                        cube["pivot"]=point(cube["pivot"])
                    for face in cube["uv"].values():
                        u,v=face["uv"]
                        us,vs=face["uv_size"]
                        face["uv"]=[round(tile*256+u*uv_sx,4),round(256+v*uv_sy,4)]
                        face["uv_size"]=[round(us*uv_sx,4),round(vs*uv_sy,4)]
                bones.append(b)
            if held:
                for clip in ("use_from_container_novice","use_from_container_veteran","discard_empty"):
                    act=copy.deepcopy(acts[clip])
                    act["bones"]={k if k=="camera" else pre+wrist(k):v for k,v in act["bones"].items()}
                    animations[ident+"_"+clip]=act
            else:
                node=pre+"hover_outline"
                pulse=read(folder/(base+".animation.json"))["animations"]["hover_pulse"]
                animations[group+"_hover"]={**pulse,"bones":{node:vectors(pulse["bones"]["hover_outline"])}}
                animations[group+"_off"]={"loop":True,"animation_length":1,"bones":{node:{"scale":[0,0,0]}}}
    for prefix in prefixes:
        for selected in ("painkillers",*DRUGS):
            animations[prefix+"show_"+selected]={"loop":True,"animation_length":1,"bones":{
                prefix+k:{"scale":[0,0,0]} for k in ("painkillers",*DRUGS) if k!=selected}}
    for suffix,atlas in atlases.items():
        atlas.save(textures/("ifak_medkit"+suffix+".png"))
    write(pack_path,pack)
    write(pack_anim_path,clips)
