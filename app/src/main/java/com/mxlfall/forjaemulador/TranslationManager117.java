package com.mxlfall.forjaemulador;
import android.app.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import org.json.JSONObject;
final class TranslationManager117 {
    final Activity host;final ExecutorService worker;final File dir;final boolean rpg;
    private volatile String fileFilter="";
    interface SaveHook {void begin()throws Exception;void finish();}
    final SaveHook backup;
    TranslationManager117(Activity h,ExecutorService w,File d,boolean r,SaveHook hook){host=h;worker=w;dir=d;rpg=r;backup=hook;}
    void msg(String s){host.runOnUiThread(()->{if(!host.isFinishing())Toast.makeText(host,s,Toast.LENGTH_LONG).show();});}
    void open(String q,int filter,int page){
        worker.execute(()->{try{
            if(rpg)ForjaTranslations.prepareClassicCatalog(dir);
            ForjaTranslations.Catalog catalog=ForjaTranslations.readCatalog(dir,true);
            LinkedHashMap<String,String> cat=catalog.texts;JSONObject patch=ForjaTranslations.patch(dir);
            String chosen=fileFilter;
            TreeSet<String> fileNames=new TreeSet<>();
            for(Set<String> names:catalog.files.values())fileNames.addAll(names);
            ArrayList<String> files=new ArrayList<>();files.add("Todos os arquivos");files.addAll(fileNames);
            ArrayList<String> rows=new ArrayList<>();int done=0,scopeTotal=0;
            String term=q.trim().toLowerCase(Locale.ROOT);
            for(String source:cat.values()){
                if(!chosen.isEmpty()&&!catalog.files.get(source).contains(chosen))continue;scopeTotal++;
                String t=patch.optString(source,"");boolean translated=!t.isEmpty();if(translated)done++;
                if((filter==1&&!translated)||(filter==2&&translated)||!term.isEmpty()&&!(source+" "+t).toLowerCase(Locale.ROOT).contains(term))continue;rows.add(source);
            }
            int pages=Math.max(1,(rows.size()+39)/40),p=Math.max(0,Math.min(page,pages-1)),from=p*40;
            ArrayList<String> visible=new ArrayList<>(rows.subList(from,Math.min(rows.size(),from+40)));
            int count=done,total=scopeTotal;
            host.runOnUiThread(()->{
                if(host.isFinishing())return;
                LinearLayout body=new LinearLayout(host);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(16,12,16,12);
                TextView summary=new TextView(host);summary.setText(count+"/"+total+" traduzidos • "+(total-count)+" pendentes\n"+rows.size()+" resultados • página "+(p+1)+"/"+pages);body.addView(summary);
                android.widget.ProgressBar progress=new android.widget.ProgressBar(host,null,android.R.attr.progressBarStyleHorizontal);
                progress.setMax(Math.max(1,total));progress.setProgress(count);body.addView(progress);
                EditText search=new EditText(host);search.setSingleLine(true);search.setHint("Pesquisar original ou tradução");search.setText(q);body.addView(search);
                Spinner f=new Spinner(host);f.setAdapter(new ArrayAdapter<String>(host,android.R.layout.simple_spinner_dropdown_item,new String[]{"Todos","Traduzidos","Pendentes"}));f.setSelection(filter);body.addView(f);
                Spinner file=new Spinner(host);file.setAdapter(new ArrayAdapter<String>(host,android.R.layout.simple_spinner_dropdown_item,files));file.setSelection(chosen.isEmpty()?0:Math.max(0,files.indexOf(chosen)));body.addView(file);
                AlertDialog[] d=new AlertDialog[1];
                Button apply=new Button(host);apply.setText("Pesquisar / filtrar");apply.setOnClickListener(v->{d[0].dismiss();fileFilter=file.getSelectedItemPosition()==0?"":files.get(file.getSelectedItemPosition());open(search.getText().toString(),f.getSelectedItemPosition(),0);});body.addView(apply);
                ListView list=new ListView(host);ArrayList<String> labels=new ArrayList<>();
                for(String source:visible)labels.add(preview(source)+"\n"+preview(patch.optString(source,"Pendente")));
                list.setAdapter(new ArrayAdapter<String>(host,android.R.layout.simple_list_item_1,labels));body.addView(list,new LinearLayout.LayoutParams(-1,Math.min(560,host.getResources().getDisplayMetrics().heightPixels/3)));
                list.setOnItemClickListener((parent,v,pos,id)->{d[0].dismiss();edit(visible.get(pos),patch.optString(visible.get(pos),""),q,filter,p);});
                LinearLayout nav=new LinearLayout(host);Button prev=new Button(host),next=new Button(host);prev.setText("Anterior");next.setText("Próxima");prev.setEnabled(p>0);next.setEnabled(p+1<pages);
                prev.setOnClickListener(v->{d[0].dismiss();open(q,filter,p-1);});next.setOnClickListener(v->{d[0].dismiss();open(q,filter,p+1);});nav.addView(prev,new LinearLayout.LayoutParams(0,-2,1));nav.addView(next,new LinearLayout.LayoutParams(0,-2,1));body.addView(nav);
                d[0]=new AlertDialog.Builder(host).setTitle("Gerenciar tradução").setView(body).setNegativeButton("Fechar",null).setNeutralButton("Histórico",(x,w)->history()).setPositiveButton("Substituir em lote",(x,w)->replaceDialog(q,filter,p)).create();d[0].show();
            });
        }catch(Exception e){msg("Prepare os textos do jogo primeiro.");}});
    }
    static String preview(String s){s=s.replace('\n',' ');return s.length()>160?s.substring(0,160)+"…":s;}
    void edit(String source,String previous,String q,int f,int p){
        LinearLayout b=new LinearLayout(host);b.setOrientation(LinearLayout.VERTICAL);b.setPadding(16,12,16,12);
        TextView original=new TextView(host);original.setText(source);original.setTextIsSelectable(true);
        ScrollView scroll=new ScrollView(host);scroll.addView(original);
        b.addView(scroll,new LinearLayout.LayoutParams(-1,Math.min(250,host.getResources().getDisplayMetrics().heightPixels/4)));
        EditText text=new EditText(host);text.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        text.setText(previous);text.setMinLines(3);text.setMaxLines(7);text.setHint("Tradução");b.addView(text);
        AlertDialog d=new AlertDialog.Builder(host).setTitle("Editar tradução").setView(b)
            .setNegativeButton("Cancelar",(x,w)->open(q,f,p)).setOnCancelListener(x->open(q,f,p))
            .setNeutralButton("Copiar original",null).setPositiveButton("Salvar",null).create();
        d.setOnShowListener(x->{
            Button save=d.getButton(-1),copy=d.getButton(-3),cancel=d.getButton(-2);
            copy.setOnClickListener(v->{
                if(text.length()==0){text.setText(source);text.selectAll();return;}
                new AlertDialog.Builder(host).setMessage("Substituir o rascunho pelo texto original?")
                    .setNegativeButton("Cancelar",null).setPositiveButton("Substituir",(a,w)->{text.setText(source);text.selectAll();}).show();
            });
            save.setOnClickListener(v->{
                String target=text.getText().toString();
                if(target.equals(previous)){d.dismiss();open(q,f,p);return;}
                if(target.trim().isEmpty()){text.setError("Preencha a tradução.");return;}
                if(target.length()>65536){text.setError("O limite é de 65.536 caracteres.");return;}
                if(!ForjaTranslations.safeText(source,target,rpg)){text.setError("Preserve as variáveis e os códigos do original.");return;}
                save.setEnabled(false);copy.setEnabled(false);cancel.setEnabled(false);text.setEnabled(false);d.setCancelable(false);
                worker.execute(()->{
                    String error=null;
                    try{
                        JSONObject base=ForjaTranslations.patch(dir);
                        if(!previous.equals(base.optString(source,"")))error="Este texto mudou. Copie seu rascunho e reabra a edição.";
                        else{
                            JSONObject next=new JSONObject(base.toString());
                            next.put(source,target);
                            boolean enabled=ForjaTranslations.enabled(dir);
                            backup.begin();
                            ForjaTranslationStudio.commitPatch(dir,base,next,enabled,enabled);
                            backup.finish();
                        }
                    }catch(Exception failure){error="Falha ao salvar. O rascunho continua aqui.";}
                    String message=error;
                    host.runOnUiThread(()->{
                        if(host.isFinishing()||host.isDestroyed()||!d.isShowing())return;
                        if(message==null){d.dismiss();open(q,f,p);return;}
                        d.setCancelable(true);copy.setEnabled(true);save.setEnabled(true);cancel.setEnabled(true);
                        text.setEnabled(true);text.requestFocus();text.setError(message);
                    });
                });
            });
        });d.show();
    }
    void replaceDialog(String q,int filter,int page){
        LinearLayout body=new LinearLayout(host);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(16,12,16,12);
        TextView help=new TextView(host);help.setText("Apenas traduções preenchidas, dentro da pesquisa e arquivo atuais. Textos idênticos em outros arquivos compartilham a tradução. O original e os marcadores ficam intactos.");body.addView(help);
        EditText find=new EditText(host),replacement=new EditText(host);
        find.setHint("Localizar texto");replacement.setHint("Substituir por");body.addView(find);body.addView(replacement);
        AlertDialog d=new AlertDialog.Builder(host).setTitle("Localizar e substituir").setView(body).setNegativeButton("Cancelar",(x,w)->open(q,filter,page)).setPositiveButton("Revisar",null).create();
        d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String needle=find.getText().toString(),target=replacement.getText().toString();
            if(needle.isEmpty()||needle.length()>65536||target.length()>65536){find.setError("Informe o texto a localizar.");return;}
            d.dismiss();
            worker.execute(()->{try{
                ForjaTranslations.Catalog catalog=ForjaTranslations.readCatalog(dir,true);
                String chosen=fileFilter;
                JSONObject base=ForjaTranslations.patch(dir),next=new JSONObject(base.toString());
                int changed=0,skipped=0;StringBuilder examples=new StringBuilder();
                String query=q.trim().toLowerCase(Locale.ROOT);
                if(filter!=2)for(String source:catalog.texts.values()){
                    if(!chosen.isEmpty()&&!catalog.files.get(source).contains(chosen))continue;
                    String before=base.optString(source,"");
                    if(before.isEmpty()||!before.contains(needle)||!(source+" "+before).toLowerCase(Locale.ROOT).contains(query))continue;
                    if(needle.equals(target))continue;
                    // Bound expansion before allocating a replacement string.
                    long length=before.length();int offset=0,at;
                    while((at=before.indexOf(needle,offset))>=0){length+=(long)target.length()-needle.length();offset=at+needle.length();if(length>65536)break;}
                    if(length>65536){skipped++;continue;}
                    String after=before.replace(needle,target);
                    if(!ForjaTranslations.safeText(source,after,rpg)){skipped++;continue;}
                    if(changed<3)examples.append("\n\nAntes\n").append(preview(before)).append("\nDepois\n").append(preview(after));
                    next.put(source,after);changed++;
                }
                int edits=changed,rejected=skipped;String revision=ForjaTranslationStudio.revision(base);
                host.runOnUiThread(()->{if(host.isFinishing()||host.isDestroyed())return;
                    AlertDialog.Builder confirm=new AlertDialog.Builder(host).setTitle("Revisar substituição")
                        .setMessage(edits+" textos serão alterados. "+rejected+" ignorados por proteção de marcadores ou limite de tamanho."+examples.toString())
                        .setNegativeButton("Cancelar",(dialog,w)->open(q,filter,page));
                    if(edits>0)confirm.setPositiveButton("Aplicar",(dialog,w)->worker.execute(()->{try{
                        JSONObject current=ForjaTranslations.patch(dir);
                        if(!revision.equals(ForjaTranslationStudio.revision(current)))throw new IOException("A tradução mudou durante a revisão.");
                        boolean enabled=ForjaTranslations.enabled(dir);
                        backup.begin();
                        ForjaTranslationStudio.commitPatch(dir,current,next,enabled,enabled);
                        backup.finish();
                        msg(edits+" textos atualizados. A versão anterior está no histórico.");open(q,filter,page);
                    }catch(Exception e){msg("Substituição não aplicada. A tradução anterior foi mantida.");}}));
                    confirm.show();
                });
            }catch(Exception e){msg("Não foi possível revisar a substituição.");}});
        }));d.show();
    }
    void history(){worker.execute(()->{try{
        File[] list=ForjaTranslationStudio.backups(dir);String[] names=new String[list.length];for(int i=0;i<list.length;i++)names[i]=new Date(list[i].lastModified()).toString();
        host.runOnUiThread(()->new AlertDialog.Builder(host).setTitle("Histórico").setItems(names,(d,n)->new AlertDialog.Builder(host).setMessage("Restaurar revisão?").setNegativeButton("Cancelar",null).setPositiveButton("Restaurar",(x,w)->worker.execute(()->{try{backup.begin();ForjaTranslationStudio.restore(dir,list[n].getName(),rpg);backup.finish();open("",0,0);}catch(Exception e){msg("Revisão inválida.");}})).show()).setNegativeButton("Fechar",null).show());
    }catch(Exception e){msg("Histórico indisponível.");}});}
}
