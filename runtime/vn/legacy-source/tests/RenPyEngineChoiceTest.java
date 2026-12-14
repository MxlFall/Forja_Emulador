package com.mxlfall.forja;
public final class RenPyEngineChoiceTest {
    static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    public static void main(String[] args){
        check(RenPyEngineChoice.parse("version = '7.8.7.25031702'\n",false).equals("7.8.7.25031702"),"legacy version");
        check(RenPyEngineChoice.parse("version: str = \"8.5.0.25111603\"\n",false).equals("8.5.0.25111603"),"typed version");
        check(RenPyEngineChoice.parse("7.8.7\n",true).equals("7.8.7"),"plain version");
        check(RenPyEngineChoice.parse("version = '7.8.7'\nversion = '8.5.0'\n",false).isEmpty(),"conflicting metadata");
        check(RenPyEngineChoice.parse("Version('fix', 2, '7.8.7', 'name')",false).isEmpty(),"not an actual version assignment");
        check(!RenPyEngineChoice.useLegacy("8","7.8.7",true),"modern choice preserved");
        check(RenPyEngineChoice.useLegacy("7","8.5.0",true),"legacy explicit");
        check(RenPyEngineChoice.useLegacy("auto","7.8.7",true),"auto legacy");
        check(!RenPyEngineChoice.useLegacy("auto","8.5.0",true),"auto modern");
        check(!RenPyEngineChoice.useLegacy("auto","",true),"auto unknown");
        check(!RenPyEngineChoice.useLegacy("auto","6.99.14",true),"unvalidated 6");
        check(!RenPyEngineChoice.useLegacy("auto","7.8.7",false),"auto unavailable");
        boolean refused=false;try{RenPyEngineChoice.useLegacy("7","7.8.7",false);}catch(IllegalStateException e){refused=true;}
        check(refused,"explicit legacy must not silently switch");
        check(RenPyEngineChoice.normalize("bad").equals("8"),"invalid config");
        System.out.println("All RenPy engine choice tests passed.");
    }
}
