"""Topmost non-air blocks in the actual seed-25 QA save. No generated textures."""
import re,sys,zlib
from pathlib import Path
from chunk_data import read_chunk
import matplotlib
matplotlib.use('Agg')
import numpy as np
from matplotlib import pyplot as plt
from matplotlib.colors import ListedColormap
from matplotlib.patches import Patch

log,world,out=map(Path,sys.argv[1:4])
ox,oz=map(int,re.search(r'DOWNS_SITE x=(-?\d+) z=(-?\d+)',log.read_text(errors="ignore")).groups())
labels=["Луг","Живая изгородь","Камень","Тропа","Пшеница","Рапс","Разнотравье Bushify","Кроны","Вода","Прочее","Коттедж","Амбар","Яблони","Загон","Руины"]
colors=["#a2bb70","#254d34","#9d9787","#bc8d57","#e6b34e","#ffe260","#658e42","#467341","#6698ad","#b5b597","#43485d","#794428","#247660","#b36533","#74634f"]
def category(entry):
    b=entry[b"Name"]
    if b in [b"minecraft:air",b"minecraft:cave_air"]:return -1
    if b in [b"minecraft:deepslate_tile_stairs",b"minecraft:deepslate_tile_slab",b"minecraft:brick_slab"]:return 10
    if b in [b"minecraft:dark_oak_stairs"]:return 11
    if b in [b"bountifulfares:apple_leaves",b"bountifulfares:flowering_apple_leaves"]:return 12
    if b in [b"minecraft:oak_fence",b"minecraft:oak_fence_gate"]:return 13
    if b in [b"minecraft:cracked_stone_bricks",b"minecraft:mossy_stone_bricks"]:return 14
    if b.endswith(b"_leaves"):return 1 if entry.get(b"Properties",{}).get(b"persistent")==b"true" else 7
    if b in (b"minecraft:cobblestone",b"minecraft:mossy_cobblestone",b"minecraft:cobblestone_slab"):return 2
    if b in (b"minecraft:dirt_path",b"minecraft:coarse_dirt"):return 3
    if b==b"bushify:field_wheat":return 4
    if b==b"bushify:rapeseed":return 5
    if b.startswith(b"bushify:"):return 6
    if b==b"minecraft:water":return 8
    if b in (b"minecraft:grass_block",b"minecraft:short_grass",b"minecraft:tall_grass",b"minecraft:fern"):return 0
    return 9
left,right,north,south=(160,160,128,224) if "--wide" in sys.argv else (128,128,128,128)
grid=np.full((north+south,left+right),-1)
for x in range(ox-left,ox+right,16):
    for z in range(oz-north,oz+south,16):
        with (world/"region"/f"r.{x//512}.{z//512}.mca").open("rb") as f:
            f.seek(4*((x//16)%32+32*((z//16)%32)))
            f.seek(4096*int.from_bytes(f.read(3),"big"))
            size=int.from_bytes(f.read(4),"big")
            assert f.read(1)==bytes([2])
            c=read_chunk(zlib.decompress(f.read(size-1)))
        assert c[b"Status"]==b"minecraft:full"
        tile=grid[z-oz+north:z-oz+north+16,x-ox+left:x-ox+left+16]
        for s in sorted(c[b"sections"],key=lambda s:-s[b"Y"]):
            if (tile>=0).all():break
            st=s.get(b"block_states")
            if not st:continue
            pal=np.array([category(entry) for entry in st[b"palette"]])
            if len(pal)==1:
                if pal[0]>=0:tile[tile<0]=pal[0]
                continue
            bits=max(4,(len(pal)-1).bit_length())
            n=64//bits
            words=np.frombuffer(st[b"data"],dtype=">u8")
            idx=np.arange(4096,dtype=np.uint64)
            cells=pal[(words[idx//n]>>((idx%n)*bits))&((1<<bits)-1)].reshape(16,16,16)
            for layer in cells[::-1]:
                mask=(tile<0)&(layer>=0)
                tile[mask]=layer[mask]
assert grid.min()>=0 and np.sum(grid==1)>100
print(dict(zip(labels,np.bincount(grid.ravel(),minlength=len(labels)).tolist())))
fig,ax=plt.subplots(figsize=(8,8.8),facecolor="#fbf8ee")
ax.imshow(grid,cmap=ListedColormap(colors),vmin=0,vmax=len(labels)-1,interpolation="nearest",extent=(ox-left,ox+right,oz+south,oz-north))
ax.set_title("English Countryside    /    Homestead    /    Сид 25",pad=16,fontsize=15)
ax.set_xlabel("X");ax.set_ylabel("Z")
ax.legend(handles=[Patch(color=c,label=t) for c,t in zip(colors,labels)],loc="upper center",bbox_to_anchor=(.5,-.09),ncol=5,frameon=False,fontsize=8)
names={"cottage":"Коттедж","barn":"Амбар","pond":"Пруд","orchard":"Сад","pasture":"Выгон","ruin":"Руины"}
seen=set()
for k,x,z in re.findall(r"FARM_SITE (\w+) BlockPos\{x=(-?\d+), y=-?\d+, z=(-?\d+)",log.read_text(errors="ignore")):
    x,z=int(x),int(z)
    if k in seen or not ox-left<=x<ox+right or not oz-north<=z<oz+south:continue
    seen.add(k)
    ax.annotate(names[k],xy=(x,z),xytext=(24 if x<ox else -25,-22 if z<oz+80 else 22),
        textcoords="offset points",ha="center",fontsize=8,bbox=dict(boxstyle="round",fc="white",alpha=.92,ec="none"),
        arrowprops=dict(arrowstyle="-",color="#32352e"))
fig.subplots_adjust(left=.11,right=.97,top=.94,bottom=.18)
fig.savefig(out,dpi=130)
