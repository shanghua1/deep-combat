"""Import approved Java model exports, their matching PBR textures and the baked 64px inventory views."""
from pathlib import Path
import json
import shutil

root = Path(__file__).resolve().parents[1]
source = root / "assets_src/tarkov-gear-models"
res = root / "src/main/resources"
assets = res / "assets/fieldkit"
loot = res / "data/fieldkit/loot_table/blocks"
as_colors = [("", "橄榄绿", "Olive"),("urban_gray","城市灰","Urban Gray"),("night_black","夜影黑","Night Black"),("police_blue","警务蓝","Police Blue"),("snow_camo","雪地迷彩","Snow Camo"),("desert_camo","沙地迷彩","Desert Camo")]
cloth = [("","原色","Original"),("forest","森林","Forest"),("snow","雪地","Snow"),("night","夜色","Night")]
families = [
    ("as_medical_rig","AS","重型医疗胸挂","Heavy Medical Rig","两侧长袋与中央分仓分开收纳医疗物资。","Tall side pouches flank two central medical compartments.",as_colors),
    ("as_elite_backpack","AS","精英单兵作战背包","Elite Field Backpack","大容量主仓配有两侧长袋和三个独立底袋。","A large central compartment with two tall side pouches and three bottom pockets.",as_colors),
    ("sport_sling","","运动挎包","Sport Sling","方形主仓下方另有一只横袋。","A square main pocket with a separate horizontal pouch beneath it.",
     [("","电光青","Electric Teal"),("flame_red","活力红","Active Red"),("volt_grape","曼巴","Mamba")]),
    ("sport_backpack","","运动背包","Sport Backpack","三列四行的主仓便于收纳随身装备。","A single three-column compartment for everyday gear.",
     [("","经典","Classic"),("crimson_street","活力红","Active Red"),("cyber_mint","电光青","Electric Teal")]),
    ("simple_satchel","","简易挎包","Simple Satchel","上下两只横袋可以分别存放小件。","Two independent horizontal pockets for small essentials.",cloth),
    ("canvas_sack","","帆布包","Canvas Bag","帆布袋内是一整块两列三行的收纳空间。","One continuous two-column compartment inside the canvas shell.",cloth),
]

def read(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))

def write(path,value):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(value,ensure_ascii=False,indent=2)+"\n",encoding="utf-8")

langs=[read(assets/"lang"/(l+".json")) for l in ["zh_cn","en_us"]]
for la,lang in enumerate(langs):
    lang.update({"tooltip.fieldkit.footprint":"%sx%s","quality.fieldkit.white":["白色品质","Common"][la],
                 "quality.fieldkit.gold":["金色品质","Gold"][la],"tooltip.fieldkit.pending_weight":["自重待定","Shell weight pending"][la],
                 "tooltip.fieldkit.contents":["内容 %s kg","Contents %s kg"][la]})
for base,prefix,zh,en,desc_zh,desc_en,variants in families:
    original=next(source.rglob(base+".json"))
    geometry=read(original)["elements"]
    for idx,(suffix,color,en_color) in enumerate(variants):
        name=base+("_"+suffix if suffix else "")
        path=original.parent/"skins"/(name+".json") if suffix else original
        model=read(path)
        assert model["elements"]==geometry
        block={"textures":{"0":"fieldkit:block/"+name,"particle":"#0"}}
        if idx: block["parent"]="fieldkit:block/"+base
        else: block["elements"]=geometry
        write(assets/"models/block"/(name+".json"),block)
        wrapper=read(assets/"models/item/basic_rig.json")
        wrapper["base"]={"parent":"fieldkit:block/"+name,"display":model["display"]}
        wrapper["perspectives"]["gui"]["textures"]["layer0"]="fieldkit:item/"+name
        write(assets/"models/item"/(name+".json"),wrapper)
        blockstates=read(assets/"blockstates/basic_rig.json")
        for v in blockstates["variants"].values(): v["model"]="fieldkit:block/"+name
        write(assets/"blockstates"/(name+".json"),blockstates)
        table=read(loot/"basic_rig.json");table["pools"][0]["entries"][0]["name"]="fieldkit:"+name
        write(loot/(name+".json"),table)
        for ext in [".png","_n.png","_s.png"]:
            shutil.copyfile(path.with_name(name+ext),assets/"textures/block"/(name+ext))
        shutil.copyfile(original.parent/"icons"/(name+"_64.png"),assets/"textures/item"/(name+".png"))
        for j,lang in enumerate(langs):
            family_name=[zh,en][j]
            title=prefix+(" " if j and prefix else "")+family_name
            lang["gear.fieldkit."+base]=(" " if j and prefix else "")+family_name
            lang["item.fieldkit."+name]=lang["block.fieldkit."+name]=title
            lang["color.fieldkit."+name]=[color,en_color][j]
            lang["description.fieldkit."+base]=[desc_zh,desc_en][j]
for name,lang in zip(["zh_cn","en_us"],langs): write(assets/"lang"/(name+".json"),lang)

