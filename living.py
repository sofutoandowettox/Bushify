"""Optional Tectonic 3.0.28 adapter. All inputs are horizontal world-seeded noise."""
import json

def terrain_pack(jar,put):
    pack="packs/living_landscapes/"
    jar.writestr(pack+"pack.mcmeta",json.dumps({"pack":{"pack_format":48,
        "description":"Bushify Living Landscapes / Tectonic 3.0.28"}}))
    root=pack+"data/bushify/"
    def op(name,a,b):
        return {"type":"minecraft:"+name,"argument1":a,"argument2":b}
    def mul(a,b):return op("mul",a,b)
    def add(a,b):return op("add",a,b)
    def curve(source,*points):
        return {"type":"minecraft:spline","spline":{"coordinate":source,
            "points":[{"location":x,"value":y,"derivative":0} for x,y in points]}}
    def noise(key,octave,weights):
        put(root+"worldgen/noise/"+key,{"firstOctave":octave,"amplitudes":weights})
        return {"type":"minecraft:noise","noise":"bushify:"+key,"xz_scale":1,"y_scale":0}
    def density(key,expr):
        put(root+"worldgen/density_function/"+key,{"type":"minecraft:flat_cache",
            "argument":{"type":"minecraft:cache_2d","argument":expr}})
        return "bushify:"+key

    # Fade out across the ocean margin, river channels and high ridges.
    elevation=curve("tectonic:terrain_spline/offset/continents",
                    (-.012,0),(.055,.85),(.115,1),(.38,.85),(.76,0))
    banks=curve("tectonic:noise/continent/ridges_folded",(.048,0),(.15,1))
    land=density("land",mul("tectonic:blend_alpha",mul("tectonic:continent_selector",mul(elevation,banks))))
    district=noise("district",-9,[1,.35])
    strength=curve(district,(-.55,.18),(-.15,.62),(.22,1),(.8,1))
    rolls=noise("rolls",-7,[1,.45,.16])
    folds=noise("folds",-6,[1,.32])
    # A single meandering drainage axis ties the gorge and its benches together.
    axis=density("valley_axis",{"type":"minecraft:abs","argument":noise("gullies",-7,[1,.42,.18])})
    wet=curve(folds,(-.47,0),(-.12,.62),(.16,1))
    # Broad shoulder, recessed floor and a narrower cut along the thalweg.
    cut=curve(axis,(0,-.213),(.027,-.194),(.086,-.097),(.17,-.047),(.33,0))
    hills=op("min",.17,add(.027,add(mul(.26,rolls),mul(.058,folds))))
    base="tectonic:terrain_spline/offset/continents"
    # Retain low ground near water. A strong hill can sustain a deeper incision.
    rise=density("unincised",mul(strength,hills))
    headroom=density("headroom",add(base,rise))
    valley=density("valley",mul(wet,curve(headroom,(.018,0),(.09,.47),(.20,1))))
    carved=density("carved",add(rise,mul(valley,cut)))
    # Smooth shelves approximately seven blocks apart. Distort the contour
    # vertically and fade it out at the centre, rim and main river channel.
    contour=density("contour",add(add(base,carved),mul(.023,folds)))
    shelves=[]
    for k in range(-2,12):
        h=.055*k
        shelves.extend([(h-.017,.012),(h+.017,-.012)])
    band=curve(axis,(.028,0),(.089,1),(.24,.90),(.43,0))
    river=curve("tectonic:noise/continent/ridges_folded",(.05,0),(.125,.92),(.21,.6),(.32,0))
    weight=op("max",river,mul(valley,band))
    terraces=density("terraces",mul(weight,curve(contour,*shelves)))
    lower=curve(base,(0,-.006),(.06,-.045),(.19,-.165),(.32,-.205))
    relief=op("max",lower,op("min",.17,add(carved,terraces)))
    delta=density("living_relief",mul(land,relief))
    put(root+"lithostitched/worldgen_modifier/living_landscapes",{
        "type":"lithostitched:wrap_density_function",
        "target_function":"tectonic:terrain_spline/offset/final",
        "wrapper_function":add({"type":"lithostitched:wrapped_marker"},delta)})
