package com.mxlfall.forjaemulador;

import android.app.Activity;
import android.content.SharedPreferences;
import com.mxlfall.forja.ForjaPanels;
import java.util.Map;
import static com.mxlfall.forjaemulador.PspPerformance157.*;
import static com.mxlfall.forja.ForjaPanels.gameDialog;

/** Dialogs live above the paused Forja menu. The core is opened on its owner thread. */
final class PspSettings157 {
    private static final String[] TITLES={"Perfil de desempenho","Apresentação","Reserva de áudio"};
    private static final String[][] OPTIONS={
        {"Original\nImagem completa, sem pular quadros no núcleo.",
         "Equilibrado\nPula até 1 quadro quando há atraso. Reduz a filtragem e efeitos.",
         "Desempenho\nPula até 2 quadros quando há atraso. Simplifica efeitos e curvas. O cache rápido pode afetar textos."},
        {"Automática\nReduz apresentações quando há atraso.",
         "Até 30 por segundo\nReduz o trabalho de exibição. Pode diminuir a fluidez."},
        {"Automática\n33 ms no modo Original e 80 ms nos demais.",
         "33 ms · Menor latência","80 ms · Mais estabilidade","120 ms · Mais atraso no som"}
    };
    private static final String[][] SHORT={PROFILES,{"Automática","Até 30/s"},{"Automática","33 ms","80 ms","120 ms"}};
    private final Activity host;
    private final SharedPreferences prefs;
    private final String hash;
    private final Runnable restart;
    private final int active;
    private final boolean software;

    PspSettings157(Activity host,SharedPreferences prefs,String hash,int active,boolean software,Runnable restart){
        this.host=host;this.prefs=prefs;this.hash=hash;this.active=active;
        this.software=software;this.restart=restart;
    }
    void performance(){choose(true,PROFILE,false);}
    void settings(){show(true);}
    private String row(Map<String,?> values,boolean game,int field){
        int value=value(values,game?hash:null,field);
        boolean inherit=game&&pinned(values,hash,field)<0;
        return TITLES[field]+" · "+SHORT[field][value]+(inherit?" (do PSP)":"");
    }
    private boolean pending(Map<String,?> values){
        return value(values,hash,PROFILE)!=active;
    }
    private void show(boolean game){
        if(host.isFinishing()||host.isDestroyed())return;
        Map<String,?> values=prefs.getAll();
        String scope=game?"Este jogo":"Padrão do PSP";
        String session=software?"Software · perfil Original":"GPU · "+PROFILES[active];
        String[] rows={row(values,game,PROFILE),row(values,game,DISPLAY),row(values,game,AUDIO),
            game?"Editar padrão do PSP":"Editar este jogo",
            game?"Voltar a usar o padrão do PSP":"Restaurar estes três ajustes do PSP"};
        android.app.AlertDialog.Builder builder=gameDialog(host).setTitle("Configurações · "+scope)
            .setAdapter(ForjaPanels.options(host,rows,new String[]{"flash","screen","sound","settings","restart"},
                new String[]{"Em uso · "+session,"Ao continuar","Ao continuar","Escopo","Escopo"}),(d,i)->{
                if(i<=AUDIO)choose(game,i,true);
                else if(i==3)show(!game);
                else reset(game);
            }).setNegativeButton("Voltar",null);
        if(!software&&pending(values))builder.setPositiveButton("Reiniciar para aplicar",(d,i)->restart.run());
        builder.show();
    }
    private void reset(boolean game){
        gameDialog(host).setTitle("Restaurar ajustes?")
            .setMessage(game?"Este jogo voltará a usar os três ajustes do PSP.":"Os jogos sem ajustes individuais voltarão ao padrão original. Os ajustes individuais serão mantidos.")
            .setNegativeButton("Cancelar",(d,i)->show(game)).setOnCancelListener(d->show(game))
            .setPositiveButton("Restaurar",(d,i)->{
                SharedPreferences.Editor edit=prefs.edit();
                for(int f=PROFILE;f<=AUDIO;f++)edit.remove(key(game?hash:null,f));
                edit.apply();after(game,PROFILE,true);
            }).show();
    }
    private void choose(boolean game,int field,boolean nested){
        String scope=game?hash:null;
        Map<String,?> values=prefs.getAll();
        int selected=game?pinned(values,hash,field)+1:value(values,null,field);
        String[] labels=OPTIONS[field];
        if(game){
            labels=new String[OPTIONS[field].length+1];
            labels[0]="Usar padrão do PSP · "+SHORT[field][value(values,null,field)];
            System.arraycopy(OPTIONS[field],0,labels,1,OPTIONS[field].length);
        }
        Runnable back=()->{if(nested)show(game);};
        android.app.AlertDialog.Builder dialogBuilder=gameDialog(host);
        // The stock single-choice layout can ellipsize the explanation on
        // small landscape devices. Keep Android's checked state and talkback.
        android.widget.ArrayAdapter<String> choices=new android.widget.ArrayAdapter<String>(
                dialogBuilder.getContext(),android.R.layout.simple_list_item_single_choice,labels){
            @Override public android.view.View getView(int pos,android.view.View view,android.view.ViewGroup parent){
                android.widget.TextView text=(android.widget.TextView)super.getView(pos,view,parent);
                text.setSingleLine(false);
                text.setEllipsize(null);
                text.setTextSize(14);
                int pad=Math.round(10*getContext().getResources().getDisplayMetrics().density);
                text.setPaddingRelative(pad*2,pad,pad,pad);
                text.getLayoutParams().height=android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
                return text;
            }
        };
        dialogBuilder.setTitle(TITLES[field]+(game?" · Este jogo":" · Padrão do PSP"))
            .setSingleChoiceItems(choices,selected,(dialog,index)->{
                dialog.dismiss();
                SharedPreferences.Editor edit=prefs.edit();
                if(game&&index==0)edit.remove(key(scope,field));
                else edit.putInt(key(scope,field),game?index-1:index);
                edit.apply();after(game,field,nested);
            }).setNegativeButton("Cancelar",(d,i)->back.run()).setOnCancelListener(d->back.run()).show();
    }
    private void after(boolean game,int field,boolean nested){
        Map<String,?> values=prefs.getAll();
        if(field==PROFILE&&(game||pinned(values,hash,PROFILE)<0)&&(pending(values)||software)){
            String target=PROFILES[value(values,hash,PROFILE)];
            android.app.AlertDialog.Builder prompt=gameDialog(host).setTitle("Perfil salvo · "+target)
                .setMessage(software?"O perfil será usado na próxima abertura por GPU. O modo por software continua nesta sessão.":
                    "O perfil entra em vigor na próxima abertura. Você pode continuar com o perfil atual ou confirmar um reinício.")
                .setNegativeButton("Voltar ao menu",null);
            if(!software)prompt.setPositiveButton("Reiniciar…",(d,i)->restart.run());
            prompt.show();
        }else if(nested)show(game);
    }
}
