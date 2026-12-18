"""Cross section and lake bathymetry from a Bushify solo QA save (seed 25)."""
from pathlib import Path
import sys
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.patches import Rectangle
from chunk_data import read_region,block

world=Path(sys.argv[1])
ink="#1b3741"
paper="#faf9f2"
colors={"stone":"#777f7e","granite":"#b27f6c","andesite":"#97a3a2","diorite":"#c7c8bf",
        "gravel":"#b7a792","dirt":"#9d785c","grass_block":"#76965d","ice":"#9cdbec",
        "snow":"#ffffff","snow_block":"#ffffff","tuff":"#586764","water":"#0086c0","air":"#e4f0ef"}
fig=plt.figure(figsize=(9,6.6),facecolor=paper)
ax=fig.add_axes([.09,.12,.43,.70])
lake=fig.add_axes([.59,.24,.36,.51])
def title(x,y,t,size,weight="normal"):
    fig.text(x,y,t,fontsize=size,weight=weight,color=ink)
title(.06,.918,"Bushify    /    Горные воды",19,"bold")
title(.06,.872,"Сид 25    ·    NeoForge без дополнений    ·    По блокам сохранения",10)
c=read_region(world,"region",82,-54)
assert c[b"Status"]==b"minecraft:full"
for x in range(80,96):
    for y in range(76,124):
        name=block(c,x,y,-54)
        col=colors.get(name,"#788369")
        ax.add_patch(Rectangle((x-.5,y-.5),1,1,facecolor=col,edgecolor=col if name=="air" else "#ffffff26",lw=.4))
ax.set(xlim=(79.5,95.5),ylim=(75.5,123.5),xticks=[82,86,90,93],yticks=[79,89,99,109,119])
ax.tick_params(colors=ink,length=0,pad=6,labelsize=9)
for spine in ax.spines.values():spine.set_visible(False)
ax.text(94.6,115,"40 м",ha="right",color=ink,weight="bold",fontsize=17)
ax.text(94.6,112.5,"перепад",ha="right",color=ink)
title(.09,.043,"Разрез вдоль X    /    Z −54",10)
title(.59,.78,"Озеро в ложбине",14,"bold")
c=read_region(world,"region",166,-2698)
assert c[b"Status"]==b"minecraft:full"
depths=[]
for x in range(160,173):
    for z in range(-2704,-2691):
        depth=sum(block(c,x,y,z) in {"water","ice"} for y in range(77,80))
        if depth:depths.append(depth)
        col=["#bfce99","#77c9d6","#309ac1","#186699"][depth]
        lake.add_patch(Rectangle((x,z),1,1,facecolor=col,edgecolor="#ffffff50",lw=.6))
print("Water area",len(depths),"depth",max(depths),"volume",sum(depths))
assert 45<=len(depths)<=49 and max(depths)==3
lake.set(xlim=(160,173),ylim=(-2691,-2704),aspect="equal")
lake.axis("off")
title(.59,.197,f"{len(depths)} м²    /    глубина до 3 м",12,"bold")
title(.59,.148,"X 166    Y 79    Z −2698",10)
title(.59,.043,"Глубокие места отмечены тёмно-синим",9)
fig.savefig(sys.argv[2],dpi=125)
