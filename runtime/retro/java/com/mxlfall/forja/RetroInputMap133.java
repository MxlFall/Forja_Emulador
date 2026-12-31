package com.mxlfall.forja;

/** Existing Libretro masks, in the shared Forja command order; one table used by
 * the touch editor, gamepad projection and tests. No changes to saved profiles. */
final class RetroInputMap133 {
    private RetroInputMap133(){}
    // Names follow the same order as the editable twelve-button template.
    static String[] labels(String system){
        String actions;
        switch(system){
            case "sg1000":case "ms": actions="1 2 Pausa -";break;
            case "gg":actions="1 2 Start -";break;
            case "md":case "32x":case "cd":actions="A B Start Mode C X Y Z";break;
            case "atari":actions="Fire - Start Select Option Reset L R";break;
            case "2600":actions="Fire - Reset Select";break;
            case "7800":actions="1 2 Reset Select Pausa";break;
            case "lynx":actions="A B Pausa Girar Op1 Op2";break;
            case "neo":actions="A B Start Coin C D";break;
            case "ngp":actions="A B Opção -";break;
            case "mini":actions="A B Power - C Shake";break;
            case "intv":actions="A B Start Select X Y Teclado Teclado";break;
            case "pce":case "pcecd":actions="I II Run Select III IV V VI";break;
            case "ws":actions="A B Start Girar Y1 Y2 Y3 Y4";break;
            case "coleco":actions="E D * # 1 2 3 4";break;
            case "x68":actions="A B Start Select X Y L R";break;
            default:throw new IllegalArgumentException(system);
        }
        String[] out={"","","","","Esquerda","Cima","Direita","Baixo","-","-","-","-"};
        String[] parts=actions.split(" ");
        for(int i=0;i<parts.length;i++)out[i<4?i:i+4]=parts[i];
        return out;
    }
    static int[] codes(String system){
        switch(system){
            case "nes":case "gb":case "gbc":return new int[]{256,1,8,4,64,16,128,32};
            case "gba":return new int[]{256,1,8,4,64,16,128,32,1024,2048};
            case "snes":return new int[]{256,1,8,4,64,16,128,32,512,2,1024,2048};
            case "n64":return new int[]{1,2,8,4096,64,16,128,32,4,8192,512,256,1024,2048};
            case "psp":return new int[]{1,256,8,4,64,16,128,32,2,512,1024,2048};
            case "ps1":return new int[]{1,256,8,4,64,16,128,32,2,512,1024,2048,4096,8192,16384,32768};
            case "sg1000":case "ms":case "gg":case "atari":case "2600":case "ngp":
            case "neo":case "coleco":
                return new int[]{1,256,8,4,64,16,128,32,2,512,1024,2048};
            case "md":case "32x":case "cd":
                return new int[]{2,1,8,4,64,16,128,32,256,1024,512,2048};
            case "mini":return new int[]{256,1,4,8,64,16,128,32,2048,1024,512,2};
            case "lynx":return new int[]{256,1,8,4,64,16,128,32,1024,2048,512,2};
            case "ws":return new int[]{256,1,8,4,64,16,128,32,8192,2048,4096,1024};
            case "pce":case "pcecd":return new int[]{256,1,8,4,64,16,128,32,2,512,1024,2048};
            case "7800":return new int[]{1,256,512,4,64,16,128,32,8,2,1024,2048};
            case "intv":case "x68":
                return new int[]{256,1,8,4,64,16,128,32,512,2,1024,2048};
            default:throw new IllegalArgumentException("Console sem mapeamento");
        }
    }
}
