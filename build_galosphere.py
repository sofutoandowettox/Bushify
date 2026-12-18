"""Client resource references only. Art and recordings stay in the original mods."""
import json,zipfile
from pathlib import Path
out=Path(__file__).parent/"build"
out.mkdir(exist_ok=True)
events={}
def event(key,values):
    events[key]={"replace":True,"sounds":values}
def alias(key,target):
    event(key,[{"type":"event","name":"minecraft:"+target}])
for op in ("fill","empty"):
    alias("entity.spectre.bottle."+op,"item.bottle."+op)
for op in ("break","step","place","hit","fall"):
    alias("block.lichen_cordyceps_bulb."+op,"block.moss."+op)
event("block.pink_salt_chamber.summon",["galosphere:block/pink_salt_chamber/summon"+str(i) for i in range(1,5)])
event("entity.pink_salt_pillar.emerge",[{"name":"galosphere:entity/pink_salt_pillar/emerge"+str(i),"volume":.8} for i in range(1,4)])
events["entity.pink_salt_pillar.emerge"]["subtitle"]="subtitles.entity.pink_salt_pillar.emerge"
for biome,track in [("crystal_canyons","trinity"),("lichen_caves","spectral"),("pink_salt_caves","pristine")]:
    tracks=[{"name":"galosphere:music/"+track,"stream":True,"weight":5}]
    tracks.extend({"name":"minecraft:music/game/"+name,"stream":True} for name in
                  ("an_ordinary_day","subwoofer_lullaby","mice_on_venus","key","oxygene"))
    tracks.extend({"name":"minecraft:music/game/"+name,"stream":True,"volume":.4,"weight":weight}
                  for name,weight in [("infinite_amethyst",1),("wending",2)])
    event("music.biome."+biome,tracks)
with zipfile.ZipFile(out/"bushify-galosphere-resources-1.0.2.jar","w",zipfile.ZIP_DEFLATED) as jar:
    jar.writestr("META-INF/neoforge.mods.toml",'''modLoader="lowcodefml"
loaderVersion="[1,)"
license="All Rights Reserved"
showAsResourcePack=false
[[mods]]
modId="bushify_galosphere_resources"
version="1.0.2"
displayName="Bushify - Galosphere Compatibility"
[[dependencies.bushify_galosphere_resources]]
modId="create"
type="optional"
ordering="AFTER"
versionRange="[6.0.10]"
[[dependencies.bushify_galosphere_resources]]
modId="galosphere"
type="required"
ordering="AFTER"
versionRange="[1.5.5]"
[[dependencies.bushify_galosphere_resources]]
modId="minecraft"
type="required"
versionRange="[1.21.1]"
''')
    # Galosphere 1.5.5 removed silver. Guard both stale Create recipes and their unlocks.
    for method,time in [("smelting",200),("blasting",100)]:
        key=method+"/silver_ingot_compat_galosphere"
        requires={"neoforge:conditions":[{"type":"neoforge:mod_loaded","modid":"create"},
                  {"type":"neoforge:item_exists","item":"galosphere:silver_ingot"}]}
        jar.writestr("data/create/recipe/"+key+".json",json.dumps(dict(requires,
            type="minecraft:"+method,category="blocks",ingredient={"item":"create:crushed_raw_silver"},
            result={"id":"galosphere:silver_ingot"},cookingtime=time,experience=.1)))
        jar.writestr("data/create/advancement/recipes/misc/"+key+".json",json.dumps(dict(requires,
            parent="minecraft:recipes/root",criteria={"silver":{"trigger":"minecraft:inventory_changed",
            "conditions":{"items":[{"items":"create:crushed_raw_silver"}]}}},
            rewards={"recipes":["create:"+key]})))
    jar.writestr("data/create/recipe/splashing/galosphere/crushed_raw_silver.json",json.dumps({
        "neoforge:conditions":[{"type":"neoforge:mod_loaded","modid":"create"},
                               {"type":"neoforge:item_exists","item":"galosphere:silver_nugget"}],
        "type":"create:splashing","ingredients":[{"item":"create:crushed_raw_silver"}],
        "results":[{"id":"galosphere:silver_nugget","count":9}]}))
    jar.writestr("pack.mcmeta",json.dumps({"pack":{"pack_format":34,"description":"Galosphere 1.5.5 resource links"}}))
    jar.writestr("assets/galosphere/models/item/shrine_key.json",json.dumps({
        "parent":"minecraft:item/generated","textures":{"layer0":"galosphere:item/shrine_key"}}))
    jar.writestr("assets/galosphere/sounds.json",json.dumps(events))
