package com.mxlfall.forja;

public final class RetroPadRouter132Test {
    private static void eq(int actual,int expected){if(actual!=expected)throw new AssertionError(actual+" != "+expected);}
    private static void eq(float actual,float expected){if(!Float.isFinite(actual)||Math.abs(actual-expected)>0.0001f)throw new AssertionError(actual+" != "+expected);}
    public static void main(String[] args){
        RetroPadRouter132 r=new RetroPadRouter132();
        eq(r.route(11,false,false,true),0);eq(r.route(-1,true,false,true),0);
        eq(r.route(11,true,false,false),0);eq(r.first(),-1);
        eq(r.route(11,true,false,true),1);eq(r.route(22,true,false,true),2);
        eq(r.route(33,true,false,true),0);eq(r.route(22,true,false,false),2);
        eq(r.forget(22),2);eq(r.first(),11);eq(r.second(),-1);
        eq(r.route(33,true,false,true),2);eq(r.forget(11),1);eq(r.second(),33);
        eq(r.route(44,true,false,true),1);eq(r.route(33,false,false,true),0);
        r.reset();eq(r.route(10,true,true,true),2);eq(r.route(20,true,true,true),0);eq(r.first(),-1);
        eq(r.forget(99),0);eq(r.forget(10),2);eq(r.route(20,true,true,true),2);
        eq(RetroPadRouter132.axis(.02f,-1,1,.05f,false),0f);
        eq(RetroPadRouter132.axis(.5f,-2,1,0,false),.5f);
        eq(RetroPadRouter132.axis(-1,-2,1,0,false),-.5f);
        eq(RetroPadRouter132.axis(2,-1,1,0,false),1f);
        eq(RetroPadRouter132.axis(Float.NaN,-1,1,0,false),0f);
        eq(RetroPadRouter132.axis(0,-1,1,0,true),.5f);
        eq(RetroPadRouter132.axis(-1,-1,1,0,true),0f);
        eq(RetroPadRouter132.axis(1,0,0,0,true),0f);
        System.out.println("PS1 port ownership, third pad, touch-first, disconnect, release and axis normalization PASS");
    }
}
