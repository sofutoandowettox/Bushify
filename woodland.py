from plants import tile

def blade(texture, axis, angle, width, bottom, top, offset=8):
    # Two-sided, independently tilted fronds, pivoting from the stem.
    along=axis=="z"
    a=[offset,bottom,8-width/2] if along else [8-width/2,bottom,offset]
    b=[offset,top,8+width/2] if along else [8+width/2,top,offset]
    faces={}
    for d in (("west","east") if along else ("north","south")):
        face={"texture":"#blade","uv":[0,0,16,16]}
        if texture!="bough": face["tintindex"]=0
        faces[d]=face
    return {"from":a,"to":b,"rotation":{"axis":axis,"angle":angle,
        "origin":[8,top if texture=="bough" else bottom,8]},"faces":faces}

def decorate(jar,put,languages):
    res="assets/bushify/"
    for key,ru,en,tex in [
        ("royal_fern","Чистоуст королевский","Royal Fern","frond"),
        ("hanging_bough","Свисающая хвойная ветвь","Hanging Conifer Bough","bough")]:
        jar.writestr(res+"textures/block/"+tex+".png",tile(tex))
        for code,title in [("ru_ru",ru),("en_us",en)]:
            languages[code]["block.bushify."+key]=title
        base="bushify:block/"+key
        variants=[]
        for i in range(2):
            name=key+("_alt" if i else "")
            parts=[]
            textures={"particle":"#blade","blade":"bushify:block/"+tex}
            for j,axis in enumerate(("x","z")):
                for sign in (-1,1):
                    if tex=="bough":
                        part=blade(tex,axis,22.5*sign,12,1+i+j,16)
                    else:
                        part=blade(tex,axis,45*sign,13,0,15-i-j)
                    parts.append(part)
                if tex!="bough":
                    parts.append(blade(tex,axis,22.5*(-1 if j else 1),12,
                                       0,16-i))
            put(res+"models/block/"+name,{"parent":"minecraft:block/block","render_type":"minecraft:cutout",
                "textures":textures,"elements":parts})
            variants.extend({"model":"bushify:block/"+name,"y":r} for r in range(0,360,90))
        put(res+"blockstates/"+key,{"variants":{"":variants}})
        put(res+"models/item/"+key,{"parent":base})
        put("data/bushify/loot_table/blocks/"+key,{"type":"minecraft:block","pools":[{"rolls":1,
            "entries":[{"type":"minecraft:item","name":"bushify:"+key}],
            "conditions":[{"condition":"minecraft:survives_explosion"}]}]})
    data="data/bushify/"
    put(data+"tags/block/conifer_leaves",{"values":["minecraft:spruce_leaves",
        *({"id":ns+":"+leaf+"_leaves","required":False} for ns,names in [
         ("natures_spirit",["fir","sugi","redwood","frosty_fir","frosty_redwood"]),
         ("regions_unexplored",["pine","redwood"])] for leaf in names)]})
    put(data+"tags/worldgen/biome/landscapes",{"values":[
        "#bushify:countryside","#bushify:regional","#minecraft:is_mountain","#minecraft:is_beach","minecraft:stony_shore","#bushify:woodlands","#bushify:meadows","#bushify:savannas","#bushify:jungles"]})
    for key,step in [("relief","underground_decoration"),("wild_paths","top_layer_modification"),("village_roads","top_layer_modification")]:
        put(data+"worldgen/configured_feature/"+key,{"type":"bushify:"+key,"config":{}})
        put(data+"worldgen/placed_feature/"+key,{"feature":"bushify:"+key,"placement":[]})
        put(data+"neoforge/biome_modifier/"+key,{"type":"neoforge:add_features",
            "biomes":"#minecraft:is_overworld" if key=="village_roads" else "#bushify:landscapes","features":"bushify:"+key,"step":step})
    put(data+"worldgen/configured_feature/forest_arch",{"type":"bushify:forest_arch","config":{}})
    put(data+"worldgen/placed_feature/forest_arch",{"feature":"bushify:forest_arch","placement":[]})
    put(data+"neoforge/biome_modifier/forest_arch",{"type":"neoforge:add_features",
        "biomes":"#bushify:woodlands","features":"bushify:forest_arch","step":"vegetal_decoration"})
    put(data+"worldgen/configured_feature/woodland",{"type":"bushify:woodland","config":{}})
    put(data+"worldgen/placed_feature/woodland",{"feature":"bushify:woodland","placement":[
        {"type":"minecraft:count","count":8},{"type":"minecraft:in_square"},
        {"type":"minecraft:heightmap","heightmap":"MOTION_BLOCKING_NO_LEAVES"},{"type":"minecraft:biome"}]})
    put(data+"neoforge/biome_modifier/woodland",{"type":"neoforge:add_features",
        "biomes":"#bushify:woodlands","features":"bushify:woodland","step":"vegetal_decoration"})
    put(data+"worldgen/configured_feature/leaning_tree",{"type":"bushify:leaning_tree","config":{}})
    put(data+"worldgen/placed_feature/leaning_tree",{"feature":"bushify:leaning_tree","placement":[]})
    put(data+"neoforge/biome_modifier/leaning_tree",{"type":"neoforge:add_features",
        "biomes":"#bushify:woodlands","features":"bushify:leaning_tree","step":"vegetal_decoration"})
    groups={
        "jungles":["#minecraft:is_jungle","natures_spirit:tropical_woods","regions_unexplored:rainforest"],
        "savannas":["minecraft:savanna","minecraft:savanna_plateau","minecraft:windswept_savanna","natures_spirit:oak_savanna","natures_spirit:arid_savanna",
            "regions_unexplored:baobab_savanna"],
        "wetlands": ["#minecraft:is_river","regions_unexplored:fen","regions_unexplored:bayou","minecraft:swamp","minecraft:mangrove_swamp","minecraft:river",
            "natures_spirit:marsh","natures_spirit:bamboo_wetlands","natures_spirit:lush_river",
            "natures_spirit:prairie_river","regions_unexplored:marsh","regions_unexplored:muddy_river",
            "regions_unexplored:tropical_river"],
        "meadows":["natures_spirit:alpine_highlands","natures_spirit:heather_fields","natures_spirit:blooming_highlands",
            "regions_unexplored:clover_plains","regions_unexplored:highland_fields","minecraft:plains","minecraft:sunflower_plains","minecraft:meadow","minecraft:flower_forest",
            "natures_spirit:marigold_meadows","natures_spirit:carnation_fields","natures_spirit:lavender_fields",
            "regions_unexplored:flower_fields","regions_unexplored:glistering_meadow","regions_unexplored:grassland"],
        "drylands":["minecraft:savanna","minecraft:savanna_plateau","minecraft:windswept_savanna",
            "natures_spirit:prairie","natures_spirit:oak_savanna","natures_spirit:arid_savanna",
            "regions_unexplored:prairie","regions_unexplored:steppe","regions_unexplored:baobab_savanna"]}
    for group,ids in groups.items():
        put(data+"tags/worldgen/biome/"+group,{"values":[v if v.startswith(("minecraft:","#minecraft:")) else
            {"id":v,"required":False} for v in ids]})
    put(data+"tags/worldgen/biome/habitats",{"values":["#bushify:"+k for k in [*groups,"woodlands","regional"]]})
    put(data+"worldgen/configured_feature/habitat",{"type":"bushify:habitat","config":{}})
    put(data+"worldgen/placed_feature/habitat",{"feature":"bushify:habitat","placement":[
        {"type":"minecraft:count","count":6},{"type":"minecraft:in_square"},
        {"type":"minecraft:heightmap","heightmap":"MOTION_BLOCKING_NO_LEAVES"},{"type":"minecraft:biome"}]})
    put(data+"neoforge/biome_modifier/habitat",{"type":"neoforge:add_features",
        "biomes":"#bushify:habitats","features":"bushify:habitat","step":"vegetal_decoration"})
