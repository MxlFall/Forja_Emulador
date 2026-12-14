package com.mxlfall.forja;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.widget.*;
import java.io.File;
import org.json.JSONObject;

/** RGSS launcher settings only. Never modify the original game's configuration or saves. */
public final class RpgClassicPerformance {
    private RpgClassicPerformance(){}
    private static final String[] LABELS={
        "Lite • pular quadros atrasados, texto sem suavização",
        "Baixo • pular quadros atrasados, escala sem filtro",
        "Médio • pular quadros atrasados, escala suavizada",
        "Padrão • valores originais",
        "Avançado • escala suavizada, sem pular quadros",
        "Personalizado"
    };
    private static File global(Context c){return new File(c.getFilesDir(),"rgss-performance.json");}
    private static File local(File home)throws Exception{
        return GameData.safeChild(ForjaFolders.dir(home,"Confs"),"rgss-performance.json");
    }
    private static JSONObject defaults(){return new JSONObject();}
    private static JSONObject read(File f){
        try{return f!=null&&f.isFile()?new JSONObject(GameData.read(f,8192)):defaults();}
        catch(Exception ignored){return defaults();}
    }
    private static int index(JSONObject o){int p=o.optInt("profile",3);return p>=0&&p<=5?p:3;}
    // These keys are declared by the pinned mkxp-z configuration. No fixed FPS,
    // resolution override, JIT, audio restriction or driver workaround.
    static JSONObject apply(JSONObject launch,Context c,File home)throws Exception{
        JSONObject settings=read(global(c));
        File f=local(home);if(f.isFile())settings=read(f);
        int mode=index(settings);
        if(mode==3)return launch;
        boolean skip=mode<=2, smooth=mode==2||mode==4, solid=mode==0;
        if(mode==5){skip=settings.optBoolean("frameSkip",false);smooth=settings.optBoolean("smoothScaling",false);solid=settings.optBoolean("solidFonts",false);}
        return launch.put("frameSkip",skip).put("smoothScaling",smooth).put("solidFonts",solid);
    }
    public static void editGame(Activity a,String title,String uri){
        try{
            if(uri==null)throw new IllegalArgumentException("Jogo indisponível.");
            File original=RenPyGames.resolveExternalFolder(a,uri);
            if(RpgLaunchPlan.generation(PcGameValidator.rpg(original))==0)
                throw new IllegalArgumentException("Estas opções são exclusivas de XP, VX e VX Ace.");
            File home=GameData.ensure(a,new Game(title,"RPG Maker",uri));
            edit(a,local(home),true,title);
        }catch(Exception ex){Toast.makeText(a,String.valueOf(ex.getMessage()),Toast.LENGTH_LONG).show();}
    }
    public static void editGeneral(Activity a){edit(a,global(a),false,"XP / VX / VX Ace");}
    private static void edit(Activity a,File file,boolean game,String title){
        JSONObject own=read(file);
        JSONObject effective=game&&!file.isFile()?read(global(a)):own;
        int initial=index(effective);
        LinearLayout form=new LinearLayout(a);form.setOrientation(LinearLayout.VERTICAL);
        int pad=Math.round(16*a.getResources().getDisplayMetrics().density);form.setPadding(pad,pad,pad,pad);
        TextView hint=new TextView(a);hint.setText("Aplicado ao reabrir o jogo. Pular quadros pode reduzir a fluidez visual; não altera o limite de FPS. Lite pode mudar a aparência do texto.");form.addView(hint);
        Spinner profiles=new Spinner(a);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(a,android.R.layout.simple_spinner_dropdown_item,LABELS);
        profiles.setAdapter(adapter);profiles.setSelection(initial);form.addView(profiles);
        CheckBox skip=new CheckBox(a);skip.setText("Pular quadros quando atrasado");skip.setChecked(effective.optBoolean("frameSkip",false));form.addView(skip);
        CheckBox smooth=new CheckBox(a);smooth.setText("Suavizar escala da imagem");smooth.setChecked(effective.optBoolean("smoothScaling",false));form.addView(smooth);
        CheckBox solid=new CheckBox(a);solid.setText("Texto sem suavização");solid.setChecked(effective.optBoolean("solidFonts",false));form.addView(solid);
        profiles.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(android.widget.AdapterView<?> p){}
            public void onItemSelected(android.widget.AdapterView<?> p,android.view.View v,int n,long id){
                skip.setEnabled(n==5);smooth.setEnabled(n==5);solid.setEnabled(n==5);
            }
        });
        ScrollView sc=new ScrollView(a);sc.addView(form);
        AlertDialog.Builder d=new AlertDialog.Builder(a).setTitle("Desempenho • "+title).setView(sc).setNegativeButton("Cancelar",null)
            .setPositiveButton("Salvar",(dialog,which)->{
                try{
                    JSONObject data=new JSONObject().put("profile",profiles.getSelectedItemPosition())
                        .put("frameSkip",skip.isChecked()).put("smoothScaling",smooth.isChecked()).put("solidFonts",solid.isChecked());
                    GameData.write(file,data.toString());Toast.makeText(a,"Aplicado ao reabrir o jogo.",Toast.LENGTH_SHORT).show();
                }catch(Exception ex){Toast.makeText(a,String.valueOf(ex.getMessage()),Toast.LENGTH_LONG).show();}
            });
        if(game)d.setNeutralButton("Herdar geral",(dialog,which)->{
            try{if(file.exists()&&!file.delete())throw new java.io.IOException("Não foi possível restaurar.");Toast.makeText(a,"Configuração geral restaurada.",Toast.LENGTH_SHORT).show();}
            catch(Exception ex){Toast.makeText(a,String.valueOf(ex.getMessage()),Toast.LENGTH_LONG).show();}
        });
        d.show();
    }
}
