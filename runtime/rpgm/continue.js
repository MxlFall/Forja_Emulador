// Loaded alongside the existing isolated ForjaSaves bridge, after the engine.
;(function () {
    'use strict';
    if (!window.ForjaSaves || window.ForjaContinue106) return;
    const store = window.ForjaSaves, key = 'forja-continue-v1';
    let last = 0, next = 0, checked = false, abandoned = false, warned = false;
    function warn() {
        if (warned) return;
        warned = true;
        window.alert('Continuidade indisponível. Use o início normal ou um save do jogo.');
    }
    function tick(force) {
        if (abandoned || !window.SceneManager || !window.Scene_Map || !window.DataManager ||
            !window.$dataSystem || !window.Utils || SceneManager.isSceneChanging()) return;
        const scene = SceneManager._scene;
        const map = scene instanceof Scene_Map;
        if (!map && !(window.Scene_Title && scene instanceof Scene_Title)) return;
        try {
            const version = [store.identity106(), Utils.RPGMAKER_NAME, Utils.RPGMAKER_VERSION, $dataSystem.versionId].join('/');
            if (!checked) {
                checked = true;
                const raw = JSON.parse(String(store.read(key)))[0];
                if (raw) {
                    const record = JSON.parse(raw);
                    if (record.version !== version) throw Error();
                    const data = JsonEx.parse(record.contents);
                    if (!data || !data.system || !data.map || !data.player) throw Error();
                    DataManager.createGameObjects();
                    DataManager.extractSaveContents(data);
                    if (DataManager.correctDataErrors) DataManager.correctDataErrors();
                    SceneManager.goto(Scene_Map);
                    $gameSystem.onAfterLoad();
                    next = Date.now() + 120000;
                    return;
                }
            }
            if (!map || Date.now() - last < 2000 || (!force && Date.now() < next) || !window.$gameSystem ||
                !$gameSystem.isSaveEnabled() || $gameParty.inBattle() || $gameMessage.isBusy() ||
                $gameMap.isEventRunning() || $gamePlayer.isTransferring()) return;
            next = Date.now() + 120000;
            $gameSystem.onBeforeSave();
            const contents = JsonEx.stringify(DataManager.makeSaveContents());
            if (!JSON.parse(contents)) throw Error();
            store.write(key, JSON.stringify({version, contents}));
            last = Date.now();
        } catch (error) { next = Date.now() + 120000; warn(); }
    }
    window.ForjaContinueReady130 = function () { return checked; };
    window.ForjaContinue106 = function (restart) {
        if (restart) {
            // Keep periodic checkpointing alive if preparation of restart fails.
            try { store.remove(key); } catch (e) { warn(); return false; }
            abandoned = true;
        } else tick(true);
        return true;
    };
    setInterval(function () { tick(false); }, 1000);
    document.addEventListener('visibilitychange', function () { if (document.hidden) tick(true); });
})();
