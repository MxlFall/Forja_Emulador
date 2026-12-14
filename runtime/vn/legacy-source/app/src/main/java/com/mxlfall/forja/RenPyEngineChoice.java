package com.mxlfall.forja;

import java.util.regex.*;

/** Conservative engine selection. Metadata is read as text, never executed. */
final class RenPyEngineChoice {
    static final String AUTO="auto", LEGACY="7", MODERN="8";
    private static final Pattern VERSION=Pattern.compile("[678]\\.[0-9]+\\.[0-9]+(?:\\.[0-9]+)?");
    private static final Pattern ASSIGN=Pattern.compile("(?m)^\\s*(?:version|version_only|renpy_version)\\s*(?::\\s*str\\s*)?=\\s*[uU]?[\"'](?:Ren['’]Py\\s+)?([678]\\.[0-9]+\\.[0-9]+(?:\\.[0-9]+)?)(?:\\+(?:unofficial|nightly))?[\"']\\s*(?:#.*)?$");
    static String normalize(String value){
        return AUTO.equals(value)||LEGACY.equals(value)?value:MODERN;
    }
    static String parse(String text,boolean plain){
        if(text==null)return "";
        if(plain&&VERSION.matcher(text.trim()).matches())return text.trim();
        Matcher m=ASSIGN.matcher(text);
        if(!m.find())return "";
        String version=m.group(1);
        while(m.find())if(!version.equals(m.group(1)))return "";
        return version;
    }
    static boolean useLegacy(String choice,String detected,boolean available){
        choice=normalize(choice);
        if(LEGACY.equals(choice)){
            if(!available)throw new IllegalStateException("Ren’Py 7 indisponível neste APK.");
            return true;
        }
        // Unknown, Ren'Py 6 and ambiguous metadata stay on the existing engine.
        // Never silently retry with the other runtime after a failure.
        return available&&AUTO.equals(choice)&&detected!=null&&VERSION.matcher(detected).matches()&&detected.startsWith("7.");
    }
    static String label(String choice){
        switch(normalize(choice)){
            case AUTO:return "Automático";
            case LEGACY:return "Ren’Py 7.8.7 (experimental)";
            default:return "Ren’Py 8.5.0";
        }
    }
}
