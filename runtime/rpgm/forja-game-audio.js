// A separate output gain lets MV/MZ keep changing their own mix and fades.
;(function () {
    "use strict";
    if (window.ForjaGameAudio) return;
    let muted = false, master, gate;
    const media = new Map();
    function connect(engine) {
        const next = engine && engine._masterGainNode;
        if (!next || next === master) return;
        const context = next.context || engine._context;
        const output = context.createGain();
        output.gain.value = muted ? 0 : 1;
        // Disconnect only the edge to the speakers, preserving plugin taps.
        next.disconnect(context.destination);
        try {
            next.connect(output);
            output.connect(context.destination);
        } catch (error) {
            next.connect(context.destination);
            throw error;
        }
        master = next;
        gate = output;
    }
    function silence(player) {
        if (!muted || !player) return;
        if (!media.has(player)) media.set(player, player.muted);
        player.muted = true;
    }
    function playing(event) { silence(event.target); }
    window.ForjaGameAudio = function (enabled) {
        const engine = window.WebAudio;
        if (engine && !engine.__forjaAudioHook && typeof engine._createMasterGainNode === "function") {
            const create = engine._createMasterGainNode;
            engine._createMasterGainNode = function () {
                const result = create.apply(this, arguments);
                connect(this);
                return result;
            };
            engine.__forjaAudioHook = true;
        }
        connect(engine);
        muted = !!enabled;
        if (gate) gate.gain.value = muted ? 0 : 1;
        if (muted) {
            document.addEventListener("play", playing, true);
            document.querySelectorAll("audio,video").forEach(silence);
            silence(window.Html5Audio && window.Html5Audio._audioElement);
            silence(window.Graphics && window.Graphics._video);
            silence(window.Video && window.Video._element);
        } else {
            document.removeEventListener("play", playing, true);
            media.forEach((original, player) => { player.muted = original; });
            media.clear();
        }
        return true;
    };
})();
