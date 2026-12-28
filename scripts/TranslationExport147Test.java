package com.mxlfall.forjaemulador;
public final class TranslationExport147Test {
    public static void main(String[] args){
        String a=TranslationExport147.name("  O Jogo: edição / 2?  ",123,"abcd");
        if(!a.equals("O Jogo- edição - 2- - Tradução - 123-abcd.zip"))throw new AssertionError(a);
        String b=TranslationExport147.name("..",123,null);
        if(!b.startsWith("Jogo - Tradução"))throw new AssertionError(b);
        String c=TranslationExport147.name("🎮".repeat(120),123,"efgh");
        if(c.codePointCount(0,c.indexOf(" - Tradução"))!=60||!c.endsWith(".zip"))throw new AssertionError(c);
        if(TranslationExport147.name("Jogo",123,"abcd").equals(TranslationExport147.name("Jogo",123,"efgh")))throw new AssertionError("collision");
        System.out.println("Translation export: game name, safe characters, length and distinct ZIPs PASS");
    }
}
