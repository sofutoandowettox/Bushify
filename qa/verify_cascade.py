"""Read the actual water states in a saved QA world after the fluid ticks."""
from pathlib import Path
import sys,re,zlib
from chunk_data import read_chunk,read_region,block
log=Path(sys.argv[1]).read_text(errors="ignore")
world=Path(sys.argv[2])
if "--solo" in sys.argv or "--homestead" in sys.argv:
    expected="true" if "--homestead" in sys.argv else "false"
    assert f"MODULE_RESULT cutting={expected} corn={expected}" in log
    assert f"Living Landscapes adapter={expected}" in log
    assert "All dimensions are saved" in log
line=next(l for l in log.splitlines() if "FLOW_RESULT" in l)
print(line.split("FLOW_RESULT")[-1])
assert "wet="+re.search(r"length=(\d+)",line)[1]+" spill=0" in line and "ticks=180" in line
def verify(line):
    x,y,z,px,py,pz=map(int,re.findall(r"[xyz]=(-?[0-9]+)",line))
    length=abs(x-px)+abs(z-pz)
    assert length in (7,9,11) and y-py>=4
    assert (x//16,z//16)==(px//16,pz//16)
    with (world/"region"/f"r.{x//512}.{z//512}.mca").open("rb") as f:
        f.seek(4*((x//16)%32+32*((z//16)%32)))
        off=int.from_bytes(f.read(3),"big")
        if not off:
            assert "FLOW_RESULT" not in line
            return
        f.seek(4096*off)
        n=int.from_bytes(f.read(4),"big")
        assert f.read(1)==bytes([2])
        c=read_chunk(zlib.decompress(f.read(n-1)))
    if c[b"Status"]!=b"minecraft:full":
        assert "FLOW_RESULT" not in line
        return
    sections={s[b"Y"]:s[b"block_states"] for s in c[b"sections"] if b"block_states" in s}
    def water(a,b,d):
        st=sections[b//16]
        palette=st[b"palette"]
        bits=max(4,(len(palette)-1).bit_length())
        i=a%16+d%16*16+b%16*256
        n=64//bits
        k=i//n*8
        word=int.from_bytes(st.get(b"data",b"")[k:k+8],"big")
        state=palette[(word>>(bits*(i%n)))&((1<<bits)-1)]
        if state[b"Name"]==b"minecraft:ice":return -1
        if state[b"Name"]==b"minecraft:water":return int(state[b"Properties"][b"level"])
        return None

    dx,dz=(px-x)//length,(pz-z)//length
    width=int(re.search(r"width=(\d+)",line)[1])
    for lane in range(width):
        cells={(i,h):water(x+i*dx-lane*dz,h,z+i*dz+lane*dx) for h in range(py,y+1) for i in range(length+1)}
        wet={q for q,s in cells.items() if s is not None}
        seen={(0,y)}
        todo=list(seen)
        for i,h in todo:
            for q in [(i+1,h),(i,h-1)]:
                if q in wet and q not in seen:
                    seen.add(q)
                    todo.append(q)
        assert cells[0,y]==0, ("source",x,y,z,cells[0,y])
        if -1 in cells.values():
            print("Ice in basin at",px,py,pz)
            assert all(i>=length-1 for (i,h),s in cells.items() if s==-1)
        assert cells[length,py] in (0,-1)
        assert (length,py) in seen and any(cells[q]>=8 for q in seen)
        print("Connected spring and pool, vertical drop",y-py,"falling blocks",sum(cells[q]>=8 for q in seen))

    return True

verify(line)
positions=[]
checked=0
for entry in sorted(set(s.split("CASCADE head=")[-1] for s in log.splitlines() if "CASCADE head=" in s)):
    pos=tuple(map(int,re.findall(r"[xyz]=(-?[0-9]+)",entry)))
    assert all(max(abs(pos[0]//16-x//16),abs(pos[2]//16-z//16))>1 for x,y,z in positions)
    positions.append(pos[:3])
    if verify(entry):checked+=1
assert positions and checked
print("Spacing checked for",len(positions),"cascades")

print("Full channels checked",checked)
for t in log.splitlines():
    if "TARN center=" not in t and "CRAG crest=" not in t:continue
    x,y,z=map(int,re.findall(r"[xyz]=(-?[0-9]+)",t))
    chunk=read_region(world,"region",x,z)
    if chunk.get(b"Status")!=b"minecraft:full":continue
    if "TARN center=" in t:
        area=sum(block(chunk,x+i,y,z+j) in {"ice","water"} for i in range(-5,6) for j in range(-5,6))
        assert area>=30 and block(chunk,x,y-3,z)=="clay", (x,y,z,area)
        print("Saved lake",x,y,z,area)
    else:
        # Later surface features can cover the crest. Inspect the rock body around it.
        stones=sum(block(chunk,x+i,y+j,z+k) in {"stone","andesite","granite","tuff"}
                   for i in range(-2,3) for j in range(-2,3) for k in range(-2,3))
        assert stones>=8,(x,y,z,stones)
