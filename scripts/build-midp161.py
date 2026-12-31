"""Compile the original MIDlet against Forja's API. Only the test APK gets this JAR."""
from pathlib import Path
from tempfile import TemporaryDirectory
import subprocess, sys, zipfile

if len(sys.argv)!=3:
    raise SystemExit("build-midp161.py classes-dir output.jar")
classes,output=map(Path,sys.argv[1:])
if not (classes/'javax/microedition/midlet/MIDlet.class').is_file():
    raise SystemExit('MIDlet API missing')
output.parent.mkdir(parents=True,exist_ok=True)
with TemporaryDirectory() as work:
    subprocess.run(['javac','--release','8','-encoding','UTF-8','-cp',str(classes),'-d',work,'runtime/j2me/tests/Probe161.java'],check=True)
    with zipfile.ZipFile(output,'w',compression=zipfile.ZIP_DEFLATED) as archive:
        archive.writestr('META-INF/MANIFEST.MF',"""Manifest-Version: 1.0
MIDlet-1: Probe161,,Probe161
MIDlet-Name: Probe161
MIDlet-Vendor: Forja
MIDlet-Version: 1.0.0
MicroEdition-Profile: MIDP-2.0
MicroEdition-Configuration: CLDC-1.1

""")
        archive.writestr('probe.bin',bytes([42]))
        for path in sorted(Path(work).glob('Probe161*.class')):
            archive.write(path,path.name)
