package com.mxlfall.forja;

import android.content.Context;
import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;

public final class RenPyGames {
    static final class Prepared {
        final File game,saves;
        final String sourceUri;
        Prepared(File game,File saves){this(game,saves,null);}
        Prepared(File game,File saves,String sourceUri){this.game=game;this.saves=saves;this.sourceUri=sourceUri;}
    }
    public static boolean hasStorageAccess(Context c){
        if(android.os.Build.VERSION.SDK_INT>=30)return android.os.Environment.isExternalStorageManager();
        return c.checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE)==android.content.pm.PackageManager.PERMISSION_GRANTED
            && c.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)==android.content.pm.PackageManager.PERMISSION_GRANTED;
    }
    public static File resolveExternalFolder(Context c,String sourceUri)throws IOException{
        if(!hasStorageAccess(c))throw new IOException("Autorize o acesso aos arquivos nas configurações do Android.");
        Uri uri=Uri.parse(sourceUri);
        if(!"com.android.externalstorage.documents".equals(uri.getAuthority())||!DocumentsContract.isTreeUri(uri))
            throw new IOException("Selecione uma pasta local na memória interna ou no cartão SD. Provedores de nuvem e arquivos compactados não permitem execução direta.");
        String id;
        try{id=DocumentsContract.getDocumentId(uri);}catch(IllegalArgumentException e){id=DocumentsContract.getTreeDocumentId(uri);}
        int colon=id.indexOf(':');
        if(colon<=0)throw new IOException("Não foi possível identificar o volume da pasta.");
        String volume=id.substring(0,colon),relative=id.substring(colon+1);
        if(relative.startsWith("/")||relative.isEmpty())throw new IOException("Selecione a pasta específica do jogo, não a raiz do armazenamento.");
        File root=null;
        if("primary".equalsIgnoreCase(volume))root=android.os.Environment.getExternalStorageDirectory();
        else if(android.os.Build.VERSION.SDK_INT>=30){
            android.os.storage.StorageManager sm=(android.os.storage.StorageManager)c.getSystemService(Context.STORAGE_SERVICE);
            for(android.os.storage.StorageVolume v:sm.getStorageVolumes()){
                if(volume.equalsIgnoreCase(v.getUuid())){root=v.getDirectory();break;}
            }
        }else if(volume.matches("[A-Za-z0-9-]+")){
            File candidate=new File("/storage",volume);
            if(candidate.isDirectory())root=candidate;
        }
        if(root==null)throw new IOException("Volume de armazenamento indisponível.");
        root=root.getCanonicalFile();
        File selected=new File(root,relative).getCanonicalFile();
        if(!selected.getPath().startsWith(root.getPath()+File.separator)||!selected.isDirectory()||!selected.canRead())
            throw new IOException("Não foi possível ler a pasta original. Verifique a permissão e se o jogo foi movido.");
        return selected;
    }
    public static File resolveExternalGame(Context c,String sourceUri)throws IOException{
        File selected=resolveExternalFolder(c,sourceUri);
        File game=PcGameValidator.renpy(selected);
        if(game==null)throw new IOException(PcGameValidator.requirements("Visual Novel"));
        return game;
    }
    // Inspect only bounded text metadata; never import or execute the PC engine.
    static String detectedVersion(File game){
        File parent=game.getParentFile();
        File[] roots="game".equalsIgnoreCase(game.getName())&&parent!=null?new File[]{parent,game}:new File[]{game};
        for(File base:roots){
            for(String rel:new String[]{"renpy/vc_version.py","renpy/version.py","renpy/__init__.py","renpy/version.txt"}){
                try{
                    File f=new File(base,rel);
                    if(!f.isFile()||!f.getCanonicalPath().startsWith(base.getCanonicalPath()+File.separator))continue;
                    String s=GameData.read(f,512*1024);
                    String version=RenPyEngineChoice.parse(s,rel.endsWith(".txt"));
                    if(!version.isEmpty())return version;
                }catch(Exception ignored){}
            }
        }
        return "";
    }
    static String digest(String s)throws Exception{
        byte[] b=MessageDigest.getInstance("SHA-256").digest(s.getBytes("UTF-8"));
        StringBuilder out=new StringBuilder();for(byte v:b)out.append(String.format(Locale.ROOT,"%02x",v&255));return out.toString();
    }
    static void mkdir(File f)throws IOException{if(!f.isDirectory()&&!f.mkdirs())throw new IOException("Não foi possível criar pasta privada.");}
    public static boolean validateSaveDir(Context c,String path)throws IOException{
        File f=new File(path).getCanonicalFile(),root=ForjaFolders.root().getCanonicalFile();
        File parent=f.getParentFile();
        if("RenPy7".equals(f.getName())&&parent!=null&&"Saves".equals(parent.getName())){f=parent;parent=f.getParentFile();}
        return f.isDirectory()&&"Saves".equals(f.getName())&&parent!=null&&parent.getParentFile()!=null&&GameData.DIR.equals(parent.getParentFile().getName())&&f.getPath().startsWith(root.getPath()+File.separator)&&new File(parent,"jogo.json").isFile();
    }
    static Prepared selfTest(Context c)throws Exception{return selfTest(c,false);}
    static Prepared selfTest(Context c,boolean legacy)throws Exception{
        // Independent scripts and caches: never run a real game or overwrite its saves.
        File home=new File(c.getFilesDir(),legacy?"forja-games/self-test-7":"forja-games/self-test-8").getCanonicalFile();
        File game=new File(home,"game"),saves=new File(home,"saves");
        mkdir(game);mkdir(saves);
        String code="define config.name = \"Forja - teste\"\n"
            +"define config.version = \"1\"\n"
            +"label start:\n"
            +"    $ actual = renpy.version_only\n"
            +"    $ expected = \""+(legacy?"7.8.7":"8.5.0")+"\"\n"
            +"    python:\n"
            +"        import os\n"
            +"        logdir = os.environ.get('FORJA_LOG_DIR')\n"
            +"        if logdir:\n"
            +"            with open(os.path.join(logdir, 'startup.txt'), 'a') as out:\n"
            +"                out.write('FORJA_SELFTEST: actual=' + str(actual) + ' expected=' + expected + '\\n')\n"
            +"    if not actual.startswith(expected):\n"
            +"        \"Falha: motor inesperado [actual].\"\n"
            +"        return\n"
            +"    \"Forja: Ren'Py [actual] iniciou corretamente.\"\n"
            +"    menu:\n"
            +"        \"Continuar\":\n"
            +"            python:\n"
            +"                if logdir:\n"
            +"                    with open(os.path.join(logdir, 'startup.txt'), 'a') as out:\n"
            +"                        out.write('FORJA_SELFTEST: dialogue_choice_completed\\n')\n"
            +"            \"Teste de dialogo e escolha concluido.\"\n"
            +"    \"Abra o menu Forja e teste os controles, slots e capturas.\"\n"
            +"    return\n";
        File script=new File(game,"script.rpy");
        // Avoid recompiling the self-test when it has not changed.
        if(!script.isFile()||!code.equals(GameData.read(script,65536))){
            GameData.write(script,code);
            new File(game,"script.rpyc").delete();
        }
        return new Prepared(game,saves);
    }
    static Prepared prepare(Context c,Game g)throws Exception{
        File game=resolveExternalGame(c,g.uri);
        File home=GameData.ensure(c,g);
        GameData.migrate(c,g,home);
        File saves=ForjaFolders.dir(home,"Saves");
        return new Prepared(game,saves,g.uri);
    }
}
