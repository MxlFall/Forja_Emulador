// A separate output gain lets MV/MZ keep changing their own mix and fades.
;(function () {
    "use strict";
    if (window.ForjaGameAudio) return;
    let muted = false, master, gate;
    const media = new Map();
    function connect(engine) {
        const next = engine && engine._masterGainNode;
        if (!next) return false;
        if (next === master) return true;
        const context = next.context || engine._context;
        let output, disconnected = false, linked = false;
        try {
            output = context.createGain();
            output.gain.value = muted ? 0 : 1;
            // Disconnect only the edge to the speakers, preserving plugin taps.
            next.disconnect(context.destination);
            disconnected = true;
            next.connect(output);
            linked = true;
            output.connect(context.destination);
        } catch (error) {
            // A plugin may already route the master elsewhere. Never make the
            // engine's own audio initialization fail because of our optional gate.
            if (linked) try { next.disconnect(output); } catch (ignored) {}
            if (disconnected) try { next.connect(context.destination); } catch (ignored) {}
            return false;
        }
        master = next;
        gate = output;
        return true;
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
        const ready = connect(engine);
        // Stock MV/MZ can create the master later (hook above). A present but
        // incompatible graph is not a successful mute operation.
        if (enabled && !ready && (!engine || !engine.__forjaAudioHook || engine._masterGainNode)) return false;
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
