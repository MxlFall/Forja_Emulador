package org.renpy.android;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Latest-wins native Ren'Py skip intent. Lives only in the private VN session. */
final class ForjaVnAdvance {
    private final File request;
    private boolean active;
    private String pending = "";

    ForjaVnAdvance(File bridge) {
        request = new File(bridge, "advance-request");
    }

    boolean active() { return active; }
    boolean awaitingReceipt() { return !pending.isEmpty(); }

    void request(boolean desired) throws IOException {
        String token = UUID.randomUUID().toString().replace("-", "");
        File temp = new File(request.getParentFile(), "advance-request.tmp");
        try {
            try (FileOutputStream out = new FileOutputStream(temp)) {
                out.write((token + ":" + (desired ? "1" : "0")).getBytes(StandardCharsets.US_ASCII));
            }
            if (!temp.renameTo(request)) throw new IOException("VN advance request unavailable");
        } finally {
            temp.delete();
        }
        // Update the button immediately, but never accept an older engine receipt.
        pending = token;
        active = desired;
    }

    boolean observe(String receipt, boolean actual) {
        if (awaitingReceipt() && !pending.equals(receipt)) return false;
        pending = "";
        boolean changed = active != actual;
        active = actual;
        return changed;
    }
}
