"""Compare structure and ore placement in shared, fully saved overworld chunks."""
from pathlib import Path
import zlib,sys,json
from audit_world import counts
from chunk_data import read_chunk

def snapshot(root):
    chunks={}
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
                starts={key.decode() for key,obj in chunk[b"structures"][b"starts"].items() if obj.get(b"id")!=b"INVALID"}
                ores={}
                biomes=[]
                for section in chunk[b"sections"]:
                    biomes.append(section.get(b"biomes"))
                    states=section.get(b"block_states",{})
                    if not any(k[b"Name"].endswith(b"_ore") for k in states.get(b"palette",[])): continue
                    for k,n in counts(states):
                        if k.endswith("_ore"): ores[k]=ores.get(k,0)+n
                chunks[chunk[b"xPos"],chunk[b"zPos"]]=(starts,ores,biomes)
    return chunks

if __name__=="__main__":
    base=snapshot(Path(sys.argv[1]))
    for folder in sys.argv[2:]:
        other=snapshot(Path(folder))
        shared=base.keys() & other.keys()
        assert shared
        print(Path(folder).name,len(shared),"common chunks")
        for idx,key in enumerate(["structure starts","ore counts","biome storage"]):
            print(key,sum(base[c][idx]!=other[c][idx] for c in shared),"different chunks")
        for snap in [base,other]:
            print(sorted((c,k) for c in shared for k in snap[c][0]))
            print("mod ore blocks",sum(n for c in shared for k,n in snap[c][1].items() if not k.startswith("minecraft:")))
