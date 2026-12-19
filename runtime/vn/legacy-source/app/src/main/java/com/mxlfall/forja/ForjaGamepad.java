package com.mxlfall.forja;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.hardware.input.InputManager;
import android.os.Handler;
import android.os.Looper;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/** Standard Android gamepads, irrespective of USB or Bluetooth transport.
 * This adapter maps digital engine commands; native analog engines can use a
 * separate analog sink in the future. Call from the main thread.
 */
final class ForjaGamepad implements InputManager.InputDeviceListener {
    private final int[] COMMANDS;
    private final String[] LABELS;
    private final ForjaProfileRules.CommandEngine engine;
    private final ForjaInputState state;
    private final ForjaInputState.TimedCombos timed;
    private final InputManager manager;
    private final SharedPreferences profile;
    private static final String PAD_PREFIX="pad.v1.";
    private static final String NAME_PREFIX=ForjaProfileRules.PAD_NAME_PREFIX;
    private final String[] ACTIONS;
    private Map<String,String> inherited=new HashMap<>();
    private boolean exclusive;
    private final Map<String,Integer> directions=new HashMap<>();
    private final Map<String,int[]> bindings=new HashMap<>();
    private boolean registered;
    // Reserved internal values; never dispatch these to SDL, JS or Ren'Py.
    private static final int OPEN_FORJA=-10001,CAPTURE_SCENE=-10002,QUICK_SAVE=-10003,QUICK_LOAD=-10004;
    private Runnable openForja,captureScene,quickSave,quickLoad;
    private android.view.View quickSavePreview,quickLoadPreview;
    private android.view.View forjaPreview,capturePreview;
    private final Map<String,Integer> pendingLaunchers=new HashMap<>();
    void setLauncherActions(android.view.View forja,android.view.View capture){
        forjaPreview=forja;capturePreview=capture;
        openForja=forja==null?null:()->forja.performClick();
        captureScene=capture==null?null:()->capture.performClick();
        bindings.clear();clear();
    }
    void setQuickActions(android.view.View save,android.view.View load){
        quickSavePreview=save;quickLoadPreview=load;quickSave=save==null?null:()->save.performClick();quickLoad=load==null?null:()->load.performClick();bindings.clear();clear();
    }
    private Runnable function(int code){switch(code){case OPEN_FORJA:return openForja;case CAPTURE_SCENE:return captureScene;case QUICK_SAVE:return quickSave;case QUICK_LOAD:return quickLoad;default:android.view.View tool=toolViews.get(code);return tool==null?null:()->tool.performClick();}}
    private final Map<Integer,android.view.View> toolViews=new java.util.LinkedHashMap<>();
    void setToolAction(String id,android.view.View view){
        int index=ForjaProfileRules.toolIndex(id);
        if(index<0)throw new IllegalArgumentException("Função Forja inválida");
        int code=-10100-index;
        if(!ForjaProfileRules.legacyTool(id)){
            if(view==null)toolViews.remove(code);else toolViews.put(code,view);
            if("controls_show".equals(id)){
                int alias=-10100-ForjaProfileRules.toolIndex("controls_hide");
                if(view==null)toolViews.remove(alias);else toolViews.put(alias,view);
            }
        }
        bindings.clear();clear();
    }
    private boolean gold;
    void setGold(boolean gold){this.gold=gold;}

    ForjaGamepad(Context context,ForjaInputState state,String gameId){
        this(context,state,gameId,ForjaProfileRules.modernRpgKeys(),ForjaProfileRules.CommandEngine.RPG_MODERN);
    }
    ForjaGamepad(Context context,ForjaInputState state,String gameId,int[] commands,ForjaProfileRules.CommandEngine engine){
        this.engine=engine;ACTIONS=ForjaProfileRules.commandIds(engine);LABELS=ForjaProfileRules.commandLabels(engine);
        if(commands==null||commands.length!=ACTIONS.length||LABELS.length!=ACTIONS.length)throw new IllegalArgumentException("Engine commands");
        this.state=state;COMMANDS=commands.clone();
        Handler clock=new Handler(Looper.getMainLooper());
        timed=new ForjaInputState.TimedCombos(state,new ForjaInputState.TimedCombos.Scheduler(){
            public void post(Runnable task,int delayMs){if(!clock.postDelayed(task,delayMs))throw new IllegalStateException("Combo scheduler unavailable");}
            public void remove(Runnable task){clock.removeCallbacks(task);}
        });
        manager=(InputManager)context.getSystemService(Context.INPUT_SERVICE);
        profile=context.getSharedPreferences("forja-pad-v1-"+gameId,Context.MODE_PRIVATE);
    }
    void start(){
        if(manager!=null&&!registered){
            manager.registerInputDeviceListener(this,new Handler(Looper.getMainLooper()));
            registered=true;
        }
    }
    void stop(){
        if(manager!=null&&registered){manager.unregisterInputDeviceListener(this);registered=false;}
        clear();
    }
    void clear(){timed.cancelAll();state.releasePrefix("device:");directions.clear();pendingLaunchers.clear();}
    @Override public void onInputDeviceAdded(int id){}
    @Override public void onInputDeviceRemoved(int id){forget(id);}
    @Override public void onInputDeviceChanged(int id){forget(id);bindings.clear();}
    private static String prefix(int id){return "device:"+id+":";}
    private void forget(int id){
        String p=prefix(id);
        timed.cancelPrefix(p);
        state.releasePrefix(p);
        for(String s:new ArrayList<>(directions.keySet()))if(s.startsWith(p))directions.remove(s);
        for(String s:new ArrayList<>(pendingLaunchers.keySet()))if(s.startsWith(p))pendingLaunchers.remove(s);
    }
    private static boolean has(int source,int type){return (source&type)==type;}
    static boolean controller(InputDevice d,int source){
        return d!=null&&!d.isVirtual()&&(has(source,InputDevice.SOURCE_GAMEPAD)
            ||has(source,InputDevice.SOURCE_JOYSTICK)
            ||(has(source,InputDevice.SOURCE_DPAD)&&
            (has(d.getSources(),InputDevice.SOURCE_GAMEPAD)||has(d.getSources(),InputDevice.SOURCE_JOYSTICK))));
    }
    private int[] defaults(int key){
        switch(key){
            case KeyEvent.KEYCODE_BUTTON_A:case KeyEvent.KEYCODE_BUTTON_START:return new int[]{COMMANDS[0]};
            case KeyEvent.KEYCODE_BUTTON_B:return new int[]{COMMANDS[1]};
            case KeyEvent.KEYCODE_BUTTON_X:return new int[]{COMMANDS[2]};
            case KeyEvent.KEYCODE_BUTTON_Y:case KeyEvent.KEYCODE_BUTTON_SELECT:return new int[]{COMMANDS[3]};
            case KeyEvent.KEYCODE_DPAD_LEFT:return new int[]{COMMANDS[4]};
            case KeyEvent.KEYCODE_DPAD_UP:return new int[]{COMMANDS[5]};
            case KeyEvent.KEYCODE_DPAD_RIGHT:return new int[]{COMMANDS[6]};
            case KeyEvent.KEYCODE_DPAD_DOWN:return new int[]{COMMANDS[7]};
            case KeyEvent.KEYCODE_BUTTON_L1:return COMMANDS.length>8?new int[]{COMMANDS[9]}:new int[0];
            case KeyEvent.KEYCODE_BUTTON_R1:return COMMANDS.length>8?new int[]{COMMANDS[10]}:new int[0];
            case KeyEvent.KEYCODE_BUTTON_L2:case KeyEvent.KEYCODE_BUTTON_R2:return COMMANDS.length>8?new int[]{COMMANDS[8]}:new int[0];
            default:return new int[0];
        }
    }
    static String setting(InputDevice device,int key){
        return device.getDescriptor()+":key:"+key;
    }
    private String semantic(String value){
        StringBuilder out=new StringBuilder();
        if(value==null||value.isEmpty())return "";
        if(ForjaProfileRules.timedComboValue(value))return value;
        if(Integer.toString(OPEN_FORJA).equals(value))return "forja.menu";
        if(Integer.toString(CAPTURE_SCENE).equals(value))return "forja.capture";
        if(Integer.toString(QUICK_SAVE).equals(value))return "forja.quick_save";
        if(Integer.toString(QUICK_LOAD).equals(value))return "forja.quick_load";
        for(int i=0;i<ForjaProfileRules.OPTIONAL_TOOLS.length;i++)if(Integer.toString(-10100-i).equals(value))return "forja."+ForjaProfileRules.OPTIONAL_TOOLS[i];
        for(String token:value.split(",",-1)){
            try{
                int code=Integer.parseInt(token);boolean found=false;
                for(int i=0;i<COMMANDS.length;i++)if(COMMANDS[i]==code){
                    if(out.length()>0)out.append(',');out.append(ACTIONS[i]);found=true;break;
                }
                if(!found)return "unsupported.v1:"+value;
            }catch(NumberFormatException ignored){return value.startsWith("unsupported.v1:")?value:"unsupported.v1:"+value;}
        }
        return out.toString();
    }
    private String digital(String value){
        if(value==null)return null;
        if(value.isEmpty())return "";
        if(ForjaProfileRules.timedComboValue(value))return value;
        if("forja.menu".equals(value))return Integer.toString(OPEN_FORJA);
        if("forja.capture".equals(value))return Integer.toString(CAPTURE_SCENE);
        if("forja.quick_save".equals(value))return Integer.toString(QUICK_SAVE);
        if("forja.quick_load".equals(value))return Integer.toString(QUICK_LOAD);
        for(int i=0;i<ForjaProfileRules.OPTIONAL_TOOLS.length;i++)if(("forja."+ForjaProfileRules.OPTIONAL_TOOLS[i]).equals(value))return Integer.toString(-10100-i);
        String normalized=ForjaProfileRules.normalizeTouchBinding(engine,value);
        // Explicit incompatible mappings are temporarily unbound, not partially
        // applied or replaced with a possibly destructive default key.
        if(normalized==null)return "";
        StringBuilder out=new StringBuilder();
        for(String token:normalized.split(",")){
            for(int i=0;i<ACTIONS.length;i++)if(ACTIONS[i].equals(token)){
                if(out.length()>0)out.append(',');out.append(COMMANDS[i]);break;
            }
        }
        return out.toString();
    }
    void useProfile(Map<String,String> settings,boolean exclusive){
        clear();bindings.clear();this.exclusive=exclusive;
        inherited=new HashMap<>();
        for(Map.Entry<String,String> e:settings.entrySet())
            if(e.getKey().startsWith(PAD_PREFIX)||e.getKey().startsWith(NAME_PREFIX))inherited.put(e.getKey(),e.getValue());
    }
    Map<String,String> snapshot(){
        Map<String,String> result=new HashMap<>(inherited);
        if(!exclusive)for(Map.Entry<String,?> e:profile.getAll().entrySet())
            if(e.getValue() instanceof String){String key=e.getKey();if(key.startsWith(NAME_PREFIX))result.put(key,ForjaProfileRules.controlName((String)e.getValue()));else result.put(PAD_PREFIX+key,semantic((String)e.getValue()));}
        return result;
    }
    private String effectiveValue(String id){
        String value=digital(inherited.get(PAD_PREFIX+id));
        return exclusive?value:profile.getString(id,value);
    }
    private int[] mapping(InputDevice device,int key){
        String id=setting(device,key);
        int[] cached=bindings.get(id);
        if(cached!=null)return cached;
        String value=effectiveValue(id);
        int[] result=ForjaProfileRules.resolvePadCodes(value,COMMANDS,code->function(code)!=null);
        if(result==null)result=defaults(key);
        if(engine==ForjaProfileRules.CommandEngine.RENPY&&result.length>1)result=new int[0];
        bindings.put(id,result);
        return result;
    }
    boolean key(KeyEvent event){return key(event,true,true);}
    boolean key(KeyEvent event,boolean gameplay,boolean launchers){
        InputDevice d=event.getDevice();
        if(!controller(d,event.getSource()))return false;
        int key=event.getKeyCode();
        if(!KeyEvent.isGamepadButton(key)&&key!=KeyEvent.KEYCODE_DPAD_LEFT
            &&key!=KeyEvent.KEYCODE_DPAD_RIGHT&&key!=KeyEvent.KEYCODE_DPAD_UP
            &&key!=KeyEvent.KEYCODE_DPAD_DOWN)return false;
        String id=prefix(event.getDeviceId())+"key:"+key;
        if(!gameplay)timed.cancelAll();
        String value=effectiveValue(setting(d,key));
        if(ForjaProfileRules.timedComboValue(value)){
            // One activation per down; release does not interrupt a deliberate sequence.
            if(event.getAction()==KeyEvent.ACTION_DOWN&&event.getRepeatCount()==0&&gameplay){
                ForjaProfileRules.TimedComboPlan plan=ForjaProfileRules.resolveTimedCombo(engine,value,COMMANDS);
                if(plan!=null)timed.start(id,plan.keys,plan.holds,plan.gaps);
            }
            if(event.getAction()==KeyEvent.ACTION_UP){state.release(id);pendingLaunchers.remove(id);}
            return true;
        }
        int[] mapped=mapping(d,key);
        boolean launcher=mapped.length==1&&function(mapped[0])!=null;
        if(event.getAction()==KeyEvent.ACTION_DOWN){
            if(event.getRepeatCount()==0){
                if(launcher){if(launchers)pendingLaunchers.put(id,mapped[0]);}
                else if(gameplay)state.replace(id,mapped);
            }
            return true;
        }
        if(event.getAction()==KeyEvent.ACTION_UP){
            state.release(id);
            Integer pending=pendingLaunchers.remove(id);
            if(launchers&&pending!=null&&launcher&&pending==mapped[0]){
                Runnable action=function(pending);
                if(action!=null)action.run();
            }
            return true;
        }
        return false;
    }
    private static float axis(MotionEvent e,int axis){
        InputDevice.MotionRange r=e.getDevice().getMotionRange(axis,e.getSource());
        if(r==null)return 0;
        float v=e.getAxisValue(axis);
        if(Math.abs(v)<=r.getFlat())return 0;
        float end=v>=0?r.getMax():-r.getMin();
        return end>0?Math.max(-1f,Math.min(1f,v/end)):0f;
    }
    private void direction(String source,float value,int negative,int positive){
        Integer previous=directions.get(source);
        int old=previous==null?0:previous;
        // Hysteresis avoids rapid press/release around the threshold.
        int next=value>=0.52f?1:value<=-0.52f?-1:
            (old==1&&value>0.32f?1:old==-1&&value<-0.32f?-1:0);
        if(old==next)return;
        if(next==0){directions.remove(source);state.release(source);}
        else{directions.put(source,next);state.replace(source,next<0?negative:positive);}
    }
    boolean motion(MotionEvent event){return motion(event,true);}
    boolean motion(MotionEvent event,boolean gameplay){
        if(event.getActionMasked()!=MotionEvent.ACTION_MOVE||
            !controller(event.getDevice(),event.getSource())||
            !has(event.getSource(),InputDevice.SOURCE_JOYSTICK))return false;
        String p=prefix(event.getDeviceId());
        if(!gameplay){
            direction(p+"stick-x",0,COMMANDS[4],COMMANDS[6]);
            direction(p+"stick-y",0,COMMANDS[5],COMMANDS[7]);
            direction(p+"hat-x",0,COMMANDS[4],COMMANDS[6]);
            direction(p+"hat-y",0,COMMANDS[5],COMMANDS[7]);
            return true;
        }
        float[] stick=ForjaInputState.stick(axis(event,MotionEvent.AXIS_X),axis(event,MotionEvent.AXIS_Y),0.18f);
        direction(p+"stick-x",stick[0],COMMANDS[4],COMMANDS[6]);direction(p+"stick-y",stick[1],COMMANDS[5],COMMANDS[7]);
        direction(p+"hat-x",axis(event,MotionEvent.AXIS_HAT_X),COMMANDS[4],COMMANDS[6]);
        direction(p+"hat-y",axis(event,MotionEvent.AXIS_HAT_Y),COMMANDS[5],COMMANDS[7]);
        return true;
    }
    void showMapping(Activity activity){
        clear();
        if(exclusive){
            new AlertDialog.Builder(activity).setTitle("Mapeamento • perfil universal")
                .setMessage("O perfil universal está ativo. Você pode consultar os mapeamentos aplicados sem modificar o perfil ou os ajustes individuais do jogo.")
                .setPositiveButton("Ver mapeamentos",(d,i)->showSavedMappings(activity))
                .setNegativeButton("Fechar",null).show();
            return;
        }
        new AlertDialog.Builder(activity).setTitle("Mapeamento • este jogo")
            .setItems(new String[]{"Mapear botão ou combinação","Mapear função Forja","Ver mapeamentos salvos","Restaurar mapeamento padrão"},(dialog,which)->{
                if(which==0)chooseCommands(activity);
                else if(which==1)chooseLauncher(activity);
                else if(which==2)showSavedMappings(activity);
                else new AlertDialog.Builder(activity).setMessage("Remover os mapeamentos personalizados deste jogo?")
                    .setNegativeButton("Cancelar",null).setPositiveButton("Restaurar",(d,w)->{
                        if(exclusive)return;
                        clear();profile.edit().clear().apply();bindings.clear();
                    }).show();
            }).setNegativeButton("Fechar",null).show();
    }
    static String physicalLabel(String setting){
        int marker=setting.lastIndexOf(":key:");
        if(marker<0)return setting;
        try{return KeyEvent.keyCodeToString(Integer.parseInt(setting.substring(marker+5))).replace("KEYCODE_BUTTON_","Botão ").replace("KEYCODE_DPAD_","Direcional ").replace("KEYCODE_","");}
        catch(NumberFormatException ex){return setting;}
    }
    private void showSavedMappings(Activity activity){
        Map<String,String> saved=new java.util.TreeMap<>(snapshot());
        if(saved.isEmpty()){new AlertDialog.Builder(activity).setTitle("Mapeamentos salvos").setMessage("Nenhum mapeamento personalizado. Os comandos padrão estão ativos.").setPositiveButton("Fechar",null).show();return;}
        java.util.List<String> keys=new java.util.ArrayList<>();for(String key:saved.keySet())if(key.startsWith(PAD_PREFIX))keys.add(key);
        if(keys.isEmpty()){new AlertDialog.Builder(activity).setTitle("Mapeamentos salvos").setMessage("Nenhum mapeamento personalizado.").setPositiveButton("Fechar",null).show();return;}
        String[] labels=new String[keys.size()];
        for(int i=0;i<keys.size();i++){String key=keys.get(i);String name=ForjaProfileRules.controlName(saved.get(NAME_PREFIX+key.substring(PAD_PREFIX.length())));labels[i]=physicalLabel(key)+(name.isEmpty()?"":" • "+name);if(exclusive)labels[i]+=" • universal";else if(!profile.contains(key.substring(PAD_PREFIX.length())))labels[i]+=" • herdado";}
        ForjaButtonArt art=new ForjaButtonArt(activity);
        new AlertDialog.Builder(activity).setTitle(exclusive?"Mapeamentos universais • consulta":"Mapeamentos salvos")
            .setAdapter(ForjaControlPreviews.mappingRows(activity,labels,i->null,i->ForjaControlPreviews.comboLine(activity,art,engine,saved.get(keys.get(i)),null,physicalLabel(keys.get(i)),gold)),(dialog,i)->{if(exclusive)showSavedMappings(activity);else editSavedMapping(activity,keys.get(i).substring(PAD_PREFIX.length()),saved.get(keys.get(i)));})
            .setNegativeButton("Fechar",null).show();
    }
    private void editSavedMapping(Activity activity,String id,String value){
        if(exclusive||activity.isFinishing()||activity.isDestroyed())return;
        java.util.List<String> labels=new java.util.ArrayList<>();java.util.List<Runnable> actions=new java.util.ArrayList<>();
        labels.add(engine==ForjaProfileRules.CommandEngine.RENPY?"Editar comando individual":"Editar comandos simultâneos");actions.add(()->editSavedHeld(activity,id,value));
        if(engine!=ForjaProfileRules.CommandEngine.RENPY){labels.add("Editar sequência / combo misto");actions.add(()->ForjaControlPreviews.editTimedCombo(activity,new ForjaButtonArt(activity),engine,value,null,physicalLabel(id),gold,result->storeSavedMapping(id,result)));}
        labels.add("Renomear");actions.add(()->{
            String current=profile.getString(NAME_PREFIX+id,inherited.get(NAME_PREFIX+id));
            ForjaControlPreviews.editControlName(activity,ForjaProfileRules.controlName(current),name->{if(!exclusive)profile.edit().putString(NAME_PREFIX+id,name).apply();});
        });
        labels.add("Desativar botão");actions.add(()->storeSavedMapping(id,""));
        labels.add("Restaurar mapeamento herdado / padrão");actions.add(()->{if(!exclusive){clear();profile.edit().remove(id).remove(NAME_PREFIX+id).apply();bindings.clear();}});
        new AlertDialog.Builder(activity).setTitle(physicalLabel(id)).setItems(labels.toArray(new String[0]),(dialog,i)->actions.get(i).run()).setNegativeButton("Voltar",(dialog,i)->showSavedMappings(activity)).show();
    }
    private void storeSavedMapping(String id,String value){
        if(exclusive||value==null)return;
        if(ForjaProfileRules.timedComboValue(value)&&ForjaProfileRules.resolveTimedCombo(engine,value,COMMANDS)==null)return;
        clear();profile.edit().putString(id,value).apply();bindings.clear();
    }
    private void editSavedHeld(Activity activity,String id,String value){
        if(exclusive)return;
        if(engine==ForjaProfileRules.CommandEngine.RENPY){chooseDiscrete(activity,id);return;}
        final boolean[] checked=new boolean[ACTIONS.length];
        java.util.List<String> current=java.util.Arrays.asList(value.split(","));
        for(int i=0;i<ACTIONS.length;i++)checked[i]=current.contains(ACTIONS[i]);
        ForjaButtonArt art=new ForjaButtonArt(activity);
        AlertDialog dialog=new AlertDialog.Builder(activity).setTitle("Comandos • "+physicalLabel(id))
            .setView(ForjaControlPreviews.comboChoices(activity,LABELS,checked,i->ForjaControlPreviews.tinted(ForjaControlPreviews.command(activity,art,i,engine),gold),art,engine,null,physicalLabel(id),gold))
            .setPositiveButton("Salvar",null).setNegativeButton("Cancelar",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            java.util.List<String> selected=new java.util.ArrayList<>();
            for(int i=0;i<checked.length;i++)if(checked[i])selected.add(ACTIONS[i]);
            if(selected.isEmpty()){android.widget.Toast.makeText(activity,"Selecione ao menos um comando ou use Desativar botão.",android.widget.Toast.LENGTH_SHORT).show();return;}
            String numeric=digital(android.text.TextUtils.join(",",selected));
            if(numeric==null||numeric.isEmpty())return;
            dialog.dismiss();storeSavedMapping(id,numeric);
        }));dialog.show();
    }
    private void chooseLauncher(Activity activity){
        if(exclusive||activity.isFinishing()||activity.isDestroyed()||openForja==null||captureScene==null)return;
        java.util.ArrayList<String> labels=new java.util.ArrayList<>(java.util.Arrays.asList("Forja • abrir / fechar menu","Captura de tela"));
        java.util.ArrayList<Integer> codes=new java.util.ArrayList<>(java.util.Arrays.asList(OPEN_FORJA,CAPTURE_SCENE));
        java.util.ArrayList<android.view.View> previews=new java.util.ArrayList<>(java.util.Arrays.asList(forjaPreview,capturePreview));
        if(quickSave!=null){labels.add(engine==ForjaProfileRules.CommandEngine.RGSS?"Copiar saves para slot rápido":"Salvar rápido");codes.add(QUICK_SAVE);previews.add(quickSavePreview);}
        if(quickLoad!=null){labels.add(engine==ForjaProfileRules.CommandEngine.RGSS?"Recuperar cópia rápida":"Carregar rápido");codes.add(QUICK_LOAD);previews.add(quickLoadPreview);}
        for(int i=0;i<ForjaProfileRules.OPTIONAL_TOOLS.length;i++){int code=-10100-i;android.view.View view=toolViews.get(code);if(view!=null&&!ForjaProfileRules.legacyTool(ForjaProfileRules.OPTIONAL_TOOLS[i])){labels.add(ForjaProfileRules.OPTIONAL_TOOL_LABELS[i]);codes.add(code);previews.add(view);}}
        new AlertDialog.Builder(activity).setTitle("Funções da Forja")
            .setAdapter(ForjaControlPreviews.rows(activity,labels.toArray(new String[0]),i->ForjaControlPreviews.view(previews.get(i))),(d,i)->{
                captureValue(activity,Integer.toString(codes.get(i)),labels.get(i));
            }).setNegativeButton("Cancelar",null).show();
    }
    private void chooseCommands(Activity activity){
        if(engine==ForjaProfileRules.CommandEngine.RENPY){chooseDiscrete(activity,null);return;}
        new AlertDialog.Builder(activity).setTitle("Tipo de combinação").setItems(new String[]{"Simultânea • pressionar junto","Sequencial / mista • por etapas"},(d,i)->{
            if(i==0)chooseHeldCommands(activity);else ForjaControlPreviews.editTimedCombo(activity,new ForjaButtonArt(activity),engine,"",null,"Botão físico a escolher",gold,value->captureValue(activity,value,"O botão executará esta sequência."));
        }).setNegativeButton("Cancelar",null).show();
    }
    private void chooseDiscrete(Activity activity,String id){
        ForjaButtonArt art=new ForjaButtonArt(activity);
        new AlertDialog.Builder(activity).setTitle("Comando individual • Visual Novel")
            .setAdapter(ForjaControlPreviews.rows(activity,LABELS,i->ForjaControlPreviews.tinted(ForjaControlPreviews.command(activity,art,i,engine),gold)),(dialog,i)->{
                String value=Integer.toString(COMMANDS[i]);
                if(id==null)captureValue(activity,value,LABELS[i]);else storeSavedMapping(id,value);
            }).setNegativeButton("Cancelar",null).show();
    }
    private void chooseHeldCommands(Activity activity){
        final boolean[] selected=new boolean[COMMANDS.length];
        ForjaButtonArt previewArt=new ForjaButtonArt(activity);
        AlertDialog dialog=new AlertDialog.Builder(activity).setTitle("Comandos do jogo")
            .setView(ForjaControlPreviews.comboChoices(activity,LABELS,selected,i->ForjaControlPreviews.tinted(ForjaControlPreviews.command(activity,previewArt,i,engine),gold),previewArt,engine,null,"Botão físico a escolher",gold))
            .setPositiveButton("Capturar botão",null)
            .setNeutralButton("Desativar botão",(d,w)->captureValue(activity,"","O botão escolhido ficará desativado neste jogo."))
            .setNegativeButton("Cancelar",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            boolean any=false;for(boolean chosen:selected)if(chosen){any=true;break;}
            if(!any){android.widget.Toast.makeText(activity,"Selecione pelo menos um comando.",android.widget.Toast.LENGTH_SHORT).show();return;}
            dialog.dismiss();capture(activity,selected);
        }));dialog.show();
    }
    private void capture(Activity activity,boolean[] selected){
        StringBuilder value=new StringBuilder();
        for(int i=0;i<selected.length;i++)if(selected[i]){
            if(value.length()>0)value.append(',');value.append(COMMANDS[i]);
        }
        captureValue(activity,value.toString(),value.length()==0?"Nenhum comando selecionado: o botão ficará desativado.":"O botão executará os comandos selecionados juntos.");
    }
    private void captureValue(Activity activity,String value,String description){
        if(exclusive||activity.isFinishing()||activity.isDestroyed())return;
        final String mapping=semantic(value);
        final ForjaButtonArt previewArt=new ForjaButtonArt(activity);
        final android.widget.LinearLayout content=new android.widget.LinearLayout(activity);content.setOrientation(android.widget.LinearLayout.VERTICAL);
        final android.widget.TextView message=new android.widget.TextView(activity);message.setText(description);message.setPadding(20,12,20,8);content.addView(message);
        final android.widget.FrameLayout summary=new android.widget.FrameLayout(activity);content.addView(summary);summary.addView(ForjaControlPreviews.comboLine(activity,previewArt,engine,mapping,null,"Botão físico a escolher",gold));
        AlertDialog capture=new AlertDialog.Builder(activity).setTitle("Pressione um botão do controle")
            .setView(content)
            .setNegativeButton("Cancelar",null).create();
        final String[] captured={null};
        final int[] deviceId={-1},keyCode={-1};
        capture.setOnKeyListener((dialog,key,event)->{
            if(!controller(event.getDevice(),event.getSource()))return false;
            if(!KeyEvent.isGamepadButton(key)&&key!=KeyEvent.KEYCODE_DPAD_LEFT&&
                key!=KeyEvent.KEYCODE_DPAD_RIGHT&&key!=KeyEvent.KEYCODE_DPAD_UP&&key!=KeyEvent.KEYCODE_DPAD_DOWN)return false;
            if(event.getAction()==KeyEvent.ACTION_DOWN&&event.getRepeatCount()==0&&captured[0]==null){
                captured[0]=setting(event.getDevice(),key);deviceId[0]=event.getDeviceId();keyCode[0]=key;
                message.setText(KeyEvent.keyCodeToString(key)+" • solte o botão para salvar.");
                summary.removeAllViews();summary.addView(ForjaControlPreviews.comboLine(activity,previewArt,engine,mapping,null,physicalLabel(captured[0]),gold));
            }else if(event.getAction()==KeyEvent.ACTION_UP&&captured[0]!=null&&
                deviceId[0]==event.getDeviceId()&&keyCode[0]==key){
                if(exclusive||activity.isFinishing()||activity.isDestroyed()){capture.dismiss();return true;}
                storeSavedMapping(captured[0],value);capture.dismiss();
                android.widget.Toast.makeText(activity,"Mapeamento salvo para este jogo.",android.widget.Toast.LENGTH_SHORT).show();
            }
            return true;
        });
        capture.show();
    }
}
