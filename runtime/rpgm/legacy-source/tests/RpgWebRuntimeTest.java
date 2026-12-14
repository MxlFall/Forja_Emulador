package com.mxlfall.forja;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Arrays;
public final class RpgWebRuntimeTest {
    interface Checked {void run()throws Exception;}
    static void check(boolean b,String label){if(!b)throw new AssertionError(label);}
    static void reject(Checked f)throws Exception{try{f.run();throw new AssertionError("Accepted invalid input");}catch(IOException expected){}}
    static void put(Path root,String rel,String value)throws Exception{Path p=root.resolve(rel);Files.createDirectories(p.getParent());Files.write(p,value.getBytes(StandardCharsets.UTF_8));}
    static Path game(Path root,String engine,boolean wrapped)throws Exception{
        Path content=wrapped?root.resolve("www"):root;
        put(content,"index.html","<html/>");
        put(content,"js/"+(engine.equals("MZ")?"rmmz_core.js":"rpg_core.js"),"// core");
        put(content,"data/System.json","{}");return content;
    }
    public static void main(String[] args)throws Exception{
        Path tmp=Files.createTempDirectory("forja-modern-").toRealPath();
        String id="1234567890123456789012345678901234567890123456789012345678901234";
        Path mv=tmp.resolve("mv"),www=game(mv,"MV",true);
        Path mz=tmp.resolve("mz");game(mz,"MZ",false);
        RpgWebFiles m=new RpgWebFiles(mv.toFile(),id),z=new RpgWebFiles(mz.toFile(),"a"+id.substring(1));
        check(m.root.equals(www.toFile())&&m.engine.equals("MV"),"MV www");
        check(z.root.equals(mz.toFile())&&z.engine.equals("MZ")&&!m.host.equals(z.host),"MZ root / origin isolation");
        String origin="https://"+m.host;
        check(m.resolve(URI.create(m.entry())).equals(www.resolve("index.html").toFile()),"entry");
        put(www,"data/A+B espaço.json","test");
        check(m.resolve(URI.create(origin+"/data/A+B%20espa%C3%A7o.json?x=1")).isFile(),"UTF8 and plus");
        for(String path:new String[]{"/../outside","/%2e%2e/outside","/data/%2Fetc","/data/%5csecret","/data/%00x","/data//x"})
            reject(()->m.resolve(URI.create(origin+path)));
        reject(()->m.resolve(URI.create("https://example.invalid/index.html")));
        reject(()->m.resolve(URI.create("https://"+z.host+"/index.html")));
        reject(()->m.resolve(URI.create(origin+":443/index.html")));
        put(tmp,"outside.txt","outside");
        Files.createSymbolicLink(www.resolve("link"),tmp.resolve("outside.txt"));
        reject(()->m.resolve(URI.create(origin+"/link")));
        check(RpgWebFiles.mime(new File("test.js")).equals("application/javascript"),"mime");
        RpgDesktopFiles desktop=new RpgDesktopFiles(m);
        Path pluginDir=Files.createDirectory(tmp.resolve("plugin-data")),otherDir=Files.createDirectory(tmp.resolve("plugin-data-other"));
        RpgPluginData plugins=new RpgPluginData(pluginDir.toFile());
        plugins.mkdir("/userdata/settings/sub",true);
        plugins.write("/userdata/settings/sub/a.txt","Olá".getBytes(StandardCharsets.UTF_8),false);
        plugins.write("/userdata/settings/sub/a.txt","!".getBytes(StandardCharsets.UTF_8),true);
        check(new String(new RpgPluginData(pluginDir.toFile()).read("/userdata/settings/sub/a.txt"),StandardCharsets.UTF_8).equals("Olá!"),"plugin persistence");
        check(Arrays.asList(plugins.list("/userdata/settings/sub")).equals(Arrays.asList("a.txt")),"plugin listing");
        check(new RpgPluginData(otherDir.toFile()).stat("/userdata/settings/sub/a.txt")==null,"plugin isolation");
        reject(()->plugins.write("/game/file",new byte[]{1},false));
        reject(()->plugins.write("/userdata/../outside",new byte[]{1},false));
        reject(()->plugins.rmdir("/userdata/settings"));
        plugins.unlink("/userdata/settings/sub/a.txt");plugins.rmdir("/userdata/settings/sub");
        check(plugins.stat("/userdata/settings/sub")==null,"plugin remove");
        Path cores=Files.createDirectory(tmp.resolve("cores"));
        reject(()->RpgCoreOverrides.load(cores.toFile(),"MV"));
        for(String part:RpgCoreOverrides.PARTS)put(cores,"rpg_"+part+".js","// "+part);
        check(RpgCoreOverrides.load(cores.toFile(),"MV").file("rpg_core.js").equals(cores.resolve("rpg_core.js").toFile()),"complete override set");
        reject(()->RpgCoreOverrides.load(cores.toFile(),"MZ"));
        put(www,"audio/bgm/A.ogg","ogg");
        put(www,"audio/bgm/B.m4a","m4a");
        put(www,"audio/bgm/C.rpgmvo","enc");
        put(www,"movies/PT.mp4","mp4");put(www,"movies/PT.webm","webm");
        check(Arrays.asList(desktop.list("/game/audio/bgm")).equals(Arrays.asList("A.ogg","B.m4a","C.rpgmvo")),"virtual readdir");
        check(desktop.stat("/game/audio/bgm")[0]==1&&desktop.stat("/game/audio/bgm/A.ogg")[1]==3,"virtual stat");
        check(new String(desktop.read("/game/audio/bgm/A.ogg"),StandardCharsets.UTF_8).equals("ogg"),"virtual read");
        reject(()->desktop.resolve("/etc/passwd"));reject(()->desktop.resolve("/game/../outside.txt"));reject(()->desktop.resolve("/game/link"));
        check(desktop.media(origin+"/audio/bgm/A.m4a","audio",false).equals(origin+"/audio/bgm/A.ogg"),"ogg only");
        check(desktop.media(origin+"/audio/bgm/B.ogg","audio",false).equals(origin+"/audio/bgm/B.m4a"),"m4a only");
        check(desktop.media(origin+"/audio/bgm/C.m4a","audio",true).equals(origin+"/audio/bgm/C.ogg"),"encrypted format");
        check(desktop.media(origin+"/movies/PT.mp4","video",false).equals(origin+"/movies/PT.webm"),"prefer webm");
        check(desktop.media(origin+"/movies/PT.mp4","video",false,"mp4").equals(origin+"/movies/PT.mp4"),"prefer MP4 per game");
        check(desktop.media(origin+"/movies/PT.mp4","video",false,"original").equals(origin+"/movies/PT.mp4"),"keep requested format");
        check(RpgMvCompat.list(m,"audio","bgm",".m4a").equals(Arrays.asList("A","B")),"all preloads mixed formats");
        reject(()->desktop.media("https://example.invalid/audio/a.ogg","audio",false));
        put(www,"img/pictures/Foto A.png","a");put(www,"img/pictures/Foto B.rpgmvp","b");
        put(www,"img/pictures/not-image.txt","c");put(www,"img/pictures/folder.png/child.txt","d");
        Files.createSymbolicLink(www.resolve("img/pictures/link.png"),tmp.resolve("outside.txt"));
        check(RpgMvCompat.list(m,"img","pictures",".png").equals(Arrays.asList("Foto A")),"SRD resource names");
        check(RpgMvCompat.list(m,"img","pictures",".rpgmvp").equals(Arrays.asList("Foto B")),"SRD encrypted names");
        check(RpgMvCompat.list(m,"img","missing",".png").isEmpty(),"missing folder");
        reject(()->RpgMvCompat.list(m,"img","../data",".png"));
        reject(()->RpgMvCompat.list(m,"data","pictures",".png"));
        reject(()->RpgMvCompat.list(z,"img","pictures",".png"));
        put(www,"movies/Opening_ptbr.mp4","mp4");put(www,"movies/Opening_ptbr.webm","webm");
        put(www,"movies/Opening.webm","wrong language");put(www,"movies/other.mp4","other");
        check(RpgMvCompat.alternate(m,origin+"/movies/Opening_ptbr.mp4").equals(origin+"/movies/Opening_ptbr.webm"),"same-name alternate");
        check(RpgMvCompat.alternate(m,origin+"/movies/other.mp4").isEmpty(),"no unrelated alternate");
        reject(()->RpgMvCompat.alternate(m,"https://example.invalid/movies/a.mp4"));
        String upgrade="_.isNewNWjs = process.versions['node-webkit'] >= \"0.13.0\" && Utils.RPGMAKER_VERSION >= \"1.6.0\";";
        check(RpgMvCompat.adapt("SRD_GameUpgrade.js",upgrade).contains("typeof process"),"guard Node reference");
        String pre="_.setAudioAll = function(folder) {\n};\n_.setImageAll = function(folder) {\n};\nif(this.isNwjs) {\n\t\t\tthis.setAudioAll(folder)\n}\nif(this.isNwjs) {\n\t\t\t_.setImageAll(folder)\n}";
        String adapted=RpgMvCompat.adapt("SRD_PreloaderCore.js",pre);
        check(adapted.contains("ForjaResources.list('img'")&&adapted.contains("ForjaResources.list('audio'")&&adapted.contains("this.isNwjs ||"),"SRD list adapter");
        check(RpgMvCompat.adapt("SRD_PreloaderCore.js","unknown").equals("unknown"),"unknown plugin unchanged");
        RpgWebFiles.Range range=RpgWebFiles.Range.parse("bytes=2-5",10);
        check(range.first==2&&range.last==5&&range.length()==4,"range");
        check(RpgWebFiles.Range.parse("bytes=-3",10).first==7,"suffix");
        reject(()->RpgWebFiles.Range.parse("bytes=11-",10));
        put(www,"audio/a.ogg","0123456789");
        try(InputStream in=RpgWebFiles.stream(www.resolve("audio/a.ogg").toFile(),2,4)){
            ByteArrayOutputStream b=new ByteArrayOutputStream();int n;while((n=in.read())!=-1)b.write(n);
            check(b.toString("UTF-8").equals("2345"),"bounded stream");
        }
        try(InputStream in=RpgWebFiles.stream(www.resolve("audio/a.ogg").toFile(),2,4)){
            check(in.available()==4&&in.skip(2)==2&&in.available()==2,"media range seek");
            check(in.read()=='4'&&in.skip(100)==1&&in.read()==-1&&in.available()==0,"media range boundary");
        }
        Path a=Files.createDirectory(tmp.resolve("saves-mv")),b=Files.createDirectory(tmp.resolve("saves-mz"));
        RpgWebSaves s=new RpgWebSaves(a.toFile()),other=new RpgWebSaves(b.toFile());
        check(s.get("RPG File1")==null,"empty");
        s.set("RPG File1","save-1");s.set("RPG File1","save-2");
        check(s.get("RPG File1").equals("save-2"),"atomic replacement");
        check(other.get("RPG File1")==null,"isolation");
        s.set("rmmzsave.1.file1","日本語");check(s.get("rmmzsave.1.file1").equals("日本語"),"UTF8");
        s.set("../outside.txt","literal key");check(new String(Files.readAllBytes(tmp.resolve("outside.txt")),StandardCharsets.UTF_8).equals("outside"),"no traversal");
        check(Arrays.asList(s.keys()).contains("../outside.txt"),"keys");
        s.remove("RPG File1");check(s.get("RPG File1")==null,"remove");
        reject(()->s.set("", "x"));reject(()->s.set(new String(new char[101]).replace('\0','x'),"x"));
        reject(()->s.set("big",new String(new char[RpgWebSaves.MAX_VALUE+1])));
        Files.createSymbolicLink(a.resolve(RpgWebSaves.encodeKey("symlink")),tmp.resolve("outside.txt"));
        reject(()->s.set("symlink","forbidden"));
        System.out.println("MV/MZ layout, isolated origin, safe paths, ranges and native saves passed.");
    }
}
