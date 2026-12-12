"""Read-only integrity check for tall Bushify plants in a generated QA save."""
import io,sys,zlib,struct
from collections import Counter
from pathlib import Path

def read_chunk(raw):
    f=io.BytesIO(raw)
    def number(n):
        return int.from_bytes(f.read(n),"big",signed=True)
    def string():
        return f.read(int.from_bytes(f.read(2),"big"))
    def tag(t):
        if 1<=t<=6: return number((1,2,4,8,4,8)[t-1])
        if t==8: return string()
        if t==9:
            subtype=number(1)
            return [tag(subtype) for _ in range(number(4))]
        if t==10:
            obj={}
            while subtype:=number(1):
                key=string()
                obj[key]=tag(subtype)
            return obj
        return f.read(number(4)*{7:1,11:4,12:8}[t])
    assert number(1)==10
    string()
    return tag(10)

halves={}
foliage={}
chunks=0
for file in (Path(sys.argv[1])/"region").glob("*.mca"):
    with file.open("rb") as f:
        header=f.read(4096)
        for offset in range(0,4096,4):
            sector=int.from_bytes(header[offset:offset+3],"big")
            if not sector: continue
            f.seek(4096*sector)
            length=int.from_bytes(f.read(4),"big")
            assert f.read(1)==bytes([2])
            raw=zlib.decompress(f.read(length-1))
            if b"bushify:" not in raw: continue
            root=read_chunk(raw)
            chunks+=1
            for section in root[b"sections"]:
                states=section.get(b"block_states",{})
                palette=states.get(b"palette",[])
                keys={i:(p[b"Name"],p[b"Properties"][b"half"]) for i,p in enumerate(palette)
                      if p[b"Name"].startswith(b"bushify:") and b"half" in p.get(b"Properties",{})}
                review={i:p[b"Name"] for i,p in enumerate(palette) if
                        p[b"Name"].endswith((b"_leaves",b"_log",b":moss_carpet",b":hanging_bough",
                                              b":yellow_iris",b":wild_lupine",b":feather_grass",b":reed",b":stone",b":andesite",b":granite",b":cobblestone"))}
                if not keys and not review or len(palette)<2: continue
                bits=max(4,(len(palette)-1).bit_length())
                per=64//bits
                words=[v for v, in struct.iter_unpack(">Q",states[b"data"])]
                for i in range(4096):
                    index=(words[i//per]>>(i%per*bits))&((1<<bits)-1)
                    if index in review:
                        foliage[root[b"xPos"]*16+i%16,section[b"Y"]*16+i//256,root[b"zPos"]*16+(i//16)%16]=review[index]
                    if index in keys:
                        halves[root[b"xPos"]*16+i%16,section[b"Y"]*16+i//256,root[b"zPos"]*16+(i//16)%16]=keys[index]
assert halves
for (x,y,z),(plant,half) in halves.items():
    dy,other=(1,b"upper") if half==b"lower" else (-1,b"lower")
    assert halves.get((x,y+dy,z))==(plant,other),(plant,x,y,z)
print(chunks,"chunks with Bushify entries;",len(halves)//2,"complete pairs",Counter(p.decode() for p,h in halves.values() if h==b"lower"))

print("New plants below the display plot:",Counter(name.decode() for (x,y,z),name in foliage.items()
    if name.startswith(b"bushify:") and y<102))
supports=Counter()
moss=Counter()
for (x,y,z),name in foliage.items():
    if name==b"bushify:hanging_bough":
        support=foliage.get((x,y+1,z),b"")
        assert support.endswith(b"_leaves"),(x,y,z,support)
        supports[support.decode()]+=1
    if name==b"minecraft:moss_carpet":
        floor=foliage.get((x,y-1,z))
        if floor: moss[floor.decode()]+=1
        if any(foliage.get((x+dx,y,z+dz),b"").endswith(b"_log") for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)]):
            moss["by logs"]+=1
print("Bough supports:",supports,"Moss observations:",moss)
