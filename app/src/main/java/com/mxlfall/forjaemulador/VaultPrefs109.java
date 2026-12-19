package com.mxlfall.forjaemulador;

import android.util.Xml;
import android.content.Context;
import org.xmlpull.v1.XmlPullParser;
import java.io.*;
import java.util.*;

/** Read Android's committed preference file, not the launcher's process cache.
 * The engines run in separate processes. A .bak sibling means that Android
 * has not finished committing the replacement. Never certify that generation. */
final class VaultPrefs109 {
    /** Android may identify its trusted app-private directory as /data/user/0
     * or /data/data. Resolve only that OS-provided base; still reject links in
     * shared_prefs and in the requested XML file itself. */
    static File file(Context ctx,String name)throws IOException{
        File base=new File(ctx.getApplicationInfo().dataDir).getCanonicalFile();
        File prefs=GameTree106.child(base,"shared_prefs");
        return GameTree106.child(prefs,name+".xml");
    }
    static File pending(File xml){return new File(xml.getPath()+".bak");}
    static Map<String,Object> read(File xml)throws Exception{
        Map<String,Object> result=new LinkedHashMap<>();
        if(pending(xml).exists())throw new IOException("Preferências em gravação");
        if(!xml.exists())return result;
        if(!LocalGameDiscovery121.safe(xml)||!xml.isFile()||xml.length()>4194304)
            throw new IOException("Preferências inválidas");
        try(InputStream stream=new FileInputStream(xml)){
            XmlPullParser p=Xml.newPullParser();
            p.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL,false);
            p.setInput(stream,"UTF-8");
            if(p.nextTag()!=XmlPullParser.START_TAG||!"map".equals(p.getName()))throw new IOException("Mapa inválido");
            while(p.nextTag()==XmlPullParser.START_TAG){
                String kind=p.getName(),name=p.getAttributeValue(null,"name"),value=p.getAttributeValue(null,"value");
                if(name==null||name.length()>4096||result.containsKey(name))throw new IOException("Chave inválida");
                Object parsed;
                switch(kind){
                    case "string": parsed=p.nextText();break;
                    case "set":{
                        Set<String> items=new TreeSet<>();
                        while(p.nextTag()==XmlPullParser.START_TAG){
                            if(!"string".equals(p.getName()))throw new IOException("Conjunto inválido");
                            items.add(p.nextText());
                        }
                        if(!"set".equals(p.getName()))throw new IOException("Conjunto incompleto");
                        parsed=items;break;
                    }
                    case "int":parsed=Integer.valueOf(value);break;
                    case "long":parsed=Long.valueOf(value);break;
                    case "float":parsed=Float.valueOf(value);break;
                    case "boolean":
                        if(!"true".equals(value)&&!"false".equals(value))throw new IOException("Booleano inválido");
                        parsed=Boolean.valueOf(value);break;
                    default:throw new IOException("Tipo de preferência incompatível");
                }
                if(!"string".equals(kind)&&!"set".equals(kind)&&p.nextTag()!=XmlPullParser.END_TAG)throw new IOException("Valor inválido");
                if(p.getEventType()!=XmlPullParser.END_TAG||!kind.equals(p.getName()))throw new IOException("Valor incompleto");
                result.put(name,parsed);
                if(result.size()>100000)throw new IOException("Preferências demais");
            }
            if(!"map".equals(p.getName()))throw new IOException("Mapa incompleto");
            int event=p.next();
            while(event==XmlPullParser.TEXT&&p.isWhitespace())event=p.next();
            if(event!=XmlPullParser.END_DOCUMENT)throw new IOException("Mapa incompleto");
        }
        if(pending(xml).exists())throw new IOException("Preferências em gravação");
        return result;
    }
}
