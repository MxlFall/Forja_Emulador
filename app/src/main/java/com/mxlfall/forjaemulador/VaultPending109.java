package com.mxlfall.forjaemulador;

import org.json.JSONObject;
import java.io.*;
import java.util.*;

/** Private write-ahead record; survives process death but is never interpreted
 * as proof that an external copy was made. Bound to the exact authorized root. */
final class VaultPending109 {
    private final File directory;
    VaultPending109(File files)throws IOException{
        directory=GameTree106.child(files.getCanonicalFile(),"vault-pending109");
    }
    private String name(JSONObject data)throws Exception{
        return GameTree106.key(data.getString("gameId")+"\n"+data.getString("sha106")+"\n"+data.getString("rootPath"))+".json";
    }
    File record(JSONObject row,File root,GameVault106 vault)throws Exception{
        JSONObject data=new JSONObject().put("system",vault.sys).put("gameId",vault.id).put("sha106",vault.currentSha)
            .put("brand",row.getString("brand")).put("console",row.getString(row.has("console")?"console":"folder"))
            .put("rootPath",root.getCanonicalPath());
        if(java.util.Arrays.asList("vn","rpgm").contains(vault.sys)&&!vault.persistentId.isEmpty())
            data.put("persistentId106",vault.persistentId).put("identityChange106",true);
        if(!directory.isDirectory()&&!directory.mkdir())throw new IOException("Registro de recuperação indisponível");
        File target=GameTree106.child(directory,name(data));
        if(!target.exists()&&list().length>=4096)throw new IOException("Registros de recuperação demais");
        GameVault106.write(target,data);
        return target;
    }
    File[] list()throws IOException{
        if(!directory.exists())return new File[0];
        if(!LocalGameDiscovery121.safe(directory)||!directory.isDirectory())throw new IOException("Registro inválido");
        File[] files=directory.listFiles((dir,name)->name.matches("[0-9a-f]{64}\\.json"));
        if(files==null||files.length>4096)throw new IOException("Registro inacessível");
        Arrays.sort(files,Comparator.comparing(File::getName));
        return files;
    }
    JSONObject read(File file)throws Exception{
        if(!directory.equals(file.getParentFile()))throw new IOException("Registro fora da pasta");
        JSONObject data=GameVault106.read(file);
        if(!name(data).equals(file.getName()))throw new IOException("Identidade do registro inválida");
        return data;
    }
    static void finish(File file)throws IOException{
        if(file!=null&&file.exists()&&!file.delete())throw new IOException("Não foi possível encerrar o registro de recuperação");
    }
}
