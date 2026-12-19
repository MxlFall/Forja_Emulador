package com.mxlfall.forjaemulador;

import java.nio.file.*;
import java.util.*;

public final class RootMigration109Test {
    static void eq(Object expected,Object got){if(!Objects.equals(expected,got))throw new AssertionError("Expected "+expected+", got "+got);}
    static void reject(Runnable run){try{run.run();throw new AssertionError("Accepted invalid path");}catch(IllegalArgumentException expected){}}
    public static void main(String[] args)throws Exception{
        RootMigration109.Plan visible=new RootMigration109.Plan("primary:Documents/.Forja",true);
        eq("primary:Documents",visible.parent);eq("primary:Documents/Forja",visible.next);
        eq("primary:Documents/Forja/Nintendo/N64/Jogo.z64",visible.document("primary:Documents/.Forja/Nintendo/N64/Jogo.z64"));
        eq("primary:Documents/.Forja2/Jogo.z64",visible.document("primary:Documents/.Forja2/Jogo.z64"));
        eq("1234-ABCD:Documents/.Forja/Jogo.z64",visible.document("1234-ABCD:Documents/.Forja/Jogo.z64"));
        RootMigration109.Plan hidden=new RootMigration109.Plan("1234-ABCD:Documents/Forja",false);
        eq("1234-ABCD:Documents/.Forja/RPG Maker/日本語",hidden.document("1234-ABCD:Documents/Forja/RPG Maker/日本語"));
        reject(()->new RootMigration109.Plan("primary:Documents/../.Forja",true));
        reject(()->new RootMigration109.Plan("primary:Documents/Forja/",false));
        reject(()->new RootMigration109.Plan("primary:.Forja",true));
        reject(()->new RootMigration109.Plan("primary:Documents/.Forja",false));
        reject(()->new RootMigration109.Plan("primary:Documents/Forja/Subfolder",true));
        reject(()->visible.document("primary:Documents/.Forja/../../Android/data"));
        RootMigration109.Recovery cancel=RootMigration109.Recovery.CANCEL_BEFORE_RENAME;
        RootMigration109.Recovery finish=RootMigration109.Recovery.FINISH_RENAME;
        RootMigration109.Recovery block=RootMigration109.Recovery.BLOCK;
        eq(cancel,RootMigration109.recover(true,true,false,true,false,false));
        eq(finish,RootMigration109.recover(true,false,true,false,true,false));
        eq(finish,RootMigration109.recover(true,false,true,false,true,true));
        eq(block,RootMigration109.recover(true,true,true,true,false,false));
        eq(block,RootMigration109.recover(true,false,false,false,false,false));
        eq(block,RootMigration109.recover(true,false,true,false,false,false));
        eq(block,RootMigration109.recover(false,false,true,false,true,false));
        eq(block,RootMigration109.recover(true,true,false,true,false,true));
        Path parent=Files.createTempDirectory("forja-rename-test");
        try{
            Path original=Files.createDirectory(parent.resolve(".Forja"));
            Files.write(original.resolve(".nomedia"),new byte[0]);
            Files.write(original.resolve("save"),new byte[]{1,2,3,4});
            Files.write(original.resolve(".migration-marker"),new byte[]{44,55});
            eq(cancel,RootMigration109.recover(true,Files.exists(original),Files.exists(parent.resolve("Forja")),true,false,false));
            Path renamed=Files.move(original,parent.resolve("Forja"));
            eq(finish,RootMigration109.recover(true,Files.exists(original),Files.exists(renamed),false,Arrays.equals(Files.readAllBytes(renamed.resolve(".migration-marker")),new byte[]{44,55}),false));
            eq(true,Files.exists(renamed.resolve(".nomedia")));
            eq(true,Arrays.equals(new byte[]{1,2,3,4},Files.readAllBytes(renamed.resolve("save"))));
            Files.createDirectory(original);
            eq(block,RootMigration109.recover(true,true,true,false,true,true));
        }finally{try(java.util.stream.Stream<Path> paths=Files.walk(parent)){for(Path p:paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.delete(p);}}
        String uri="content://"+RootMigration109.AUTHORITY+"/document/primary%3ADocuments%2F.Forja%2Fmulti.zip";
        String target=uri.replace(".Forja","Forja");
        String member="folder/Game | One.z64";
        String id=RootMigration109.gameId("n64",uri,member);
        eq("saf53:n64:"+target+"\n"+member,RootMigration109.migratedGameId("n64",uri,target,id,member));
        eq("saf53:n64:"+target,RootMigration109.migratedGameId("n64",uri,target,RootMigration109.gameId("n64",uri),member));
        eq(false,RootMigration109.controlScopes("n64",uri,id).equals(RootMigration109.controlScopes("n64",uri)));
        eq(false,RootMigration109.profileLinks("n64",uri,id).equals(RootMigration109.profileLinks("n64",uri)));
        reject(()->RootMigration109.gameId("vn",uri,member));
        reject(()->RootMigration109.gameId("n64",uri,"../Game.z64"));
        reject(()->RootMigration109.migratedGameId("n64",uri,target,id,"Other.z64"));
        journal();
        privateMoves();
        typedPreferences();
        fileEdits();
        System.out.println("PASS: root boundaries, SD/primary, conflicts, restart decision, marker and byte preservation");
    }
    private static void journal()throws Exception{
        Path area=Files.createTempDirectory("forja-journal");
        try{
            Path docs=Files.createDirectory(area.resolve("Documents")),privateDir=Files.createDirectory(area.resolve("private"));
            Path original=Files.createDirectory(docs.resolve(".Forja"));
            Path save=Files.write(original.resolve("southpark.save"),new byte[]{22,11,1});
            Files.createFile(original.resolve(".nomedia"));
            java.io.File file=privateDir.resolve("migration").toFile();
            RootMigration109.Plan plan=new RootMigration109.Plan("primary:Documents/.Forja",true);
            RootMigrationJournal109 tx=RootMigrationJournal109.create(plan,"old-tree","parent-tree",new byte[]{1,4,9});
            tx.prepare(docs.toFile(),file);
            RootMigrationJournal109 before=RootMigrationJournal109.read(file);
            eq(RootMigration109.Recovery.CANCEL_BEFORE_RENAME,before.inspect(docs.toFile()));
            before.cancel(docs.toFile(),file);
            eq(false,file.exists());eq(true,Files.exists(save));
            tx=RootMigrationJournal109.create(plan,"old-tree","parent-tree",new byte[]{1,4,9});
            tx.prepare(docs.toFile(),file);
            Path renamed=Files.move(original,docs.resolve("Forja"));
            RootMigrationJournal109 recovered=RootMigrationJournal109.read(file);
            eq(RootMigration109.Recovery.FINISH_RENAME,recovered.inspect(docs.toFile()));
            eq(true,Arrays.equals(new byte[]{1,4,9},recovered.payload));eq("parent-tree",recovered.nextTree);
            try{recovered.cancel(docs.toFile(),file);throw new AssertionError("Cancelled moved root");}catch(java.io.IOException expected){}
            RootMigrationJournal109 published=recovered.publish(docs.toFile(),file);
            eq(true,RootMigrationJournal109.read(file).published);
            Files.createDirectory(original);
            eq(RootMigration109.Recovery.BLOCK,published.inspect(docs.toFile()));
            try{published.acknowledge(docs.toFile(),file);throw new AssertionError("Acknowledged two roots");}catch(java.io.IOException expected){}
            Files.delete(original);
            published.acknowledge(docs.toFile(),file);
            eq(false,file.exists());eq(true,Files.exists(renamed.resolve(".nomedia")));
            eq(true,Arrays.equals(new byte[]{22,11,1},Files.readAllBytes(renamed.resolve("southpark.save"))));
            try(java.util.stream.Stream<Path> children=Files.list(renamed)){eq(2L,children.count());}
        }finally{try(java.util.stream.Stream<Path> paths=Files.walk(area)){for(Path p:paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.delete(p);}}
    }
    private static void privateMoves()throws Exception{
        String oldUri="content://com.android.externalstorage.documents/document/primary%3ADocuments%2F.Forja%2FGame";
        String newUri="content://com.android.externalstorage.documents/document/primary%3ADocuments%2FForja%2FGame";
        Path base=Files.createTempDirectory("forja-private-moves");
        try{
            for(String system:List.of("vn","rpgm","nes","snes","n64")){
                Map<String,String> before=RootMigration109.privateRoots(system,oldUri),after=RootMigration109.privateRoots(system,newUri);
                eq(before.keySet(),after.keySet());
                eq(system.equals("vn")||system.equals("rpgm")?2:0,before.size());
                eq(!RootMigration109.controlScopes(system,oldUri).equals(RootMigration109.controlScopes(system,newUri)),true);
                eq(RootMigration109.profileLinks(system,oldUri).keySet(),RootMigration109.profileLinks(system,newUri).keySet());
                for(String scope:before.keySet()){
                    Path old=Files.createDirectories(base.resolve(before.get(scope)));
                    Path save=Files.write(old.resolve("current.save"),new byte[]{3,7,9});
                    String token=UUID.randomUUID().toString();
                    RootMigrationData109 move=new RootMigrationData109(before.get(scope),after.get(scope),token);
                    eq(true,move.required(base.toFile()));
                    move.cancelIfPrepared(base.toFile()); // intent persisted, marker not yet created
                    eq(true,move.prepare(base.toFile()));move.cancelIfPrepared(base.toFile());
                    eq(true,move.prepare(base.toFile()));eq(true,Files.exists(save));
                    move.move(base.toFile());move.move(base.toFile()); // interrupted just after move
                    eq(false,Files.exists(old));eq(true,Files.exists(base.resolve(after.get(scope)).resolve("current.save")));
                    move.finish(base.toFile());
                    Path newest=Files.write(base.resolve(after.get(scope)).resolve("current.save"),new byte[]{8,2,1});
                    RootMigrationData109 reverse=new RootMigrationData109(after.get(scope),before.get(scope),UUID.randomUUID().toString());
                    eq(true,reverse.prepare(base.toFile()));reverse.move(base.toFile());reverse.finish(base.toFile());
                    eq(true,Arrays.equals(new byte[]{8,2,1},Files.readAllBytes(save)));eq(false,Files.exists(newest));
                    Path conflict=Files.createDirectories(base.resolve(after.get(scope)));
                    Files.write(conflict.resolve("older.save"),new byte[]{99});
                    try{new RootMigrationData109(before.get(scope),after.get(scope),UUID.randomUUID().toString()).prepare(base.toFile());throw new AssertionError("Overwritten private data");}catch(java.io.IOException expected){}
                    eq(true,Arrays.equals(new byte[]{99},Files.readAllBytes(conflict.resolve("older.save"))));
                }
            }
        }finally{try(java.util.stream.Stream<Path> paths=Files.walk(base)){for(Path p:paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.delete(p);}}
    }
    private static void fileEdits()throws Exception{
        Path root=Files.createTempDirectory("forja-metadata-edits");
        try{
            byte[] original={11,22,33},replacement={44,55,66};
            Path old=Files.write(root.resolve("old.json"),original),next=root.resolve("new.json");
            RootMigrationFile109 edit=RootMigrationFile109.prepare(root.toFile(),"old.json","new.json",original,replacement);
            java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
            edit.writePlan(new java.io.DataOutputStream(bytes));
            edit=RootMigrationFile109.readPlan(new java.io.DataInputStream(new java.io.ByteArrayInputStream(bytes.toByteArray())));
            // Interrupted after the destination was published but before removing the original.
            Files.write(next,replacement);
            edit.apply(root.toFile());edit.apply(root.toFile());
            eq(false,Files.exists(old));eq(true,Arrays.equals(replacement,Files.readAllBytes(next)));
            RootMigrationFile109 inPlace=RootMigrationFile109.prepare(root.toFile(),"new.json","new.json",replacement,original);
            inPlace.apply(root.toFile());inPlace.apply(root.toFile());
            eq(true,Arrays.equals(original,Files.readAllBytes(next)));
            Path conflict=Files.write(old,new byte[]{99});
            try{RootMigrationFile109.prepare(root.toFile(),"new.json","old.json",original,replacement);throw new AssertionError("Accepted file conflict");}catch(java.io.IOException expected){}
            eq(true,Arrays.equals(new byte[]{99},Files.readAllBytes(conflict)));
            Files.delete(conflict);
            RootMigrationFile109 changed=RootMigrationFile109.prepare(root.toFile(),"new.json","old.json",original,replacement);
            Files.write(next,new byte[]{7});
            try{changed.apply(root.toFile());throw new AssertionError("Changed original overwritten");}catch(java.io.IOException expected){}
            eq(true,Arrays.equals(new byte[]{7},Files.readAllBytes(next)));eq(false,Files.exists(old));
        }finally{try(java.util.stream.Stream<Path> paths=Files.walk(root)){for(Path p:paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.delete(p);}}
    }
    private static void typedPreferences(){
        Map<String,Object> values=Map.of("float",0.7f,"bool",true,"long",12345678901L,"set",Set.of("a","b"),"string","perfil");
        eq(RootMigrationPreferences109.Action.WRITE_DESTINATION,RootMigrationPreferences109.decide(values,values,Map.of()));
        eq(RootMigrationPreferences109.Action.CLEAR_SOURCE,RootMigrationPreferences109.decide(values,values,values));
        eq(RootMigrationPreferences109.Action.COMPLETE,RootMigrationPreferences109.decide(values,Map.of(),values));
        eq(RootMigrationPreferences109.Action.COMPLETE,RootMigrationPreferences109.decide(Map.of(),Map.of(),Map.of()));
        try{RootMigrationPreferences109.decide(values,values,Map.of("long",99L));throw new AssertionError("Overwrote preferences");}catch(IllegalStateException expected){}
        try{RootMigrationPreferences109.decide(values,Map.of(),Map.of());throw new AssertionError("Preferences lost");}catch(IllegalStateException expected){}
        Map<String,String> links=new LinkedHashMap<>(Map.of("old","profile-a","other","profile-b"));
        Map<String,String> mapping=Map.of("old","new","missing","absent");
        Map<String,String> expected=new LinkedHashMap<>();expected.put("old","profile-a");expected.put("missing",null);
        Map<String,String> next=RootMigrationPreferences109.links(links,mapping,expected);
        eq(Map.of("new","profile-a","other","profile-b"),next);
        eq(next,RootMigrationPreferences109.links(next,mapping,expected));
        eq("profile-a",links.get("old"));
        try{RootMigrationPreferences109.links(Map.of("old","profile-a","new","profile-c"),mapping,expected);throw new AssertionError("Overwrote profile link");}catch(IllegalStateException valid){}
    }
}
