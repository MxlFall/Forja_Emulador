package com.mxlfall.forjaemulador;

/** Debug only. A saved phase cannot stand in for the checks preceding it. */
final class SmokeProgress164 {
    static void require(int phase,int passed,int orientation,long deadline,long now){
        if(phase<0||phase>14||passed!=(1<<(phase/2))-1)
            throw new AssertionError("Invalid smoke phase or missing engine checks");
        if(orientation!=1&&orientation!=2)throw new AssertionError("Invalid smoke orientation");
        if(deadline<=now||deadline-now>120000)throw new AssertionError("Invalid smoke deadline for phase "+phase);
    }
}
