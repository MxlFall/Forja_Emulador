"""Add digital consoles while staging the shared Forja editor. Legacy inputs stay pinned."""
def patch(name,src,replace):
    if name=="ForjaProfileRules":
        src=replace(src,'enum CommandEngine { RENPY, RGSS, RPG_MODERN }','''enum CommandEngine { RENPY, RGSS, RPG_MODERN, NES, SNES }
    static final String[] CART_ART={"a","b","start","select","direcionais/esquerda","direcionais/cima",
        "direcionais/direita","direcionais/baixo","x_letra","y","l","r"};
    static boolean cartridge(CommandEngine e){return e==CommandEngine.NES||e==CommandEngine.SNES;}''')
        for method,values in [('commandIds','"a","b","start","select","left","up","right","down","x","y","l","r"'),
                              ('commandLabels','"A","B","Start","Select","Esquerda","Cima","Direita","Baixo","X","Y","L","R"')]:
            key=method+'(CommandEngine engine){'
            src=replace(src,key,key+'\n        if(cartridge(engine))return java.util.Arrays.copyOf(new String[]{'+values+'},engine==CommandEngine.NES?8:12);')
        src=replace(src,'case "ok": return "confirm";','case "a":case "b":case "x":case "y":case "l":case "r":case "start":case "select":return id;\n            case "ok": return "confirm";')
    if name=="ForjaEngineOverlay":
        src=replace(src,'commandEngine="Visual Novel".equals(system)?','''commandEngine="nes".equals(system)?ForjaProfileRules.CommandEngine.NES:
            "snes".equals(system)?ForjaProfileRules.CommandEngine.SNES:"Visual Novel".equals(system)?''')
        # A directional pointer can move through more than one direction. Ownership
        # stays with the original view, including release outside the cross.
        src=replace(src,'        final String source="native-combo:"+id+":";', '''        final String source="native-combo:"+id+":";
        if(ForjaProfileRules.cartridge(commandEngine)&&java.util.Arrays.asList("left","up","right","down").contains(id)){
            view.setOnTouchListener((v,e)->{
                int action=e.getActionMasked();
                if(action==android.view.MotionEvent.ACTION_UP||action==android.view.MotionEvent.ACTION_CANCEL){
                    comboInput.release(source);return true;
                }
                if(editing()||!visible||!activity.hasWindowFocus())return true;
                float x=v.getLeft()+e.getX(),y=v.getTop()+e.getY();
                String binding=snapshotDefinition(id);
                if(ForjaProfileRules.timedComboValue(binding)){
                    if(action==android.view.MotionEvent.ACTION_DOWN){
                        ForjaProfileRules.TimedComboPlan plan=ForjaProfileRules.resolveTimedCombo(commandEngine,binding,comboKeys);
                        if(plan!=null)touchTimed.start(source,plan.keys,plan.holds,plan.gaps);
                    }
                    return true;
                }
                java.util.ArrayList<String> parts=new java.util.ArrayList<>();
                for(String dir:new String[]{"left","up","right","down"}){
                    View key=buttons.get(dir);
                    if(key==null||key.getVisibility()!=VISIBLE)continue;
                    float dx=Math.abs(x-key.getLeft()-key.getWidth()/2f),dy=Math.abs(y-key.getTop()-key.getHeight()/2f);
                    if(dx<=key.getWidth()*.52f&&dy<=key.getHeight()*.52f){parts.clear();parts.add(snapshotDefinition(dir));break;}
                    if(dx<=key.getWidth()*.94f&&dy<=key.getHeight()*.94f)parts.add(snapshotDefinition(dir));
                }
                comboInput.replace(source,ForjaProfileRules.gameCommandCodes(commandEngine,android.text.TextUtils.join(",",parts),comboKeys));
                return true;
            });
            return;
        }''')
    if name=="ForjaControlPreviews":
        src=replace(src,'        if(i<0||i>=COMMAND_ART.length)return null;', '''        if(ForjaProfileRules.cartridge(engine))
            return i<0||i>=ForjaProfileRules.CART_ART.length?null:art.load("06_nintendo/"+ForjaProfileRules.CART_ART[i]+".png");
        if(i<0||i>=COMMAND_ART.length)return null;''')
    if name=="ForjaGamepad":
        src=replace(src,'    private int[] defaults(int key){','''    private int[] defaults(int key){
        if(ForjaProfileRules.cartridge(engine)){
            int[] keys={96,97,108,109,21,19,22,20,99,100,102,103};
            for(int i=0;i<COMMANDS.length;i++)if(key==keys[i])return new int[]{COMMANDS[i]};
            return new int[0];
        }''')
    return src
