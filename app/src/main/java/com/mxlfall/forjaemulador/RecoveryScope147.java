package com.mxlfall.forjaemulador;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Internal crash recovery belongs to one physical game-data vault and ROM,
 * not just to the ROM bytes. Explicit saves and slots remain in the vault. */
public final class RecoveryScope147 {
    private RecoveryScope147(){}

    public static String key(File root,String gameHash)throws IOException{
        if(root==null||!root.isAbsolute()||gameHash==null||!gameHash.matches("[0-9a-f]{64}"))
            throw new IOException("Identidade da continuidade inválida");
        File canonical=root.getCanonicalFile();
        if(!canonical.isDirectory())throw new IOException("Pasta de dados da continuidade indisponível");
        // The physical vault and ROM did not change when active files moved.
        // Preserve the original internal recovery key without opening the old tree.
        File saves=canonical.getParentFile();
        if(saves!=null&&"Saves".equals(saves.getName())&&new File(saves,".forja-159").isFile()&&
            new File(saves.getParentFile(),"identidade.json").isFile()&&
            ("PSP".equals(canonical.getName())||"Retro".equals(canonical.getName())))
            canonical=new File(saves.getParentFile(),".forja-meta/"+canonical.getName());
        try{
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            byte[] bytes=digest.digest(("forja-recovery-v1\n"+gameHash+"\n"+canonical.getPath())
                .getBytes(StandardCharsets.UTF_8));
            StringBuilder key=new StringBuilder(64);
            for(byte b:bytes){key.append(Character.forDigit((b>>>4)&15,16));key.append(Character.forDigit(b&15,16));}
            return key.toString();
        }catch(NoSuchAlgorithmException unavailable){throw new IOException("SHA-256 indisponível",unavailable);}
    }
}
