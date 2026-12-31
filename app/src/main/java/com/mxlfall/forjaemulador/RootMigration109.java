package com.mxlfall.forjaemulador;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/**
 * Pure rules for a same-parent change of library visibility. Neither a missing
 * source nor a name match alone proves that a rename completed.
 */
final class RootMigration109 {
    static final String AUTHORITY="com.android.externalstorage.documents";
    enum Recovery { CANCEL_BEFORE_RENAME, FINISH_RENAME, BLOCK }
    static final class Plan {
        final String previous,next,parent;
        Plan(String previous,boolean visible){
            checkId(previous);
            int separator=Math.max(previous.lastIndexOf('/'),previous.lastIndexOf(':'));
            String leaf=previous.substring(separator+1);
            if(!leaf.equalsIgnoreCase("Forja")&&!leaf.equalsIgnoreCase(".Forja"))
                throw new IllegalArgumentException("Pasta Forja inválida");
            if(separator==previous.indexOf(':'))throw new IllegalArgumentException("Selecione a pasta-pai do Forja");
            parent=previous.substring(0,separator);
            String desired=visible?"Forja":".Forja";
            if(leaf.equalsIgnoreCase(desired))throw new IllegalArgumentException("A pasta já tem essa visibilidade");
            this.previous=previous;next=parent+"/"+desired;
            checkId(next);
        }
        boolean containsPrevious(String document){return contains(previous,document);}
        String document(String document){
            checkId(document);
            return containsPrevious(document)?next+document.substring(previous.length()):document;
        }
    }
    private static void checkId(String id){
        if(id==null||id.length()>8192||id.indexOf('\\')>=0||id.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Documento inválido");
        int colon=id.indexOf(':');
        if(colon<=0||!id.substring(0,colon).matches("[A-Za-z0-9-]+")||id.indexOf(':',colon+1)>=0)
            throw new IllegalArgumentException("Volume inválido");
        String rel=id.substring(colon+1);
        if(rel.isEmpty())return;
        for(String segment:rel.split("/",-1))
            if(segment.isEmpty()||segment.equals(".")||segment.equals(".."))
                throw new IllegalArgumentException("Caminho inválido");
    }
    static boolean contains(String root,String document){
        return root!=null&&document!=null&&(document.equals(root)||document.startsWith(root+(root.endsWith(":")?"":"/")));
    }

    /**
     * A valid parent listing is mandatory. Two roots, neither root, a
     * conflicting file, or a marker mismatch all require manual review.
     * After the native state has been published, reverting is never automatic.
     */
    static Recovery recover(boolean parentReadable,boolean oldExists,boolean newExists,
                            boolean oldMarker,boolean newMarker,boolean published){
        if(!parentReadable||oldExists==newExists)return Recovery.BLOCK;
        if(newExists&&newMarker&&!oldMarker)return Recovery.FINISH_RENAME;
        if(!published&&oldExists&&oldMarker&&!newMarker)return Recovery.CANCEL_BEFORE_RENAME;
        return Recovery.BLOCK;
    }

    /** Only IDs of migrated games may be rebound; a shared external URI is not a match. */
    static String gameId(String system,String uri){
        if(system==null||!system.matches("[a-z0-9]{1,16}")||uri==null||uri.length()>4096||
            !uri.startsWith("content://"+AUTHORITY+"/"))throw new IllegalArgumentException("Jogo inválido");
        return "saf53:"+system+":"+uri;
    }

    /** Multiple ROMs in one archive use the complete member-qualified ID. */
    static String gameId(String system,String uri,String member){
        String base=gameId(system,uri);
        if(member==null||member.isEmpty())return base;
        if(!(Classic158.supports(system)||Arrays.asList("nes","snes","n64","gb","gbc","gba","ps1").contains(system))||member.length()>4096||
            member.indexOf('\\')>=0||member.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Membro inválido");
        for(String segment:member.split("/",-1))
            if(segment.isEmpty()||segment.equals(".")||segment.equals(".."))throw new IllegalArgumentException("Membro inválido");
        String id=base+"\n"+member;
        if(id.length()>8192)throw new IllegalArgumentException("Identidade muito longa");
        return id;
    }
    static String migratedGameId(String system,String oldUri,String newUri,String id,String member){
        if(id.equals(gameId(system,oldUri)))return gameId(system,newUri);
        if(member!=null&&!member.isEmpty()&&id.equals(gameId(system,oldUri,member)))
            return gameId(system,newUri,member);
        throw new IllegalArgumentException("Identidade de origem divergente");
    }

    // These are the same identities used by GameVault106 and the runtime
    // launch adapters. The cart data itself is content-addressed and need not
    // move when a ROM changes its path.
    static Map<String,String> privateRoots(String system,String uri){
        String id=gameId(system,uri);
        Map<String,String> result=new LinkedHashMap<>();
        if(system.equals("vn")||system.equals("rpgm")){
            result.put("pc",system+"-data/"+digest(system+"\n"+(system.equals("vn")?id:uri)));
            result.put("text","translation-data/"+system+"/"+digest(system+"\n"+uri));
        }
        return result;
    }
    static List<String> controlScopes(String system,String uri){
        return controlScopes(system,uri,gameId(system,uri));
    }
    static List<String> controlScopes(String system,String uri,String id){
        validateIdentity(system,uri,id);
        List<String> result=new ArrayList<>();
        if(system.equals("vn")||system.equals("rpgm")){
            result.add(digest(uri));
            for(String name:new String[]{"Visual Novel","RPG Maker XP","RPG Maker VX","RPG Maker VX Ace","RPG Maker"})
                result.add(UUID.nameUUIDFromBytes((name+"\n"+uri).getBytes(StandardCharsets.UTF_8)).toString());
        }else if((Classic158.supports(system)||Arrays.asList("nes","snes","n64","gb","gbc","gba","ps1").contains(system))){
            result.add(UUID.nameUUIDFromBytes((system+"\n"+id).getBytes(StandardCharsets.UTF_8)).toString());
        }
        return result;
    }
    static Map<String,String> profileLinks(String system,String uri){
        return profileLinks(system,uri,gameId(system,uri));
    }
    static Map<String,String> profileLinks(String system,String uri,String id){
        validateIdentity(system,uri,id);
        String[] names=system.equals("vn")?new String[]{"Visual Novel"}:system.equals("rpgm")?
            new String[]{"RPG Maker XP","RPG Maker VX","RPG Maker VX Ace","RPG Maker MV","RPG Maker MZ"}:new String[]{system};
        Map<String,String> result=new LinkedHashMap<>();
        for(String name:names){
            String identity=name.equals("RPG Maker MV")||name.equals("RPG Maker MZ")?digest(uri):
                UUID.nameUUIDFromBytes((name+"\n"+((system.equals("vn")||system.equals("rpgm"))?uri:id)).getBytes(StandardCharsets.UTF_8)).toString();
            result.put(name,name+"\n"+identity);
        }
        return result;
    }
    private static void validateIdentity(String system,String uri,String id){
        String base=gameId(system,uri);
        if(base.equals(id))return;
        if(!id.startsWith(base+"\n")||!gameId(system,uri,id.substring(base.length()+1)).equals(id))
            throw new IllegalArgumentException("Identidade inválida");
    }
    static String digest(String text){
        try{
            byte[] bytes=MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex=new StringBuilder(64);
            for(byte b:bytes)hex.append(String.format(Locale.ROOT,"%02x",b&255));
            return hex.toString();
        }catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
}
