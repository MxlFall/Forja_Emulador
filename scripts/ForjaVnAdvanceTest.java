package org.renpy.android;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;

public final class ForjaVnAdvanceTest {
    private static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    private static String read(File path)throws IOException {
        return new String(Files.readAllBytes(path.toPath()), StandardCharsets.US_ASCII);
    }
    public static void main(String[] args)throws Exception {
        File dir=Files.createTempDirectory("forja-vn-advance").toFile();
        File path=new File(dir,"advance-request");
        try {
            ForjaVnAdvance advance=new ForjaVnAdvance(dir);
            check(!advance.active()&&!advance.awaitingReceipt(),"initially inactive");
            advance.request(true);
            String start=read(path);
            check(start.matches("[0-9a-f]{32}:1")&&advance.active()&&advance.awaitingReceipt(),"first touch starts");
            advance.request(false);
            String stop=read(path);
            check(stop.matches("[0-9a-f]{32}:0")&&!advance.active()&&advance.awaitingReceipt(),"second touch replaces start immediately");
            check(!advance.observe(start.substring(0,32),true)&&!advance.active()&&advance.awaitingReceipt(),"stale start receipt cannot re-enable");
            check(!advance.observe(stop.substring(0,32),false)&&!advance.awaitingReceipt(),"stop acknowledged");
            advance.request(true);
            String next=read(path).substring(0,32);
            check(advance.active()&&!advance.observe(stop.substring(0,32),false),"stale stop receipt ignored");
            check(!advance.observe(next,true)&&!advance.awaitingReceipt(),"start acknowledged");
            check(advance.observe(next,false)&&!advance.active(),"native stop reflected");
            // A failed publication leaves the last valid visual state unchanged.
            check(path.delete()&&path.mkdir(),"simulate inaccessible destination");
            try {
                advance.request(true);
                throw new AssertionError("request should fail");
            } catch(IOException expected) {
                check(!advance.active()&&!advance.awaitingReceipt(),"failed request does not lie about state");
            }
            check(!new File(dir,"advance-request.tmp").exists(),"temporary request cleaned");
            System.out.println("PASS VN advance latest-wins request, stale receipts, native stop and failed publication");
        } finally {
            path.delete();dir.delete();
        }
    }
}
