package com.mxlfall.forja;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Set;
import java.util.TreeSet;
import java.util.List;

/** Narrow MV compatibility adapters; never expose Node, OS APIs or write game files. */
final class RpgMvCompat {
    static String adapt(String name,String source){
        // Match known plugin code, not arbitrary JS or similarly named plugins.
        if(name.equals("SRD_GameUpgrade.js")){
            String original="_.isNewNWjs = process.versions['node-webkit'] >= \"0.13.0\" && Utils.RPGMAKER_VERSION >= \"1.6.0\";";
            if(source.contains(original))return source.replace(original,
                "_.isNewNWjs = typeof process !== 'undefined' && !!process.versions && process.versions['node-webkit'] >= \"0.13.0\" && Utils.RPGMAKER_VERSION >= \"1.6.0\";");
        }
        if(name.equals("SRD_PreloaderCore.js")){
            String audio="_.setAudioAll = function(folder) {",image="_.setImageAll = function(folder) {";
            String a="if(this.isNwjs) {\n\t\t\tthis.setAudioAll(folder)";
            String i="if(this.isNwjs) {\n\t\t\t_.setImageAll(folder)";
            // Normalize newline style only after every expected anchor is found.
            String s=source.replace("\r\n","\n");
            if(!s.contains(audio)||!s.contains(image)||!s.contains(a)||!s.contains(i))return source;
            s=s.replace(audio,audio+
                "\n\tif(typeof ForjaResources !== 'undefined') {"+
                "\n\t\tthis.audioPreloads[folder] = JSON.parse(ForjaResources.list('audio', folder, Decrypter.hasEncryptedAudio ? '.rpgmvo' : AudioManager.audioFileExt())); return;\n\t}");
            s=s.replace(image,image+
                "\n\tif(typeof ForjaResources !== 'undefined') {"+
                "\n\t\tthis.imagePreloads[folder] = JSON.parse(ForjaResources.list('img', folder, Decrypter.hasEncryptedImages ? '.rpgmvp' : '.png')); return;\n\t}");
            s=s.replace(a,a.replace("this.isNwjs","this.isNwjs || typeof ForjaResources !== 'undefined'"));
            s=s.replace(i,i.replace("this.isNwjs","this.isNwjs || typeof ForjaResources !== 'undefined'"));
            // The upstream preload scene uses a truthy [] for an absent folder.
            // It must not queue an undefined filename when there are no preloads.
            s=s.replace("_.audioPreloads[type][this._curIndex] : []","_.audioPreloads[type][this._curIndex] : null");
            s=s.replace("_.imagePreloads[type][this._curIndex] : []","_.imagePreloads[type][this._curIndex] : null");
            return s;
        }
        return source;
    }

    static List<String> list(RpgWebFiles files,String group,String folder,String ext)throws Exception{
        if(!files.engine.equals("MV")||group==null||folder==null||ext==null)throw new IOException("Invalid resource group");
        boolean valid=(group.equals("img")&&(ext.equals(".png")||ext.equals(".rpgmvp")))||
            (group.equals("audio")&&(ext.equals(".ogg")||ext.equals(".m4a")||ext.equals(".rpgmvo")||ext.equals(".rpgmvm")));
        if(!valid||folder.length()>512||folder.isEmpty())throw new IOException("Invalid resource folder");
        for(String part:folder.split("/",-1))
            if(part.isEmpty()||part.equals(".")||part.equals("..")||part.indexOf('\\')>=0||part.indexOf('\0')>=0)
                throw new IOException("Invalid resource path");
        File dir=files.resolve(new URI("https",files.host,"/"+group+"/"+folder,null));
        Set<String> names=new TreeSet<>();
        if(!dir.exists())return new ArrayList<>(names);
        if(!dir.isDirectory())throw new IOException("Not a resource folder");
        File[] entries=dir.listFiles();
        if(entries==null)throw new IOException("Cannot list resources");
        for(File f:entries){
            String n=f.getName();
            String actual=ext;
            if(group.equals("audio")){
                String alt=ext.equals(".ogg")?".m4a":ext.equals(".m4a")?".ogg":ext.equals(".rpgmvo")?".rpgmvm":".rpgmvo";
                if(n.endsWith(alt))actual=alt;
            }
            if(n.length()<=actual.length()||!n.endsWith(actual)||!f.isFile()||!f.canRead()||!f.getCanonicalFile().equals(f.getAbsoluteFile()))continue;
            names.add(n.substring(0,n.length()-actual.length()));
            if(names.size()>20000)throw new IOException("Too many resources");
        }
        return new ArrayList<>(names);
    }

    static String alternate(RpgWebFiles files,String src)throws Exception{
        URI uri=URI.create(src);
        File original=files.resolve(uri);
        String path=uri.getPath();
        if(!path.startsWith("/movies/")||!original.isFile())return "";
        String ext=path.endsWith(".mp4")?".webm":path.endsWith(".webm")?".mp4":"";
        if(ext.isEmpty())return "";
        URI other=new URI("https",files.host,path.substring(0,path.lastIndexOf('.'))+ext,null);
        File f=files.resolve(other);
        return f.isFile()&&f.canRead()?other.toASCIIString():"";
    }
}
