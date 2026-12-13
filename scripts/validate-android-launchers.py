"""Check Android launcher declarations, without changing the Hatchable UI."""
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
ns = "{http://schemas.android.com/apk/res/android}"
manifest = ET.parse(root / "app/src/main/AndroidManifest.xml").getroot()
features = {f.get(ns + "name"): f.get(ns + "required") for f in manifest.findall("uses-feature")}
for feature in ("android.software.leanback", "android.hardware.touchscreen", "android.hardware.gamepad"):
    assert features.get(feature) == "false", feature
app = manifest.find("application")
assert app is not None and app.get(ns + "banner") == "@drawable/forja_tv_banner"
activity = next(a for a in app.findall("activity") if a.get(ns + "name") == ".MainActivity")
assert activity.get(ns + "exported") == "true"
filters = [{c.get(ns + "name") for c in f.findall("category")} for f in activity.findall("intent-filter") if any(a.get(ns + "name") == "android.intent.action.MAIN" for a in f.findall("action"))]
assert {"android.intent.category.LAUNCHER"} in filters
assert {"android.intent.category.LEANBACK_LAUNCHER"} in filters
assert activity.get(ns + "screenOrientation") is None
banner = ET.parse(root / "app/src/main/res/drawable/forja_tv_banner.xml").getroot()
assert banner.tag == "layer-list"
assert any(i.get(ns + "drawable") == "@drawable/ic_forja" for i in banner.findall("item"))
assert any(i.get(ns + "width") == "320dp" and i.get(ns + "height") == "180dp" for i in banner.findall("item"))
print("Android: launchers móveis/TV, touchscreen e gamepad opcionais, orientação livre e banner.")

# Android Back must not be injected as a remappable or unbalanced keyboard key.
activity_source = (root / "app/src/main/java/com/mxlfall/forjaemulador/MainActivity.java").read_text(encoding="utf-8")
back_method = activity_source.split("public void onBackPressed()", 1)[1].split("@Override", 1)[0]
assert "window.ForjaNativeBack92()" in back_method
assert "KeyboardEvent" not in back_method
assert "super.onBackPressed()" in back_method
js = (root / "app/src/main/assets/forja-start.js").read_text(encoding="utf-8")
assert "function backNav15()" in js
assert "installNativeBack92(window,backNav15)" in js
print("Android: botão Voltar nativo separado da tecla Escape mapeável.")

# Window focus loss and activity pause both suspend physical gamepads.
assert "activityResumed&&hasWindowFocus()" in activity_source
assert "onWindowFocusChanged(boolean hasFocus)" in activity_source
assert "activityResumed=false;syncGamepadFocus()" in activity_source
pads_source = (root / "app/src/main/java/com/mxlfall/forjaemulador/NativeGamepads.java").read_text(encoding="utf-8")
assert "handler.removeCallbacks(pendingMotion);queued=false;" in pads_source
assert "if(!active||queued)return" in pads_source
assert "if(active)return;active=true;refresh();publish();" in pads_source
assert "InputDevice device=event.getDevice();if(device==null)return false;" in pads_source
print("Android: suspensão de controles por foco, cancelamento de movimento pendente e dispositivo removido.")

# Display requests must be whitelisted, marshalled to UI thread and not force TV/split screen.
assert 'web.addJavascriptInterface(new DisplayBridge(), "ForjaDisplay92")' in activity_source
assert 'web.removeJavascriptInterface("ForjaDisplay92")' in activity_source
assert 'Configuration.UI_MODE_TYPE_TELEVISION' in activity_source
assert 'television||isInMultiWindowMode()?' in activity_source
assert 'getRequestedOrientation()!=next' in activity_source
assert 'runOnUiThread(()->{' in activity_source
assert 'if(isFinishing()||isDestroyed())return;' in activity_source
assert 'onMultiWindowModeChanged(boolean inMultiWindow,Configuration config)' in activity_source
print("Android: ponte de orientação nativa, detecção TV, multiwindow e navegação explícita.")

# Android 10 has legacy system UI flags; Android 11+ uses WindowInsetsController.
assert 'Build.VERSION.SDK_INT>=30' in activity_source
assert 'controller.hide(WindowInsets.Type.systemBars())' in activity_source
assert 'controller.show(WindowInsets.Type.systemBars())' in activity_source
assert 'decor.setSystemUiVisibility(previousSystemUi)' in activity_source
assert 'activityResumed&&hasWindowFocus()&&!television&&!isInMultiWindowMode()' in activity_source
assert 'multiWindow=inMultiWindow;' in activity_source
assert 'window.ForjaNativeDisplayChanged93()' in activity_source
assert 'if(window.ForjaDisplay92&&inGame15())syncNativeDisplay93(orientation15())' in js
print("Android: tela cheia API 29/30+, restauração de barras, foco e atualização de orientação.")

# Renderer loss must cancel old bridges, detach the dead WebView, and require explicit retry.
renderer = activity_source.split("public boolean onRenderProcessGone",1)[1].split("@Override",1)[0]
assert "folders.close()" in renderer and "gamepads.close()" in renderer
assert "pendingPicker=null" in renderer and "web=null" in renderer
assert renderer.index("setContentView(recovery)") < renderer.index("view.destroy()")
assert "retry.setOnClickListener" in renderer and "recreate()" in renderer
assert "view==web&&gamepads!=null" in activity_source
assert "web.onPause()" in activity_source and "web.onResume()" in activity_source
print("Android: recuperação manual de renderer interrompido, encerramento de pontes e pausa/retomada.")
