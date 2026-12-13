package com.mxlfall.forjaemulador;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Storage Access Framework browsing and folder creation, restricted to a user-authorized tree. */
public final class ForjaFolders {
    static final int REQUEST = 41;
    private final Activity activity;
    private final WebView web;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Map<String,String> ids = new HashMap<>();
    private final Map<String,String> tokens = new HashMap<>();
    private int sequence;
    private volatile boolean closed;

    ForjaFolders(Activity activity, WebView web) { this.activity=activity; this.web=web; }
    @JavascriptInterface public void choose() {
        activity.runOnUiThread(() -> {
            if (closed) return;
            try {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
                activity.startActivityForResult(i, REQUEST);
            } catch (RuntimeException ex) { notifyChange("Não foi possível abrir o seletor de pastas."); }
        });
    }
    void selected(int result, Intent data) {
        if (closed || result != Activity.RESULT_OK || data == null || data.getData() == null) return;
        Uri uri=data.getData();
        try {
            if (!DocumentsContract.isTreeUri(uri)) throw new SecurityException();
            int flags=data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            if ((flags & Intent.FLAG_GRANT_READ_URI_PERMISSION)==0) throw new SecurityException();
            if ((flags & Intent.FLAG_GRANT_WRITE_URI_PERMISSION) != 0) {
                activity.getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            } else {
                activity.getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            }
            String old=activity.getPreferences(0).getString("forjaTree",null);
            activity.getPreferences(0).edit().putString("forjaTree",uri.toString()).apply();
            if (old!=null && !old.equals(uri.toString())) {
                try { for (android.content.UriPermission permission:activity.getContentResolver().getPersistedUriPermissions()) {
                    if (permission.getUri().equals(Uri.parse(old))) {
                        if (permission.isReadPermission() && permission.isWritePermission()) {
                            activity.getContentResolver().releasePersistableUriPermission(permission.getUri(), Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                        } else if (permission.isReadPermission()) {
                            activity.getContentResolver().releasePersistableUriPermission(permission.getUri(), Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        } else if (permission.isWritePermission()) {
                            activity.getContentResolver().releasePersistableUriPermission(permission.getUri(), Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                        }
                    }
                } } catch (RuntimeException ignored) {}
            }
            worker.execute(() -> { ids.clear(); tokens.clear(); notifyChange(""); });
        } catch (RuntimeException ex) { notifyChange("Não foi possível guardar a permissão da pasta."); }
    }
    @JavascriptInterface public void list(String token, String request) {
        if (closed || token == null || request == null || token.length()>40 || request.length()>40) return;
        worker.execute(() -> {
            JSONObject result=new JSONObject();
            try {
                String stored=activity.getPreferences(0).getString("forjaTree",null);
                result.put("bound",stored!=null);
                result.put("writable",stored!=null && canWrite(Uri.parse(stored)));
                JSONArray entries=new JSONArray();
                result.put("entries",entries);
                if (stored!=null) {
                    Uri tree=Uri.parse(stored);
                    String root=DocumentsContract.getTreeDocumentId(tree);
                    String id=token.isEmpty()?root:ids.get(token);
                    if (id==null) throw new SecurityException("Pasta não autorizada");
                    String[] cols={DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE,DocumentsContract.Document.COLUMN_SIZE,DocumentsContract.Document.COLUMN_LAST_MODIFIED};
                    Uri node=DocumentsContract.buildDocumentUriUsingTree(tree,id);
                    try (Cursor c=activity.getContentResolver().query(node,cols,null,null,null)) {
                        if(c==null || !c.moveToFirst()) throw new IllegalStateException("Pasta não encontrada");
                        result.put("name",c.getString(1));
                    }
                    Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,id);
                    try (Cursor c=activity.getContentResolver().query(children,cols,null,null,null)) {
                        if(c==null) throw new IllegalStateException("Não foi possível ler a pasta");
                        while(c.moveToNext()) {
                            String child=c.getString(0), name=c.getString(1), mime=c.getString(2);
                            boolean dir=DocumentsContract.Document.MIME_TYPE_DIR.equals(mime);
                            String key="";
                            if(dir) {
                                key=tokens.get(child);
                                if(key==null) { key="d"+(++sequence); tokens.put(child,key); ids.put(key,child); }
                            }
                            JSONObject row=new JSONObject();
                            row.put("key",key);row.put("name",name==null?"":name);row.put("dir",dir);
                            row.put("mime",mime==null?"":mime);
                            row.put("size",c.isNull(3)?JSONObject.NULL:c.getLong(3));
                            row.put("modified",c.isNull(4)?JSONObject.NULL:c.getLong(4));
                            entries.put(row);
                        }
                    }
                }
            } catch (Exception ex) {
                try { result.put("error","Não foi possível acessar esta pasta. Selecione-a novamente ou confira a permissão."); } catch (Exception ignored) {}
            }
            evaluate("window.ForjaNativeFolderResult && window.ForjaNativeFolderResult("+JSONObject.quote(request)+","+result.toString()+")");
        });
    }
    private boolean canWrite(Uri tree) {
        for (android.content.UriPermission p:activity.getContentResolver().getPersistedUriPermissions()) {
            if (p.getUri().equals(tree) && p.isWritePermission()) return true;
        }
        return false;
    }
    private Uri writableTree() {
        String stored=activity.getPreferences(0).getString("forjaTree",null);
        if (stored==null) throw new SecurityException();
        Uri tree=Uri.parse(stored);
        if (!canWrite(tree)) throw new SecurityException();
        return tree;
    }
    private static String validName(String name) {
        if(name==null || name.isEmpty() || name.length()>120 || name.equals(".") || name.equals("..") || !name.equals(name.trim())) throw new IllegalArgumentException();
        for(int i=0;i<name.length();i++) if(name.charAt(i)<32 || "/\\:*?\"<>|".indexOf(name.charAt(i))>=0) throw new IllegalArgumentException();
        return name;
    }
    /** Returns existing folder or creates it; never overwrites any existing document. */
    private String ensureDirectory(Uri tree,String parent,String name) throws Exception {
        validName(name);
        Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,parent);
        String[] cols={DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE};
        try(Cursor c=activity.getContentResolver().query(children,cols,null,null,null)) {
            if(c==null) throw new IllegalStateException();
            while(c.moveToNext()) if(name.equalsIgnoreCase(c.getString(1))) {
                if(!DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2))) throw new IllegalStateException("Nome ocupado por arquivo");
                return c.getString(0);
            }
        }
        Uri created=DocumentsContract.createDocument(activity.getContentResolver(),DocumentsContract.buildDocumentUriUsingTree(tree,parent),DocumentsContract.Document.MIME_TYPE_DIR,name);
        if(created==null) throw new IllegalStateException();
        return DocumentsContract.getDocumentId(created);
    }
    @JavascriptInterface public void createFolder(String token,String name) {
        if(closed || token==null || token.length()>40) return;
        worker.execute(() -> {
            try {
                Uri tree=writableTree();
                String parent=token.isEmpty()?DocumentsContract.getTreeDocumentId(tree):ids.get(token);
                if(parent==null) throw new SecurityException();
                ensureDirectory(tree,parent,name);
                notifyWrite(token,"Pasta disponível.","");
            } catch(Exception ex) { notifyWrite(token,"","Não foi possível criar a pasta. Confira o nome e a permissão de escrita."); }
        });
    }
    @JavascriptInterface public void initialize(String json) {
        if(closed || json==null || json.length()>16000) return;
        worker.execute(() -> {
            try {
                Uri tree=writableTree();
                String root=DocumentsContract.getTreeDocumentId(tree);
                try(Cursor c=activity.getContentResolver().query(DocumentsContract.buildDocumentUriUsingTree(tree,root),new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)) {
                    if(c==null || !c.moveToFirst() || !".Forja".equalsIgnoreCase(c.getString(0))) throw new IllegalArgumentException();
                }
                JSONArray groups=new JSONArray(json);
                if(groups.length()>20) throw new IllegalArgumentException();
                int count=0;
                // Validate all names before changing storage.
                for(int i=0;i<groups.length();i++) {
                    JSONObject g=groups.getJSONObject(i);validName(g.getString("name"));
                    JSONArray consoles=g.getJSONArray("consoles");count+=consoles.length();
                    for(int j=0;j<consoles.length();j++) validName(consoles.getString(j));
                }
                if(count>60) throw new IllegalArgumentException();
                ensureDirectory(tree,root,"- Capturas de Tela");
                ensureDirectory(tree,root,"- Dados");
                for(int i=0;i<groups.length();i++) {
                    JSONObject g=groups.getJSONObject(i);
                    String brand=ensureDirectory(tree,root,g.getString("name"));
                    JSONArray consoles=g.getJSONArray("consoles");
                    for(int j=0;j<consoles.length();j++) {
                        String console=ensureDirectory(tree,brand,consoles.getString(j));
                        ensureDirectory(tree,console,"- Dados dos Jogos");
                    }
                }
                notifyWrite("","Estrutura do Forja criada ou conferida.","");
            } catch(Exception ex) { notifyWrite("","","Não foi possível concluir a estrutura. Autorize a pasta .Forja com escrita e confira conflitos de nomes. As pastas já criadas são mantidas."); }
        });
    }
    private void notifyWrite(String token,String message,String error) {
        evaluate("window.ForjaNativeFolderWrite && window.ForjaNativeFolderWrite("+JSONObject.quote(token)+","+JSONObject.quote(message)+","+JSONObject.quote(error)+")");
    }
    private void notifyChange(String error) { evaluate("window.ForjaNativeFolderChanged && window.ForjaNativeFolderChanged("+JSONObject.quote(error)+")"); }
    private void evaluate(String script) { activity.runOnUiThread(() -> { if(!closed) web.evaluateJavascript(script,null); }); }
    void close() { closed=true;worker.shutdownNow(); }
}
