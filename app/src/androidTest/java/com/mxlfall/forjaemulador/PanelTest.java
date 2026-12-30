package com.mxlfall.forjaemulador;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import static com.mxlfall.forjaemulador.Block7Instrumentation.check;

/** Exercise the actual staged runtime views without opening a user's game. */
final class PanelTest {
    private static Object call(Object target,String method,Object... args)throws Exception{
        for(Method m:target.getClass().getDeclaredMethods()){
            if(m.getName().equals(method)&&m.getParameterTypes().length==args.length){
                m.setAccessible(true);return m.invoke(target,args);
            }
        }
        throw new NoSuchMethodException(method);
    }
    private static void place(ViewGroup layout,int width){
        // Detached instrumentation views have no ViewRoot to service requestLayout.
        layout.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(width/2,View.MeasureSpec.EXACTLY));
        layout.layout(0,0,width,width/2);
    }
    private static void drag(ViewGroup layout,View button,int targetX,int width){
        long start=android.os.SystemClock.uptimeMillis();
        float x=button.getLeft()+button.getWidth()/2f,y=button.getTop()+button.getHeight()/2f;
        for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_MOVE,MotionEvent.ACTION_UP}){
            MotionEvent e=MotionEvent.obtain(start,android.os.SystemClock.uptimeMillis(),action,
                action==MotionEvent.ACTION_DOWN?x:targetX,y,0);
            try{check(layout.dispatchTouchEvent(e),"Editor missed touch "+action);}
            finally{e.recycle();}
            if(action==MotionEvent.ACTION_MOVE)place(layout,width);
        }
    }
    @SuppressWarnings("unchecked")
    private static void editor(Context c)throws Exception{
        Class<?> type=c.getClassLoader().loadClass("com.mxlfall.forja.ForjaControlLayout");
        Constructor<?> ctor=type.getDeclaredConstructor(Context.class,android.content.SharedPreferences.class);
        ctor.setAccessible(true);
        ViewGroup layout=(ViewGroup)ctor.newInstance(c,null);
        View a=new View(c),b=new View(c);
        call(layout,"add","left","A",a,36,36,false,10,10);
        call(layout,"add","right","B",b,36,36,false,70,10);
        call(layout,"begin",(Object)null);
        int width=Math.round(c.getResources().getDisplayMetrics().density*640);
        place(layout,width);
        int spacing=b.getLeft()-a.getLeft();
        check(spacing>0&&a.getWidth()>0&&b.getWidth()>0,"Invalid initial control geometry");
        Field items=type.getDeclaredField("items"),selection=type.getDeclaredField("selection");
        items.setAccessible(true);selection.setAccessible(true);
        ((Set<Object>)selection.get(layout)).add(((Map<?,?>)items.get(layout)).get(b));
        call(layout,"adjust",2,0,true);call(layout,"adjust",3,-10,true);place(layout,width);
        check((int)call(layout,"numberAt",2)==0&&(int)call(layout,"numberAt",3)==-10,"Center and negative coordinate");
        check(b.getLeft()-a.getLeft()==spacing,"Numerical group movement");
        call(layout,"adjust",2,1,true);place(layout,width);
        check((int)call(layout,"numberAt",2)==1,"One pixel step");
        call(layout,"adjust",0,101,true);call(layout,"adjust",1,49,true);
        check((int)call(layout,"numberAt",0)==101&&(int)call(layout,"numberAt",1)==49,"Exact percentages");
        call(layout,"adjust",0,100,true);call(layout,"adjust",1,100,true);place(layout,width);
        drag(layout,a,width-1,width);
        check(b.getRight()==width&&a.getLeft()>0&&spacing==b.getLeft()-a.getLeft(),
            "Right edge: "+a.getLeft()+" "+b.getLeft()+" "+b.getRight()+" expected "+spacing+" and "+width);
        drag(layout,b,0,width);
        check(a.getLeft()==0&&spacing==b.getLeft()-a.getLeft(),
            "Left edge: "+a.getLeft()+" "+b.getLeft()+" expected "+spacing);
        call(layout,"sliderStart");call(layout,"opacity",60);
        check(a.getAlpha()==.6f&&b.getAlpha()==.6f,"Group opacity");
        call(layout,"history",true);check(b.getAlpha()==1f,"Undo");
        call(layout,"history",false);check(a.getAlpha()==.6f,"Redo");
        call(layout,"finish",false);
        check(a.getAlpha()==1f&&b.getAlpha()==1f&&"-1.0".equals(((Map<?,?>)call(layout,"snapshot")).get("layout.v1.left.x")),"Cancel editor");
    }
    static void render(View panel,int width,String key)throws Exception{
        render(panel,width,key,300);
    }
    static void render(View panel,int width,String key,int limit)throws Exception{
        float scale=panel.getResources().getDisplayMetrics().density;
        panel.measure(View.MeasureSpec.makeMeasureSpec(Math.round(width*scale),View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        int w=panel.getMeasuredWidth(),h=panel.getMeasuredHeight();
        check(h>0&&h<=limit*scale,"Panel exceeds available height: "+h/scale);
        panel.layout(0,0,w,h);
        Bitmap bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(0xff222222);
        panel.draw(new Canvas(bitmap));
        try(FileOutputStream file=panel.getContext().openFileOutput("forja-panel-"+key+".png",Context.MODE_PRIVATE)){
            check(bitmap.compress(Bitmap.CompressFormat.PNG,100,file),"Missing render");
        }finally{bitmap.recycle();}
    }
    static void run(Context context)throws Exception{
        Configuration config=new Configuration(context.getResources().getConfiguration());
        config.orientation=Configuration.ORIENTATION_LANDSCAPE;
        config.screenWidthDp=640;config.screenHeightDp=320;
        Context c=new ContextThemeWrapper(context.createConfigurationContext(config),android.R.style.Theme_Material);
        editor(c);
        Class<?> panels=context.getClassLoader().loadClass("com.mxlfall.forja.ForjaPanels");
        LinearLayout menu=new LinearLayout(c);
        Object[] args=new Object[19];args[0]=menu;args[1]=true;args[2]=false;
        int[] clicked={-1};
        for(int i=0;i<16;i++){int id=i;args[i+3]=(Runnable)()->clicked[0]=id;}
        for(Method method:panels.getMethods())if(method.getName().equals("menu")&&method.getParameterCount()==args.length)method.invoke(null,args);
        check(menu.getChildCount()==5,"Missing header or row");
        render(menu,540,"menu");
        ViewGroup header=(ViewGroup)menu.getChildAt(0);
        for(int i=0;i<2;i++){
            TextView label=(TextView)header.getChildAt(i);
            check(label.getText().toString().equals(i==0?"Menu do jogo":"Fechar") &&
                label.getLayout().getHeight()<=label.getHeight() && label.getRight()<=header.getWidth(),"Clipped menu header");
        }
        header.getChildAt(1).performClick();check(clicked[0]==0,"Close action");
        String[] labels={"Continuar","Salvamento rápido","Carregar rápido","Salvar & Carregar",
            "Captura de tela","Ocultar controle","Silenciar","Editar controles","Config. jogo","Config. console",
            "Config. geral","Velocidade","Tradução","Teclado","Reiniciar","Sair"};
        int[] actions={0,1,6,2,4,3,11,7,8,9,10,5,12,13,14,15};
        int row=1,n=0;
        while(row<=4){
            ViewGroup group=(ViewGroup)menu.getChildAt(row++);
            check(group.getChildCount()==4,"Wrong menu row");
            check(group.getChildAt(0).getWidth()==((ViewGroup)menu.getChildAt(1)).getChildAt(0).getWidth(),"Column alignment");
            for(int i=0;i<4;i++,n++){
                View item=group.getChildAt(i);clicked[0]=-1;item.performClick();
                if(actions[n]<0)check(item instanceof Space&&clicked[0]==-1,"Empty cell became an action");
                else check(clicked[0]==actions[n]&&labels[n].equals(item.getContentDescription()),"Menu action "+n);
            }
        }
        Configuration portrait=new Configuration(config);
        portrait.orientation=Configuration.ORIENTATION_PORTRAIT;
        portrait.screenWidthDp=320;portrait.screenHeightDp=640;
        LinearLayout narrow=new LinearLayout(new ContextThemeWrapper(context.createConfigurationContext(portrait),android.R.style.Theme_Material));
        Object[] argsPortrait=args.clone();argsPortrait[0]=narrow;
        for(Method method:panels.getMethods())if(method.getName().equals("menu")&&method.getParameterCount()==argsPortrait.length)
            method.invoke(null,argsPortrait);
        check(narrow.getChildCount()==9,"Portrait must use eight rows of two actions");
        render(narrow,300,"menu-portrait",640);
        for(int i=0;i<labels.length;i++){
            View cell=((ViewGroup)narrow.getChildAt(1+i/2)).getChildAt(i%2);
            clicked[0]=-1;cell.performClick();
            check(clicked[0]==actions[i]&&labels[i].equals(cell.getContentDescription()),"Portrait menu action "+i);
        }
        Object[] pc=new Object[20];System.arraycopy(args,0,pc,0,3);pc[3]=false;
        System.arraycopy(args,3,pc,4,16);
        for(Method method:panels.getMethods())if(method.getName().equals("menu")&&method.getParameterCount()==pc.length)method.invoke(null,pc);
        check("Desempenho".equals(((ViewGroup)menu.getChildAt(3)).getChildAt(3).getContentDescription()),"PC performance label");
        pc[16]=pc[17]=null;
        for(Method method:panels.getMethods())if(method.getName().equals("menu")&&method.getParameterCount()==pc.length)method.invoke(null,pc);
        for(int i=0;i<2;i++){
            View empty=((ViewGroup)menu.getChildAt(4)).getChildAt(i);
            check(empty instanceof Space&&!empty.performClick(),"Unavailable PC action");
        }
        ListAdapter options=(ListAdapter)panels.getMethod("options",Context.class,String[].class,String[].class)
            .invoke(null,c,new String[]{"Volume","Controles"},new String[]{"sound","key"});
        for(int i=0;i<options.getCount();i++){
            ViewGroup option=(ViewGroup)options.getView(i,null,menu);
            check(option.getChildCount()==2&&option.getChildAt(0) instanceof ImageView&&
                options.getItem(i).equals(((TextView)option.getChildAt(1)).getText().toString()),"Icon option "+i);
        }
        for(String sound:new String[]{"mute","sound"})
            check(c.getResources().getIdentifier("forja_ui_"+sound,"drawable",c.getPackageName())!=0,"Missing sound icon");
        args[2]=true;
        for(Method method:panels.getMethods())if(method.getName().equals("menu")&&method.getParameterCount()==args.length)method.invoke(null,args);
        View audio=((ViewGroup)menu.getChildAt(2)).getChildAt(2);
        audio.performClick();
        check(clicked[0]==11&&"Ativar som".equals(audio.getContentDescription()),"Unmute action");
        Class<?> factory=context.getClassLoader().loadClass(panels.getName()+"$Factory");
        Method slots=panels.getMethod("slots",Context.class,boolean.class,Runnable.class,Runnable.class,Runnable.class,factory);
        Method card=panels.getMethod("card",ImageView.class,int.class,String.class,String.class,boolean.class);
        Method cell=panels.getMethod("cell",LinearLayout.class,int.class,boolean.class,Runnable.class);
        Runnable noop=()->{};
        for(boolean saving:new boolean[]{true,false}){
            List<Integer> ids=new ArrayList<>();
            Object provider=Proxy.newProxyInstance(factory.getClassLoader(),new Class<?>[]{factory},(proxy,method,params)->{
                int id=(Integer)params[0];ids.add(id);
                check((Boolean)params[1]==saving,"Wrong slot mode");
                ImageView preview=new ImageView(c);
                preview.setImageResource(c.getResources().getIdentifier("forja_ui_screen","drawable",c.getPackageName()));
                Object info=card.invoke(null,preview,id,id==1?"Capítulo 1":"","16/03/26 14:05",id==1||id==7);
                return cell.invoke(null,info,id,id==1||id==7,noop);
            });
            LinearLayout grid=(LinearLayout)slots.invoke(null,c,saving,noop,noop,noop,provider);
            check(ids.equals(Arrays.asList(7,1,2,3,4,5,6))&&grid.getChildCount()==5,"Duplicated or missing slots");
            ViewGroup tabs=(ViewGroup)grid.getChildAt(0);
            check(tabs.getChildAt(0).isSelected()==saving&&tabs.getChildAt(1).isSelected()!=saving,"Wrong tab");
            for(int j=1;j<=4;j++)check(((ViewGroup)grid.getChildAt(j)).getChildCount()==(j==1?1:2),"Slot row "+j);
            render(grid,510,"slots");
        }
    }
}
