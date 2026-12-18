"""Audit the seed-25 village link in a saved Homestead probe world, including detours."""
import math,sys,zlib
from pathlib import Path
from chunk_data import read_chunk

world=Path(sys.argv[1])
start,end=-2840,-2408
def mid(z):
    return round(248-224*(z-start)/432+math.sin((z-start)/432*math.pi)*(5*math.sin(z*.034)+3*math.cos(z*.061)))

road={b'minecraft:dirt_path',b'minecraft:coarse_dirt',b'minecraft:spruce_planks'}
nodes=set()
for path in world.glob("region/*.mca"):
    with path.open('rb') as f:
        h=f.read(4096)
        for i in range(1024):
            off=int.from_bytes(h[i*4:i*4+3],"big")
            if not off:continue
            f.seek(off*4096)
            size=int.from_bytes(f.read(4),"big")
            assert f.read(1)==b'\x02'
            raw=zlib.decompress(f.read(size-1))
            if not any(k in raw for k in road):continue
            c=read_chunk(raw)
            z0=c[b'zPos']*16
            if c[b'Status']!=b'minecraft:full' or z0>end or z0+15<start:continue
            columns={}
            for section in c[b'sections']:
                states=section.get(b'block_states',{})
                pal=[k[b'Name'] for k in states.get(b'palette',[])]
                if not pal or section[b'Y']<3 or pal==[b'minecraft:air']:continue
                bits=max(4,(len(pal)-1).bit_length())
                n=64//bits
                raw=states.get(b'data',b'')
                for j in range(4096):
                    k=j//n*8
                    b=pal[(int.from_bytes(raw[k:k+8],"big")>>((j%n)*bits))&((1<<bits)-1)]
                    if b!=b'minecraft:air' and not ("--allow-clover" in sys.argv and b==b'wilderflowers:clovers'):
                        columns[j%16,section[b'Y']*16+j//256,(j//16)%16]=b
            for (u,y,v),block in columns.items():
                x,z=c[b'xPos']*16+u,z0+v
                if block not in road or not start<=z<=end or abs(x-mid(z))>11:continue
                if (u,y+1,v) not in columns and (u,y+2,v) not in columns:nodes.add((x,y,z))

# Conservative: only orthogonal steps up/down one block with two clear blocks.
def components(nodes):
    remaining=set(nodes)
    while remaining:
        todo=[remaining.pop()]
        for x,y,z in todo:
            for a,c in ((x+1,z),(x-1,z),(x,z+1),(x,z-1)):
                for b in (y-1,y,y+1):
                    q=(a,b,c)
                    if q in remaining:
                        remaining.remove(q)
                        todo.append(q)
        yield todo
assert nodes
runs=sorted(((min(p[2] for p in group),max(p[2] for p in group),len(group)) for group in components(nodes)))
print("rows",len({z for x,y,z in nodes}),"longest",max(b-a+1 for a,b,n in runs))
# Report the central section separately from the village approaches.
core=set(range(start+64,end-63))
print("middle rows",len(core & {z for x,y,z in nodes}),"/",len(core),
      "missing",sorted(core-{z for x,y,z in nodes})[:22])
print("connected runs",[(a,b,n) for a,b,n in runs if b-a>=5])
