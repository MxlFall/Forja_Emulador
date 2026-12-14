package com.mxlfall.forjaemulador;
import android.app.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import org.json.JSONObject;
final class TranslationManager117 {
    final Activity host;final ExecutorService worker;final File dir;final boolean rpg;
    TranslationManager117(Activity h,ExecutorService w,File d,boolean r){host=h;worker=w;dir=d;rpg=r;}
    void msg(String s){host.runOnUiThread(()->{if(!host.isFinishing())Toast.makeText(host,s,Toast.LENGTH_LONG).show();});}
    void open(String q,int filter,int page){
        worker.execute(()->{try{
            if(rpg)ForjaTranslations.prepareClassicCatalog(dir);
            LinkedHashMap<String,String> cat=ForjaTranslations.catalog(dir);JSONObject patch=ForjaTranslations.patch(dir);
            ArrayList<String> rows=new ArrayList<>();int done=0;
            for(String source:cat.values()){
                String t=patch.optString(source,"");boolean translated=!t.isEmpty();if(translated)done++;
                if((filter==1&&!translated)||(filter==2&&translated)||!(source+" "+t).toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT)))continue;rows.add(source);
            }
            int pages=Math.max(1,(rows.size()+39)/40),p=Math.max(0,Math.min(page,pages-1)),from=p*40;
            ArrayList<String> visible=new ArrayList<>(rows.subList(from,Math.min(rows.size(),from+40)));
            int count=done,total=cat.size();
            host.runOnUiThread(()->{
                if(host.isFinishing())return;
                LinearLayout body=new LinearLayout(host);body.setOrientation(1);body.setPadding(16,12,16,12);
                TextView summary=new TextView(host);summary.setText(count+"/"+total+" traduzidos • "+(total-count)+" pendentes • "+(p+1)+"/"+pages);body.addView(summary);
                EditText search=new EditText(host);search.setSingleLine(true);search.setHint("Pesquisar original ou tradução");search.setText(q);body.addView(search);
                Spinner f=new Spinner(host);f.setAdapter(new ArrayAdapter<String>(host,android.R.layout.simple_spinner_dropdown_item,new String[]{"Todos","Traduzidos","Pendentes"}));f.setSelection(filter);body.addView(f);
                AlertDialog[] d=new AlertDialog[1];
                Button apply=new Button(host);apply.setText("Pesquisar / filtrar");apply.setOnClickListener(v->{d[0].dismiss();open(search.getText().toString(),f.getSelectedItemPosition(),0);});body.addView(apply);
                ListView list=new ListView(host);ArrayList<String> labels=new ArrayList<>();
                for(String source:visible)labels.add(preview(source)+"\n"+preview(patch.optString(source,"Pendente")));
                list.setAdapter(new ArrayAdapter<String>(host,android.R.layout.simple_list_item_1,labels));body.addView(list,new LinearLayout.LayoutParams(-1,Math.min(560,host.getResources().getDisplayMetrics().heightPixels/3)));
                list.setOnItemClickListener((parent,v,pos,id)->{d[0].dismiss();edit(visible.get(pos),patch.optString(visible.get(pos),""),q,filter,p);});
                LinearLayout nav=new LinearLayout(host);Button prev=new Button(host),next=new Button(host);prev.setText("Anterior");next.setText("Próxima");prev.setEnabled(p>0);next.setEnabled(p+1<pages);
                prev.setOnClickListener(v->{d[0].dismiss();open(q,filter,p-1);});next.setOnClickListener(v->{d[0].dismiss();open(q,filter,p+1);});nav.addView(prev,new LinearLayout.LayoutParams(0,-2,1));nav.addView(next,new LinearLayout.LayoutParams(0,-2,1));body.addView(nav);
                d[0]=new AlertDialog.Builder(host).setTitle("Gerenciar tradução").setView(body).setNegativeButton("Fechar",null).setNeutralButton("Histórico",(x,w)->history()).create();d[0].show();
            });
        }catch(Exception e){msg("Prepare os textos do jogo primeiro.");}});
    }
    static String preview(String s){s=s.replace('\n',' ');return s.length()>160?s.substring(0,160)+"…":s;}
    void edit(String source,String previous,String q,int f,int p){
        LinearLayout b=new LinearLayout(host);b.setOrientation(1);b.setPadding(16,12,16,12);
        TextView original=new TextView(host);original.setText(source);ScrollView scroll=new ScrollView(host);scroll.addView(original);b.addView(scroll,new LinearLayout.LayoutParams(-1,Math.min(250,host.getResources().getDisplayMetrics().heightPixels/4)));
        EditText text=new EditText(host);text.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);text.setText(previous);text.setMinLines(3);b.addView(text);
        AlertDialog d=new AlertDialog.Builder(host).setTitle("Editar tradução").setView(b).setNegativeButton("Cancelar",(x,w)->open(q,f,p)).setPositiveButton("Salvar",null).create();
        d.setOnShowListener(x->d.getButton(-1).setOnClickListener(v->{
            String target=text.getText().toString();if(!ForjaTranslations.safeText(source,target,rpg)){text.setError("Preserve variáveis e códigos.");return;}
            d.dismiss();worker.execute(()->{try{
                JSONObject base=ForjaTranslations.patch(dir),next=new JSONObject(base.toString());
                if(!previous.equals(base.optString(source,"")))throw new IOException("Texto alterado");
                next.put(source,target);ForjaTranslationStudio.commitPatch(dir,base,next,ForjaTranslations.enabled(dir),ForjaTranslations.enabled(dir));open(q,f,p);
            }catch(Exception e){msg("Não foi possível salvar.");}});
        }));d.show();
    }
    void history(){worker.execute(()->{try{
        File[] list=ForjaTranslationStudio.backups(dir);String[] names=new String[list.length];for(int i=0;i<list.length;i++)names[i]=new Date(list[i].lastModified()).toString();
        host.runOnUiThread(()->new AlertDialog.Builder(host).setTitle("Histórico").setItems(names,(d,n)->new AlertDialog.Builder(host).setMessage("Restaurar revisão?").setNegativeButton("Cancelar",null).setPositiveButton("Restaurar",(x,w)->worker.execute(()->{try{ForjaTranslationStudio.restore(dir,list[n].getName(),rpg);open("",0,0);}catch(Exception e){msg("Revisão inválida.");}})).show()).setNegativeButton("Fechar",null).show());
    }catch(Exception e){msg("Histórico indisponível.");}});}
}
