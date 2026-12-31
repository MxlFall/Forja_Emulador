"""Add digital consoles while staging the shared Forja editor. Legacy inputs stay pinned."""
def patch(name,src,replace):
    if name=="ForjaProfileRules":
        src=replace(src,'enum CommandEngine { RENPY, RGSS, RPG_MODERN }','''enum CommandEngine { RENPY, RGSS, RPG_MODERN, NES, SNES, N64, GBA, PS1, PSP }
    static final String[] PS_ART={"x_cruz","circulo","start","select","direcionais/esquerda","direcionais/cima","direcionais/direita","direcionais/baixo","quadrado","triangulo","l1","r1","l2","r2","l3","r3"};
    static final String[] N64_ART={"a","b","start","z","direcionais/esquerda","direcionais/cima","direcionais/direita","direcionais/baixo","l","r","c_cima","c_baixo","c_esquerda","c_direita"};
    static final String[] CART_ART={"a","b","start","select","direcionais/esquerda","direcionais/cima",
        "direcionais/direita","direcionais/baixo","x_letra","y","l","r"};
    static CommandEngine consoleEngine(String system){
        switch(system){
            case "gb":case "gbc":case "nes":return CommandEngine.NES;
            case "ps1":return CommandEngine.PS1;
            case "psp":return CommandEngine.PSP;
            case "gba":return CommandEngine.GBA;
            case "sg1000":case "ms":case "md":case "gg":case "cd":case "32x":case "atari":case "2600":case "7800":case "lynx":case "pce":case "pcecd":case "neo":case "ngp":case "ws":case "coleco":case "intv":case "mini":case "x68":
            case "snes":return CommandEngine.SNES;
            case "n64":return CommandEngine.N64;
            default:return null;
        }
    }
    static int cartIndex(CommandEngine engine,int i){return engine==CommandEngine.GBA&&i>=8?i+2:i;}
    static boolean cartridge(CommandEngine e){return e==CommandEngine.PSP||e==CommandEngine.PS1||e==CommandEngine.GBA||e==CommandEngine.N64||e==CommandEngine.NES||e==CommandEngine.SNES;}''')
        for method,values in [('commandIds','"a","b","start","select","left","up","right","down","x","y","l","r"'),
                              ('commandLabels','"A","B","Start","Select","Esquerda","Cima","Direita","Baixo","X","Y","L","R"')]:
            key=method+'(CommandEngine engine){'
            ps='"a","b","start","select","left","up","right","down","x","y","l","r","l2","r2","l3","r3"' if method=='commandIds' else '"×","○","Start","Select","Esquerda","Cima","Direita","Baixo","□","△","L1","R1","L2","R2","L3","R3"'
            psp='"a","b","start","select","left","up","right","down","x","y","l","r"' if method=='commandIds' else '"×","○","Start","Select","Esquerda","Cima","Direita","Baixo","□","△","L","R"'
            n64='"a","b","start","z","left","up","right","down","l","r","cu","cd","cl","cr"' if method=='commandIds' else '"A","B","Start","Z","Esquerda","Cima","Direita","Baixo","L","R","C cima","C baixo","C esquerda","C direita"'
            src=replace(src,key,key+'\n        if(engine==CommandEngine.PS1)return new String[]{'+ps+'};\n        if(engine==CommandEngine.PSP)return new String[]{'+psp+'};\n        if(engine==CommandEngine.N64)return new String[]{'+n64+'};\n        if(engine==CommandEngine.GBA)return new String[]{'+','.join(values.split(',')[:8]+values.split(',')[10:])+'};\n        if(cartridge(engine))return java.util.Arrays.copyOf(new String[]{'+values+'},engine==CommandEngine.NES?8:12);')
        src=replace(src,'case "ok": return "confirm";','case "l2":case "r2":case "l3":case "r3":case "cu":case "cd":case "cl":case "cr":case "z":case "a":case "b":case "x":case "y":case "l":case "r":case "start":case "select":return id;\n            case "ok": return "confirm";')
    if name=="ForjaEngineOverlay":
        src=replace(src,'layout=new ForjaControlLayout(activity,prefs);','layout=new ForjaControlLayout(activity,prefs);layout.cartridge109=ForjaProfileRules.cartridge(commandEngine);')
        src=replace(src,'public void clearGamepad(){','public void clearGamepad(){layout.clearPulse109();')
        src=replace(src,'v.animate().cancel();v.animate().scaleX(1.08f).scaleY(1.08f).setDuration(65).start();','')
        src=replace(src,'v.animate().cancel();v.animate().scaleX(1f).scaleY(1f).setDuration(90).start();','')
        src=replace(src,'commandEngine="Visual Novel".equals(system)?','''commandEngine=ForjaProfileRules.consoleEngine(system)!=null?ForjaProfileRules.consoleEngine(system):"Visual Novel".equals(system)?''')
        # A directional pointer can move through more than one direction. Ownership
        # stays with the original view, including release outside the cross.
        src=replace(src,'        final String source="native-combo:"+id+":";', '''        final String source="native-combo:"+id+":";
        if(ForjaProfileRules.cartridge(commandEngine)&&java.util.Arrays.asList("left","up","right","down").contains(id)){
            final int[] owner132={-1};
            Runnable release132=()->{layout.direction109(source,null);comboInput.release(source);owner132[0]=-1;};
            view.setOnTouchListener((v,e)->{
                int action=e.getActionMasked(),index=e.getActionIndex();
                if(action==android.view.MotionEvent.ACTION_CANCEL){
                    if(touchTimed!=null)touchTimed.cancel(source);release132.run();return true;
                }
                if(action==android.view.MotionEvent.ACTION_UP||action==android.view.MotionEvent.ACTION_POINTER_UP){
                    if(e.getPointerId(index)==owner132[0]){release132.run();}
                    return true;
                }
                if(editing()||!visible||!activity.hasWindowFocus()){
                    if(touchTimed!=null)touchTimed.cancel(source);release132.run();return true;
                }
                if(action==android.view.MotionEvent.ACTION_DOWN)owner132[0]=e.getPointerId(index);
                else if(action!=android.view.MotionEvent.ACTION_MOVE)return true;
                int pointer=e.findPointerIndex(owner132[0]);
                if(pointer<0){if(touchTimed!=null)touchTimed.cancel(source);release132.run();return true;}
                float x=v.getLeft()+e.getX(pointer),y=v.getTop()+e.getY(pointer);
                String binding=snapshotDefinition(id);
                if(ForjaProfileRules.timedComboValue(binding)){
                    if(action==android.view.MotionEvent.ACTION_DOWN){
                        layout.direction109(source,java.util.Collections.singletonList(v));
                        ForjaProfileRules.TimedComboPlan plan=ForjaProfileRules.resolveTimedCombo(commandEngine,binding,comboKeys);
                        if(plan!=null)touchTimed.start(source,plan.keys,plan.holds,plan.gaps);
                    }
                    return true;
                }
                java.util.ArrayList<View> pressed=new java.util.ArrayList<>(2);
                java.util.ArrayList<String> parts=new java.util.ArrayList<>();
                for(String dir:new String[]{"left","up","right","down"}){
                    View key=buttons.get(dir);
                    if(key==null||key.getVisibility()!=VISIBLE)continue;
                    float dx=Math.abs(x-key.getLeft()-key.getWidth()/2f),dy=Math.abs(y-key.getTop()-key.getHeight()/2f);
                    if(dx<=key.getWidth()*.52f&&dy<=key.getHeight()*.52f){pressed.clear();pressed.add(key);parts.clear();parts.add(snapshotDefinition(dir));break;}
                    if(dx<=key.getWidth()*.94f&&dy<=key.getHeight()*.94f){pressed.add(key);parts.add(snapshotDefinition(dir));}
                }
                layout.direction109(source,pressed);
                comboInput.replace(source,ForjaProfileRules.gameCommandCodes(commandEngine,android.text.TextUtils.join(",",parts),comboKeys));
                return true;
            });
            view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                public void onViewAttachedToWindow(View v){}
                public void onViewDetachedFromWindow(View v){if(touchTimed!=null)touchTimed.cancel(source);release132.run();}
            });
            return;
        }''')
    if name=="ForjaControlPreviews":
        src=replace(src,'        if(i<0||i>=COMMAND_ART.length)return null;', '''        if(engine==ForjaProfileRules.CommandEngine.PS1)return i<0||i>=ForjaProfileRules.PS_ART.length?null:art.load("07_playstation/"+ForjaProfileRules.PS_ART[i]+".png");
        if(engine==ForjaProfileRules.CommandEngine.PSP)return i<0||i>=12?null:art.load(i<10?"07_playstation/"+ForjaProfileRules.PS_ART[i]+".png":"06_nintendo/"+(i==10?"l":"r")+".png");
        if(engine==ForjaProfileRules.CommandEngine.N64)return i<0||i>=ForjaProfileRules.N64_ART.length?null:art.load("06_nintendo/"+ForjaProfileRules.N64_ART[i]+".png");
        i=ForjaProfileRules.cartIndex(engine,i);
        if(ForjaProfileRules.cartridge(engine))
            return i<0||i>=ForjaProfileRules.CART_ART.length?null:art.load("06_nintendo/"+ForjaProfileRules.CART_ART[i]+".png");
        if(i<0||i>=COMMAND_ART.length)return null;''')
    if name=="ForjaGamepad":
        src=replace(src,'    private int[] defaults(int key){','''    private int[] defaults(int key){
        if(ForjaProfileRules.cartridge(engine)){
            int[] keys=engine==ForjaProfileRules.CommandEngine.N64?new int[]{96,97,108,104,21,19,22,20,102,103,100,99,106,107}:new int[]{96,97,108,109,21,19,22,20,99,100,102,103,104,105,106,107};
            for(int i=0;i<COMMANDS.length;i++)if(key==keys[ForjaProfileRules.cartIndex(engine,i)])return new int[]{COMMANDS[i]};
            return new int[0];
        }''')
        src=replace(src,'    void clear(){timed.cancelAll();','''    java.util.function.BiConsumer<Float,Float> analog;
    private int analogOwner132=-1;
    private void analogRelease132(int id){
        if(analog!=null&&analogOwner132==id){analogOwner132=-1;analog.accept(0f,0f);}
    }
    void clear(){analogOwner132=-1;if(analog!=null)analog.accept(0f,0f);timed.cancelAll();''')
        src=replace(src,'    private void forget(int id){','    private void forget(int id){analogRelease132(id);')
        src=replace(src,'        if(!gameplay){\n            direction(p+"stick-x",0,COMMANDS[4],COMMANDS[6]);','''        if(!gameplay){
            analogRelease132(event.getDeviceId());
            if(engine==ForjaProfileRules.CommandEngine.N64){
                direction(p+"c-x",0,COMMANDS[12],COMMANDS[13]);
                direction(p+"c-y",0,COMMANDS[10],COMMANDS[11]);
            }
            direction(p+"stick-x",0,COMMANDS[4],COMMANDS[6]);''')
        src=replace(src,'        direction(p+"stick-x",stick[0],COMMANDS[4],COMMANDS[6]);direction(p+"stick-y",stick[1],COMMANDS[5],COMMANDS[7]);','''        if(analog!=null){
            if(stick[0]!=0f||stick[1]!=0f){analogOwner132=event.getDeviceId();analog.accept(stick[0],stick[1]);}
            else analogRelease132(event.getDeviceId());
            if(engine==ForjaProfileRules.CommandEngine.N64){
            direction(p+"c-x",axis(event,MotionEvent.AXIS_Z),COMMANDS[12],COMMANDS[13]);
            direction(p+"c-y",axis(event,MotionEvent.AXIS_RZ),COMMANDS[10],COMMANDS[11]);
            }
        }else{
            direction(p+"stick-x",stick[0],COMMANDS[4],COMMANDS[6]);direction(p+"stick-y",stick[1],COMMANDS[5],COMMANDS[7]);
        }''')
    if name=="ForjaVirtualStick":
        src=replace(src,'    private float offsetX,offsetY;','    private float offsetX,offsetY;\n    java.util.function.BiConsumer<Float,Float> analog;')
        src=replace(src,'        int h=direction(axes[0],horizontal)', '        if(analog!=null){analog.accept(axes[0],axes[1]);invalidate();return;}\n        int h=direction(axes[0],horizontal)')
        src=replace(src,'        pointer=-1;horizontal=0;', '        if(analog!=null)analog.accept(0f,0f);\n        pointer=-1;horizontal=0;')
    if name=="ForjaControlLayout":
        src=replace(src,'    void tools(android.widget.LinearLayout bar,','    Runnable directionOptions;\n    void tools(android.widget.LinearLayout bar,')
        src=replace(src,'new String[]{"Comando do jogo","Combinação ou sequência","Funções do Forja"}', 'directionOptions==null?new String[]{"Comando do jogo","Combinação ou sequência","Funções do Forja"}:new String[]{"Comando do jogo","Combinação ou sequência","Funções do Forja","Direcional e joystick"}')
        src=replace(src,'n==0?single:n==1?add:functions','n==0?single:n==1?add:n==3?directionOptions:functions')
    if name=="ForjaEngineOverlay":
        src=replace(src,'    private boolean joystick;', '''    private boolean joystick,dual;
    private int cursorModel;
    private boolean draftDirection;
    public void connectAxes(java.util.function.BiConsumer<Float,Float> touch,java.util.function.BiConsumer<Float,Float> physical){
        stick.analog=touch;gamepad.analog=physical;
    }''')
        src=replace(src,'values.put("joystick",Boolean.toString(joystick));','values.put("joystick",Boolean.toString(joystick));values.put("joystick.dual",Boolean.toString(dual));values.put("cursor.model",Integer.toString(cursorModel));')
        src=replace(src,'        boolean enabled="true".equals(inherited.get("joystick"));','''        boolean n64=commandEngine==ForjaProfileRules.CommandEngine.N64||commandEngine==ForjaProfileRules.CommandEngine.PSP;
        boolean enabled=Boolean.parseBoolean(inherited.getOrDefault("joystick",Boolean.toString(n64)));
        dual=Boolean.parseBoolean(inherited.getOrDefault("joystick.dual",Boolean.toString(n64)));
        try{cursorModel=Integer.parseInt(inherited.getOrDefault("cursor.model","0"));}catch(Exception bad){cursorModel=0;}
        if(!universal){dual=prefs.getBoolean("joystick.dual",dual);cursorModel=prefs.getInt("cursor.model",cursorModel);}
        layout.directionOptions=this::showJoystickOptions;''')
        src=replace(src,'        joystick=enabled;stick.setModel(model);stick.setGold(goldColor());','''        applyDirection(enabled,dual,model,cursorModel);
    }
    void applyDirection(boolean enabled,boolean both,int model,int cursor){
        resetJoystick();stickInput.releaseAll();
        joystick=enabled;dual=both;cursorModel=cursor;
        stick.setModel(model);stick.setGold(goldColor());
        for(String id:new String[]{"left","up","right","down"})applySkin(id);''')
        src=replace(src,'(joystick&&direction(e.getValue()))','(joystick&&!dual&&direction(e.getValue()))')
        src=replace(src,'        Bitmap image=art.load(path);\n        currentSkins.put','''        if(cursorModel>0&&cursorModel<=5){
            int k=java.util.Arrays.asList("left","up","right","down").indexOf(id);
            if(k>=0)path="02_cursores/modelo_"+cursorModel+"/"+new String[]{"esquerda","cima","direita","baixo"}[k]+".png";
        }
        Bitmap image=art.load(path);\n        currentSkins.put''')
        start=src.index('    public void showJoystickOptions(){')
        end=src.index('    private static String[] modelsWithCurrent',start)
        src=src[:start]+'''    private void persistDirection(){
        prefs.edit().putBoolean("joystick",joystick).putBoolean("joystick.dual",dual)
            .putInt("joystick.model",stick.model()).putInt("cursor.model",cursorModel).apply();
        returnLauncherEdit107("joystick.model",Integer.toString(stick.model()));
        returnLauncherEdit107("cursor.model",Integer.toString(cursorModel));
    }
    void directionChoice(int mode,int model,int cursor){
        applyDirection(mode>0,mode==2,model,cursor);
        if(editing())draftDirection=true;else persistDirection();
    }
    public void showJoystickOptions(){
        if(stick==null||(!editing()&&!editable()))return;
        ForjaVisual.dialog(activity).setTitle("Direcional e joystick")
            .setItems(new String[]{"Só direcional","Só joystick","Direcional + joystick","Modelo do joystick","Modelo dos cursores"},(dialog,index)->{
                dialog.dismiss();
                if(index<3){directionChoice(index,stick.model(),cursorModel);return;}
                boolean joy=index==3;
                String[] models={"Modelo 1","Modelo 2","Modelo 3","Modelo 4","Modelo 5"};
                int current=joy?stick.model():cursorModel;
                if(current>0&&current<=5)modelsWithCurrent(models,current);
                ForjaVisual.dialog(activity).setTitle(joy?"Joystick":"Cursores")
                    .setAdapter(ForjaControlPreviews.rows(activity,models,i->ForjaControlPreviews.tinted(
                        joy?ForjaControlPreviews.stick(activity,i+1):art.load("02_cursores/modelo_"+(i+1)+"/cima.png"),goldColor())),(d,i)->{
                        directionChoice(!joystick?0:dual?2:1,joy?i+1:stick.model(),joy?cursorModel:i+1);
                    }).setNegativeButton("Cancelar",null).show();
            }).setNegativeButton("Cancelar",null).show();
    }
''' + src[end:]
        src=replace(src,'        layout.finish(save);','''        layout.finish(save);
        if(draftDirection){draftDirection=false;if(save)persistDirection();else applyJoystick();}''')
        src=replace(src,'layout.add("stick","Joystick",stick,87,87,false,9,9,size,opacity);','layout.add("stick","Joystick",stick,87,87,false,ForjaProfileRules.cartridge(commandEngine)?150:9,9,size,opacity);')
    return src
