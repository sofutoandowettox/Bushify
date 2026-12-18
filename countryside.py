"""Original 16px flowers, stalks and ears for decorative field plants."""

def paint(name, dot, rng):
    if name=="field_wheat":
        for i in range(13):
            x=rng.randrange(1,15)
            h=rng.randrange(4,11)
            for k in range(h):
                dot(x+round((k/h)**2*(i%5-2)),15-k,("87632e","b18534","d9a647")[k*3//h])
        for x,y,lean in [(1,4,1),(5,0,-1),(8,3,1),(11,1,1),(14,5,-1)]:
            for k in range(15,y+3,-1):
                dot(x,k,"ba8736" if k>11 else "dda942")
            for k,c in enumerate(["fff0a0","f7ce66","ffd775","e7ad40","c58828"]):
                dot(x+(lean if k<2 else 0),y+k,c)
                if k in (1,2,3): dot(x+(lean if k!=2 else -lean),y+k,"eab043")
    elif name=="rapeseed":
        for x,y in [(3,4),(8,1),(12,3),(6,7)]:
            for k in range(y+1,16):
                dot(x,k,"678329" if k<10 else "486525")
                if k>=8 and k%3==0:
                    d=(-1 if (x+k)%2 else 1)
                    for i in range(1,4):
                        dot(x+i*d,k-i+1,"7d9835")
                        dot(x+i*d,k-i+2,"587b2b")
            for a,b in [(0,0),(-2,2),(2,1)]:
                for dx,dy,c in [(0,1,"e9ad0a"),(1,0,"fbc919"),(-1,0,"ffe53b"),(0,-1,"fff16b"),(0,0,"f9c915")]:
                    dot(x+a+dx,y+b+dy,c)
    else:
        # Draw both halves in the same 32px coordinate space, including leaves crossing the seam.
        def pixel(x,y,c):
            dot(x,y-(16 if name=="corn_base" else 0),c)
        for y in range(4,32):
            pixel(7,y,"557124")
            pixel(8,y,"89a336" if y%5 else "667e25")
        for y in range(6):
            pixel(8,y,"efca64")
            if y>=2:
                pixel(8+(5-y),y,"d5a548")
                pixel(8-(5-y),y,"e6b959")
        for j,y in enumerate((8,11,15,19,23,26,30)):
            d=1 if j%2 else -1
            for i in range(1,8):
                v=y-round(0.9*i-0.085*i*i)
                pixel(8+d*i,v,"9cbf3f" if y<18 else "709732")
                if i<7: pixel(8+d*i,v+1,"537d2c")
                if 2<i<6: pixel(8+d*i,v+2,"3b6127")
        for j in range(5):
            pixel(5+j//3,13+j,"ffe075" if j%2 else "efb12c")
            pixel(6+j//3,13+j,"d88d1d" if j<3 else "83a632")
            pixel(4+j//3,14+j,"90b73b")

def landscape(put):
    data="data/bushify/"
    optional=["natures_spirit:marigold_meadows","natures_spirit:prairie",
        "natures_spirit:carnation_fields","natures_spirit:lavender_fields",
        "regions_unexplored:clover_plains","regions_unexplored:grassland",
        "regions_unexplored:prairie","regions_unexplored:glistering_meadow",
        "regions_unexplored:flower_fields","regions_unexplored:orchard"]
    put(data+"tags/worldgen/biome/english_downs",{"values":[
        "minecraft:plains","minecraft:sunflower_plains","minecraft:meadow",
        *({"id":v,"required":False} for v in ["regions_unexplored:clover_plains",
            "regions_unexplored:grassland","regions_unexplored:orchard","natures_spirit:marigold_meadows",
            "natures_spirit:carnation_fields"])]})
    put(data+"tags/worldgen/biome/countryside",{"values":[
        "minecraft:plains","minecraft:sunflower_plains","minecraft:meadow",
        *({"id":v,"required":False} for v in optional)]})
    put(data+"worldgen/configured_feature/countryside",{"type":"bushify:countryside","config":{}})
    put(data+"tags/worldgen/biome/flower_landscapes",{"values":["#bushify:countryside","#bushify:meadows"]})
    # The feature samples its own biome at surface height for every column.
    put(data+"worldgen/placed_feature/countryside",{"feature":"bushify:countryside","placement":[]})
    put(data+"neoforge/biome_modifier/countryside",{"type":"neoforge:add_features",
        "biomes":"#bushify:flower_landscapes","features":"bushify:countryside","step":"vegetal_decoration"})

def hand_display(key):
    first,third=(0.76,0.64) if key=="ground_rose" else (0.62,0.55)
    return {f"{view}_{side}hand":{"rotation":[pitch,20,0],"translation":[0,lift,0],"scale":[scale]*3}
            for side in ("left","right") for view,pitch,lift,scale in (
                ("firstperson",0,1.8 if key=="ground_rose" else 0.4,first),
                ("thirdperson",65,3,third))}
