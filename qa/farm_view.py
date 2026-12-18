"""Isometric survey of farm blocks in the probe save (symbolic colours, no textures)."""
from pathlib import Path
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt
from matplotlib.patches import Polygon
from matplotlib.colors import to_rgb
import sys
from verify_farms import read,block,re,log
palette={"grass_block":"#92ae62","stone_bricks":"#c6c1af","tuff_bricks":"#8a887b",
 "glass":"#75a5b0","bricks":"#b16c51","brick_slab":"#b16c51","spruce_planks":"#a77b51",
 "spruce_door":"#754a33","dark_oak_planks":"#654631","packed_mud":"#ab875b",
 "stripped_dark_oak_log":"#544232","deepslate_tile_stairs":"#525267",
 "deepslate_tile_slab":"#656579","cobblestone":"#999588","coarse_dirt":"#a4885b",
 "dark_oak_stairs":"#694835","hay_block":"#efbd45","dirt_path":"#baa365"}
def prism(ax,x,y,z,h,name,width=1,depth=1):
    def p(i,j,k):return (x+i-.66*(z+j),y+k+.32*(x+i)+.47*(z+j))
    color=to_rgb(palette.get(name,"#9c8b74"))
    for factor,points in [
        (.72,[p(0,0,0),p(0,depth,0),p(0,depth,h),p(0,0,h)]),
        (.93,[p(0,0,0),p(width,0,0),p(width,0,h),p(0,0,h)]),
        (1.13,[p(0,0,h),p(width,0,h),p(width,depth,h),p(0,depth,h)])]:
        ax.add_patch(Polygon(points,facecolor=[min(1,a*factor) for a in color],edgecolor="#2a251e44",linewidth=.4))
fig,axes=plt.subplots(1,2,figsize=(11,5),facecolor="#fbf8ee")
for k,ax in zip(["cottage","barn"],axes):
    match=re.search(r"FARM_SITE "+k+r" BlockPos\{x=(-?\d+), y=(-?\d+), z=(-?\d+)\} facing=(\w+)",log.read_text(errors='ignore'))
    if not match:continue
    x,y,z=map(int,match.groups()[:3])
    fx,fz={"east":(1,0),"west":(-1,0),"south":(0,1),"north":(0,-1)}[match[4]]
    c=read("region",x,z)
    for h in range(11):
        for u in range(5,-6,-1):
            for v in range(-5,6):
                b=block(c,x+u*fz+v*fx,y+h,z-u*fx+v*fz)
                if h==0 and b not in palette:b="grass_block"
                if b in ("air","short_grass","tall_grass"):continue
                if b.endswith("_stairs") and h>=4:
                    prism(ax,u,h,-v,.5,b)
                    prism(ax,u,h+.5,-v+(.5 if v>0 else 0),.5,b,depth=.5)
                else:prism(ax,u,h,-v,.5 if b.endswith("_slab") else 1,b)
    ax.set_xlim(-9.8,10);ax.set_ylim(-4.3,14)
    ax.set_aspect("equal");ax.axis("off")
    ax.set_title(("Коттедж" if k=="cottage" else "Амбар")+f"    /    X {x}   Z {z}",fontsize=12)
fig.suptitle("Bushify   /   Схема по блокам сохранения, сид 25",fontsize=15)
fig.subplots_adjust(left=.01,right=.99,top=.82,bottom=.02,wspace=.02)
fig.savefig(sys.argv[3],dpi=120)
