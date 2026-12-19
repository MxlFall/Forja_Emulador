package com.mxlfall.forja;
import java.util.*;
public final class ControlToggle109Test {
    static void equal(Object want,Object got){if(!Objects.equals(want,got))throw new AssertionError("Expected "+want+", got "+got);}
    public static void main(String[] args){
        String show="button.v1.controls_show", hide="button.v1.controls_hide";
        String x="layout.v1.controls_show.x", oldX="layout.v1.controls_hide.x";
        String skin="skin.v1.controls_show", oldSkin="skin.v1.controls_hide";
        Map<String,String> legacy=new LinkedHashMap<>(Map.of(show,"off",hide,"default",x,"0.1",oldX,"0.8",oldSkin,"custom.png","keyboard.mode","manual"));
        Map<String,String> migrated=ForjaProfileRules.collapseControlToggle(legacy);
        equal("default",migrated.get(show)); equal("0.8",migrated.get(x));equal("custom.png",migrated.get(skin));equal("manual",migrated.get("keyboard.mode"));
        equal(false,migrated.containsKey(hide));equal(false,migrated.containsKey(oldX));equal(false,migrated.containsKey(oldSkin));
        equal(migrated,ForjaProfileRules.collapseControlToggle(migrated));equal("default",legacy.get(hide));
        legacy.put(show,"default");legacy.put(skin,"canonical.png");
        migrated=ForjaProfileRules.collapseControlToggle(legacy);
        equal("0.1",migrated.get(x));equal("canonical.png",migrated.get(skin));
        Map<String,Object> typed=ForjaProfileRules.collapseControlToggle(Map.of(hide,"default",oldX,0.4f,"joystick.model",3));
        equal(0.4f,typed.get(x));equal(3,typed.get("joystick.model"));
        for(String system:List.of("nes","snes","n64","Visual Novel","RPG Maker XP","RPG Maker VX","RPG Maker VX Ace","RPG Maker MV","RPG Maker MZ")){
            Map<String,String> effective=ForjaProfileRules.resolve(system,Map.of(show,"off"),Map.of(hide,"default",oldX,"0.6"),null,null,Map.of(show,"off"),null,null);
            equal("off",effective.get(show));equal("0.6",effective.get(x));equal(false,effective.containsKey(hide));
        }
        equal("off",ForjaProfileRules.mergeProfileUpdate(legacy,legacy,Map.of(show,"off")).get(show));
        ForjaProfileRules.Profile universal=ForjaProfileRules.Profile.create("Perfil",null,legacy);
        equal(false,universal.settings.containsKey(hide));
        equal(1,ForjaProfileRules.toolIndex("controls_show"));equal(2,ForjaProfileRules.toolIndex("controls_hide"));
        equal("controls_show",ForjaProfileRules.canonicalTool("controls_hide"));
        equal("Ocultar controles",ForjaProfileRules.controlToggleLabel(true));equal("Mostrar controles",ForjaProfileRules.controlToggleLabel(false));
        equal("14_forja/desativar_controle.png",ForjaProfileRules.controlToggleArt(true));equal("14_forja/ativar_controle.png",ForjaProfileRules.controlToggleArt(false));
        System.out.println("PASS: control toggle migration, positions, typed preferences, profile precedence, legacy mapping");
    }
}
