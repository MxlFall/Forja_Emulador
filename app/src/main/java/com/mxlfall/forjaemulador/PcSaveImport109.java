package com.mxlfall.forjaemulador;

import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import java.util.function.BooleanSupplier;

/** Import adapters for native saves. Never deserialize executable pickle/Marshal objects. */
final class PcSaveImport109 {
    static final long MAX_FILE=128L*1024*1024;
    static final int MAX_TEXT=6*1024*1024;
    static final String ALPHABET="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    static boolean vn(String engine){return "RenPy7".equals(engine)||"RenPy8".equals(engine);}
    static boolean classic(String engine){return Arrays.asList("XP","VX","VX Ace").contains(engine);}
    static String extension(String engine){return "XP".equals(engine)?"rxdata":"VX".equals(engine)?"rvdata":"rvdata2";}
    static boolean modern(String engine){return "MV".equals(engine)||"MZ".equals(engine);}
    static void check(BooleanSupplier stop)throws IOException{
        if(stop.getAsBoolean()||Thread.currentThread().isInterrupted())throw new InterruptedIOException("Cancelado");
    }
    static boolean plain(File f)throws IOException{
        return f.isAbsolute()&&f.equals(f.getCanonicalFile())&&!Files.isSymbolicLink(f.toPath());
    }
    /** Direct-save destinations are engine-specific and belong to the
     * verified game's own external data root, not the obsolete private root. */
    static File destination125(File gameData,String system,String engine,File planned,boolean create)throws IOException{
        if(gameData==null||!plain(gameData)||gameData.exists()&&!gameData.isDirectory())throw new IOException("Pasta de dados inválida.");
        String relative;
        if("vn".equals(system)&&vn(engine))relative=new File(gameData,"Saves/.forja-159").isFile()?"Slots/"+engine:engine+"/Slots";
        else if("rpgm".equals(system)&&classic(engine))relative="Saves";
        else if("rpgm".equals(system)&&modern(engine))relative="Slots/"+engine;
        else throw new IOException("Motor incompatível.");
        File expected=gameData;
        for(String part:relative.split("/")){
            expected=new File(expected,part);
            if(!plain(expected)||expected.exists()&&!expected.isDirectory())throw new IOException("Destino de save inválido.");
        }
        if(!expected.equals(planned))throw new IOException("Destino não pertence ao motor deste jogo.");
        if(create){
            Files.createDirectories(expected.toPath());
            if(!plain(expected)||!Files.isDirectory(expected.toPath(),LinkOption.NOFOLLOW_LINKS))
                throw new IOException("Não foi possível preparar a pasta.");
        }
        return expected;
    }
    static boolean candidate(File f,String engine)throws IOException{
        String n=f.getName().toLowerCase(Locale.ROOT);
        if(n.startsWith(".")||n.endsWith(".data")||n.matches(".* \\[[a-f0-9]{16}\\][.](save|state)")||n.endsWith(".partial")||n.endsWith(".current")||n.endsWith(".pending")||
            !plain(f)||!Files.isRegularFile(f.toPath(),LinkOption.NOFOLLOW_LINKS)||f.length()<2||f.length()>MAX_FILE)return false;
        try(InputStream in=Files.newInputStream(f.toPath(),LinkOption.NOFOLLOW_LINKS)){
            int a=in.read(),b=in.read();
            if(vn(engine))return a==0x50&&b==0x4b;
            if(classic(engine)){
                if(n.matches(".*\\.(rxdata|rvdata|rvdata2)")&&!n.endsWith("."+extension(engine)))return false;
                return a==4&&b==8;
            }
            if(modern(engine)){
                if(n.endsWith(".rpgsave")&&!"MV".equals(engine)||n.endsWith(".rmmzsave")&&!"MZ".equals(engine))return false;
                return f.length()<=MAX_TEXT&&(n.endsWith(".rpgsave")||n.endsWith(".rmmzsave")||n.endsWith(".json")||
                    a=='{'||"MZ".equals(engine)&&a==0x78||"MV".equals(engine)&&ALPHABET.indexOf((char)a)>=0&&ALPHABET.indexOf((char)b)>=0);
            }
        }
        return false;
    }
    static List<File> list(File home,String engine,BooleanSupplier stop)throws IOException{
        if(!plain(home)||!home.isDirectory())throw new IOException("Pasta de dados inválida.");
        List<File> result=new ArrayList<>();
        for(String folder:new String[]{"Saves","Slots"}){
            File dir=new File(home,folder);
            if(!plain(dir)||!dir.isDirectory())throw new IOException("Pasta de saves inacessível.");
            try(DirectoryStream<Path> entries=Files.newDirectoryStream(dir.toPath())){
                int visited=0;
                for(Path path:entries){
                    check(stop);
                    if(++visited>2048||result.size()>=256)throw new IOException("Muitos arquivos para listar de uma vez. Nenhum save ou backup foi alterado.");
                    if(candidate(path.toFile(),engine))result.add(path.toFile());
                }
            }
        }
        result.sort(Comparator.comparing(File::getName,String.CASE_INSENSITIVE_ORDER).thenComparing(File::getAbsolutePath));
        return result;
    }
    static void renpy(File f,String engine,BooleanSupplier stop)throws IOException{
        boolean log=false;long total=0;Set<String> names=new HashSet<>();
        try(ZipFile zip=new ZipFile(f)){
            if(zip.size()>64)throw new IOException("Save Ren’Py inválido.");
            Enumeration<? extends ZipEntry> entries=zip.entries();
            byte[] buf=new byte[65536];
            while(entries.hasMoreElements()){
                check(stop);ZipEntry e=entries.nextElement();String n=e.getName();
                if(e.isDirectory()||n.isEmpty()||n.length()>128||n.contains("/")||n.contains("\\")||!names.add(n)||e.getSize()<0||e.getSize()>256L*1024*1024-total)
                    throw new IOException("Estrutura Ren’Py inválida.");
                if("log".equals(n)&&e.getSize()>0)log=true;
                CRC32 crc=new CRC32();long count=0;
                ByteArrayOutputStream version="renpy_version".equals(n)&&e.getSize()<1024?new ByteArrayOutputStream():null;
                try(InputStream in=zip.getInputStream(e)){
                    int got;while((got=in.read(buf))!=-1){
                        check(stop);count+=got;total+=got;
                        if(count>e.getSize()||total>256L*1024*1024)throw new IOException("Save Ren’Py grande demais.");
                        crc.update(buf,0,got);if(version!=null)version.write(buf,0,got);
                    }
                }
                if(count!=e.getSize()||crc.getValue()!=e.getCrc())throw new IOException("Save Ren’Py corrompido.");
                if(version!=null){
                    String value=new String(version.toByteArray(),StandardCharsets.UTF_8);
                    java.util.regex.Matcher match=java.util.regex.Pattern.compile("(?<![0-9])([678])\\.[0-9]+\\.[0-9]+").matcher(value);
                    if(match.find()&&!engine.endsWith(match.group(1)))throw new IOException("Save de outra versão do Ren’Py.");
                }
            }
        }
        if(!log)throw new IOException("Save Ren’Py sem log.");
    }
    private static String utf8(byte[] bytes)throws IOException{
        return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
    }
    /** MZ desktop zlib bytes or its UTF-8 transport of a binary string. */
    private static String inflate(byte[] compressed,BooleanSupplier stop)throws IOException{
        Inflater inflater=new Inflater();
        try{
            inflater.setInput(compressed);ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];
            while(!inflater.finished()){
                check(stop);int n=inflater.inflate(buf);
                if(n==0&&!inflater.finished())throw new IOException("Save MZ incompleto.");
                if(out.size()+n>MAX_TEXT)throw new IOException("Save MZ grande demais.");
                out.write(buf,0,n);
            }
            if(inflater.getRemaining()!=0)throw new IOException("Dados adicionais no save MZ.");
            return utf8(out.toByteArray());
        }catch(DataFormatException invalid){throw new IOException("Compressão MZ inválida.",invalid);}
        finally{inflater.end();}
    }
    private static final class Bits {
        final String data;int pos;
        Bits(String s){data=s;}
        int read(int n)throws IOException{
            if(n>20||pos+n>data.length()*6L)throw new IOException("Save MV incompleto.");
            int result=0;
            for(int i=0;i<n;i++,pos++){
                int value=ALPHABET.indexOf(data.charAt(pos/6));
                if(value<0)throw new IOException("Base64 MV inválida.");
                result|=((value>>(5-pos%6))&1)<<i;
            }
            return result;
        }
    }
    /** Bounded LZ-string base64 decoder, as used by stock MV. */
    static String mv(String input,BooleanSupplier stop)throws IOException{
        String value=input.trim();
        if(value.length()>MAX_TEXT)throw new IOException("Save MV grande demais.");
        int end=value.length(),padding=0;while(end>0&&value.charAt(end-1)=='='){end--;if(++padding>3)throw new IOException("Base64 MV inválida.");}
        value=value.substring(0,end);
        if(value.isEmpty())throw new IOException("Save MV inválido.");
        Bits b=new Bits(value);int first=b.read(2);
        if(first>1)throw new IOException("Save MV vazio.");
        String w=String.valueOf((char)b.read(first==0?8:16));
        List<String> dict=new ArrayList<>(Arrays.asList(null,null,null,w));
        StringBuilder out=new StringBuilder(w);int bits=3,enlarge=4;long dictionaryChars=1;
        while(true){
            check(stop);
            int code=b.read(bits);
            if(code==2){
                if(value.length()*6L-b.pos>6)throw new IOException("Dados adicionais no save MV.");
                while(b.pos<value.length()*6L)if(b.read(1)!=0)throw new IOException("Dados adicionais no save MV.");
                return out.toString();
            }
            if(code==0||code==1){
                String literal=String.valueOf((char)b.read(code==0?8:16));
                code=dict.size();dict.add(literal);dictionaryChars++;enlarge--;
            }
            if(enlarge==0){if(bits>=20)throw new IOException("Dicionário MV grande demais.");enlarge=1<<bits++;}
            String entry;
            if(code>=3&&code<dict.size())entry=dict.get(code);
            else if(code==dict.size())entry=w+w.charAt(0);
            else throw new IOException("Dicionário MV inválido.");
            if(out.length()+entry.length()>MAX_TEXT||dictionaryChars+w.length()+1>16L*1024*1024||dict.size()>=262144)
                throw new IOException("Save MV grande demais.");
            out.append(entry);dict.add(w+entry.charAt(0));dictionaryChars+=w.length()+1;enlarge--;w=entry;
            if(enlarge==0){if(bits>=20)throw new IOException("Dicionário MV grande demais.");enlarge=1<<bits++;}
        }
    }
    static String modernContents(File f,String engine,BooleanSupplier stop)throws IOException{
        if(f.length()>MAX_TEXT)throw new IOException("Save grande demais.");
        byte[] data=Files.readAllBytes(f.toPath());
        if(data.length>MAX_TEXT)throw new IOException("Save grande demais.");
        int prefix=0;while(prefix<data.length&&(data[prefix]==' '||data[prefix]=='\t'||data[prefix]=='\r'||data[prefix]=='\n'))prefix++;
        if(prefix<data.length&&data[prefix]=='{')return utf8(data);
        if("MV".equals(engine))return mv(utf8(data),stop);
        try{return inflate(data,stop);}
        catch(InterruptedIOException cancelled){throw cancelled;}
        catch(IOException raw){
            String s=utf8(data);byte[] binary=new byte[s.length()];
            for(int i=0;i<s.length();i++){if(s.charAt(i)>255)throw raw;binary[i]=(byte)s.charAt(i);}
            return inflate(binary,stop);
        }
    }
    static void jsonBounds(String raw)throws IOException{
        if(raw==null||raw.length()>MAX_TEXT)throw new IOException("Save grande demais.");
        boolean text=false,escaped=false;int depth=0;
        for(int i=0;i<raw.length();i++){
            char c=raw.charAt(i);
            if(text){if(escaped)escaped=false;else if(c=='\\')escaped=true;else if(c=='"')text=false;}
            else if(c=='"')text=true;
            else if(c=='{'||c=='['){if(++depth>128)throw new IOException("Save JSON muito profundo.");}
            else if(c=='}'||c==']'){if(--depth<0)throw new IOException("Save JSON inválido.");}
        }
        if(text||depth!=0)throw new IOException("Save JSON incompleto.");
    }
    static String targetName(String engine,int slot)throws IOException{
        if(vn(engine)&&slot>=1&&slot<=6)return "forja-import-"+slot+".pending";
        if(classic(engine)&&slot>=1&&slot<=16)return "Save"+("VX Ace".equals(engine)?String.format(Locale.ROOT,"%02d",slot):String.valueOf(slot))+"."+extension(engine);
        if(modern(engine)&&slot==6)return "666f726a612d36.save";
        throw new IOException("Slot incompatível.");
    }
    static boolean occupied(File dir,String engine,int slot)throws IOException{
        String target=targetName(engine,slot);
        File[] entries=dir.listFiles();if(entries==null)throw new IOException("Pasta de destino inacessível.");
        for(File f:entries){
            String n=f.getName().toLowerCase(Locale.ROOT);
            if(n.equals(target.toLowerCase(Locale.ROOT)))return true;
            if(vn(engine)&&n.matches("forja-"+slot+"(?:-[^.]+)?\\.save"))return true;
            if(classic(engine)&&n.matches("save0*"+slot+"\\."+extension(engine)))return true;
        }
        return false;
    }
}
