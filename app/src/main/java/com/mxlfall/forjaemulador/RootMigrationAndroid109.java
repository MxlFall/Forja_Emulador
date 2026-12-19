package com.mxlfall.forjaemulador;

import android.content.ContentResolver;
import android.content.Context;
import android.content.UriPermission;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.io.File;
import java.io.IOException;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;

/** Android-specific SAF adapter for the journaled, same-parent rename. */
final class RootMigrationAndroid109 {
    private RootMigrationAndroid109(){}
    static Uri rewrite(Uri source,RootMigration109.Plan plan,Uri parentTree)throws IOException{
        if(source==null||!"content".equals(source.getScheme())||!RootMigration109.AUTHORITY.equals(source.getAuthority()))return source;
        try{
            String document=DocumentsContract.getDocumentId(source);
            if(!plan.containsPrevious(document))return source;
            checkParent(parentTree,plan);
            return DocumentsContract.buildDocumentUriUsingTree(parentTree,plan.document(document));
        }catch(RuntimeException ex){throw new IOException("Referência de documento inválida",ex);}
    }
    /**
     * Generate the authoritative launcher rows from the current inventory.
     * A game outside the moving root may not borrow a migrated entry.
     * Preserve archive-member-qualified identifiers rather than coalescing
     * all members of a multi-ROM archive into one record.
     */
    static JSONArray rows(JSONArray inventory,RootMigration109.Plan plan,Uri parentTree)throws Exception{
        checkParent(parentTree,plan);
        if(inventory.length()>4096)throw new IOException("Biblioteca acima do limite de migração");
        JSONArray result=new JSONArray();
        Set<String> current=new HashSet<>(),destinations=new HashSet<>();
        for(int i=0;i<inventory.length();i++){
            JSONObject game=inventory.getJSONObject(i);
            if(game.optBoolean("demo"))continue;
            String id=game.getString("id"),system=game.getString("system");
            if(id.isEmpty()||id.length()>8192||!current.add(id))throw new IOException("Identidade duplicada");
            String source=game.optString("sourceUri53",""),entry=game.optString("entryUri53","");
            Uri oldSource=Uri.parse(source),oldEntry=Uri.parse(entry);
            Uri newSource=rewrite(oldSource,plan,parentTree),newEntry=rewrite(oldEntry,plan,parentTree);
            if(oldSource.equals(newSource)){
                if(!oldEntry.equals(newEntry))throw new IOException("Entrada de jogo externo aponta para a raiz");
                continue;
            }
            if(entry.isEmpty()||oldEntry.equals(newEntry))throw new IOException("Entrada de jogo fora da raiz");
            String member=game.optString("archiveMember60","");
            String next=RootMigration109.migratedGameId(system,source,newSource.toString(),id,member);
            if(!destinations.add(next))throw new IOException("Identidade de destino duplicada");
            result.put(new JSONObject().put("system",system).put("from",id).put("to",next)
                .put("oldUri",source).put("uri",newSource.toString())
                .put("oldEntryUri",entry).put("entryUri",newEntry.toString()).put("member",member));
        }
        for(String id:destinations)if(current.contains(id))throw new IOException("Identidade de destino já cadastrada");
        return result;
    }
    static void checkParent(Uri tree,RootMigration109.Plan plan)throws IOException{
        try{
            if(tree==null||!"content".equals(tree.getScheme())||!RootMigration109.AUTHORITY.equals(tree.getAuthority())||
               !DocumentsContract.isTreeUri(tree)||!plan.parent.equals(DocumentsContract.getTreeDocumentId(tree)))
                throw new IOException("Autorize exatamente a pasta-pai do Forja");
        }catch(IllegalArgumentException e){throw new IOException("Autorização de pasta inválida",e);}
    }
    static boolean writable(ContentResolver resolver,Uri parentTree){
        for(UriPermission p:resolver.getPersistedUriPermissions())
            if(p.getUri().equals(parentTree)&&p.isReadPermission()&&p.isWritePermission())return true;
        return false;
    }
    private static String leaf(String id){return id.substring(id.lastIndexOf('/')+1);}
    private static void directory(ContentResolver resolver,Uri tree,String id,boolean rename)throws IOException{
        Uri document=DocumentsContract.buildDocumentUriUsingTree(tree,id);
        String[] cols={DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                      DocumentsContract.Document.COLUMN_MIME_TYPE,DocumentsContract.Document.COLUMN_FLAGS};
        try(Cursor cursor=resolver.query(document,cols,null,null,null)){
            if(cursor==null||!cursor.moveToFirst()||!id.equals(cursor.getString(0))||
                !leaf(id).equals(cursor.getString(1))||!DocumentsContract.Document.MIME_TYPE_DIR.equals(cursor.getString(2)))
                throw new IOException("Pasta Forja não confirmada");
            if(rename&&(cursor.getInt(3)&DocumentsContract.Document.FLAG_SUPPORTS_RENAME)==0)
                throw new IOException("Provedor não permite renomear");
        }catch(SecurityException ex){throw new IOException("Permissão de pasta recusada",ex);}
    }
    static void confirmRenamed(Context context,Uri parentTree,RootMigration109.Plan plan)throws IOException{
        checkParent(parentTree,plan);
        if(!writable(context.getContentResolver(),parentTree))throw new IOException("Autorize a pasta-pai do Forja");
        directory(context.getContentResolver(),parentTree,plan.next,false);
    }
    /**
     * Only the journal's prepared root may be renamed. If an interruption
     * already moved it, do not issue a second rename. Provider responses alone
     * are insufficient; direct marker and exact document checks must agree.
     */
    static RootMigration109.Recovery rename(Context context,Uri parentTree,File visibleParent,
                                              RootMigrationJournal109 journal,File journalFile)throws IOException{
        RootMigration109.Plan plan=journal.plan;
        checkParent(parentTree,plan);
        if(!parentTree.toString().equals(journal.nextTree)||!writable(context.getContentResolver(),parentTree)||
                !RootMigrationJournal109.read(journalFile).token.equals(journal.token))
            throw new IOException("Autorização ou registro de migração mudou");
        ContentResolver resolver=context.getContentResolver();
        RootMigration109.Recovery before=journal.inspect(visibleParent);
        if(before==RootMigration109.Recovery.FINISH_RENAME){
            directory(resolver,parentTree,plan.next,false);
            return before;
        }
        if(before!=RootMigration109.Recovery.CANCEL_BEFORE_RENAME||journal.published)
            return RootMigration109.Recovery.BLOCK;
        directory(resolver,parentTree,plan.previous,true);
        try{
            DocumentsContract.renameDocument(resolver,DocumentsContract.buildDocumentUriUsingTree(parentTree,plan.previous),leaf(plan.next));
        }catch(Exception providerFailure){
            // A provider may complete the mutation and then report an error.
            // The following verified inspection, not the exception, decides.
        }
        RootMigration109.Recovery after=journal.inspect(visibleParent);
        if(after==RootMigration109.Recovery.FINISH_RENAME)directory(resolver,parentTree,plan.next,false);
        return after;
    }
}
