package com.mxlfall.forja;

import android.app.*;
import android.content.Context;
import android.widget.*;
import java.io.File;
import org.json.JSONObject;

/** MV/MZ: limit presentation only, never simulation, input, audio or video. */
final class RpgModernPerformance {
    private RpgModernPerformance(){}
    private static final int[] LIMITS={20,30,45,0,60};
    private static final String[] LABELS={"Lite • 20 FPS gráficos","Baixo • 30 FPS gráficos","Médio • 45 FPS gráficos","Padrão • motor original","Avançado • até 60 FPS gráficos","Personalizado"};
    private static File general(Context c){return new File(c.getFilesDir(),"mv-mz-performance.json");}
    private static File local(File home)throws Exception{return GameData.safeChild(ForjaFolders.dir(home,"Confs"),"mv-mz-performance.json");}
    private static JSONObject read(File file){try{return file.isFile()?new JSONObject(GameData.read(file,8192)):new JSONObject();}catch(Exception ex){return new JSONObject();}}
    private static int index(JSONObject j){int p=j.optInt("profile",3);return p>=0&&p<=5?p:3;}
    private static int custom(JSONObject j){int v=j.optInt("custom",30);return v>=15&&v<=60?v:30;}
    static int limit(Context c,File home)throws Exception{
        File f=local(home);JSONObject j=read(f.isFile()?f:general(c));int i=index(j);
        return i==5?custom(j):LIMITS[i];
    }
    static void editGeneral(Activity a){edit(a,general(a),false,"MV/MZ");}
    static void editGame(Activity a,Game g){
        try{
            String kind=PcGameValidator.rpg(RenPyGames.resolveExternalFolder(a,g.uri));
            if(!"RPG Maker MV".equals(kind)&&!"RPG Maker MZ".equals(kind))throw new IllegalArgumentException("Exclusivo para MV/MZ.");
            edit(a,local(GameData.ensure(a,g)),true,g.name);
        }catch(Exception ex){Toast.makeText(a,String.valueOf(ex.getMessage()),Toast.LENGTH_LONG).show();}
    }
    private static void edit(Activity a,File f,boolean game,String title){
        JSONObject own=read(f),effective=game&&!f.isFile()?read(general(a)):own;
        LinearLayout form=new LinearLayout(a);form.setOrientation(LinearLayout.VERTICAL);
        int pad=Math.round(16*a.getResources().getDisplayMetrics().density);form.setPadding(pad,pad,pad,pad);
        TextView hint=new TextView(a);hint.setText("Limita apenas o desenho da cena em motores compatíveis. Não limita a velocidade da lógica, áudio ou vídeo. Pode reduzir a fluidez visual. Aplicado ao reabrir o jogo.");form.addView(hint);
        Spinner profiles=new Spinner(a);profiles.setAdapter(new ArrayAdapter<>(a,android.R.layout.simple_spinner_dropdown_item,LABELS));profiles.setSelection(index(effective));form.addView(profiles);
        TextView label=new TextView(a);form.addView(label);
        SeekBar customBar=new SeekBar(a);customBar.setMax(45);customBar.setProgress(custom(effective)-15);form.addView(customBar);
        label.setText("Limite personalizado: "+(customBar.getProgress()+15)+" FPS");
        customBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int p,boolean user){label.setText("Limite personalizado: "+(p+15)+" FPS");}
            public void onStartTrackingTouch(SeekBar bar){}
            public void onStopTrackingTouch(SeekBar bar){}
        });
        profiles.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(AdapterView<?> p){}
            public void onItemSelected(AdapterView<?> p,android.view.View v,int n,long id){customBar.setEnabled(n==5);}
        });
        AlertDialog.Builder d=new AlertDialog.Builder(a).setTitle("Desempenho • "+title).setView(form).setNegativeButton("Cancelar",null)
            .setPositiveButton("Salvar",(dialog,which)->{
                try{GameData.write(f,new JSONObject().put("profile",profiles.getSelectedItemPosition()).put("custom",customBar.getProgress()+15).toString());Toast.makeText(a,"Aplicado ao reabrir o jogo.",Toast.LENGTH_SHORT).show();}
                catch(Exception ex){Toast.makeText(a,String.valueOf(ex.getMessage()),Toast.LENGTH_LONG).show();}
            });
        if(game)d.setNeutralButton("Herdar geral",(dialog,which)->{
            try{if(f.exists()&&!f.delete())throw new java.io.IOException("Não foi possível restaurar.");Toast.makeText(a,"Configuração geral restaurada.",Toast.LENGTH_SHORT).show();}
            catch(Exception ex){Toast.makeText(a,String.valueOf(ex.getMessage()),Toast.LENGTH_LONG).show();}
        });
        d.show();
    }
}
