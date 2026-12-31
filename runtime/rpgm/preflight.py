#!/usr/bin/env python3
"""Validate the actual modern RPGM staging on approved assets before native builds."""
from pathlib import Path
import importlib.util
import json
import re
import sys
import subprocess
import tempfile
import xml.etree.ElementTree as ET
import zipfile

sys.dont_write_bytecode=True
HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[1]
def load(name,path):
    spec=importlib.util.spec_from_file_location(name,path)
    mod=importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod
vn=load("vn_port",ROOT/"runtime/vn/port_controls.py")
rpg=load("rpg_port",HERE/"stage-integrated.py")
ns="{http://schemas.android.com/apk/res/android}"
subprocess.run([sys.executable,"-B",str(ROOT/"scripts/test-retro-control-contract133.py")],check=True)
with tempfile.TemporaryDirectory(prefix="forja-rpgm-preflight-") as tmp:
    out=Path(tmp)
    # Exercise the actual RAPT Java staging before costly SDK preparation.
    rapt=out/"rapt/src/main/java/org/renpy/android/PythonSDLActivity.java"
    rapt.parent.mkdir(parents=True)
    vn.stage_java(rapt)
    helper=out/"rapt/src/main/java/com/mxlfall/forjaemulador/ForjaDiagnostics116.java"
    assert helper.read_bytes()==(ROOT/"runtime/vn/shared-java/com/mxlfall/forjaemulador/ForjaDiagnostics116.java").read_bytes()
    assert "ForjaDiagnostics116.show" in rapt.with_name("ForjaEdgeControls.java").read_text(encoding="utf-8")
    shared=helper.parent.parent/"forja"
    overlay=(shared/"ForjaEngineOverlay.java").read_text(encoding="utf-8")
    assert 'returnLauncherEdit107("cursor.model"' in overlay
    assert '02_cursores/modelo_' in overlay
    binding=overlay[overlay.index('final String source="native-combo:'):overlay.index('public void clearGamepad()')]
    assert "comboInput.replace(" in binding and "comboInput.release(" in binding
    assert "performClick(" not in binding, "Release must not dispatch a second VN action"
    assert "advance129.toggle()" in binding and "stopAdvance129()" in binding
    assert 'e.findPointerIndex(owner132[0])' in binding and 'e.getPointerId(index)==owner132[0]' in binding
    assert 'release132.run();' in binding and 'public void onViewDetachedFromWindow(View v)' in binding
    native_menu=(shared/"ForjaPanels.java").read_text(encoding="utf-8")
    assert 'if(callbacks[n]==null){' in native_menu and 'row.addView(new Space(c)' in native_menu
    physical=(shared/"ForjaGamepad.java").read_text(encoding="utf-8")
    cancel=physical[physical.index('if(event.getAction()==KeyEvent.ACTION_UP&&event.isCanceled())'):physical.index('        if(!gameplay)timed.cancelAll();')]
    assert 'timed.cancel(id);state.release(id);pendingLaunchers.remove(id);return true;' in cancel
    assert 'analogOwner132==id' in physical and 'analogRelease132(event.getDeviceId())' in physical
    edge=rapt.with_name("ForjaEdgeControls.java").read_text(encoding="utf-8")
    assert 'initialEntry130();' in edge and 'opened=true;mode="load"' in edge
    assert 'host.getIntent().removeExtra("forja_entry130")' in edge and 'closeAndSend("restart_game")' in edge

    art_hash=vn.stage_art(out)
    assert len(art_hash)==64
    (out/"AndroidManifest.xml").write_text('<manifest xmlns:android="http://schemas.android.com/apk/res/android"><application><activity android:name="org.renpy.android.PythonSDLActivity" android:exported="false"/></application></manifest>',encoding="utf-8")
    rpg.stage(out,None)
    rpg.stage_classic_java(out)
    classic=(out/"rpgm-java/com/hatkid/mkxpz/MainActivity.java").read_text(encoding="utf-8")
    router=(out/"rpgm-java/com/mxlfall/forja/RpgLabLaunch.java").read_text(encoding="utf-8")
    classic_controls=(out/"rpgm-java/com/hatkid/mkxpz/ForjaRpgSharedControls.java").read_text(encoding="utf-8")
    assert "RpgLabLaunch.prepare(this,i)" in classic and "resumeNativeThread()" in classic
    assert "com.forja.rgss.sdl.SDLActivity" in classic
    assert "ForjaRpgSharedControls" in classic and "RpgClassicSlotsPanel.open" in classic
    assert "ForjaRpgSaves.install(" in router and "RpgClassicPerformance.apply(" in router
    assert "ForjaTranslations." in router and "ForjaRpgTranslations.install" in router
    assert "dir==null||!dir.isDirectory()" in classic_controls
    assert 'catch(IOException|RuntimeException e)' in classic_controls
    assert 'Falha ao salvar a captura.' in classic_controls and 'Tela do jogo ainda indisponível para captura.' in classic_controls
    assert 'fixture?ForjaFolders.dir(c.getFilesDir(),"forja-smoke-captures")' in router
    assert "ForjaFolders.capture((android.app.Activity)c)" in router
    assert "ForjaDiagnostics116.install" in classic and "Copiar diagnóstico" in classic_controls
    assert "RpgSettings116.classic" in (out/"rpgm-java/com/mxlfall/forja/RpgClassicPerformance.java").read_text(encoding="utf-8")
    assets=out/"assets"
    java=out/"rpgm-java/com/mxlfall/forja"
    modern=(java/"RpgModernActivity.java").read_text(encoding="utf-8")
    assert 'preferredCursorModel' in modern and 'cursor.model' in modern
    assert '02_cursores/modelo_' in modern
    assert 'forja_control_edits107' in modern and 'returnLayoutEdits107' in modern
    assert 'chooseCursorModel' in modern and 'returnLauncherEdit107("cursor.model"' in modern
    assert 'returnLauncherEdit107("controls.color"' in modern and 'returnLauncherEdit107("joystick.model"' in modern
    assert 'forja_control_edits107' in overlay and 'returnLayoutEdits107' in overlay
    assert 'returnPendingEdits107' in modern and 'returnPendingEdits107' in overlay
    assert 'returnPendingEdits107(com.mxlfall.forjaemulador.MainActivity.RESULT_RESTART_RPG)' in modern
    assert 'editor.returnPendingEdits107(com.mxlfall.forjaemulador.MainActivity.RESULT_RESTART_RPG)' in classic_controls
    for adapter in (modern,classic_controls,rapt.with_name("ForjaEdgeControls.java").read_text(encoding="utf-8")):
        for tool in ("sound","speed","translate"):
            assert 'case "'+tool+'":' in adapter
    for adapter in (modern,overlay):
        assert ".saveLayout(" in adapter and ".singleCommand(" in adapter
    assert all("RpgSettings116.applyOrientation(this)" in activity for activity in (modern,classic))
    assert "RpgSettings116.controls" in modern and "RpgSettings116.modern" in modern and "ForjaDiagnostics116.show" in modern
    assert 'openSlotPanel("load_slots")' in classic_controls and 'this::confirmRestart130' in classic_controls
    classic_slots=(java/"RpgClassicSlotsPanel.java").read_text(encoding="utf-8")
    assert 'if("load_slots".equals(action))mode="load"' in classic_slots
    assert 'initialEntry130(0)' in modern and 'window.ForjaContinueReady130()' in modern
    assert 'slotsOpen=true;slotsMode="load";drawerContainer.setVisibility(View.VISIBLE)' in modern
    assert 'window.ForjaContinue106(true):false' in modern and 'getIntent().removeExtra("forja_entry130")' in modern
    assert 'request==slotRequest131&&origin==web' in modern
    assert modern.count('if(!activeSlotRequest131(request,origin))return;')==3
    assert 'if(activityPaused){overlay.postDelayed(()->pollSlots(action,attempts,request,origin),200);return;}' in modern
    assert 'if(slotsOpen&&"slots".equals(drawerPage)&&drawerContainer.getVisibility()==View.VISIBLE)renderNativeSlots();' in modern
    assert 'Tela do jogo ainda indisponível para captura.' in modern
    launcher=(ROOT/"app/src/main/java/com/mxlfall/forjaemulador/MainActivity.java").read_text(encoding="utf-8")
    assert 'rpgSession.removeExtra("forja_entry130")' in launcher

    # Freeze original playback code, not just the original asset blobs.
    # Each bounded section includes native/WebView handoff, watchdog and user decision.
    original=(HERE/"legacy-source/app/src/main/java/com/mxlfall/forja/RpgModernActivity.java").read_text(encoding="utf-8")
    def section(src,start,end):
        begin=src.index(start)
        return src[begin:src.index(end,begin)]
    for start,end in (
        ("    private void showGameVideo(", "    private void recordDiagnostic("),
        ("    private void nativeVideoResult(", "    public final class DesktopBridge"),
        ('        @JavascriptInterface public boolean nativePlay(', '        @JavascriptInterface public void nativeStop('),
    ):
        expected=section(original,start,end).replace("mp.setVolume(volume,volume);","videoAudio=mp;videoVolume=volume;applyVideoVolume();")
        assert section(modern,start,end)==expected, "Original video implementation changed: "+start
    assert (assets/"forja-game-audio.js").read_bytes()==(HERE/"forja-game-audio.js").read_bytes()
    assert "this::toggleSound" in modern and "this::toggleSound" in classic_controls
    assert "settings.setMediaPlaybackRequiresUserGesture(false);" in modern
    assert 'new ByteArrayInputStream(mediaPatch)' in modern
    for name in ("RpgMvCompat","RpgWebFiles","RpgDesktopFiles","RpgModernConfig"):
        assert (java/(name+".java")).read_bytes()==(HERE/"legacy-source/app/src/main/java/com/mxlfall/forja"/(name+".java")).read_bytes()
    assert 'GameData.safeChild(home,"Confs").exists()?RpgModernConfig.read(home):new RpgModernConfig()' in modern
    assert 'new RpgPluginData(GameData.safeChild(GameData.safeChild(home,"Confs"),"PluginData"))' in modern
    for forbidden in ("VirtualButtons.","ForjaFolders.root()"):
        assert forbidden not in modern, "Unadapted legacy reference: "+forbidden
    for required in ("buttonArt.load(entry)","ForjaFolders.capture(this)","RenPyGames.closeLease()","setBlockNetworkLoads(true)","new RpgWebFiles(","new RpgWebSaves(","RpgMvCompat.adapt(","forja-modern-media.js"):
        assert required in modern,"Lost original runtime capability: "+required
    activities=ET.parse(out/"AndroidManifest.xml").getroot().find("application").findall("activity")
    by_name={a.get(ns+"name"):a for a in activities}
    assert len(by_name)==3
    retro=by_name["com.mxlfall.forja.RetroActivity"]
    assert retro.get(ns+"exported")=="false" and not retro.findall("intent-filter")
    activity=by_name["com.mxlfall.forja.RpgModernActivity"]
    assert activity.get(ns+"exported")=="false" and activity.get(ns+"process")==":modern"
    assert not activity.findall("intent-filter")
    assert "org.renpy.android.PythonSDLActivity" in by_name
    with zipfile.ZipFile(assets/"forja-art/Forja_Botoes.zip") as z:
        assert (assets/"forja-oval.png").read_bytes()==z.read("14_forja/forja.png")
        aliases=json.loads(z.read("migracao_v4.json"))
        for old,new in aliases.items():assert new in z.namelist(),old
        for entry in re.findall(r'"((?:cursores_1|03_acao|02_funcoes|11_forja)/[a-z0-9_]+\.png)"',modern):
            assert entry in aliases or entry in z.namelist(),"Unresolved default button: "+entry
    for asset in ("forja-modern-save.js","forja-modern-media.js","forja-modern-performance.js","forja-desktop.js"):
        assert (assets/asset).read_bytes()==(HERE/"legacy-source/app/src/main/assets"/asset).read_bytes()
    for src in (ROOT/"app/src/main/java/com/mxlfall/forjaemulador").glob("*.java"):
        assert re.search(r"(?m)^package com\.mxlfall\.forjaemulador;",src.read_text(encoding="utf-8")),str(src)
    for src in java.glob("*.java"):
        assert re.search(r"(?m)^package com\.mxlfall\.forja;",src.read_text(encoding="utf-8")),str(src)
    print("RPGM preflight passed: exact original JS, approved art aliases, Java staging, package names and private manifest. Not an Android runtime test.")
