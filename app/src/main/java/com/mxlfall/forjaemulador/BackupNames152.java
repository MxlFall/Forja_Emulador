package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.util.*;
import java.util.regex.*;
import org.json.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Readable names for recovery files. Engine paths and slot IDs stay fixed.
 * Never accept an external filename from a manifest. Recompute one leaf. */
final class BackupNames152 {
    private static final Pattern VN=Pattern.compile("(RenPy[78])/Slots/(forja-([1-6]|quick))[^/]*\\.(save|png)");
    private static final Pattern STATE=Pattern.compile("(?:Slots/)?slot-([1-7])(?:-[0-9a-f-]{36})?\\.(current|png|state)");
    private static final Pattern CLASSIC=Pattern.compile("(Slots/RGSS[1-3])/Copias/(slot-[0-9a-f-]{36})(?:\\.png|/(.+))");
    private static final Pattern MODERN=Pattern.compile("(Saves|Slots)/([^/]+)/([0-9a-f]{2,200})\\.(save|png)");
    private final GameVault106 vault;
    private final Map<String,JSONObject> labels=new HashMap<>();
    private final Map<String,Properties> classic=new HashMap<>();

    BackupNames152(GameVault106 vault){this.vault=vault;}

    private static String clean(String value){
        String safe=value.replaceAll("[\\p{Cf}]","").trim();
        return GameVault106.safeDirName(safe.startsWith(".")?"_"+safe:safe).trim();
    }
    static boolean internal153(String scope,String rel){
        if(scope.equals("cart")||scope.equals("psp"))return rel.endsWith(".current")||rel.endsWith(".png")&&rel.contains("slot-");
        if(!scope.equals("pc"))return false;
        return rel.endsWith(".png")||rel.endsWith("/slots.properties")||rel.endsWith("/forja-slot-labels.json")||
            rel.startsWith("logs/")||rel.contains("/logs/")||rel.endsWith("/"+GameTree106.hex("forja.native-slot-metadata.v1".getBytes(UTF_8))+".save");
    }
    static String leaf(JSONObject entry)throws Exception{
        String hash=entry.getString("hash");
        if(!hash.matches("[0-9a-f]{64}"))throw new IOException("Resumo inválido");
        if(!entry.has("title152"))return hash+".data";
        String title=entry.getString("title152");
        if(title.isEmpty()||!title.equals(clean(title)))throw new IOException("Nome de cópia inválido");
        String tag=GameTree106.key(entry.getString("scope")+"\n"+entry.getString("path")+"\n"+hash+"\n"+title);
        String ext=".data";
        if(entry.optBoolean("flat153")){
            String path=entry.getString("path");
            if(path.matches("RenPy[78]/(Saves|Slots)/[^/]+[.]save"))ext=".save";
            else if(path.endsWith(".state"))ext=".state";
        }
        return title+" ["+tag.substring(0,16)+"]"+ext;
    }
    private File pc(String path)throws IOException{
        return VnLaunchSource.within(vault.roots.get("pc"),path);
    }
    private JSONObject labels(String path)throws Exception{
        if(!labels.containsKey(path)){
            File f=pc(path);
            labels.put(path,f.isFile()&&f.length()<=1024*1024?GameVault106.read(f):new JSONObject());
        }
        return labels.get(path);
    }
    private static String slot(String number,String name){
        return number.equals("7")||number.equals("quick")?"Slot rápido":
            "Slot "+number+(name.trim().isEmpty()?"":" - "+name);
    }
    private String title(String scope,String rel)throws Exception{
        if(vault.flat153){
            if(internal153(scope,rel))return "";
            if(scope.equals("cart")&&!rel.startsWith("slot-"))return vault.sys.toUpperCase(Locale.ROOT)+" - "+rel;
            if(scope.equals("psp")&&rel.startsWith("MemoryStick/PSP/SAVEDATA/"))
                return rel.substring("MemoryStick/PSP/SAVEDATA/".length()).replace("/"," - ");
        }
        Matcher m=VN.matcher(rel);
        if(scope.equals("pc")&&vault.sys.equals("vn")&&m.matches()){
            String engine=m.group(1);
            String name=labels(engine+"/Saves/forja-slot-labels.json").optString(m.group(2),"");
            return engine+" - "+slot(m.group(3),name)+(m.group(4).equals("png")?" - imagem":"");
        }
        if(scope.equals("pc")&&rel.matches("RenPy[78]/Saves/[^/]+"))
            return rel.replace("/Saves/"," - ").replaceFirst("[.]save$","");
        m=STATE.matcher(rel);
        if((scope.equals("cart")||scope.equals("psp"))&&m.matches()){
            String name=vault.ctx.getSharedPreferences("forja-console-v1",0)
                .getString(vault.sys+"."+vault.currentSha+".name."+m.group(1),"");
            return slot(m.group(1),name)+(m.group(2).equals("current")?" - índice":m.group(2).equals("png")?" - imagem":"");
        }
        if(!scope.equals("pc")||!vault.sys.equals("rpgm"))return "";
        m=CLASSIC.matcher(rel);
        if(m.matches()){
            String path=m.group(1)+"/slots.properties";
            if(!classic.containsKey(path)){
                Properties p=new Properties();File index=pc(path);
                if(index.isFile()&&index.length()<=32768)try(InputStream in=Files.newInputStream(index.toPath(),LinkOption.NOFOLLOW_LINKS)){p.load(in);}
                classic.put(path,p);
            }
            Properties p=classic.get(path);
            for(int i=1;i<=7;i++){
                String prefix=i==7?"quick.":i+".";
                if(m.group(2).equals(p.getProperty(prefix+"copy")))
                    return m.group(1).substring(6)+" - "+slot(""+i,p.getProperty(prefix+"name",""))+" - "+(m.group(3)==null?"imagem":m.group(3));
            }
        }
        m=MODERN.matcher(rel);
        if(m.matches()&&m.group(3).length()%2==0){
            String hex=m.group(3);byte[] bytes=new byte[hex.length()/2];
            for(int i=0;i<bytes.length;i++)bytes[i]=(byte)Integer.parseInt(hex.substring(2*i,2*i+2),16);
            String key=new String(bytes,UTF_8);
            Matcher id=Pattern.compile("(?:RPG File|.*\\.file|forja-)([1-6]|quick)").matcher(key);
            if(!id.matches())return "";
            String engine=m.group(2),number=id.group(1),name="";
            if(key.startsWith("forja-")){
                name=labels("Slots/"+engine+"/"+hex+".save").optString("name","");
            }else{
                String meta=GameTree106.hex("forja.native-slot-metadata.v1".getBytes(UTF_8));
                JSONObject info=labels("Saves/"+engine+"/"+meta+".save").optJSONObject(number);
                if(info!=null)name=info.optString("name","");
            }
            return engine+" - "+slot(number,name)+(m.group(4).equals("png")?" - imagem":"");
        }
        return "";
    }
    void describe(JSONObject item,String scope,String rel)throws JSONException{
        String title;
        try{
            title=clean(title(scope,rel));
            if(vault.flat153&&title.isEmpty()&&scope.equals("pc")&&!internal153(scope,rel))title=clean(rel.replace("/"," - "));
        }
        catch(Exception unavailable){return;} // Optional labels must never prevent a save.
        if(!title.isEmpty())item.put("title152",title);
    }
    static String logical(JSONObject entry)throws JSONException{
        String scope=entry.getString("scope"),path=entry.getString("path");
        Matcher m=STATE.matcher(path);
        if((scope.equals("cart")||scope.equals("psp"))&&m.matches())return scope+"\nslot-"+m.group(1)+"."+m.group(2);
        m=CLASSIC.matcher(path);
        if(scope.equals("pc")&&m.matches()){
            Matcher label=Pattern.compile("^RGSS[1-3] - Slot ([1-6]|rápido) - ").matcher(entry.optString("title152",""));
            if(label.find())return scope+"\n"+m.group(1)+"/"+label.group(1)+(m.group(3)==null?".png":"/"+m.group(3));
        }
        return scope+"\n"+path;
    }
}
