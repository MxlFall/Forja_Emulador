#!/system/bin/sh
# Test device only. Move the already verified 1.1.19 fixture as a unit.
# The old selection in MainActivity.xml must now point at a missing folder.
set -eu
[ "$(getprop ro.kernel.qemu)" = 1 ]
[ "$(getprop ro.build.version.sdk)" = 33 ]
cd /sdcard
src=Documents/.Forja
dest=.Forja
game='PC/Visual Novel/- Dados dos Jogos/Teste Persistência 113'
verify_fixture() {
    [ "$(cat "$1/storage149-original")" = external-original ]
    [ "$(cat "$1/$game/Saves/RenPy8/1.save")" = S1 ]
    [ "$(cat "$1/$game/Slots/RenPy8/forja-quick.save")" = Q1 ]
}
[ -d "$src" ] && [ ! -L "$src" ] || exit 1
[ ! -e "$dest" ] && [ ! -L "$dest" ] || exit 1
verify_fixture "$src"
mv "$src" "$dest"
[ ! -e "$src" ]
verify_fixture "$dest"
echo "PASS relocated 1.1.19 fixture with native save and quick slot"
