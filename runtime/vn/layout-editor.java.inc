    // One draft per editing session. No profile or input mapping is changed
    // until the user saves. A drag or slider gesture creates one undo step.
    private final java.util.LinkedHashSet<Item> selection=new java.util.LinkedHashSet<>();
    private final java.util.ArrayDeque<Map<Item,float[]>> undo=new java.util.ArrayDeque<>(),redo=new java.util.ArrayDeque<>();
    private final Map<Item,float[]> origins=new LinkedHashMap<>();
    private float startX,startY;
    private boolean dragging;

    private Map<Item,float[]> draft(){
        Map<Item,float[]> copy=new LinkedHashMap<>();
        for(Item i:items.values())copy.put(i,new float[]{i.x,i.y,i.size,i.opacity,i.locked?1:0,i.hidden?1:0,i.padding});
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
            i.x=a[0];i.y=a[1];i.size=(int)a[2];i.opacity=(int)a[3];i.locked=a[4]>0;i.hidden=a[5]>0;i.padding=(int)a[6];
            appearance(i);
        }
        refreshVisibility();selectFirst();
    }
    private void selectFirst(){
        selection.clear();selected=null;
        for(Item i:items.values())if(i.enabled&&!i.hidden){select(i);break;}
    }
    private void select(Item i){
        if(!selection.contains(i)){selection.clear();selection.add(i);}
        selected=i;
        String name=selection.size()>1?selection.size()+" botões":i.label;
        if(listener!=null)listener.changed(name+(i.locked?" • fixo":""),i.size,i.opacity);
        invalidate();
    }
    private void choose(boolean group){
        ArrayList<Item> available=new ArrayList<>();
        for(Item i:items.values())if(i.enabled&&(group?!i.hidden:!"forja".equals(i.id)))available.add(i);
        String[] names=new String[available.size()];boolean[] checked=new boolean[names.length];
        for(int k=0;k<names.length;k++){
            Item i=available.get(k);names[k]=i.label;
            checked[k]=group?selection.contains(i):!i.hidden;
        }
        ForjaVisual.dialog(getContext()).setTitle(group?"Selecionar em grupo":"Botões visíveis no layout")
            .setMultiChoiceItems(names,checked,(d,k,on)->checked[k]=on)
            .setPositiveButton("Aplicar",(d,w)->{
                if(!editing)return;
                if(group){
                    selection.clear();
                    for(int k=0;k<checked.length;k++)if(checked[k])selection.add(available.get(k));
                    if(selection.isEmpty())selectFirst();else select(selection.iterator().next());
                }else{
                    checkpoint();
                    for(int k=0;k<checked.length;k++)available.get(k).hidden=!checked[k];
                    refreshVisibility();selectFirst();
                }
            }).setNegativeButton("Cancelar",null).show();
    }
    void tools(android.widget.LinearLayout bar,Runnable add,java.util.function.Consumer<String> duplicate){
        android.widget.LinearLayout row=new android.widget.LinearLayout(getContext());
        bar.addView(row,new android.widget.LinearLayout.LayoutParams(-1,dp(34)));
        Runnable[] run={()->choose(true),()->choose(false),()->{
            if(selected==null)return;
            String[] options={"Desfazer","Refazer",selected.locked?"Desbloquear posição":"Bloquear posição",
                "Área de toque","Salvar e adicionar botão","Salvar e duplicar comando","Desagrupar"};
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
                    case 4:add.run();break;
                    case 5:duplicate.accept(selected.id);break;
                    case 6:selection.clear();select(selected);break;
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
        float factor=value/(origins.containsKey(selected)?origins.get(selected)[0]:selected.size);
        for(Item i:selection){
            float base=origins.containsKey(i)?origins.get(i)[0]:i.size;
            i.size=Math.round(clamp(base*factor,40,200));appearance(i);
        }
        invalidate();
    }
    void opacity(int value){
        if(!editing||selected==null)return;
        for(Item i:selection){i.opacity=(int)clamp(value,10,100);appearance(i);}
        invalidate();
    }
    void defaults(){
        if(!editing)return;
        checkpoint();
        for(Item i:items.values()){
            i.x=i.y=-1f;i.size=i.defaultSize;i.opacity=i.defaultOpacity;
            i.hidden=i.locked=false;i.padding=0;appearance(i);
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
        requestLayout();invalidate();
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
        if(dragging){
            float x=insetLeft+availableWidth()/2f,y=insetTop+availableHeight()/2f;
            outline.setAlpha(110);canvas.drawLine(x,0,x,getHeight(),outline);canvas.drawLine(0,y,getWidth(),y,outline);outline.setAlpha(255);
        }
    }
