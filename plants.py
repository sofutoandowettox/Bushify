"""Original 16px material tiles and plant models, generated at build time."""
from random import Random
import harvest
from countryside import paint, hand_display
import struct
import zlib

EXOTICS={
    "red_oat_grass":("Темеда трёхтычинковая","Red Oat Grass"),
    "savanna_aloe":("Алоэ саванны","Savanna Aloe"),
    "bromeliad":("Бромелия","Bromeliad"),
    "heliconia":("Геликония","Heliconia")
}

def exotic(name,dot,rng):
    if name=="red_oat_grass":
        for i in range(19):
            x=rng.randrange(1,15)
            height=rng.randrange(5,11) if i<14 else rng.randrange(10,14)
            for k in range(height):
                dot(round(7.5+(x-7.5)*(k+3)/(height+3)),15-k,("796031","af833c","d3ae56")[i%3])
            if i>=14:
                for j,c in enumerate(("9c4326","ca6433","f4af64")):
                    dot(x,16-height-j,c)
                    dot(x+(-1 if i%2 else 1),15-height-j,c)
        return
    aloe=name=="savanna_aloe"
    tall=name=="heliconia"
    palette=("295045","45826b","7ab481","b5ce79") if aloe else (
        ("123f2a","176438","4d9937","a5cb50") if tall else ("143933","156047","309365","82bd52"))
    for side in (-1,1):
        for j,(reach,h) in enumerate([(7,5),(5,9),(3,6),(2,10)]):
            for k in range(h):
                t=k/(h-1)
                x=round(7.5+side*reach*t)
                y=15-k-(j%2*2 if tall else 0)
                if not aloe and not tall: y-=round(6*t*(1-t))
                width=round(6*t*(1-t)) if tall else int(k<h-2)
                for d in range(-width,width+1):
                    dot(x+d,y,palette[0 if k<2 else 3 if k==h-1 else 2 if d==0 else 1])
    if aloe:
        for x in (6,10):
            for y in range(3,10): dot(x,y,"8b933e")
            for y in range(4):
                dot(x,y+1,"fc9232" if y<2 else "c74520")
                dot(x-1,y+2,"ed6025")
    elif tall:
        for y in range(1,16): dot(8,y,"719132")
        for j in range(4):
            for i in range(4):
                x=8+(1 if j%2 else -1)*i
                dot(x,7-j*2-i//2,"fbc532" if i==3 else "ff6521")
                dot(x,8-j*2-i//2,"bb2820")
    else:
        for y,w in enumerate((1,2,4,3,2,1)):
            for x in range(-w,w+1):
                dot(8+x,4+y,("ec2852","ff7183","a41542")[(x+y)%3])
        dot(8,6,"ffd065")
        dot(7,7,"ffe282")

def tile(name):
    rng = Random(name if name != "ivory" else "pink")
    pixels = [[None]*16 for _ in range(16)]
    def dot(x,y,c):
        if 0<=x<16 and 0<=y<16:
            pixels[y][x]=bytes.fromhex(c)+b"\xff"
    if name in EXOTICS:
        exotic(name,dot,rng)
    elif name in harvest.FLOWERS or name in harvest.ITEMS or "_stage" in name:
        harvest.draw_crop(name,dot)
    elif name in ("frond","bough"):
        for y in range(16):
            reach = min(7,1+y//2,16-y) if name!="bough" else min(7,1+(15-y)//2)
            center=7+(y//6 if name!="bough" else -y//7)
            dot(center,y,"d9d9d9" if name!="bough" else "55432e")
            if y%2: continue
            for sign in (-1,1):
                for i in range(1,reach+1):
                    x=center+i*sign
                    v=y+(i//2 if name=="bough" else -i//2)
                    if name=="bough":
                        dot(x,v,"335d48")
                        dot(x,v+1,"203e36")
                        if i%2: dot(x,v+2,"548161")
                    else:
                        dot(x,v,"eeeeee" if y<9 else "bcbcbc")
                        if i<reach-1: dot(x,v+1,"949494")
    elif name in ("woodrush","bank_sedge"):
        wet = name=="bank_sedge"
        palette = ("334c25","517333","7c9a45","b4bf68","d4cf82") if wet else (
            "354820","526a26","779233","9eb949","c6d961")
        for i in range(25):
            x = rng.randrange(3,13)
            h = rng.randrange(6,16) if wet else rng.randrange(3,10)
            dx = rng.randrange(-5,6)
            shade = rng.randrange(2)
            for k in range(h):
                dot(x+round(dx*(k/h)**1.6),15-k,palette[shade+int(k*4/h)])
        if wet:
            for x,y in [(4,2),(11,4)]:
                for k in range(y+3,16): dot(x,k,"90903e")
                for k,c in enumerate(["e7cb82","ba903f","98682f"]): dot(x,y+k,c)
    else:
        draw(name,rng,dot,pixels)
    if name in ("woodrush","bank_sedge"):
        for row in pixels:
            for i,c in enumerate(row):
                if c: row[i]=bytes([min(255,60+int(c[1]*1.12))])*3+b"\xff"
    def chunk(key,data):
        return struct.pack(">I",len(data))+key+data+struct.pack(">I",zlib.crc32(key+data))
    raw=b"".join(b"\0"+b"".join(px or bytes(4) for px in row) for row in pixels)
    return (b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",16,16,8,6,0,0,0))
            +chunk(b"IDAT",zlib.compress(raw))+chunk(b"IEND",b""))

def draw(name,rng,dot,pixels):
    if name in ("corn_base","corn_tip","rapeseed","field_wheat"):
        paint(name,dot,rng)
        return
    if name=="firefly":
        for y in range(16):
            for x in range(16):
                r=((x-7.5)**2+(y-7.5)**2)**0.5
                if r<7.5:
                    pixels[y][x]=bytes((255,255,194,255)) if r<1.6 else bytes((209,255,53,int(148*(1-r/7.5)**2)))
        return
    if name.startswith("pine"):
        top=name.endswith("tip")
        for y in range(16):
            dot(8,y,"6d4933")
        for y in (1,5,9,13):
            reach=min(7, (2+y//3 if top else 6+y//6))
            for d in (-1,1):
                for i in range(reach+1):
                    x=8+i*d
                    v=y+i//3
                    for j in range(3 if i<reach else 1):
                        dot(x,v+j,("518568","30604c","193c35")[j])
                    if i%2==0: dot(x,v-1,"6e9a76")
        return
    if name.startswith("reed"):
        top=name.endswith("tip")
        for x,h in [(4,4),(8,1),(12,6)]:
            for y in range(h if top else 0,16):
                dot(x,y,"88963f" if x==8 else "657a32")
            if top:
                for i,c in enumerate(["e7cf91","995933","754027","633621","492d21"]):
                    dot(x,h+i,c)
                    if i in (1,2,3): dot(x+1,h+i,"ae7240")
        for x,dx,h in [(4,-3,21),(5,5,14),(6,-4,12),(9,5,22),(11,-6,19),(10,3,11)]:
            for k in range(h):
                a=x+round(dx*(k/h)**2)
                b=(31 if top else 15)-k
                dot(a,b,("3d592c","577938","85a547","b0be5c")[k*4//h])
        return
    if name in ("wild_lupine","yellow_iris","feather_grass"):
        dry=name=="feather_grass"
        for i in range(19):
            x,h,dx=rng.randrange(4,12),rng.randrange(4,12 if dry else 9),rng.randrange(-6,7)
            for k in range(h):
                dot(x+round(dx*(k/h)**1.6),15-k,(
                    ("8c652c","bb8c42","dfb866","f5d992") if dry else
                    ("25492f","396539","628d41","95b858"))[k*4//h])
        for x,y in [(3,5),(8,0),(12,3)]:
            for v in range(y,16): dot(x,v,"b79952" if dry else "658a37")
            if dry:
                for k in range(5):
                    dot(x-k//2,y+k,"ffecb6")
                    dot(x+1-k//2,y+k,"e4c378")
            elif name=="yellow_iris":
                for dx,dy,c in [(-2,1,"fbd337"),(2,1,"f9c432"),(1,2,"f4ad19"),(-1,2,"ffd83d"),
                                (0,0,"fff38a"),(0,1,"ffe445"),(0,2,"b86d25"),(-1,3,"eb9d22"),(1,3,"ffd244")]:
                    dot(x+dx,y+dy,c)
            else:
                for k,c in enumerate(["ead6ff","c5a5ff","a382e7","9272dc","7654bd","69449d","503184"]):
                    dot(x,y+k,c)
                    if k: dot(x+(-1 if k%2 else 1),y+k,c)
        return
    # Leaf sprays taper toward both tips. Empty texels keep the silhouette open.
    flowers=name in ("pink","ivory","rose")
    for x,y in [(7,1),(3,5),(12,4),(5,9),(11,10)]:
        for j in range(y,16):
            v=round(x+(8-x)*(j-y)/(16-y))
            dot(v,j,"727272" if not flowers else "354d29")
        for k in range(4):
            side=1 if k%2 else -1
            a=x+side*(1+k//2)
            b=y+1+k
            shade=rng.randrange(3)
            for dx,dy,l in [(0,1,0),(0,0,1),(side,0,1),(side,-1,2)]:
                t=l+shade
                dot(a+dx,b+dy,("284d27","356035","50833a","709746","98b755")[t] if flowers
                    else ("646464","888888","aaaaaa","d0d0d0","f6f6f6")[t])
    if flowers:
        palette={"pink":["b52f61","ed6292","ffaaca"],"rose":["ca4465","ff9eae","ffe1dd"],
                 "ivory":["c38f68","f8d7aa","fff9e2"]}[name]
        for x,y in [(7,2),(3,6),(12,5)]:
            for dx,dy,l in [(-1,0,1),(1,0,1),(0,1,0),(0,-1,2),(-1,-1,2),(1,1,0)]:
                dot(x+dx,y+dy,palette[l])
            dot(x,y,"ffdc66")

def spray(tex,x,z,w,y,h,angle,axis="y"):
    along=axis=="z"
    a=[x,y,z-w/2] if along else [x-w/2,y,z]
    b=[x,y+h,z+w/2] if along else [x+w/2,y+h,z]
    faces={}
    for side in (("east","west") if along else ("north","south")):
        face={"texture":"#"+tex,"uv":[0,0,16,16]}
        if tex in ("twig","twig2"): face["tintindex"]=0
        faces[side]=face
    return {"from":a,"to":b,"shade":False,"faces":faces,
            "rotation":{"origin":[x,y,z],"axis":axis,"angle":angle}}

TUFTS=set(EXOTICS)|set(harvest.FLOWERS)|{"wild_lupine","yellow_iris","woodrush","bank_sedge","feather_grass","rapeseed","field_wheat"}
def tuft(key,i):
    # Stems share a root plane, with uneven side shoots in the fuller variants.
    shapes=[[(8,8,16,16)],[(6,10,12,12)],[(10,6,14,17),(4,11,9,10)],
            [(7,5,14,14),(12,11,10,12)],[(10,10,13,13)]]
    parts=[]
    for j,(x,z,width,h) in enumerate(shapes[i]):
        for d in (-1,1):
            part=spray(key,x,z,width,0,h,(45 if j==0 else 22.5)*d)
            part["shade"]=False
            if key in ("woodrush","bank_sedge"):
                for face in part["faces"].values(): face["tintindex"]=0
            parts.append(part)
    return {"parent":"minecraft:block/block","render_type":"minecraft:cutout","ambientocclusion":False,
            "textures":{"particle":"#"+key,key:"bushify:block/"+key},"elements":parts}

def foliage(key,half,i):
    if key in TUFTS: return tuft(key,i)
    if key=="field_corn":
        tex="corn_tip" if half=="upper" else "corn_base"
        parts=[spray(tex,8,8,16,0,16,d) for d in (-45,45)]
        return {"parent":"minecraft:block/block","render_type":"minecraft:cutout","ambientocclusion":False,
                "textures":{"particle":"#"+tex,tex:"bushify:block/"+tex},"elements":parts}
    top=half=="upper"
    conifer=key=="young_spruce"
    reed=key=="reed"
    if conifer or reed:
        tex=("pine" if conifer else "reed")+("_tip" if top else "_base")
        width=(14 if top else 20) if conifer else 16
        parts=[spray(tex,8,8,width,0,16,d) for d in (-45,45)]
        if conifer: parts.extend(spray(tex,8,8,width-2,0,16,0,axis) for axis in ("x","z"))
    else:
        bloom={"rhododendron":"pink","ivory_rhododendron":"ivory","blooming_rose":"rose"}.get(key)
        if half=="lower": bloom=None
        h=10 if key=="ground_rose" else (15 if top else 17)
        if half=="lower": h=19
        if key=="hazel": h=18
        parts=[spray("twig",8,8,17,0,h-i,45),spray("twig2",8,8,16,0,h,-45)]
        for j,axis in enumerate(("x","z")):
            for d in (-1,1):
                tex=bloom if bloom and (d==1 or j==i) else "twig2" if j else "twig"
                parts.append(spray(tex,8+d*(1+j),8-d*j,13,0,h-2-j-d*i,22.5*d,axis))
        if key=="hazel":
            parts.extend(spray("twig",8,8,14,1,12,45*d,"z") for d in (-1,1))
    refs={f["texture"][1:] for part in parts for f in part["faces"].values()}
    textures={t:"bushify:block/"+t for t in sorted(refs)}
    textures["particle"]="#"+sorted(refs)[-1]
    return {"parent":"minecraft:block/block","render_type":"minecraft:cutout","textures":textures,"elements":parts}

def add_plants(jar,put,languages):
    res="assets/bushify/"
    for name in (*EXOTICS,*harvest.FLOWERS,"field_wheat","rapeseed","corn_base","corn_tip","twig","twig2","rose","pink","ivory","reed_base","reed_tip","pine_base","pine_tip",
                 "woodrush","bank_sedge","wild_lupine","yellow_iris","feather_grass"):
        jar.writestr(res+"textures/block/"+name+".png",tile(name))
    jar.writestr(res+"textures/particle/firefly.png",tile("firefly"))
    put(res+"particles/firefly",{"textures":["bushify:firefly"]})
    for key,ru,en in [
        *((k,*v) for k,v in EXOTICS.items()),
        *((k,*v) for k,v in harvest.FLOWERS.items()),
        ("field_sunflower","Полевой подсолнечник","Field Sunflower"),
        ("field_wheat","Полевая пшеница","Field Wheat"),("field_corn","Полевая кукуруза","Field Corn"),
        ("rapeseed","Рапс","Rapeseed"),
        ("ground_rose","Низкий шиповник","Low Wild Rose"),("woodland_rose","Лесной шиповник","Woodland Rose"),
        ("blooming_rose","Цветущий шиповник","Blooming Wild Rose"),("hazel","Лещина","Hazel"),
        ("woodrush","Ожика лесная","Woodrush"),("bank_sedge","Прибрежная осока","Bank Sedge"),
        ("young_spruce","Молодая ель","Young Spruce"),("rhododendron","Розовый рододендрон","Pink Rhododendron"),
        ("ivory_rhododendron","Кремовый рододендрон","Ivory Rhododendron"),("reed","Камыш","Reed"),
        ("yellow_iris","Болотный ирис","Yellow Iris"),("wild_lupine","Дикий люпин","Wild Lupine"),
        ("feather_grass","Ковыль","Feather Grass")]:
        for code,title in [("ru_ru",ru),("en_us",en)]:
            languages[code]["block.bushify."+key]=title
        tall=key in ("field_sunflower","field_corn","rhododendron","ivory_rhododendron","young_spruce","reed")
        variants={}
        for half in (["lower","upper"] if tall else [""]):
            refs=[]
            if key=="field_sunflower":
                from flowers import WEIGHTS
                suffix="_top" if half=="upper" else "_bottom"
                names=["sunflower"+suffix+("_tuft"+str(i) if i else "") for i in range(len(WEIGHTS))]
                for i,name in enumerate(names):
                    refs.append({"model":("bushify" if i else "minecraft")+":block/"+name,"weight":WEIGHTS[i]})
            else:
                count=5 if key in TUFTS else 2 if key in ("hazel","ground_rose","woodland_rose","blooming_rose") else 1
                for i in range(count):
                    name=key+("_"+half if half else "")+("_alt"+str(i) if i else "")
                    put(res+"models/block/"+name,foliage(key,half,i))
                    weight=(5,2,3,2,3)[i] if key in TUFTS else 1
                    refs.extend({"model":"bushify:block/"+name,"y":r,"weight":weight} for r in range(0,360,90))
            variants["half="+half if half else ""]=refs
        put(res+"blockstates/"+key,{"variants":variants})
        item={"parent":refs[0]["model"]}
        if key in ("ground_rose","woodland_rose","blooming_rose","hazel","rhododendron","ivory_rhododendron","young_spruce"):
            item["display"]=hand_display(key)
        put(res+"models/item/"+key,item)
        cond=[{"condition":"minecraft:survives_explosion"}]
        if tall: cond.append({"condition":"minecraft:block_state_property","block":"bushify:"+key,"properties":{"half":"lower"}})
        if key in harvest.HARVEST:
            harvest.loot(put,key,cond)
            continue
        put("data/bushify/loot_table/blocks/"+key,{"type":"minecraft:block","pools":[{"rolls":1,
            "entries":[{"type":"minecraft:item","name":"bushify:"+key}],"conditions":cond}]})

    harvest.resources(jar,put,languages,tile)
