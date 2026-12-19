package com.mxlfall.forja;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Engine-independent profile resolution. Keys represent semantic control
 * settings, not Android keycodes. Adapters provide a validated projection
 * of universal settings into the current engine's supported actions.
 * Persistence and Android UI are intentionally separate from this class.
 */
public final class ForjaProfileRules {
    private ForjaProfileRules() {}
    public static final String KEYBOARD_MODE="keyboard.mode";
    public static String keyboardMode(String value){
        return "auto".equals(value)||"manual".equals(value)?value:"android";
    }
    public static String[] keyboardModes(){return new String[]{"android","auto","manual"};}
    public static String[] keyboardLabels(){return new String[]{"Android (padrão)","Forja automático","Forja manual"};}
    public static int keyboardIndex(String value){
        return "auto".equals(value)?1:"manual".equals(value)?2:0;
    }

    public static final class Profile {
        public final String id;
        public final String name;
        // Null means universal, otherwise a stable system identifier.
        public final String system;
        public final Map<String,String> settings;

        public Profile(String id,String name,String system,Map<String,String> settings){
            this.id=UUID.fromString(id).toString();
            this.name=validateName(name);
            if(system!=null&&(system.trim().isEmpty()||system.length()>128))
                throw new IllegalArgumentException("Invalid system identifier");
            this.system=system;
            this.settings=immutable(collapseControlToggle(settings));
        }
        public static Profile create(String name,String system,Map<String,String> settings){
            return new Profile(UUID.randomUUID().toString(),name,system,settings);
        }
        public boolean universal(){return system==null;}
        public boolean compatible(String target){return universal()||system.equals(target);}
        public Profile rename(String name){return new Profile(id,name,system,settings);}
        public Profile edit(Map<String,String> values){return new Profile(id,name,system,values);}
        public Profile duplicate(String name){return create(name,system,settings);}
    }

    /** Global activation is separate from the selected profile and game settings. */
    public static final class UniversalSelection {
        public final Profile profile;
        public final boolean active;
        public UniversalSelection(Profile profile,boolean active){
            if(profile!=null&&!profile.universal())throw new IllegalArgumentException("Not universal");
            if(active&&profile==null)throw new IllegalArgumentException("Missing universal profile");
            this.profile=profile;this.active=active;
        }
        public UniversalSelection setActive(boolean active){return new UniversalSelection(profile,active);}
    }

    public interface Projection {
        Map<String,String> supportedSettings(String targetSystem, Map<String,String> universalSettings);
    }

    public static Map<String,String> resolve(String system, Map<String,String> factory,
            Map<String,String> general, Map<String,String> console,
            Profile selected, Map<String,String> game, UniversalSelection universal,
            Projection projection){
        if(system==null||system.trim().isEmpty())throw new IllegalArgumentException("Missing system");
        if(selected!=null&&(selected.universal()||!selected.compatible(system)))
            throw new IllegalArgumentException("Profile is not scoped to this system");
        Map<String,String> effective=new LinkedHashMap<>(immutable(collapseControlToggle(factory)));
        if(universal!=null&&universal.active){
            if(projection==null)throw new IllegalArgumentException("Universal projection required");
            effective.putAll(immutable(collapseControlToggle(projection.supportedSettings(system,universal.profile.settings))));
        }else{
            effective.putAll(immutable(collapseControlToggle(general)));
            effective.putAll(immutable(collapseControlToggle(console)));
            if(selected!=null)effective.putAll(selected.settings);
            effective.putAll(immutable(collapseControlToggle(game)));
        }
        return Collections.unmodifiableMap(effective);
    }
    /** A stale profile editor must not overwrite a concurrent update. Preserve
     * settings not represented by the current engine or its visible controls.
     */
    public static Map<String,String> mergeProfileUpdate(Map<String,String> current,Map<String,String> expected,Map<String,String> captured){
        Map<String,String> before=immutable(collapseControlToggle(current));
        if(!before.equals(immutable(collapseControlToggle(expected))))throw new IllegalStateException("O perfil mudou. Abra novamente as configurações.");
        Map<String,String> merged=new LinkedHashMap<>(before);
        merged.putAll(immutable(collapseControlToggle(captured)));
        return immutable(merged);
    }
    /** Capturing a profile is not the same as projecting it into a motor.
     * Never replace an unsupported stored command with a runtime 'off' value.
     */
    public static String capturedTouchDefinition(String requested,String effective){
        return requested==null?effective:requested;
    }
    /** Catalogs describe commands actually routed by the adapter, not button artwork.
     * Keep the first eight stable for existing profiles; native adapters remain limited.
     */
    public enum CommandEngine { RENPY, RGSS, RPG_MODERN }
    public static String[] commandIds(CommandEngine engine){
        if(engine!=CommandEngine.RENPY)
            return new String[]{"confirm","cancel","advance","menu","left","up","right","down","dash","pageup","pagedown"};
        return new String[]{"confirm","cancel","advance","menu","left","up","right","down"};
    }
    public static String[] commandLabels(CommandEngine engine){
        if(engine==CommandEngine.RENPY)
            return new String[]{"OK • confirmar / continuar","Voltar • diálogo anterior","Avançar • avanço rápido","Menu do jogo","Esquerda","Cima","Direita","Baixo"};
        if(engine==CommandEngine.RPG_MODERN)
            return new String[]{"OK • confirmar (Enter)","Voltar • cancelar (Esc)","Avançar • tecla Z (confirmação padrão)","Menu • tecla X (cancelar/menu padrão)","Esquerda","Cima","Direita","Baixo","Corrida • Shift","Página anterior • Page Up","Próxima página • Page Down"};
        return new String[]{"OK • confirmar (Enter)","Voltar • cancelar (Esc)","Tecla Z • ação conforme o jogo","Menu • tecla X (cancelar/menu)","Esquerda","Cima","Direita","Baixo","Ação Shift","Anterior • Q (L)","Próximo • W (R)"};
    }
    public static int[] modernRpgKeys(){return new int[]{13,27,90,88,37,38,39,40,16,33,34};}
    // Android KeyEvent values verified against pinned mkxp-z SDL keybindings: Shift=A, Q=L, W=R.
    public static int[] classicRpgKeys(){return new int[]{66,111,54,52,21,19,22,20,59,45,51};}
    public static boolean optionalGameCommand(String id){return "dash".equals(id)||"pageup".equals(id)||"pagedown".equals(id);}

    /** Independent Forja tools; stable IDs, never passed to a game as keycodes.
     * Registration by the engine is required before a function can be offered.
     */
    public static final String[] OPTIONAL_TOOLS={"settings","controls_show","controls_hide","slots","keyboard","quit"};
    public static final String[] OPTIONAL_TOOL_LABELS={"Configurações","Mostrar / ocultar controles","Mostrar / ocultar controles","Slots de salvamento","Teclado Forja","Sair do jogo"};
    public static final String[] OPTIONAL_TOOL_ART={"14_forja/configuracoes.png","14_forja/ativar_controle.png","14_forja/desativar_controle.png","13_vn_rpgm/salvar_slot.png","13_vn_rpgm/teclado.png","14_forja/sair.png"};
    // Keep legacy numeric gamepad indices stable; only the canonical shortcut is displayed.
    public static boolean legacyTool(String id){return "controls_hide".equals(id);}
    public static String canonicalTool(String id){return legacyTool(id)?"controls_show":id;}
    public static String controlToggleLabel(boolean visible){return visible?"Ocultar controles":"Mostrar controles";}
    public static String controlToggleArt(boolean visible){return visible?"14_forja/desativar_controle.png":"14_forja/ativar_controle.png";}
    public static String menuToggleLabel(boolean open){return open?"Fechar menu Forja":"Abrir menu Forja";}
    public static <T> Map<String,T> collapseControlToggle(Map<String,? extends T> source){
        Map<String,T> out=new LinkedHashMap<>();
        if(source==null)return out;
        out.putAll(source);
        String show="button.v1.controls_show",hide="button.v1.controls_hide";
        boolean preferHide="default".equals(source.get(hide))&&!"default".equals(source.get(show));
        for(String key:source.keySet()){
            String canonical=null;
            if(key.equals(hide))canonical=show;
            else if(key.equals("skin.v1.controls_hide"))canonical="skin.v1.controls_show";
            else if(key.startsWith("layout.v1.controls_hide."))canonical="layout.v1.controls_show."+key.substring("layout.v1.controls_hide.".length());
            if(canonical!=null){
                if(preferHide||!out.containsKey(canonical))out.put(canonical,source.get(key));
                out.remove(key);
            }
        }
        return out;
    }
    public static int toolIndex(String id){for(int i=0;i<OPTIONAL_TOOLS.length;i++)if(OPTIONAL_TOOLS[i].equals(id))return i;return -1;}
    public static boolean optionalTool(String id){return "quick_save".equals(id)||"quick_load".equals(id)||toolIndex(id)>=0;}
    /** All-or-nothing compatibility for a gameplay combination. An invalid
     * component must not silently turn a combo into a different action.
     * Null means unsupported/absent; empty is reserved for explicit unbinding.
     */
    public static String normalizeGameCommands(CommandEngine engine,String value){
        if(value==null||value.isEmpty())return value;
        java.util.Set<String> allowed=new java.util.HashSet<>(java.util.Arrays.asList(commandIds(engine)));
        java.util.LinkedHashSet<String> result=new java.util.LinkedHashSet<>();
        for(String token:value.split(",",-1)){
            if(!allowed.contains(token))return null;
            result.add(token);
        }
        return String.join(",",result);
    }
    /** Versioned timed combos are distinct from legacy comma-separated held
     * combinations. Do not route them until an adapter has a timed executor.
     * Each step contains a simultaneous group, hold time, and following gap.
     */
    public static final String TIMED_COMBO_PREFIX="seq.v1:";
    public static final int MAX_COMBO_STEPS=16, MAX_COMBO_ACTIONS=32;
    public static final class ComboStep {
        public final String commands;
        public final int holdMs,gapMs;
        private ComboStep(String commands,int holdMs,int gapMs){
            this.commands=commands;this.holdMs=holdMs;this.gapMs=gapMs;
        }
    }
    public static java.util.List<ComboStep> parseTimedCombo(CommandEngine engine,String value){
        if(value==null||!value.startsWith(TIMED_COMBO_PREFIX)||value.length()>4096)return null;
        String[] steps=value.substring(TIMED_COMBO_PREFIX.length()).split(";",-1);
        if(steps.length<1||steps.length>MAX_COMBO_STEPS)return null;
        java.util.List<ComboStep> out=new java.util.ArrayList<>();
        int actions=0;
        for(String step:steps){
            String[] fields=step.split("/",-1);
            if(fields.length!=3||!fields[0].matches("[0-9]{1,4}")||!fields[1].matches("[0-9]{1,4}"))return null;
            int hold=Integer.parseInt(fields[0]),gap=Integer.parseInt(fields[1]);
            if(hold<16||hold>2000||gap<0||gap>2000)return null;
            String normalized=normalizeGameCommands(engine,fields[2]);
            if(normalized==null||normalized.isEmpty())return null;
            // Duplicate actions inside one simultaneous step do not represent
            // repeat presses; repeated actions must occupy distinct steps.
            if(!normalized.equals(fields[2]))return null;
            actions+=normalized.split(",").length;
            if(actions>MAX_COMBO_ACTIONS)return null;
            out.add(new ComboStep(normalized,hold,gap));
        }
        return Collections.unmodifiableList(out);
    }
    /** Resolve the entire sequence before dispatch. Ren'Py currently has a
     * discrete event bridge, so timed held groups are not exposed there.
     */
    public static final class TimedComboPlan {
        public final int[][] keys;
        public final int[] holds,gaps;
        private TimedComboPlan(int[][] keys,int[] holds,int[] gaps){
            this.keys=keys;this.holds=holds;this.gaps=gaps;
        }
    }
    public static boolean timedComboValue(String value){return value!=null&&value.startsWith(TIMED_COMBO_PREFIX);}
    public static TimedComboPlan resolveTimedCombo(CommandEngine engine,String value,int[] codes){
        if(engine==CommandEngine.RENPY||codes==null||codes.length!=commandIds(engine).length)return null;
        java.util.List<ComboStep> steps=parseTimedCombo(engine,value);
        if(steps==null)return null;
        int[][] keys=new int[steps.size()][];
        int[] holds=new int[steps.size()],gaps=new int[steps.size()];
        for(int i=0;i<steps.size();i++){
            ComboStep step=steps.get(i);
            keys[i]=gameCommandCodes(engine,step.commands,codes);
            if(keys[i].length==0)return null;
            java.util.Set<Integer> unique=new java.util.HashSet<>();
            for(int key:keys[i])if(key<0||!unique.add(key))return null;
            holds[i]=step.holdMs;gaps[i]=step.gapMs;
        }
        return new TimedComboPlan(keys,holds,gaps);
    }
    /** Resolve persisted numeric pad codes without partial combos or accidental
     * fallback to another command. Internal tools must be single, available
     * actions and never mixed with engine keycodes.
     */
    public static int[] resolvePadCodes(String value,int[] commands,java.util.function.IntPredicate availableTool){
        if(value==null)return null;
        if(value.isEmpty())return new int[0];
        java.util.LinkedHashSet<Integer> result=new java.util.LinkedHashSet<>();
        String[] tokens=value.split(",",-1);
        for(String token:tokens){
            final int code;
            try{code=Integer.parseInt(token);}catch(NumberFormatException ex){return new int[0];}
            if(availableTool.test(code))return tokens.length==1?new int[]{code}:new int[0];
            boolean valid=false;
            for(int command:commands)if(command==code){valid=true;break;}
            if(!valid)return new int[0];
            result.add(code);
        }
        int[] out=new int[result.size()];int i=0;
        for(int code:result)out[i++]=code;
        return out;
    }
    public static final int MAX_EXTRA_BUTTONS=12;
    public static boolean extraTouchId(String id){return id!=null&&id.matches("extra_[a-f0-9]{32}");}
    /** Resolve only active, fully supported extra buttons, deterministically bounded.
     * The original stored definitions, including off and incompatible, are untouched.
     */
    public static Map<String,String> extraTouchCommands(CommandEngine engine,Map<String,String> settings){
        Map<String,String> result=new LinkedHashMap<>();
        for(Map.Entry<String,String> item:new java.util.TreeMap<>(settings).entrySet()){
            String id=item.getKey();
            if(!extraTouchId(id))continue;
            String value=normalizeTouchBinding(engine,item.getValue());
            if(value!=null&&!value.isEmpty()){
                if(result.size()>=MAX_EXTRA_BUTTONS)break;
                result.put(id,value);
            }
        }
        return result;
    }
    /** Extract the same prefixed keys used by the live adapters. */
    public static Map<String,String> profileExtraTouchCommands(CommandEngine engine,Map<String,String> profile){
        Map<String,String> definitions=new LinkedHashMap<>();
        for(Map.Entry<String,String> entry:profile.entrySet())if(entry.getKey().startsWith("button.v1.")){
            String id=entry.getKey().substring("button.v1.".length());
            if(extraTouchId(id))definitions.put(id,entry.getValue());
        }
        return extraTouchCommands(engine,definitions);
    }
    public static String normalizeTouchBinding(CommandEngine engine,String value){
        if(timedComboValue(value))return engine!=CommandEngine.RENPY&&parseTimedCombo(engine,value)!=null?value:null;
        String normalized=normalizeGameCommands(engine,value);
        return engine==CommandEngine.RENPY&&normalized!=null&&normalized.indexOf(',')>=0?null:normalized;
    }
    public static String firstBindingCommand(CommandEngine engine,String value){
        if(timedComboValue(value)){
            java.util.List<ComboStep> steps=parseTimedCombo(engine,value);
            return steps==null?null:steps.get(0).commands.split(",")[0];
        }
        String normal=normalizeGameCommands(engine,value);
        return normal==null||normal.isEmpty()?null:normal.split(",")[0];
    }
    /** Translate a whole compatible combination; never emit a partial mapping. */
    public static int[] gameCommandCodes(CommandEngine engine,String value,int[] codes){
        String[] ids=commandIds(engine);
        if(codes==null||codes.length!=ids.length)throw new IllegalArgumentException("Engine commands");
        String normalized=normalizeGameCommands(engine,value);
        if(normalized==null||normalized.isEmpty())return new int[0];
        String[] actions=normalized.split(",");
        int[] result=new int[actions.length];
        for(int i=0;i<actions.length;i++){
            int index=java.util.Arrays.asList(ids).indexOf(actions[i]);
            if(index<0)return new int[0];
            result[i]=codes[index];
        }
        return result;
    }
    /** Stable semantic defaults for the shared virtual control IDs. */
    public static String defaultTouchAction(String id){
        if(id==null)return null;
        switch(id){
            case "ok": return "confirm";
            case "back": return "cancel";
            case "advance": case "menu": case "left": case "up": case "right": case "down": case "dash": case "pageup": case "pagedown": return id;
            default: return null;
        }
    }

    /** Native overlays currently support visibility, not arbitrary virtual-button combos.
     * A foreign combo must not silently masquerade as an applied mapping when captured.
     */
    public static String nativeTouchDefinition(String id,String requested){
        if("off".equals(requested))return "off";
        String action=defaultTouchAction(id);
        return action==null?"default":action;
    }
    public static boolean nativeTouchCompatible(String id,String requested){
        return requested==null||"default".equals(requested)||"off".equals(requested)
            ||requested.equals(defaultTouchAction(id));
    }

    public static final String TOUCH_NAME_PREFIX="button.name.v1.", PAD_NAME_PREFIX="pad.name.v1.";
    /** Cosmetic names are never interpreted as commands. Empty resets the name. */
    public static String controlName(String value){
        if(value==null)return "";
        String clean=value.trim();
        if(clean.length()>64)return "";
        for(int i=0;i<clean.length();i++)if(Character.isISOControl(clean.charAt(i)))return "";
        return clean;
    }
    private static String validateName(String name){
        if(name==null||name.trim().isEmpty()||name.trim().length()>80)
            throw new IllegalArgumentException("Invalid profile name");
        return name.trim();
    }
    private static Map<String,String> immutable(Map<String,String> source){
        Map<String,String> copy=new LinkedHashMap<>();
        if(source!=null){
            if(source.size()>4096)throw new IllegalArgumentException("Too many settings");
            for(Map.Entry<String,String> e:source.entrySet()){
                if(e.getKey()==null||e.getKey().isEmpty()||e.getKey().length()>256||
                    e.getValue()==null||e.getValue().length()>4096)
                    throw new IllegalArgumentException("Invalid setting");
                copy.put(e.getKey(),e.getValue());
            }
        }
        return Collections.unmodifiableMap(copy);
    }
}
