package com.mxlfall.forja;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import static com.mxlfall.forja.ForjaVisual.*;

/** Shared native presentation only. Each engine supplies its own actions and slot identities. */
public final class ForjaPanels {
    private ForjaPanels(){}
    private static final int[] SLOTS={7,1,2,3,4,5,6};

    // The window is a ceiling, not a fixed-height canvas. On smaller displays
    // let the parent scroll instead of cropping a row or the close button.
    public static ScrollView scroll(Context context){
        return new ScrollView(context){
            @Override protected void onMeasure(int w,int h){
                super.onMeasure(w,MeasureSpec.getMode(h)==MeasureSpec.UNSPECIFIED?h:
                    MeasureSpec.makeMeasureSpec(MeasureSpec.getSize(h),MeasureSpec.AT_MOST));
            }
        };
    }
    private static TextView action(Context c,String name,Runnable run,boolean selected){
        TextView t=text(c,name,13,selected?BG:GOLD);
        t.setGravity(Gravity.CENTER);t.setTypeface(null,Typeface.BOLD);
        t.setBackground(press(c,selected?GOLD:BAR,4,selected?GOLD:0xff655a44));
        t.setSelected(selected);t.setFocusable(true);t.setOnClickListener(v->run.run());
        return t;
    }
    /** Native secondary menu rows use the same vector artwork as the grid. */
    public static ListAdapter options(Context c,String[] labels,String[] keys){
        return options(c,labels,keys,null);
    }
    public static ListAdapter options(Context c,String[] labels,String[] keys,String[] sections){
        if(labels.length!=keys.length||sections!=null&&sections.length!=labels.length)throw new IllegalArgumentException("Menu inconsistente");
        return new BaseAdapter(){
            @Override public int getCount(){return labels.length;}
            @Override public Object getItem(int i){return labels[i];}
            @Override public long getItemId(int i){return i;}
            @Override public View getView(int i,View recycled,android.view.ViewGroup parent){
                LinearLayout row=new LinearLayout(c);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinimumHeight(dp(c,44));
                row.setPadding(dp(c,16),dp(c,6),dp(c,16),dp(c,6));
                View image=icon(c,keys[i],GOLD);
                image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                row.addView(image,new LinearLayout.LayoutParams(dp(c,20),dp(c,20)));
                TextView label=text(c,labels[i],14,FG);
                label.setPadding(dp(c,12),0,0,0);
                row.addView(label,new LinearLayout.LayoutParams(0,-2,1));
                if(sections==null||i>0&&sections[i].equals(sections[i-1]))return row;
                LinearLayout group=new LinearLayout(c);group.setOrientation(LinearLayout.VERTICAL);
                TextView heading=text(c,sections[i],12,GOLD);
                heading.setPadding(dp(c,16),dp(c,12),dp(c,8),dp(c,3));
                group.addView(heading);group.addView(row);return group;
            }
        };
    }
    private static LinearLayout.LayoutParams weight(Context c,int h){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(c,h),1);
        int gap=dp(c,2);p.setMargins(gap,gap,gap,gap);return p;
    }
    public static void menu(LinearLayout parent,boolean controlsVisible,boolean muted,Runnable close,
            Runnable quick,Runnable slots,Runnable toggle,Runnable capture,Runnable speed,
            Runnable quickLoad,Runnable edit,Runnable game,Runnable console,Runnable general,Runnable sound,Runnable translation,
            Runnable keyboard,Runnable restart,Runnable exit){
        menu(parent,controlsVisible,muted,true,close,quick,slots,toggle,capture,speed,quickLoad,edit,game,console,general,sound,translation,keyboard,restart,exit);
    }
    // PC engines expose performance tuning, not a general time multiplier.
    public static void menu(LinearLayout parent,boolean controlsVisible,boolean muted,boolean actualSpeed,Runnable close,
            Runnable quick,Runnable slots,Runnable toggle,Runnable capture,Runnable speed,
            Runnable quickLoad,Runnable edit,Runnable game,Runnable console,Runnable general,Runnable sound,Runnable translation,
            Runnable keyboard,Runnable restart,Runnable exit){
        session(parent,controlsVisible,muted,close,quick,quickLoad,slots,capture,toggle,sound,edit,
            new String[]{"Config. jogo","Config. console","Config. geral",actualSpeed?"Velocidade":"Desempenho"},
            new String[]{"settings","chip","settings","flash"},new Runnable[]{game,console,general,speed},
            translation,keyboard,restart,exit);
    }
    private static String[] menuIcons(boolean muted){
        return new String[]{"play","save","folderopen","save","screen","eye",muted?"sound":"mute","game",
            "settings","chip","settings","flash","globe","key","restart","close"};
    }
    // The middle row carries engine-specific tools. Keep the frequent actions
    // in the same order even on a narrow screen or without PC features.
    public static void session(LinearLayout parent,boolean controlsVisible,boolean muted,
            Runnable close,Runnable quick,Runnable quickLoad,Runnable slots,
            Runnable capture,Runnable toggle,Runnable sound,Runnable edit,
            String[] names,String[] symbols,Runnable[] tools,
            Runnable translation,Runnable keyboard,Runnable restart,Runnable exit){
        // A runtime without translation/keyboard may fill both free cells
        // with its own tools. Never displace an existing action.
        int count=tools.length;
        if((count!=4&&count!=6)||names.length!=count||symbols.length!=count||
                (count==6&&(translation!=null||keyboard!=null)))throw new IllegalArgumentException("Ferramentas do jogo");
        String[] labels={"Continuar","Salvamento rápido","Carregar rápido","Salvar & Carregar",
            "Captura de tela",controlsVisible?"Ocultar controle":"Mostrar controle",muted?"Ativar som":"Silenciar","Editar controles",
            null,null,null,null,"Tradução","Teclado","Reiniciar","Sair"};
        String[] icons=menuIcons(muted);
        System.arraycopy(names,0,labels,8,count);
        System.arraycopy(symbols,0,icons,8,count);
        Runnable[] callbacks={close,quick,quickLoad,slots,capture,toggle,sound,edit,
            null,null,null,null,translation,keyboard,restart,exit};
        System.arraycopy(tools,0,callbacks,8,count);
        menuGrid(parent,labels,icons,callbacks,close);
    }
    public static android.app.AlertDialog.Builder gameDialog(Context c){return dialog(c);}
    public static void menuGrid(LinearLayout parent,String[] labels,String[] icons,Runnable[] callbacks,Runnable close){
        if(labels.length%4!=0||labels.length!=icons.length||labels.length!=callbacks.length)
            throw new IllegalArgumentException("Menu inconsistente");
        Context c=parent.getContext();
        parent.removeAllViews();parent.setOrientation(LinearLayout.VERTICAL);
        parent.setPadding(dp(c,6),dp(c,4),dp(c,6),dp(c,5));
        LinearLayout header=new LinearLayout(c);
        TextView title=text(c,"Menu do jogo",15,FG);title.setPadding(dp(c,6),0,0,0);
        header.addView(title,new LinearLayout.LayoutParams(0,-1,1));
        header.addView(action(c,"Fechar",close,false),new LinearLayout.LayoutParams(dp(c,88),-1));
        parent.addView(header,new LinearLayout.LayoutParams(-1,dp(c,36)));
        int width=c.getResources().getConfiguration().screenWidthDp;
        int columns=width<420||c.getResources().getConfiguration().fontScale>1.45f?2:4;
        boolean small=compact(c)&&columns==4;int n=0;
        while(n<labels.length){
            if(columns==2&&callbacks[n]==null&&callbacks[n+1]==null){n+=2;continue;}
            LinearLayout row=new LinearLayout(c);
            parent.addView(row,new LinearLayout.LayoutParams(-1,-2));
            for(int i=0;i<columns;i++,n++){
                // Unsupported actions occupy their grid position without a fake control.
                if(callbacks[n]==null){
                    row.addView(new Space(c),weight(c,small?49:64));
                    continue;
                }
                LinearLayout cell=new LinearLayout(c);cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER);cell.setBackground(press(c,n==0?0xff40361f:0xff282828,6,n==0?GOLD:0xff51472f));
                int iconSize=dp(c,small?18:23);
                cell.addView(icon(c,icons[n],GOLD),new LinearLayout.LayoutParams(iconSize,iconSize));
                TextView t=text(c,labels[n],12,FG);t.setGravity(Gravity.CENTER);t.setMaxLines(2);
                t.setIncludeFontPadding(false);
                t.setAutoSizeTextTypeUniformWithConfiguration(9,small?12:13,1,TypedValue.COMPLEX_UNIT_SP);
                cell.addView(t,new LinearLayout.LayoutParams(-1,dp(c,small?28:34)));
                cell.setContentDescription(labels[n]);cell.setFocusable(true);
                // Read the actionable cell once, not its decorative icon and label.
                cell.getChildAt(0).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                Runnable callback=callbacks[n];
                cell.setOnClickListener(v->callback.run());
                row.addView(cell,weight(c,small?49:64));
            }
        }
        if(parent.getParent() instanceof ScrollView)((ScrollView)parent.getParent()).scrollTo(0,0);
    }
    public interface Factory {View create(int number,boolean saving);}
    public static LinearLayout slots(Context c,boolean saving,Runnable save,Runnable load,Runnable back,Factory factory){
        return slots(c,saving,save,load,back,null,factory);
    }
    public static LinearLayout slots(Context c,boolean saving,Runnable save,Runnable load,Runnable back,Runnable imported,Factory factory){
        LinearLayout panel=new LinearLayout(c);panel.setOrientation(LinearLayout.VERTICAL);
        LinearLayout tabs=new LinearLayout(c);
        tabs.addView(action(c,"Salvar",save,saving),weight(c,38));
        tabs.addView(action(c,"Carregar",load,!saving),weight(c,38));
        if(imported!=null)tabs.addView(action(c,"Importar",imported,false),weight(c,38));
        tabs.addView(action(c,"Voltar",back,false),new LinearLayout.LayoutParams(dp(c,74),dp(c,38)));
        panel.addView(tabs,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout row=null;
        for(int id:SLOTS){
            if((id&1)==1||c.getResources().getConfiguration().screenWidthDp<360){
                row=new LinearLayout(c);panel.addView(row,new LinearLayout.LayoutParams(-1,-2));
            }
            row.addView(factory.create(id,saving),weight(c,compact(c)?53:70));
        }
        return panel;
    }
    public static LinearLayout card(ImageView image,int id,String name,String date,boolean occupied){
        Context c=image.getContext();
        boolean narrow=c.getResources().getConfiguration().screenWidthDp<500;
        LinearLayout info=new LinearLayout(c);info.setGravity(Gravity.CENTER_VERTICAL);
        int width=narrow?36:compact(c)?66:82;
        info.addView(image,new LinearLayout.LayoutParams(dp(c,width),dp(c,compact(c)?42:52)));
        LinearLayout labels=new LinearLayout(c);labels.setOrientation(LinearLayout.VERTICAL);
        labels.setPadding(dp(c,4),0,dp(c,2),0);
        String caption=id==7?"Slot rápido":"Slot "+id+(TextUtils.isEmpty(name)?"":" • "+name);
        TextView title=text(c,caption,narrow?11:12,GOLD);
        title.setSingleLine();title.setEllipsize(TextUtils.TruncateAt.END);
        TextView when=text(c,occupied?date:"Vazio",narrow?10:11,MUTED);
        when.setMaxLines(2);when.setIncludeFontPadding(false);
        labels.addView(title);labels.addView(when);
        info.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        info.setContentDescription(caption+", "+when.getText());
        return info;
    }
    public static View cell(LinearLayout info,int id,boolean occupied,Runnable extras){
        Context c=info.getContext();
        LinearLayout cell=new LinearLayout(c);cell.setGravity(Gravity.CENTER_VERTICAL);
        cell.setBackground(surface(c,PANEL,4,0xff655a44));cell.setPadding(dp(c,2),dp(c,2),dp(c,2),dp(c,2));
        cell.addView(info,new LinearLayout.LayoutParams(0,-1,1));
        View more=slotMore(c,id,extras);
        more.setEnabled(occupied);more.setFocusable(occupied);more.setAlpha(occupied?1f:.35f);
        cell.addView(more,new LinearLayout.LayoutParams(dp(c,34),-1));
        return cell;
    }
    public static void restart(Activity a,Runnable restart){
        showDialog(dialog(a).setTitle("Reiniciar o jogo?").setMessage("O progresso não salvo será perdido.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Reiniciar",(d,w)->restart.run()).create());
    }
    // Reuse the exact per-game marker read by both engines on startup.
    // No extraction, network access or rewriting of translation files.
    public static void translation(Activity a){
        String path=a.getIntent().getStringExtra("forja_translation_dir");
        try{
            if(path==null)throw new IOException();
            File dir=new File(path);
            if(!com.mxlfall.forjaemulador.ForjaDiagnostics116.translationDirectory(dir))throw new IOException();
            File flag=new File(dir,"enabled"),patch=new File(dir,"patch.json");
            if(!flag.equals(flag.getCanonicalFile())||!patch.equals(patch.getCanonicalFile()))throw new IOException();
            boolean enabled=flag.isFile();
            android.app.AlertDialog.Builder prompt=dialog(a).setTitle("Tradução").setNegativeButton("Fechar",null);
            if(!enabled&&!patch.isFile()){
                prompt.setMessage("Use a Central de tradução na biblioteca para preparar os textos deste jogo.").show();
                return;
            }
            prompt.setMessage((enabled?"Tradução ativada.":"Tradução desativada.")+" A mudança vale ao reabrir o jogo.")
                .setPositiveButton(enabled?"Desativar":"Ativar",(d,w)->{
                    try{
                        if(!flag.equals(flag.getCanonicalFile()))throw new IOException();
                        if(enabled)Files.deleteIfExists(flag.toPath());
                        else Files.write(flag.toPath(),new byte[]{'p','t','-','B','R'},StandardOpenOption.CREATE_NEW);
                        Toast.makeText(a,"Reabra o jogo para aplicar.",Toast.LENGTH_SHORT).show();
                    }catch(IOException ex){Toast.makeText(a,"Não foi possível alterar a tradução.",Toast.LENGTH_SHORT).show();}
                }).show();
        }catch(IOException ex){Toast.makeText(a,"Tradução indisponível nesta sessão.",Toast.LENGTH_SHORT).show();}
    }
}
