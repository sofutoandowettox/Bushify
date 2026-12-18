"""Inspect saved farm features and entities, using QA log only for coordinates."""
import re,sys
from collections import Counter
from pathlib import Path
from chunk_data import block,read_region
log,world=map(Path,sys.argv[1:3])
def read(layer,x,z):return read_region(world,layer,x,z)
counts=Counter()
for kind,x,y,z,face in re.findall(r'FARM_SITE (\w+) BlockPos\{x=(-?\d+), y=(-?\d+), z=(-?\d+)\} facing=(\w+)',log.read_text(errors='ignore')):
    x,y,z=map(int,(x,y,z))
    c=read("region",x,z)
    if c.get(b'Status')!=b'minecraft:full':continue
    entities=Counter(e[b'id'].decode() for e in read("entities",x,z).get(b'Entities',[]))
    blocks=Counter(block(c,a,b,d) for a in range(x-5,x+6) for b in range(y-3,y+11) for d in range(z-5,z+6))
    counts[kind]+=1
    print(kind,x,y,z,face,dict(entities))
    if kind=='cottage':
        assert blocks['spruce_door']==2 and blocks['bricks']==8 and blocks['furnace']==1
        assert blocks['deepslate_tile_stairs']>=80
    if kind=='barn':assert blocks['hay_block']>=5 and blocks['dark_oak_stairs']>=80
    if kind=='ruin':assert blocks['mossy_stone_bricks']+blocks['cracked_stone_bricks']>=3
    if kind=='pond':
        assert blocks['water']>=15 and blocks['lily_pad']>=1
        assert entities['naturalist:duck']>0
    if kind=='pasture':
        assert blocks['oak_fence_gate']==1 and blocks['oak_fence']>=23
        assert entities['minecraft:cow']+entities['minecraft:sheep']>=2
    if kind=='orchard':assert blocks['bountifulfares:apple_log']>=12
print(counts)
assert counts
if "--all" in sys.argv:
    assert {"pasture","cottage","barn","pond","orchard","ruin"}<=counts.keys()
