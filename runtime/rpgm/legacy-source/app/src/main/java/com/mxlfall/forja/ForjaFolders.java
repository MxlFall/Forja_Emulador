package com.mxlfall.forja;

import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.provider.DocumentsContract;
import java.io.*;
import java.util.*;

/** Local library layout. No game data is copied or moved. */
final class ForjaFolders {
    static final String AUTH="com.android.externalstorage.documents";
    static final String REL="Documents/.Forja";
    static final String[][] FOLDERS={
        {"Nintendo","Nintendo","Super Nintendo","Nintendo 64","Game Boy","Game Boy Color","Game Boy Advance","Nintendo DS"},
        {"Sony","PlayStation","PlayStation Portable"},
        {"PC","Visual Novel","RPG Maker"},
        {"Celular","Java ME"},
        {"Atari","Atari 2600","Atari 5200","Atari 7800"},
        {"SEGA","Master System","Mega Drive","Game Gear","Dreamcast"}
    };
    static File root()throws IOException{
        File volume=Environment.getExternalStorageDirectory().getCanonicalFile();
        File f=new File(volume,REL);
        if(!f.getAbsolutePath().equals(f.getCanonicalPath()))throw new IOException("Caminho .Forja inválido.");
        return f;
    }
    static File dir(File root,String name)throws IOException{
        File f=new File(root.getCanonicalFile(),name);
        if(!f.getAbsolutePath().equals(f.getCanonicalPath()))throw new IOException("Caminho inválido: "+name);
        if(!f.isDirectory()&&!f.mkdirs())throw new IOException("Não foi possível criar "+name);
        return f;
    }
    static File ensure(Context c)throws IOException{
        if(!RenPyGames.hasStorageAccess(c))throw new IOException("Autorize o acesso aos arquivos.");
        File root=root();
        if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Não foi possível criar Documents/.Forja.");
        File nomedia=new File(root,".nomedia");
        if(!nomedia.getAbsolutePath().equals(nomedia.getCanonicalPath()))throw new IOException(".nomedia inválido.");
        if(!nomedia.isFile()&&!nomedia.createNewFile())throw new IOException("Não foi possível criar .nomedia.");
        for(String[] group:FOLDERS){
            File parent=dir(root,group[0]);
            for(int i=1;i<group.length;i++)dir(dir(parent,group[i]),GameData.DIR);
        }
        captureRoot(root);
        File assets=dataRoot(root);
        for(String name:new String[]{"Capas","Icones","Cache","Traduções","Perfis","BIOS"})dir(assets,name);
        return root;
    }
    static synchronized File captureRoot(File root)throws IOException{
        File old=new File(root,"Capturas de Tela"),next=new File(root,"- Capturas de Tela");
        // Never overwrite or merge existing captures. If the new directory
        // already exists, keep the old one intact as a separate archive.
        if(old.isDirectory()&&!next.exists()&&old.getAbsolutePath().equals(old.getCanonicalPath()))old.renameTo(next);
        return dir(root,"- Capturas de Tela");
    }
    static File dataRoot(File root)throws IOException{
        File old=new File(root,".Dados"), next=new File(root,"- Dados");
        if(old.isDirectory()&&!next.exists()&&old.getAbsolutePath().equals(old.getCanonicalPath())){
            // Only rename if destination does not exist. Otherwise keep both intact.
            old.renameTo(next);
        }
        return dir(root,"- Dados");
    }
    static File translations(Context c)throws IOException{return dir(dataRoot(ensure(c)),"Traduções");}
    static String identity(String value){
        try{
            Uri uri=Uri.parse(value);
            if(AUTH.equals(uri.getAuthority())){
                String id;
                try{id=DocumentsContract.getDocumentId(uri);}catch(IllegalArgumentException e){id=DocumentsContract.getTreeDocumentId(uri);}
                return AUTH+":"+id;
            }
        }catch(Exception ignored){}
        return value;
    }
    static String uri(File f,File root)throws IOException{
        String path=f.getCanonicalPath(),base=root.getCanonicalPath();
        if(!path.startsWith(base+File.separator))throw new IOException("Arquivo fora da pasta Forja.");
        String id="primary:"+REL+path.substring(base.length());
        Uri tree=DocumentsContract.buildTreeDocumentUri(AUTH,"primary:"+REL);
        return DocumentsContract.buildDocumentUriUsingTree(tree,id).toString();
    }
    static File browserSource(File file)throws IOException{
        File base=root().getCanonicalFile(),local=file.getCanonicalFile();
        if(!file.getAbsolutePath().equals(local.getPath())||!local.getPath().startsWith(base.getPath()+File.separator)||!local.exists())
            throw new IOException("Arquivo fora da biblioteca ou indisponível.");
        String[] parts=local.getPath().substring(base.getPath().length()+1).split("/");
        for(String part:parts)if(part.startsWith(".")||part.equals("- Dados")||part.equals("- Capturas de Tela")||part.equals("Capturas de Tela")||part.equals(GameData.DIR))
            throw new IOException("Esta pasta contém dados internos, não arquivos para importação.");
        if(!local.isFile()&&!local.isDirectory())throw new IOException("Tipo de arquivo não suportado.");
        return local;
    }
    static String browserSystem(File file)throws IOException{
        File local=browserSource(file),base=root();
        String[] parts=local.getPath().substring(base.getPath().length()+1).split("/");
        if(parts.length<3)return null;
        for(int i=0;i<FOLDERS.length;i++)if(FOLDERS[i][0].equals(parts[0]))
            for(int j=1;j<FOLDERS[i].length;j++)if(FOLDERS[i][j].equals(parts[1]))return Systems.GROUPS[i][j];
        return null;
    }
    static boolean safe(File f){
        try{return !GameData.DIR.equals(f.getName())&&!f.isHidden()&&f.getAbsolutePath().equals(f.getCanonicalPath());}catch(IOException e){return false;}
    }
    static File[] children(File f)throws IOException{
        File[] a=f.listFiles(ForjaFolders::safe);
        if(a==null)throw new IOException("Pasta inacessível: "+f.getName());
        Arrays.sort(a,Comparator.comparing(File::getName,String.CASE_INSENSITIVE_ORDER));
        return a;
    }
    static String ext(File f){String n=f.getName().toLowerCase(Locale.ROOT);int i=n.lastIndexOf('.');return i<0?"":n.substring(i+1);}
    static boolean match(File f,String system){
        if(!f.isFile())return false;
        String x=ext(f);
        if(system.equals(Systems.classify(f.getName())))return true;
        switch(system){
            case "PlayStation (PSX)":return Arrays.asList("cue","chd","pbp","iso","m3u","bin","img").contains(x);
            case "PlayStation Portable (PSP)":return Arrays.asList("iso","cso","pbp").contains(x);
            case "Dreamcast":return Arrays.asList("gdi","cdi","chd","cue","m3u").contains(x);
            default:return false;
        }
    }
    static boolean multi(String system){return system.equals("PlayStation (PSX)")||system.equals("Dreamcast");}
    static boolean pcGame(File f,String system)throws IOException{
        return PcGameValidator.valid(f.getCanonicalFile(),system);
    }
    static final class Result{
        final ArrayList<Game> games=new ArrayList<>();
        int checked,errors;
        boolean limited;
    }
    static void add(Result r,File f,String system,File root)throws IOException{
        String source=uri(f,root);Game game=new Game(f.getName(),system,source);
        try{ForjaImport.Candidate c=null;if(PcGameValidator.pc(system)&&f.isDirectory())c=ForjaImport.pc(f);else if(f.isFile())try(InputStream in=new FileInputStream(f)){c=ForjaImport.rom(f.getName(),in,system,f);}if(c!=null&&system.equals(c.system))game=c.game(source);}catch(Exception ignored){}
        r.games.add(game);
    }
    static boolean step(Result r){if(++r.checked>30000){r.limited=true;return false;}return true;}
    static void scanConsole(File folder,String system,File root,Result r,int depth)throws IOException{
        if(depth>8){r.limited=true;return;}
        File[] files=children(folder);
        boolean pc=system.equals("Visual Novel")||system.equals("RPG Maker");
        if(pc&&depth>0&&pcGame(folder,system)){add(r,folder,system,root);return;}
        if(!pc&&multi(system)&&depth>0){
            for(File f:files)if(match(f,system)){add(r,folder,system,root);return;}
        }
        boolean descriptor=false;
        if(multi(system))for(File f:files)if(f.isFile()&&Arrays.asList("cue","gdi","m3u").contains(ext(f)))descriptor=true;
        for(File f:files){
            if(!step(r))return;
            try{
                if(f.isDirectory()){
                    // A PC game directory contains its resources. Do not traverse arbitrary asset trees.
                    if(pc){if(depth==0&&pcGame(f,system))add(r,f,system,root);}
                    else scanConsole(f,system,root,r,depth+1);
                }else if(!pc&&match(f,system)){
                    if(descriptor&&Arrays.asList("bin","img").contains(ext(f)))continue;
                    add(r,f,system,root);
                }
            }catch(IOException e){r.errors++;}
        }
    }
    static Result scan(Context c,String selected)throws IOException{
        File root=ensure(c);Result r=new Result();
        for(int i=0;i<FOLDERS.length;i++){
            for(int j=1;j<FOLDERS[i].length;j++){
                String system=Systems.GROUPS[i][j];
                if(selected!=null&&!system.equals(selected))continue;
                File folder=new File(new File(root,FOLDERS[i][0]),FOLDERS[i][j]);
                try{scanConsole(folder,system,root,r,0);}catch(IOException e){r.errors++;}
                if(r.limited)return r;
            }
        }
        return r;
    }
}
