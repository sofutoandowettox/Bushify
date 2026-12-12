"""World models only. Vanilla items, potted flowers and growing crops stay unchanged."""
SMALL=("dandelion poppy blue_orchid allium azure_bluet red_tulip orange_tulip white_tulip "
       "pink_tulip oxeye_daisy cornflower lily_of_the_valley wither_rose torchflower").split()
TALL="lilac peony rose_bush sunflower pitcher_plant".split()

def cluster(x,z,width,y,h,angle):
    for yaw in (angle,-angle):
        yield {"from":[x-width/2,y,z],"to":[x+width/2,y+h,z],"shade":False,
               "rotation":{"axis":"y","origin":[x,0,z],"angle":yaw},
               "faces":{side:{"texture":"#petals","uv":[0,0,16,16]} for side in ("north","south")}}

# Corresponding halves use the same order and weights. DoublePlantBlock
# derives the model seed for both halves from the lower position.
SHAPES=[
    [(8,8,16,16),(3.8,10.5,11,12),(12.3,5.3,10,10)],
    [(6,9,15,14)],
    [(5,6,14,16),(11,11,12,12)],
    [(10,6,15,17),(5,9,13,14),(12,12,9,10),(4,4,9,9)],
    [(11,9,13,12),(6,5,11,10)]]
WEIGHTS=[4,2,4,2,2]

def flowers(put):
    for name in SMALL+TALL:
        variants={}
        for suffix in (["_bottom","_top"] if name in TALL else [""]):
            refs=[]
            for i,shape in enumerate(SHAPES):
                model=name+suffix+("_tuft"+str(i) if i else "")
                ns="bushify" if i else "minecraft"
                put("assets/"+ns+"/models/block/"+model,flower_model(name,suffix,shape,i))
                refs.append({"model":ns+":block/"+model,"weight":WEIGHTS[i]})
            variants[{"_bottom":"half=lower","_top":"half=upper","":""}[suffix]]=refs
        put("assets/minecraft/blockstates/"+name,{"variants":variants})

def flower_model(name,suffix,stems,index):
    top=suffix=="_top"
    tall=bool(suffix)
    pitcher=name=="pitcher_plant"
    tile="pitcher_crop"+suffix+"_stage_4" if pitcher else name+suffix
    textures={"particle":"#petals","petals":"minecraft:block/"+tile}
    parts=[]
    if name=="sunflower":
        stems=[[(8,8,16,16),(8,2,10,10),(8,14,9,7)],
               [(7,8,16,15)],[(8,5,15,16),(7,12,10,10)],
               [(8,9,15,15),(9,2,9,8),(7,14,9,11)],
               [(8,11,13,13),(7,4,11,9)]][index]
    for j,(x,z,width,h) in enumerate(stems):
        y=0
        if pitcher:
            y=-5 if top else 11-h
        elif tall and not top:
            h=16
        parts.extend(cluster(x,z,width,y,h,45 if (j+index)%3!=1 else 22.5))
        if top and name=="sunflower":
            textures.update(front="minecraft:block/sunflower_front",back="minecraft:block/sunflower_back")
            r=width*.49
            parts.append({"from":[x+.5,h*.57-r,z-r],"to":[x+.5,h*.57+r,z+r],
                "rotation":{"origin":[x,h*.57,z],"axis":"z","angle":22.5},"shade":False,
                "faces":{side:{"texture":"#"+tex,"uv":[0,0,16,16]}
                         for side,tex in [("east","front"),("west","back")]}})
    return {"ambientocclusion":False,"render_type":"minecraft:cutout","textures":textures,"elements":parts}
