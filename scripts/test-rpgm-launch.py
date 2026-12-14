#!/usr/bin/env python3
"""Compile and execute the real RPG Maker launch test in a fresh class directory."""
from pathlib import Path
import subprocess
import tempfile
import shutil
import os

root=Path(__file__).resolve().parent.parent
sources=[
    root/"app/src/main/java/com/mxlfall/forja/PcGameValidator.java",
    root/"app/src/main/java/com/mxlfall/forjaemulador/RpgLaunchSource113.java",
    root/"scripts/RpgLaunchSource113Test.java",
]
env=os.environ.copy()
for name in ("JDK_JAVAC_OPTIONS","JDK_JAVA_OPTIONS","JAVA_TOOL_OPTIONS","_JAVA_OPTIONS","CLASSPATH"):
    env.pop(name,None)
java_home=Path(env["JAVA_HOME"])/"bin" if env.get("JAVA_HOME") else Path(shutil.which("javac")).resolve().parent
javac=str(java_home/"javac")
java=str(java_home/"java")
subprocess.run([javac,"-version"],check=True,env=env)
for source in sources:
    if not source.is_file() or not source.stat().st_size:
        raise SystemExit("Missing source: "+str(source))
with tempfile.TemporaryDirectory(prefix="forja-rpgm-launch-") as tmp:
    output=Path(tmp).resolve()
    subprocess.run([javac,"--release","17","-proc:none","-encoding","UTF-8","-d",str(output),*map(str,sources)],check=True,env=env,cwd=root)
    generated=sorted(p.relative_to(output).as_posix() for p in output.rglob("*.class"))
    print("Generated classes:",generated,flush=True)
    for name in ("com/mxlfall/forja/PcGameValidator.class","com/mxlfall/forjaemulador/RpgLaunchSource113.class","com/mxlfall/forjaemulador/RpgLaunchSource113Test.class"):
        if name not in generated or not (output/name).stat().st_size:
            raise SystemExit("javac returned successfully but did not produce "+name)
    subprocess.run([java,"-ea","-cp",str(output),"com.mxlfall.forjaemulador.RpgLaunchSource113Test"],check=True,env=env,cwd=root)
