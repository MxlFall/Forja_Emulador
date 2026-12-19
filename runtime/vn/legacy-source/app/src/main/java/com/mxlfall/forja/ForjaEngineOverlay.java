package com.mxlfall.forja;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.app.AlertDialog;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Collections;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

/** Shared layout adapter for engines that already own their game input bridge.
 * The adapter does not send input, change saves, or alter engine configuration.
 */
public final class ForjaEngineOverlay extends FrameLayout {
    private final Activity activity;
    private final String gameId;
    private final ForjaProfileRules.CommandEngine commandEngine;
    private ForjaGamepad gamepad;
    private final ForjaControlLayout layout;
    private final ForjaProfileMenu profiles;
    private final SharedPreferences prefs;
    private final ForjaButtonArt art;
    private static final String SKIN="skin.v1.";
    public interface SkinTarget {void apply(Bitmap image,boolean gold);}
    private static final class SkinItem {
        final String label;
        final SkinTarget target;
        final View view;
        SkinItem(String label,View view,SkinTarget target){this.label=label;this.view=view;this.target=target;}
    }
    private final Map<String,SkinItem> skins=new LinkedHashMap<>();
    private final Map<String,String> currentSkins=new LinkedHashMap<>();
    private Map<String,String> inherited=Collections.emptyMap();
    private final Runnable changed;
    private LinearLayout toolbar;
    private boolean visible,universal;
    private ForjaVirtualStick stick;
    private ForjaInputState stickInput;
    private View[] directions=new View[0];
    private boolean joystick;
    private final Map<String,View> buttons=new LinkedHashMap<>();
    private final Map<String,String> buttonLabels=new LinkedHashMap<>();
    private static final String BUTTON="button.v1.";
    private String lastCompatibilityWarning="";
    private ForjaInputState comboInput;
    private int[] comboKeys;
    private java.util.function.Consumer<String> discreteAction;
    private ForjaInputState.TimedCombos touchTimed;
    private final java.util.Set<String> comboButtons=new java.util.LinkedHashSet<>();

    public ForjaEngineOverlay(Activity activity,String system,String identity,Runnable changed){
        super(activity);this.activity=activity;this.changed=changed;
        commandEngine="Visual Novel".equals(system)?ForjaProfileRules.CommandEngine.RENPY:ForjaProfileRules.CommandEngine.RGSS;
        String id=UUID.nameUUIDFromBytes((system+"\n"+identity).getBytes(StandardCharsets.UTF_8)).toString();
        gameId=id;
        prefs=activity.getSharedPreferences("forja-touch-v1-"+id,Context.MODE_PRIVATE);
        art=new ForjaButtonArt(activity);
        setClickable(false);setClipChildren(false);setMotionEventSplittingEnabled(true);
        layout=new ForjaControlLayout(activity,prefs);
        addView(layout,new FrameLayout.LayoutParams(-1,-1));
        layout.showGameplay(false);layout.showLaunchers(false);
        profiles=new ForjaProfileMenu(activity,system,id,new ForjaProfileMenu.Host(){
            @Override public Map<String,String> capture(){
                Map<String,String> values=layout.snapshot();
                values.put(ForjaControlPreviews.COLOR_KEY,goldColor()?"gold":"white");
                values.put(ForjaProfileRules.KEYBOARD_MODE,keyboardMode());values.put("keyboard.size",keyboardMedium()?"medium":"small");
                for(Map.Entry<String,String> e:currentSkins.entrySet())values.put(SKIN+e.getKey(),e.getValue());
                if(stick!=null){values.put("joystick",Boolean.toString(joystick));values.put("joystick.model",Integer.toString(stick.model()));}
                if(comboInput!=null||discreteAction!=null)for(Map.Entry<String,String> item:extraDefinitions().entrySet()){
                    values.put(BUTTON+item.getKey(),item.getValue());
                    values.put(ForjaProfileRules.TOUCH_NAME_PREFIX+item.getKey(),customName(item.getKey()));
                }
                for(String key:buttons.keySet()){values.put(BUTTON+key,snapshotDefinition(key));if(comboButtons.contains(key))values.put(ForjaProfileRules.TOUCH_NAME_PREFIX+key,customName(key));}
                if(gamepad!=null)values.putAll(gamepad.snapshot());
                return values;
            }
            @Override public void apply(ForjaProfileStore.Snapshot state){
                finish(false);resetJoystick();clearGamepad();if(stickInput!=null)stickInput.releaseAll();universal=state.universalActive;
                inherited=state.inherited(system,id);
                layout.useProfile(inherited,universal);
                refreshExtras();
                for(String key:skins.keySet())applySkin(key);
                applyJoystick();
                if(gamepad!=null){gamepad.setGold(goldColor());gamepad.useProfile(inherited,universal);}
                warnUnsupportedButtons();
            }
        });
    }
    public void addControl(String id,String label,View view,int w,int h,boolean right,int edge,int bottom){
        addControl(id,label,view,w,h,right,edge,bottom,100,100);
    }
    public void addControl(String id,String label,View view,int w,int h,boolean right,int edge,int bottom,int size,int opacity){
        layout.add(id,label,view,w,h,right,edge,bottom,size,opacity);
        buttons.put(id,view);buttonLabels.put(id,label);
        applyButtonVisibility();
    }
    public void addLauncher(String id,String label,View view,int w,int h,int centerOffset,int top){
        layout.addLauncher(id,label,view,w,h,centerOffset,top);
        if(!"forja".equals(id)){buttons.put(id,view);buttonLabels.put(id,label);}
        applyButtonVisibility();
    }
    public void setLaunchersVisible(boolean show){layout.showLaunchers(show);}
    /** Optional digital stick, using the engine's own key codes and shared touch ownership. */
    public void addJoystick(ForjaInputState input,int left,int up,int right,int down,View[] arrows,int size,int opacity){
        if(stick!=null)throw new IllegalStateException("Joystick already registered");
        stickInput=input;directions=arrows.clone();
        stick=new ForjaVirtualStick(activity,input,left,up,right,down);
        layout.add("stick","Joystick",stick,87,87,false,9,9,size,opacity);
        applyJoystick();
    }
    public void resetJoystick(){if(stick!=null)stick.reset();}
    public void addGamepad(ForjaInputState input,int[] commands){
        if(gamepad!=null)throw new IllegalStateException("Gamepad already registered");
        gamepad=new ForjaGamepad(activity,input,gameId,commands,commandEngine);
        gamepad.setGold(goldColor());gamepad.useProfile(inherited,universal);gamepad.start();
    }
    /** RGSS can hold real simultaneous keys. Replace the original single-key
     * listener only on actual gameplay controls, never on Forja tools.
     */
    public void enableHeldCombos(ForjaInputState input,int[] codes){
        if(commandEngine!=ForjaProfileRules.CommandEngine.RGSS||input==null||codes.length!=ForjaProfileRules.commandIds(commandEngine).length)return;
        comboInput=input;comboKeys=codes.clone();
        android.os.Handler clock=new android.os.Handler(android.os.Looper.getMainLooper());
        touchTimed=new ForjaInputState.TimedCombos(input,new ForjaInputState.TimedCombos.Scheduler(){
            public void post(Runnable task,int delayMs){if(!clock.postDelayed(task,delayMs))throw new IllegalStateException("Combo scheduler unavailable");}
            public void remove(Runnable task){clock.removeCallbacks(task);}
        });
        for(String id:new ArrayList<>(buttons.keySet())){
            if(ForjaProfileRules.defaultTouchAction(id)==null)continue;
            comboButtons.add(id);
            bindCombo(id,buttons.get(id));
        }
        refreshExtras();
        applyButtonVisibility();
    }
    /** Ren'Py accepts a single semantic action per tap, not held key groups. */
    public void enableDiscreteBindings(java.util.function.Consumer<String> action){
        if(commandEngine!=ForjaProfileRules.CommandEngine.RENPY||action==null)return;
        discreteAction=action;
        for(String id:new ArrayList<>(buttons.keySet())){
            if(ForjaProfileRules.defaultTouchAction(id)==null)continue;
            comboButtons.add(id);bindCombo(id,buttons.get(id));
        }
        refreshExtras();applyButtonVisibility();
    }
    private Map<String,String> extraDefinitions(){
        Map<String,String> result=new LinkedHashMap<>();
        for(Map.Entry<String,String> item:inherited.entrySet())if(item.getKey().startsWith(BUTTON)&&ForjaProfileRules.extraTouchId(item.getKey().substring(BUTTON.length())))result.put(item.getKey().substring(BUTTON.length()),item.getValue());
        if(!universal)for(Map.Entry<String,?> item:prefs.getAll().entrySet())if(item.getKey().startsWith(BUTTON)&&ForjaProfileRules.extraTouchId(item.getKey().substring(BUTTON.length()))&&item.getValue() instanceof String)result.put(item.getKey().substring(BUTTON.length()),(String)item.getValue());
        return result;
    }
    private void refreshExtras(){
        if(comboInput==null&&discreteAction==null)return;
        if(touchTimed!=null)touchTimed.cancelAll();
        if(comboInput!=null)comboInput.releasePrefix("native-combo:");
        Map<String,String> desired=ForjaProfileRules.extraTouchCommands(commandEngine,extraDefinitions());
        for(String id:new ArrayList<>(comboButtons))if(ForjaProfileRules.extraTouchId(id)&&!desired.containsKey(id)){
            View old=buttons.remove(id);if(old!=null)layout.removeControl(old);
            comboButtons.remove(id);buttonLabels.remove(id);skins.remove(id);currentSkins.remove(id);
        }
        int index=0;
        for(Map.Entry<String,String> item:desired.entrySet()){
            String id=item.getKey();int position=index++;
            if(buttons.containsKey(id)){buttonLabels.put(id,"Extra • "+comboLabel(item.getValue()));buttons.get(id).setContentDescription(displayName(id));applySkin(id);continue;}
            ImageButton b=new ImageButton(activity);b.setBackgroundColor(Color.TRANSPARENT);b.setPadding(0,0,0,0);b.setScaleType(ImageView.ScaleType.FIT_CENTER);
            String label="Extra • "+comboLabel(item.getValue());b.setContentDescription(label);
            comboButtons.add(id);addControl(id,label,b,38,32,true,75+(position%3)*42,12+(position/3)*36);
            registerSkin(id,label,b,(image,gold)->{
                if(image==null){String first=ForjaProfileRules.firstBindingCommand(commandEngine,snapshotDefinition(id));int n=java.util.Arrays.asList(ForjaProfileRules.commandIds(commandEngine)).indexOf(first);image=ForjaControlPreviews.command(activity,art,n,commandEngine);}
                if(image!=null)b.setImageBitmap(image);else b.setImageResource(android.R.drawable.ic_input_add);
                b.setColorFilter(ForjaControlPreviews.filter(gold));
            });
            bindCombo(id,b);
        }
        applyButtonVisibility();
    }
    private void bindCombo(String id,View view){
        if(discreteAction!=null){
            view.setOnClickListener(v->{if(editing()||!visible||!activity.hasWindowFocus())return;String value=ForjaProfileRules.normalizeTouchBinding(commandEngine,snapshotDefinition(id));if(value!=null&&!value.isEmpty())discreteAction.accept(value);});
            return;
        }
        final String source="native-combo:"+id+":";
        final int[] pointer={-1};
        view.setOnTouchListener((v,event)->{
            int action=event.getActionMasked(),index=event.getActionIndex();
            if(action==android.view.MotionEvent.ACTION_DOWN){
                if(editing()||!visible||!activity.hasWindowFocus())return true;
                pointer[0]=event.getPointerId(index);
                String binding=snapshotDefinition(id);
                if(ForjaProfileRules.timedComboValue(binding)){
                    ForjaProfileRules.TimedComboPlan plan=ForjaProfileRules.resolveTimedCombo(commandEngine,binding,comboKeys);
                    if(plan!=null&&touchTimed!=null)touchTimed.start(source,plan.keys,plan.holds,plan.gaps);
                }else comboInput.replace(source,ForjaProfileRules.gameCommandCodes(commandEngine,binding,comboKeys));
                v.animate().cancel();v.animate().scaleX(1.08f).scaleY(1.08f).setDuration(65).start();
            }else if(action==android.view.MotionEvent.ACTION_CANCEL||
                ((action==android.view.MotionEvent.ACTION_UP||action==android.view.MotionEvent.ACTION_POINTER_UP)&&event.getPointerId(index)==pointer[0])){
                if(action==android.view.MotionEvent.ACTION_CANCEL&&touchTimed!=null)touchTimed.cancel(source);
                comboInput.release(source);pointer[0]=-1;
                v.animate().cancel();v.animate().scaleX(1f).scaleY(1f).setDuration(90).start();
                if(action!=android.view.MotionEvent.ACTION_CANCEL)v.performClick();
            }
            return true;
        });
        view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){if(touchTimed!=null)touchTimed.cancel(source);comboInput.release(source);pointer[0]=-1;}
        });
    }
    public void clearGamepad(){if(gamepad!=null)gamepad.clear();if(touchTimed!=null)touchTimed.cancelAll();if(comboInput!=null)comboInput.releasePrefix("native-combo:");}
    public void stopGamepad(){clearGamepad();if(gamepad!=null)gamepad.stop();}
    public void setLauncherActions(View forja,View capture){if(gamepad!=null)gamepad.setLauncherActions(forja,capture);}
    public void setQuickActions(View save,View load){if(gamepad!=null)gamepad.setQuickActions(save,load);}
    public Bitmap buttonImage(String path){return art.load(path);}
    public void setToolAction(String id,View view){if(gamepad!=null)gamepad.setToolAction(id,view);}
    public boolean gamepadKey(android.view.KeyEvent event){return gamepadKey(event,true);}
    public boolean gamepadKey(android.view.KeyEvent event,boolean gameplay){return gamepad!=null&&!editing()&&gamepad.key(event,gameplay,true);}
    public boolean gamepadMotion(android.view.MotionEvent event){return gamepadMotion(event,true);}
    public boolean gamepadMotion(android.view.MotionEvent event,boolean gameplay){return gamepad!=null&&!editing()&&gamepad.motion(event,gameplay);}
    public void showGamepadMapping(){
        if(gamepad==null||editing()||activity.isFinishing()||activity.isDestroyed())return;
        if(profiles.busy()){Toast.makeText(activity,"Carregando perfis.",Toast.LENGTH_SHORT).show();return;}
        gamepad.showMapping(activity);
    }
    private void applyJoystick(){
        if(stick==null){applyButtonVisibility();return;}
        resetJoystick();clearGamepad();stickInput.releaseAll();
        boolean enabled="true".equals(inherited.get("joystick"));
        int model=1;
        try{model=Integer.parseInt(inherited.get("joystick.model"));}catch(NumberFormatException ignored){}
        if(!universal){enabled=prefs.getBoolean("joystick",enabled);model=prefs.getInt("joystick.model",model);}
        joystick=enabled;stick.setModel(model);stick.setGold(goldColor());
        applyButtonVisibility();
        layout.setControlEnabled(stick,joystick);
        layout.requestLayout();
    }
    private String definition(String id){
        String value=inherited.get(BUTTON+id);
        if(value==null&&(ForjaProfileRules.optionalTool(id)||ForjaProfileRules.optionalGameCommand(id)||ForjaProfileRules.extraTouchId(id)))value="off";
        return universal?value:prefs.getString(BUTTON+id,value);
    }
    private boolean compatible(String id,String value){
        if(comboButtons.contains(id)&&value!=null&&!"default".equals(value)&&!"off".equals(value)){
            String normalized=ForjaProfileRules.normalizeTouchBinding(commandEngine,value);
            return normalized!=null&&!normalized.isEmpty();
        }
        return ForjaProfileRules.nativeTouchCompatible(id,value);
    }
    private String snapshotDefinition(String id){
        String value=definition(id);
        if(value!=null&&!"default".equals(value))return value;
        return ForjaProfileRules.nativeTouchDefinition(id,value);
    }
    public void showTouchCombos(){
        if(!editable()||comboButtons.isEmpty())return;
        List<String> ids=new ArrayList<>(comboButtons);
        String[] labels=new String[ids.size()+1];labels[0]="Adicionar botão personalizado";
        for(int i=0;i<ids.size();i++){String id=ids.get(i);labels[i+1]=displayName(id)+" • "+comboLabel(snapshotDefinition(id));}
        ForjaVisual.dialog(activity).setTitle("Mapear botões virtuais")
            .setAdapter(ForjaControlPreviews.mappingRows(activity,labels,i->i==0?null:ForjaControlPreviews.view(buttons.get(ids.get(i-1))),i->{if(i==0)return null;String id=ids.get(i-1);return ForjaControlPreviews.comboLine(activity,art,commandEngine,snapshotDefinition(id),ForjaControlPreviews.view(buttons.get(id)),displayName(id),goldColor());}),(dialog,i)->{
                if(i==0){if(ForjaProfileRules.extraTouchCommands(commandEngine,extraDefinitions()).size()>=ForjaProfileRules.MAX_EXTRA_BUTTONS){Toast.makeText(activity,"Limite de 12 botões extras.",Toast.LENGTH_SHORT).show();return;}chooseTouchCombo(null);}
                else showTouchOptions(ids.get(i-1));
            })
            .setNegativeButton("Fechar",null).show();
    }
    private String customName(String id){
        String key=ForjaProfileRules.TOUCH_NAME_PREFIX+id,value=inherited.get(key);
        return ForjaProfileRules.controlName(universal?value:prefs.getString(key,value));
    }
    private String displayName(String id){String name=customName(id);return name.isEmpty()?buttonLabels.get(id):name;}
    private void showTouchOptions(String id){
        if(!editable()||!comboButtons.contains(id))return;
        List<String> labels=new ArrayList<>();List<Runnable> actions=new ArrayList<>();
        labels.add("Configurar comandos");actions.add(()->chooseTouchCombo(id));
        labels.add("Renomear");actions.add(()->ForjaControlPreviews.editControlName(activity,customName(id),name->{if(editable())prefs.edit().putString(ForjaProfileRules.TOUCH_NAME_PREFIX+id,name).apply();}));
        labels.add("Escolher aparência");actions.add(()->chooseCategory(id));
        labels.add("Remover botão");actions.add(()->ForjaVisual.dialog(activity).setTitle("Remover botão?").setPositiveButton("Remover",(d,i)->saveCombo(id,"off")).setNegativeButton("Cancelar",null).show());
        ForjaVisual.dialog(activity).setTitle(displayName(id)).setItems(labels.toArray(new String[0]),(d,i)->actions.get(i).run()).setNegativeButton("Voltar",(d,i)->showTouchCombos()).show();
    }
    private String comboLabel(String value){
        if("off".equals(value))return "Desativado";
        if(ForjaProfileRules.timedComboValue(value)){List<ForjaProfileRules.ComboStep> steps=ForjaProfileRules.parseTimedCombo(commandEngine,value);return steps==null?"Incompatível":"Sequência • "+steps.size()+" etapas";}
        String[] ids=ForjaProfileRules.commandIds(commandEngine),labels=ForjaProfileRules.commandLabels(commandEngine);
        List<String> result=new ArrayList<>();
        for(String token:value.split(","))for(int i=0;i<ids.length;i++)if(ids[i].equals(token))result.add(labels[i]);
        return result.isEmpty()?"Incompatível":android.text.TextUtils.join(" + ",result);
    }
    private void chooseTouchCombo(String id){
        if(!editable())return;
        String current=id==null?"":snapshotDefinition(id);
        if(discreteAction!=null){
            String[] commands=ForjaProfileRules.commandIds(commandEngine),labels=ForjaProfileRules.commandLabels(commandEngine);
            AlertDialog.Builder builder=ForjaVisual.dialog(activity).setTitle("Comando do botão • Visual Novel")
                .setAdapter(ForjaControlPreviews.rows(activity,labels,i->ForjaControlPreviews.tinted(ForjaControlPreviews.command(activity,art,i,commandEngine),goldColor())),(dialog,i)->saveCombo(id,commands[i])).setNegativeButton("Cancelar",null);
            if(id!=null&&!ForjaProfileRules.extraTouchId(id))builder.setNeutralButton("Padrão",(dialog,i)->saveCombo(id,ForjaProfileRules.defaultTouchAction(id)));
            builder.show();return;
        }
        Runnable timed=()->ForjaControlPreviews.editTimedCombo(activity,art,commandEngine,current,id==null?null:ForjaControlPreviews.view(buttons.get(id)),id==null?"Novo botão":buttonLabels.get(id),goldColor(),value->saveCombo(id,value));
        ForjaVisual.dialog(activity).setTitle("Tipo de combinação").setItems(new String[]{"Simultânea • pressionar junto","Sequencial / mista • por etapas"},(d,i)->{if(i==0)chooseHeldTouchCombo(id);else timed.run();}).setNegativeButton("Cancelar",null).show();
    }
    private void chooseHeldTouchCombo(String id){
        if(!editable())return;
        String[] ids=ForjaProfileRules.commandIds(commandEngine),labels=ForjaProfileRules.commandLabels(commandEngine);
        java.util.Set<String> current=new java.util.HashSet<>(java.util.Arrays.asList((id==null?"confirm":snapshotDefinition(id)).split(",")));
        boolean[] checked=new boolean[ids.length];for(int i=0;i<ids.length;i++)checked[i]=current.contains(ids[i]);
        AlertDialog.Builder dialogBuilder=ForjaVisual.dialog(activity).setTitle(id==null?"Novo botão":"Comandos • "+buttonLabels.get(id))
            .setView(ForjaControlPreviews.comboChoices(activity,labels,checked,i->ForjaControlPreviews.tinted(ForjaControlPreviews.command(activity,art,i,commandEngine),goldColor()),art,commandEngine,id==null?null:ForjaControlPreviews.view(buttons.get(id)),id==null?"Novo botão":buttonLabels.get(id),goldColor()))
            .setPositiveButton("Salvar",(dialog,w)->{
                List<String> selected=new ArrayList<>();for(int i=0;i<ids.length;i++)if(checked[i])selected.add(ids[i]);
                if(!editable())return;
                if(selected.isEmpty()){Toast.makeText(activity,"Selecione pelo menos um comando.",Toast.LENGTH_SHORT).show();return;}
                saveCombo(id,android.text.TextUtils.join(",",selected));
            }).setNegativeButton("Cancelar",null);
        if(id!=null){if(ForjaProfileRules.extraTouchId(id))dialogBuilder.setNeutralButton("Remover",(dialog,w)->saveCombo(id,"off"));else dialogBuilder.setNeutralButton("Padrão",(dialog,w)->saveCombo(id,ForjaProfileRules.defaultTouchAction(id)));}
        dialogBuilder.show();
    }
    private void saveCombo(String id,String value){
        if(!editable()||(comboInput==null&&discreteAction==null))return;
        if(id==null){if(ForjaProfileRules.extraTouchCommands(commandEngine,extraDefinitions()).size()>=ForjaProfileRules.MAX_EXTRA_BUTTONS)return;id="extra_"+UUID.randomUUID().toString().replace("-","");}
        else if(!comboButtons.contains(id)||!compatible(id,value))return;
        if(!"off".equals(value)&&ForjaProfileRules.normalizeTouchBinding(commandEngine,value)==null)return;
        resetJoystick();clearGamepad();if(stickInput!=null)stickInput.releaseAll();
        prefs.edit().putString(BUTTON+id,value).apply();refreshExtras();applyButtonVisibility();applySkin(id);
    }
    private void warnUnsupportedButtons(){
        List<String> unsupported=new ArrayList<>();
        for(Map.Entry<String,String> e:inherited.entrySet())if(e.getKey().startsWith(BUTTON)){
            String id=e.getKey().substring(BUTTON.length());
            if(!buttons.containsKey(id)){
                if(!"off".equals(e.getValue()))unsupported.add(id);
            }else if(!compatible(id,definition(id)))unsupported.add(id);
        }
        Collections.sort(unsupported);
        String signature=unsupported.toString();
        if(!unsupported.isEmpty()&&!signature.equals(lastCompatibilityWarning)){
            Toast.makeText(activity,"Alguns comandos de toque do perfil não são suportados por este motor. Os comandos incompatíveis foram desativados; o perfil original foi preservado.",Toast.LENGTH_LONG).show();
        }
        lastCompatibilityWarning=signature;
    }
    private boolean direction(View view){for(View arrow:directions)if(view==arrow)return true;return false;}
    private void applyButtonVisibility(){
        for(Map.Entry<String,View> e:buttons.entrySet()){
            String requested=definition(e.getKey());
            boolean hidden="off".equals(requested)||!compatible(e.getKey(),requested)||(joystick&&direction(e.getValue()));
            layout.setControlEnabled(e.getValue(),!hidden);
        }
        layout.requestLayout();
    }
    /** Hide or restore an existing button. The independent Forja launcher is never removed. */
    public void showButtonVisibility(){
        if(!editable()||buttons.isEmpty())return;
        List<String> ids=new ArrayList<>(buttons.keySet());
        String[] labels=new String[ids.size()];boolean[] enabled=new boolean[ids.size()];
        for(int i=0;i<ids.size();i++){
            String id=ids.get(i),requested=definition(id);labels[i]=buttonLabels.get(id);enabled[i]=!"off".equals(requested)&&compatible(id,requested);
        }
        ForjaVisual.dialog(activity).setTitle("Botões disponíveis")
            .setView(ForjaControlPreviews.choices(activity,labels,enabled,i->ForjaControlPreviews.view(buttons.get(ids.get(i)))))
            .setPositiveButton("Salvar",(d,w)->{
                if(!editable())return;
                resetJoystick();clearGamepad();if(stickInput!=null)stickInput.releaseAll();
                SharedPreferences.Editor change=prefs.edit();
                for(int i=0;i<ids.size();i++){
                    String key=ids.get(i),old=definition(key);
                    boolean was=!"off".equals(old)&&compatible(key,old);
                    if(was!=enabled[i])change.putString(BUTTON+key,ForjaProfileRules.nativeTouchDefinition(key,enabled[i]?null:"off"));
                }
                change.apply();refreshExtras();applyButtonVisibility();
            }).setNegativeButton("Cancelar",null).show();
    }
    public void showJoystickOptions(){
        if(stick==null||!editable())return;
        ForjaVisual.dialog(activity).setTitle("Controle direcional")
            .setItems(new String[]{"Direcionais","Joystick","Modelo do joystick"},(dialog,index)->{
                if(!editable())return;
                if(index==2){
                    String[] models={"Modelo 1","Modelo 2","Modelo 3","Modelo 4","Modelo 5"};
                    ForjaVisual.dialog(activity).setTitle("Modelo do joystick")
                        .setAdapter(ForjaControlPreviews.rows(activity,modelsWithCurrent(models,stick.model()),i->ForjaControlPreviews.tinted(ForjaControlPreviews.stick(activity,i+1),goldColor())),(d,i)->{
                            d.dismiss();if(!editable())return;
                            prefs.edit().putInt("joystick.model",i+1).apply();applyJoystick();
                        }).setNegativeButton("Cancelar",null).show();
                }else{prefs.edit().putBoolean("joystick",index==1).apply();applyJoystick();}
            }).setNegativeButton("Cancelar",null).show();
    }
    private static String[] modelsWithCurrent(String[] labels,int model){labels[model-1]+=" • atual";return labels;}
    public String keyboardMode(){
        String setting=inherited.get(ForjaProfileRules.KEYBOARD_MODE);
        if(!universal)setting=prefs.getString(ForjaProfileRules.KEYBOARD_MODE,setting);
        return ForjaProfileRules.keyboardMode(setting);
    }
    public boolean keyboardMedium(){
        String setting=inherited.get("keyboard.size");
        if(!universal)setting=prefs.getString("keyboard.size",setting);
        return "medium".equals(setting);
    }
    public String keyboardScope(){return gameId;}
    public void showKeyboardSettings(){
        if(!editable())return;
        ForjaVisual.dialog(activity).setTitle("Teclado do jogo").setItems(new String[]{
            "Modo • "+ForjaProfileRules.keyboardLabels()[ForjaProfileRules.keyboardIndex(keyboardMode())],
            "Tamanho • "+(keyboardMedium()?"Médio":"Pequeno")
        },(d,i)->{if(i==0)chooseKeyboardMode();else ForjaVisual.dialog(activity).setTitle("Tamanho do teclado")
            .setSingleChoiceItems(new String[]{"Pequeno","Médio"},keyboardMedium()?1:0,(dialog,n)->{
                dialog.dismiss();if(!editable())return;prefs.edit().putString("keyboard.size",n==1?"medium":"small").apply();notifyChanged();
            }).setNegativeButton("Cancelar",null).show();}).setNegativeButton("Fechar",null).show();
    }
    private void chooseKeyboardMode(){
        if(!editable())return;
        ForjaVisual.dialog(activity).setTitle("Teclado do jogo")
            .setSingleChoiceItems(ForjaProfileRules.keyboardLabels(),ForjaProfileRules.keyboardIndex(keyboardMode()),(d,i)->{
                d.dismiss();if(!editable())return;
                prefs.edit().putString(ForjaProfileRules.KEYBOARD_MODE,ForjaProfileRules.keyboardModes()[i]).apply();
                notifyChanged();
            }).setNegativeButton("Cancelar",null).show();
    }
    private boolean goldColor(){
        String setting=inherited.get(ForjaControlPreviews.COLOR_KEY);
        if(!universal)setting=prefs.getString(ForjaControlPreviews.COLOR_KEY,setting);
        return ForjaControlPreviews.gold(setting);
    }
    private void chooseColor(){
        if(!editable())return;
        ForjaVisual.dialog(activity).setTitle("Cor dos controles").setSingleChoiceItems(new String[]{"Branco","Dourado"},goldColor()?1:0,(d,i)->{
            d.dismiss();if(!editable())return;
            prefs.edit().putString(ForjaControlPreviews.COLOR_KEY,i==1?"gold":"white").apply();
            for(String id:skins.keySet())applySkin(id);
            if(stick!=null)stick.setGold(goldColor());
            if(gamepad!=null)gamepad.setGold(goldColor());
        }).setNegativeButton("Cancelar",null).show();
    }
    public void registerSkin(String id,String label,View view,SkinTarget target){
        skins.put(id,new SkinItem(label,view,target));applySkin(id);
    }
    public void refreshSkin(String id){applySkin(id);}
    public boolean isAction(String id,String action){return action.equals(snapshotDefinition(id));}
    public void setMenuOpen(boolean open){layout.showMenuLauncher(open);}
    private void applySkin(String id){
        SkinItem item=skins.get(id);
        if(item==null)return;
        String path=inherited.get(SKIN+id);
        if(path==null)path="";
        if(!universal)path=prefs.getString(SKIN+id,path);
        Bitmap image=art.load(path);
        currentSkins.put(id,image==null?"":path);
        item.target.apply(image,goldColor());
    }
    private boolean editable(){
        if(editing()||activity.isFinishing()||activity.isDestroyed())return false;
        if(universal||profiles.busy()){
            Toast.makeText(activity,universal?"Desative o perfil universal para editar.":"Carregando perfis.",Toast.LENGTH_SHORT).show();return false;
        }
        return true;
    }
    public void showSkins(){
        if(!editable())return;
        List<String> ids=new ArrayList<>(skins.keySet());
        if(ids.isEmpty())return;
        String[] labels=new String[ids.size()+1];labels[0]="Cor dos controles • "+(goldColor()?"Dourado":"Branco");
        for(int i=1;i<labels.length;i++)labels[i]=skins.get(ids.get(i-1)).label;
        ForjaVisual.dialog(activity).setTitle("Aparência dos botões")
            .setAdapter(ForjaControlPreviews.rows(activity,labels,i->i==0?null:ForjaControlPreviews.view(skins.get(ids.get(i-1)).view)),(d,i)->{if(i==0)chooseColor();else chooseCategory(ids.get(i-1));}).setNegativeButton("Fechar",null).show();
    }
    private void chooseCategory(String id){
        if(!editable())return;
        List<String> categories=art.categories(),labels=new ArrayList<>();
        labels.add("Restaurar aparência padrão");
        for(String category:categories)labels.add(category.replace('_',' '));
        ForjaVisual.dialog(activity).setTitle("Categoria")
            .setItems(labels.toArray(new String[0]),(d,i)->{
                if(i==0)saveSkin(id,"");else chooseImage(id,categories.get(i-1));
            }).setNegativeButton("Voltar",(d,i)->showSkins()).show();
    }
    private void chooseImage(String id,String category){
        if(!editable())return;
        List<String> paths=art.inCategory(category);
        String[] names=new String[paths.size()];
        for(int i=0;i<names.length;i++)names[i]=paths.get(i).substring(category.length()+1).replace(".png","").replace('_',' ');
        ForjaControlPreviews.catalog(activity,"Escolher imagem",names,i->ForjaControlPreviews.tinted(art.load(paths.get(i)),goldColor()),i->preview(id,paths.get(i)),()->chooseCategory(id));
    }
    private void preview(String id,String path){
        if(!editable())return;
        Bitmap image=art.load(path);
        if(image==null){Toast.makeText(activity,"Imagem indisponível.",Toast.LENGTH_SHORT).show();return;}
        ImageView view=new ImageView(activity);view.setImageBitmap(image);view.setColorFilter(ForjaControlPreviews.filter(goldColor()));
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);view.setAdjustViewBounds(true);view.setMaxHeight(dp(120));
        view.setPadding(dp(12),dp(8),dp(12),dp(8));
        ForjaVisual.dialog(activity).setTitle("Prévia do botão").setView(view)
            .setPositiveButton("Aplicar",(d,i)->saveSkin(id,path)).setNegativeButton("Cancelar",null).show();
    }
    private void saveSkin(String id,String path){
        if(!editable())return;
        prefs.edit().putString(SKIN+id,path).apply();applySkin(id);
    }
    public void refreshProfiles(){profiles.refresh();}
    public void showProfiles(){if(!editing())profiles.show();}
    public void showControlDefaults(boolean general){if(!editing())profiles.showDefaults(general);}
    public boolean editing(){return layout.isEditing();}
    public void insets(int l,int t,int r,int b){layout.insets(l,t,r,b);}
    public void setControlsVisible(boolean show){
        visible=show;
        if(!show&&!editing()){resetJoystick();if(touchTimed!=null)touchTimed.cancelAll();if(comboInput!=null)comboInput.releasePrefix("native-combo:");}
        layout.showGameplay(show);
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void notifyChanged(){if(changed!=null)changed.run();}
    public void edit(){
        if(editing()||activity.isFinishing())return;
        if(universal||profiles.busy()){
            Toast.makeText(activity,universal?"Desative o perfil universal para editar.":"Carregando perfis.",Toast.LENGTH_SHORT).show();return;
        }
        resetJoystick();clearGamepad();if(stickInput!=null)stickInput.releaseAll();
        toolbar=new LinearLayout(activity);toolbar.setOrientation(LinearLayout.VERTICAL);
        ForjaVisual.editorSurface(toolbar);
        TextView title=new TextView(activity);LinearLayout heading=ForjaVisual.editorHeading(toolbar,title);
        ForjaEditorDrag.attach(this,toolbar,title);
        LinearLayout sliders=new LinearLayout(activity);sliders.setOrientation(LinearLayout.VERTICAL);sliders.setGravity(Gravity.CENTER_VERTICAL);toolbar.addView(sliders);
        TextView sizeLabel=new TextView(activity),alphaLabel=new TextView(activity);
        sizeLabel.setTextColor(Color.WHITE);alphaLabel.setTextColor(Color.WHITE);sizeLabel.setTextSize(11);alphaLabel.setTextSize(11);
        SeekBar size=new SeekBar(activity),alpha=new SeekBar(activity);size.setMax(160);alpha.setMax(90);
        sliders.addView(sizeLabel);sliders.addView(size,new LinearLayout.LayoutParams(-1,dp(22)));
        sliders.addView(alphaLabel);sliders.addView(alpha,new LinearLayout.LayoutParams(-1,dp(22)));
        size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int value,boolean user){sizeLabel.setText("Tam. "+(40+value)+"%");if(user)layout.size(40+value);}
        });
        alpha.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int value,boolean user){alphaLabel.setText("Opac. "+(10+value)+"%");if(user)layout.opacity(10+value);}
        });
        LinearLayout actions=new LinearLayout(activity);actions.setGravity(Gravity.CENTER);toolbar.addView(actions);
        for(String label:new String[]{"Padrão","Cancelar","Salvar"}){
            Button button=ForjaVisual.editorAction(activity,label,()->{if("Padrão".equals(label))layout.defaults();else finish("Salvar".equals(label));});
            LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(0,dp(30),1);ap.setMargins(dp(2),0,dp(2),0);actions.addView(button,ap);
        }
        ForjaVisual.editorCollapse(heading,sliders,actions,this,toolbar);
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(ForjaVisual.editorWidth(activity),-2,Gravity.CENTER);
        addView(toolbar,lp);
        layout.begin((label,scale,opacity)->{title.setText("⠿  "+label);size.setProgress(scale-40);alpha.setProgress(opacity-10);sizeLabel.setText("Tam. "+scale+"%");alphaLabel.setText("Opac. "+opacity+"%");});
        notifyChanged();
    }
    public void finish(boolean save){
        if(!editing())return;
        layout.finish(save);
        if(toolbar!=null){removeView(toolbar);toolbar=null;}
        layout.showGameplay(visible);
        notifyChanged();
    }
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(!focused)clearGamepad();}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();if(gamepad!=null)gamepad.start();}
    @Override protected void onDetachedFromWindow(){stopGamepad();finish(false);super.onDetachedFromWindow();}
}
