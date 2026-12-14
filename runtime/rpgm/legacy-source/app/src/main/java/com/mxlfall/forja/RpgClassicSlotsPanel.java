package com.mxlfall.forja;

import android.app.Activity;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

/** Side drawer for conventional save copies. No loading into a running RGSS VM. */
public final class RpgClassicSlotsPanel {
    private final Activity host;private final LinearLayout drawer;private final ViewGroup overlay;private final Runnable back;
    private final RpgClassicSlots model;
    private boolean closed=false,busy=false;private String mode="save",initialAction="";
    private RpgClassicSlots.Slot[] slots;
    private ForjaCompactKeyboard keyboard;
    private interface Work{String run()throws Exception;}
    private RpgClassicSlotsPanel(Activity h,LinearLayout d,ViewGroup o,File active,File root,int v,Runnable back,String action)throws IOException{
        host=h;drawer=d;overlay=o;this.back=back;initialAction=action;model=new RpgClassicSlots(active,root,v);refresh();
    }
    public static Runnable open(Activity h,LinearLayout d,ViewGroup o,File active,File root,int v,Runnable back)throws IOException{
        return open(h,d,o,active,root,v,back,"");
    }
    public static Runnable open(Activity h,LinearLayout d,ViewGroup o,File active,File root,int v,Runnable back,String action)throws IOException{
        if(!"".equals(action)&&!"quick_save".equals(action)&&!"quick_load".equals(action))throw new IOException("Ação inválida.");
        RpgClassicSlotsPanel p=new RpgClassicSlotsPanel(h,d,o,active,root,v,back,action);return p::close;
    }
    private int dp(float x){return Math.round(x*host.getResources().getDisplayMetrics().density);}
    private Button button(String text,Runnable action){
        return ForjaVisual.menuButton(host,text,true,()->{if(!busy&&!closed)action.run();});
    }
    private void item(String text,Runnable action){drawer.addView(button(text,action),new LinearLayout.LayoutParams(-1,-2));}
    private void note(String text){TextView t=new TextView(host);t.setText(text);t.setTextColor(0xffd7b66d);t.setTextSize(12);t.setPadding(dp(4),dp(5),dp(4),dp(5));drawer.addView(t);}
    private void closeKeyboard(){if(keyboard!=null){ForjaCompactKeyboard k=keyboard;keyboard=null;k.dismiss();}}
    private void close(){closed=true;closeKeyboard();}
    private void task(Work work){
        if(busy||closed)return;
        busy=true;closeKeyboard();drawer.removeAllViews();note("Verificando saves...");
        new Thread(()->{
            String message;RpgClassicSlots.Slot[] updated=null;
            try{message=work.run();updated=model.list();}
            catch(Exception e){message=e.getMessage()==null?"Falha na operação.":e.getMessage();}
            final String result=message;final RpgClassicSlots.Slot[] list=updated;
            host.runOnUiThread(()->{
                if(closed||host.isFinishing()||host.isDestroyed())return;
                busy=false;if(list!=null)slots=list;
                if(result==null){
                    String action=initialAction;initialAction="";
                    if(!action.isEmpty()&&slots!=null){
                        RpgClassicSlots.Slot quick=slots[RpgClassicSlots.QUICK-1];
                        if("quick_save".equals(action)){saveWithPreview(quick);return;}
                        mode="load";
                        if(quick.occupied()){confirm("load",quick);return;}
                        drawer.removeAllViews();note("Slot rápido vazio.");item("Voltar aos slots",this::render);item("Fechar",back);return;
                    }
                    render();return;
                }
                initialAction="";
                drawer.removeAllViews();note(result);item("Voltar",()->refresh());item("Fechar",back);
            });
        },"forja-rgss-slots").start();
    }
    private void refresh(){task(()->null);}
    private String label(RpgClassicSlots.Slot s){
        return (s.number==RpgClassicSlots.QUICK?"Slot rápido":String.format(Locale.ROOT,"Slot %02d",s.number))+(s.name.isEmpty()?"":" • "+s.name)+"\n"+
            (s.occupied()?new java.text.SimpleDateFormat("dd/MM/yy HH:mm",Locale.ROOT).format(new Date(s.time)):"Vazio");
    }
    private void render(){
        drawer.removeAllViews();note("Cópias de saves RGSS");
        note("Salve primeiro pelo menu do jogo. A miniatura mostra a cena atual; a cópia contém os saves já gravados.");
        if(slots!=null){
            drawer.addView(ForjaVisual.slotPanels(host,"Recuperar",(number,saving)->{
                RpgClassicSlots.Slot s=slots[number-1];
                LinearLayout cell=new LinearLayout(host);cell.setOrientation(LinearLayout.VERTICAL);ForjaVisual.styleSlotCell(cell);
                ImageView preview=new ImageView(host);ForjaVisual.slotThumb(preview);
                try{File file=model.preview(s);if(file!=null){android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();bounds.inJustDecodeBounds=true;android.graphics.BitmapFactory.decodeFile(file.getPath(),bounds);if(bounds.outWidth>0&&bounds.outHeight>0&&bounds.outWidth<=320&&bounds.outHeight<=240)preview.setImageBitmap(android.graphics.BitmapFactory.decodeFile(file.getPath()));}}catch(Exception ignored){}
                cell.addView(preview,new LinearLayout.LayoutParams(-1,ForjaVisual.slotThumbHeight(host)));
                TextView action=ForjaVisual.text(host,label(s),12,ForjaVisual.FG);action.setPadding(dp(3),dp(3),dp(3),dp(3));action.setMinHeight(dp(36));action.setEnabled(saving||s.occupied());action.setAlpha(action.isEnabled()?1f:.45f);action.setContentDescription((saving?"Salvar cópia ":"Recuperar cópia ")+label(s));
                if(action.isEnabled()){Runnable perform=()->{if(busy||closed)return;if(saving){if(s.number==RpgClassicSlots.QUICK||!s.occupied())saveWithPreview(s);else confirm("save",s);}else if(s.occupied())confirm("load",s);};action.setFocusable(true);action.setOnClickListener(v->perform.run());preview.setOnClickListener(v->perform.run());}
                cell.addView(action,new LinearLayout.LayoutParams(-1,-2));
                if(!saving&&s.occupied())cell.addView(ForjaVisual.slotMore(host,s.number,()->{if(!busy&&!closed)extras(s);}),new LinearLayout.LayoutParams(-1,dp(24)));else cell.addView(new View(host),new LinearLayout.LayoutParams(-1,dp(24)));
                return cell;
            }),new LinearLayout.LayoutParams(-1,-2));
        }
        item("Voltar ao Forja",back);
    }
    private void confirm(String action,RpgClassicSlots.Slot s){
        drawer.removeAllViews();note(label(s));note(action.equals("load")?"Criar uma recuperação separada? Seus saves principais serão preservados.":action.equals("delete")?"Excluir esta cópia do slot? Saves ativos serão preservados.":"Substituir esta cópia pelos saves já gravados no jogo?");
        item("Confirmar",()->{
            if(action.equals("save")){saveWithPreview(s);return;}
            task(()->{
            if(action.equals("delete")){model.delete(s.number,s.revision);return "Slot removido. Saves ativos preservados.";}
            model.recover(s.number,s.revision);
            return "Recuperação pronta. Saia do jogo e escolha Abrir recuperação RGSS nas opções da biblioteca. Carregue o save pelo menu original do jogo.";
        });});
        item("Cancelar",()->render());
    }
    private SurfaceView surface(View v){
        if(v instanceof SurfaceView)return (SurfaceView)v;
        if(v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;for(int i=0;i<group.getChildCount();i++){SurfaceView found=surface(group.getChildAt(i));if(found!=null)return found;}}
        return null;
    }
    private void saveWithPreview(RpgClassicSlots.Slot s){
        if(closed||busy)return;
        busy=true;
        SurfaceView game=surface(host.findViewById(android.R.id.content));
        if(android.os.Build.VERSION.SDK_INT<24||game==null||game.getWidth()<1||game.getHeight()<1){finishPreview(s,null);return;}
        float scale=Math.min(160f/game.getWidth(),120f/game.getHeight());
        android.graphics.Bitmap bitmap=null;
        try{
            bitmap=android.graphics.Bitmap.createBitmap(Math.max(1,Math.round(game.getWidth()*scale)),Math.max(1,Math.round(game.getHeight()*scale)),android.graphics.Bitmap.Config.ARGB_8888);
            final android.graphics.Bitmap image=bitmap;
            PixelCopy.request(game,image,result->{
                byte[] png=null;
                try{if(result==PixelCopy.SUCCESS){ByteArrayOutputStream out=new ByteArrayOutputStream();if(image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out))png=out.toByteArray();}}
                catch(Exception ignored){}finally{image.recycle();}
                finishPreview(s,png);
            },new android.os.Handler(android.os.Looper.getMainLooper()));
        }catch(Exception ex){if(bitmap!=null)bitmap.recycle();finishPreview(s,null);}
    }
    private void finishPreview(RpgClassicSlots.Slot s,byte[] png){
        busy=false;if(closed||host.isFinishing()||host.isDestroyed())return;
        task(()->{
            if(s.number==RpgClassicSlots.QUICK)model.saveQuick(png);else model.save(s.number,s.revision,png);
            return png==null?"Cópia verificada. Miniatura indisponível.":"Cópia verificada criada.";
        });
    }
    private void extras(RpgClassicSlots.Slot s){
        drawer.removeAllViews();note(label(s));if(s.number!=RpgClassicSlots.QUICK)item("Renomear",()->rename(s));item("Excluir",()->confirm("delete",s));item("Voltar",()->render());
    }
    private void rename(RpgClassicSlots.Slot s){
        drawer.removeAllViews();StringBuilder name=new StringBuilder(s.name);
        TextView preview=new TextView(host);preview.setTextColor(0xffd7b66d);preview.setText(name.toString());drawer.addView(preview);
        Runnable save=()->task(()->{model.rename(s.number,s.revision,name.toString());return null;});
        item("Salvar nome",save);item("Cancelar",()->{closeKeyboard();render();});
        closeKeyboard();keyboard=new ForjaCompactKeyboard(host,overlay,k->{
            if(k.equals("\n")){save.run();return;}
            if(k.equals("\b")){if(name.length()>0)name.deleteCharAt(name.length()-1);}
            else if(name.length()<48)name.append(k);preview.setText(name.toString());
        },()->keyboard=null);
    }
}
