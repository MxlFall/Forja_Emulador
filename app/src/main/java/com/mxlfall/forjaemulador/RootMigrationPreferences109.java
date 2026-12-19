package com.mxlfall.forjaemulador;

import java.util.*;

/** Pure, typed rules for copying and then removing old per-game preferences. */
final class RootMigrationPreferences109 {
    enum Action { WRITE_DESTINATION, CLEAR_SOURCE, COMPLETE }
    static <T> Action decide(Map<String,T> expected,Map<String,T> source,Map<String,T> destination){
        Objects.requireNonNull(expected);Objects.requireNonNull(source);Objects.requireNonNull(destination);
        if(!source.isEmpty()&&!source.equals(expected))throw new IllegalStateException("Source preferences changed");
        if(!destination.isEmpty()&&!destination.equals(expected))throw new IllegalStateException("Destination preferences conflict");
        if(source.isEmpty()){
            if(!destination.equals(expected))throw new IllegalStateException("Missing source preferences");
            return Action.COMPLETE;
        }
        return destination.equals(expected)?Action.CLEAR_SOURCE:Action.WRITE_DESTINATION;
    }

    /**
     * Profile links belong to one shared store. Rekey them in one atomic
     * document update, rather than copying selections and leaving stale links.
     * expected contains the preflight selections, including absent ones.
     */
    static Map<String,String> links(Map<String,String> current,Map<String,String> mapping,Map<String,String> expected){
        if(!mapping.keySet().equals(expected.keySet())||new HashSet<>(mapping.values()).size()!=mapping.size())
            throw new IllegalArgumentException("Ambiguous profile link plan");
        Map<String,String> next=new LinkedHashMap<>(current);
        for(Map.Entry<String,String> pair:mapping.entrySet()){
            String old=pair.getKey(),dest=pair.getValue(),value=expected.get(old);
            if(old.equals(dest)||mapping.containsKey(dest))throw new IllegalArgumentException("Cyclic profile link plan");
            String before=current.get(old),after=current.get(dest);
            if(before!=null&&!Objects.equals(value,before)||after!=null&&!Objects.equals(value,after))
                throw new IllegalStateException("Profile selection conflict");
            if(value!=null&&before==null&&after==null)throw new IllegalStateException("Profile selection missing");
            if(value!=null)next.put(dest,value);
            next.remove(old);
        }
        return next;
    }
}
