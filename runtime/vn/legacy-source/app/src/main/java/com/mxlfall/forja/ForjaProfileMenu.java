package com.mxlfall.forja;

import android.app.Activity;
import android.app.AlertDialog;
import android.widget.EditText;
import android.widget.Toast;
import java.util.*;

/** Profile library UI. Engine adapters supply their current supported settings. */
final class ForjaProfileMenu {
    interface Host {
        Map<String,String> capture();
        void apply(ForjaProfileStore.Snapshot state);
    }
    private interface Work { void run() throws Exception; }
    private interface NameAction { void run(String name); }
    private final Activity activity;
    private final ForjaProfileStore store;
    private final String system,gameId;
    private final Host host;
    private boolean busy;
    ForjaProfileMenu(Activity activity,String system,String gameId,Host host){
        this.activity=activity;this.system=system;this.gameId=gameId;this.host=host;
        store=new ForjaProfileStore(activity);
    }
    boolean busy(){return busy;}
    private boolean alive(){return !activity.isFinishing()&&!activity.isDestroyed();}
    private void toast(String text){if(alive())Toast.makeText(activity,text,Toast.LENGTH_LONG).show();}
    void refresh(){perform(null,false);}
    void show(){perform(null,true);}
    void showDefaults(boolean general){
        if(busy||!alive()){toast("Carregando perfis. Tente novamente.");return;}
        busy=true;
        new Thread(()->{
            try{ForjaProfileStore.Snapshot snapshot=store.snapshot();activity.runOnUiThread(()->{busy=false;if(alive()){host.apply(snapshot);defaultsMenu(general?null:system,snapshot);}});}
            catch(Exception e){activity.runOnUiThread(()->{busy=false;toast("Não foi possível abrir os padrões de controle.");});}
        },"forja-profile-defaults").start();
    }
    private void perform(Work operation,boolean show){
        if(busy||!alive())return;
        busy=true;
        new Thread(()->{
            try{
                if(operation!=null)operation.run();
                ForjaProfileStore.Snapshot snapshot=store.snapshot();
                activity.runOnUiThread(()->{
                    busy=false;
                    if(!alive())return;
                    host.apply(snapshot);
                    if(show)display(snapshot);
                });
            }catch(Exception e){
                activity.runOnUiThread(()->{busy=false;toast("Perfis: "+(e.getMessage()==null?"operação não concluída":e.getMessage()));});
            }
        },"forja-profile-library").start();
    }
    private void display(ForjaProfileStore.Snapshot state){
        List<String> labels=new ArrayList<>();
        List<Runnable> actions=new ArrayList<>();
        ForjaProfileRules.Profile selected=state.selected(system,gameId);
        ForjaProfileRules.Profile universal=state.profiles.get(state.universalId);
        labels.add(state.universalActive?"Desativar controle universal":"Ativar controle universal");
        actions.add(()->{
            if(!state.universalActive&&universal==null){toast("Selecione um perfil universal primeiro.");display(state);return;}
            perform(()->store.setUniversalActive(!state.universalActive),true);
        });
        labels.add("Configurações gerais dos controles");
        actions.add(()->defaultsMenu(null,state));
        labels.add("Configurações • "+system);
        actions.add(()->defaultsMenu(system,state));
        labels.add("Criar perfil • "+system);
        actions.add(()->create(system,state));
        labels.add("Criar perfil universal");
        actions.add(()->create(null,state));
        if(selected!=null){
            labels.add("Desvincular perfil deste jogo");
            actions.add(()->perform(()->store.select(system,gameId,null),true));
        }
        for(ForjaProfileRules.Profile p:state.list(system)){
            labels.add(system+" • "+p.name+(selected!=null&&p.id.equals(selected.id)?" [selecionado]":""));
            actions.add(()->profile(p,state));
        }
        for(ForjaProfileRules.Profile p:state.list(null)){
            labels.add("Universal • "+p.name+(p.id.equals(state.universalId)?state.universalActive?" [ativo]":" [selecionado]":""));
            actions.add(()->profile(p,state));
        }
        String title=state.universalActive?"Perfis • "+(universal==null?"universal ativo":universal.name+" (universal)"): "Perfis • "+system+(selected==null?"":" • "+selected.name);
        ForjaVisual.dialog(activity).setTitle(title)
            .setItems(labels.toArray(new String[0]),(d,i)->actions.get(i).run())
            .setNegativeButton("Fechar",null).show();
    }
    private void defaultsMenu(String scope,ForjaProfileStore.Snapshot state){
        String title=scope==null?"Configurações gerais":scope;
        Map<String,String> existing=scope==null?state.general:state.systems.get(scope);
        String[] labels={"Salvar controles atuais como padrão","Limpar padrão "+(scope==null?"geral":"do sistema")};
        ForjaVisual.dialog(activity).setTitle(title+(existing==null||existing.isEmpty()?" • padrão de fábrica":" • personalizado"))
            .setItems(labels,(d,i)->{
                if(i==0){
                    if(state.universalActive){toast("Desative o universal antes de salvar um padrão.");display(state);return;}
                    ForjaVisual.dialog(activity).setTitle("Salvar padrão?")
                        .setMessage("Os controles atuais serão usados como base "+(scope==null?"dos sistemas compatíveis":"dos jogos deste sistema")+". Perfis e ajustes individuais continuam prioritários.")
                        .setPositiveButton("Salvar",(a,b)->{
                            Map<String,String> captured=new LinkedHashMap<>(host.capture());
                            perform(()->store.updateDefaults(scope,existing,captured,false),true);
                        }).setNegativeButton("Cancelar",null).show();
                }else{
                    ForjaVisual.dialog(activity).setTitle("Limpar padrão?")
                        .setMessage("Somente este nível será restaurado. Perfis e ajustes dos jogos permanecem intactos.")
                        .setPositiveButton("Limpar",(a,b)->perform(()->store.updateDefaults(scope,existing,Collections.emptyMap(),true),true))
                        .setNegativeButton("Cancelar",null).show();
                }
            }).setNegativeButton("Voltar",(d,i)->display(state)).show();
    }
    private void create(String scope,ForjaProfileStore.Snapshot state){
        if(state.universalActive){
            toast("Desative o universal para criar um perfil com os controles individuais. Para copiar o universal, use Duplicar.");
            display(state);return;
        }
        nameDialog("Criar perfil","",name->{
            Map<String,String> values=new LinkedHashMap<>(host.capture());
            perform(()->store.create(name,scope,values),true);
        },()->display(state));
    }
    private void profile(ForjaProfileRules.Profile p,ForjaProfileStore.Snapshot state){
        String[] choices={p.universal()?"Selecionar universal":"Usar neste jogo","Renomear","Duplicar","Atualizar com controles atuais","Excluir"};
        ForjaVisual.dialog(activity).setTitle(p.name).setItems(choices,(d,i)->{
            switch(i){
                case 0:
                    perform(()->{if(p.universal())store.selectUniversal(p.id);else store.select(system,gameId,p.id);},true);break;
                case 1:nameDialog("Renomear perfil",p.name,n->perform(()->store.rename(p.id,n),true),()->profile(p,state));break;
                case 2:nameDialog("Duplicar perfil",p.name+" (cópia)",n->perform(()->store.duplicate(p.id,n),true),()->profile(p,state));break;
                case 3:
                    if(state.universalActive){toast("Desative o universal antes de editar os controles.");display(state);break;}
                    ForjaVisual.dialog(activity).setTitle("Atualizar perfil?")
                        .setMessage("Os controles atuais serão copiados para o perfil. Jogos vinculados receberão essas alterações; ajustes individuais serão preservados.")
                        .setNegativeButton("Cancelar",null).setPositiveButton("Atualizar",(a,b)->{
                            Map<String,String> captured=new LinkedHashMap<>(host.capture());
                            perform(()->store.updateCaptured(p.id,p.settings,captured),true);
                        }).show();break;
                case 4:
                    ForjaVisual.dialog(activity).setTitle("Excluir perfil?")
                        .setMessage("Os vínculos com os jogos serão removidos. Ajustes individuais não serão apagados.")
                        .setNegativeButton("Cancelar",null).setPositiveButton("Excluir",(a,b)->perform(()->store.delete(p.id,true),true)).show();break;
            }
        }).setNegativeButton("Voltar",(d,i)->display(state)).show();
    }
    private void nameDialog(String title,String initial,NameAction action,Runnable cancel){
        EditText input=new EditText(activity);input.setSingleLine(true);input.setText(initial);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(80)});
        AlertDialog dialog=ForjaVisual.dialog(activity).setTitle(title).setView(input)
            .setNegativeButton("Cancelar",(d,i)->cancel.run()).setPositiveButton("Salvar",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String name=input.getText().toString().trim();
            if(name.isEmpty()){input.setError("Informe um nome.");return;}
            dialog.dismiss();action.run(name);
        }));
        ForjaVisual.showDialog(dialog);
    }
}
