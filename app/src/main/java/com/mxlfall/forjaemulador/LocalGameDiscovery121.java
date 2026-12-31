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
        return n.startsWith(".")&&!n.equals(".forja")||n.equals("- dados")||n.equals("- dados dos jogos")||n.equals("- capturas de tela")||n.equals("capturas de tela")||n.equals("covers")||n.equals("capas")||Arrays.asList("bios","saves","slots","confs","backups","traduções","traducoes").contains(n);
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
    // .Forja is the only managed library. A visible legacy directory is
    // ordinary user storage: never select it as a data destination or merge it.
    static boolean library109(String name){return ".Forja".equalsIgnoreCase(name);}
    static File documentsLibrary111(File volume,boolean create)throws IOException{
        File library=documentsLibraryIfPresent(volume);
        if(library!=null)return library;
        if(!create)throw new IOException("Pasta .Forja indisponível");
        File docs=ensureDirectory139(volume,"Documents");
        return ensureDirectory139(docs,".Forja");
    }
    // Read-only check used by discovery; do not create any save folders.
    static File documentsLibraryIfPresent(File volume)throws IOException{
        if(volume==null||!safe(volume)||!volume.isDirectory()||!volume.canRead())throw new IOException("Volume indisponível");
        File docs=existingDirectory(volume,"Documents");
        return docs==null?null:existingDirectory(docs,".Forja");
    }
    static File existingDirectory(File parent,String name)throws IOException{
        if(parent==null)return null;
        if(!safe(parent)||!parent.isDirectory()||!parent.canRead())throw new IOException("Pasta indisponível");
        File[] entries=parent.listFiles();
        if(entries==null)throw new IOException("Pasta indisponível");
        File found=null;
        for(File f:entries)if(name.equalsIgnoreCase(f.getName())){
            if(found!=null||!safe(f)||!f.isDirectory()||!f.canRead())throw new IOException("Pasta inválida");
            found=f;
        }
        return found;
    }
    // A missing child is different from an unreadable parent, a file
    // occupying the name, a symbolic link, or ambiguous casing. Only a
    // confirmed absence permits mkdir; a listing failure never does.
    static File ensureDirectory139(File parent,String name)throws IOException{
        if(parent==null||name==null||name.isEmpty()||name.equals(".")||name.equals("..")||
            name.indexOf('/')>=0||name.indexOf('\\')>=0||name.indexOf(0)>=0)throw new IOException("Nome de pasta inválido");
        File existing=existingDirectory(parent,name);
        if(existing!=null)return existing;
        File requested=new File(parent,name);
        if(!safe(requested)||java.nio.file.Files.isSymbolicLink(requested.toPath()))throw new IOException("Pasta inválida");
        // Recheck after mkdir (also handles a concurrent creation).
        requested.mkdir();
        File created=existingDirectory(parent,name);
        if(created==null)throw new IOException("Não foi possível criar a pasta de dados.");
        return created;
    }
    static final class MissingLibrary139 extends IOException{
        MissingLibrary139(){super("A pasta .Forja selecionada ainda não existe.");}
    }
    // Only the foreground may repair a confirmed missing selected root at
    // the SAME location on the SAME mounted volume. Never switch to another
    // library or create parents of a detached/renamed selection.
    static File selectedLibrary139(Map<String,File> volumes,File target,boolean repairMissing)throws IOException{
        if(target==null||!library109(target.getName())||!safe(target)||java.nio.file.Files.isSymbolicLink(target.toPath())||
            volumes.values().stream().noneMatch(volume->!target.equals(volume)&&within(volume,target)))
            throw new IOException("Pasta .Forja fora dos volumes autorizados");
        File parent=target.getParentFile();
        File existing=existingDirectory(parent,target.getName());
        if(existing!=null)return existing;
        if(!repairMissing)throw new MissingLibrary139();
        // Do not hide a relocated library by silently starting a second one.
        for(File volume:volumes.values()){
            File docs=documentsLibraryIfPresent(volume),direct=existingDirectory(volume,".Forja");
            if(docs!=null||direct!=null){
                File appeared=existingDirectory(parent,target.getName());
                if(appeared!=null)return appeared;
                throw new IOException("Outra pasta .Forja já existe; o destino selecionado não foi recriado.");
            }
        }
        return ensureDirectory139(parent,target.getName());
    }
    /** Independently probe each attached volume. One vendor/SD mount with an
     * unreadable Documents does not erase a verified hidden library elsewhere. */
    static List<File> existingLibraries149(Map<String,File> volumes)throws IOException{
        List<File> found=new ArrayList<>();IOException unavailable=null;
        for(File volume:volumes.values()){
            for(boolean documents:new boolean[]{true,false})try{
                File library=documents?documentsLibraryIfPresent(volume):existingDirectory(volume,".Forja");
                if(library!=null&&!found.contains(library))found.add(library);
            }catch(IOException failure){unavailable=failure;}
        }
        // Absence must be proved before a new library is manufactured.
        if(found.isEmpty()&&unavailable!=null)throw unavailable;
        return found;
    }
    static List<File> defaultLibraries(File volume){
        List<File> libraries=new ArrayList<>();
        for(File parent:new File[]{PcGameValidator.directory(volume,"Documents"),volume}){
            File library=PcGameValidator.directory(parent,".Forja");
            if(library!=null&&library.canRead())libraries.add(library);
        }
        return libraries;
    }
    // Discovery and saving must agree on the conventional hidden roots.
    // Once a destination is chosen, retain its volume-qualified ID even if
    // the card is removed or another library appears. Never invent a second
    // save set or migrate the ordinary (visible) Forja directory.
    static final class LibraryChoice139 extends IOException {
        final List<File> roots;
        LibraryChoice139(List<File> roots){
            super("Mais de uma pasta .Forja encontrada. Escolha onde os dados devem ficar.");
            this.roots=Collections.unmodifiableList(new ArrayList<>(roots));
        }
    }
    static String libraryId139(Map<String,File> volumes,File library)throws IOException{
        if(!safe(library)||!library.isDirectory()||!library109(library.getName()))throw new IOException("Pasta .Forja inválida");
        for(Map.Entry<String,File> entry:volumes.entrySet()){
            File volume=entry.getValue(),parent=library.getParentFile();
            if(parent.equals(volume))return entry.getKey()+":"+library.getName();
            if(parent.getParentFile()!=null&&parent.getParentFile().equals(volume)&&"Documents".equalsIgnoreCase(parent.getName()))
                return entry.getKey()+":"+parent.getName()+"/"+library.getName();
        }
        throw new IOException("Pasta .Forja fora dos volumes autorizados");
    }
    static File dataLibrary139(Map<String,File> volumes,String pinned,boolean create)throws IOException{
        return dataLibrary139(volumes,pinned,create,false);
    }
    static File dataLibrary139(Map<String,File> volumes,String pinned,boolean create,boolean repairMissing)throws IOException{
        if(pinned!=null&&!pinned.isEmpty()){
            int colon=pinned.indexOf(':');
            if(colon<=0)throw new IOException("Destino .Forja inválido");
            String volumeId=pinned.substring(0,colon),relative=pinned.substring(colon+1);
            String[] parts=relative.split("/",-1);
            if(!(parts.length==1&&library109(parts[0])||parts.length==2&&"Documents".equalsIgnoreCase(parts[0])&&library109(parts[1])))
                throw new IOException("Destino .Forja inválido");
            File volume=null;
            for(Map.Entry<String,File> entry:volumes.entrySet())if(volumeId.equalsIgnoreCase(entry.getKey())){volume=entry.getValue();break;}
            if(volume!=null){
                File parent=parts.length==1?volume:existingDirectory(volume,parts[0]);
                if(parent!=null)return selectedLibrary139(volumes,new File(parent,parts[parts.length-1]),create&&repairMissing);
            }
            throw new IOException("A pasta .Forja selecionada está indisponível. Reconecte o cartão ou autorize o destino correto.");
        }
        List<File> found=existingLibraries149(volumes);
        if(found.size()>1)throw new LibraryChoice139(found);
        if(found.size()==1)return found.get(0);
        if(!create)return null;
        File primary=volumes.get("primary");
        if(primary==null)throw new IOException("Memória interna indisponível");
        return documentsLibrary111(primary,true);
    }
    /** Test the actual filesystem rather than treating canWrite as proof that
     * native engines can publish a file. Never touch a pre-existing file. */
    static void verifyWritable139(File directory)throws IOException{
        if(!safe(directory)||!directory.isDirectory()||!directory.canRead())throw new IOException("Pasta de dados sem acesso");
        // Android storage providers can report conservative access metadata.
        // The actual exclusive create/write/sync/delete is the write test.
        File probe=File.createTempFile(".forja-write-", ".tmp", directory);
        try{
            try(FileOutputStream stream=new FileOutputStream(probe)){stream.write(1);stream.getFD().sync();}
            if(probe.length()!=1)throw new IOException("Gravação não confirmada");
        }finally{
            if(!probe.delete()&&probe.exists())throw new IOException("Não foi possível limpar a verificação de gravação");
        }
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
        // Shared suffixes. A valid cartridge header takes priority over a
        // folder hint. CUE tracks have already been resolved by rom().
        if((ext.equals("rom")||ext.equals("bin"))&&extensions.containsKey("coleco")){
            for(String candidate:new String[]{"coleco","intv"}){
                if(!extensions.getOrDefault(candidate,Collections.emptySet()).contains(ext))continue;
                try{Classic158.inspect(candidate,file);return candidate;}
                catch(IOException ignored){}
            }
            if(ext.equals("rom")||preferred.equals("coleco"))return "";
        }
        if((ext.equals("cue")||ext.equals("iso")||ext.equals("m3u"))&&(extensions.containsKey("cd")||extensions.containsKey("pcecd")||extensions.containsKey("x68"))){
            try{
                String detected=Classic158.discHint(file);
                if(!detected.isEmpty())return extensions.containsKey(detected)?detected:"";
            }catch(IOException invalid){return "";}
        }
        if((ext.equals("cue")||ext.equals("m3u"))&&preferred.isEmpty()){
            for(File p=file.getParentFile();p!=null;p=p.getParentFile()){
                String hint=folders.get(p.getName().toLowerCase(Locale.ROOT));
                if(hint!=null&&extensions.getOrDefault(hint,Collections.emptySet()).contains(ext))return hint;
            }
            return extensions.containsKey("ps1")?"ps1":"";
        }
        // Prefer disc evidence to an unrelated category selected in the UI.
        // A PSP ISO and a PS1 ISO have the same extension.
        if(extensions.containsKey("psp")&&Arrays.asList("iso","cso","pbp").contains(ext)){
            try{PspImage140.inspect(file);return "psp";}
            catch(IOException invalid){
                if("psp".equals(preferred))return "psp"; // surface the specific reason in localGroup121
            }
        }
        if(extensions.getOrDefault(preferred,Collections.emptySet()).contains(ext))return preferred;
        ArrayList<String> candidates=new ArrayList<>();
        for(Map.Entry<String,Set<String>> row:extensions.entrySet())
            if(!Arrays.asList("vn","rpgm","construct","tyrano","twine","html5","electron").contains(row.getKey())&&row.getValue().contains(ext))candidates.add(row.getKey());
        candidates.remove("psp");
        if(preferred.isEmpty()&&candidates.contains("ps1")&&Arrays.asList("bin","iso","img").contains(ext)){
            try(java.io.RandomAccessFile in=new java.io.RandomAccessFile(file,"r")){
                for(int offset:new int[]{32768,37648,37656}){
                    in.seek(offset+8);byte[] id=new byte[11];in.readFully(id);
                    if("PLAYSTATION".equals(new String(id,StandardCharsets.US_ASCII)))return "ps1";
                }
            }catch(IOException ignored){}
            candidates.remove("ps1");
        }
        if(ext.equals("bin")&&preferred.isEmpty())return "";
        if(candidates.size()==1)return candidates.get(0);
        for(File p=file.getParentFile();p!=null;p=p.getParentFile()){
            String hint=folders.get(p.getName().toLowerCase(Locale.ROOT));
            if(candidates.contains(hint))return hint;
        }
        return "";
    }
    /** Per-directory index for automatic scans only. Built at most once for
     * BIN/PS1 candidates, rather than listing and parsing every disk per ROM. */
    static final class DiscIndex135 {
        final File parent;
        final File[] entries;
        final java.util.function.BooleanSupplier stopped;
        private Set<String> cueTracks,playlistDiscs,localNames;
        DiscIndex135(File parent,File[] entries,java.util.function.BooleanSupplier stopped){
            this.parent=parent;this.entries=entries;this.stopped=stopped;
        }
        private void check()throws InterruptedIOException{
            if(stopped.getAsBoolean())throw new InterruptedIOException("Busca interrompida");
        }
        boolean contains(File file,boolean cue)throws InterruptedIOException{
            check();
            if(!parent.equals(file.getParentFile()))return false;
            Set<String> names=cue?cueTracks:playlistDiscs;
            if(names==null){
                // Only retain names that exist in this listing. Arbitrarily long
                // playlists cannot fill the cache with nonexistent paths.
                if(localNames==null){
                    Set<String> listed=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                    for(File entry:entries){check();listed.add(entry.getName());}
                    localNames=listed;
                }
                names=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                for(File entry:entries){
                    check();
                    if(!extension(entry).equals(cue?"cue":"m3u")||!safe(entry)||!entry.isFile()||
                        entry.length()>(cue?262144:65536))continue;
                    try{
                        if(cue){
                            Matcher m=CUE.matcher(new String(java.nio.file.Files.readAllBytes(entry.toPath()),StandardCharsets.UTF_8));
                            while(m.find()){check();String name=m.group(1)!=null?m.group(1):m.group(2);if(localNames.contains(name))names.add(name);}
                        }else for(String line:java.nio.file.Files.readAllLines(entry.toPath(),StandardCharsets.UTF_8)){
                            check();String name=line.replace("\ufeff","").trim();if(localNames.contains(name))names.add(name);
                        }
                    }catch(InterruptedIOException cancelled){throw cancelled;}
                    catch(IOException ignored){}
                }
                if(cue)cueTracks=names;else playlistDiscs=names;
            }
            return names.contains(file.getName());
        }
    }
    /** The native picker offers both an individual item and a folder button.
     * Accept an unambiguous loose ROM inside a selected directory; never
     * combine two games or let an unrelated ancestor take over an explicit console.
     */
    static Game manualSelection149(File chosen,File boundary,Map<String,Set<String>> extensions,Map<String,String> folders,String preferred)throws IOException{
        if(!safe(chosen)||!within(boundary,chosen))throw new IOException("Origem fora do armazenamento autorizado");
        if(chosen.isFile()&&extensions.containsKey("psp")&&Arrays.asList("iso","cso","pbp").contains(extension(chosen))){
            try{PspImage140.inspect(chosen);return new Game("psp","",chosen,chosen);}
            catch(IOException invalid){
                String folder=chosen.getParentFile().getName().toLowerCase(Locale.ROOT);
                if("psp".equals(preferred)||"psp".equals(folders.get(folder))||extension(chosen).equals("cso"))throw invalid;
            }
        }
        if(preferred.isEmpty()||Arrays.asList("vn","rpgm","construct","tyrano","twine","html5","electron").contains(preferred)){
            Game pc=pcForSelection(chosen,boundary);
            if(pc!=null&&(preferred.isEmpty()||preferred.equals(pc.system)))return pc;
        }
        if(chosen.isFile())return rom(chosen,extensions,folders,preferred,true);
        if(!chosen.isDirectory())return null;
        Map<String,Game> games=new LinkedHashMap<>();
        for(File item:children(chosen)){
            if(!item.isFile()||ignored(item))continue;
            Game game=rom(item,extensions,folders,preferred,true);
            if(game==null||!preferred.isEmpty()&&!preferred.equals(game.system))continue;
            games.put(game.system+":"+game.root.getCanonicalPath(),game);
            if(games.size()>1)throw new IOException("A pasta contém vários jogos. Selecione o arquivo desejado.");
        }
        return games.isEmpty()?null:games.values().iterator().next();
    }
    static Game rom(File chosen,Map<String,Set<String>> extensions,Map<String,String> folders,String preferred,boolean manual){
        try{return rom(chosen,extensions,folders,preferred,manual,null);}
        catch(InterruptedIOException impossible){return null;}
    }
    static Game rom(File chosen,Map<String,Set<String>> extensions,Map<String,String> folders,String preferred,boolean manual,DiscIndex135 index)throws InterruptedIOException{
        if(!safe(chosen)||!chosen.isFile()||chosen.length()==0)return null;
        String ext=extension(chosen);
        if(Arrays.asList("zip","rar","7z","tar","gz").contains(ext))return null;
        if(ext.equals("bin")){
            if(!manual&&index!=null&&index.contains(chosen,true))return null;
            File cue=!manual&&index!=null?null:cueFor(chosen);
            if(cue!=null){if(!manual)return null;chosen=cue;}
        }
        String system=classify(chosen,extensions,folders,preferred);
        if("j2me".equals(system)){
            try{
                // JAD and JAR represent one suite and get one canonical identity.
                File suite=Midlet158.inspect(chosen).jar;
                return safe(suite)?new Game(system,"MIDP",suite,suite):null;
            }catch(IOException e){return null;}
        }
        if(system.isEmpty())return null;
        if(!manual&&(system.equals("ps1")||Classic158.disc(system)||"x68".equals(system))&&!ext.equals("m3u")){
            if(index!=null){if(index.contains(chosen,false))return null;}
            else for(File f:children(chosen.getParentFile()))if(extension(f).equals("m3u")&&safe(f)&&f.isFile()&&f.length()<=65536){
                try{
                    for(String line:java.nio.file.Files.readAllLines(f.toPath(),StandardCharsets.UTF_8))
                        if(line.replace("\ufeff","").trim().equalsIgnoreCase(chosen.getName()))return null;
                }catch(IOException ignored){}
            }
        }
        return new Game(system,"",chosen,chosen);
    }
}
