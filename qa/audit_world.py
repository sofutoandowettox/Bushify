"""Count actual palette use and structure starts in fully generated overworld chunks."""
from collections import Counter
from pathlib import Path
import zlib,sys,json
from chunk_data import read_chunk

def counts(states):
    palette=states.get(b"palette",[])
    if not palette: return
    if len(palette)==1:
        yield palette[0][b"Name"].decode(),4096
        return
    bits=max(4,(len(palette)-1).bit_length())
    raw=states[b"data"]
    hist=Counter()
    for i in range(0,len(raw),8):
        word=int.from_bytes(raw[i:i+8],"big")
        for j in range(min(64//bits,4096-(i//8)*(64//bits))):
            hist[word & ((1<<bits)-1)]+=1
            word >>= bits
    assert sum(hist.values())==4096
    for i,n in hist.items(): yield palette[i][b"Name"].decode(),n

def audit(root):
    starts=Counter()
    blocks=Counter()
    biomes=set()
    chunks=0
    for file in sorted((root/"region").glob("*.mca")):
        with file.open("rb") as f:
            header=f.read(4096)
            for i in range(0,4096,4):
                sector=int.from_bytes(header[i:i+3],"big")
                if not sector: continue
                f.seek(sector*4096)
                length=int.from_bytes(f.read(4),"big")
                assert f.read(1)==b"\x02"
                chunk=read_chunk(zlib.decompress(f.read(length-1)))
                if chunk[b"Status"]!=b"minecraft:full": continue
                chunks+=1
                for name,obj in chunk[b"structures"][b"starts"].items():
                    if obj.get(b"id")!=b"INVALID": starts[name.decode()]+=1
                for section in chunk[b"sections"]:
                    biomes.update(k.decode() for k in section.get(b"biomes",{}).get(b"palette",[]))
                    states=section.get(b"block_states",{})
                    if not any(b"ore" in k[b"Name"] or k[b"Name"].startswith(b"bushify:") for k in states.get(b"palette",[])): continue
                    for k,n in counts(states):
                        if k.startswith("bushify:") or k.endswith("_ore"): blocks[k]+=n
    assert chunks>0
    return dict(chunks=chunks,structures=starts,biomes=sorted(biomes),blocks=blocks)
if __name__=="__main__":
    print(json.dumps(audit(Path(sys.argv[1])),indent=2))
