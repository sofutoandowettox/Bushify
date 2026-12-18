"""Compare the same QA forest with both new options off and on."""
import sys,re
from pathlib import Path
from collections import Counter
import numpy as np
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.colors import ListedColormap
from chunk_data import read_region,block

def survey(folder,label):
    root=Path(folder)
    log=(root/(label+".log")).read_text(errors="ignore")
    assert "All dimensions are saved" in log
    world=max((root/"saves").glob("Bushify*"),key=lambda w:w.name)
    ox,oz=map(int,re.search(r"FOREST_SITE x=(-?\d+) z=(-?\d+)",log).groups())
    areas,counts,trunks=[np.array(list(map(int,g.split(", ")))) for g in re.search(
        r"FOREST_RESULT area=\[(.*?)\] covered=\[(.*?)\] trunks=\[(.*?)\]",log).groups()]
    ages=Counter()
    trees={}
    for age,x,y,z,h in re.findall(r"STAND_TREE age=(\w+) root=BlockPos\{x=(-?\d+), y=(-?\d+), z=(-?\d+)\} height=(\d+)",log):
        x,y,z,h=map(int,(x,y,z,h))
        if ox-112<=x<ox+112 and oz-112<=z<oz+112:
            trees.setdefault((x//16,z//16),[]).append((age,x,y,z,h))
    img=np.zeros((224,224),dtype=int)
    for x in range(ox-112,ox+112,16):
        for z in range(oz-112,oz+112,16):
            c=read_region(world,"region",x,z)
            assert c[b"Status"]==b"minecraft:full"
            for age,a,b,d,h in trees.get((x//16,z//16),[]):
                assert all(block(c,a,b+i,d).endswith("_log") for i in range(h)),(age,a,b,d,h)
                assert block(c,a,b+h,d).endswith("_leaves"),(age,a,b,d)
                ages[age]+=1
            tile=img[z-oz+112:z-oz+128,x-ox+112:x-ox+128]
            for s in sorted(c[b"sections"],key=lambda s:-s[b"Y"]):
                if s[b"Y"]<2:break
                st=s.get(b"block_states")
                if not st:continue
                pal=np.array([int(t[b"Name"].endswith(b"_leaves")) for t in st[b"palette"]])
                if not pal.any():continue
                if len(pal)==1:tile[:]=1;continue
                bits=max(4,(len(pal)-1).bit_length())
                n=64//bits
                words=np.frombuffer(st[b"data"],dtype=">u8")
                idx=np.arange(4096,dtype=np.uint64)
                tile|=pal[(words[idx//n]>>((idx%n)*bits))&((1<<bits)-1)].reshape(16,16,16).max(axis=0)
    print(label,ox,oz,ages,counts/areas,trunks)
    return ox,oz,img,counts/areas,ages

if __name__=="__main__":
    if len(sys.argv)==3:
        survey(*sys.argv[1:])
        sys.exit()
    a=survey("build/forest-control","control")
    b=survey("build/mountain-min","trees")
    assert a[:2]==b[:2] and len(b[4])==3 and not a[4]
    assert b[3][2]<b[3][1]<b[3][0] and b[3][2]<a[3][2]
    fig,axes=plt.subplots(1,2,figsize=(10,5.9),facecolor="#fbf8ee")
    fig.subplots_adjust(left=.035,right=.965,wspace=.045,top=.81,bottom=.07)
    fig.text(.035,.917,"Living Landscapes    /    Лесной полог",fontsize=18,color="#1e4231",weight="bold")
    fig.text(.035,.855,f"Сид 25    ·    Центр X {a[0]}   Z {a[1]}    ·    224 × 224 блока    ·    Тёмным отмечена листва",fontsize=11,color="#3d5247")
    for ax,data,title in zip(axes,[a,b],["Оба параметра выключены","Поляны и разновозрастные деревья"]):
        ax.imshow(data[2],interpolation="nearest",cmap=ListedColormap(["#d5e0a6","#235a42"]))
        ax.set_title(title,fontsize=12,color="#1e4231")
        ax.axis("off")
    fig.savefig("build/Forest.png",dpi=124)
