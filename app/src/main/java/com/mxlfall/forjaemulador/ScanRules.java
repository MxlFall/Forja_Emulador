package com.mxlfall.forjaemulador;

import java.io.*;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Shared scanning rules used by all discovery modes (general, folder, manual).
 * The only difference between modes is the location searched, not the quality
 * of recognition. This class centralizes classification, deduplication keys
 * and game identification so every mode behaves consistently.
 */
final class ScanRules {
    static final int MAX_SYSTEMS=46;
    private ScanRules(){}

    /** Systems that use cartridge ROM files (not PC game folders). */
    static boolean isCartridgeSystem(String system){
        return (Classic158.supports(system)||Arrays.asList("nes","snes","n64","gb","gbc","gba","ps1").contains(system));
    }

    /** Systems that are PC game folders (VN, RPG Maker). */
    static boolean isPcSystem(String system){
        return "vn".equals(system)||"rpgm".equals(system);
    }

    /** PC systems that should not be auto-classified from a loose file. */
    static boolean isPcOnly(String system){
        return Arrays.asList("vn","rpgm","construct","tyrano","twine","html5","electron").contains(system);
    }

    /**
     * Deduplication key for a discovered game. Uses the system and the
     * canonical root path so the same physical game found through different
     * scan modes is treated as one entry. Versions at the same path are
     * distinguished later by the SHA-256 identity during reconciliation.
     */
    static String dedupeKey(String system,File root)throws IOException{
        if(system==null||root==null)return null;
        File canonical=root.getCanonicalFile();
        return system+":"+canonical.getPath();
    }

    /**
     * Identity key used after hashing. Combines system and content SHA-256
     * so different versions of the same game remain separate entries while
     * the same version found at another path is recognized as the same game.
     */
    static String identityKey(String system,String sha256){
        if(system==null||sha256==null||!sha256.matches("[0-9a-f]{64}"))return null;
        return system+":"+sha256;
    }

    /** Folder names that are metadata/data folders, never game candidates. */
    static boolean isDataFolder(String name){
        if(name==null)return false;
        String n=name.toLowerCase(Locale.ROOT);
        return n.equals("- dados")||n.equals("- dados dos jogos")||n.equals("- capturas de tela")||
            n.equals("capturas de tela")||n.equals("covers")||n.equals("capas")||
            Arrays.asList("saves","slots","confs","backups","traduções","traducoes","controles").contains(n);
    }

    /** Hidden files/folders (starting with .) except the .forja marker. */
    static boolean isHidden(String name){
        return name!=null&&name.startsWith(".")&&!name.equalsIgnoreCase(".forja");
    }

    /** Should this file/directory be ignored during discovery? */
    static boolean ignored(File f){
        if(f==null)return true;
        String n=f.getName();
        return isHidden(n)||isDataFolder(n);
    }

    /**
     * Classify a loose ROM file into a system using extension and folder hints.
     * Returns empty string when the system cannot be determined confidently.
     */
    static String classifyRom(File file,Map<String,Set<String>> extensions,Map<String,String> folders,String preferred){
        String ext=LocalGameDiscovery121.extension(file);
        if(ext.equals("cue")&&preferred==null){
            for(File p=file.getParentFile();p!=null;p=p.getParentFile()){
                String hint=folders.get(p.getName().toLowerCase(Locale.ROOT));
                if(hint!=null&&extensions.getOrDefault(hint,Collections.emptySet()).contains(ext))return hint;
            }
            return extensions.containsKey("ps1")?"ps1":"";
        }
        if(preferred!=null&&extensions.getOrDefault(preferred,Collections.emptySet()).contains(ext))return preferred;
        ArrayList<String> candidates=new ArrayList<>();
        for(Map.Entry<String,Set<String>> row:extensions.entrySet())
            if(!isPcOnly(row.getKey())&&row.getValue().contains(ext))candidates.add(row.getKey());
        if(ext.equals("bin")&&(preferred==null||preferred.isEmpty()))return "";
        if(candidates.size()==1)return candidates.get(0);
        for(File p=file.getParentFile();p!=null;p=p.getParentFile()){
            String hint=folders.get(p.getName().toLowerCase(Locale.ROOT));
            if(candidates.contains(hint))return hint;
        }
        return "";
    }

    /** Build the catalog of known folders to system ids from scan config. */
    static Map<String,String> buildFolderMap(JSONArray config)throws Exception{
        Map<String,String> folders=new HashMap<>();
        if(config.length()>ScanRules.MAX_SYSTEMS)throw new IllegalArgumentException();
        for(int i=0;i<config.length();i++){
            JSONObject row=config.getJSONObject(i);
            String id=row.getString("id");
            if(!id.matches("[a-z0-9]{1,16}"))throw new IllegalArgumentException();
            folders.put(row.getString("folder").toLowerCase(Locale.ROOT),id);
        }
        folders.put("ps1","ps1");folders.put("psx","ps1");folders.put("n64","n64");
        return folders;
    }

    /** Build the extension map from scan config. */
    static Map<String,Set<String>> buildExtensionMap(JSONArray config)throws Exception{
        Map<String,Set<String>> ext=new LinkedHashMap<>();
        if(config.length()>ScanRules.MAX_SYSTEMS)throw new IllegalArgumentException();
        for(int i=0;i<config.length();i++){
            JSONObject row=config.getJSONObject(i);
            String id=row.getString("id");
            if(!id.matches("[a-z0-9]{1,16}"))throw new IllegalArgumentException();
            Set<String> suffixes=new HashSet<>();
            JSONArray list=row.optJSONArray("ext");
            if(list!=null)for(int j=0;j<list.length();j++){
                String e=list.getString(j);
                if(e.matches("[a-z0-9]{1,12}"))suffixes.add(e);
            }
            ext.put(id,suffixes);
        }
        return ext;
    }
}
