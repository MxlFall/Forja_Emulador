    // Visual feedback belongs to the drawing pass. Child bounds stay unchanged.
    private final android.util.SparseArray<View> held109=new android.util.SparseArray<>();
    private final Map<String,java.util.List<View>> directions109=new LinkedHashMap<>();
    boolean cartridge109;
    private final float pulse109=readPulse109();
    private float readPulse109(){
        android.util.AtomicFile f=new android.util.AtomicFile(new java.io.File(getContext().getFilesDir(),"pulse109"));
        try(java.io.InputStream in=f.openRead()){
            int n=in.read();
            if(n==0||n==5||n==7||n==10||n==15)return 1f+n*.01f;
        }catch(java.io.IOException ignored){}
        return 1.07f;
    }
    void direction109(String source,java.util.List<View> keys){
        if(keys==null||keys.isEmpty()){
            if(directions109.remove(source)!=null)invalidate();
        }else if(!keys.equals(directions109.get(source))){
            directions109.put(source,keys);invalidate();
        }
    }
    void clearPulse109(){
        held109.clear();directions109.clear();invalidate();
    }
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(!focus)clearPulse109();
    }
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        int action=e.getActionMasked(),index=e.getActionIndex();
        if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_CANCEL)clearPulse109();
        if(!editing&&pulse109>1f&&(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN)){
            float x=e.getX(index),y=e.getY(index);
            for(int i=getChildCount()-1;i>=0;i--){
                View child=getChildAt(i);
                Item item=items.get(child);
                if(item==null||child.getVisibility()!=VISIBLE||!child.isEnabled()||
                    x<child.getLeft()||x>=child.getRight()||y<child.getTop()||y>=child.getBottom())continue;
                if(!cartridge109||!java.util.Arrays.asList("left","up","right","down").contains(item.id)){
                    held109.put(e.getPointerId(index),child);invalidate();
                }
                break;
            }
        }
        boolean handled=super.dispatchTouchEvent(e);
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)clearPulse109();
        else if(action==MotionEvent.ACTION_POINTER_UP||!handled){held109.remove(e.getPointerId(index));invalidate();}
        return handled;
    }
    @Override protected boolean drawChild(Canvas canvas,View child,long time){
        if(!editing&&pulse109>1f){
            boolean active=held109.indexOfValue(child)>=0;
            if(!active&&!directions109.isEmpty())for(java.util.List<View> keys:directions109.values()){
                if(keys.contains(child)){active=true;break;}
            }
            if(active){
                int save=canvas.save();
                try{
                    canvas.scale(pulse109,pulse109,child.getLeft()+child.getWidth()/2f,child.getTop()+child.getHeight()/2f);
                    return super.drawChild(canvas,child,time);
                }finally{canvas.restoreToCount(save);}
            }
        }
        return super.drawChild(canvas,child,time);
    }
    // One draft per editing session. No profile or input mapping is changed
    // until the user saves. A drag or slider gesture creates one undo step.
    private final java.util.LinkedHashSet<Item> selection=new java.util.LinkedHashSet<>();
    private final java.util.ArrayDeque<Map<Item,float[]>> undo=new java.util.ArrayDeque<>(),redo=new java.util.ArrayDeque<>();
    private final Map<Item,float[]> origins=new LinkedHashMap<>();
    private float startX,startY;
    private boolean dragging;

    private Map<Item,float[]> draft(){
        Map<Item,float[]> copy=new LinkedHashMap<>();
        for(Item i:items.values())copy.put(i,new float[]{i.x,i.y,i.size,i.opacity,i.locked?1:0,i.hidden?1:0,i.padding,i.group});
        return copy;
    }
    private void checkpoint(){
        if(undo.size()>=32)undo.removeFirst();
        undo.addLast(draft());redo.clear();
    }
    void sliderStart(){
        checkpoint();origins.clear();
        for(Item i:selection)origins.put(i,new float[]{i.size});
    }
    private void history(boolean back){
        java.util.ArrayDeque<Map<Item,float[]>> source=back?undo:redo;
        if(source.isEmpty())return;
        (back?redo:undo).addLast(draft());
        for(Map.Entry<Item,float[]> e:source.removeLast().entrySet()){
            Item i=e.getKey();float[] a=e.getValue();
            i.x=a[0];i.y=a[1];i.size=(int)a[2];i.opacity=(int)a[3];i.locked=a[4]>0;i.hidden=a[5]>0;i.padding=(int)a[6];i.group=(int)a[7];
            appearance(i);
        }
        refreshVisibility();selectFirst();
    }
    private void selectFirst(){
        selection.clear();selected=null;
        for(Item i:items.values())if(i.enabled&&!i.hidden){select(i);break;}
    }
    private void select(Item i){
        if(!selection.contains(i)){
            selection.clear();selection.add(i);
            if(i.group!=0)for(Item other:items.values())
                if(other.enabled&&!other.hidden&&other.group==i.group)selection.add(other);
        }
        selected=i;displayValues();
        String name=selection.size()>1?selection.size()+" botões":i.label;
        if(listener!=null)listener.changed(name+(i.locked?" • fixo":""),i.size,i.opacity);
        invalidate();
    }
    private void choose(boolean group,Runnable catalog){
        ArrayList<Item> available=new ArrayList<>();
        for(Item i:items.values())if(i.enabled&&(group?!i.hidden:!"forja".equals(i.id)))available.add(i);
        String[] names=new String[available.size()];boolean[] checked=new boolean[names.length];
        for(int k=0;k<names.length;k++){
            Item i=available.get(k);CharSequence description=i.view.getContentDescription();
            names[k]=android.text.TextUtils.isEmpty(description)?i.label:description.toString();
            checked[k]=group?selection.contains(i):!i.hidden;
        }
        android.widget.LinearLayout body=new android.widget.LinearLayout(getContext());
        body.setOrientation(android.widget.LinearLayout.VERTICAL);
        android.widget.EditText search=new android.widget.EditText(getContext());
        search.setHint("Buscar botão");search.setSingleLine(true);
        android.widget.ScrollView scroll=(android.widget.ScrollView)ForjaControlPreviews.choices(
            getContext(),names,checked,k->ForjaControlPreviews.view(available.get(k).view));
        android.view.ViewGroup list=(android.view.ViewGroup)scroll.getChildAt(0);
        body.addView(search);body.addView(scroll,new android.widget.LinearLayout.LayoutParams(-1,-2));
        body.setFocusableInTouchMode(true);body.requestFocus();
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int st,int count,int after){}
            public void onTextChanged(CharSequence s,int st,int before,int count){}
            public void afterTextChanged(android.text.Editable text){
                String query=text.toString().trim().toLowerCase(java.util.Locale.ROOT);
                for(int k=0;k<names.length;k++)list.getChildAt(k).setVisibility(
                    names[k].toLowerCase(java.util.Locale.ROOT).contains(query)?VISIBLE:GONE);
                scroll.scrollTo(0,0);
            }
        });
        android.app.AlertDialog.Builder dialog=ForjaVisual.dialog(getContext()).setTitle(group?"Selecionar em grupo":"Botões visíveis no layout")
            .setView(body)
            .setPositiveButton("Aplicar",(d,w)->{
                if(!editing)return;
                if(group){
                    checkpoint();
                    int next=1;
                    for(Item item:items.values())next=Math.max(next,item.group+1);
                    for(Item item:selection)item.group=0;
                    selection.clear();
                    for(int k=0;k<checked.length;k++)if(checked[k])selection.add(available.get(k));
                    for(Item item:selection)item.group=selection.size()>1?next:0;
                    if(selection.isEmpty())selectFirst();else select(selection.iterator().next());
                }else{
                    checkpoint();
                    for(int k=0;k<checked.length;k++)available.get(k).hidden=!checked[k];
                    refreshVisibility();selectFirst();
                }
            }).setNegativeButton("Cancelar",null);
        if(!group)dialog.setNeutralButton("Novo botão",(d,n)->catalog.run());
        dialog.show();
    }
    private boolean grid;
    private final android.widget.TextView[] values=new android.widget.TextView[4];
    private final String[] axes={"Tam.","Opac.","X","Y"};
    private int extent(int axis){return axis==2?availableWidth():availableHeight();}
    private int span(Item i,int axis){return axis==2?i.view.getLayoutParams().width:i.view.getLayoutParams().height;}
    private float center(Item i,int axis){
        float coord=axis==2?i.x:i.y;
        int len=extent(axis);
        float half=span(i,axis)/2f;
        if(coord<0&&i.view.isLaidOut())
            return (axis==2?i.view.getLeft()-insetLeft:i.view.getTop()-insetTop)+half;
        float pos=coord>=0?coord*len:axis==2?
            (i.launcher?len/2f+dp(i.centerOffset):i.right?len-dp(i.edgeX)-half:dp(i.edgeX)+half):
            (i.launcher?dp(i.top)+half:len-dp(i.bottom)-half);
        return clamp(pos,half,Math.max(half,len-half));
    }
    private void move(Item i,int axis,float pos){
        float half=span(i,axis)/2f;
        float fraction=clamp(pos,half,Math.max(half,extent(axis)-half))/extent(axis);
        if(axis==2)i.x=fraction;else i.y=fraction;
    }
    private int numberAt(int axis){
        if(axis==0)return selected.size;
        if(axis==1)return selected.opacity;
        return Math.round(center(selected,axis)-extent(axis)/2f);
    }
    private void displayValues(){
        if(selected==null)return;
        for(int k=0;k<4;k++)if(values[k]!=null)
            values[k].setText(axes[k]+" "+numberAt(k)+(k<2?"%":""));
    }
    private boolean movable(){
        for(Item i:selection)if(i.locked){
            android.widget.Toast.makeText(getContext(),"Desbloqueie a posição primeiro.",0).show();return false;
        }
        return true;
    }
    private void adjust(int axis,int value,boolean record){
        if(!editing||selected==null||axis>=2&&!movable())return;
        if(record)checkpoint();
        if(axis<2){
            origins.clear();
            if(axis==0)size((int)clamp(value,40,200));else opacity(value);
        }else{
            float shift=value+extent(axis)/2f-center(selected,axis);
            for(Item i:selection){
                float p=center(i,axis),half=span(i,axis)/2f;
                shift=clamp(shift,half-p,extent(axis)-half-p);
            }
            for(Item i:selection)move(i,axis,center(i,axis)+shift);
            requestLayout();
        }
        select(selected);
    }
    private void typeValue(int axis){
        if(selected==null)return;
        android.widget.EditText field=new android.widget.EditText(getContext());
        field.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|
            (axis>=2?android.text.InputType.TYPE_NUMBER_FLAG_SIGNED:0));
        field.setText(String.valueOf(numberAt(axis)));field.selectAll();
        String[] titles={"Tamanho • 40 a 200%","Opacidade • 10 a 100%","X • centro = 0 px","Y • centro = 0 px"};
        android.app.AlertDialog dialog=ForjaVisual.dialog(getContext()).setTitle(titles[axis]).setView(field)
            .setNegativeButton("Cancelar",null).setPositiveButton("Aplicar",null).create();
        dialog.setOnShowListener(d->dialog.getButton(-1).setOnClickListener(v->{
            try{
                int n=Integer.parseInt(field.getText().toString());
                if(axis==0&&(n<40||n>200)||axis==1&&(n<10||n>100))throw new NumberFormatException();
                adjust(axis,n,true);dialog.dismiss();
            }catch(NumberFormatException bad){field.setError("Informe um valor válido.");}
        }));
        ForjaVisual.showDialog(dialog);
    }
    private android.widget.Button step(int axis,int delta){
        android.widget.Button b=ForjaVisual.editorAction(getContext(),delta<0?"−":"+",()->{
            if(selected!=null)adjust(axis,numberAt(axis)+delta,true);
        });
        b.setContentDescription((delta<0?"Diminuir ":"Aumentar ")+axes[axis]);
        b.setTextSize(17);
        Runnable repeat=new Runnable(){
            public void run(){
                if(!editing||selected==null||!b.isPressed()||!b.isShown())return;
                adjust(axis,numberAt(axis)+delta,false);b.postDelayed(this,70);
            }
        };
        b.setOnLongClickListener(v->{checkpoint();b.post(repeat);return true;});
        b.setOnTouchListener((v,event)->{if(event.getActionMasked()!=MotionEvent.ACTION_MOVE)b.removeCallbacks(repeat);return false;});
        return b;
    }
    private void precise(android.widget.LinearLayout bar){
        View sizeSlider=bar.getChildAt(1),opacitySlider=bar.getChildAt(3);
        bar.removeAllViews();
        for(int k=0;k<4;k++){
            int axis=k;
            android.widget.LinearLayout row=new android.widget.LinearLayout(getContext());
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.addView(step(k,-1),dp(35),-1);
            values[k]=ForjaVisual.editorAction(getContext(),"",()->typeValue(axis));
            row.addView(values[k],new android.widget.LinearLayout.LayoutParams(0,-1,1));
            if(k<2)row.addView(k==0?sizeSlider:opacitySlider,new android.widget.LinearLayout.LayoutParams(0,-1,1.3f));
            row.addView(step(k,1),dp(35),-1);
            bar.addView(row,new android.widget.LinearLayout.LayoutParams(-1,dp(32)));
        }
    }
    private void align(){
        String[] modes={"Alinhar na horizontal","Alinhar na vertical","Distribuir em X","Distribuir em Y",
            "Centralizar em X","Centralizar em Y","Espelhar em X","Espelhar em Y",grid?"Ocultar grade":"Mostrar grade"};
        ForjaVisual.dialog(getContext()).setTitle("Posição e alinhamento").setItems(modes,(d,n)->{
            if(!editing||selected==null)return;
            if(n==8){grid=!grid;invalidate();return;}
            if(!movable())return;
            int axis=n<2?3-n:2+n%2;
            ArrayList<Item> list=new ArrayList<>(selection);
            list.sort((a,b)->Float.compare(center(a,axis),center(b,axis)));
            Item first=list.get(0),last=list.get(list.size()-1);
            float low=center(first,axis)-span(first,axis)/2f,high=center(last,axis)+span(last,axis)/2f;
            if(n==4||n==5){
                for(Item i:list){
                    low=Math.min(low,center(i,axis)-span(i,axis)/2f);
                    high=Math.max(high,center(i,axis)+span(i,axis)/2f);
                }
                adjust(axis,Math.round(numberAt(axis)+(extent(axis)-high-low)/2f),true);return;
            }
            if(n<4&&list.size()<(n<2?2:3)){
                android.widget.Toast.makeText(getContext(),n<2?"Selecione dois ou mais botões.":"Selecione três ou mais botões.",0).show();return;
            }
            checkpoint();
            float position=low,gap=high-low,anchor=center(selected,axis);
            for(Item i:list)gap-=span(i,axis);
            gap/=Math.max(1,list.size()-1);
            for(Item i:list){
                move(i,axis,n<2?anchor:n<4?position+span(i,axis)/2f:extent(axis)-center(i,axis));
                position+=span(i,axis)+gap;
            }
            requestLayout();select(selected);
        }).show();
    }
    void tools(android.widget.LinearLayout bar,Runnable profile,Runnable functions,Runnable single,Runnable add,java.util.function.Consumer<String> duplicate){
        android.widget.LinearLayout row=new android.widget.LinearLayout(getContext());
        precise(bar);
        bar.addView(row,new android.widget.LinearLayout.LayoutParams(-1,dp(34)));
        Runnable catalog=()->ForjaVisual.dialog(getContext()).setTitle("Salvar layout e adicionar")
            .setItems(new String[]{"Comando do jogo","Combinação ou sequência","Funções do Forja"},(d,n)->{
                if(editing)(n==0?single:n==1?add:functions).run();
            }).setNegativeButton("Cancelar",null).show();
        Runnable[] run={()->choose(true,catalog),()->choose(false,catalog),()->{
            if(selected==null)return;
            String[] options={"Desfazer","Refazer",selected.locked?"Desbloquear posição":"Bloquear posição",
                "Área de toque","Salvar e adicionar botão","Salvar e duplicar comando","Desagrupar","Posição e alinhamento","Salvar como perfil","Salvar e escolher funções"};
            ForjaVisual.dialog(getContext()).setTitle("Editar layout").setItems(options,(dialog,k)->{
                if(!editing||selected==null)return;
                switch(k){
                    case 0:history(true);break;
                    case 1:history(false);break;
                    case 2:
                        checkpoint();boolean lock=!selected.locked;
                        for(Item i:selection)i.locked=lock;
                        select(selected);break;
                    case 3:
                        ForjaVisual.dialog(getContext()).setTitle("Margem de toque")
                            .setSingleChoiceItems(new String[]{"Original","+4 dp","+8 dp","+12 dp"},selected.padding/4,(d,n)->{
                                d.dismiss();if(!editing)return;
                                checkpoint();for(Item i:selection)i.padding=4*n;
                            }).show();break;
                    case 4:catalog.run();break;
                    case 5:duplicate.accept(selected.id);break;
                    case 7:align();break;
                    case 8:profile.run();break;
                    case 9:functions.run();break;
                    case 6:checkpoint();for(Item i:selection)i.group=0;selection.clear();select(selected);break;
                }
            }).setNegativeButton("Cancelar",null).show();
        }};
        String[] names={"Grupo","Adicionar/remover","Mais"};
        for(int n=0;n<run.length;n++){
            android.widget.Button b=ForjaVisual.editorAction(getContext(),names[n],run[n]);
            b.setPadding(0,0,0,0);b.setTextSize(10);
            row.addView(b,new android.widget.LinearLayout.LayoutParams(0,-1,n==1?1.9f:1));
        }
    }
    void size(int value){
        if(!editing||selected==null)return;
        float factor=(float)value/(origins.containsKey(selected)?origins.get(selected)[0]:selected.size);
        for(Item i:selection){
            float base=origins.containsKey(i)?origins.get(i)[0]:i.size;
            i.size=Math.round(clamp(base*factor,40,200));appearance(i);
        }
        displayValues();invalidate();
    }
    void opacity(int value){
        if(!editing||selected==null)return;
        for(Item i:selection){i.opacity=(int)clamp(value,10,100);appearance(i);}
        displayValues();invalidate();
    }
    void defaults(){
        if(!editing)return;
        checkpoint();
        for(Item i:items.values()){
            i.x=i.y=-1f;i.size=i.defaultSize;i.opacity=i.defaultOpacity;
            i.hidden=i.locked=false;i.padding=i.group=0;appearance(i);
        }
        refreshVisibility();selectFirst();
    }
    private void startDrag(float x,float y){
        startX=x;startY=y;dragging=false;origins.clear();
        for(Item i:selection){
            View v=i.view;
            origins.put(i,new float[]{v.getLeft()-insetLeft,v.getTop()-insetTop});
        }
    }
    private void drag(float x,float y){
        float dx=x-startX,dy=y-startY;
        if(!dragging&&Math.abs(dx)+Math.abs(dy)<dp(3))return;
        int w=availableWidth(),h=availableHeight();
        float left=-w,top=-h,right=w,bottom=h;
        for(Item i:selection){
            if(i.locked||!origins.containsKey(i))return;
            float[] p=origins.get(i);
            left=Math.max(left,-p[0]);
            top=Math.max(top,-p[1]);
            right=Math.min(right,w-p[0]-i.view.getWidth());
            bottom=Math.min(bottom,h-p[1]-i.view.getHeight());
        }
        if(!dragging){checkpoint();dragging=true;}
        dx=clamp(dx,left,right);dy=clamp(dy,top,bottom);
        for(Item i:selection){
            float[] p=origins.get(i);View v=i.view;
            i.x=(p[0]+dx+v.getWidth()/2f)/w;i.y=(p[1]+dy+v.getHeight()/2f)/h;
        }
        requestLayout();invalidate();displayValues();
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent e){return editing||super.onInterceptTouchEvent(e);}
    @Override public boolean onTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        if(!editing){
            // Only expand a target when normal child hit-testing missed.
            if(action==MotionEvent.ACTION_DOWN){
                setTouchDelegate(null);
                float best=Float.MAX_VALUE;View nearest=null;
                for(Item i:items.values()){
                    View v=i.view;if(i.padding==0||v.getVisibility()!=VISIBLE)continue;
                    float dx=Math.max(0,Math.max(v.getLeft()-e.getX(),e.getX()-v.getRight()));
                    float dy=Math.max(0,Math.max(v.getTop()-e.getY(),e.getY()-v.getBottom()));
                    float distance=dx*dx+dy*dy;
                    if(distance<best&&distance<=dp(i.padding)*dp(i.padding)){best=distance;nearest=v;}
                }
                if(nearest!=null){
                    android.graphics.Rect rect=new android.graphics.Rect();nearest.getHitRect(rect);rect.inset(-dp(12),-dp(12));
                    setTouchDelegate(new android.view.TouchDelegate(rect,nearest));
                }
            }
            return super.onTouchEvent(e);
        }
        if(action==MotionEvent.ACTION_DOWN){
            ArrayList<Item> order=new ArrayList<>(items.values());pointer=-1;
            for(int k=order.size()-1;k>=0;k--){
                Item i=order.get(k);View v=i.view;
                if(v.getVisibility()!=VISIBLE||e.getX()<v.getLeft()||e.getX()>v.getRight()||e.getY()<v.getTop()||e.getY()>v.getBottom())continue;
                if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
                pointer=e.getPointerId(0);select(i);startDrag(e.getX(),e.getY());break;
            }
        }else if(action==MotionEvent.ACTION_MOVE&&pointer>=0){
            int n=e.findPointerIndex(pointer);if(n>=0)drag(e.getX(n),e.getY(n));
        }else if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL||
            (action==MotionEvent.ACTION_POINTER_UP&&e.getPointerId(e.getActionIndex())==pointer)){
            pointer=-1;dragging=false;invalidate();
            if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
        }
        return true;
    }
    @Override protected void dispatchDraw(Canvas canvas){
        super.dispatchDraw(canvas);
        if(!editing)return;
        for(Item i:selection){
            View v=i.view;
            if(v.getVisibility()==VISIBLE)canvas.drawRect(v.getLeft(),v.getTop(),v.getRight(),v.getBottom(),outline);
        }
        if(grid){
            float cx=insetLeft+availableWidth()/2f,cy=insetTop+availableHeight()/2f;
            int interval=Math.max(1,dp(16));
            outline.setAlpha(55);
            for(float x=cx%interval;x<getWidth();x+=interval)canvas.drawLine(x,0,x,getHeight(),outline);
            for(float y=cy%interval;y<getHeight();y+=interval)canvas.drawLine(0,y,getWidth(),y,outline);
            outline.setAlpha(255);
        }
        if(dragging||grid){
            float x=insetLeft+availableWidth()/2f,y=insetTop+availableHeight()/2f;
            outline.setAlpha(110);canvas.drawLine(x,0,x,getHeight(),outline);canvas.drawLine(0,y,getWidth(),y,outline);outline.setAlpha(255);
        }
    }
