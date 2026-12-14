package com.mxlfall.forja;

import android.app.*;
import android.content.Context;
import android.widget.*;
import java.io.*;
import org.json.JSONObject;

/** Per-game settings, independent from classic controls and engine saves. */
final class RpgModernConfig {
    boolean desktop=true,cores=false;
    String audio="ogg",video="webm";
    static File settings(File home)throws IOException{return GameData.safeChild(ForjaFolders.dir(home,"Confs"),"mv-mz.json");}
    static File coreFolder(File home)throws IOException{return ForjaFolders.dir(ForjaFolders.dir(home,"Confs"),"CoreScripts");}
    static RpgModernConfig read(File home)throws IOException{
        RpgModernConfig c=new RpgModernConfig();File f=settings(home);
        if(!f.exists())return c;
        try{
            JSONObject o=new JSONObject(GameData.read(f,8192));
            c.desktop=o.optBoolean("desktop",true);c.cores=o.optBoolean("cores",false);
            String a=o.optString("audio","ogg"),v=o.optString("video","webm");
            if(a.equals("original")||a.equals("m4a")||a.equals("ogg"))c.audio=a;
            if(v.equals("original")||v.equals("mp4")||v.equals("webm"))c.video=v;
            return c;
        }catch(Exception e){throw new IOException("Configuração MV/MZ inválida",e);}
    }
    void save(File home)throws Exception{
        GameData.write(settings(home),new JSONObject().put("desktop",desktop).put("cores",cores).put("audio",audio).put("video",video).toString());
    }
    private static Spinner spinner(Context c,LinearLayout form,String title,String[] labels,int selected){
        TextView label=new TextView(c);label.setText(title);form.addView(label);
        Spinner s=new Spinner(c);ArrayAdapter<String> a=new ArrayAdapter<>(c,android.R.layout.simple_spinner_dropdown_item,labels);
        s.setAdapter(a);s.setSelection(selected);form.addView(s);return s;
    }
    static void edit(Activity activity,Game game){
        try{
            File original=RenPyGames.resolveExternalFolder(activity,game.uri).getCanonicalFile();
            String kind=PcGameValidator.rpg(original);
            if(!kind.equals("RPG Maker MV")&&!kind.equals("RPG Maker MZ"))throw new IOException("Esta configuração é exclusiva de MV e MZ.");
            String engine=kind.endsWith(" MZ")?"MZ":"MV";
            File home=GameData.ensure(activity,game),folder=coreFolder(home);
            RpgModernConfig c=read(home);
            LinearLayout form=new LinearLayout(activity);form.setOrientation(LinearLayout.VERTICAL);
            int pad=Math.round(16*activity.getResources().getDisplayMetrics().density);form.setPadding(pad,pad,pad,pad);
            CheckBox desktop=new CheckBox(activity);desktop.setText("Compatibilidade Node/NW (parcial)");desktop.setChecked(c.desktop);form.addView(desktop);
            String[] audio={"ogg","m4a","original"},video={"webm","mp4","original"};
            Spinner as=spinner(activity,form,"Preferência de áudio",new String[]{"OGG","M4A","Formato solicitado pelo jogo"},java.util.Arrays.asList(audio).indexOf(c.audio));
            Spinner vs=spinner(activity,form,"Preferência de vídeo",new String[]{"WebM","MP4","Formato solicitado pelo jogo"},java.util.Arrays.asList(video).indexOf(c.video));
            CheckBox cores=new CheckBox(activity);cores.setText("Usar conjunto alternativo de CoreScripts (experimental)");cores.setChecked(c.cores);form.addView(cores);
            TextView hint=new TextView(activity);hint.setText("Forneça os seis scripts da mesma versão do motor na pasta abaixo. A Forja não fornece CoreScripts do JoiPlay nem altera o jogo original.\n"+folder.getAbsolutePath()+"\nAlterações valem ao reabrir o jogo. Saves e tradução usam as mesmas pastas.");hint.setTextIsSelectable(true);form.addView(hint);
            ScrollView scroll=new ScrollView(activity);scroll.addView(form);
            AlertDialog dialog=new AlertDialog.Builder(activity).setTitle("Compatibilidade "+engine+" • "+game.name).setView(scroll)
                .setNegativeButton("Cancelar",null).setPositiveButton("Salvar",null).create();
            dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
                try{
                    if(cores.isChecked())RpgCoreOverrides.load(folder,engine);
                    c.desktop=desktop.isChecked();c.cores=cores.isChecked();c.audio=audio[as.getSelectedItemPosition()];c.video=video[vs.getSelectedItemPosition()];
                    c.save(home);dialog.dismiss();Toast.makeText(activity,"Configuração salva. Reabra o jogo.",Toast.LENGTH_LONG).show();
                }catch(Exception e){new AlertDialog.Builder(activity).setTitle("Configuração não salva").setMessage(e.getMessage()).setPositiveButton("OK",null).show();}
            }));
            dialog.show();
        }catch(Exception e){new AlertDialog.Builder(activity).setTitle("Compatibilidade MV/MZ").setMessage(e.getMessage()).setPositiveButton("OK",null).show();}
    }
}
