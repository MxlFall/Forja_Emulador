package com.mxlfall.forjaemulador;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
public final class VnLaunchSourceTest {
    static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    static void put(File root,String path,String content)throws Exception{
        File f=new File(root,path);Files.createDirectories(f.getParentFile().toPath());Files.write(f.toPath(),content.getBytes(StandardCharsets.UTF_8));
    }
    static void rejected(File root,String path)throws Exception{
        try{VnLaunchSource.within(root,path);throw new AssertionError("Accepted "+path);}catch(IOException expected){}
    }
    static void managedLibrary(File root,File outside)throws Exception{
        File library=new File(root,"Documents/.Forja");
        check(LocalGameDiscovery121.documentsLibrary111(root,true).equals(library),"direct storage startup");
        check(LocalGameDiscovery121.documentsLibrary111(root,false).equals(library),"reuse direct storage");
        File extra=Files.createTempDirectory(root.toPath(),"case").toFile();
        File custom=new File(extra,"documents/.forja");
        check(custom.mkdirs()&&LocalGameDiscovery121.documentsLibrary111(extra,true).equals(custom),"reuse lowercase library");
        File console=new File(library,"PC/Visual Novel");
        for(String name:new String[]{"Meu Jogo","Coleção/Outro","Coleção/Temporada/Episódio/VN","- Dados dos Jogos/Cópia",".privado"}){
            File title=new File(console,name);
            put(title,"game/script.rpy","label start:\n    return\n");
            put(title,"game/options.rpy","define config.name = 'Exemplo'");
            put(title,"game/screens.rpy","screen test():\n    pass");
        }
        put(console,"arquivo.zip","not a game directory");
        for(String ext:new String[]{"ZIP","7z","rar"}){
            String rel="Coleção/Temporada/Título."+ext;
            put(console,rel,"archive fixture");
            check(console.equals(LocalGameDiscovery121.archiveConsole112(library,new File(console,rel))),"nested archive "+ext);
            for(String prefix:new String[]{"- Dados dos Jogos/",".cache/","Controles/"}){
                put(console,prefix+rel,"ignore");
                check(LocalGameDiscovery121.archiveConsole112(library,new File(console,prefix+rel))==null,"ignored archive "+prefix);
            }
        }
        put(outside,"external.zip","external");
        check(LocalGameDiscovery121.archiveConsole112(library,new File(outside,"external.zip"))==null,"outside library");
        Files.createSymbolicLink(new File(console,"alias.zip").toPath(),new File(outside,"external.zip").toPath());
        check(LocalGameDiscovery121.archiveConsole112(library,new File(console,"alias.zip"))==null,"archive symlink");
        put(console,"Pasta inválida/game/script.rpy","label start:");
        Files.createSymbolicLink(new File(console,"Link").toPath(),outside.toPath());
        put(library,"Visual Novel/Outro jogo/game/archive.rpa","RPA-3.0 0000000000000000");
        put(library,"Visual Novel/Outro jogo/renpy/__init__.py","version");
        put(library,"Visual Novel/Outro jogo/play.sh","launcher");
        put(library,"PC/RPG Maker/Jogo MV/www/index.html","html");
        put(library,"PC/RPG Maker/Jogo MV/www/js/rpg_core.js","js");
        put(library,"PC/RPG Maker/Jogo MV/www/data/System.json","{}");
        check(LocalGameDiscovery121.pcFolders(root,"vn").isEmpty(),"reject outside managed root");
        java.util.List<LocalGameDiscovery121.Game> found=new java.util.ArrayList<>();
        for(String system:new String[]{"vn","rpgm"}){
            for(File directory:LocalGameDiscovery121.pcFolders(library,system))
                LocalGameDiscovery121.discoverPc(directory,system,0,128,()->false,found);
        }
        java.util.Set<String> titles=new java.util.HashSet<>();
        for(LocalGameDiscovery121.Game g:found){
            check(LocalGameDiscovery121.pcForSelection(g.entry,library).root.equals(g.root),"manual file and automatic game identity");
            check(LocalGameDiscovery121.pcForSelection(g.root,library).root.equals(g.root),"manual folder and automatic game identity");
            titles.add(g.system+":"+g.root.getName());
        }
        check(found.size()==5&&titles.equals(java.util.Set.of("vn:Meu Jogo","vn:Outro","vn:VN","vn:Outro jogo","rpgm:Jogo MV")),"managed discovery: "+titles);
        File added=new File(console,"Depois da primeira busca");
        put(added,"game/script.rpy","label start:\n    return\n");
        put(added,"game/options.rpy","define config.name = 'Novo título'");
        put(added,"game/screens.rpy","screen test():\n    pass");
        put(added,"Novel.exe","not executed");
        found.clear();
        for(File folder:LocalGameDiscovery121.pcFolders(library,"vn"))
            LocalGameDiscovery121.discoverPc(folder,"vn",0,128,()->false,found);
        check(found.size()==5&&found.stream().anyMatch(g->g.root.equals(added)),"second native scan discovers newly added VN");
        check(LocalGameDiscovery121.pcForSelection(new File(added,"Novel.exe"),root).root.equals(added),"manual executable keeps correct folder");
        check(VnLaunchSource.metadata(VnLaunchSource.gameDirectory(added))[0].equals("Novo título"),"manual executable metadata from game/options");
        File second=new File(root,".forja");
        File direct=new File(second,"pc/visual novel");
        put(direct,"game/script.rpy","label start:\n    return\n");
        put(direct,"game/options.rpy","define config.name = 'Direto'");
        put(direct,"game/screens.rpy","screen test():\n    pass");
        put(root,"Download/.Forja/PC/Visual Novel/Ignorar/game/script.rpy","label start:");
        check(LocalGameDiscovery121.defaultLibraries(root).equals(java.util.List.of(library,second)),"only the two conventional libraries");
        found.clear();
        for(File folder:LocalGameDiscovery121.pcFolders(second,"vn"))
            LocalGameDiscovery121.discoverPc(folder,"vn",0,128,()->false,found);
        check(found.size()==1&&found.get(0).root.equals(direct),"direct game inside console folder");
        File volume109=Files.createTempDirectory(root.toPath(),"visible").toFile();
        File visible109=new File(volume109,"Documents/Forja");
        check(new File(visible109,"PC/Visual Novel").mkdirs(),"create visible");
        put(visible109,"PC/Visual Novel/Antiga/game/script.rpy","label start:\n    return\n");
        put(visible109,"PC/Visual Novel/Antiga/game/options.rpy","define config.name = 'Antiga'");
        put(visible109,"PC/Visual Novel/Antiga/game/screens.rpy","screen test():\n    pass");
        put(visible109,"- Dados/backup.txt","preservado");
        check(LocalGameDiscovery121.defaultLibraries(volume109).isEmpty(),"visible library no longer managed");
        check(LocalGameDiscovery121.documentsLibraryIfPresent(volume109)==null,"read-only lookup does not create hidden root");
        check(!new File(volume109,"Documents/.Forja").exists(),"no write during discovery");
        check(LocalGameDiscovery121.pcFolders(visible109,"vn").isEmpty(),"never auto scan visible legacy library");
        check(LocalGameDiscovery121.pcForSelection(new File(visible109,"PC/Visual Novel/Antiga"),volume109)!=null,"manual standalone game still readable");
        File hidden113=new File(volume109,"Documents/.Forja");
        check(LocalGameDiscovery121.documentsLibrary111(volume109,true).equals(hidden113),"create only hidden library");
        check(LocalGameDiscovery121.defaultLibraries(volume109).equals(java.util.List.of(hidden113)),"only hidden root, even when both exist");
        check(LocalGameDiscovery121.documentsLibrary111(volume109,true).equals(hidden113),"both roots no longer block writes");
        check(LocalGameDiscovery121.existingDirectory(hidden113,"PC")==null&&!new File(hidden113,"PC").exists(),"data lookup does not create console");
        check(Files.readString(new File(visible109,"- Dados/backup.txt").toPath()).equals("preservado"),"legacy data left intact");
        File badVolume=Files.createTempDirectory(root.toPath(),"blocked").toFile();
        put(badVolume,"Documents/.Forja","not a directory");
        try{LocalGameDiscovery121.documentsLibrary111(badVolume,true);throw new AssertionError("occupied root");}
        catch(IOException expected){}
        check(Files.readString(new File(badVolume,"Documents/.Forja").toPath()).equals("not a directory"),"root conflict remains intact");
        check(!LocalGameDiscovery121.mayContainPc(new File[]{new File(root,"cover.jpg"),new File(root,"Art")}),"skip unrelated folders");
        for(String marker:new String[]{"GaMe","WWW","INDEX.HTML","game.ini","RPG_RT.LDB","story.rpy","archive.rpa","story.RPYC"})
            check(LocalGameDiscovery121.mayContainPc(new File[]{new File(root,marker)}),"PC marker "+marker);
        File linked=Files.createTempDirectory(root.toPath(),"linked").toFile();
        Files.createSymbolicLink(new File(linked,".Forja").toPath(),library.toPath());
        check(LocalGameDiscovery121.defaultLibraries(linked).isEmpty(),"no symlink library");
        found.clear();
        LocalGameDiscovery121.discoverPc(console,"vn",0,128,()->true,found);
        check(found.isEmpty(),"cancelled scan");
        check(LocalGameDiscovery121.discoverPc(console,"vn",0,1,()->false,found)==0&&found.size()<=1,"bounded scan");
    }
    static void sharedDataDestination139(File base)throws Exception{
        File primary=new File(base,"primary"),sd=new File(base,"card");
        check(primary.mkdirs()&&sd.mkdirs(),"storage volumes");
        java.util.Map<String,File> volumes=new java.util.LinkedHashMap<>();
        volumes.put("primary",primary);volumes.put("1234-5678",sd);
        put(primary,"Forja/keep.txt","legacy");
        check(LocalGameDiscovery121.dataLibrary139(volumes,"",false)==null,"read-only probe creates no library");
        check(!new File(primary,"Documents").exists(),"visible Forja untouched");
        File freshVolume=new File(base,"fresh");check(freshVolume.mkdir(),"fresh storage volume");
        File freshRoot=LocalGameDiscovery121.dataLibrary139(java.util.Map.of("primary",freshVolume),"",true);
        check(freshRoot.equals(new File(freshVolume,"Documents/.Forja"))&&freshRoot.isDirectory(),"fresh install creates hidden root");
        LocalGameDiscovery121.verifyWritable139(freshRoot);
        // A selected but not yet created hidden root must be initialized only
        // on a foreground launch, at its exact authorized location.
        File launchVolume=new File(base,"launch-volume");check(launchVolume.mkdir(),"launch volume");
        File launchDocs=new File(launchVolume,"Documents");check(launchDocs.mkdir(),"launch parent");
        java.util.Map<String,File> launchVolumes=java.util.Map.of("primary",launchVolume);
        File missing=new File(launchDocs,".Forja");
        try{LocalGameDiscovery121.dataLibrary139(launchVolumes,"primary:Documents/.Forja",false);throw new AssertionError("read-only lookup repaired a missing selection");}
        catch(LocalGameDiscovery121.MissingLibrary139 expected){}
        check(!missing.exists(),"background did not create selected root");
        try{LocalGameDiscovery121.dataLibrary139(launchVolumes,"primary:Documents/.Forja",true);throw new AssertionError("non-launch repair");}
        catch(LocalGameDiscovery121.MissingLibrary139 expected){}
        check(LocalGameDiscovery121.dataLibrary139(launchVolumes,"primary:Documents/.Forja",true,true).equals(missing),"foreground repairs selected root");
        // The shared platform-folder helper creates missing folders for every
        // supported system and reuses an existing one without touching saves.
        String[][] platforms={{"PC","Visual Novel"},{"PC","RPG Maker"},{"Nintendo","NES"},{"Nintendo","SNES"},{"Nintendo","Nintendo 64"},{"Nintendo","Game Boy"},{"Nintendo","Game Boy Color"},{"Nintendo","Game Boy Advance"},{"Sony","PlayStation"},{"Sony","PSP"}};
        for(String[] engine:platforms){
            File brand=LocalGameDiscovery121.ensureDirectory139(missing,engine[0]);
            File console=LocalGameDiscovery121.ensureDirectory139(brand,engine[1]);
            File data=LocalGameDiscovery121.ensureDirectory139(console,"- Dados dos Jogos");
            File game=LocalGameDiscovery121.ensureDirectory139(data,"Primeiro jogo");
            File saves=LocalGameDiscovery121.ensureDirectory139(game,"Saves");
            LocalGameDiscovery121.verifyWritable139(saves);
            File saved=new File(saves,"fixture.save");Files.writeString(saved.toPath(),engine[1]);
            check(LocalGameDiscovery121.ensureDirectory139(data,"PRIMEIRO JOGO").equals(game),"reopen uses same game folder "+engine[1]);
            check(Files.readString(saved.toPath()).equals(engine[1]),"reopen preserves save "+engine[1]);
        }
        File conservative=new File(missing.getPath()){@Override public boolean canWrite(){return false;}};
        LocalGameDiscovery121.verifyWritable139(conservative);
        // Never interpret a file, detached volume, or another existing root
        // as permission to create a different library.
        File blocked=new File(launchDocs,"blocked");Files.writeString(blocked.toPath(),"keep");
        try{LocalGameDiscovery121.ensureDirectory139(launchDocs,"BLOCKED");throw new AssertionError("occupied name accepted");}
        catch(IOException expected){}
        check(Files.readString(blocked.toPath()).equals("keep"),"occupied name preserved");
        File alternative=new File(launchVolume,".Forja");
        try{LocalGameDiscovery121.selectedLibrary139(launchVolumes,alternative,true);throw new AssertionError("duplicate root created");}
        catch(IOException expected){}
        check(!alternative.exists(),"no second root");
        try{LocalGameDiscovery121.dataLibrary139(java.util.Map.of(),"primary:Documents/.Forja",true,true);throw new AssertionError("unmounted root recreated");}
        catch(IOException expected){}
        File chosen=new File(launchVolume,"Custom");check(chosen.mkdir(),"authorized custom folder");
        File customRoot=new File(chosen,".Forja");
        try{LocalGameDiscovery121.selectedLibrary139(launchVolumes,customRoot,true);throw new AssertionError("duplicate selected root created");}
        catch(IOException expected){}
        check(!customRoot.exists(),"no duplicate custom root");
        File customVolume=new File(base,"custom-volume");check(customVolume.mkdir(),"custom volume");
        File customParent=new File(customVolume,"Games");check(customParent.mkdir(),"selected custom parent");
        File authorized=new File(customParent,".Forja");
        check(LocalGameDiscovery121.selectedLibrary139(java.util.Map.of("primary",customVolume),authorized,true).equals(authorized),"repair exact SAF-selected hidden root");
        File direct=new File(primary,".Forja");check(direct.mkdir(),"existing direct library");
        put(direct,"PC/Visual Novel/example/keep.txt","game");
        check(LocalGameDiscovery121.dataLibrary139(volumes,"",true).equals(direct),"direct hidden root reused, not Documents");
        check(!new File(primary,"Documents/.Forja").exists(),"no duplicate Documents library");
        String selected=LocalGameDiscovery121.libraryId139(volumes,direct);
        check(selected.equals("primary:.Forja"),"volume-qualified selection");
        File card=new File(sd,"documents/.forja");
        check(card.mkdirs(),"second hidden root");
        check(LocalGameDiscovery121.dataLibrary139(volumes,selected,true).equals(direct),"existing selection wins even with SD");
        try{LocalGameDiscovery121.dataLibrary139(volumes,"",true);throw new AssertionError("must ask before selecting from multiple roots");}
        catch(LocalGameDiscovery121.LibraryChoice139 conflict){check(conflict.roots.containsAll(java.util.List.of(direct,card)),"both eligible choices presented");}
        String sdId=LocalGameDiscovery121.libraryId139(volumes,card);
        check(LocalGameDiscovery121.dataLibrary139(volumes,sdId,false).equals(card),"selected SD root");
        try{LocalGameDiscovery121.dataLibrary139(java.util.Map.of("primary",primary),sdId,true);throw new AssertionError("unmounted root must not switch");}
        catch(IOException expected){}
        check(!new File(primary,"Documents/.Forja").exists(),"no duplicate root on SD removal");
        java.util.Map<String,File> onlyCard=java.util.Map.of("1234-5678",sd);
        check(LocalGameDiscovery121.dataLibrary139(onlyCard,"",true).equals(card),"only card library reused");
        File shots=new File(card,"- Capturas de Tela");check(shots.mkdir(),"capture folder");
        for(String variant:new String[]{"RenPy7","RenPy8","RGSS1","RGSS2","RGSS3","MV","MZ","nes","snes","n64","gb","gbc","gba","ps1"}){
            File scope=new File(card,"test/"+variant+"/Saves");
            check(scope.mkdirs(),"isolated engine test");
            File save=new File(scope,"save.bin");
            Files.writeString(save.toPath(),"before-"+variant);
            LocalGameDiscovery121.verifyWritable139(scope);
            check(Files.readString(save.toPath()).equals("before-"+variant)&&scope.list().length==1,"probe preserves live data "+variant);
        }
        LocalGameDiscovery121.verifyWritable139(shots);
        check(shots.list().length==0,"probe leaves no capture artifacts");
        try{LocalGameDiscovery121.verifyWritable139(new File(direct,"missing"));throw new AssertionError("missing directory accepted");}
        catch(IOException expected){}
        File alias=new File(card,"alias");Files.createSymbolicLink(alias.toPath(),shots.toPath());
        try{LocalGameDiscovery121.verifyWritable139(alias);throw new AssertionError("symbolic link accepted");}catch(IOException expected){}
        check(Files.readString(new File(primary,"Forja/keep.txt").toPath()).equals("legacy"),"visible legacy data preserved");
        System.out.println("PASS managed storage destination (internal/SD/ambiguous/unmounted) and non-destructive write probes across 14 engine variants");
    }
    static void readableDataPlan(File root)throws Exception{
        File game=new File(root,"readable-game");
        put(game,"script.rpy","label start:\n    return\n");
        File direct=new File(root,"Saves/RenPy");
        VnLaunchSource.Plan a=VnLaunchSource.planAtHome(game,direct,"old-uri","7");
        VnLaunchSource.Plan b=VnLaunchSource.planAtHome(game,direct,"new-uri","7");
        check(a.saves.equals(b.saves)&&a.slots.equals(b.slots),"Changing URI must not change stable data path");
        check(a.saves.equals(new File(direct,"RenPy7/Saves")),"Readable RenPy save directory");
        check(!a.saves.equals(VnLaunchSource.planAtHome(game,direct,"new-uri","8").saves),"RenPy generations stay separate");
    }
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("forja-vn-test").toFile().getCanonicalFile();
        try{
            readableDataPlan(root);
            File wrapper=new File(root,"wrapped");
            put(wrapper,"game/script.rpy","label start:\n    return\n");
            put(wrapper,"game/options.rpy","define config.name = 'Test'");
            check(VnLaunchSource.gameDirectory(wrapper)==null,"two files insufficient");
            put(wrapper,"game/screens.rpy","screen main_menu():\n    pass");
            put(wrapper,"renpy/version.txt","7.8.7\n");
            File game=VnLaunchSource.gameDirectory(wrapper);
            check(game.equals(new File(wrapper,"game")),"game folder");
            put(wrapper,"game/options.rpy","define config.name = _('Actual title')\ndefine config.version = \"2.3\"\n");
            String[] metadata=VnLaunchSource.metadata(game);
            check(metadata[0].equals("Actual title")&&metadata[1].equals("2.3"),"literal VN game metadata");
            put(game,"options.rpy","\ufeffinit python:\n    config.name = _(u\"Nome interno\")\n    config.version = u'3.1'\n");
            metadata=VnLaunchSource.metadata(game);
            check(metadata[0].equals("Nome interno")&&metadata[1].equals("3.1"),"literal init python and unicode metadata");

            put(wrapper,"game/options.rpy","define config.name = 'Actual title'\ndefine config.version = get_version()\n");
            check(VnLaunchSource.metadata(game)[1].isEmpty(),"do not execute metadata expressions");
            File scripts=new File(root,"script-folder");
            put(scripts,"Scripts/Options.rpy","define config.name = __('L\\'été')\ndefine config.version = '1.4'\n");
            check(java.util.Arrays.equals(VnLaunchSource.metadata(scripts),new String[]{"L'été","1.4"}),"nested VN metadata");
            put(scripts,"config.rpy","define config.name = 'Other'\n");
            check(VnLaunchSource.metadata(scripts)[0].isEmpty(),"conflicting metadata");
            put(wrapper,"Test.exe","fixture launcher");
            LocalGameDiscovery121.Game imported=LocalGameDiscovery121.pcForSelection(new File(wrapper,"Test.exe"),root);
            check(imported!=null&&imported.root.equals(wrapper)&&imported.entry.equals(new File(game,"script.rpy")),"manual executable imports wrapper");
            check(LocalGameDiscovery121.pcForSelection(new File(game,"script.rpy"),root).root.equals(wrapper),"manual script retains wrapper");
            managedLibrary(root,wrapper);
            sharedDataDestination139(new File(root,"root-policy139"));
            File disc=new File(root,"ps1");put(disc,"Game.bin","track");
            put(disc,"Game.cue","FILE \"Game.bin\" BINARY\n TRACK 01 MODE2/2352\n");
            java.util.Map<String,java.util.Set<String>> ext=new java.util.HashMap<>();
            ext.put("ps1",new java.util.HashSet<>(java.util.Arrays.asList("bin","cue")));
            ext.put("n64",java.util.Collections.singleton("z64"));
            check(LocalGameDiscovery121.rom(new File(disc,"Game.bin"),ext,java.util.Collections.emptyMap(),"",true).entry.equals(new File(disc,"Game.cue")),"BIN selection resolves CUE");
            check(LocalGameDiscovery121.rom(new File(disc,"Game.bin"),ext,java.util.Collections.emptyMap(),"",false)==null,"no duplicate track");
            ext.get("ps1").add("m3u");
            put(disc,"Game.m3u","\ufeffGAME.CUE\n");
            put(disc,"Other.cue","FILE \"other.bin\" BINARY\n");
            File otherFolder=new File(root,"outside-disc");
            put(otherFolder,"untrusted.m3u","Other.cue");
            Files.createSymbolicLink(new File(disc,"link.m3u").toPath(),new File(otherFolder,"untrusted.m3u").toPath());
            java.util.Map<String,String> noHints=java.util.Collections.emptyMap();
            LocalGameDiscovery121.DiscIndex135 indexed=new LocalGameDiscovery121.DiscIndex135(disc,disc.listFiles(),()->false);
            for(File entry:disc.listFiles()){
                LocalGameDiscovery121.Game ordinary=LocalGameDiscovery121.rom(entry,ext,noHints,"",false);
                LocalGameDiscovery121.Game fast=LocalGameDiscovery121.rom(entry,ext,noHints,"",false,indexed);
                check((ordinary==null&&fast==null)||(ordinary!=null&&fast!=null&&ordinary.entry.equals(fast.entry)),"Index preserves normal discovery "+entry);
            }
            check(LocalGameDiscovery121.rom(new File(disc,"Game.cue"),ext,noHints,"",false,indexed)==null,"Suppress playlist member");
            check(LocalGameDiscovery121.rom(new File(disc,"Other.cue"),ext,noHints,"",false,indexed)!=null,"Do not read symlink playlist");
            File many=new File(root,"large-discs");
            for(int i=0;i<1200;i++)put(many,"track-"+i+".bin","fixture");
            put(many,"collection.cue","FILE \"track-999.bin\" BINARY\n");
            long before=System.nanoTime();
            LocalGameDiscovery121.DiscIndex135 large=new LocalGameDiscovery121.DiscIndex135(many,many.listFiles(),()->false);
            int matches=0;
            for(File entry:many.listFiles())if(large.contains(entry,true))matches++;
            check(matches==1,"Large folder index retains exact CUE membership");
            System.out.println("1200 tracks indexed in "+((System.nanoTime()-before)/1000000)+" ms (host only)");
            try{new LocalGameDiscovery121.DiscIndex135(many,many.listFiles(),()->true).contains(new File(many,"track-0.bin"),true);throw new AssertionError("Cancelled index");}catch(InterruptedIOException expected){}
            put(root,"game.z64","fixture ROM");
            check(LocalGameDiscovery121.rom(new File(root,"game.z64"),ext,java.util.Collections.emptyMap(),"",true).system.equals("n64"),"single ROM detection");
            check(VnLaunchSource.archiveDirectory(root,"wrapped/game/script.rpy").equals(game),"wrapped archive");
            put(root,"probe.rpy","x".repeat(5000)+"\nlabel start:");
            check(PcGameValidator.startsGame(new File(root,"probe.rpy")),"resume after long line");
            put(root,"probe.rpy","x".repeat(300000)+"\nlabel start:");
            check(!PcGameValidator.startsGame(new File(root,"probe.rpy")),"bounded script read");
            File privateRoot=new File(root,"private");
            VnLaunchSource.Plan a=VnLaunchSource.plan(game,privateRoot,"one","auto");
            String longIdentity="saf53:vn:content://test/"+"%20".repeat(1800);
            check(longIdentity.length()>4096&&longIdentity.length()<8192,"Long identity fixture");
            VnLaunchSource.Plan longPlan=VnLaunchSource.plan(game,privateRoot,longIdentity,"auto");
            check(longPlan.identity.equals(longIdentity)&&longPlan.saves.getPath().length()<1024,"Long identity hashed into bounded data path");
            check(VnLaunchSource.planAtHome(game,new File(root,"long-live"),longIdentity,"8").identity.equals(longIdentity),"Long identity accepted by direct runtime");
            try{VnLaunchSource.plan(game,privateRoot,"x".repeat(8193),"auto");throw new AssertionError("Oversize identity");}catch(IOException expected){}

            VnLaunchSource.Plan b=VnLaunchSource.plan(game,privateRoot,"one","8");
            VnLaunchSource.Plan c=VnLaunchSource.plan(game,privateRoot,"two","auto");
            check(a.engine.equals("7")&&a.version.equals("7.8.7"),"auto legacy");
            check(b.engine.equals("8")&&!a.saves.equals(b.saves),"separate engines");
            check(!a.saves.equals(c.saves)&&!a.saves.equals(a.slots)&&!privateRoot.exists(),"separate games and no writes");
            put(wrapper,"renpy/version.py","version = '8.5.0'");
            check(VnLaunchSource.detect(game).isEmpty(),"ambiguous version");
            check(VnLaunchSource.plan(game,privateRoot,"one","auto").engine.equals("8"),"unknown default");
            check(VnLaunchSource.parseVersion("version = '7.8.7'\nversion = '8.5.0'",false).isEmpty(),"conflicting assignment");
            rejected(root,"../escape");rejected(root,"/absolute");rejected(root,"wrapped//game");rejected(root,"wrapped/./game");rejected(root,"wrapped\\game");
            Files.createSymbolicLink(new File(root,"link").toPath(),wrapper.toPath());rejected(root,"link/game");
            try{VnLaunchSource.plan(game,privateRoot,"one","bad");throw new AssertionError("invalid engine");}catch(IOException expected){}
            File packed=new File(root,"packed");put(packed,"game/data.rpa","RPA-3.0 0000000000000000");
            check(VnLaunchSource.gameDirectory(packed)==null,"archive alone");
            put(packed,"renpy/__init__.py","version = '8.5.0'");put(packed,"game.sh","launcher");
            check(VnLaunchSource.gameDirectory(packed)!=null,"RPA plus engine evidence");
            File direct=new File(root,"direct");put(direct,"script.rpy","label start:\n    return\n");put(direct,"options.rpy","define config.name = 'Direct'");put(direct,"story.rpy","label other:\n    return\n");
            check(direct.equals(VnLaunchSource.gameDirectory(direct)),"old Forja three scripts with one core role");
            File custom=new File(root,"custom");put(custom,"story.rpy","label start:\n    return\n");put(custom,"options.rpy","define config.name = 'Custom'");put(custom,"chapter.rpy","label other:\n    return\n");
            check(custom.equals(VnLaunchSource.gameDirectory(custom)),"custom start label with core role");
            File incomplete=new File(root,"incomplete");put(incomplete,"story.rpy","label other:\n    return\n");put(incomplete,"options.rpy","define config.name = 'Incomplete'");put(incomplete,"chapter.rpy","label chapter:\n    return\n");
            check(VnLaunchSource.gameDirectory(incomplete)==null,"no start label or additional core role");
            put(wrapper,"saves/1.save","original");
            String expected=ZipExtraction.treeDigest83(wrapper,()->false);
            File working=VnWorkspace103.prepare(wrapper,game,expected,()->false);
            check(working.isDirectory()&&working.getParentFile().getParentFile().getName().equals("vn-work"),"workspace sibling");
            check(new File(working,"script.rpy").isFile()&&!new File(working,"renpy").exists(),"only game content");
            VnLaunchSource.Plan runtime=VnLaunchSource.working(a,working);
            check(runtime.engine.equals(a.engine)&&runtime.saves.equals(a.saves)&&runtime.slots.equals(a.slots),"workspace keeps engine and data");
            check(runtime.identity.equals(a.identity),"workspace keeps persistent identity");
            check(runtime.game.equals(working)&&runtime.originalGame.equals(game)
                &&new File(runtime.originalGame.getParentFile(),"saves/1.save").isFile()
                &&!new File(working.getParentFile(),"saves").exists(),"original saves outside the copied game directory");
            put(working,"script.rpyc","runtime-generated");
            check(expected.equals(ZipExtraction.treeDigest83(wrapper,()->false)),"original unchanged");
            File leases=new File(root,"leases");
            File lease=VnWorkspace103.leaseFile(runtime.workspace,leases);
            try(RandomAccessFile handle=new RandomAccessFile(lease,"rw");
                java.nio.channels.FileLock lock=handle.getChannel().lock()){
                check(!VnWorkspace103.discardIfIdle(runtime.workspace,leases)&&working.isDirectory(),"running workspace protected");
            }
            check(VnWorkspace103.discardIfIdle(runtime.workspace,leases),"idle workspace discarded");
            check(!working.exists()&&game.exists(),"cleanup only workspace");
            try{VnWorkspace103.prepare(wrapper,game,"0".repeat(64),()->false);throw new AssertionError("bad digest");}catch(IOException expectedFailure){}
            try{VnWorkspace103.prepare(wrapper,game,expected,()->true);throw new AssertionError("cancelled");}catch(IOException expectedFailure){}
            check(new File(root,"vn-work").list().length==0,"no failed stages");
            File old=VnWorkspace103.prepare(wrapper,game,expected,()->false).getParentFile();
            File busy=VnWorkspace103.prepare(wrapper,game,expected,()->false).getParentFile();
            File fresh=VnWorkspace103.prepare(wrapper,game,expected,()->false).getParentFile();
            long now=System.currentTimeMillis();
            check(old.setLastModified(now-VnWorkspace103.ORPHAN_AGE110-1000),"age old");
            check(busy.setLastModified(now-VnWorkspace103.ORPHAN_AGE110-1000),"age busy");
            File other=new File(root,"vn-work/keep-me");check(other.mkdir(),"unrelated directory");
            check(other.setLastModified(now-VnWorkspace103.ORPHAN_AGE110-1000),"age unrelated");
            check(VnWorkspace103.cleanOrphans110(root,leases,now,()->true)==0&&old.exists(),"cancel preserves workspaces");
            try(RandomAccessFile handle=new RandomAccessFile(VnWorkspace103.leaseFile(busy,leases),"rw");
                java.nio.channels.FileLock lock=handle.getChannel().lock()){
                check(VnWorkspace103.cleanOrphans110(root,leases,now,()->false)==1,"only aged idle removed");
                check(!old.exists()&&busy.exists()&&fresh.exists()&&other.exists()&&game.exists(),"preserve active, fresh and unrelated");
            }
            check(VnWorkspace103.cleanOrphans110(root,leases,now,()->false)==1&&!busy.exists(),"recover orphan after process exit");
            VnWorkspace103.discard(fresh);
            System.out.println("VN source and workspace preparation tests passed");
        }finally{try(java.util.stream.Stream<Path> paths=Files.walk(root.toPath())){for(Path p:paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.deleteIfExists(p);}}
    }
}
