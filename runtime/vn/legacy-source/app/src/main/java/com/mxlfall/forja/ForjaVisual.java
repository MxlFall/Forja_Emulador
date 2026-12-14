package com.mxlfall.forja;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared native visual primitives from Hatchable V29/V30, not a WebView.
 * No engine calls, persistence or input routing in this class. */
public final class ForjaVisual {
    public static final int BG=0xff111111,BAR=0xff171717,PANEL=0xff232323,GOLD=0xffd4b66c,FG=0xffeeeae1,MUTED=0xffbcb9b1;
    private ForjaVisual(){}
    public static int dp(Context c,float n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
    public static TextView text(Context c,String s,int sp,int color){
        TextView t=new TextView(c);t.setText(s);t.setTextSize(sp);t.setTextColor(color);t.setGravity(Gravity.CENTER_VERTICAL);return t;
    }
    public static GradientDrawable surface(Context c,int color,int radius,int border){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(c,radius));if(border!=0)d.setStroke(dp(c,1),border);return d;
    }
    public static Drawable press(Context c,int color,int radius,int border){
        return new RippleDrawable(ColorStateList.valueOf(0x22d4b66c),surface(c,color,radius,border),null);
    }
    public static ImageView icon(Context c,String key,int color){
        ImageView i=new ImageView(c);int res=c.getResources().getIdentifier("forja_ui_"+key,"drawable",c.getPackageName());
        if(res!=0)i.setImageResource(res);else i.setImageResource(android.R.drawable.ic_menu_help);
        i.setColorFilter(color);i.setScaleType(ImageView.ScaleType.FIT_CENTER);i.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return i;
    }
    public static String rowIcon(String label){
        String s=label.toLowerCase(java.util.Locale.ROOT);
        if(s.contains("teclado")||s.contains("mapear"))return "key";
        if(s.contains("galeria")||s.contains("aparência"))return "grid";
        if(s.contains("selecionar arquivo")||s.contains("buscar na pasta"))return "folder";
        if(s.contains("copiar"))return "download";
        if(s.contains("mover"))return "folderopen";
        if(s.contains("controle")||s.contains("perfil")||s.contains("combo")||s.contains("joystick"))return "game";
        if(s.contains("tradu")||s.contains("idioma"))return "globe";
        if(s.contains("arquivo")||s.contains("pasta"))return "folder";
        if(s.contains("salv")||s.contains("slot"))return "save";
        if(s.contains("vídeo")||s.contains("visualiza")||s.contains("tela"))return "screen";
        if(s.contains("orden"))return "sort";
        if(s.contains("filtro")||s.contains("filtrar"))return "filter";
        if(s.contains("excluir")||s.contains("remover"))return "trash";
        if(s.contains("export"))return "upload";
        if(s.contains("import"))return "download";
        if(s.contains("adicionar")||s.contains("criar"))return "add";
        if(s.contains("motor")||s.contains("console"))return "chip";
        if(s.contains("sobre")||s.contains("diagnóstico"))return "info";
        if(s.contains("desempenho")||s.contains("velocidade"))return "flash";
        return "settings";
    }
    /** A shared dialog presentation usable inside the separately staged Ren'Py module.
     * Retains Android's list, button, cancellation and IME behavior. */
    static android.app.AlertDialog.Builder dialog(Context c){
        return new android.app.AlertDialog.Builder(c,android.R.style.Theme_Material_Dialog_Alert){
            @Override public android.app.AlertDialog show(){android.app.AlertDialog d=create();showDialog(d);return d;}
            @Override public android.app.AlertDialog.Builder setTitle(CharSequence name){
                TextView title=text(getContext(),name==null?"":name.toString(),compact(getContext())?15:20,FG);
                title.setPadding(dp(getContext(),16),dp(getContext(),12),dp(getContext(),16),dp(getContext(),8));title.setMaxLines(3);
                return setCustomTitle(title);
            }
        };
    }
    static void showDialog(android.app.AlertDialog d){
        d.show();Context c=d.getContext();android.view.Window w=d.getWindow();
        if(w!=null){w.setBackgroundDrawable(surface(c,0xff2c2c2c,3,0xff554b35));w.setLayout(Math.max(1,Math.min(dp(c,520),(int)(c.getResources().getDisplayMetrics().widthPixels*.92f))),-2);w.setDimAmount(.56f);}
        for(int id:new int[]{android.content.DialogInterface.BUTTON_POSITIVE,android.content.DialogInterface.BUTTON_NEGATIVE,android.content.DialogInterface.BUTTON_NEUTRAL}){
            android.widget.Button button=d.getButton(id);if(button!=null){button.setTextColor(GOLD);button.setTextSize(compact(c)?12:14);}
        }
    }
    public static boolean compact(Context c){
        android.content.res.Configuration config=c.getResources().getConfiguration();
        return config.screenWidthDp>config.screenHeightDp&&config.screenHeightDp<=600;
    }
    public static int menuColumns(Context c){return compact(c)?4:3;}
    public static int menuWidth(Context c,int available,boolean home){return Math.max(1,Math.min(dp(c,home?520:640),(int)(available*.92f)));}
    public static int menuHeight(Context c,int available,boolean home){return Math.max(1,Math.min((int)(available*.95f),dp(c,home?(compact(c)?190:390):640)));}
    public static View modalShade(Context c){
        View shade=new View(c);shade.setBackgroundColor(0x99000000);shade.setClickable(true);shade.setOnClickListener(v->{});shade.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);shade.setVisibility(View.GONE);return shade;
    }
    // Raise only when opening: a subsequently opened floating keyboard must stay above the panel.
    public static void showModal(View shade,View panel,boolean show){
        if(shade==null||panel==null)return;
        boolean opening=show&&shade.getVisibility()!=View.VISIBLE;
        shade.setVisibility(show?View.VISIBLE:View.GONE);
        if(opening){shade.bringToFront();panel.bringToFront();}
    }
    public static android.widget.Button menuButton(Context c,String label,boolean enabled,Runnable action){
        android.widget.Button b=new android.widget.Button(c);b.setText(label);b.setAllCaps(false);b.setTextSize(compact(c)?13:15);b.setTextColor(enabled?FG:0xff777777);b.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);b.setPadding(dp(c,12),dp(c,4),dp(c,12),dp(c,4));b.setMinHeight(dp(c,compact(c)?36:48));b.setMinimumHeight(dp(c,compact(c)?36:48));b.setBackground(press(c,0xff2c2c2c,0,0));b.setEnabled(enabled);
        String key=label.equals("Voltar")||label.startsWith("Voltar ")? "back":label.equals("Cancelar")||label.equals("Fechar")?"close":label.equals("Confirmar")||label.startsWith("Salvar")?"save":rowIcon(label);
        int id=c.getResources().getIdentifier("forja_ui_"+key,"drawable",c.getPackageName());if(id!=0){Drawable d=c.getDrawable(id);if(d!=null){d=d.mutate();d.setTint(GOLD);d.setBounds(0,0,dp(c,18),dp(c,18));b.setCompoundDrawables(d,null,null,null);b.setCompoundDrawablePadding(dp(c,10));}}
        b.setOnClickListener(v->{if(enabled)action.run();});return b;
    }
    /** Compact movable editor controls; the engine still owns every layout mutation. */
    static void editorSurface(LinearLayout bar){
        Context c=bar.getContext();bar.setBackground(surface(c,0xf2171717,7,0xff75623b));bar.setPadding(dp(c,5),dp(c,4),dp(c,5),dp(c,4));bar.setClickable(true);
    }
    static LinearLayout editorHeading(LinearLayout bar,TextView title){
        Context c=bar.getContext();LinearLayout heading=new LinearLayout(c);heading.setGravity(Gravity.CENTER_VERTICAL);title.setTextColor(FG);title.setTextSize(compact(c)?11:12);title.setSingleLine();title.setEllipsize(android.text.TextUtils.TruncateAt.END);title.setMinHeight(dp(c,26));heading.addView(title,new LinearLayout.LayoutParams(0,-2,1));bar.addView(heading,new LinearLayout.LayoutParams(-1,-2));return heading;
    }
    static void editorCollapse(LinearLayout heading,LinearLayout sliders,LinearLayout actions,ViewGroup parent,LinearLayout bar){
        Context c=bar.getContext();TextView toggle=text(c,"⌄",19,GOLD);toggle.setGravity(Gravity.CENTER);toggle.setContentDescription("Recolher ajustes");heading.addView(toggle,new LinearLayout.LayoutParams(dp(c,32),dp(c,30)));toggle.setOnClickListener(v->{boolean expanded=sliders.getVisibility()==View.VISIBLE;sliders.setVisibility(expanded?View.GONE:View.VISIBLE);actions.setVisibility(expanded?View.GONE:View.VISIBLE);toggle.setText(expanded?"›":"⌄");toggle.setContentDescription(expanded?"Expandir ajustes":"Recolher ajustes");bar.post(()->{bar.setX(Math.max(0,Math.min(bar.getX(),parent.getWidth()-bar.getWidth())));bar.setY(Math.max(0,Math.min(bar.getY(),parent.getHeight()-bar.getHeight())));});});
    }
    static android.widget.Button editorAction(Context c,String name,Runnable action){
        android.widget.Button b=new android.widget.Button(c);b.setText(name);b.setAllCaps(false);b.setTextSize(compact(c)?10:12);b.setTextColor("Salvar".equals(name)?GOLD:FG);b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(dp(c,2),0,dp(c,2),0);b.setBackground(press(c,0xff292929,4,0xff655a44));b.setOnClickListener(v->action.run());return b;
    }
    static int editorWidth(Context c){return Math.min(dp(c,compact(c)?252:310),Math.max(1,c.getResources().getDisplayMetrics().widthPixels-dp(c,10)));}
    public interface SlotCellFactory {View create(int number,boolean saving);}
    /** Always two panes; on wider screens the six regular slots form three pairs inside each pane.
     * The factory owns all save operations, revision checks and thumbnail data. */
    public static LinearLayout slotPanels(Context c,String loadLabel,SlotCellFactory factory){
        LinearLayout panels=new LinearLayout(c);panels.setOrientation(LinearLayout.HORIZONTAL);panels.setGravity(Gravity.TOP);
        boolean paired=c.getResources().getConfiguration().screenWidthDp>=540;
        int gap=dp(c,compact(c)?2:4);
        for(boolean saving:new boolean[]{true,false}){
            LinearLayout pane=new LinearLayout(c);pane.setOrientation(LinearLayout.VERTICAL);pane.setPadding(gap,0,gap,0);
            TextView title=text(c,saving?"Salvar":loadLabel,compact(c)?12:14,GOLD);title.setGravity(Gravity.CENTER);title.setTypeface(null,Typeface.BOLD);title.setPadding(0,dp(c,compact(c)?5:10),0,dp(c,compact(c)?5:10));title.setBackgroundColor(BAR);pane.addView(title,new LinearLayout.LayoutParams(-1,-2));
            LinearLayout pair=null;
            for(int number:new int[]{7,1,2,3,4,5,6}){
                if(number==7||!paired||number%2==1){pair=new LinearLayout(c);pair.setGravity(Gravity.TOP);pane.addView(pair,new LinearLayout.LayoutParams(-1,-2));}
                View cell=factory.create(number,saving);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(gap,gap,gap,gap);pair.addView(cell,lp);
            }
            panels.addView(pane,new LinearLayout.LayoutParams(0,-2,1));
        }
        return panels;
    }
    public static void styleSlotCell(LinearLayout cell){
        Context c=cell.getContext();cell.setBackground(surface(c,0xff232323,4,0xff655a44));cell.setPadding(dp(c,compact(c)?4:6),dp(c,compact(c)?4:6),dp(c,compact(c)?4:6),dp(c,compact(c)?4:6));
    }
    public static int slotThumbHeight(Context c){return dp(c,compact(c)?44:64);}
    public static void slotThumb(android.widget.ImageView image){
        Context c=image.getContext();image.setBackground(surface(c,0xff171717,3,0));image.setClipToOutline(true);
        image.setImageResource(c.getResources().getIdentifier("forja_ui_screen","drawable",c.getPackageName()));
        image.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    public static View slotMore(Context c,int number,Runnable action){
        android.widget.FrameLayout frame=new android.widget.FrameLayout(c);frame.setBackground(press(c,0xff2c2c2c,3,0));frame.setContentDescription("Opções do slot "+number);frame.setFocusable(true);frame.setOnClickListener(v->action.run());frame.addView(icon(c,"more",GOLD),new android.widget.FrameLayout.LayoutParams(dp(c,18),dp(c,18),Gravity.CENTER));return frame;
    }
    public static void gameMenu(LinearLayout parent,String[] labels,String[] icons,Runnable[] actions,Runnable close){
        Context c=parent.getContext();parent.removeAllViews();parent.setGravity(Gravity.TOP);boolean shortScreen=compact(c);parent.setPadding(dp(c,shortScreen?6:12),dp(c,shortScreen?4:8),dp(c,shortScreen?6:12),dp(c,shortScreen?4:8));
        TextView title=text(c,"Menu do jogo",shortScreen?15:20,FG);title.setTypeface(null,Typeface.NORMAL);title.setPadding(dp(c,4),dp(c,shortScreen?2:6),0,dp(c,shortScreen?5:12));parent.addView(title,new LinearLayout.LayoutParams(-1,-2));
        int cols=menuColumns(c);
        LinearLayout row=null;
        for(int n=0;n<labels.length;n++){
            if(n%cols==0){row=new LinearLayout(c);row.setGravity(Gravity.CENTER_VERTICAL);parent.addView(row,new LinearLayout.LayoutParams(-1,-2));}
            final Runnable action=actions[n];LinearLayout cell=new LinearLayout(c);cell.setOrientation(LinearLayout.VERTICAL);cell.setGravity(Gravity.CENTER);cell.setPadding(dp(c,3),dp(c,shortScreen?1:4),dp(c,3),dp(c,shortScreen?1:4));
            cell.setBackground(press(c,0xff2b2b2b,5,0xff766340));cell.setEnabled(action!=null);
            cell.addView(icon(c,icons[n],action==null?0xff777777:FG),new LinearLayout.LayoutParams(dp(c,shortScreen?18:29),dp(c,shortScreen?18:29)));
            TextView t=text(c,labels[n],shortScreen?10:11,action==null?0xff777777:FG);t.setGravity(Gravity.CENTER);t.setMaxLines(2);cell.addView(t,new LinearLayout.LayoutParams(-1,-2));
            cell.setContentDescription(labels[n]+(action==null?" — indisponível":""));if(action!=null){cell.setFocusable(true);cell.setOnClickListener(v->action.run());}
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(c,shortScreen?42:72),1);int gap=dp(c,shortScreen?2:3);lp.setMargins(gap,gap,gap,gap);row.addView(cell,lp);
        }
        if(row!=null)for(int n=labels.length%cols;n>0&&n<cols;n++){row.addView(new View(c),new LinearLayout.LayoutParams(0,1,1));}
        TextView end=text(c,"FECHAR",14,GOLD);end.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);end.setPadding(dp(c,10),0,dp(c,8),0);end.setFocusable(true);end.setOnClickListener(v->close.run());parent.addView(end,new LinearLayout.LayoutParams(-1,dp(c,shortScreen?30:40)));
    }
    public static final String[] MENU_LABELS={"Continuar","Salvar / Carregar","Reiniciar","Ocultar","Captura","Velocidade","Config. do jogo","Config. do console","Config. gerais","Teclado","Tradução","Sair"};
    public static final String[] MENU_ICONS={"play","save","restart","eye","screen","flash","settings","chip","settings","key","globe","close"};
}
