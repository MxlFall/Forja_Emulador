#!/usr/bin/env python3
"""Test upgrade runner orchestration with a fake adb, never a real device."""
import os
from pathlib import Path
import subprocess
import tempfile

SCRIPT=Path(__file__).resolve().with_name("upgrade113.sh")
ADB=r'''#!/usr/bin/env python3
import os,sys
from pathlib import Path
a=sys.argv[1:]
root=Path(os.environ["MOCK_ROOT"])
with (root/"calls").open("a") as f:f.write(" ".join(a)+"\n")
state=root/"version"
scenario=os.environ["MOCK_SCENARIO"]
if a==["shell","getprop","ro.kernel.qemu"]: print("0" if scenario=="real" else "1")
elif a[:3]==["shell","dumpsys","package"]: print("    versionName="+state.read_text().strip())
elif a[0]=="install":
    item=a[-1]
    if "androidTest" not in item:
        state.write_text("1.1.9" if "forja-upgrade-119" in item else "1.1.2" if "forja-upgrade-112" in item else "1.1.10")
elif a[0]=="uninstall":
    if a[-1]=="com.mxlfall.forjaemulador": state.write_text("")
elif a[:3]==["shell","am","instrument"]:
    print("INSTRUMENTATION_RESULT: forja_reinstall="+("FAIL" if scenario=="fail" and "upgrade119" in a else "PASS"))
    print("INSTRUMENTATION_CODE: -1")
elif a[:2]==["shell","cat"]: print("changed" if scenario=="marker" else "forja-legacy-119")
elif a[:3]==["shell","pm","grant"]: pass
elif a[0]=="shell" and "forja-upgrade-119-marker.txt" in a[-1]: pass
else: sys.exit(2)
'''
def trial(baseline,scenario,serial="emulator-5554"):
    with tempfile.TemporaryDirectory(prefix="forja-upgrade138-") as tmp:
        root=Path(tmp);sdk=root/"sdk";adb=sdk/"platform-tools/adb"
        adb.parent.mkdir(parents=True);adb.write_text(ADB);adb.chmod(0o700)
        (root/"app").mkdir();(root/"app/build.gradle").write_text("versionName '1.1.10'\n")
        (root/"version").write_text("1.1.10");(root/"calls").touch()
        env={**os.environ,"GITHUB_ACTIONS":"true","ANDROID_SERIAL":serial,
             "ANDROID_HOME":str(sdk),"RUNNER_TEMP":tmp,"MOCK_ROOT":tmp,"MOCK_SCENARIO":scenario}
        proc=subprocess.run(["bash",str(SCRIPT),"install",baseline],cwd=root,env=env,
                            capture_output=True,text=True,timeout=30)
        return proc,(root/"calls").read_text().splitlines()

old,calls=trial("112","ok")
assert old.returncode==0 and "PASS 1.1.2 to 1.1.10" in old.stdout,old.stdout+old.stderr
assert not any(c.startswith("uninstall ") for c in calls)
new,calls=trial("119","ok")
assert new.returncode==0 and "PASS 1.1.9 to 1.1.10" in new.stdout,new.stdout+new.stderr
assert "PASS legacy Forja marker preserved" in new.stdout
assert [c for c in calls if c.startswith("uninstall ")]==[
    "uninstall com.mxlfall.forjaemulador.test","uninstall com.mxlfall.forjaemulador"]
assert any("Forja-v1.1.9-debug-UNIVERSAL.apk" in c for c in calls)
assert any("install -r -t" in c for c in calls)
assert any("reinstall112 upgrade119" in c for c in calls)
for scenario in ("marker","fail","real"):
    result,calls=trial("119",scenario)
    assert result.returncode!=0,scenario
    if scenario=="real": assert not any(c.startswith(("install ","uninstall ")) for c in calls)
result,calls=trial("119","ok","not-ci")
assert result.returncode!=0 and not calls
result,calls=trial("bad","ok")
assert result.returncode!=0 and not calls
print("Upgrade runner mock: historical and current baseline, disposable-device guard, marker and test failures OK")
