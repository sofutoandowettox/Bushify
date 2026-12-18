"""Validate a completed integrated-server run with -Dbushify.qa.caves=true."""
import re,sys
from pathlib import Path
log=Path(sys.argv[1]).read_text(encoding="utf-8",errors="replace")
for name in ("crystal_canyons","lichen_caves","pink_salt_caves"):
    assert f"CAVE_CHUNK galosphere:{name} actual=galosphere:{name}" in log,name
sample=next(l for l in log.splitlines() if "CAVE_SAMPLE" in l)
for name in ("yungscavebiomes:frosted_caves","yungscavebiomes:lost_caves",
             "regions_unexplored:bioshroom_caves","regions_unexplored:redstone_caves"):
    assert re.search(re.escape(name)+r"=[1-9]",sample),name
for key,active in {
    "smelting/silver_ingot_compat_galosphere":False,
    "blasting/silver_ingot_compat_galosphere":False,
    "splashing/galosphere/crushed_raw_silver":False,
    "crushing/compat/galosphere/lumiere":True,
    "crushing/compat/galosphere/allurite":True
}.items():
    assert f"GALOSPHERE_RECIPE {key} active={str(active).lower()}" in log,key
assert "Parsing error loading recipe create:smelting/silver_ingot_compat_galosphere" not in log
assert "Parsing error loading recipe create:blasting/silver_ingot_compat_galosphere" not in log
assert "Unable to load model: 'galosphere:item/shrine_key'" not in log
assert "Missing sound for event: galosphere:" not in log
assert "All dimensions are saved" in log
assert "Skipped Small Ships unload read: smallships-server.toml" in log
assert "Cannot call getFullPath() on non-file config null at path smallships-server.toml" not in log
assert "Uncaught exception in server thread" not in log
print("Verified cave selection, 3 generated Galosphere chunks, 5 Create recipes, resources and server shutdown")
