package com.mxlfall.forja;
import java.io.File;
import java.io.IOException;

/** Preferences shared with the future laboratory RGSS launcher. */
final class RpgControlSettingsStore {
    private static File file(File home)throws IOException{
        return GameData.safeChild(ForjaFolders.dir(home,"Confs"),"rgss-controls-v1.txt");
    }
    static RpgControlSettings read(File home)throws IOException{
        File f=file(home);
        return f.exists()?RpgControlSettings.decode(GameData.read(f,128)):RpgControlSettings.DEFAULT;
    }
    static void write(File home,RpgControlSettings value)throws IOException{
        GameData.write(file(home),value.encode());
    }
}
