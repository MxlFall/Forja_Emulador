"""Run the staged storage adapter, leaving pinned sources untouched."""
import runpy, shutil, subprocess, tempfile
from pathlib import Path

port=runpy.run_path('runtime/rpgm/stage-integrated.py')
with tempfile.TemporaryDirectory() as tmp:
    folder=Path(tmp)
    names=['RpgModernConfig','RpgModernPerformance','RpgControlSettingsStore','RpgClassicPerformance']
    for name in names+['RpgWebSaves','RpgPluginData']:
        shutil.copy2(port['JAVA']/(name+'.java'),folder)
    port['lazy_config161'](folder,*names)
    port['lazy_plugins161'](folder)
    for name in names:
        code=(folder/(name+'.java')).read_text()
        assert 'GameData.safeChild(GameData.safeChild(home,"Confs"),' in code
        assert 'GameData.writeSetting161(' in code
    (folder/'Lazy161.java').write_text('''
package com.mxlfall.forja;
import java.io.*;
final class Lazy161 {
    public static void main(String[] args)throws Exception{
        File conf=new File(args[0],"Confs"),folder=new File(conf,"PluginData");
        RpgWebSaves plugin=new RpgWebSaves(folder,true);
        if(plugin.get("x")!=null||plugin.keys().length!=0||conf.exists())throw new AssertionError();
        try{new RpgWebSaves(folder);throw new AssertionError();}catch(IOException ok){}
        plugin.set("x","abc");
        RpgWebSaves reopened=new RpgWebSaves(folder,true);
        if(!"abc".equals(reopened.get("x")))throw new AssertionError();
        reopened.set("x","def");
        if(!"def".equals(plugin.get("x"))||folder.list().length!=1)throw new AssertionError();
    }
}''')
    subprocess.run(['javac','-d',tmp,str(folder/'RpgWebSaves.java'),str(folder/'Lazy161.java')],check=True)
    subprocess.run(['java','-cp',tmp,'com.mxlfall.forja.Lazy161',tmp],check=True)
print('PASS RPG Maker settings paths and on-demand MV/MZ plugin storage')
