#!/usr/bin/env bash
# From repository root, with JDK 17+, ECJ 3.37.0 and a clean FreeJ2ME-Plus checkout.
set -euo pipefail
src=$(realpath "${1:?TASEmulators/freej2me-plus checkout}")
ecj=$(realpath "${2:?ecj-3.37.0.jar}")
test "$(git -C "$src" rev-parse HEAD)" = c9bfe27959ddffad14b4385ca8d02f2b0ba41c7a
test -z "$(git -C "$src" status --porcelain --ignored -- src resources)"
echo "cde026ff966b48b5e5f148b6f041ceff3cf4f85cf75155f4ec0f40e4ee14b545  $ecj" | sha256sum -c -
d=$(mktemp -d)
trap 'rm -rf -- "$d"' EXIT
mkdir -p "$d/jmeclasses" "$d/suite/classes"
(cd "$src" && find src -name '*.java' ! -path 'src/libretro/*' > "$d/javafiles" &&
    javac -encoding UTF-8 --release 8 -d "$d/jmeclasses" @"$d/javafiles")
java -jar "$ecj" -source 1.4 -target 1.4 -cp "$d/jmeclasses" -d "$d/suite/classes" runtime/j2me/tests/Probe158.java
javac --release 8 -cp "$d/jmeclasses" -d "$d/suite" runtime/j2me/tests/Host158.java
cd "$d/suite"
python3 - <<'PY'
from pathlib import Path
import zipfile
mf="""Manifest-Version: 1.0
MIDlet-1: Probe158,,Probe158
MIDlet-Name: Probe158
MIDlet-Vendor: Forja
MIDlet-Version: 1.0.0
MicroEdition-Profile: MIDP-2.0
MicroEdition-Configuration: CLDC-1.1
"""
with zipfile.ZipFile('Probe158.jar','w') as jar:
 jar.writestr('META-INF/MANIFEST.MF',mf.replace('\n','\r\n')+'\r\n')
 for item in Path('classes').glob('*.class'):jar.write(item,item.name)
Path('Probe158.jad').write_text(mf+'MIDlet-Jar-URL: Probe158.jar\nMIDlet-Jar-Size: '+str(Path('Probe158.jar').stat().st_size)+'\n')
PY
previous=0
for type in jar jad; do
    log="$d/$type.log"
    timeout 15 java -Dfile.encoding=ISO_8859_1 -Djava.awt.headless=true \
        -cp ".:$d/jmeclasses:$src/resources" Host158 "$type" >"$log" 2>&1 || { cat "$log"; exit 1; }
    cat "$log"
    grep -Fxq "RMS previous=$previous value=42" "$log"
    grep -Fxq 'KEY 53' "$log"
    if [ "$type" = jar ]; then grep -Eq '^PAINT 240x3[0-9]{2}$' "$log"
    else grep -Eq '^PAINT 320x2[0-9]{2}$' "$log"; fi
    previous=1
done
find .Forja/Celular -type f -size +0c | grep .
