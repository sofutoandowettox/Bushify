"""Compare sampled OCEAN_FLOOR_WG on identical coordinates and scales."""
from pathlib import Path
import sys
import numpy as np
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.colors import LightSource, LinearSegmentedColormap

old_label,new_label=sys.argv[4:6] if len(sys.argv)>=6 else ("Bushify β6","Living Landscapes 2.1")
base,trial=[np.loadtxt(name,delimiter=",",skiprows=1) for name in sys.argv[1:3]]
assert base.shape==trial.shape==(128**2,3) and np.array_equal(base[:,:2],trial[:,:2])
x,z,h=(col.reshape(128,128) for col in base.T)
new=trial[:,2].reshape(128,128)
delta=new-h
assert np.any(delta),"No terrain change"
for name,grid in [("before",h),("after",new),("change",delta)]:
    print(name,np.quantile(grid,[0,.1,.5,.9,1]),"mean",round(grid.mean(),2))
print("abs>=5",round(np.mean(abs(delta)>=5)*100,1),"sea crossings",np.sum((h<63)!=(new<63)))
for op in (np.argmin,np.argmax):
    i=np.unravel_index(op(delta),h.shape)
    print("x,z",x[i],z[i],h[i],new[i])
profile=np.argmax(abs(delta).mean(axis=1))
fig=plt.figure(figsize=(12,7.6),facecolor="#f9f8f2")
gs=fig.add_gridspec(2,3,height_ratios=[2,1],wspace=.1,hspace=.38,left=.06,right=.97,bottom=.1,top=.88)
cmap=LinearSegmentedColormap.from_list("relief",["#557e99","#b9d1c6","#739657","#bdd17a","#e6d69d","#997654","#f1eee1"])
lo,hi=min(50,h.min(),new.min()),max(100,h.max(),new.max())
for j,(grid,title) in enumerate([(h,old_label),(new,new_label),(delta,"Изменение высоты, блоки")]):
    ax=fig.add_subplot(gs[0,j])
    if j<2:
        ax.imshow(LightSource(azdeg=305,altdeg=42).shade(grid,cmap,vmin=lo,vmax=hi,dx=4,dy=4,vert_exag=1.6,blend_mode="soft"))
        ax.axhline(profile,color="white",ls="--",lw=1)
    else:
        span=max(abs(delta).max(),1)
        im=ax.imshow(delta,cmap="BrBG_r",vmin=-span,vmax=span)
        fig.colorbar(im,ax=ax,orientation="horizontal",fraction=.05,pad=.03)
    ax.set_title(title,pad=10)
    ax.axis("off")
ax=fig.add_subplot(gs[1,:])
for grid,col,title in [(h,"#7f848a",old_label),(new,"#00664c",new_label)]:
    ax.plot(x[profile],grid[profile],color=col,lw=2,label=title)
ax.set(xlabel="X, блоки",ylabel="Высота Y",title=f"Профиль вдоль пунктира, Z = {int(z[profile,0])}")
ax.grid(alpha=.18)
ax.legend(ncol=2,fontsize=8)
fig.suptitle("Homestead   /   Сид 25   /   Высота грунта до размещения объектов   /   Шаг 4 блока",fontsize=15,y=.96)
fig.savefig(sys.argv[3],dpi=150)
