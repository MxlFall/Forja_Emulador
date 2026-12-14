package com.mxlfall.forjaemulador;

import android.app.*;
import android.view.*;
import android.widget.*;
import android.text.InputType;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.text.DateFormat;
import org.json.JSONObject;
import com.google.mlkit.nl.translate.Translator;

/** Library-only UI. No model initialization or translation on the game thread. */
public final class ForjaTranslationCenter {
    public static void open(Activity host,File dir,boolean rpg,Runnable closed){new ForjaTranslationCenter(host,dir,rpg,closed).show();}
    private static final AtomicBoolean ACTIVE=new AtomicBoolean();
    static boolean working(){return ACTIVE.get();}
    private final Activity host;private final File dir;private final boolean rpg;private final Runnable closed;
    private final AtomicBoolean pause=new AtomicBoolean();
    private AlertDialog panel;private LinearLayout body;private TextView status;private Button stop;
    private final List<Button> actions=new ArrayList<>();
    private LinkedHashMap<String,String> catalog=new LinkedHashMap<>();
    private JSONObject applied=new JSONObject();private ForjaTranslationStudio.Draft draft;
    private File[] history=new File[0];private String draftError="";private boolean exists;
    private boolean busy;private String language="en";
    interface Work {String run()throws Exception;}
    interface Result {void done(String message);}
    ForjaTranslationCenter(Activity host,File dir,boolean rpg,Runnable closed){this.host=host;this.dir=dir;this.rpg=rpg;this.closed=closed;}
    private boolean alive(){return !host.isFinishing()&&!host.isDestroyed()&&panel!=null&&panel.isShowing();}
    private int dp(int value){return Math.round(host.getResources().getDisplayMetrics().density*value);}
    private LinearLayout column(){LinearLayout l=new LinearLayout(host);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private TextView text(String value){TextView t=new TextView(host);t.setText(value);t.setTextSize(13);t.setPadding(dp(8),dp(7),dp(8),dp(7));return t;}
    private Button button(String label,Runnable click){Button b=new Button(host);b.setText(label);b.setOnClickListener(v->click.run());return b;}
    private void action(String label,Runnable click){Button b=button(label,click);actions.add(b);body.addView(b);}
    private void message(String s){if(alive())status.setText(s);}
    void show(){
        body=column();body.setPadding(dp(12),dp(6),dp(12),dp(12));
        ScrollView scroll=new ScrollView(host);scroll.addView(body);
        panel=new AlertDialog.Builder(host).setTitle("Tradução offline").setView(scroll).create();
        panel.setCancelable(false);panel.setCanceledOnTouchOutside(false);panel.setOnDismissListener(d->closed.run());panel.show();
        render("Carregando catálogo...");
        task("Carregando catálogo...",()->{reload();return "";},s->render(s),false);
    }
    private void reload()throws Exception{
        catalog=ForjaTranslations.catalog(dir);applied=ForjaTranslations.patch(dir);history=ForjaTranslationStudio.backups(dir);
        exists=ForjaTranslationStudio.hasDraft(dir);draft=null;draftError="";
        if(exists)try{draft=new ForjaTranslationStudio.Draft(dir,rpg,null,null);if(!draft.language.isEmpty())language=draft.language;}
        catch(Exception e){draftError=e.getMessage();}
    }
    private void render(String msg){
        if(!alive())return;body.removeAllViews();actions.clear();
        int n=0;for(String source:catalog.values())if(!applied.optString(source,"").isEmpty())n++;
        body.addView(text("PT-BR • "+n+" de "+catalog.size()+" textos com tradução aplicada."));
        if(draft!=null)body.addView(text("Rascunho: "+draft.updates.length()+" textos prontos • "+draft.cursor()+"/"+draft.rows.size()+" processados • "+draft.failed()+" mantidos. Nada aplicado ainda."));
        if(!draftError.isEmpty())body.addView(text(draftError));
        body.addView(text("Tradução fornecida por Google ML Kit. Os textos são processados no aparelho; o SDK pode enviar métricas técnicas de uso/desempenho e consultar atualizações. Modelos baixados sob demanda."));
        action("Termos e privacidade",this::privacy);
        body.addView(text("Modelos e tradução local"));action("Mercado de modelos locais",this::market);
        action("Traduzir textos faltantes",()->selectLanguage(ForjaTranslationStudio.MISSING));
        action("Retraduzir do catálogo original",()->selectLanguage(ForjaTranslationStudio.ORIGINAL));
        body.addView(text("Revisão e rascunhos"));action("Revisar / editar textos",()->editor("",0));
        if(draft!=null&&!ForjaTranslationStudio.MANUAL.equals(draft.mode)&&draft.cursor()<draft.rows.size()){
            action("Retomar rascunho",()->batch(draft.mode,draft.language));
            action("Editar próximo texto",()->edit(draft.rows.get(draft.cursor())));
            action("Manter próximo texto e seguir",()->confirm("Manter texto atual?","O original ou a tradução anterior deste texto será mantido.",()->mutate("Salvando progresso...",()->{new ForjaTranslationStudio.Draft(dir,rpg,null,null).skipCurrent();return "Texto mantido. Retome o rascunho."; })));
        }
        if(draft!=null&&draft.updates.length()>0)action("Aplicar rascunho",()->confirm("Aplicar "+draft.updates.length()+" textos?", "A tradução anterior será guardada no histórico. A nova tradução será ativada na próxima abertura.",()->mutate("Aplicando...",()->{int count=new ForjaTranslationStudio.Draft(dir,rpg,null,null).apply();return count+" textos aplicados.";})));
        if(exists)action("Descartar rascunho",()->confirm("Descartar rascunho?","A tradução ativa não será alterada.",()->mutate("Descartando...",()->{ForjaTranslationStudio.discard(dir);return "Rascunho descartado.";})));
        body.addView(text("Histórico"));action("Histórico e restauração",this::history);
        body.addView(text("A Forja não filtra palavras. A tradução automática depende da qualidade e das regras do modelo. O catálogo é a fonte extraída pelo motor; se o jogo já veio traduzido, o idioma original pode não estar disponível."));
        status=text(msg);body.addView(status);
        stop=button("Pausar após o texto atual",()->{pause.set(true);stop.setEnabled(false);message("Pausa solicitada. Finalizando o texto atual...");});stop.setVisibility(View.GONE);body.addView(stop);
        action("Fechar",()->{if(!busy)panel.dismiss();});
    }
    private void task(String label,Work work,Result result,boolean pausable){
        if(busy||!ACTIVE.compareAndSet(false,true)){message("Há outra operação em andamento.");return;}
        busy=true;pause.set(false);for(Button b:actions)b.setEnabled(false);
        stop.setVisibility(pausable?View.VISIBLE:View.GONE);stop.setEnabled(true);message(label);
        new Thread(()->{
            String output;try{output=work.run();}catch(Exception|LinkageError e){String m=e.getMessage();output="Não concluído: "+(m==null?e.getClass().getSimpleName():m);}finally{ACTIVE.set(false);}
            final String done=output;
            host.runOnUiThread(()->{busy=false;if(!alive())return;stop.setVisibility(View.GONE);for(Button b:actions)b.setEnabled(true);result.done(done);});
        },"forja-translation-center").start();
    }
    private void mutate(String label,Work w){
        task(label,()->{String s;try{s=w.run();}catch(Exception e){s="Não concluído: "+e.getMessage();}reload();return s;},this::render,false);
    }
    private void confirm(String title,String msg,Runnable yes){
        new AlertDialog.Builder(host).setTitle(title).setMessage(msg).setPositiveButton("Confirmar",(d,w)->yes.run()).setNegativeButton("Cancelar",null).show();
    }
    private void chooseLanguage(Result selected){
        final String[] codes;
        try{codes=ForjaOfflineModels.languages();}catch(Exception|LinkageError e){message("Fornecedor de modelos indisponível; a tradução por ZIP continua disponível.");return;}
        if(codes.length==0){message("Nenhum idioma disponível.");return;}
        String[] labels=new String[codes.length];int initial=0;
        for(int i=0;i<codes.length;i++){labels[i]=ForjaOfflineModels.name(codes[i]);if(codes[i].equals(language))initial=i;}
        final int[] choice={initial};
        new AlertDialog.Builder(host).setTitle("Idioma do texto de origem").setSingleChoiceItems(labels,initial,(d,w)->choice[0]=w)
            .setPositiveButton("Continuar",(d,w)->{language=codes[choice[0]];selected.done(language);}).setNegativeButton("Cancelar",null).show();
    }
    private void privacy(){
        new AlertDialog.Builder(host).setTitle("Tradutor offline — termos e privacidade")
            .setMessage("Google ML Kit: tradução local, sem envio de textos ou resultados ao Google pela API de tradução. Conexão necessária para baixar modelos; o SDK pode enviar métricas técnicas e consultar atualizações. Textos exportados para IA externa seguem os termos do serviço escolhido.\n\nTermos do ML Kit: https://developers.google.com/ml-kit/terms\nTermos das APIs Google: https://developers.google.com/terms\nLicença do SDK Android: https://developer.android.com/studio/terms.html\nPrivacidade Google: https://policies.google.com/privacy")
            .setPositiveButton("Fechar",null).show();
    }
    private void market(){
        task("Consultando modelos instalados...",()->{
            Set<String> codes=ForjaOfflineModels.downloaded();return android.text.TextUtils.join(",",codes);
        },s->{
            if(s.startsWith("Não concluído:")){message(s);return;}
            String[] installed=s.isEmpty()?new String[0]:s.split(",");
            StringBuilder list=new StringBuilder("Fornecedor: Google ML Kit • tradução no aparelho após o download. Português genérico, sujeito a revisão PT-BR. Os modelos ocupam espaço; o português é compartilhado entre idiomas. O fornecedor pode coletar dados técnicos de uso conforme seus termos.\n\n");
            if(installed.length==0)list.append("Nenhum modelo baixado.");
            for(String c:installed)list.append(ForjaOfflineModels.name(c)).append('\n');
            new AlertDialog.Builder(host).setTitle("Mercado de modelos").setMessage(list.toString())
                .setPositiveButton("Baixar",(d,w)->chooseLanguage(code->download(code)))
                .setNeutralButton("Remover",(d,w)->removeModel(installed)).setNegativeButton("Voltar",null).show();
        },false);
    }
    private void download(String code){
        String[] choices={"Somente Wi-Fi","Wi-Fi ou dados móveis"};
        new AlertDialog.Builder(host).setTitle("Baixar "+ForjaOfflineModels.name(code)+" → português").setItems(choices,(d,w)->
            task("Baixando modelos. A tradução funciona localmente após a instalação.",()->{
                ForjaOfflineModels.download(code,w==0);
                return ForjaOfflineModels.ready(code)?"Modelos prontos para tradução local.":"Download terminou, mas o modelo ainda não está disponível.";
            },this::message,false)).setNegativeButton("Cancelar",null).show();
    }
    private void removeModel(String[] installed){
        if(installed.length==0){message("Nenhum modelo instalado.");return;}
        String[] labels=new String[installed.length];for(int i=0;i<labels.length;i++)labels[i]=ForjaOfflineModels.name(installed[i]);
        new AlertDialog.Builder(host).setTitle("Remover modelo").setItems(labels,(d,w)->confirm("Remover "+labels[w]+"?","Outros idiomas que usam este modelo podem precisar baixá-lo novamente. Traduções e rascunhos serão mantidos.",()->
            task("Removendo modelo...",()->{ForjaOfflineModels.remove(installed[w]);return "Modelo removido.";},this::message,false))).setNegativeButton("Cancelar",null).show();
    }
    private void selectLanguage(String mode){
        if(exists){message("Já existe um rascunho. Retome, aplique ou descarte-o primeiro.");return;}
        new AlertDialog.Builder(host).setTitle("Idioma do jogo").setItems(new String[]{"Já está em português — manter textos","Outro idioma — traduzir para português"},(d,w)->{
            if(w==0){message("Nenhum texto alterado. O catálogo e a tradução existente foram preservados.");return;}
            chooseLanguage(code->confirm("Iniciar tradução local?","O original do catálogo será usado. Revise o resultado antes de aplicar; textos atuais permanecerão intactos.",()->batch(mode,code)));
        }).setNegativeButton("Cancelar",null).show();
    }
    private void batch(String mode,String code){
        task("Verificando modelos...",()->{
            String result;
            try{
                if(!ForjaOfflineModels.ready(code))throw new IOException("Baixe os modelos no mercado antes de traduzir.");
                ForjaTranslationStudio.Draft d=new ForjaTranslationStudio.Draft(dir,rpg,mode,code);
                Translator translator=ForjaOfflineModels.open(code);
                try{
                    final long[] last={0};
                    d.run(text->ForjaOfflineModels.translate(translator,text),new ForjaTranslationStudio.Progress(){
                        public boolean stopped(){return pause.get()||host.isFinishing()||host.isDestroyed();}
                        public void update(int done,int total,int failed){
                            long now=android.os.SystemClock.elapsedRealtime();
                            if(done==total||now-last[0]>=400){last[0]=now;host.runOnUiThread(()->message("Traduzindo: "+done+"/"+total));}
                        }
                    });
                }finally{translator.close();}
                result=d.cursor()==d.rows.size()?"Tradução concluída. Revise e aplique o rascunho.":"Tradução pausada. Rascunho salvo.";
            }catch(Exception e){result="Não concluído: "+e.getMessage();}
            reload();return result;
        },this::render,true);
    }
    private String current(String source){return draft==null?applied.optString(source,""):draft.current(source);}
    private static String preview(String s){s=s.replace('\n',' ');return s.length()>115?s.substring(0,115)+"…":s;}
    private void editor(String query,int page){
        if(!draftError.isEmpty()){message("Descarte o rascunho incompatível antes de editar.");return;}
        final int pageSize=30;ArrayList<String> rows=new ArrayList<>();int total=0;String q=query.toLowerCase(Locale.ROOT);
        for(String source:catalog.values()){
            if(!q.isEmpty()&&!source.toLowerCase(Locale.ROOT).contains(q)&&!current(source).toLowerCase(Locale.ROOT).contains(q))continue;
            if(total>=page*pageSize&&rows.size()<pageSize)rows.add(source);total++;
        }
        LinearLayout form=column();EditText search=new EditText(host);search.setSingleLine(true);search.setHint("Buscar original ou tradução");search.setText(query);form.addView(search);
        TextView header=text(total+" resultados • página "+(page+1));form.addView(header);
        ScrollView scroll=new ScrollView(host);LinearLayout items=column();scroll.addView(items);
        form.addView(scroll,new LinearLayout.LayoutParams(-1,Math.max(dp(90),Math.min(dp(270),host.getResources().getDisplayMetrics().heightPixels/2))));
        final int count=total;
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle("Revisar textos").setView(form).setNegativeButton("Voltar",null).create();
        form.addView(button("Buscar",()->{dialog.dismiss();editor(search.getText().toString(),0);}));
        for(String source:rows)items.addView(button((current(source).isEmpty()?"Sem tradução: ":"Traduzido: ")+preview(source),()->{dialog.dismiss();edit(source);}));
        if(page>0)form.addView(button("Página anterior",()->{dialog.dismiss();editor(query,page-1);}));
        if((page+1)*pageSize<count)form.addView(button("Próxima página",()->{dialog.dismiss();editor(query,page+1);}));
        dialog.show();
    }
    private void edit(String source){
        LinearLayout form=column();form.setPadding(dp(12),0,dp(12),0);
        form.addView(text("Texto do catálogo:"));form.addView(text(source));
        EditText field=new EditText(host);field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);field.setMinLines(3);field.setText(current(source));form.addView(field);
        ScrollView scroll=new ScrollView(host);scroll.addView(form);
        AlertDialog dialog=new AlertDialog.Builder(host).setTitle("Editar tradução").setView(scroll)
            .setPositiveButton("Salvar no rascunho",null).setNegativeButton("Cancelar",null).create();dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String target=field.getText().toString();
            if(!ForjaTranslations.safeText(source,target,rpg)){field.setError("Preserve os marcadores e não deixe o texto vazio.");return;}
            dialog.dismiss();mutate("Salvando rascunho...",()->{
                ForjaTranslationStudio.Draft d=new ForjaTranslationStudio.Draft(dir,rpg,ForjaTranslationStudio.hasDraft(dir)?null:ForjaTranslationStudio.MANUAL,"");
                d.edit(source,target);return "Texto salvo no rascunho. Aplique quando terminar.";
            });
        });
    }
    private void history(){
        if(history.length==0){message("Ainda não há versões anteriores.");return;}
        int count=Math.min(100,history.length);String[] labels=new String[count];File[] files=Arrays.copyOf(history,count);
        DateFormat df=DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.MEDIUM,new Locale("pt","BR"));
        for(int i=0;i<count;i++)labels[i]=df.format(new Date(files[i].lastModified()))+" • "+(i+1);
        new AlertDialog.Builder(host).setTitle("Histórico • "+count+" mais recentes").setItems(labels,(d,w)->confirm("Restaurar versão?","A tradução atual também será guardada. O rascunho existente pode ficar incompatível.",()->mutate("Restaurando...",()->{
            ForjaTranslationStudio.restore(dir,files[w].getName(),rpg);return "Versão restaurada. Aplicada na próxima abertura.";
        }))).setNegativeButton("Voltar",null).show();
    }
}
