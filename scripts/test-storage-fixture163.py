"""Exercise the Android 13 test setup on a disposable directory."""
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

base=Path(__file__).resolve().parent
route=(base/'storage-route149.sh').read_text()
steps=['forja_reinstall 1119-seed','> /sdcard/Documents/.Forja/storage149-original',
       'install -r -t "$FORJA_DEBUG_APK"','forja_reinstall 1119-upgrade',
       'sh -s < scripts/relocate-fixture163.sh','-e storageRoute149 true']
positions=[route.index(s) for s in steps]
assert positions==sorted(positions)
script=(base/'relocate-fixture163.sh').read_text()
assert script.count('cd /sdcard\n')==1
script=script.replace('cd /sdcard\n','cd "$1"\n')
for scenario in ('ok','physical','second','damaged','missing','wrong-sdk'):
    with TemporaryDirectory() as tmp:
        root=Path(tmp)
        old=root/'Documents/.Forja'
        target=root/'.Forja'
        key='PC/Visual Novel/- Dados dos Jogos/Teste Persistência 113/'
        files={'storage149-original':b'external-original',key+'Saves/RenPy8/1.save':b'S1',
               key+'Slots/RenPy8/forja-quick.save':b'Q1',key+'Capas/1x1.png':b'cover'}
        if scenario=='damaged':files[key+'Saves/RenPy8/1.save']=b'broken'
        if scenario=='missing':del files['storage149-original']
        for name,value in files.items():
            file=old/name
            file.parent.mkdir(parents=True,exist_ok=True)
            file.write_bytes(value)
        if scenario=='second':
            target.mkdir()
            (target/'keep').write_bytes(b'existing')
        mock='getprop(){ case "$1" in ro.kernel.qemu) echo %s;; ro.build.version.sdk) echo %s;; esac; }\n'%(
            0 if scenario=='physical' else 1,29 if scenario=='wrong-sdk' else 33)
        result=subprocess.run(['sh','-s','--',tmp],input=mock+script,text=True,capture_output=True)
        assert (result.returncode==0)==(scenario=='ok'), (scenario,result.stderr)
        assert old.exists()==(scenario!='ok')
        if scenario=='second':assert (target/'keep').read_bytes()==b'existing'
        for name,value in files.items():
            assert ((target if scenario=='ok' else old)/name).read_bytes()==value
print('PASS 1.1.19 fixture relocation, preservation and refusal of unsafe or invalid setup')
