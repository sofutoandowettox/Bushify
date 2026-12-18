"""Harvest tables, staged crops and meadow flowers."""
FLOWERS={"red_clover":("Клевер луговой","Red Clover"),"buttercup":("Лютик","Buttercup"),
         "harebell":("Колокольчик","Harebell"),"yarrow":("Тысячелистник","Yarrow")}
ITEMS={"rapeseed_seeds":("Семена рапса","Rapeseed Seeds"),"sunflower_seeds":("Семечки подсолнечника","Sunflower Seeds"),
       "rapeseed_greens":("Зелень рапса","Rapeseed Greens")}
HARVEST={"field_wheat":("minecraft:wheat_seeds","minecraft:wheat"),
         "field_corn":("corn_delight:corn_seeds","corn_delight:corn"),
         "rapeseed":("bushify:rapeseed_seeds","bushify:rapeseed_greens"),
         "field_sunflower":("bushify:sunflower_seeds","minecraft:sunflower")}

def draw_crop(name,dot):
    if name.endswith("_seeds"):
        for x,y in [(3,6),(8,3),(12,7),(6,10),(10,12)]:
            for i,c in enumerate(["e7d398","95743f","5d4127"] if name=="rapeseed_seeds" else ["f5ead1","706456","362c29"]):
                dot(x,y+i,c)
                dot(x+1,y+i+1,c)
        return
    if name=="rapeseed_greens":
        for x,y in [(3,5),(8,2),(12,5)]:
            for k in range(12):
                a=x+round((7-x)*k/11)
                for j in range(-2,3):
                    if abs(j)<=min(k,7-k): dot(a+j,y+k,"679b32" if j<0 else "3c7027")
                dot(a,y+k,"a3c952")
        return
    age=7
    if "_stage" in name:
        name,stage=name.split("_stage")
        age=int(stage)
    flower=name in FLOWERS
    for x,offset in ([(3,4),(8,1),(12,3)] if flower else [(8,0)]):
        h=(15-offset if flower else 2+age*12//7)
        for k in range(h):
            dot(x,15-k,"48732d" if k<5 else "729b39")
            if k%3==1 and k+2<h:
                d=1 if k%2 else -1
                for j in range(1,4):
                    dot(x+d*j,15-k-j//2,"6b9b32")
                    dot(x+d*j,16-k-j//2,"467231")
        if age<5: continue
        y=16-h
        if age==5:
            dot(x,y,"bbca44")
            continue
        if name=="sunflower":
            for dx in range(-4,5):
                for dy in range(-4,5):
                    r=dx*dx+dy*dy
                    if r<18: dot(x+dx,y+2+dy,"6a411c" if r<6 else "ed9913" if r<11 else "ffda35")
        elif name=="yarrow" or name=="rapeseed":
            for a,b in [(-2,1),(0,0),(2,1),(0,2)]:
                dot(x+a,y+b,"fffede" if flower else "fff153")
                dot(x+a+1,y+b,"d6d5bd" if flower else "f6bd18")
        elif name=="harebell":
            for j in range(3):
                dot(x-1,y+j,"8081db")
                dot(x,y+j,"b1afff")
                dot(x+1,y+j,"6156bd")
            dot(x+1,y+3,"8177ed")
        else:
            c=("b03676","e65d9c","ffb4ce") if name=="red_clover" else ("da8116","ffd125","fff18a")
            for dx,dy,i in [(-1,1,1),(1,1,1),(0,0,2),(0,2,0),(0,1,1),(-1,0,2)]:
                dot(x+dx,y+dy,c[i])

def loot(put,key,conditions,garden=False):
    seed,food=HARVEST[key]
    block=key if not garden else ("sunflower_crop" if key=="field_sunflower" else "rapeseed_crop")
    ripe=conditions+([{"condition":"minecraft:block_state_property","block":"bushify:"+block,
                       "properties":{"age":"7"}}] if garden else [])
    def pool(item,cond,count=1):
        return {"rolls":count,"entries":[{"type":"minecraft:item","name":item}],"conditions":cond}
    prefix=""
    if key=="field_corn":
        path="data/bushify/loot_table/blocks/"+block
        put(path,{"type":"minecraft:block","pools":[pool("bushify:field_corn",conditions)]})
        prefix="packs/corn_delight/"
    put(prefix+"data/bushify/loot_table/blocks/"+block,{"type":"minecraft:block","pools":[
        pool(seed,conditions),pool(food,ripe),pool(seed,ripe,2 if key=="field_sunflower" else 1)]})

def resources(jar,put,languages,tile):
    a="assets/bushify/"
    for key,names in ITEMS.items():
        jar.writestr(a+"textures/item/"+key+".png",tile(key))
        put(a+"models/item/"+key,{"parent":"minecraft:item/generated","textures":{"layer0":"bushify:item/"+key}})
        for lang,title in zip(("ru_ru","en_us"),names): languages[lang]["item.bushify."+key]=title
    for name,key in [("sunflower","field_sunflower"),("rapeseed","rapeseed")]:
        variants={}
        for age in range(8):
            model=name+"_stage"+str(age)
            jar.writestr(a+"textures/block/"+model+".png",tile(model))
            put(a+"models/block/"+model,{"parent":"minecraft:block/crop","render_type":"minecraft:cutout",
                "textures":{"crop":"bushify:block/"+model}})
            variants["age="+str(age)]={"model":"bushify:block/"+model}
        put(a+"blockstates/"+name+"_crop",{"variants":variants})
        loot(put,key,[{"condition":"minecraft:survives_explosion"}],True)
    for lang in languages:
        for key in ["sunflower","rapeseed"]:
            languages[lang]["block.bushify."+key+"_crop"]=languages[lang]["block.bushify."+("field_sunflower" if key=="sunflower" else key)]
    put("data/minecraft/tags/block/crops",{"values":["bushify:rapeseed_crop","bushify:sunflower_crop"]})
