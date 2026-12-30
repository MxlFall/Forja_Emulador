package com.mxlfall.forjaemulador;

import java.io.File;
import java.io.IOException;
import java.util.*;
import org.json.*;

/** Optional, portable catalogue data. No paths or executable settings in this document. */
final class GameMetadata156 {
    // One system at a time. Metadata is optional and never a launch dependency.
    private String loaded="";
    private final Map<String,String> records=new HashMap<>();
    synchronized JSONObject lookup(android.content.res.AssetManager assets,String system,String sha1)throws Exception{
        if(sha1==null||!sha1.matches("[a-f0-9]{40}")||
           !Arrays.asList("gb","gbc","gba","nes","snes","n64").contains(system))return null;
        if(!system.equals(loaded)){
            records.clear();
            loaded=system;
            try(java.io.BufferedReader reader=new java.io.BufferedReader(new java.io.InputStreamReader(
                    assets.open("metadata/tags-"+system+".tsv"),java.nio.charset.StandardCharsets.UTF_8))){
                String line;
                while((line=reader.readLine())!=null&&records.size()<10000){
                    if(!line.startsWith("#")&&line.length()>41&&line.length()<512&&line.charAt(40)=='\t')
                        records.put(line.substring(0,40),line.substring(41));
                }
            }
        }
        String row=records.get(sha1);
        if(row==null)return null;
        String[] columns=row.split("\t",-1);
        if(columns.length!=4)return null;
        return validate(system,new JSONObject().put("year","-".equals(columns[0])?0:Integer.parseInt(columns[0]))
            .put("players","-".equals(columns[1])?0:Integer.parseInt(columns[1]))
            .put("developers","-".equals(columns[2])?new JSONArray():new JSONArray().put(columns[2]))
            .put("genres","-".equals(columns[3])?new JSONArray():new JSONArray().put(columns[3])));
    }
    static JSONObject restore(GameVault106 vault,JSONObject data)throws Exception{
        JSONObject stored=read(vault);
        if(stored!=null)return stored;
        JSONObject fields=data.optJSONObject("catalogue156");
        if(fields==null)return null;
        save(vault,fields);
        return validate(vault.sys,fields);
    }
    private static int capacity(String system){
        switch(system){
            case "ps1":case "snes":return 8;
            case "n64":case "nes":case "gba":case "gb":case "gbc":return 4;
            case "psp":return 16;
            default:return 1;
        }
    }
    private static JSONArray tags(JSONArray values)throws Exception{
        if(values==null||values.length()>24)throw new IOException("Lista de tags inválida");
        JSONArray clean=new JSONArray();
        Set<String> seen=new HashSet<>();
        for(int i=0;i<values.length();i++){
            if(!(values.get(i) instanceof String))throw new IOException("Tag inválida");
            String name=values.getString(i).trim();
            if(name.isEmpty()||name.length()>64||name.codePoints().anyMatch(Character::isISOControl))throw new IOException("Tag inválida");
            if(seen.add(name.toLowerCase(Locale.ROOT)))clean.put(name);
        }
        return clean;
    }
    static JSONObject validate(String sys,JSONObject input)throws Exception{
        int year=input.getInt("year"),players=input.getInt("players");
        if(!(input.get("year") instanceof Integer)||!(input.get("players") instanceof Integer)
                ||year!=0&&(year<1950||year>Calendar.getInstance().get(Calendar.YEAR))
                ||players<0||players>capacity(sys))throw new IOException("Ano ou jogadores inválidos");
        return new JSONObject().put("year",year).put("players",players)
            .put("developers",tags(input.getJSONArray("developers"))).put("genres",tags(input.getJSONArray("genres")));
    }
    private static File file(GameVault106 v)throws Exception{
        v.verifyBinding125();
        File f=new File(v.home,"metadados.json");
        if(!f.equals(f.getCanonicalFile())||f.exists()&&(!f.isFile()||f.length()>32768))
            throw new IOException("Arquivo de metadados inválido");
        return f;
    }
    static JSONObject read(GameVault106 v)throws Exception{
        File f=file(v);
        if(!f.exists())return null;
        JSONObject doc=GameVault106.read(f);
        if(!"forja-metadata".equals(doc.optString("format"))||doc.optInt("version")!=1||
                !v.sys.equals(doc.optString("system"))||!v.sha.equals(doc.optString("sha256")))
            throw new IOException("Metadados de outro jogo");
        return validate(v.sys,doc.getJSONObject("fields"));
    }
    static void save(GameVault106 v,JSONObject input)throws Exception{
        JSONObject clean=validate(v.sys,input);
        read(v); // Refuse unrelated, malformed or future files, even on explicit edits.
        GameVault106.write(file(v),new JSONObject().put("format","forja-metadata").put("version",1)
            .put("system",v.sys).put("sha256",v.sha).put("fields",clean));
    }
}
