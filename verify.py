"""Run after build.py with the 1.21.1 Prism client installed."""
from pathlib import Path
import os,json,zipfile,tomllib
from plants import tile
import harvest

lib = Path(os.environ["APPDATA"])/"PrismLauncher/libraries/net/minecraft/client"
tall = {"field_sunflower","field_corn","reed","young_spruce","rhododendron","ivory_rhododendron"}
plants = {"heliconia","bromeliad","red_oat_grass","savanna_aloe"} | tall | set(harvest.FLOWERS) | {"field_wheat","rapeseed","wild_lupine","feather_grass","yellow_iris","hazel","royal_fern","hanging_bough","bank_sedge","woodrush","ground_rose","woodland_rose","blooming_rose"}
assets="assets/bushify/"
with zipfile.ZipFile("build/bushify-1.8.1.jar") as mod, zipfile.ZipFile(next(lib.glob("1.21.1-*/*-extra.jar"))) as mc:
    assert not mod.testzip()
    assert not any("bushifyqa" in path.lower() for path in mod.namelist())
    meta=tomllib.loads(mod.read("META-INF/neoforge.mods.toml").decode())["mods"][0]
    assert (meta["modId"],meta["version"])==("bushify","1.8.1")
    files={p:json.loads(mod.read(p)) for p in mod.namelist() if p.endswith(".json")}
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
        assert pool["entries"][0]["name"]==harvest.HARVEST.get(id,("bushify:"+id,))[0]
        if id in tall:
            assert pool["conditions"][-1]["properties"]["half"]=="lower"
    assert mod.read(assets+"textures/particle/firefly.png")==tile("firefly")
    assert files[assets+"particles/firefly.json"]["textures"]==["bushify:firefly"]
    for group in ("wetlands","meadows","drylands","countryside"):
        for value in files["data/bushify/tags/worldgen/biome/"+group+".json"]["values"]:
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
