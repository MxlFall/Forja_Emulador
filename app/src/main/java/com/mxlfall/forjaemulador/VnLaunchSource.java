package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.*;

/** Read-only VN launch preparation. No Python, pickle, desktop executable or archive is loaded. */
final class VnLaunchSource {
    private static final Pattern VERSION=Pattern.compile("[678]\\.[0-9]+\\.[0-9]+(?:\\.[0-9]+)?");
    private static final Pattern ASSIGN=Pattern.compile("(?m)^\\s*(?:version|version_only|renpy_version)\\s*(?::\\s*str\\s*)?=\\s*[uU]?[\\\"'](?:Ren['’]Py\\s+)?([678]\\.[0-9]+\\.[0-9]+(?:\\.[0-9]+)?)(?:\\+(?:unofficial|nightly))?[\\\"']\\s*(?:#.*)?$");
    static final class Plan {
        final File game, saves, slots, workspace, originalGame;
        final String version, engine, identity;
        Plan(File game,File saves,File slots,String version,String engine){
            this(game,saves,slots,version,engine,null,game,"");
        }
        private Plan(File game,File saves,File slots,String version,String engine,File workspace,File originalGame,String identity){
            this.originalGame=originalGame;
            this.game=game;this.saves=saves;this.slots=slots;this.version=version;this.engine=engine;this.workspace=workspace;this.identity=identity;
        }
    }
    static Plan working(Plan original,File game){return new Plan(game,original.saves,original.slots,original.version,original.engine,game.getParentFile(),original.originalGame,original.identity);}
    static File within(File base,String relative)throws IOException{
        if(relative==null||relative.isEmpty()||relative.length()>4096||relative.indexOf('\\')>=0||relative.indexOf(0)>=0)throw new IOException("Caminho inválido");
        File root=base.getCanonicalFile(), current=root;
        for(String part:relative.split("/",-1)){
            if(part.isEmpty()||part.equals(".")||part.equals(".."))throw new IOException("Caminho inválido");
            current=new File(current,part);
            if(Files.isSymbolicLink(current.toPath())||!current.equals(current.getCanonicalFile()))throw new IOException("Link simbólico não permitido");
        }
        if(!current.getPath().startsWith(root.getPath()+File.separator))throw new IOException("Caminho fora da origem");
        return current;
    }
    private static boolean present(File f){return f!=null&&f.isFile()&&f.length()>0;}
    private static byte[] prefix(File f,int count)throws IOException{
        try(InputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[Math.min(8192,count)];int n;while(out.size()<count&&(n=in.read(b,0,Math.min(b.length,count-out.size())))!=-1)out.write(b,0,n);return out.toByteArray();}
    }
    // Same content validator as discovery and the previous Forja. Retain
    // the new launcher's canonical path, save isolation and archive checks.
    static File gameDirectory(File root)throws IOException{
        if(root==null||!root.isDirectory()||Files.isSymbolicLink(root.toPath()))return null;
        return PcGameValidator.renpy(root.getCanonicalFile());
    }
    static File archiveDirectory(File root,String member)throws IOException{
        root=root.getCanonicalFile();File entry=within(root,member);
        if(!entry.isFile())throw new IOException("Entrada VN ausente");
        File candidate=null;
        for(File p=entry.getParentFile();p!=null&& (p.equals(root)||p.getPath().startsWith(root.getPath()+File.separator));p=p.getParentFile()){
            File game=gameDirectory(p);
            if(game!=null&&entry.getPath().startsWith(game.getPath()+File.separator)){
                if(candidate!=null&&!candidate.equals(game))throw new IOException("Mais de um jogo VN no caminho");
                candidate=game;
            }
            if(p.equals(root))break;
        }
        if(candidate==null)throw new IOException("Arquivos-base VN ausentes");
        return candidate;
    }
    static String parseVersion(String s,boolean plain){
        if(s==null)return "";
        if(plain&&VERSION.matcher(s.trim()).matches())return s.trim();
        Matcher m=ASSIGN.matcher(s);if(!m.find())return "";
        String version=m.group(1);while(m.find())if(!version.equals(m.group(1)))return "";
        return version;
    }
    static String detect(File game)throws IOException{
        File base=game.getName().equalsIgnoreCase("game")?game.getParentFile():game;
        if(base==null)return "";
        String detected="";
        for(String relative:new String[]{"renpy/vc_version.py","renpy/version.py","renpy/__init__.py","renpy/version.txt"}){
            File f=within(base,relative);
            if(!present(f)||f.length()>512*1024)continue;
            byte[] data=prefix(f,512*1024+1);if(data.length>512*1024)continue;
            String v=parseVersion(new String(data,StandardCharsets.UTF_8),relative.endsWith(".txt"));
            if(!v.isEmpty()){if(!detected.isEmpty()&&!detected.equals(v))return "";detected=v;}
        }
        return detected;
    }
    // Generic field/subfolder names must never be accepted as a game title.
    private static boolean genericTitle(String value){
        if(value==null)return true;
        String v=value.trim().toLowerCase(Locale.ROOT);
        return v.isEmpty()||v.equals("version")||v.equals("game")||v.equals("windows")||v.equals("pc")||v.equals("ren'py")||v.equals("renpy");
    }
    // Only literal game metadata; never evaluate Ren'Py expressions or deserialize RPYC.
    static String[] metadata(File game)throws IOException{
        String[] values={"",""};
        boolean[] ambiguous={false,false};
        // Prefer conventional scripts, then a bounded set of other top-level
        // source files. Never execute a script or deserialize compiled RPYC/RPA.
        LinkedHashSet<File> sources=new LinkedHashSet<>();
        for(String folder:new String[]{"","scripts","script","config"}){
            File dir=folder.isEmpty()?game:PcGameValidator.directory(game,folder);
            if(dir==null)continue;
            for(String name:new String[]{"options.rpy","config.rpy","script.rpy"}){
                File source=PcGameValidator.child(dir,name);
                if(source!=null&&source.isFile())sources.add(source);
            }
        }
        File[] children=game.listFiles();
        if(children!=null){
            Arrays.sort(children,Comparator.comparing(File::getName));
            for(File file:children){
                if(sources.size()>=16)break;
                if(file.getName().toLowerCase(Locale.ROOT).endsWith(".rpy")&&file.isFile()&&!Files.isSymbolicLink(file.toPath()))
                    sources.add(within(game,file.getName()));
            }
        }
        long remaining=2L*1024*1024;
        for(File f:sources){
            if(!present(f)||f.length()>512*1024||f.length()>remaining)continue;
            byte[] bytes=prefix(f,512*1024+1);
            if(bytes.length>512*1024||bytes.length>remaining)continue;
            remaining-=bytes.length;
            String text=new String(bytes,StandardCharsets.UTF_8);
            if(text.startsWith("\ufeff"))text=text.substring(1);
            for(int i=0;i<values.length;i++){
                String key=i==0?"name":"version";
                Pattern p=Pattern.compile("(?m)^[ \\t]*(?:define[ \\t]+)?config\\."+key+"[ \\t]*=[ \\t]*(?:(_|__|_p)\\([ \\t]*)?[uU]?([\"'])([^\\r\\n]{0,512}?)\\2[ \\t]*(\\)?)[ \\t]*(?:#.*)?$");
                Matcher m=p.matcher(text);
                while(m.find()){
                    if((m.group(1)==null)!=m.group(4).isEmpty())continue;
                    String raw=m.group(3).trim(),quote=m.group(2);
                    String value=raw.replace("\\"+quote,quote);
                    String plain=raw.replace("\\"+quote,"");
                    if(value.isEmpty()||value.length()>256||plain.indexOf('\\')>=0||plain.contains(quote)||value.indexOf('\ufffd')>=0||value.chars().anyMatch(Character::isISOControl)){
                        ambiguous[i]=true;continue;
                    }
                    if(!values[i].isEmpty()&&!values[i].equals(value))ambiguous[i]=true;
                    else values[i]=value;
                }
            }
        }
        for(int i=0;i<values.length;i++){
            if(ambiguous[i]||genericTitle(values[i]))values[i]="";
        }
        return values;
    }
    private static String hex(byte[] bytes){StringBuilder out=new StringBuilder();for(byte b:bytes)out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();}
    static Plan plan(File game,File privateRoot,String id,String choice)throws Exception{
        if(game==null||!game.isDirectory()||id==null||id.isEmpty()||id.length()>8192)throw new IOException("Jogo VN inválido");
        if(!Arrays.asList("auto","7","8").contains(choice))throw new IOException("Motor VN inválido");
        String digest=hex(MessageDigest.getInstance("SHA-256").digest(("vn\n"+id).getBytes(StandardCharsets.UTF_8)));
        return planAtHome(game,within(privateRoot,digest),id,choice);
    }
    static Plan planAtHome(File game,File dataHome,String id,String choice)throws Exception{
        if(game==null||!game.isDirectory()||id==null||id.isEmpty()||id.length()>8192)throw new IOException("Jogo VN inválido");
        if(!Arrays.asList("auto","7","8").contains(choice))throw new IOException("Motor VN inválido");
        String version=detect(game);
        String engine="auto".equals(choice)?(version.startsWith("7.")?"7":"8"):choice;
        if(new File(dataHome,"Saves/.forja-159").isFile())
            return new Plan(game,within(dataHome,"Saves/RenPy"+engine),within(dataHome,"Slots/RenPy"+engine),version,engine,null,game,id);
        File home=within(dataHome,"RenPy"+engine);
        return new Plan(game,within(home,"Saves"),within(home,"Slots"),version,engine,null,game,id);
    }
}
