package com.mxlfall.forjaemulador;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.Environment;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import org.json.JSONObject;
import static java.nio.charset.StandardCharsets.UTF_8;
import static com.mxlfall.forjaemulador.GameTree106.*;

/** Separate invocations on the disposable CI emulator, with a real uninstall in between. */
final class Reinstall112 {
    private static void require(boolean value,String message){
        if(!value)throw new AssertionError(message);
    }
    static void run(Context context,boolean before,boolean upgrade)throws Exception{
        run(context,before,upgrade,upgrade?"112":"113");
    }
    static void verifyUpgrade1119(Context context)throws Exception{
        run(context,false,true,"113");
    }
    static void verifyUpgrade119(Context context)throws Exception{
        run(context,false,true,"119");
    }
    private static void run(Context context,boolean before,boolean upgrade,String generation)throws Exception{
        File storage=Environment.getExternalStorageDirectory().getCanonicalFile();
        File library=LocalGameDiscovery121.documentsLibrary111(storage,true);
        File console=directory(directory(library,"PC"),"Visual Novel");
        String uri="content://test/reinstall"+generation;
        String id="saf53:vn:"+uri,sha=key(id),title="Teste Persistência "+generation;
        GameVault106 vault=new GameVault106(context,console,"vn",id,sha,before?title:"Nome corrigido",()->false);
        require(vault.home.getName().equals(title),"Title change must preserve the original data path");
        File privateMarker=new File(context.getFilesDir(),"reinstall"+generation);
        File text=new File(vault.roots.get("text"),"catalog.json");
        File legacyText=new File(context.getFilesDir(),"translation-data/vn/"+key("vn\n"+uri)+"/catalog.json");
        String pref="forja-touch-v1-"+key(uri);
        if(upgrade){
            require(privateMarker.isFile()&&(legacyText.isFile()||text.isFile()),"Upgrade must preserve the old translation source before migration");
            require(context.getSharedPreferences(pref,0).getInt("size",0)==81,"Lost upgrade preferences");
            require(new File(vault.home,"Slots").isDirectory()&&vault.index.isFile(),"Lost external data");
        }else if(!before){
            require(!privateMarker.exists()&&!legacyText.exists(),"Expected an installation without private data");
            require(text.isFile(),"External active translation survives uninstall");
            require(!context.getSharedPreferences(pref,0).contains("size"),"Expected cleared preferences");
        }
        vault.restore();
        File engine=vault.roots.get("pc");
        require(engine.equals(vault.home)&&new File(engine,"Saves/.forja-159").isFile(),"Active external storage");
        File save=child(directory(directory(engine,"Saves"),"RenPy8"),"1.save");
        File slot=child(directory(directory(engine,"Slots"),"RenPy8"),"forja-quick.save");
        File shots=directory(library,"- Capturas de Tela");
        byte[] saveBytes="S1".getBytes(UTF_8),slotBytes="Q1".getBytes(UTF_8),translation="{\"Olá\":\"Hello\"}".getBytes(UTF_8);
        String[] shapes={"1x1","3x4","4x3"};
        Bitmap bitmap=Bitmap.createBitmap(24,24,Bitmap.Config.ARGB_8888);
        try{
            if(before){
                require(privateMarker.createNewFile(),"Seed marker");
                atomic(save,saveBytes);atomic(slot,slotBytes);
                require(text.getParentFile().mkdirs()||text.getParentFile().isDirectory(),"Translation folder");
                atomic(text,translation);
                require(context.getSharedPreferences(pref,0).edit().putInt("size",81).commit(),"Touch controls");
                require(context.getSharedPreferences("forja-console-v1",0).edit().putBoolean("vn."+sha+".audio",true).commit(),"Audio");
                ByteArrayOutputStream webp=new ByteArrayOutputStream();
                bitmap.eraseColor(0xff1357ab);
                require(bitmap.compress(Bitmap.CompressFormat.WEBP,90,webp),"Sample image");
                for(String shape:shapes)LocalGameCover.saveShape112(vault.covers,shape,webp.toByteArray());
                for(String number:new String[]{"001","002"}){
                    File shot=GameCapture112.write(shots,title,bitmap);
                    require(shot.getName().equals(title+" - captura"+number+".png"),"Capture sequence");
                }
                JSONObject summary=vault.backup();
                require(summary.optInt("slots")==1&&summary.optInt("translations")==1&&summary.optInt("saves")>=1,summary.toString());
            }else{
                File first=child(shots,title+" - captura001.png");
                byte[] original=Files.readAllBytes(first.toPath());
                require(GameCapture112.write(shots,title,bitmap).getName().equals(title+" - captura003.png"),"Continue sequence");
                require(original.length>0&&Arrays.equals(original,Files.readAllBytes(first.toPath())),"Preserve first capture");
                require(GameCapture112.write(shots,"Outro "+generation,bitmap).getName().equals("Outro "+generation+" - captura001.png"),"Per-title sequence");
            }
        }finally{bitmap.recycle();}
        require(Arrays.equals(saveBytes,Files.readAllBytes(save.toPath())),"Native save");
        require(Arrays.equals(slotBytes,Files.readAllBytes(slot.toPath())),"Quick slot");
        require(Arrays.equals(translation,Files.readAllBytes(text.toPath())),"Translation");
        if(before||upgrade)require(context.getSharedPreferences(pref,0).getInt("size",0)==81,"Preserved legacy controls");
        else require(!context.getSharedPreferences(pref,0).contains("size"),"No private touch profile recreated after reinstall");
        require(ExternalControlPrefs147.openAt(context,vault.controlsDir147(),pref).getInt("size",0)==81,"Active external controls migrated");
        require(new File(vault.controlsDir147(),"touch.json").isFile(),"External controls active file");
        require(context.getSharedPreferences("forja-console-v1",0).getBoolean("vn."+sha+".audio",false),"Restored settings");
        JSONObject mirror=GameVault106.read(new File(vault.home,"Controles/forja-controles.json"));
        require(sha.equals(mirror.getString("sha256"))&&mirror.getJSONObject("preferences").has("0"),"External controls");
        for(String shape:shapes){
            byte[] data=Files.readAllBytes(child(vault.covers,shape+".png").toPath());
            require(data.length>8&&data[0]==(byte)137&&data[1]=='P'&&data[2]=='N'&&data[3]=='G',"PNG "+shape);
        }
    }
}
