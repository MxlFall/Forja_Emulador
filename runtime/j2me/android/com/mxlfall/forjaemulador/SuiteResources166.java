package com.mxlfall.forjaemulador;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Collections;
import java.util.Map;

/** CLDC has one resource namespace per suite, even for String.class. */
public final class SuiteResources166 {
    private SuiteResources166(){}
    private static volatile Map<String,byte[]> resources=Collections.emptyMap();
    static void install(Map<String,byte[]> files){resources=files;}

    public static InputStream open(Class<?> owner,String path){
        if(owner==null||path==null)throw new NullPointerException();
        String name=path.startsWith("/")?path.substring(1):path;
        if(name.indexOf('\\')>=0||name.startsWith("/")||name.contains("../")||name.endsWith(".class"))return null;
        Map<String,byte[]> files=resources;
        byte[] data=null;
        if(!path.startsWith("/")){
            String type=owner.getName();
            int dot=type.lastIndexOf('.');
            if(dot>0)data=files.get(type.substring(0,dot+1).replace('.','/')+name);
        }
        if(data==null)data=files.get(name);
        return data==null?null:new ByteArrayInputStream(data);
    }
}
