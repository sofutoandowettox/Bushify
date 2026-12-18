"""Run after build.py with the 1.21.1 Prism client installed."""
from pathlib import Path
import os,json,zipfile,tomllib
from plants import tile
import harvest

lib = Path(os.environ["APPDATA"])/"PrismLauncher/libraries/net/minecraft/client"
tall = {"field_sunflower","field_corn","reed","young_spruce","rhododendron","ivory_rhododendron"}
plants = {"heliconia","bromeliad","red_oat_grass","savanna_aloe"} | tall | set(harvest.FLOWERS) | {"field_wheat","rapeseed","wild_lupine","feather_grass","yellow_iris","hazel","royal_fern","hanging_bough","bank_sedge","woodrush","ground_rose","woodland_rose","blooming_rose"}
assets="assets/bushify/"
with zipfile.ZipFile("build/bushify-2.1.0-beta.6.jar") as mod, zipfile.ZipFile(next(lib.glob("1.21.1-*/*-extra.jar"))) as mc:
    assert not mod.testzip()
    assert mod.read("icon.png")==Path("icon.png").read_bytes()
    assert not any("bushifyqa" in path.lower() for path in mod.namelist())
    meta=tomllib.loads(mod.read("META-INF/neoforge.mods.toml").decode())["mods"][0]
    assert (meta["modId"],meta["version"])==("bushify","2.1.0-beta.6")
    assert meta["displayName"]=="Living Landscapes"
    files={p:json.loads(mod.read(p)) for p in mod.namelist() if p.endswith(".json")}
    deps=tomllib.loads(mod.read("META-INF/neoforge.mods.toml").decode())["dependencies"]["bushify"]
    assert {d["modId"] for d in deps if d["type"]=="required"}=={"minecraft","neoforge"}
    for k,obj in files.items():
        if k.startswith("data/"):
            assert not any(ns+":" in json.dumps(obj) for ns in ("corn_delight","farmersdelight","tectonic","lithostitched")),k
    stands=[v for k,v in files.items() if "/worldgen/placed_feature/stands/" in k]
    assert len(stands)==8
    for v in stands:
        original=v["placement"][0]["original"].split(":")[1]
        assert json.loads(mc.read("data/minecraft/worldgen/placed_feature/"+original+".json"))["feature"]==v["feature"]
    road="data/bushify/neoforge/biome_modifier/village_roads.json"
    assert files[road]["biomes"]=="#minecraft:is_overworld"
    assert files[road]["step"]=="top_layer_modification"
    assert "bushify/VillageRoads.class" in mod.namelist()
    assert "bushify/RoadPlanner.class" in mod.namelist()
    pack="packs/living_landscapes/data/bushify/"
    wrap=files[pack+"lithostitched/worldgen_modifier/living_landscapes.json"]
    assert wrap["target_function"]=="tectonic:terrain_spline/offset/final"
    assert wrap["wrapper_function"]["argument1"]=={"type":"lithostitched:wrapped_marker"}
    assert not any(k.startswith("data/tectonic/") or "/noise_settings/" in k for k in files)
    assert json.loads(mod.read("packs/living_landscapes/pack.mcmeta"))["pack"]["pack_format"]==48
    for key in ["valley_axis","terraces","carved","contour","headroom","valley","living_relief"]:
        assert pack+"worldgen/density_function/"+key+".json" in files
    assert "bushify/Cascade.class" in mod.namelist()
    def check_terrain(obj):
        if isinstance(obj,dict):
            if obj.get("type")=="minecraft:noise":
                ns,key=obj["noise"].split(":")
                assert ns=="bushify" and pack+"worldgen/noise/"+key+".json" in files
                assert obj["y_scale"]==0
            if obj.get("type")=="minecraft:spline":
                pts=obj["spline"]["points"]
                assert all(a["location"]<b["location"] for a,b in zip(pts,pts[1:]))
            for name,val in obj.items():
                if name!="noise":check_terrain(val)
        elif isinstance(obj,list):
            for val in obj:check_terrain(val)
        elif isinstance(obj,str) and obj.startswith("bushify:"):
            assert pack+"worldgen/density_function/"+obj.split(":")[1]+".json" in files
    for k,obj in files.items():
        if k.startswith(pack):check_terrain(obj)
        if k.startswith(pack+"worldgen/density_function/"):
            assert obj["type"]=="minecraft:flat_cache"
    assert "bushify/Downs.class" in mod.namelist()
    assert "bushify/Farmstead.class" in mod.namelist()
    downs=files["data/bushify/tags/worldgen/biome/english_downs.json"]["values"]
    assert len(downs)==8 and all(isinstance(v,str) or not v["required"] for v in downs)
    greens=files["data/c/tags/item/foods/leafy_green.json"]
    assert greens["replace"] is False and "bushify:rapeseed_greens" in greens["values"]
    cuts=[v for k,v in files.items() if k.startswith("packs/farmersdelight/data/bushify/recipe/cutting/")]
    assert len(cuts)==6
    for recipe in cuts:
        assert recipe["type"]=="farmersdelight:cutting"
        assert {"tag":"c:tools/knife"} in recipe["tool"]
        ingredient=recipe["ingredients"][0]["item"].split(":")[1]
        assert ingredient in plants
        item=recipe["result"][0]["item"]
        if ingredient in {"reed","feather_grass"}:
            assert item=={"id":"farmersdelight:straw","count":1}
        else:
            assert "assets/minecraft/models/item/"+item["id"].split(":")[1]+".json" in mc.namelist()
    from regional import REGIONS
    root="data/bushify/tags/worldgen/biome/"
    tags=files[root+"regional.json"]["values"]
    assert set(tags)=={"#bushify:region/"+k for k in REGIONS}
    assert "#bushify:regional" in files[root+"habitats.json"]["values"]
    assert "#bushify:regional" in files[root+"landscapes.json"]["values"]
    seen=set()
    for key in REGIONS:
        for entry in files[root+"region/"+key+".json"]["values"]:
            if isinstance(entry,str):
                assert entry.startswith("minecraft:") and "data/minecraft/worldgen/biome/"+entry.split(":")[1]+".json" in mc.namelist()
                name=entry
            else:
                assert entry["required"] is False
                name=entry["id"]
            assert name not in seen,name
            seen.add(name)
    print("Regional profiles:",len(tags),"unique biome IDs:",len(seen))
    for id in sorted(plants):
        for lang in ["ru_ru","en_us"]:
            assert files[assets+"lang/"+lang+".json"]["block.bushify."+id]
        variants=files[assets+"blockstates/"+id+".json"]["variants"]
        assert set(variants)==({"half=upper","half=lower"} if id in tall else {""})
        refs=set()
        for models in variants.values():
            assert id=="field_sunflower" or {v["y"] for v in models}=={0,90,180,270}
            refs.update(v["model"] for v in models)
        assert files[assets+"models/item/"+id+".json"]["parent"] in refs
        for ref in refs:
            if id=="field_sunflower": continue
            model=files[assets+"models/"+ref.split(":")[1]+".json"]
            for tex in model.get("textures",{}).values():
                if tex.startswith("#"):
                    assert tex[1:] in model["textures"]
                    continue
                ns,path=tex.split(":")
                file=f"assets/{ns}/textures/{path}.png"
                if ns=="minecraft":
                    assert file in mc.namelist()
                else:
                    assert mod.read(file)==tile(path.split("/")[-1])
            for part in model.get("elements",[]):
                assert all(-16<=a<=b<=32 for a,b in zip(part["from"],part["to"]))
                # Every Bushify plant is built from open sprays rather than leaf cuboids.
                assert sum(a<b for a,b in zip(part["from"],part["to"]))==2
                assert len(part["faces"])==2
                assert all(face["texture"][1:] in model["textures"] for face in part["faces"].values())
        pool=files["data/bushify/loot_table/blocks/"+id+".json"]["pools"][0]
        if id=="field_corn":
            assert pool["entries"][0]["name"]=="bushify:field_corn"
            pool=files["packs/corn_delight/data/bushify/loot_table/blocks/field_corn.json"]["pools"][0]
        assert pool["entries"][0]["name"]==harvest.HARVEST.get(id,("bushify:"+id,))[0]
        if id in tall:
            assert pool["conditions"][-1]["properties"]["half"]=="lower"
    assert mod.read(assets+"textures/particle/firefly.png")==tile("firefly")
    assert files[assets+"particles/firefly.json"]["textures"]==["bushify:firefly"]
    for group in ("wetlands","meadows","drylands","countryside"):
        for value in files["data/bushify/tags/worldgen/biome/"+group+".json"]["values"]:
            if isinstance(value,str) and value.startswith("#"): continue
            if isinstance(value,str):
                assert "data/minecraft/worldgen/biome/"+value.split(":")[1]+".json" in mc.namelist()
            else:
                assert value["required"] is False
    from flowers import SMALL,TALL
    for category,ids in [("small",SMALL),("tall",TALL)]:
        actual=json.loads(mc.read("data/minecraft/tags/block/"+category+"_flowers.json"))["values"]
        assert set(actual)=={"minecraft:"+k for k in ids}
        for id in ids:
            variants=json.loads(mc.read("assets/minecraft/blockstates/"+id+".json"))["variants"]
            for v in variants.values():
                path="assets/minecraft/models/"+v["model"].split(":")[-1]+".json"
                model=files[path]
                assert len(model["elements"])>=6
                for tex in model.get("textures",{}).values():
                    if not tex.startswith("#"):
                        assert "assets/minecraft/textures/"+tex.split(":")[1]+".png" in mc.namelist()
    assert len([p for p in files if p.startswith("assets/minecraft/models/")])==len(SMALL)+2*len(TALL)
    for name in SMALL+TALL:
        variants=files["assets/minecraft/blockstates/"+name+".json"]["variants"]
        for refs in variants.values():
            assert len(refs)==5
            for ref in refs:
                ns,path=ref["model"].split(":")
                assert f"assets/{ns}/models/{path}.json" in files
    print("Verified vanilla flower models for",len(SMALL)+len(TALL),"species")
    print("Release checks passed:",len(files),"JSON files,",len(plants),"plants")
