    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        int aw=availableWidth(),ah=availableHeight();
        Map<String,ForjaPositions154.Box> boxes=new LinkedHashMap<>();
        for(Item i:items.values()){
            View v=i.view;if(v.getVisibility()==GONE)continue;
            int w=v.getMeasuredWidth(),h=v.getMeasuredHeight();
            float cx=i.x>=0?i.x*aw:i.launcher?aw/2f+dp(i.centerOffset):i.right?aw-dp(i.edgeX)-w/2f:dp(i.edgeX)+w/2f;
            float cy=i.y>=0?i.y*ah:i.launcher?dp(i.top)+h/2f:ah-dp(i.bottom)-h/2f;
            boxes.put(i.id,new ForjaPositions154.Box(i.id,w,h,Math.round(cx-w/2f),Math.round(cy-h/2f),i.x>=0||i.y>=0));
        }
        new ForjaPositions154(aw,ah,getResources().getDisplayMetrics().density,boxes).arrange();
        for(Item i:items.values()){
            if(i.view.getVisibility()==GONE)continue;
            ForjaPositions154.Box box=boxes.get(i.id);
            int x=insetLeft+box.x,y=insetTop+box.y;
            i.view.layout(x,y,x+box.w,y+box.h);
        }
    }
