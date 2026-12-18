"""Standalone, optional fix for the exact Small Ships version tested in Homestead."""
from pathlib import Path
import os,json,subprocess,zipfile
os.chdir(Path(__file__).resolve().parent)
lib=Path(os.environ["APPDATA"])/"PrismLauncher/libraries"
cp=os.pathsep.join(str(p) for pattern in [
    "net/neoforged/mergetool/2.0.3/*-api.jar",
    "net/fabricmc/sponge-mixin/0.15.2*/*.jar",
    "net/neoforged/fancymodloader/loader/4.0.45/*.jar",
    "net/neoforged/bus/8.0.5/*.jar"] for p in lib.glob(pattern))
classes=Path("build/compat")
classes.mkdir(parents=True,exist_ok=True)
subprocess.run(["javac","--release","21","-proc:none","-cp",cp,"-d",str(classes),
                *map(str,Path("compat").glob("*.java"))],check=True)
with zipfile.ZipFile("build/bushify-smallships-compat-1.0.0.jar","w",zipfile.ZIP_DEFLATED) as jar:
    for f in classes.rglob("*.class"): jar.write(f,f.relative_to(classes).as_posix())
    jar.writestr("META-INF/neoforge.mods.toml",'''modLoader="javafml"
loaderVersion="[4,5)"
license="All Rights Reserved"
[[mods]]
modId="bushify_smallships_compat"
displayName="Bushify - Small Ships Config Unload Fix"
version="1.0.0"
[[mixins]]
config="bushify_smallships.mixins.json"
[[dependencies.bushify_smallships_compat]]
modId="smallships"
type="required"
versionRange="[2.0.2]"
[[dependencies.bushify_smallships_compat]]
modId="minecraft"
type="required"
versionRange="[1.21.1]"
''')
    jar.writestr("bushify_smallships.mixins.json",json.dumps(dict(required=True,minVersion="0.8",
        package="bushifycompat.mixin",compatibilityLevel="JAVA_21",mixins=["SmallShipsUnload"])))
