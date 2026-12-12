from pathlib import Path
import os, subprocess, json, zipfile, sys

root = Path(__file__).resolve().parent
os.chdir(root)
lib = Path(os.environ["APPDATA"])/"PrismLauncher/libraries"
patterns = ["net/neoforged/mergetool/2.0.3/*-api.jar","net/minecraft/client/1.21.1-*/*-srg.jar",
            "net/neoforged/neoforge/21.1.267/*-universal.jar",
            "net/neoforged/fancymodloader/loader/4.0.45/*.jar",
            "net/neoforged/bus/8.0.5/*.jar", "com/mojang/datafixerupper/8.0.16/*.jar",
            "com/mojang/brigadier/*/*.jar","com/google/guava/guava/*/*.jar",
            "it/unimi/dsi/fastutil/8.5.12/*.jar","com/mojang/authlib/*/*.jar"]
cp = os.pathsep.join(str(p) for pattern in patterns for p in lib.glob(pattern))
qa = "--qa" in sys.argv
folder = Path("qa" if qa else "src")
classes = Path("build")/folder
classes.mkdir(exist_ok=True, parents=True)
subprocess.run(["javac","-encoding","UTF-8","--release","21","-proc:none","-cp",cp,
                "-d",str(classes),*map(str,folder.glob("*.java"))],check=True)
name = "bushifyqa" if qa else "bushify"
target = Path("build")/(name+"-1.8.1.jar")
def put(path, obj):
    jar.writestr(path+".json", json.dumps(obj,ensure_ascii=False,indent=2))

def assets():
    data = "data/bushify/"
    res = "assets/bushify/"
    languages = {"ru_ru":{}, "en_us":{}}
    from countryside import landscape
    landscape(put)
    # Xaero skips double plants unless they are flowers. Only tag flowering field forms.
    put("data/minecraft/tags/block/flowers",{"replace":False,"values":[
        "bushify:field_sunflower","bushify:field_corn"]})
    from plants import add_plants
    add_plants(jar, put, languages)
    from flowers import flowers
    flowers(put)
    from woodland import decorate
    decorate(jar,put,languages)
    for lang,values in languages.items(): put(res+"lang/"+lang,values)
    put(data+"tags/worldgen/biome/woodlands",{"values":["#minecraft:is_forest","#minecraft:is_taiga",
        "minecraft:grove","minecraft:river",*({"id":s,"required":False} for s in [
        "natures_spirit:taiga_river","natures_spirit:alpine_river","natures_spirit:fir_forest",
        "natures_spirit:redwood_forest","regions_unexplored:old_growth_forest",
        "regions_unexplored:boreal_taiga","regions_unexplored:deciduous_forest"])]})
    put(data+"worldgen/configured_feature/thicket",{"type":"bushify:thicket","config":{}})
    put(data+"worldgen/placed_feature/thicket",{"feature":"bushify:thicket","placement":[
        {"type":"minecraft:count","count":2},{"type":"minecraft:in_square"},
        {"type":"minecraft:heightmap","heightmap":"MOTION_BLOCKING_NO_LEAVES"},{"type":"minecraft:biome"}]})
    put(data+"neoforge/biome_modifier/thicket",{"type":"neoforge:add_features",
        "biomes":"#bushify:woodlands","features":"bushify:thicket","step":"vegetal_decoration"})

with zipfile.ZipFile(target,"w",zipfile.ZIP_DEFLATED) as jar:
    for f in classes.rglob("*.class"): jar.write(f,f.relative_to(classes).as_posix())
    jar.writestr("META-INF/neoforge.mods.toml",f"""modLoader="javafml"
loaderVersion="[4,)"
license="All Rights Reserved"
[[mods]]
modId="{name}"
version="1.8.1"
displayName="{'Bushify QA' if qa else 'Bushify'}"
description="Fields, flower-lined lanes, woodland shrubs, reeds and fireflies."
[[dependencies.{name}]]
modId="minecraft"
type="required"
versionRange="[1.21.1]"
[[dependencies.{name}]]
modId="neoforge"
type="required"
versionRange="[21.1.219,21.2)"
[[dependencies.{name}]]
modId="farmersdelight"
type="required"
versionRange="[1.3.4,)"
ordering="AFTER"
side="BOTH"
[[dependencies.{name}]]
modId="corn_delight"
type="required"
versionRange="[1.2.10,)"
ordering="AFTER"
side="BOTH"
""")
    if not qa: assets()
print(target)
