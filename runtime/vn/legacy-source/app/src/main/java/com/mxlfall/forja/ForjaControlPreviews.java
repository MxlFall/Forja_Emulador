package com.mxlfall.forja;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import java.util.function.IntFunction;

final class ForjaControlPreviews {
    private ForjaControlPreviews(){}
    static final String COLOR_KEY="controls.color";
    static final int GOLD=0xffd7b66d;
    static android.graphics.ColorFilter filter(boolean gold){return gold?new android.graphics.LightingColorFilter(GOLD,0):null;}
    static boolean gold(String setting){return "gold".equals(setting);}
    static Bitmap tinted(Bitmap source,boolean gold){
        if(source==null||!gold)return source;
        int w=source.getWidth(),h=source.getHeight();float scale=Math.min(1f,96f/Math.max(w,h));
        Bitmap output=Bitmap.createBitmap(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)),Bitmap.Config.ARGB_8888);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);paint.setColorFilter(filter(true));
        new Canvas(output).drawBitmap(source,null,new Rect(0,0,output.getWidth(),output.getHeight()),paint);
        return output;
    }
    static Bitmap view(View v){
        if(v==null)return null;
        if(v.getWidth()<=0||v.getHeight()<=0){
            if(v.getTag() instanceof Bitmap)return (Bitmap)v.getTag();
            // Disabled optional controls still need their actual artwork in mapping lists.
            if(v instanceof ImageView){
                ImageView image=(ImageView)v;
                android.graphics.drawable.Drawable d=image.getDrawable();
                if(d!=null){
                    android.graphics.Rect old=new android.graphics.Rect(d.getBounds());
                    int w=d.getIntrinsicWidth(),h=d.getIntrinsicHeight();
                    if(w<=0||h<=0){w=old.width();h=old.height();}
                    if(w<=0||h<=0){w=96;h=96;}
                    float scale=Math.min(1f,96f/Math.max(w,h));
                    int bw=Math.max(1,Math.round(w*scale)),bh=Math.max(1,Math.round(h*scale));
                    Bitmap b=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888);
                    try{d.setBounds(0,0,bw,bh);d.draw(new Canvas(b));return b;}
                    catch(RuntimeException ex){return null;}
                    finally{d.setBounds(old);}
                }
            }
            return null;
        }
        try{
            float scale=Math.min(1f,96f/Math.max(v.getWidth(),v.getHeight()));
            Bitmap image=Bitmap.createBitmap(Math.max(1,Math.round(v.getWidth()*scale)),Math.max(1,Math.round(v.getHeight()*scale)),Bitmap.Config.ARGB_8888);
            Canvas canvas=new Canvas(image);canvas.scale(scale,scale);v.draw(canvas);return image;
        }catch(RuntimeException ex){return null;}
    }
    static Bitmap stick(Context c,int model){
        Bitmap base=ForjaVirtualStick.load(c,model,"base",96),thumb=ForjaVirtualStick.load(c,model,"circulo",96);
        if(base==null&&thumb==null)return null;
        Bitmap result=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(result);Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        if(base!=null)canvas.drawBitmap(base,null,new Rect(0,0,96,96),paint);
        if(thumb!=null)canvas.drawBitmap(thumb,null,new Rect(31,31,65,65),paint);
        return result;
    }
    static final String[] COMMAND_ART={"03_comandos/ok.png","03_comandos/voltar.png","03_comandos/avancar.png","03_comandos/menu.png","02_cursores/modelo_1/esquerda.png","02_cursores/modelo_1/cima.png","02_cursores/modelo_1/direita.png","02_cursores/modelo_1/baixo.png","03_comandos/acelerar.png","03_comandos/retroceder.png","03_comandos/avancar.png"};
    static Bitmap command(Context c,ForjaButtonArt art,int i){return command(c,art,i,ForjaProfileRules.CommandEngine.RPG_MODERN);}
    static Bitmap command(Context c,ForjaButtonArt art,int i,ForjaProfileRules.CommandEngine engine){
        if(i<0||i>=COMMAND_ART.length)return null;
        String path=COMMAND_ART[i];
        if(engine==ForjaProfileRules.CommandEngine.RGSS){if(i==2)path="12_pc/letra_z.png";else if(i==8)path="12_pc/shift.png";else if(i==9)path="12_pc/letra_q.png";else if(i==10)path="12_pc/letra_w.png";}
        Bitmap b=art.load(path);
        if(b!=null)return b;
        try{
            java.io.File root=ForjaButtonFiles.current(c);
            if(root!=null){
                java.io.File file=new java.io.File(root,path);
                if(file.isFile()&&file.getCanonicalPath().startsWith(root.getCanonicalPath()+java.io.File.separator)){
                    android.graphics.BitmapFactory.Options o=new android.graphics.BitmapFactory.Options();
                    o.inJustDecodeBounds=true;android.graphics.BitmapFactory.decodeFile(file.getPath(),o);
                    if(o.outWidth<=0||o.outHeight<=0||o.outWidth>4096||o.outHeight>4096)return null;
                    o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>96)o.inSampleSize*=2;
                    o.inJustDecodeBounds=false;return android.graphics.BitmapFactory.decodeFile(file.getPath(),o);
                }
            }
        }catch(Exception ignored){}
        return null;
    }
    /** Show every component of a binding, not just the first button art.
     * Horizontal scrolling keeps long combinations readable on small displays.
     */
    static View comboLine(Context c,ForjaButtonArt art,ForjaProfileRules.CommandEngine engine,String value,Bitmap target,String targetLabel,boolean gold){
        HorizontalScrollView scroll=new HorizontalScrollView(c);scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout line=new LinearLayout(c);line.setGravity(Gravity.CENTER_VERTICAL);line.setPadding(dp(c,8),dp(c,5),dp(c,8),dp(c,5));line.setBackground(ForjaVisual.surface(c,0xff171717,4,0xff554b35));
        String[] ids=ForjaProfileRules.commandIds(engine),labels=ForjaProfileRules.commandLabels(engine);
        String normalized=ForjaProfileRules.normalizeTouchBinding(engine,value);
        java.util.List<ForjaProfileRules.ComboStep> steps=engine==ForjaProfileRules.CommandEngine.RENPY?null:ForjaProfileRules.parseTimedCombo(engine,value);
        if(steps!=null){
            for(int i=0;i<steps.size();i++){
                if(i>0)token(c,line,null,"→",gold);
                ForjaProfileRules.ComboStep step=steps.get(i);
                String[] actions=step.commands.split(",");
                for(int j=0;j<actions.length;j++){
                    if(j>0)token(c,line,null,"+",gold);
                    int n=java.util.Arrays.asList(ids).indexOf(actions[j]);
                    token(c,line,tinted(command(c,art,n,engine),gold),labels[n],gold);
                }
                token(c,line,null,step.holdMs+" ms / "+step.gapMs+" ms",gold);
            }
        }else if(normalized==null||normalized.isEmpty()){
            token(c,line,null,"off".equals(value)||"".equals(value)?"Desativado":value!=null&&value.startsWith("forja.")?value.substring(6):"Incompatível",gold);
        }else{
            String[] actions=normalized.split(",");
            for(int i=0;i<actions.length;i++){
                if(i>0)token(c,line,null,"+",gold);
                int n=java.util.Arrays.asList(ids).indexOf(actions[i]);
                token(c,line,tinted(command(c,art,n,engine),gold),labels[n],gold);
            }
        }
        token(c,line,null,"=",gold);token(c,line,target,targetLabel,gold);
        scroll.addView(line,new FrameLayout.LayoutParams(-2,-2));return scroll;
    }
    private static int dp(Context c,float n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
    private static void token(Context c,LinearLayout line,Bitmap image,String label,boolean gold){
        if(image!=null){
            // Keep visible labels as well as the artwork: similar icons can
            // represent distinct commands, particularly on RPG Maker engines.
            LinearLayout item=new LinearLayout(c);item.setOrientation(LinearLayout.VERTICAL);item.setGravity(Gravity.CENTER_HORIZONTAL);
            ImageView v=new ImageView(c);v.setImageBitmap(image);v.setScaleType(ImageView.ScaleType.FIT_CENTER);
            v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            item.addView(v,new LinearLayout.LayoutParams(dp(c,32),dp(c,32)));
            TextView name=new TextView(c);name.setText(label);name.setTextSize(12);name.setTextColor(gold?GOLD:0xffeeeeee);
            name.setGravity(Gravity.CENTER);name.setMaxWidth(dp(c,96));item.addView(name,new LinearLayout.LayoutParams(-2,-2));
            LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-2,-2);params.setMargins(dp(c,3),0,dp(c,3),0);line.addView(item,params);
        }else{
            TextView v=new TextView(c);v.setText(label);v.setTextSize(12);v.setTextColor(gold?GOLD:0xffeeeeee);v.setPadding(dp(c,4),0,dp(c,4),0);line.addView(v,new LinearLayout.LayoutParams(-2,-2));
        }
    }
    /** A draft is local to this dialog; only a fully validated Save invokes the adapter. */
    static void editTimedCombo(android.app.Activity c,ForjaButtonArt art,ForjaProfileRules.CommandEngine engine,String existing,Bitmap target,String targetLabel,boolean gold,java.util.function.Consumer<String> saved){
        editTimedCombo(c,art,engine,existing,target,targetLabel,gold,saved,null);
    }
    static void editTimedCombo(android.app.Activity c,ForjaButtonArt art,ForjaProfileRules.CommandEngine engine,String existing,Bitmap target,String targetLabel,boolean gold,java.util.function.Consumer<String> saved,Runnable canceled){
        if(engine==ForjaProfileRules.CommandEngine.RENPY)return;
        final String[] ids=ForjaProfileRules.commandIds(engine),labels=ForjaProfileRules.commandLabels(engine);
        final java.util.List<String> draft=new java.util.ArrayList<>();
        java.util.List<ForjaProfileRules.ComboStep> loaded=ForjaProfileRules.parseTimedCombo(engine,existing);
        if(loaded!=null)for(ForjaProfileRules.ComboStep step:loaded)draft.add(step.holdMs+"/"+step.gapMs+"/"+step.commands);
        else{
            String first=ForjaProfileRules.normalizeGameCommands(engine,existing);
            if(first!=null&&!first.isEmpty())draft.add("80/40/"+first);
        }
        final LinearLayout body=new LinearLayout(c);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(c,8),dp(c,6),dp(c,8),dp(c,6));
        final FrameLayout preview=new FrameLayout(c);body.addView(preview,new LinearLayout.LayoutParams(-1,-2));
        final TextView count=ForjaVisual.text(c,"",12,ForjaVisual.GOLD);count.setPadding(dp(c,8),dp(c,5),dp(c,8),dp(c,5));body.addView(count);
        ScrollView scroll=new ScrollView(c);final LinearLayout steps=new LinearLayout(c);steps.setOrientation(LinearLayout.VERTICAL);scroll.addView(steps);body.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        Button add=ForjaVisual.menuButton(c,"Adicionar etapa",true,()->{});body.addView(add);
        final Runnable[] refresh={null};
        final java.util.function.IntConsumer edit=index->{
            String[] old=index<0?new String[]{"80","40","confirm"}:draft.get(index).split("/",-1);
            boolean[] checked=new boolean[ids.length];
            java.util.List<String> selected=java.util.Arrays.asList(old[2].split(","));
            for(int i=0;i<ids.length;i++)checked[i]=selected.contains(ids[i]);
            LinearLayout fields=new LinearLayout(c);fields.setOrientation(LinearLayout.VERTICAL);fields.setPadding(dp(c,8),0,dp(c,8),0);
            LinearLayout timing=new LinearLayout(c);
            EditText hold=numberField(c,"Pressionar (ms)",old[0]),gap=numberField(c,"Intervalo (ms)",old[1]);
            timing.addView(hold,new LinearLayout.LayoutParams(0,-2,1));timing.addView(gap,new LinearLayout.LayoutParams(0,-2,1));fields.addView(timing);
            fields.addView(choices(c,labels,checked,i->tinted(command(c,art,i,engine),gold)),new LinearLayout.LayoutParams(-1,0,1));
            AlertDialog stepDialog=ForjaVisual.dialog(c).setTitle(index<0?"Nova etapa":"Editar etapa "+(index+1)).setView(fields).setPositiveButton("Aplicar",null).setNegativeButton("Cancelar",null).create();
            stepDialog.setOnShowListener(dialog->stepDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
                java.util.List<String> chosen=new java.util.ArrayList<>();
                for(int i=0;i<ids.length;i++)if(checked[i])chosen.add(ids[i]);
                String item=hold.getText().toString().trim()+"/"+gap.getText().toString().trim()+"/"+android.text.TextUtils.join(",",chosen);
                java.util.List<String> candidate=new java.util.ArrayList<>(draft);
                if(index<0)candidate.add(item);else candidate.set(index,item);
                if(ForjaProfileRules.parseTimedCombo(engine,ForjaProfileRules.TIMED_COMBO_PREFIX+android.text.TextUtils.join(";",candidate))==null){
                    Toast.makeText(c,"Selecione comandos válidos: 16–2000 ms, intervalo 0–2000 ms, até 32 comandos.",Toast.LENGTH_LONG).show();return;
                }
                draft.clear();draft.addAll(candidate);stepDialog.dismiss();refresh[0].run();
            }));
            ForjaVisual.showDialog(stepDialog);
        };
        refresh[0]=()->{
            int actions=0;for(String item:draft)actions+=item.split("/",-1)[2].split(",").length;
            count.setText(draft.size()+"/16 etapas • "+actions+"/32 comandos");
            String value=ForjaProfileRules.TIMED_COMBO_PREFIX+android.text.TextUtils.join(";",draft);
            preview.removeAllViews();preview.addView(comboLine(c,art,engine,draft.isEmpty()?"":value,target,targetLabel,gold));
            steps.removeAllViews();
            for(int i=0;i<draft.size();i++){
                final int index=i;String[] fields=draft.get(i).split("/",-1);
                TextView heading=ForjaVisual.text(c,"Etapa "+(i+1)+" • "+fields[0]+" ms / "+fields[1]+" ms",13,ForjaVisual.GOLD);heading.setPadding(0,dp(c,8),0,0);steps.addView(heading);
                steps.addView(comboLine(c,art,engine,fields[2],null,"Etapa "+(i+1),gold));
                LinearLayout actionsRow=new LinearLayout(c);
                String[] names={"Editar","↑","↓","Remover"};
                for(int n=0;n<names.length;n++){
                    final int action=n;Button button=new Button(c);button.setAllCaps(false);button.setText(names[n]);button.setTextSize(12);button.setTextColor(ForjaVisual.FG);button.setBackground(ForjaVisual.press(c,0xff292929,4,0xff554b35));button.setMinWidth(0);button.setMinimumWidth(0);
                    button.setEnabled(n!=1&&n!=2||n==1&&i>0||n==2&&i<draft.size()-1);
                    button.setOnClickListener(v->{if(action==0){edit.accept(index);return;}if(action==1&&index>0)java.util.Collections.swap(draft,index,index-1);if(action==2&&index<draft.size()-1)java.util.Collections.swap(draft,index,index+1);if(action==3)draft.remove(index);refresh[0].run();});
                    actionsRow.addView(button,new LinearLayout.LayoutParams(0,dp(c,44),action==0||action==3?1.5f:0.7f));
                }
                steps.addView(actionsRow);
            }
            add.setEnabled(draft.size()<ForjaProfileRules.MAX_COMBO_STEPS&&actions<ForjaProfileRules.MAX_COMBO_ACTIONS);
        };
        add.setOnClickListener(v->edit.accept(-1));refresh[0].run();
        AlertDialog dialog=ForjaVisual.dialog(c).setTitle("Combo sequencial / misto").setView(body).setPositiveButton("Salvar",null).setNegativeButton("Cancelar",(d,w)->{if(canceled!=null)canceled.run();}).create();
        if(canceled!=null)dialog.setOnCancelListener(d->canceled.run());
        dialog.setOnShowListener(x->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String result=ForjaProfileRules.TIMED_COMBO_PREFIX+android.text.TextUtils.join(";",draft);
            if(ForjaProfileRules.parseTimedCombo(engine,result)==null){Toast.makeText(c,"Adicione pelo menos uma etapa válida.",Toast.LENGTH_SHORT).show();return;}
            dialog.dismiss();saved.accept(result);
        }));
        ForjaVisual.showDialog(dialog);
    }
    static void editControlName(android.app.Activity c,String current,java.util.function.Consumer<String> saved){
        EditText field=new EditText(c);field.setSingleLine(true);field.setHint("Nome personalizado (opcional)");
        field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(64)});field.setText(current);
        LinearLayout body=new LinearLayout(c);body.setPadding(dp(c,16),dp(c,8),dp(c,16),0);body.addView(field,new LinearLayout.LayoutParams(-1,-2));
        AlertDialog dialog=ForjaVisual.dialog(c).setTitle("Nome do botão / combo").setView(body)
            .setPositiveButton("Salvar",null).setNeutralButton("Padrão",(d,i)->saved.accept("")).setNegativeButton("Cancelar",null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String raw=field.getText().toString(),name=ForjaProfileRules.controlName(raw);
            if(!raw.trim().isEmpty()&&name.isEmpty()){field.setError("Nome inválido");return;}
            dialog.dismiss();saved.accept(name);
        }));ForjaVisual.showDialog(dialog);
    }
    private static EditText numberField(Context c,String hint,String value){
        EditText field=new EditText(c);field.setSingleLine(true);field.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);field.setHint(hint);field.setText(value);field.setContentDescription(hint);return field;
    }
    static View comboChoices(Context c,String[] labels,boolean[] checked,IntFunction<Bitmap> images,ForjaButtonArt art,ForjaProfileRules.CommandEngine engine,Bitmap target,String targetLabel,boolean gold){
        LinearLayout body=new LinearLayout(c);body.setOrientation(LinearLayout.VERTICAL);
        FrameLayout preview=new FrameLayout(c);body.addView(preview,new LinearLayout.LayoutParams(-1,-2));
        Runnable refresh=()->{
            java.util.List<String> selected=new java.util.ArrayList<>();String[] ids=ForjaProfileRules.commandIds(engine);
            for(int i=0;i<checked.length&&i<ids.length;i++)if(checked[i])selected.add(ids[i]);
            preview.removeAllViews();preview.addView(comboLine(c,art,engine,android.text.TextUtils.join(",",selected),target,targetLabel,gold));
        };
        body.addView(choices(c,labels,checked,images,refresh),new LinearLayout.LayoutParams(-1,0,1));refresh.run();
        return body;
    }
    static View choices(Context c,String[] labels,boolean[] checked,IntFunction<Bitmap> images){return choices(c,labels,checked,images,null);}
    private static View choices(Context c,String[] labels,boolean[] checked,IntFunction<Bitmap> images,Runnable changed){
        ScrollView scroll=new ScrollView(c);LinearLayout list=new LinearLayout(c);list.setOrientation(LinearLayout.VERTICAL);
        android.widget.ListAdapter adapter=rows(c,labels,images);
        for(int i=0;i<labels.length;i++){
            final int index=i;
            LinearLayout row=new LinearLayout(c);row.setGravity(Gravity.CENTER_VERTICAL);
            View preview=adapter.getView(i,null,list);row.addView(preview,new LinearLayout.LayoutParams(0,-2,1));
            CheckBox box=new CheckBox(c);box.setContentDescription(labels[i]);box.setChecked(checked[i]);
            box.setOnCheckedChangeListener((v,value)->{checked[index]=value;if(changed!=null)changed.run();});row.addView(box);
            preview.setOnClickListener(v->box.setChecked(!box.isChecked()));list.addView(row,new LinearLayout.LayoutParams(-1,-2));
        }
        scroll.addView(list);return scroll;
    }
    static android.widget.ListAdapter mappingRows(Context c,String[] labels,IntFunction<Bitmap> images,IntFunction<View> detail){
        final android.widget.ListAdapter base=rows(c,labels,images);
        return new BaseAdapter(){
            public int getCount(){return labels.length;}
            public Object getItem(int i){return labels[i];}
            public long getItemId(int i){return i;}
            public View getView(int position,View recycled,ViewGroup parent){
                LinearLayout row=new LinearLayout(c);row.setOrientation(LinearLayout.VERTICAL);
                row.addView(base.getView(position,null,row),new LinearLayout.LayoutParams(-1,-2));
                View summary=detail.apply(position);
                if(summary!=null)row.addView(summary,new LinearLayout.LayoutParams(-1,-2));
                // The whole row, including the icon strip, remains selectable.
                row.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
                return row;
            }
        };
    }
    /** Recycled artwork picker, matching the V12/V24 catalog.
     * Only visible cells decode artwork; cached previews have a bounded byte budget. */
    static void catalog(android.app.Activity c,String title,String[] labels,IntFunction<Bitmap> images,java.util.function.IntConsumer chosen,Runnable back){
        GridView grid=new GridView(c);grid.setNumColumns(GridView.AUTO_FIT);grid.setColumnWidth(dp(c,ForjaVisual.compact(c)?72:80));grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);grid.setHorizontalSpacing(dp(c,6));grid.setVerticalSpacing(dp(c,6));grid.setPadding(dp(c,8),dp(c,6),dp(c,8),dp(c,6));
        grid.setAdapter(new BaseAdapter(){
            final android.util.LruCache<Integer,Bitmap> cache=new android.util.LruCache<Integer,Bitmap>(512*1024){@Override protected int sizeOf(Integer k,Bitmap b){return b.getAllocationByteCount();}};
            final java.util.HashSet<Integer> missing=new java.util.HashSet<>();
            public int getCount(){return labels.length;}public Object getItem(int p){return labels[p];}public long getItemId(int p){return p;}
            public View getView(int pos,View old,ViewGroup parent){
                LinearLayout cell;
                if(old instanceof LinearLayout)cell=(LinearLayout)old;else{
                    cell=new LinearLayout(c);cell.setOrientation(LinearLayout.VERTICAL);cell.setGravity(Gravity.CENTER);cell.setPadding(dp(c,4),dp(c,5),dp(c,4),dp(c,5));cell.setBackground(ForjaVisual.press(c,0xff2c2c2c,4,0));cell.setMinimumHeight(dp(c,ForjaVisual.compact(c)?68:86));
                    ImageView icon=new ImageView(c);icon.setScaleType(ImageView.ScaleType.FIT_CENTER);icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);cell.addView(icon,new LinearLayout.LayoutParams(dp(c,ForjaVisual.compact(c)?38:48),dp(c,ForjaVisual.compact(c)?38:48)));
                    TextView name=ForjaVisual.text(c,"",10,ForjaVisual.FG);name.setGravity(Gravity.CENTER);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);cell.addView(name,new LinearLayout.LayoutParams(-1,-2));
                }
                Bitmap image=cache.get(pos);if(image==null&&!missing.contains(pos)){Bitmap original=images.apply(pos);if(original==null)missing.add(pos);else{float scale=Math.min(1f,96f/Math.max(original.getWidth(),original.getHeight()));image=Bitmap.createScaledBitmap(original,Math.max(1,Math.round(original.getWidth()*scale)),Math.max(1,Math.round(original.getHeight()*scale)),true);cache.put(pos,image);}}
                ((ImageView)cell.getChildAt(0)).setImageBitmap(image);((TextView)cell.getChildAt(1)).setText(labels[pos]);cell.setContentDescription(labels[pos]);return cell;
            }
        });
        LinearLayout content=new LinearLayout(c);content.setOrientation(LinearLayout.VERTICAL);content.addView(grid,new LinearLayout.LayoutParams(-1,Math.max(dp(c,90),Math.min(dp(c,340),c.getResources().getDisplayMetrics().heightPixels/2))));
        AlertDialog d=ForjaVisual.dialog(c).setTitle(title).setView(content).setNegativeButton("Voltar",(x,y)->back.run()).create();d.setOnCancelListener(x->back.run());
        grid.setOnItemClickListener((parent,v,pos,id)->{d.dismiss();chosen.accept(pos);});ForjaVisual.showDialog(d);
    }
    static android.widget.ListAdapter rows(Context c,String[] labels,IntFunction<Bitmap> images){
        return new BaseAdapter(){
            final android.util.LruCache<Integer,Bitmap> cache=new android.util.LruCache<Integer,Bitmap>(256*1024){
                @Override protected int sizeOf(Integer key,Bitmap b){return b.getAllocationByteCount();}
            };
            final java.util.HashSet<Integer> unavailable=new java.util.HashSet<>();
            int dp(float n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
            public int getCount(){return labels.length;}
            public Object getItem(int position){return labels[position];}
            public long getItemId(int position){return position;}
            public View getView(int position,View convertView,ViewGroup parent){
                LinearLayout row;
                if(convertView instanceof LinearLayout)row=(LinearLayout)convertView;
                else{
                    row=new LinearLayout(c);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(12),dp(4),dp(12),dp(4));row.setMinimumHeight(dp(ForjaVisual.compact(c)?38:56));
                    ImageView icon=new ImageView(c);icon.setScaleType(ImageView.ScaleType.FIT_CENTER);icon.setBackgroundColor(Color.TRANSPARENT);icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                    row.addView(icon,new LinearLayout.LayoutParams(dp(ForjaVisual.compact(c)?28:36),dp(ForjaVisual.compact(c)?28:36)));
                    TextView text=new TextView(c);text.setTextColor(ForjaVisual.FG);text.setTextSize(ForjaVisual.compact(c)?13:14);text.setPadding(dp(12),0,0,0);row.addView(text,new LinearLayout.LayoutParams(0,-2,1));
                }
                Bitmap b=cache.get(position);
                if(b==null&&!unavailable.contains(position)){
                    Bitmap original=images.apply(position);
                    if(original!=null){
                        float scale=Math.min(1f,96f/Math.max(original.getWidth(),original.getHeight()));
                        b=Bitmap.createScaledBitmap(original,Math.max(1,Math.round(original.getWidth()*scale)),Math.max(1,Math.round(original.getHeight()*scale)),true);
                        cache.put(position,b);
                    }else unavailable.add(position);
                }
                ((ImageView)row.getChildAt(0)).setImageBitmap(b);
                ((TextView)row.getChildAt(1)).setText(labels[position]);return row;
            }
        };
    }
}
