package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

/** Local discovery: no execution, copying, deletion or archive extraction. */
final class LocalGameDiscovery121 {
    static final class Game {
        final String system,engine;
        final File root,entry;
        Game(String system,String engine,File root,File entry){this.system=system;this.engine=engine;this.root=root;this.entry=entry;}
    }
    static String extension(File f){String n=f.getName();int i=n.lastIndexOf('.');return i<0?"":n.substring(i+1).toLowerCase(Locale.ROOT);}
    static boolean safe(File f){return f!=null&&PcGameValidator.safe(f);}
    static File[] children(File dir){
        if(!safe(dir)||!dir.isDirectory())return new File[0];
        File[] list=dir.listFiles();if(list==null)return new File[0];
        Arrays.sort(list,Comparator.comparing(File::getName,String.CASE_INSENSITIVE_ORDER));return list;
    }
    static boolean ignored(File f){
        String n=f.getName().toLowerCase(Locale.ROOT);
        return n.startsWith(".")&&!n.equals(".forja")||n.equals("- dados")||n.equals("- dados dos jogos")||n.equals("- capturas de tela")||n.equals("capturas de tela")||n.equals("covers")||n.equals("capas")||Arrays.asList("saves","slots","confs","backups","traduções","traducoes").contains(n);
    }
    // Reuse the directory listing. A negative result skips expensive repeated
    // scans for absent markers. Only the full validator can accept a game.
    static boolean mayContainPc(File[] entries){
        for(File file:entries){
            String name=file.getName().toLowerCase(Locale.ROOT);
            switch(name){
                case "game":case "www":case "index.html":case "game.ini":case "rpg_rt.ldb":return true;
            }
            if(name.endsWith(".rpy")||name.endsWith(".rpyc")||name.endsWith(".rpa"))return true;
        }
        return false;
    }
    static Game pc(File root)throws IOException{
        if(!safe(root)||!root.isDirectory())return null;
        File content=VnLaunchSource.gameDirectory(root);
        String rpg=PcGameValidator.rpg(root);
        if(content!=null&&!rpg.isEmpty())return null;
        if(content!=null){
            File entry=null;
            for(File f:children(content)){
                if(PcGameValidator.script(f)||"rpa".equals(extension(f))&&PcGameValidator.rpa(f)){
                    if(entry==null)entry=f;
                    if(f.getName().matches("(?i)script\\.rpyc?")){entry=f;break;}
                }
            }
            if(entry!=null)return new Game("vn","Ren’Py (automático)",root,entry);
        }
        if(!rpg.isEmpty()){
            File entry=PcGameValidator.child(root,"Game.exe");
            if(entry==null||!entry.isFile())entry=PcGameValidator.child(root,"Game.ini");
            if(entry==null||!entry.isFile())entry=PcGameValidator.child(root,"RPG_RT.exe");
            if(entry==null||!entry.isFile())entry=PcGameValidator.child(root,"index.html");
            if(entry==null||!entry.isFile()){
                File www=PcGameValidator.directory(root,"www");if(www!=null)entry=PcGameValidator.child(www,"index.html");
            }
            if(entry==null||!entry.isFile())entry=PcGameValidator.child(root,"RPG_RT.ldb");
            if(entry!=null&&entry.isFile())return new Game("rpgm",rpg,root,entry);
        }
        return null;
    }
    static boolean within(File root,File f){
        return f.equals(root)||f.getPath().startsWith(root.getPath()+File.separator);
    }
    // Without a selected SAF tree, only probe the two known library locations.
    // The caller has already verified read access to the mounted volume.
    static boolean library109(String name){return ".Forja".equalsIgnoreCase(name)||"Forja".equalsIgnoreCase(name);}
    static final class TwoLibraries extends IOException {
        TwoLibraries(){super("Escolha a pasta de dados do Forja.");}
    }
    // Recognize a user-created visible library before the first initialization.
    // A folder with just the word Forja in its name is not a managed destination.
    static boolean managedVisible113(File visible){
        if(visible==null)return false;
        for(String child:new String[]{"- Dados","Nintendo","Sony","PC","Visual Novel","RPG Maker","- Capturas de Tela"})
            if(PcGameValidator.directory(visible,child)!=null)return true;
        return false;
    }
    static File documentsLibrary111(File volume,boolean create)throws IOException{
        return documentsLibrary113(volume,create,"");
    }
    static File documentsLibrary113(File volume,boolean create,String chosen)throws IOException{
        if(volume==null||!safe(volume)||!volume.isDirectory())throw new IOException("Volume indisponível");
        File docs=PcGameValidator.directory(volume,"Documents");
        if(docs==null&&create){
            docs=new File(volume,"Documents");
            if((!docs.mkdir()&&!docs.isDirectory())||!safe(docs))throw new IOException("Documentos indisponível");
        }
        if(docs==null||!safe(docs))throw new IOException("Documentos indisponível");
        File hidden=PcGameValidator.directory(docs,".Forja"),visible=PcGameValidator.directory(docs,"Forja");
        if(!chosen.isEmpty()){
            File selected=".Forja".equals(chosen)?hidden:"Forja".equals(chosen)?visible:null;
            if(selected==null)throw new IOException("Biblioteca selecionada indisponível");
            return selected;
        }
        if(managedVisible113(visible)){
            if(hidden!=null)throw new TwoLibraries();
            return visible;
        }
        if(hidden==null&&create){
            hidden=new File(docs,".Forja");
            if((!hidden.mkdir()&&!hidden.isDirectory())||!safe(hidden))throw new IOException("Não foi possível criar Documents/.Forja.");
        }
        if(hidden==null||!safe(hidden))throw new IOException("Pasta do Forja indisponível");
        return hidden;
    }
    static List<File> defaultLibraries(File volume){
        List<File> libraries=new ArrayList<>();
        for(File parent:new File[]{PcGameValidator.directory(volume,"Documents"),volume}){
            File library=PcGameValidator.directory(parent,".Forja");
            File visible=PcGameValidator.directory(parent,"Forja");
            // Read both when present. Never combine their saves or write during discovery.
            if(library!=null&&library.canRead())libraries.add(library);
            if(managedVisible113(visible)&&visible.canRead())libraries.add(visible);
        }
        return libraries;
    }
    // As in the original Forja, start from the console folders, never the
    // whole device. Also accept libraries with the console directly under .Forja.
    // Resolve the platform from the first two components, never from an
    // arbitrary directory farther down a path or a ZIP member.
    static File archiveConsole112(File library,File file){
        if(!safe(library)||!library109(library.getName())||!safe(file)||!file.isFile()||
            !within(library,file)||!Arrays.asList("zip","7z","rar").contains(extension(file)))return null;
        File current=file.getParentFile();
        for(int depth=0;depth<=60&&current!=null&&!current.equals(library);depth++){
            File parent=current.getParentFile();
            if(ignored(current)||current.getName().equalsIgnoreCase("Controles")||parent==null)return null;
            if(library.equals(parent.getParentFile()))return ignored(parent)?null:current;
            current=parent;
        }
        return null;
    }
    static List<File> pcFolders(File root,String system){
        if(!safe(root)||!root.isDirectory()||!library109(root.getName()))return Collections.emptyList();
        String folder="vn".equals(system)?"Visual Novel":"rpgm".equals(system)?"RPG Maker":null;
        if(folder==null)return Collections.emptyList();
        List<File> folders=new ArrayList<>();
        for(File parent:new File[]{PcGameValidator.directory(root,"PC"),root}){
            File console=PcGameValidator.directory(parent,folder);
            if(console!=null)folders.add(console);
        }
        return folders;
    }
    // A short foreground check of unpacked games. Once a game is identified,
    // never treat its game/, www/ or engine resources as separate titles.
    static int discoverPc(File folder,String system,int depth,int remaining,
                           java.util.function.BooleanSupplier cancelled,List<Game> found)throws IOException{
        if(cancelled.getAsBoolean()||remaining<=0||!safe(folder)||ignored(folder))return remaining;
        remaining--;
        Game game=pc(folder);
        if(game!=null){
            if(game.system.equals(system))found.add(game);
            return remaining;
        }
        if(depth>=6||remaining<=0)return remaining;
        for(File child:children(folder)){
            if(cancelled.getAsBoolean()||remaining<=0)break;
            if(child.isDirectory()&&!ignored(child)){
                remaining=discoverPc(child,system,depth+1,remaining,cancelled,found);
            }
        }
        return remaining;
    }
    static Game pcForSelection(File chosen,File boundary)throws IOException{
        if(!safe(chosen)||!within(boundary,chosen))return null;
        for(File p=chosen.isDirectory()?chosen:chosen.getParentFile();p!=null&&within(boundary,p);p=p.getParentFile()){
            Game game=pc(p);
            if(game!=null){
                // A selection in a wrapper's game/ directory must retain the
                // wrapper (engine files and identity), not just the scripts.
                File parent=p.getParentFile();
                if(parent!=null&&within(boundary,parent)){
                    Game outer=pc(parent);
                    if(outer!=null&&outer.system.equals(game.system)&&outer.entry.equals(game.entry))return outer;
                }
                return game;
            }
            if(p.equals(boundary))break;
        }
        return null;
    }
    private static final Pattern CUE=Pattern.compile("(?im)^\\s*FILE\\s+(?:\"([^\"]+)\"|([^\\s]+))\\s+");
    static boolean references(File cue,File track){
        if(!safe(cue)||!safe(track)||!cue.isFile()||cue.length()>262144||!cue.getParentFile().equals(track.getParentFile()))return false;
        try{
            String text=new String(java.nio.file.Files.readAllBytes(cue.toPath()),StandardCharsets.UTF_8);
            Matcher m=CUE.matcher(text);
            while(m.find()){
                String path=m.group(1)!=null?m.group(1):m.group(2);
                if(path.equalsIgnoreCase(track.getName()))return true;
            }
        }catch(IOException ignored){}
        return false;
    }
    static File cueFor(File track){
        for(File f:children(track.getParentFile()))if(extension(f).equals("cue")&&references(f,track))return f;
        return null;
    }
    static String classify(File file,Map<String,Set<String>> extensions,Map<String,String> folders,String preferred){
        String ext=extension(file);
        if(ext.equals("cue")&&preferred.isEmpty()){
            for(File p=file.getParentFile();p!=null;p=p.getParentFile()){
                String hint=folders.get(p.getName().toLowerCase(Locale.ROOT));
                if(hint!=null&&extensions.getOrDefault(hint,Collections.emptySet()).contains(ext))return hint;
            }
            return extensions.containsKey("ps1")?"ps1":"";
        }
        if(extensions.getOrDefault("psp",Collections.emptySet()).contains(ext)&&
            (preferred.isEmpty()||"psp".equals(preferred))&&PspMetadata117.accepts(file))return "psp";
        if("psp".equals(preferred))return "";
        if(extensions.getOrDefault(preferred,Collections.emptySet()).contains(ext))return preferred;
        ArrayList<String> candidates=new ArrayList<>();
        for(Map.Entry<String,Set<String>> row:extensions.entrySet())
            if(!Arrays.asList("vn","rpgm","construct","tyrano","twine","html5","electron").contains(row.getKey())&&row.getValue().contains(ext))candidates.add(row.getKey());
        if(preferred.isEmpty()&&candidates.contains("ps1")&&Arrays.asList("bin","iso","img").contains(ext)){
            try(java.io.RandomAccessFile in=new java.io.RandomAccessFile(file,"r")){
                for(int offset:new int[]{32768,37648,37656}){
                    in.seek(offset+8);byte[] id=new byte[11];in.readFully(id);
                    if("PLAYSTATION".equals(new String(id,StandardCharsets.US_ASCII)))return "ps1";
                }
            }catch(IOException ignored){}
            candidates.remove("ps1");
        }
        candidates.remove("psp");
        if(ext.equals("bin")&&preferred.isEmpty())return "";
        if(candidates.size()==1)return candidates.get(0);
        for(File p=file.getParentFile();p!=null;p=p.getParentFile()){
            String hint=folders.get(p.getName().toLowerCase(Locale.ROOT));
            if(candidates.contains(hint))return hint;
        }
        return "";
    }
    static Game rom(File chosen,Map<String,Set<String>> extensions,Map<String,String> folders,String preferred,boolean manual){
        if(!safe(chosen)||!chosen.isFile()||chosen.length()==0)return null;
        String ext=extension(chosen);
        if(Arrays.asList("zip","rar","7z","tar","gz").contains(ext))return null;
        if(ext.equals("bin")){
            File cue=cueFor(chosen);
            if(cue!=null){if(!manual)return null;chosen=cue;}
        }
        String system=classify(chosen,extensions,folders,preferred);
        if(system.isEmpty())return null;
        if(!manual&&system.equals("ps1")&&!ext.equals("m3u")){
            for(File f:children(chosen.getParentFile()))if(extension(f).equals("m3u")&&f.length()<=65536){
                try{
                    for(String line:java.nio.file.Files.readAllLines(f.toPath(),StandardCharsets.UTF_8))
                        if(line.replace("\ufeff","").trim().equalsIgnoreCase(chosen.getName()))return null;
                }catch(IOException ignored){}
            }
        }
        return new Game(system,"",chosen,chosen);
    }
}
