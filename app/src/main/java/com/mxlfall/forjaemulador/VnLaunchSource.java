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
        final File game, saves, slots, workspace;
        final String version, engine;
        Plan(File game,File saves,File slots,String version,String engine){
            this(game,saves,slots,version,engine,null);
        }
        private Plan(File game,File saves,File slots,String version,String engine,File workspace){
            this.game=game;this.saves=saves;this.slots=slots;this.version=version;this.engine=engine;this.workspace=workspace;
        }
    }
    static Plan working(Plan original,File game){return new Plan(game,original.saves,original.slots,original.version,original.engine,game.getParentFile());}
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
    private static List<File> children(File root)throws IOException{
        if(!root.isDirectory()||Files.isSymbolicLink(root.toPath()))return Collections.emptyList();
        List<File> result=new ArrayList<>();
        try(DirectoryStream<Path> stream=Files.newDirectoryStream(root.toPath())){
            int count=0;
            for(Path p:stream){
                if(++count>12000)throw new IOException("Muitos arquivos na pasta VN");
                if(Files.isSymbolicLink(p))continue;
                File file=p.toFile();
                if(file.equals(file.getCanonicalFile()))result.add(file);
            }
        }
        return result;
    }
    private static File child(File root,String name)throws IOException{
        File found=null;
        for(File f:children(root))if(f.getName().equalsIgnoreCase(name)){
            if(found!=null)throw new IOException("Nomes ambíguos na pasta VN");
            found=f;
        }
        return found;
    }
    private static boolean present(File f){return f!=null&&f.isFile()&&f.length()>0;}
    private static byte[] prefix(File f,int count)throws IOException{
        try(InputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[Math.min(8192,count)];int n;while(out.size()<count&&(n=in.read(b,0,Math.min(b.length,count-out.size())))!=-1)out.write(b,0,n);return out.toByteArray();}
    }
    private static boolean begins(File f,String s)throws IOException{
        return Arrays.equals(prefix(f,s.length()),s.getBytes(StandardCharsets.US_ASCII));
    }
    private static boolean script(File f)throws IOException{
        if(!present(f))return false;
        String n=f.getName().toLowerCase(Locale.ROOT);
        if(n.endsWith(".rpy"))return true;
        if(!n.endsWith(".rpyc"))return false;
        if(begins(f,"RENPY RPC2"))return true;
        byte[] b=prefix(f,2);
        if(b.length!=2)return false;
        int a=b[0]&255,z=b[1]&255;
        return (a&15)==8&&(a>>4)<=7&&((a*256+z)%31)==0;
    }
    private static boolean rpa(File f)throws IOException{
        if(!present(f)||f.length()<20)return false;
        for(String v:new String[]{"RPA-2.0 ","RPA-3.0 ","RPA-3.2 ","RPA-4.0 "})if(begins(f,v))return true;
        return false;
    }
    private static boolean engineEvidence(File root)throws IOException{
        File renpy=child(root,"renpy");
        if(renpy==null||!renpy.isDirectory())return false;
        if(!present(child(renpy,"__init__.py"))&&!present(child(renpy,"__init__.pyc"))&&!present(child(renpy,"bootstrap.py")))return false;
        for(File f:children(root)){
            String n=f.getName().toLowerCase(Locale.ROOT);
            if(present(f)&&(n.endsWith(".exe")||n.endsWith(".sh")||n.endsWith(".py")))return true;
        }
        return false;
    }
    private static final Pattern START_LABEL=Pattern.compile("(?m)^[ \\t]*label[ \\t]+start[ \\t]*(?:\\([^\\r\\n)]*\\))?[ \\t]*:[ \\t]*(?:#[^\\r\\n]*)?\\r?$");
    private static boolean startsGame(File f)throws IOException{
        return f.getName().toLowerCase(Locale.ROOT).endsWith(".rpy")&&START_LABEL.matcher(new String(prefix(f,262144),StandardCharsets.UTF_8)).find();
    }
    private static boolean content(File dir,boolean engine)throws IOException{
        boolean options=false,screen=false,entry=false,other=false,archive=false;
        Set<String> scripts=new HashSet<>();
        for(File f:children(dir)){
            String n=f.getName().toLowerCase(Locale.ROOT);
            if(n.endsWith(".rpa")&&rpa(f))archive=true;
            if(!script(f))continue;
            scripts.add(n.replaceFirst("\\.rpyc?$",""));
            if(n.matches("options\\.rpyc?"))options=true;
            else if(n.matches("(screens|gui)\\.rpyc?"))screen=true;
            else {other=true;if(n.matches("script\\.rpyc?")||startsGame(f))entry=true;}
        }
        return options&&screen&&(other||archive)||entry&&scripts.size()>=3&&(options||screen)||engine&&(archive||other&&scripts.size()>=2);
    }
    static File gameDirectory(File root)throws IOException{
        if(root==null||!root.isDirectory()||Files.isSymbolicLink(root.toPath()))return null;
        root=root.getCanonicalFile();
        boolean engine=engineEvidence(root);
        File nested=child(root,"game");
        if(nested!=null&&nested.isDirectory()&&content(nested,engine))return nested;
        return content(root,engine)?root:null;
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
    private static String hex(byte[] bytes){StringBuilder out=new StringBuilder();for(byte b:bytes)out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();}
    static Plan plan(File game,File privateRoot,String id,String choice)throws Exception{
        if(game==null||!game.isDirectory()||id==null||id.isEmpty()||id.length()>4096)throw new IOException("Jogo VN inválido");
        if(!Arrays.asList("auto","7","8").contains(choice))throw new IOException("Motor VN inválido");
        String version=detect(game);
        String engine="auto".equals(choice)?(version.startsWith("7.")?"7":"8"):choice;
        String digest=hex(MessageDigest.getInstance("SHA-256").digest(("vn\n"+id).getBytes(StandardCharsets.UTF_8)));
        File home=within(privateRoot,digest+"/RenPy"+engine);
        return new Plan(game,within(home,"Saves"),within(home,"Slots"),version,engine);
    }
}
