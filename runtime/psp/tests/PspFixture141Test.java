package com.mxlfall.forjaemulador;
import java.io.File;
public final class PspFixture141Test {
    public static void main(String[] args) throws Exception {
        PspImage140.Info info=PspImage140.inspect(new File(args[0]));
        if(!"pbp".equals(info.format)||!"Forja Probe 141".equals(info.title)||!"FORJA0141".equals(info.id))
            throw new AssertionError("Original PSP fixture not recognized");
        System.out.println("PASS PSP fixture admitted by image preflight");
    }
}
