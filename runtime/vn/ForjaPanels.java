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
        if(labels.length!=keys.length)throw new IllegalArgumentException("Menu inconsistente");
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
                return row;
            }
        };
    }
    private static LinearLayout.LayoutParams weight(Context c,int h){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(c,h),1);
        int gap=dp(c,2);p.setMargins(gap,gap,gap,gap);return p;
    }
    private static String[] menuIcons(boolean muted){
        return new String[]{"play","save","folderopen","globe","screen","eye","key","flash",
            "settings","chip","settings",muted?"sound":"mute","restart","close","",""};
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
        String[] icons=menuIcons(muted);
        // Preserve the approved 4-by-4 menu positions across all engines.
        // Quick load is in the Load tab; layout editing is in game controls settings.
        String[] labels={"Continuar","Salvamento rápido","Salvar & Carregar","Tradução",
            "Captura de tela",controlsVisible?"Ocultar controle":"Mostrar controle","Teclado",actualSpeed?"Velocidade":"Desempenho",
            "Config. jogo","Config. console","Config. geral",muted?"Ativar som":"Silenciar",
            "Reiniciar","Sair","",""};
        Runnable[] callbacks={close,quick,slots,translation,capture,toggle,keyboard,speed,game,console,general,sound,restart,exit,null,null};
        // Keep the common positions. Restore both native shortcuts in the free cells.
        if(translation==null&&keyboard==null){
            labels[14]="Carregar rápido";icons[14]="folderopen";callbacks[14]=quickLoad;
            labels[15]="Editar controles";icons[15]="settings";callbacks[15]=edit;
        }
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
        boolean small=compact(c);int n=0;
        while(n<labels.length){
            LinearLayout row=new LinearLayout(c);
            parent.addView(row,new LinearLayout.LayoutParams(-1,-2));
            for(int i=0;i<4;i++,n++){
                // Unsupported actions occupy their grid position without a fake control.
                if(callbacks[n]==null){
                    row.addView(new Space(c),weight(c,small?49:64));
                    continue;
                }
                LinearLayout cell=new LinearLayout(c);cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER);cell.setBackground(press(c,0xff2b2b2b,5,0xff766340));
                int iconSize=dp(c,small?18:23);
                cell.addView(icon(c,icons[n],FG),new LinearLayout.LayoutParams(iconSize,iconSize));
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
        if(imported!=null)tabs.addView(action(c,"Importados",imported,false),weight(c,38));
        tabs.addView(action(c,"Voltar",back,false),new LinearLayout.LayoutParams(dp(c,74),dp(c,38)));
        panel.addView(tabs,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout row=null;
        for(int id:SLOTS){
            if((id&1)==1){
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
