package com.mxlfall.forjaemulador;

final class TranslationExport147 {
    private TranslationExport147(){}
    static String name(String title,long timestamp,String suffix){
        String safe=title==null?"":title.replaceAll("[\\p{Cntrl}\\\\/:*?\"<>|]","-").replaceAll("\\s+"," ").trim();
        safe=safe.replaceAll("^[. ]+|[. ]+$","");
        if(safe.codePointCount(0,safe.length())>60)safe=safe.substring(0,safe.offsetByCodePoints(0,60)).trim();
        safe=safe.replaceAll("[. ]+$","");
        if(safe.isEmpty())safe="Jogo";
        return safe+" - Tradução - "+timestamp+(suffix==null||suffix.isEmpty()?"":"-"+suffix)+".zip";
    }
}
