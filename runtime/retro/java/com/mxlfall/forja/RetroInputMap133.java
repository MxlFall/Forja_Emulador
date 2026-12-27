package com.mxlfall.forja;

/** Existing Libretro masks, in the shared Forja command order; one table used by
 * the touch editor, gamepad projection and tests. No changes to saved profiles. */
final class RetroInputMap133 {
    private RetroInputMap133(){}
    static int[] codes(String system){
        switch(system){
            case "nes":case "gb":case "gbc":return new int[]{256,1,8,4,64,16,128,32};
            case "gba":return new int[]{256,1,8,4,64,16,128,32,1024,2048};
            case "snes":return new int[]{256,1,8,4,64,16,128,32,512,2,1024,2048};
            case "n64":return new int[]{1,2,8,4096,64,16,128,32,4,8192,512,256,1024,2048};
            case "psp":return new int[]{1,256,8,4,64,16,128,32,2,512,1024,2048};
            case "ps1":return new int[]{1,256,8,4,64,16,128,32,2,512,1024,2048,4096,8192,16384,32768};
            default:throw new IllegalArgumentException("Console sem mapeamento");
        }
    }
}
