package com.mxlfall.forjaemulador;

import java.io.*;
import com.mxlfall.forja.PcGameValidator;

/** Reuse the original Forja detector for RPG Maker; no desktop code execution. */
final class RpgLaunchSource113 {
    static final String UNSUPPORTED="RPG Maker 2000/2003: jogo reconhecido, motor de execução ainda indisponível.";
    static String kind(File game)throws IOException{
        String type=PcGameValidator.rpg(game);
        if("RPG Maker MV".equals(type)||"RPG Maker MZ".equals(type))return "modern";
        if("RPG Maker XP".equals(type)||"RPG Maker VX".equals(type)||"RPG Maker VX Ace".equals(type))return "classic";
        if("RPG Maker 2000/2003".equals(type))throw new IOException(UNSUPPORTED);
        throw new IOException("Arquivos-base RPG Maker ausentes ou incompatíveis.");
    }
    // The same bounded canonical-path policy used by the VN launcher, without
    // making the RPG detector's standalone host test depend on VN classes.
    private static File within(File root,String relative)throws IOException{
        if(relative==null||relative.isEmpty()||relative.length()>4096||relative.indexOf('\\')>=0||relative.indexOf(0)>=0)throw new IOException("Caminho inválido");
        File boundary=root.getCanonicalFile(),current=boundary;
        for(String part:relative.split("/",-1)){
            if(part.isEmpty()||part.equals(".")||part.equals(".."))throw new IOException("Caminho inválido");
            current=new File(current,part);
            if(java.nio.file.Files.isSymbolicLink(current.toPath())||!current.equals(current.getCanonicalFile()))throw new IOException("Link simbólico não permitido");
        }
        if(!current.getPath().startsWith(boundary.getPath()+File.separator))throw new IOException("Caminho fora da origem");
        return current;
    }
    static File archive(File root,String member)throws IOException{
        File boundary=root.getCanonicalFile(),candidate=within(boundary,member);
        if(!candidate.exists())throw new IOException("Entrada RPG Maker ausente");
        if(!candidate.isDirectory())candidate=candidate.getParentFile();
        for(int depth=0;depth<64&&candidate!=null;depth++,candidate=candidate.getParentFile()){
            if(!candidate.equals(boundary)&&!candidate.getPath().startsWith(boundary.getPath()+File.separator))break;
            if(!PcGameValidator.rpg(candidate).isEmpty()){
                File parent=candidate.getParentFile();
                if("www".equalsIgnoreCase(candidate.getName())&&!candidate.equals(boundary)&&parent!=null&&
                   PcGameValidator.rpg(parent).equals(PcGameValidator.rpg(candidate)))return parent;
                return candidate;
            }
            if(candidate.equals(boundary))break;
        }
        throw new IOException("Pasta RPG Maker não encontrada na extração.");
    }
}
