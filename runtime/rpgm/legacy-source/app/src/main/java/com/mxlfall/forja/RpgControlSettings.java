package com.mxlfall.forja;

/** Versioned, bounded preferences for the RGSS overlay; never engine or path options. */
public final class RpgControlSettings {
    public static final RpgControlSettings DEFAULT=new RpgControlSettings(100,100,false);
    public final int sizePercent, opacityPercent;
    public final boolean visibleInitially;
    public RpgControlSettings(int sizePercent,int opacityPercent,boolean visibleInitially){
        if(sizePercent!=80&&sizePercent!=100&&sizePercent!=120)throw new IllegalArgumentException("Tamanho inválido.");
        if(opacityPercent!=50&&opacityPercent!=75&&opacityPercent!=100)throw new IllegalArgumentException("Opacidade inválida.");
        this.sizePercent=sizePercent;this.opacityPercent=opacityPercent;this.visibleInitially=visibleInitially;
    }
    public String encode(){return "forja-rgss-controls-v1\n"+sizePercent+"\n"+opacityPercent+"\n"+(visibleInitially?"1":"0")+"\n";}
    /** Unknown or damaged files are not silently rewritten. */
    public static RpgControlSettings decode(String text){
        if(text==null||text.length()>128)throw new IllegalArgumentException("Configuração inválida.");
        String[] lines=text.replace("\r\n","\n").split("\n",-1);
        if(lines.length!=5||!"forja-rgss-controls-v1".equals(lines[0])||!lines[4].isEmpty()||!("0".equals(lines[3])||"1".equals(lines[3])))throw new IllegalArgumentException("Configuração inválida.");
        if(!lines[1].matches("[0-9]{2,3}")||!lines[2].matches("[0-9]{2,3}"))throw new IllegalArgumentException("Configuração inválida.");
        return new RpgControlSettings(Integer.parseInt(lines[1]),Integer.parseInt(lines[2]),"1".equals(lines[3]));
    }
    public int scaledDp(int dp){if(dp<0||dp>1000)throw new IllegalArgumentException("Dimensão inválida.");return Math.round(dp*sizePercent/100f);}
}
