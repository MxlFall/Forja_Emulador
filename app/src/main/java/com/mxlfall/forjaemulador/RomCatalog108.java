package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Optional offline title lookup. Exact system and explicitly typed checksum.
 * No fuzzy filename matches, networking, changes to save identity, or ROM data. */
final class RomCatalog108 {
    static final class Entry {
        final String title,version;
        Entry(String title,String version){this.title=title;this.version=version;}
    }
    private final Map<String,Entry> entries;
    private RomCatalog108(Map<String,Entry> entries){this.entries=entries;}
    static RomCatalog108 empty(){return new RomCatalog108(Collections.emptyMap());}
    Entry find(String system,String sha){return entries.get(system+":"+sha);}
    Entry lookup(String system,String identity,String titleKey){
        Entry exact=find(system,identity);
        return exact!=null||titleKey==null?exact:find(system,"sha1:"+titleKey);
    }
    private static final java.util.regex.Pattern KEY=java.util.regex.Pattern.compile("[0-9a-f]{64}|sha1:[0-9a-f]{40}");
    static RomCatalog108 read(InputStream input)throws IOException{
        // Bound bytes before decoding, including malformed or unterminated lines.
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        byte[] buf=new byte[8192];int n;
        while((n=input.read(buf))!=-1){
            if(bytes.size()+n>8*1024*1024)throw new IOException("Catálogo muito grande");
            bytes.write(buf,0,n);
        }
        Map<String,Entry> rows=new HashMap<>();Set<String> ambiguous=new HashSet<>();
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(
            new ByteArrayInputStream(bytes.toByteArray()),StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)))){
            String header=reader.readLine();
            if(!"forja-rom-catalog-v1".equals(header))throw new IOException("Formato de catálogo inválido");
            String line;int count=0;
            while((line=reader.readLine())!=null){
                if(line.isEmpty()||line.startsWith("#"))continue;
                if(++count>60000)throw new IOException("Limite de catálogo");
                String[] p=line.split("\\t",-1);
                if(p.length==3&&p[1].startsWith("sha1:"))p=new String[]{p[0],p[1],p[2],""};
                if(p.length!=4||!Arrays.asList("nes","snes","n64","gb","gbc","gba").contains(p[0])||
                    !KEY.matcher(p[1]).matches()||!valid(p[2],false)||!valid(p[3],true))
                    throw new IOException("Registro de catálogo inválido");
                String key=p[0]+":"+p[1];
                if(ambiguous.contains(key))continue;
                Entry previous=rows.get(key);
                if(previous!=null&&(!previous.title.equals(p[2])||!previous.version.equals(p[3]))){
                    rows.remove(key);ambiguous.add(key);
                }else rows.put(key,new Entry(p[2],p[3]));
            }
        }
        return new RomCatalog108(Collections.unmodifiableMap(rows));
    }
    private static boolean valid(String value,boolean empty){
        return (empty||!value.isEmpty())&&value.length()<=256&&value.equals(value.trim())&&
            value.codePoints().noneMatch(c->Character.isISOControl(c)||c==0xfffd);
    }
}
