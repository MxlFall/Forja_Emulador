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

/** Read-only Storage Access Framework browsing, restricted to a user-authorized tree. */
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
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
                activity.startActivityForResult(i, REQUEST);
            } catch (RuntimeException ex) { notifyChange("Não foi possível abrir o seletor de pastas."); }
        });
    }
    void selected(int result, Intent data) {
        if (closed || result != Activity.RESULT_OK || data == null || data.getData() == null) return;
        Uri uri=data.getData();
        try {
            if (!DocumentsContract.isTreeUri(uri)) throw new SecurityException();
            activity.getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
            String old=activity.getPreferences(0).getString("forjaTree",null);
            activity.getPreferences(0).edit().putString("forjaTree",uri.toString()).apply();
            if (old!=null && !old.equals(uri.toString())) {
                try { activity.getContentResolver().releasePersistableUriPermission(Uri.parse(old),Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch (RuntimeException ignored) {}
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
    private void notifyChange(String error) { evaluate("window.ForjaNativeFolderChanged && window.ForjaNativeFolderChanged("+JSONObject.quote(error)+")"); }
    private void evaluate(String script) { activity.runOnUiThread(() -> { if(!closed) web.evaluateJavascript(script,null); }); }
    void close() { closed=true;worker.shutdownNow(); }
}
