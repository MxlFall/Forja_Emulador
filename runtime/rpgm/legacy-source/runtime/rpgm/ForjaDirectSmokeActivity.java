package com.hatkid.mkxpz;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.util.Log;
import java.io.*;

public final class ForjaDirectSmokeActivity extends Activity {
    private void extract(String asset,File dest)throws IOException{
        String[] entries=getAssets().list(asset);
        if(entries!=null&&entries.length>0){
            if(!dest.isDirectory()&&!dest.mkdirs())throw new IOException("Cannot make "+dest);
            for(String entry:entries)extract(asset+"/"+entry,new File(dest,entry));
            return;
        }
        try(InputStream in=getAssets().open(asset);OutputStream out=new FileOutputStream(dest)){
            byte[] buffer=new byte[16384];int n;
            while((n=in.read(buffer))!=-1)out.write(buffer,0,n);
        }
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        int rgss=getIntent().getIntExtra("rgss",1);
        if(rgss<1||rgss>3){finish();return;}
        try{
            // Dedicated unique directory; never overwrite an existing external game.
            String relative="Documents/Forja-Lab-fixtures/rgss"+rgss+"-"+java.util.UUID.randomUUID();
            File root=new File(Environment.getExternalStorageDirectory(),relative);
            extract("forja-smoke/rgss"+rgss,root);
            // The fixture uses its own scripts only. These tiny markers exercise
            // the existing 3-file library recognizer, not full RPG Maker data.
            String ext=rgss==1?"rxdata":rgss==2?"rvdata":"rvdata2";
            for(String name:new String[]{"System","Actors"}){
                File marker=new File(root,"Data/"+name+"."+ext);
                if(!marker.isFile())try(FileOutputStream out=new FileOutputStream(marker)){out.write(1);}
            }
            // Remove the lab's old private-folder preload; the actual launcher injects
            // its private preload via --conf. Only modify the freshly created fixture.
            if(!new File(root,"mkxp.json").delete())throw new IOException("Fixture config cleanup");
            if(!new File(root,"forja-save-router.rb").delete())throw new IOException("Fixture preload cleanup");
            new File(getFilesDir(),"forja-direct-test.json").delete();
            new File(new File(getFilesDir(),"forja-smoke-captures"),"rgss"+rgss+".png").delete();
            String uri=DocumentsContract.buildTreeDocumentUri("com.android.externalstorage.documents","primary:"+relative).toString();
            startActivity(com.mxlfall.forja.RpgLabLaunch.intent(this,"Forja RGSS"+rgss+" Direct "+root.getName(),uri,true));
            finish();
        }catch(Exception e){Log.e("ForjaDirectSmoke","Fixture launch failed",e);finish();}
    }
}
