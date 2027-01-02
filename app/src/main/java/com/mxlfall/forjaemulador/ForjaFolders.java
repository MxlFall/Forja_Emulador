package com.mxlfall.forjaemulador;

import android.app.Activity;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.*;
import static com.mxlfall.forjaemulador.GameTree106.*;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Storage Access Framework browsing and folder creation, restricted to a user-authorized tree. */
public final class ForjaFolders {
    static final int REQUEST = 41;
    static final int BACKUP_EXPORT_REQUEST79 = 42;
    private byte[] pendingBackup79;
    private volatile java.io.File pendingLargeBackup90;
    private BackupTransfer90 upload90;
    private String uploadRequest90,uploadMode90,uploadTree90;
    private java.io.File download90;
    private String downloadRequest90,downloadName90;
    private long downloadOffset90;
    private String pendingBackupRequest79;
    private volatile boolean cancelled106;
    private volatile String libraryDataRequest109="";
    @JavascriptInterface public boolean n64Available106(){
        android.app.ActivityManager info=(android.app.ActivityManager)activity.getSystemService(Activity.ACTIVITY_SERVICE);
        if(info==null||info.getDeviceConfigurationInfo().reqGlEsVersion<0x30000)return false;
        try{
            Class.forName(RETRO,false,activity.getClassLoader());
            String lib="lib/"+(android.os.Process.is64Bit()?android.os.Build.SUPPORTED_64_BIT_ABIS[0]:android.os.Build.SUPPORTED_32_BIT_ABIS[0])+"/libforja_n64.so";
            if(new File(activity.getApplicationInfo().nativeLibraryDir,"libforja_n64.so").isFile())return true;
            try(java.util.zip.ZipFile apk=new java.util.zip.ZipFile(activity.getApplicationInfo().sourceDir)){return apk.getEntry(lib)!=null;}
        }catch(Exception e){return false;}
    }
    // Read-only discovery must not wait behind save synchronization or backups.
    private final ExecutorService scanWorker107=Executors.newSingleThreadExecutor();
    private static final class ScanJob107 {
        final String request;
        final android.os.CancellationSignal signal=new android.os.CancellationSignal();
        long lastPulse;
        int done108,total108;
        android.content.SharedPreferences.Editor cacheWrite108;
        int cacheWrites108;
        String phase="Preparando leitura...";
        ScanJob107(String request){this.request=request;}
    }
    private volatile ScanJob107 scanJob107;
    private final ThreadLocal<ScanJob107> scanContext107=new ThreadLocal<>();
    private synchronized ScanJob107 newScan107(String request){
        if(scanJob107!=null)scanJob107.signal.cancel();
        return scanJob107=new ScanJob107(request);
    }
    private boolean currentScan107(ScanJob107 job){
        return !closed&&job!=null&&scanJob107==job&&!job.signal.isCanceled();
    }
    private void reportScan107(ScanJob107 job,String phase,boolean waiting){
        if(!currentScan107(job))return;
        evaluate("window.ForjaScanProgress107 && window.ForjaScanProgress107("+JSONObject.quote(job.request)+","+JSONObject.quote(phase)+","+waiting+","+job.done108+","+job.total108+")");
    }
    private void phase107(String phase){
        ScanJob107 job=scanContext107.get();
        if(job!=null){
            job.phase=phase;
            long now=android.os.SystemClock.elapsedRealtime();
            if(now-job.lastPulse>=1000){job.lastPulse=now;reportScan107(job,phase,false);}
        }
    }
    private void scanTask107(ScanJob107 job,boolean writes,Runnable action){
        (writes?worker:scanWorker107).execute(()->{
            if(!currentScan107(job))return;
            if(!writes){
                try{android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);}catch(SecurityException ignored){}
                if(scanCache108().getAll().size()>8192)scanCache108().edit().clear().apply();
            }
            scanContext107.set(job);
            try{reportScan107(job,"Lendo armazenamento...",false);action.run();}
            finally{try{flushScanCache108(job);}finally{scanContext107.remove();}}
        });
    }
    private boolean stopped106(){
        ScanJob107 job=scanContext107.get();
        if(job==null)return closed||cancelled106;
        if(!currentScan107(job))return true;
        phase107(job.phase);
        return false;
    }
    @JavascriptInterface public synchronized void cancel106(){if(rootFreeze109)return;
        cancelled106=true;libraryDataRequest109="";
        ScanJob107 job=scanJob107;scanJob107=null;
        if(job!=null)job.signal.cancel();
    }
    private boolean warned106;
    private void warn106(){
        if(warned106)return;
        warned106=true;
        evaluate("window.ForjaStorage106 && window.ForjaStorage106()");
    }
    private volatile GameVault106 activeVault108;
    private LiveVault109 liveVault109;
    private File activePending109;
    private java.util.concurrent.ScheduledFuture<?> liveTask109;
    private int liveFailures109;
    private void stopLive109(){
        liveFailures109=0;
        if(liveTask109!=null){liveTask109.cancel(false);liveTask109=null;}
        if(liveVault109!=null){liveVault109.close();liveVault109=null;}
    }
    private boolean pendingForCurrentRoot109()throws Exception{
        VaultPending109 pending=new VaultPending109(activity.getFilesDir());
        File[] files=pending.list();
        if(files.length==0)return false;
        String root=dataRoot111().getCanonicalPath();
        for(File file:files)if(root.equals(pending.read(file).getString("rootPath")))return true;
        return false;
    }
    /** Reconcile a crash before replacing the session or renaming its root.
     * Private data and the old backup are both preserved on failure. */
    private void recoverPending109(){
        if(closed||rootFreeze109||activeVault108!=null||((MainActivity)activity).vnSessionActive110())return;
        try{
            VaultPending109 pending=new VaultPending109(activity.getFilesDir());
            File[] records=pending.list();
            if(records.length==0)return;
            String root=dataRoot111().getCanonicalPath();
            for(File record:records){
                if(closed)return;
                try{
                    JSONObject data=pending.read(record);
                    if(!root.equals(data.getString("rootPath")))continue;
                    GameVault106 v=vault106(data);
                    if(!LocalGameDiscovery121.within(dataRoot111(),v.home))throw new IOException("Pasta mudou");
                    restoreGameData122(v);
                    JSONObject status=backupLocation109(v,v.backup109(v.snapshot109(null)));
                    VaultPending109.finish(record);backupEvent109(v.id,v.currentSha,status);
                }catch(Exception unavailable){warn106();}
            }
        }catch(Exception unavailable){warn106();}
    }
    private final Map<String,GameVault106> linked106=new HashMap<>();
    private String dataName106(JSONObject row)throws Exception{
        String id=row.getString("gameId"),sys=row.getString("system");
        String hash=activity.getPreferences(0).getString("game."+key(id),"");
        if(!hash.isEmpty())return vault106(row).home.getName();
        return publicGameName109(sys,id);
    }
    private void bind106(String id,String digest){
        activity.getPreferences(0).edit().putString("game."+key(id),digest).apply();
    }
    // Reading a local directory through Android's file picker and using an
    // already granted local filesystem permission are independent operations.
    // Resolve the exact same volume, grant boundary and canonical folder.
    private File selectedLocal113(Uri tree,Map<String,File> roots)throws Exception{return selectedLocal113(tree,roots,false);}
    private File selectedLocal113(Uri tree,Map<String,File> roots,boolean repairMissing)throws Exception{
        if(!"com.android.externalstorage.documents".equals(tree.getAuthority())||
                !DocumentsContract.isTreeUri(tree)||!"content".equals(tree.getScheme()))throw new SecurityException();
        String id=rootId(tree);
        if(!insideExternalRoot(tree,DocumentsContract.getTreeDocumentId(tree),id))throw new SecurityException();
        File dir=volumeFile113(id,roots);
        return LocalGameDiscovery121.selectedLibrary139(roots,dir,repairMissing);
    }
    private boolean directWrite111(){
        return storageRead121()&&(android.os.Build.VERSION.SDK_INT>=30||
            activity.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)==android.content.pm.PackageManager.PERMISSION_GRANTED);
    }
    private File dataRoot111()throws Exception{return dataRoot111(false);}
    private File dataRoot111(boolean repairMissing)throws Exception{
        if(!directWrite111())throw new IOException("Autorize o armazenamento do Forja.");
        File root=dataRootRead121(true,repairMissing);
        if(!root.canRead())throw new IOException("Pasta .Forja sem acesso de leitura.");
        return root;
    }
    private static final String DIRECT_ROOT139="forjaDirectRoot139";
    private File dataRootRead121(boolean create)throws Exception{return dataRootRead121(create,false);}
    private File dataRootRead121(boolean create,boolean repairMissing)throws Exception{
        Map<String,File> roots=roots121();
        android.content.SharedPreferences prefs=activity.getPreferences(0);
        String direct=prefs.getString(DIRECT_ROOT139,"");
        if(!direct.isEmpty())return LocalGameDiscovery121.dataLibrary139(roots,direct,create,repairMissing);
        Uri tree=managedTree121();
        if(tree!=null)return selectedLocal113(tree,roots,create&&repairMissing);
        // A corrupt/unavailable explicit hidden selection must not become a
        // different library just because managedTree121 could not resolve it.
        if(prefs.contains("forjaTree")&&LocalGameDiscovery121.library109(rootLeaf121(prefs.getString("forjaRootId",""))))
            throw new IOException("A pasta .Forja autorizada está indisponível. Selecione-a novamente.");
        File root=LocalGameDiscovery121.dataLibrary139(roots,"",create,repairMissing);
        if(create&&root!=null){
            LocalGameDiscovery121.verifyWritable139(root);
            if(!prefs.edit().putString(DIRECT_ROOT139,LocalGameDiscovery121.libraryId139(roots,root)).commit())
                throw new IOException("Não foi possível registrar a pasta .Forja.");
        }
        return root;
    }
    // Only foreground operations may ask the user which existing hidden
    // library to use. Background probes and scans remain read-only.
    private File interactiveRoot113()throws Exception{
        if(!directWrite111())throw new IOException("Autorize o acesso a todos os arquivos nas configurações do Android.");
        try{
            File root;
            try{root=dataRoot111();}
            catch(LocalGameDiscovery121.MissingLibrary139 missing){
                // At the exact mounted destination, first use may create the
                // root. If records point to missing prior data, ask first.
                boolean prior=!linked106.isEmpty()||new VaultPending109(activity.getFilesDir()).list().length!=0;
                if(prior&&chooseRoot149("A .Forja anterior não foi encontrada. Recriar no mesmo local? Os arquivos e registros existentes serão preservados.",new String[]{"Recriar no mesmo local"})!=0)
                    throw new java.io.InterruptedIOException("Seleção da .Forja cancelada");
                root=dataRoot111(true);
            }
            LocalGameDiscovery121.verifyWritable139(root);
            return root;
        }catch(java.io.InterruptedIOException cancelled){throw cancelled;}
        catch(IOException|SecurityException unavailable){
            // Legacy SAF IDs can become stale after Android upgrades or folder
            // relocation. The real all-files grant is independent of that URI.
            // Never switch destinations silently or manufacture a competing vault.
            Map<String,File> roots=roots121();
            List<File> existing=LocalGameDiscovery121.existingLibraries149(roots);
            if(existing.isEmpty())throw new IOException("Pasta .Forja indisponível. Autorize novamente o armazenamento ou reconecte o cartão.",unavailable);
            String[] labels=new String[existing.size()];
            for(int n=0;n<labels.length;n++)labels[n]=existing.get(n).getPath();
            String reason=unavailable instanceof LocalGameDiscovery121.LibraryChoice139?
                "Escolha a pasta .Forja de dados (nenhuma será mesclada).":
                "O destino anterior está indisponível. Selecione uma .Forja existente; nenhum dado antigo será apagado.";
            int picked=chooseRoot149(reason,labels);
            if(picked<0||closed)throw new java.io.InterruptedIOException("Seleção da .Forja cancelada");
            File selected=existing.get(picked);
            return pinExisting149(roots,selected);
        }
    }
    private File pinExisting149(Map<String,File> roots,File selected)throws Exception{
        String id=LocalGameDiscovery121.libraryId139(roots,selected);
        if(!selected.equals(LocalGameDiscovery121.dataLibrary139(roots,id,false)))throw new IOException("Pasta .Forja mudou");
        LocalGameDiscovery121.verifyWritable139(selected);
        // Do not revoke an old SAF grant or delete the previous directory.
        // Keep the tree when it points to the same physical root; otherwise
        // the direct verified pin takes precedence over its stale address.
        if(!activity.getPreferences(0).edit().putString(DIRECT_ROOT139,id).commit())
            throw new IOException("Não foi possível registrar a pasta .Forja.");
        linked106.clear();ids.clear();tokens.clear();
        return selected;
    }
    // Unlike an archive scan, a root choice must not inherit an old cancelled
    // scan flag. Only closing this Activity or the dialog cancels it.
    private int chooseRoot149(String title,String[] labels)throws Exception{
        java.util.concurrent.CompletableFuture<Integer> answer=new java.util.concurrent.CompletableFuture<>();
        activity.runOnUiThread(()->{
            if(closed||activity.isFinishing()){answer.complete(-1);return;}
            new android.app.AlertDialog.Builder(activity).setTitle(title).setItems(labels,(d,n)->answer.complete(n))
                .setNegativeButton("Cancelar",(d,n)->answer.complete(-1)).setOnCancelListener(d->answer.complete(-1)).show();
        });
        while(!closed&&!activity.isFinishing())try{return answer.get(1,java.util.concurrent.TimeUnit.SECONDS);}
        catch(java.util.concurrent.TimeoutException waiting){}
        return -1;
    }
    private File console106(JSONObject row)throws Exception{
        return consoleAt111(dataRoot111(),row);
    }
    private File consoleAt111(File base,JSONObject row)throws Exception{
        File brand=platformFolder113(base,validName(row.getString("brand")));
        return platformFolder113(brand,validName(row.getString(row.has("console")?"console":"folder")));
    }
    private File platformFolder113(File base,String name)throws IOException{
        return LocalGameDiscovery121.ensureDirectory139(base,name);
    }
    private File existingConsole150(File root,JSONObject row)throws Exception{
        File brand=LocalGameDiscovery121.existingDirectory(root,validName(row.getString("brand")));
        return LocalGameDiscovery121.existingDirectory(brand,validName(row.getString("console")));
    }
    private GameVault106 vault106(JSONObject data)throws Exception{return vault106(data,false);}
    private GameVault106 existingVault150(JSONObject data)throws Exception{
        try{return vault106(data,true);}
        catch(GameVault106.Unopened absent){return null;}
    }
    private GameVault106 vault106(JSONObject data,boolean existingOnly)throws Exception{
        if(data.optBoolean("bindingUnavailable121"))throw new IOException("Vínculo de dados indisponível ou ambíguo.");
        String id=data.getString("gameId"),sys=data.getString("system"),persistent=Arrays.asList("vn","rpgm").contains(sys)?data.optString("persistentId106",""):"";
        String known=activity.getPreferences(0).getString("game."+key(id),"");
        String hash=data.optString("sha106",known);
        if(hash.isEmpty())hash=activity.getPreferences(0).getString("game."+key(persistent),"");
        if(!hash.matches("[0-9a-f]{64}"))throw new IOException("Escaneie o jogo novamente.");
        File libraryRoot=existingOnly?dataRootRead121(false):dataRoot111();
        File console=existingOnly?existingConsole150(libraryRoot,data):consoleAt111(libraryRoot,data);
        if(console==null)throw new GameVault106.Unopened();
        String displayName=data.optString("name","");
        boolean change=data.optBoolean("identityChange106",false)&&persistentConfirmed106(data);
        if(!change&&!known.isEmpty()&&!known.equals(hash))throw new IOException("A pasta mudou. Localize a versão correta.");
        GameVault106 v=linked106.get(id);
        boolean sameConsole=v!=null&&v.home.getParentFile().getParentFile().equals(console);
        boolean bindingChanged=false;
        if(sameConsole)try{v.verifyBinding125();}
        catch(java.io.InterruptedIOException cancelled){throw cancelled;}
        catch(IOException changedBinding){bindingChanged=true;}
        boolean mismatch=!persistent.isEmpty()&&v!=null&&!v.persistentId.equals(persistent);
        if(v==null||bindingChanged||mismatch||!v.currentSha.equals(hash)&&!change||!sameConsole){
            if(linked106.size()>=2000)linked106.clear();
            // A moved or replaced cached folder may be recovered by exact
            // identity elsewhere in the console, never by creating a new one.
            v=new GameVault106(activity,console,libraryRoot,sys,id,hash,displayName,persistent,change,bindingChanged||existingOnly,()->closed);
            linked106.put(id,v);
        }
        v.verifyBinding125();
        v.useSingle159();
        v.currentSha=hash;
        data.put("owner106",v.owner).put("vaultSha106",v.sha).put("persistentId106",v.persistentId);
        return v;
    }
    // The report includes only controlled stage names, exception types and app
    // frames. Do not include arbitrary paths, content URIs or provider messages.
    private static final class DataFailure113 extends IOException{
        DataFailure113(String reason,Throwable cause){super(reason,cause);}
    }
    private void trace113(String system,String stage,Throwable failure){
        if(!ScanRules.isPcSystem(system)&&!ScanRules.isCartridgeSystem(system)&&!"psp".equals(system))return;
        StringBuilder line=new StringBuilder(stage);
        for(int i=0;i<6&&failure!=null;i++,failure=failure.getCause()){
            line.append(" / ").append(failure.getClass().getSimpleName());
            for(StackTraceElement frame:failure.getStackTrace())if(frame.getClassName().startsWith("com.mxlfall.")){
                line.append(" em ").append(frame.getClassName()).append(".").append(frame.getMethodName()).append(":").append(frame.getLineNumber());
                break;
            }
        }
        ForjaDiagnostics116.record(activity,system,line.toString());
    }
    // A profile or unindexed loose-translation warning must not block
    // independently verified game data.
    private void restoreGameData122(GameVault106 vault)throws Exception{
        try{vault.restoreForUse123();}
        catch(GameVault106.ProfileWarning122|GameVault106.LooseTextWarning126 warning){
            trace113(vault.sys,warning instanceof GameVault106.LooseTextWarning126?"Cópia solta de tradução preservada":"Cópia central de perfis pendente",warning);
            if(warning instanceof GameVault106.LooseTextWarning126)warnLooseText126();
            backupEvent109(vault.id,vault.currentSha,backupError109());warn106();
        }
    }
    private void warnLooseText126(){
        if(warned106)return;
        activity.runOnUiThread(()->{
            if(!closed&&!activity.isFinishing())android.widget.Toast.makeText(activity,
                "Tradução copiada inválida ou divergente. Os arquivos foram preservados.",android.widget.Toast.LENGTH_LONG).show();
        });
    }
    private boolean deferredVault113;
    private GameVault106 prepareVault108(JSONObject data)throws Exception{
        stopLive109();activeVault108=null;activePending109=null;deferredVault113=false;
        recoverPending109();
        String id=data.optString("gameId"),sha=data.optString("sha106"),sys=data.optString("system");
        String stage="Não foi possível acessar a pasta de dados do Forja.";
        try{
            if(!data.has("brand"))throw new IOException("Plataforma do jogo ausente.");
            if(!directWrite111()){
                stage="Autorize o Forja a acessar todos os arquivos nas configurações do Android.";
                throw new IOException("Sem acesso direto");
            }
            File root;
            try{root=interactiveRoot113();}
            catch(java.io.InterruptedIOException cancelled){throw cancelled;}
            catch(Exception unavailable){
                stage="Pasta .Forja indisponível. Autorize o armazenamento ou selecione a pasta existente, sem apagar dados.";
                throw unavailable;
            }
            // Reconcile old recovery records now that the actual destination
            // has been located, not only before the root repair.
            recoverPending109();
            stage="Não foi possível vincular a pasta de dados deste jogo.";
            GameVault106 v=vault106(data);
            if(!LocalGameDiscovery121.within(root,v.home))throw new IOException("Pasta mudou");
            stage="Não foi possível preparar os dados deste jogo. Confira a pasta e possíveis arquivos conflitantes.";
            Exception deferred=v.restoreForLaunch113();
            v.verifyBinding125();
            stage="Não foi possível gravar na pasta de saves deste jogo.";
            v.prepareEngineStorage139();
            stage="Não foi possível registrar a identidade deste jogo.";
            if(!activity.getPreferences(0).edit().putString("game."+key(v.id),data.optString("sha106",v.currentSha)).commit())
                throw new IOException("Identidade do jogo não persistida");
            activeVault108=v;
            if(data.has("catalogue156"))try{GameMetadata156.restore(v,data);}
            catch(Exception invalid){trace113(v.sys,"Metadados mantidos",invalid);}
            if(!data.optBoolean("extractOnly113")){
                String location=v.home.getPath();
                activity.runOnUiThread(()->{
                    if(!closed&&!activity.isFinishing())android.widget.Toast.makeText(activity,
                        "Dados do jogo: "+location,android.widget.Toast.LENGTH_LONG).show();
                });
            }
            if(deferred!=null){
                trace113(sys,"Restauração complementar pendente",deferred);
                if(deferred instanceof GameVault106.LooseTextWarning126)warnLooseText126();
                backupEvent109(id,sha,backupError109());warn106();
                // Global profile conflicts must not suppress independent game
                // checkpoints. Other deferred restores still prevent replacing
                // their unresolved per-game backups.
                if(!(deferred instanceof GameVault106.ProfileWarning122)&&!(deferred instanceof GameVault106.LooseTextWarning126)){
                    deferredVault113=true;return v;
                }
            }
            // A private checkpoint failure must not interrupt the verified direct save path.
            try{
                activePending109=new VaultPending109(activity.getFilesDir()).record(data,root,v);
                liveVault109=new LiveVault109(v);
                checkpointLive109();
                liveTask109=worker.scheduleWithFixedDelay(this::checkpointLive109,2,2,java.util.concurrent.TimeUnit.SECONDS);
            }catch(Exception journal){
                stopLive109();trace113(sys,"Registro de cópia pendente",journal);
                backupEvent109(id,sha,backupError109());warn106();
            }
            return v;
        }catch(java.io.InterruptedIOException stop){
            throw new DataFailure113("Abertura cancelada.",stop);
        }catch(Exception unavailable){
            stopLive109();activeVault108=null;activePending109=null;
            trace113(sys,stage,unavailable);
            backupEvent109(id,sha,backupError109());
            // A failed shared path is not permission to create a second save set.
            throw new DataFailure113(stage,unavailable);
        }
    }
    private void checkpointLive109(){
        if(closed||rootFreeze109||liveVault109==null||activeVault108==null)return;
        try{
            GameVault106 v=activeVault108;
            if(!LocalGameDiscovery121.within(dataRoot111(),v.home))throw new IOException("Pasta mudou");
            JSONObject status=liveVault109.tick();
            if(status!=null){backupEvent109(v.id,v.currentSha,backupLocation109(v,status).put("live",true));warned106=false;liveFailures109=0;}
        }catch(Exception retry){
            // Save is still being written, storage is temporarily unavailable, or
            // copy verification failed. Keep the journal and retry on the worker.
            if(++liveFailures109==3&&activeVault108!=null)
                backupEvent109(activeVault108.id,activeVault108.sha,backupError109());
        }
    }
    File activeTranslation147(String id)throws IOException{
        GameVault106 v=activeVault108;
        if(v==null||!v.id.equals(id)||v.roots.get("text")==null)throw new IOException("Pasta de tradução não vinculada.");
        return v.roots.get("text");
    }
    File activeControls147()throws IOException{
        GameVault106 v=activeVault108;
        if(v==null)throw new IOException("Pasta de controles não vinculada.");
        return v.controlsDir147();
    }
    File activeProfiles147()throws IOException{
        GameVault106 v=activeVault108;
        if(v==null)throw new IOException("Pasta de controles não vinculada.");
        return v.roots.get("profiles");
    }
    File activeRpgData110(String uri){
        GameVault106 v=activeVault108;
        return v!=null&&v.id.equals("saf53:rpgm:"+uri)?v.roots.get("pc"):null;
    }
    String activeRpgIdentity(String uri){
        GameVault106 v=activeVault108;
        return v!=null&&v.id.equals("saf53:rpgm:"+uri)&&v.owner.startsWith("saf53:rpgm:")?v.owner.substring("saf53:rpgm:".length()):uri;
    }
    void returned106(){
        if(closed||rootFreeze109)return;
        worker.execute(()->{
            GameVault106 v=activeVault108;File pending=activePending109;
            stopLive109();activeVault108=null;activePending109=null;
            if(deferredVault113){deferredVault113=false;return;}
            if(v!=null)try{
                if(!LocalGameDiscovery121.within(dataRoot111(),v.home))throw new IOException();
                JSONObject status=backupLocation109(v,v.backup109(v.snapshot109(null)));
                VaultPending109.finish(pending);
                backupEvent109(v.id,v.currentSha,status);warned106=false;
            }catch(Exception e){backupEvent109(v.id,v.currentSha,backupError109());warn106();}
            else recoverPending109();
        });
    }
    private void backupEvent109(String id,String sha,JSONObject status){
        evaluate("window.ForjaExternalBackup109 && window.ForjaExternalBackup109("+JSONObject.quote(id)+","+JSONObject.quote(sha)+","+status+")");
    }
    private JSONObject backupLocation109(GameVault106 v,JSONObject info)throws Exception{
        File root=dataRoot111().getCanonicalFile();
        if(!LocalGameDiscovery121.within(root,v.home))throw new IOException("Dados fora da pasta autorizada");
        return info.put("path",root.getName()+"/"+v.home.getPath().substring(root.getPath().length()+1)).put("location",v.home.getPath());
    }
    private final java.util.concurrent.atomic.AtomicBoolean externalBackupBusy109=new java.util.concurrent.atomic.AtomicBoolean();
    @JavascriptInterface public void confirmExternalBackup109(String json,String request){
        if(request==null||!request.matches("[0-9]{1,40}"))return;
        if(rootFreeze109||closed||json==null||json.length()>65536||!externalBackupBusy109.compareAndSet(false,true)){
            evaluate("window.ForjaBackupConfirmed109 && window.ForjaBackupConfirmed109("+JSONObject.quote(request)+",\"\",\"\","+backupError109()+")");
            return;
        }
        worker.execute(()->{
            String id="",sha="";JSONObject status=backupError109();
            try{
                JSONObject data=new JSONObject(json);id=data.getString("gameId");sha=data.optString("sha106");
                if(activeVault108!=null||activeExtraction.get()!=null||publicExport84.get()!=null||pcSaveBusy109.get()||
                    vnPending102.get()!=null||rpgPending113.get()!=null||retroPending.get()!=null||((MainActivity)activity).vnSessionActive110())
                    throw new IOException("Feche o jogo e aguarde a operação atual.");
                if(Arrays.asList("vn","rpgm").contains(data.optString("system"))){
                    ensurePcLaunchBinding109(data,()->closed);sha=data.optString("sha106");
                }
                GameVault106 vault=vault106(data);
                restoreGameData122(vault);
                status=backupLocation109(vault,vault.backup109(vault.snapshot109(null)));
                // The manual action also completes a pending interrupted session.
                VaultPending109 pending=new VaultPending109(activity.getFilesDir());
                for(File file:pending.list()){
                    JSONObject row=pending.read(file);
                    if(vault.id.equals(row.optString("gameId"))&&vault.currentSha.equals(row.optString("sha106"))&&
                        dataRoot111().getCanonicalPath().equals(row.optString("rootPath")))VaultPending109.finish(file);
                }
                warned106=false;
            }catch(Exception failure){warn106();}
            finally{externalBackupBusy109.set(false);}
            evaluate("window.ForjaBackupConfirmed109 && window.ForjaBackupConfirmed109("+JSONObject.quote(request)+","+JSONObject.quote(id)+","+JSONObject.quote(sha)+","+status+")");
        });
    }
    private JSONObject backupError109(){
        JSONObject info=new JSONObject();
        try{info.put("status","unavailable").put("checked",System.currentTimeMillis());}catch(Exception ignored){}
        return info;
    }
    private JSONObject readVaultCovers109(GameVault106 v)throws Exception{
        v.verifyBinding125();
        JSONObject covers=readCovers150(v.covers,v.currentSha);
        v.verifyBinding125();
        return covers;
    }
    // A user may have supplied covers before the first launch. Never assign
    // an identity, open a save set or create a directory during this lookup.
    private JSONObject unopenedCovers150(JSONObject row)throws Exception{
        File console=existingConsole150(dataRootRead121(false),row);
        File data=LocalGameDiscovery121.existingDirectory(console,DATA);
        String name=GameVault106.safeDirName(row.optString("name"));
        File home=data==null||name.isEmpty()?null:child(data,name);
        File dir=home!=null&&GameVault106.coverOnly149(home)?LocalGameDiscovery121.existingDirectory(home,"Capas"):null;
        return readCovers150(dir,row.getString("sha106"));
    }
    private File previewCache150()throws IOException{
        // Android can expose /data/user/0 via /data/data. Resolve only the
        // framework-provided parent. GameTree106.child still rejects links.
        return activity.getCacheDir().getCanonicalFile();
    }
    private JSONObject readCovers150(File dir,String sha)throws Exception{
        JSONObject covers=new JSONObject();
        if(dir!=null){
            for(String ratio:new String[]{"capa","1x1","3x4","4x3"}){
                File[] candidates=dir.listFiles((folder,name)->name.matches("(?i)"+("capa".equals(ratio)?"":"(?:capa_)?")+ratio+"\\.(png|jpe?g|webp)"));
                if(candidates==null)throw new IOException("Pasta Capas inacessível");
                Arrays.sort(candidates,Comparator.comparingLong(File::lastModified).reversed().thenComparing(File::getName));
                for(File candidate:candidates){
                    if(closed)throw new IOException("Cancelado");
                    String image=LocalGameCover.thumbnail(candidate);
                    if(!image.isEmpty()){covers.put(ratio,image);break;}
                }
            }
            String original=LocalGameCover.thumbnail(child(dir,"forja-original.webp"));
            if(!original.isEmpty())covers.put("original",original);
        }
        if(!covers.has("original")){
            String preview=LocalGameCover.thumbnail(child(previewCache150(),"cover-"+sha+".webp"));
            if(!preview.isEmpty())covers.put("original",preview);
        }
        return covers;
    }
    // Cache only a bounded preview, separately from all editable aspect ratios.
    @JavascriptInterface public void rememberCover111(String json,String url){
        String prefix="data:image/webp;base64,";
        if(rootFreeze109||closed||json==null||json.length()>65536||url==null||
            url.length()>132000||!url.startsWith(prefix))return;
        worker.execute(()->{
            if(rootFreeze109||closed)return;
            try{
                JSONObject data=new JSONObject(json);
                if(!data.optString("sha106").matches("[0-9a-f]{64}"))return;
                GameVault106 vault=existingVault150(data);
                if(vault!=null)LocalGameCover.storeOriginal(vault.covers,url.substring(prefix.length()));
                else LocalGameCover.storePreview150(previewCache150(),"cover-"+data.getString("sha106")+".webp",url.substring(prefix.length()));
            }catch(Exception unavailable){ /* Preview remains visible. The regular sync reports storage errors. */ }
        });
    }
    /** Explicit, read-only inventory. Thumbnail decoding is lazy for games not on screen. */
    @JavascriptInterface public void inspectLibraryData109(String json,boolean includeCovers,String request){if(rootFreeze109)return;
        if(closed||json==null||json.length()>65536||request==null||!request.matches("[0-9]{1,40}"))return;
        libraryDataRequest109=request;
        worker.execute(()->{
            if(closed||!request.equals(libraryDataRequest109))return;
            JSONObject result=new JSONObject();
            try{
                JSONObject data=new JSONObject(json);
                GameVault106 v=existingVault150(data);
                if(v==null){
                    JSONObject previews=unopenedCovers150(data);
                    result.put("covers",previews).put("coverFiles",previews.length());
                }else{
                    LibraryData109.Result found=LibraryData109.inspect(v.home,v.sys,v.sha,()->closed||!request.equals(libraryDataRequest109));
                    v.verifyBinding125();
                    result.put("candidates",found.candidates).put("foreign",found.foreign)
                        .put("invalid",found.invalid).put("coverFiles",found.covers).put("activeSaves",found.activeSaves).put("activeSlots",found.activeSlots).put("partial",found.partial);
                    try{result.put("backup",backupLocation109(v,v.indexSummary109(found)));}
                    catch(Exception unavailable){result.put("backup",backupError109());}
                    if(includeCovers)result.put("covers",readVaultCovers109(v));
                }
            }catch(Exception e){try{result.put("error",true);}catch(Exception ignored){}}
            if(!closed&&request.equals(libraryDataRequest109))evaluate("window.ForjaLibraryData109 && window.ForjaLibraryData109("+JSONObject.quote(request)+","+result+")");
        });
    }
    private final java.util.concurrent.atomic.AtomicBoolean pcSaveBusy109=new java.util.concurrent.atomic.AtomicBoolean();
    private static final class PcImport109 {
        final GameVault106 vault;final String engine;final File dest;final List<File> files;final JSONObject binding;
        PcImport109(GameVault106 v,String e,File d,List<File> f,JSONObject b){vault=v;engine=e;dest=d;files=f;binding=b;}
    }
    private boolean pcImportStopped109(){return closed||activity.isFinishing();}
    private void pcImportMessage109(String msg){
        pcSaveBusy109.set(false);
        activity.runOnUiThread(()->{
            if(!pcImportStopped109())new android.app.AlertDialog.Builder(activity).setTitle("Importar saves").setMessage(msg).setPositiveButton("Fechar",null).show();
        });
    }
    @JavascriptInterface public boolean pcSaveImportBusy109(){return pcSaveBusy109.get();}
    @JavascriptInterface public void importPcSaves109(String json){if(rootFreeze109)return;
        if(closed||json==null||json.length()>65536)return;
        if(!pcSaveBusy109.compareAndSet(false,true))return;
        worker.execute(()->{
            try{
                if(pcImportStopped109()||vnPending102.get()!=null||rpgPending113.get()!=null||retroPending.get()!=null||((MainActivity)activity).vnSessionActive110())throw new IOException("Feche o jogo e aguarde as outras operações.");
                JSONObject data=new JSONObject(json);
                if(!data.optString("member").isEmpty()||!data.optString("root").isEmpty())throw new IOException("Importação disponível para jogo local descompactado e cadastrado. Escaneie a pasta extraída.");
                GameVault106 v=vault106(data);
                if(!Arrays.asList("vn","rpgm").contains(v.sys))throw new IOException("Use Importados no menu do console.");
                verifyPcIdentity108(data,this::pcImportStopped109);
                File game=resolvePcFolder113(data.getString("uri"),v.sys);
                String engine;File dest;
                if("vn".equals(v.sys)){
                    // Use the external vault Saves folder for VN saves, consistent with RPGM.
                    VnLaunchSource.Plan plan=VnLaunchSource.planAtHome(VnLaunchSource.gameDirectory(game),v.roots.get("pc"),v.id,data.optString("engine","auto"));
                    engine="RenPy"+plan.engine;dest=plan.slots;
                }else{
                    String type=PcGameValidator.rpg(game);
                    if(!type.startsWith("RPG Maker "))throw new IOException("Motor RPG Maker não reconhecido.");
                    engine=type.substring("RPG Maker ".length());
                    if(!PcSaveImport109.classic(engine)&&!PcSaveImport109.modern(engine))throw new IOException("Importação ainda indisponível para este motor.");
                    dest=VnLaunchSource.within(v.roots.get("pc"),PcSaveImport109.modern(engine)?"Slots/"+engine:"Saves");
                }
                dest=PcSaveImport109.destination125(v.roots.get("pc"),v.sys,engine,dest,false);
                List<File> files=PcSaveImport109.list(v.home,engine,this::pcImportStopped109);
                if(files.isEmpty()){pcImportMessage109("Coloque os saves do mesmo jogo em Saves ou Slots de:\n"+v.home.getAbsolutePath()+"\n\nNenhum arquivo candidato encontrado.");return;}
                PcImport109 plan=new PcImport109(v,engine,dest,files,data);
                activity.runOnUiThread(()->{
                    if(pcImportStopped109()){pcSaveBusy109.set(false);return;}
                    String[] names=files.stream().map(f->f.getParentFile().getName()+" / "+f.getName()).toArray(String[]::new);
                    new android.app.AlertDialog.Builder(activity).setTitle("Importar saves · "+engine).setItems(names,(d,i)->pcSaveSlot109(plan,files.get(i)))
                        .setNegativeButton("Cancelar",(d,w)->pcSaveBusy109.set(false)).setOnCancelListener(d->pcSaveBusy109.set(false)).show();
                });
            }catch(Exception e){pcImportMessage109(e instanceof IOException&&e.getMessage()!=null?e.getMessage():"Não foi possível conferir o jogo ou a pasta de saves.");}
        });
    }
    private void pcSaveSlot109(PcImport109 plan,File source){
        if(pcImportStopped109()){pcSaveBusy109.set(false);return;}
        boolean modern=PcSaveImport109.modern(plan.engine);
        int count=modern?1:PcSaveImport109.vn(plan.engine)?6:16;
        String[] labels=new String[count];
        for(int i=0;i<count;i++)labels[i]="Slot "+(modern?6:i+1);
        new android.app.AlertDialog.Builder(activity).setTitle("Escolher um slot vazio").setItems(labels,(d,i)->{
            int slot=modern?6:i+1;
            new android.app.AlertDialog.Builder(activity).setTitle("Confirmar importação")
                .setMessage(source.getName()+" → "+labels[i]+"\n\nUse apenas um save confiável, do mesmo jogo, versão e motor. A estrutura será conferida, mas o Forja não pode garantir compatibilidade de todo o conteúdo. Nenhum slot ocupado será substituído e o save não será carregado automaticamente.")
                .setPositiveButton("Importar",(dialog,w)->pcSaveCopy109(plan,source,slot)).setNegativeButton("Cancelar",(dialog,w)->pcSaveBusy109.set(false)).setOnCancelListener(dialog->pcSaveBusy109.set(false)).show();
        }).setNegativeButton("Cancelar",(d,w)->pcSaveBusy109.set(false)).setOnCancelListener(d->pcSaveBusy109.set(false)).show();
    }
    private void pcSaveCopy109(PcImport109 plan,File original,int slot){
        java.util.concurrent.atomic.AtomicBoolean cancel=new java.util.concurrent.atomic.AtomicBoolean();
        android.app.AlertDialog progress=new android.app.AlertDialog.Builder(activity).setTitle("Importando save…")
            .setMessage("Conferindo a cópia. O arquivo original será preservado.").setCancelable(false)
            .setNegativeButton("Cancelar",(d,w)->cancel.set(true)).show();
        worker.execute(()->{
            File staged=null,converted=null;boolean published=false;String message;
            java.util.function.BooleanSupplier stopped=()->pcImportStopped109()||cancel.get();
            try{
                if(((MainActivity)activity).vnSessionActive110()||vnPending102.get()!=null||rpgPending113.get()!=null)throw new IOException("Feche o jogo antes de importar.");
                // The original external copy must still belong to this registered game's vault.
                if(!plan.files.contains(original)||!PcSaveImport109.candidate(original,plan.engine)||
                    !(original.getParentFile().equals(new File(plan.vault.home,"Saves"))||original.getParentFile().equals(new File(plan.vault.home,"Slots")))||
                    !LocalGameDiscovery121.within(dataRoot111(),plan.vault.home))throw new IOException("Arquivo alterado ou indisponível.");
                PcSaveImport109.check(stopped);
                verifyPcIdentity108(plan.binding,stopped);
                restoreGameData122(plan.vault); // Recover an existing empty private scope before checking for slot collisions.
                plan.vault.verifyBinding125();
                File dest=PcSaveImport109.destination125(plan.vault.roots.get("pc"),plan.vault.sys,plan.engine,plan.dest,true);
                if(PcSaveImport109.occupied(dest,plan.engine,slot))throw new IOException("O slot está ocupado. Nenhum dado foi substituído.");
                staged=child(dest,".forja-import-"+UUID.randomUUID()+".partial");
                if(dest.getUsableSpace()<original.length()+16L*1024*1024)throw new IOException("Espaço insuficiente para importar.");
                long sourceSize=original.length(),sourceModified=original.lastModified();
                GameTree106.copyFile(original,staged,stopped,null,0,0);
                if(original.length()!=sourceSize||original.lastModified()!=sourceModified||!sha(original,stopped).equals(sha(staged,stopped)))throw new IOException("Save alterado durante a leitura.");
                File output=staged;
                if(PcSaveImport109.vn(plan.engine))PcSaveImport109.renpy(staged,plan.engine,stopped);
                else if(PcSaveImport109.classic(plan.engine)){
                    try(InputStream in=new FileInputStream(staged)){if(in.read()!=4||in.read()!=8)throw new IOException("Cabeçalho RGSS inválido.");}
                }else{
                    String raw=PcSaveImport109.modernContents(staged,plan.engine,stopped);
                    PcSaveImport109.jsonBounds(raw);
                    org.json.JSONTokener tokener=new org.json.JSONTokener(raw);
                    Object parsed=tokener.nextValue();
                    if(!(parsed instanceof JSONObject)||tokener.nextClean()!=0)throw new IOException("Save MV/MZ inválido.");
                    JSONObject contents=(JSONObject)parsed;
                    // A Forja extra slot can also be copied out under a different name.
                    // Discard its previous revision, timestamp, label and thumbnail.
                    if(contents.opt("contents") instanceof String&&contents.opt("revision") instanceof String){
                        raw=contents.getString("contents");
                        PcSaveImport109.jsonBounds(raw);
                        org.json.JSONTokener inner=new org.json.JSONTokener(raw);
                        Object value=inner.nextValue();
                        if(!(value instanceof JSONObject)||inner.nextClean()!=0)throw new IOException("Slot Forja inválido.");
                        contents=(JSONObject)value;
                    }
                    for(String key:new String[]{"system","party","map","player"})if(!(contents.opt(key) instanceof JSONObject))throw new IOException("Conteúdo RPG Maker incompleto.");
                    long now=System.currentTimeMillis();
                    JSONObject envelope=new JSONObject().put("contents",raw).put("revision",now+"-"+UUID.randomUUID()).put("time",now).put("name","Importado").put("thumb","");
                    byte[] bytes=envelope.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    if(bytes.length>8*1024*1024)throw new IOException("Save excede o limite do motor.");
                    converted=child(dest,".forja-import-"+UUID.randomUUID()+".partial");
                    if(!converted.createNewFile())throw new IOException("Destino temporário ocupado.");
                    try(FileOutputStream out=new FileOutputStream(converted)){out.write(bytes);out.getFD().sync();}
                    output=converted;
                }
                PcSaveImport109.check(stopped);
                plan.vault.verifyBinding125();
                PcSaveImport109.destination125(plan.vault.roots.get("pc"),plan.vault.sys,plan.engine,dest,false);
                if(PcSaveImport109.occupied(dest,plan.engine,slot))throw new IOException("O slot ficou ocupado. Arquivo original preservado.");
                GameTree106.publish(output,child(dest,PcSaveImport109.targetName(plan.engine,slot)),false);
                published=true;
                message=PcSaveImport109.vn(plan.engine)?"Save preparado. Abra a VN para concluir a importação no slot escolhido; o progresso não será carregado automaticamente.":"Save importado para o slot "+slot+". Carregue pelo próprio jogo"+(PcSaveImport109.modern(plan.engine)?" (Salvar e carregar do Forja).":".");
                try{plan.vault.backup();}catch(Exception backup){message+=" Não foi possível conferir os dados na .Forja; o arquivo de origem continua preservado.";}
            }catch(Exception failure){message=published?"Save copiado; confira o slot.":failure instanceof IOException&&failure.getMessage()!=null?failure.getMessage():"Save inválido ou incompatível. O original foi preservado.";}
            finally{if(staged!=null)staged.delete();if(converted!=null)converted.delete();}
            final String result=message;
            activity.runOnUiThread(()->{if(progress.isShowing())progress.dismiss();pcImportMessage109(result);});
        });
    }
    @JavascriptInterface public void saveMetadata156(String json,String request){
        if(request==null||!request.matches("[0-9]{1,32}")||json==null||json.length()>65536||closed)return;
        worker.execute(()->{
            boolean ok=false;
            try{
                if(rootFreeze109)throw new IOException("Biblioteca ocupada");
                JSONObject data=new JSONObject(json);
                String id=data.getString("gameId"),sys=data.getString("system");
                if(!id.startsWith("saf53:"+sys+":content://")||!GameVault106.identityHash106(data.optString("sha106")))
                    throw new IOException("Jogo sem identificação");
                JSONObject fields=GameMetadata156.validate(sys,data.getJSONObject("fields"));
                GameVault106 vault=vault106(data);
                GameMetadata156.save(vault,fields);
                ok=true;
            }catch(Exception e){android.util.Log.w("Forja","Falha ao salvar metadados: "+e.getClass().getSimpleName());}
            evaluate("window.ForjaMetadata156 && window.ForjaMetadata156("+JSONObject.quote(request)+","+ok+")");
        });
    }
    @JavascriptInterface public void sync106(String json,boolean refresh){if(rootFreeze109)return;
        if(closed||json==null||json.length()>65536)return;
        worker.execute(()->{
            String id="",hash="";
            try{
                JSONObject data=new JSONObject(json);
                id=data.getString("gameId");hash=data.optString("sha106");
                GameVault106 v=existingVault150(data);
                if(v==null){
                    JSONObject covers=unopenedCovers150(data);
                    evaluate("window.ForjaSync106 && window.ForjaSync106("+JSONObject.quote(id)+","+JSONObject.quote(hash)+","+covers+",{},"+refresh+",false)");
                    return;
                }
                // Cached directory identity is advisory, including when the
                // cache was evicted after scanning. Archive workspaces are
                // checked separately at extraction/launch.
                if(!refresh&&Arrays.asList("vn","rpgm").contains(data.optString("system"))
                    &&data.optString("member","").isEmpty())
                    verifyPcIdentity108(data,()->closed);
                JSONObject saved=new JSONObject();
                if(!refresh){
                    try{
                        restoreGameData122(v);
                    }catch(GameVault106.ProfileWarning122 profile){
                        trace113(v.sys,"Cópia central de perfis pendente",profile);
                        backupEvent109(v.id,v.currentSha,backupError109());warn106();
                    }
                    saved=GameVault106.read(v.snapshotFile(null));
                }
                JSONObject covers=readVaultCovers109(v);
                JSONObject fields=null;
                if(!refresh)try{fields=GameMetadata156.restore(v,data);}
                catch(Exception bad){trace113(v.sys,"Metadados preservados",bad);}
                evaluate("window.ForjaSync106 && window.ForjaSync106("+JSONObject.quote(v.id)+","+JSONObject.quote(v.currentSha)+","+covers+","+saved+","+refresh+",true,"+fields+")");
                warned106=false;
            }catch(Exception e){
                try{trace113(new JSONObject(json).optString("system"),"Sincronização de dados",e);}catch(Exception ignored){}
                if(!refresh)warn106();
                evaluate("window.ForjaSyncFailed108 && window.ForjaSyncFailed108("+JSONObject.quote(id)+","+JSONObject.quote(hash)+")");
            }
        });
    }
    @JavascriptInterface public void writeCover106(String json,String shape,String encoded,String request){if(rootFreeze109)return;
        if(closed||request==null||!request.matches("[0-9]{1,40}"))return;
        worker.execute(()->{
            boolean ok=false;
            try{
                if(json.length()>65536||encoded.length()>28000000||!shape.matches("capa|1x1|3x4|4x3"))throw new IOException();
                JSONObject data=new JSONObject(json);
                GameVault106 v=existingVault150(data);
                if(v==null)throw new GameVault106.Unopened();
                if(data.optBoolean("onlyMissingShape147")){
                    File[] matches=v.covers.listFiles((dir,name)->name.matches("(?i)"+("capa".equals(shape)?"":"(?:capa_)?")+shape+"\\.(png|jpe?g|webp)"));
                    if(matches==null||matches.length!=0)throw new IOException("Capa externa já existente.");
                }
                if(data.optBoolean("onlyMissing116")){
                    String[] names=v.covers.list();
                    if(names==null)throw new IOException();
                    for(String name:names)if(name.matches("(?i)(capa|original|(?:capa_)?(?:1x1|3x4|4x3))\\.(png|jpe?g|webp)"))throw new IOException();
                }
                byte[] bytes=android.util.Base64.decode(encoded,android.util.Base64.NO_WRAP);
                LocalGameCover.saveShape112(v.covers,shape,bytes);
                ok=true;
            }catch(Exception ignored){}
            evaluate("window.ForjaCover106 && window.ForjaCover106("+JSONObject.quote(request)+","+ok+")");
        });
    }
    // Explicit removal archives only the selected custom ratio. Other ratios
    // and the game's original artwork are not touched.
    @JavascriptInterface public void archiveCover108(String json,String shape,String request){if(rootFreeze109)return;
        if(closed||request==null||!request.matches("[0-9]{1,40}"))return;
        worker.execute(()->{
            boolean ok=false;
            List<File[]> moved=new ArrayList<>();
            try{
                if(json==null||json.length()>65536||!shape.matches("capa|1x1|3x4|4x3"))throw new IOException();
                GameVault106 v=existingVault150(new JSONObject(json));
                if(v==null)throw new GameVault106.Unopened();
                File[] candidates=v.covers.listFiles((dir,name)->name.matches("(?i)"+("capa".equals(shape)?"":"(?:capa_)?")+shape+"\\.(png|jpe?g|webp)"));
                if(candidates==null)throw new IOException();
                for(File file:candidates){
                    if(!LocalGameDiscovery121.safe(file)||!file.isFile())throw new IOException();
                }
                for(File file:candidates){
                    File dest=child(v.covers,"arquivada-"+UUID.randomUUID()+"-"+file.getName());
                    publish(file,dest,false);
                    moved.add(new File[]{file,dest});
                }
                ok=true;
            }catch(Exception failure){
                for(int i=moved.size()-1;i>=0;i--){
                    File[] pair=moved.get(i);
                    try{publish(pair[1],pair[0],false);}catch(Exception ignored){}
                }
            }
            evaluate("window.ForjaCover106 && window.ForjaCover106("+JSONObject.quote(request)+","+ok+")");
        });
    }
    // Dialogs run on the main looper. Only the serialized storage worker waits for a choice.
    private int choose106(String title,String... rows)throws Exception{
        java.util.concurrent.CompletableFuture<Integer> answer=new java.util.concurrent.CompletableFuture<>();
        activity.runOnUiThread(()->{
            if(closed||activity.isFinishing()){answer.complete(-1);return;}
            new android.app.AlertDialog.Builder(activity).setTitle(title)
                .setItems(rows,(dialog,i)->answer.complete(i)).setNegativeButton("Cancelar",(d,i)->answer.complete(-1))
                .setOnCancelListener(d->answer.complete(-1)).show();
        });
        while(!stopped106())try{return answer.get(1,java.util.concurrent.TimeUnit.SECONDS);}catch(java.util.concurrent.TimeoutException wait){}
        return -1;
    }
    private char[] password106()throws Exception{
        java.util.concurrent.CompletableFuture<char[]> answer=new java.util.concurrent.CompletableFuture<>();
        activity.runOnUiThread(()->{
            if(closed||activity.isFinishing()){answer.complete(null);return;}
            android.widget.EditText text=new android.widget.EditText(activity);
            text.setInputType(129);text.setSaveEnabled(false);
            text.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(256)});
            new android.app.AlertDialog.Builder(activity).setTitle("Senha, se houver").setView(text)
                .setPositiveButton("Extrair para .Forja",(dialog,i)->{
                    char[] value=new char[text.length()];text.getText().getChars(0,value.length,value,0);text.getText().clear();answer.complete(value);
                }).setNegativeButton("Cancelar",(d,i)->answer.complete(null)).setOnCancelListener(d->answer.complete(null)).show();
        });
        while(!stopped106())try{return answer.get(1,java.util.concurrent.TimeUnit.SECONDS);}catch(java.util.concurrent.TimeoutException wait){}
        return null;
    }
    private final class Progress106 implements ZipExtraction.Progress,AutoCloseable{
        android.app.ProgressDialog dialog;
        int last=-1;
        Progress106(String title){
            activity.runOnUiThread(()->{
                if(closed||activity.isFinishing())return;
                dialog=new android.app.ProgressDialog(activity);
                dialog.setProgressStyle(android.app.ProgressDialog.STYLE_HORIZONTAL);
                dialog.setTitle(title);dialog.setMax(100);dialog.setIndeterminate(true);
                dialog.setOnCancelListener(d->cancel106());
                dialog.setButton(-2,"Cancelar",(d,i)->cancel106());dialog.show();
            });
        }
        public void update(long written,long total){
            if(total<=0)return;
            int n=(int)(100.0*written/total);
            if(last==n)return;last=n;
            activity.runOnUiThread(()->{if(dialog!=null){dialog.setIndeterminate(false);dialog.setProgress(n);if(n==100)dialog.setMessage("Verificando…");}});
        }
        public void close(){activity.runOnUiThread(()->{if(dialog!=null)dialog.dismiss();});}
    }
    private String available106(File parent,String name)throws Exception{
        if(!child(parent,name).exists())return name;
        int dot=name.lastIndexOf('.');
        for(int i=2;i<=1000;i++){
            String candidate=dot>0?name.substring(0,dot)+" ("+i+")"+name.substring(dot):name+" ("+i+")";
            if(child(parent,candidate).exists())continue;
            if(choose106(name+" já existe","Usar "+candidate)<0)throw new java.io.InterruptedIOException();
            return candidate;
        }
        throw new IOException("Conflito de nomes");
    }
    private static void standalone106(LocalGameDiscovery121.Game game)throws IOException{
        if(game==null)throw new IOException("Jogo não identificado.");
        if(game.root.isFile()&&Arrays.asList("cue","gdi","bin","m3u","ccd","mds","img").contains(LocalGameDiscovery121.extension(game.root)))
            throw new IOException("Disco com arquivos associados. Mantenha a pasta completa na origem.");
        if(Classic158.supports(game.system))Cartridge105.classic(game.root,game.system);
        if(game.root.isFile()&&Arrays.asList("nes","snes","n64","gb","gbc","gba").contains(game.system)){
            if("n64".equals(game.system))Cartridge105.header64(game.root);
            else Cartridge105.inspect(game.root,"nes".equals(game.system),"gb".equals(game.system)||"gbc".equals(game.system),"gba".equals(game.system));
        }
    }
    private void import106(LocalScan121 scan,File archive,String request){
        cancelled106=false;File stage=null;char[] password=null;
        try{
            File library=interactiveRoot113();
            password=password106();
            if(password==null)throw new java.io.InterruptedIOException();
            String format=AdditionalArchives86.format(archive.getName());
            stage=child(library,".forja-"+UUID.randomUUID());
            String original;List<AdditionalArchives86.Entry> entries;
            try(Progress106 progress=new Progress106("Extraindo e validando "+archive.getName())){
                entries=AdditionalArchives86.inspect(archive,format,password,this::stopped106);
                String member=entries.stream().filter(e->!e.directory).findFirst().get().path;
                original=sha(archive,this::stopped106);
                AdditionalArchives86.extractPrivate(archive,format,stage,member,password,this::stopped106,progress);
                scan.inspectOnly=true;scan.walk(stage,0,false);scan.inspectOnly=false;
            }
            check(this::stopped106);
            if(scan.partial||scan.detected.isEmpty())throw new IOException("Jogo não reconhecido ou limite atingido.");
            String[] rows=new String[scan.detected.size()];
            for(int i=0;i<rows.length;i++){
                LocalGameDiscovery121.Game g=scan.detected.get(i);
                rows[i]=scan.catalog.get(g.system).getString("folder")+" · "+(stage.equals(g.root)?archive.getName():stage.toPath().relativize(g.root.toPath()));
            }
            int choice=choose106("Importar para .Forja",rows);
            if(choice<0)throw new java.io.InterruptedIOException();
            LocalGameDiscovery121.Game game=scan.detected.get(choice);
            standalone106(game);
            File parent=console106(scan.catalog.get(game.system));
            String name=stage.equals(game.root)?archive.getName().replaceFirst("(?i)\\.(zip|rar|7z)$",""):game.root.getName();
            File target=child(parent,available106(parent,name));
            boolean whole=scan.detected.size()==1;
            for(AdditionalArchives86.Entry entry:entries)if(!entry.directory&&!LocalGameDiscovery121.within(game.root,VnLaunchSource.within(stage,entry.path)))whole=false;
            String hash=new GameTree106(game.root,this::stopped106).identity(game.system);
            check(this::stopped106);
            publish(game.root,target,false);
            LocalGameDiscovery121.Game installed=target.isDirectory()?LocalGameDiscovery121.pc(target):new LocalGameDiscovery121.Game(game.system,"",target,target);
            JSONObject result=localGroup121(installed,scan.roots,"",scan.catalog.get(installed.system),scan.persistentBindings(installed.system));
            if(!hash.equals(result.optString("sha106")))throw new IOException("Destino não confirmado.");
            if(whole&&choose106("Jogo verificado. Manter o pacote?","Manter "+archive.getName(),"Apagar somente o pacote original")==1){
                if(!original.equals(sha(archive,this::stopped106))||!archive.delete())notice106("Importado. O pacote original foi mantido.");
            }
            scanCallback121(request,new JSONObject().put("groups",new JSONArray().put(result)));
        }catch(Exception e){
            if(stopped106()||e instanceof java.io.InterruptedIOException)cancelPicker121(request);
            else pickerError121(request,"Importação interrompida. Verifique a autorização da .Forja, espaço livre, senha, volumes e integridade do pacote. Discos com vários arquivos exigem a pasta completa. Original preservado.");
        }finally{
            if(password!=null)Arrays.fill(password,'\0');
            if(stage!=null&&stage.exists())ZipExtraction.remove(stage);
            cancelled106=false;
        }
    }
    private void notice106(String message){
        activity.runOnUiThread(()->{if(!closed)android.widget.Toast.makeText(activity,message,android.widget.Toast.LENGTH_LONG).show();});
    }
    @JavascriptInterface public void organize106(String json,String request,boolean move){if(rootFreeze109)return;
        if(closed||json==null||json.length()>4194304||request==null||!request.matches("[0-9]{1,40}"))return;
        worker.execute(()->{
            cancelled106=false;JSONArray groups=new JSONArray();int failed=0;
            try{
                JSONObject input=new JSONObject(json);JSONArray items=input.getJSONArray("items");
                if(items.length()<1||items.length()>1000)throw new IOException();
                LocalScan121 scan=new LocalScan121(input.getJSONArray("catalog"),groups,roots121());
                File managed=interactiveRoot113();
                if(choose106(move?"Excluir as origens somente após verificar cada cópia?":"Copiar e usar o destino na biblioteca?",(move?"Mover ":"Copiar ")+items.length()+" jogo(s)")<0){cancelPicker121(request);return;}
                for(int i=0;i<items.length()&&!stopped106();i++)try{
                    JSONObject item=items.getJSONObject(i);
                    String sys=item.getString("system"),id=item.getString("gameId"),uri=item.getString("uri");
                    File src=resolveLocal121(Uri.parse(uri),scan.roots);
                    if(!id.equals("saf53:"+sys+":"+uri)||LocalGameDiscovery121.within(managed,src)||scan.roots.containsValue(src)||
                        src.getName().matches("(?i)download(s)?|documents|dcim|android|movies|pictures|games|jogos|music|\\.?forja"))throw new IOException();
                    LocalGameDiscovery121.Game game=src.isDirectory()?LocalGameDiscovery121.pc(src):LocalGameDiscovery121.rom(src,scan.ext,scan.folders,sys,true);
                    standalone106(game);
                    if(!game.root.equals(src)||!sys.equals(game.system))throw new IOException();
                    if(src.isDirectory()){
                        for(File nested:LocalGameDiscovery121.children(src)){
                            if(nested.isDirectory()&&!nested.getName().equalsIgnoreCase("game")&&LocalGameDiscovery121.pc(nested)!=null)throw new IOException("Pasta compartilhada");
                            if(nested.isFile()&&LocalGameDiscovery121.rom(nested,scan.ext,scan.folders,"",false)!=null)throw new IOException("Outros jogos na pasta");
                        }
                    }
                    File parent=console106(scan.catalog.get(sys));
                    String name=available106(parent,src.getName());
                    try(Progress106 progress=new Progress106((i+1)+"/"+items.length()+" · "+name)){
                        GameTree106 tree=new GameTree106(src,this::stopped106);
                        String hash=tree.identity(sys);
                        String recorded=activity.getPreferences(0).getString("game."+key(id),"");
                        if(!hash.equals(item.optString("sha106"))||!recorded.isEmpty()&&!hash.equals(recorded))throw new IOException("Jogo alterado");
                        if(recorded.isEmpty())bind106(id,hash);
                        GameVault106 old=vault106(item);old.restore();old.backup();
                        File target=tree.copy(parent,name,progress);
                        JSONObject record=localGroup121(src.isDirectory()?LocalGameDiscovery121.pc(target):new LocalGameDiscovery121.Game(sys,"",target,target),scan.roots,"",scan.catalog.get(sys),scan.persistentBindings(sys));
                        if(!hash.equals(record.optString("sha106")))throw new IOException();
                        if(!managed.equals(dataRoot111()))throw new IOException("Pasta de destino mudou");
                        item.put("gameId","saf53:"+sys+":"+record.getString("uri"));
                        GameVault106 next=vault106(item);
                        if(!old.home.equals(next.home))throw new IOException();
                        next.restore();
                        groups.put(record.put("previous106",id));
                        if(move&&(!managed.equals(dataRoot111())||!tree.removeAfterCopy(target)))
                            notice106("Apenas copiado. Verifique a origem de "+name);
                    }
                }catch(Exception failure){failed++;notice106("Transferência incompleta. Verifique permissões, espaço ou arquivos associados. Origem preservada quando não verificada.");}
                scanCallback121(request,new JSONObject().put("groups",groups).put("partial",stopped106()||failed>0));
            }catch(java.io.InterruptedIOException stop){cancelPicker121(request);}
            catch(SecurityException denied){pickerError121(request,"Permita acesso aos arquivos do aparelho para organizar os jogos.");}
            catch(Exception e){pickerError121(request,"Não foi possível preparar o destino. Confira a pasta do Forja e o espaço no armazenamento.");}
            finally{cancelled106=false;}
        });
    }

    private final Activity activity;
    private final WebView web;
    private final java.util.concurrent.ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor();
    private final Map<String,String> ids = new HashMap<>();
    private final Map<String,String> tokens = new HashMap<>();
    private int sequence;
    private volatile boolean closed;
    private final java.util.concurrent.atomic.AtomicReference<String> activeExtraction=new java.util.concurrent.atomic.AtomicReference<>();
    private volatile String cancelledExtraction="";

    ForjaFolders(Activity activity, WebView web) {
        this.activity=activity; this.web=web;
        rootFreeze109=new File(activity.getFilesDir(),"root-migration109").exists();
        if(!rootFreeze109)worker.execute(this::cleanOldExtractionStages);
    }
    private java.io.File internalExtraction82(){return new java.io.File(activity.getFilesDir(),"extracted-games");}
    private java.io.File sdExtraction82(String uuid) throws java.io.IOException {
        android.os.storage.StorageManager manager=activity.getSystemService(android.os.storage.StorageManager.class);
        if(manager==null)throw new java.io.IOException("Cartão SD indisponível");
        for(java.io.File dir:activity.getExternalFilesDirs(null)){
            if(dir==null)continue;
            android.os.storage.StorageVolume volume=manager.getStorageVolume(dir);
            if(volume==null||!volume.isRemovable()||volume.getUuid()==null||!"mounted".equals(android.os.Environment.getExternalStorageState(dir)))continue;
            if(uuid!=null&&!uuid.equals(volume.getUuid()))continue;
            return new java.io.File(dir,"extracted-games");
        }
        throw new java.io.IOException("Cartão SD indisponível");
    }
    private String extractionVolume82(java.io.File parent) throws java.io.IOException {
        android.os.storage.StorageManager manager=activity.getSystemService(android.os.storage.StorageManager.class);
        android.os.storage.StorageVolume volume=manager==null?null:manager.getStorageVolume(parent);
        if(volume==null||!volume.isRemovable()||volume.getUuid()==null)throw new java.io.IOException("Cartão SD indisponível");
        return volume.getUuid();
    }
    private java.io.File manifestRoot82(JSONObject owner) throws java.io.IOException {
        String volume=owner==null?"":owner.optString("volume82","");
        return volume.isEmpty()?internalExtraction82():sdExtraction82(volume);
    }
    private java.util.List<java.io.File> mountedExtractionParents89(){
        java.util.List<java.io.File> parents=new java.util.ArrayList<>();parents.add(internalExtraction82());
        android.os.storage.StorageManager manager=activity.getSystemService(android.os.storage.StorageManager.class);
        if(manager!=null)for(java.io.File dir:activity.getExternalFilesDirs(null)){
            if(dir==null)continue;
            android.os.storage.StorageVolume volume=manager.getStorageVolume(dir);
            if(volume!=null&&volume.isRemovable()&&volume.getUuid()!=null&&"mounted".equals(android.os.Environment.getExternalStorageState(dir)))parents.add(new java.io.File(dir,"extracted-games"));
        }
        return parents;
    }
    private void cleanOldExtractionStages(){
        try{StorageMaintenance89.run(activity.getCacheDir(),true,System.currentTimeMillis(),true,()->closed||((MainActivity)activity).vnSessionActive110());}catch(Exception ignored){}
        for(java.io.File parent:mountedExtractionParents89())try{
            StorageMaintenance89.run(parent,false,System.currentTimeMillis(),true,()->closed);
            VnWorkspace103.cleanOrphans110(parent,new java.io.File(activity.getFilesDir(),"vn-leases"),
                System.currentTimeMillis(),()->closed||((MainActivity)activity).vnSessionActive110()||vnPending102.get()!=null||rpgPending113.get()!=null);
        }catch(Exception ignored){}
    }
    @JavascriptInterface public void storageMaintenance89(String request,boolean remove){if(rootFreeze109)return;
        if(closed||request==null||!request.matches("[0-9]{1,40}"))return;
        worker.execute(()->{
            JSONObject result=new JSONObject();
            try{
                if(activeExtraction.get()!=null)throw new java.io.IOException("Extração em andamento");
                JSONArray volumes=new JSONArray();long now=System.currentTimeMillis(),bytes=0,removedBytes=0;int count=0,removed=0,errors=0;boolean partial=false;
                StorageMaintenance89.Result cache=StorageMaintenance89.run(activity.getCacheDir(),true,now,remove,()->closed||((MainActivity)activity).vnSessionActive110());
                bytes+=cache.bytes;count+=cache.count;removed+=cache.removed;removedBytes+=cache.removedBytes;errors+=cache.errors;partial|=cache.partial;
                for(java.io.File parent:mountedExtractionParents89()){
                    if(closed)throw new java.io.IOException();
                    java.io.File volumeParent=parent.getParentFile();
                    boolean internal=parent.equals(internalExtraction82());
                    volumes.put(new JSONObject().put("name",internal?"Memória interna":"Cartão SD").put("total",volumeParent.getTotalSpace()).put("free",volumeParent.getUsableSpace()));
                    try{
                        StorageMaintenance89.Result r=StorageMaintenance89.run(parent,false,now,remove,()->closed);
                        bytes=Math.addExact(bytes,r.bytes);count+=r.count;removed+=r.removed;removedBytes=Math.addExact(removedBytes,r.removedBytes);errors+=r.errors;partial|=r.partial;
                    }catch(Exception ex){errors++;partial=true;}
                }
                result.put("volumes",volumes).put("temporaryBytes",bytes).put("temporaryCount",count).put("removedBytes",removedBytes).put("removed",removed).put("errors",errors).put("partial",partial);
            }catch(Exception ex){try{result.put("error","Não foi possível consultar o armazenamento. Confira se há uma extração em andamento.");}catch(Exception ignored){}}
            evaluate("window.ForjaStorageResult89 && window.ForjaStorageResult89("+JSONObject.quote(request)+","+result.toString()+")");
        });
    }
    @JavascriptInterface public void choose() {if(rootFreeze109)return;
        activity.runOnUiThread(() -> {if(!closed)((MainActivity)activity).authorizeStorageThenChoose();});
    }
    void storageAuthorized149(){
        // The Android special access grant permits real filesystem operations.
        // A SAF tree is still useful for the file-manager UI, but its provider
        // may hide dot directories. Authorizing the emulator must not depend on it.
        String setup=setupFolders121;
        if(setup==null||!directWrite111()){openTreePicker();return;}
        setupFolders121=null;
        worker.execute(()->{
            try{
                File root=interactiveRoot113();
                initializeDirect149(root,setup);
                notifyChange("Pasta .Forja reconhecida e gravação verificada.");
            }catch(java.io.InterruptedIOException cancelled){notifyChange("Seleção da .Forja cancelada.");}
            catch(Exception unavailable){
                setupFolders121=setup;
                notifyChange("Não foi possível confirmar o destino anterior. Selecione .Forja ou sua pasta superior.");
                openTreePicker();
            }
        });
    }
    private void initializeDirect149(File root,String json)throws Exception{
        JSONArray groups=new JSONArray(json);
        if(groups.length()>20)throw new IOException("Catálogo inválido");
        int count=0;
        for(int i=0;i<groups.length();i++){
            JSONObject group=groups.getJSONObject(i);validName(group.getString("name"));
            JSONArray consoles=group.getJSONArray("consoles");count+=consoles.length();
            for(int j=0;j<consoles.length();j++)validName(consoles.getString(j));
        }
        if(count>60)throw new IOException("Catálogo inválido");
        LocalGameDiscovery121.verifyWritable139(root);
        LocalGameDiscovery121.ensureDirectory139(root,"- Capturas de Tela");
        LocalGameDiscovery121.ensureDirectory139(root,"- Dados");
        for(int i=0;i<groups.length();i++){
            JSONObject group=groups.getJSONObject(i);
            File brand=LocalGameDiscovery121.ensureDirectory139(root,group.getString("name"));
            JSONArray consoles=group.getJSONArray("consoles");
            for(int j=0;j<consoles.length();j++)LocalGameDiscovery121.ensureDirectory139(brand,consoles.getString(j));
        }
        new File(root,".nomedia").createNewFile();
    }
    void openTreePicker() {
        if(rootFreeze109)return;
        activity.runOnUiThread(() -> {
            if (closed) return;
            try {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
                Uri saved=managedTree121();
                if(saved!=null){
                    i.putExtra(DocumentsContract.EXTRA_INITIAL_URI,DocumentsContract.buildDocumentUriUsingTree(saved,rootId(saved)));
                } else {
                    i.putExtra(DocumentsContract.EXTRA_INITIAL_URI,DocumentsContract.buildDocumentUri("com.android.externalstorage.documents","primary:Documents"));
                }
                activity.startActivityForResult(i, REQUEST);
            } catch (RuntimeException ex) { notifyChange("Não foi possível abrir o seletor de pastas."); }
        });
    }
    /** The SAF grant may be a parent directory; actual operations remain inside .Forja. */
    private static String rootLeaf121(String id){
        return id.substring(Math.max(id.lastIndexOf('/'),id.lastIndexOf(':'))+1);
    }
    private String storedRootId121(Uri tree) {
        android.content.SharedPreferences prefs=activity.getPreferences(0);
        String grant=DocumentsContract.getTreeDocumentId(tree);
        if(!tree.toString().equals(prefs.getString("forjaTree",null)))return grant;
        String root=prefs.getString("forjaRootId",grant);
        if(!root.equals(grant)&&!insideExternalRoot(tree,grant,root))throw new SecurityException("Pasta raiz inválida");
        return root;
    }
    private String rootId(Uri tree){
        String root=storedRootId121(tree);
        if(!LocalGameDiscovery121.library109(rootLeaf121(root)))throw new SecurityException("Autorize .Forja.");
        return root;
    }
    // Do not revoke or delete the former visible library. Ignore its root
    // preference for managed operations, including after an app update.
    private Uri managedTree121(){
        String stored=activity.getPreferences(0).getString("forjaTree",null);
        if(stored==null)return null;
        Uri tree=Uri.parse(stored);
        try{
            if(!"com.android.externalstorage.documents".equals(tree.getAuthority()))return null;
            String root=storedRootId121(tree);
            String direct=activity.getPreferences(0).getString(DIRECT_ROOT139,"");
            if(!direct.isEmpty()&&!direct.equalsIgnoreCase(root))return null;
            return LocalGameDiscovery121.library109(rootLeaf121(root))?tree:null;
        }
        catch(RuntimeException invalid){return null;}
    }
    private String rootName109(Uri tree){return rootLeaf121(rootId(tree));}
    private static boolean insideExternalRoot(Uri tree,String root,String child) {
        return "com.android.externalstorage.documents".equals(tree.getAuthority()) &&
            (child.equals(root)||child.startsWith(root.endsWith(":")?root:root+"/")) &&
            !child.contains("/../")&&!child.endsWith("/..")&&!child.contains("/./");
    }
    private boolean canRead(Uri tree){
        for(android.content.UriPermission p:activity.getContentResolver().getPersistedUriPermissions())
            if(p.getUri().equals(tree)&&p.isReadPermission())return true;
        return false;
    }
    private void releaseTree(Uri tree){
        try{for(android.content.UriPermission p:activity.getContentResolver().getPersistedUriPermissions())if(p.getUri().equals(tree)){
            int flags=(p.isReadPermission()?Intent.FLAG_GRANT_READ_URI_PERMISSION:0)|(p.isWritePermission()?Intent.FLAG_GRANT_WRITE_URI_PERMISSION:0);
            if(flags!=0)activity.getContentResolver().releasePersistableUriPermission(tree,flags);
        }}catch(RuntimeException ignored){}
    }
    // Only select/create .Forja inside an authorized parent.
    private String selectRoot109(Uri tree,String grant,int flags)throws Exception{
        String hidden=null;
        Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,grant);
        String[] cols={DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE};
        try(Cursor c=activity.getContentResolver().query(children,cols,null,null,null)){
            if(c==null)throw new IOException();
            while(c.moveToNext()){
                if(!LocalGameDiscovery121.library109(c.getString(1)))continue;
                if(hidden!=null||!DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2)))throw new IOException();
                hidden=c.getString(0);
            }
        }
        // Some providers omit dot directories from listings.
        if(storageRead121()){
            File parent=resolveLocal121(DocumentsContract.buildDocumentUri(tree.getAuthority(),grant),roots121());
            File existing=LocalGameDiscovery121.existingDirectory(parent,".Forja");
            if(existing!=null){
                String local=grant+(grant.endsWith(":")?"":"/")+existing.getName();
                if(hidden!=null&&!hidden.equals(local))throw new IOException("Pasta .Forja ambígua");
                hidden=local;
            }
        }
        if(hidden!=null)return hidden;
        if((flags&Intent.FLAG_GRANT_WRITE_URI_PERMISSION)==0)throw new IOException();
        return ensureDirectory(tree,grant,".Forja");
    }
    @JavascriptInterface public void chooseRoot109(boolean visible,String groups){if(rootFreeze109)return;
        if(visible){notifyChange("A pasta padrão agora é .Forja.");return;}
        if(closed||groups==null||groups.length()>16000)return;
        // Explicit destination change remains a distinct action; it must not
        // be redirected automatically to the current pinned root.
        setupFolders121=groups;
        if(directWrite111())openTreePicker();else choose();
    }
    void selected(int result, Intent data) {
        if(rootFreeze109)return;
        String setup=setupFolders121;setupFolders121=null;
        if(closed || result!=Activity.RESULT_OK || data==null || data.getData()==null)return;
        Uri uri=data.getData();
        int flags=data.getFlags()&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        if(!DocumentsContract.isTreeUri(uri)||(flags&Intent.FLAG_GRANT_READ_URI_PERMISSION)==0){notifyChange("Autorize a leitura da pasta .Forja.");return;}
        worker.execute(()->{
            String old=activity.getPreferences(0).getString("forjaTree",null);
            boolean wasGranted=canRead(uri);
            try{
                if(closed)return;
                if((flags & Intent.FLAG_GRANT_WRITE_URI_PERMISSION)!=0) {
                    activity.getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                } else {
                    activity.getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);
                }
                if(!"com.android.externalstorage.documents".equals(uri.getAuthority()))throw new SecurityException();
                String grant=DocumentsContract.getTreeDocumentId(uri),root=grant;
                String name;
                try(Cursor c=activity.getContentResolver().query(DocumentsContract.buildDocumentUriUsingTree(uri,grant),new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null)){
                    if(c==null||!c.moveToFirst()||!DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(1)))throw new SecurityException();
                    name=c.getString(0);
                }
                if(!LocalGameDiscovery121.library109(name)){
                    if("Forja".equalsIgnoreCase(name)||!"com.android.externalstorage.documents".equals(uri.getAuthority()))throw new SecurityException();
                    root=selectRoot109(uri,grant,flags);
                    if(!insideExternalRoot(uri,grant,root)||root.equals(grant))throw new SecurityException();
                }
                if(closed||activeVault108!=null||activeExtraction.get()!=null||upload90!=null||download90!=null)throw new IllegalStateException();
                try(Cursor check=activity.getContentResolver().query(DocumentsContract.buildDocumentUriUsingTree(uri,root),
                        new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null)){
                    if(check==null||!check.moveToFirst()||!LocalGameDiscovery121.library109(check.getString(0))||
                       !DocumentsContract.Document.MIME_TYPE_DIR.equals(check.getString(1)))throw new IOException();
                }
                if(!activity.getPreferences(0).edit().putString("forjaTree",uri.toString()).putString("forjaRootId",root).remove("directRoot113").remove(DIRECT_ROOT139).commit())throw new IllegalStateException();
                if(old!=null&&!old.equals(uri.toString()))releaseTree(Uri.parse(old));
                linked106.clear();ids.clear();tokens.clear();notifyChange("");
                if(setup!=null)initialize(setup);
            }catch(Exception ex){
                if(!wasGranted&&!uri.toString().equals(old))releaseTree(uri);
                notifyChange("Autorize .Forja ou Documents com leitura e escrita. A pasta Forja antiga não foi alterada.");
            }
        });
    }
    // Exclusive migration flow. Normal bridge calls stay blocked until the
    // launcher acknowledges both its library and cover database.
    static final int ROOT_MIGRATION_REQUEST109=47;
    private volatile boolean rootFreeze109;
    private volatile RootMigrationJournal109 rootPrepared109;
    private volatile String rootInventory109;
    private volatile RootMigration109.Plan rootPlan109;
    private volatile boolean rootRecoverPicker109;
    private Uri rootNewGrant109;
    private boolean rootNewGrantWasPresent109;
    private String publicGameName109(String system,String id)throws IOException{
        String original=activity.getPreferences(0).getString("rootPublic109."+key(id),null);
        if(original==null)return "Jogo-"+key(system+"\n"+id);
        if(!original.startsWith("saf53:"+system+":")||original.length()>8192)throw new IOException("Identidade de cópia pública inválida");
        return "Jogo-"+key(system+"\n"+original);
    }
    private boolean previousRootIdentity109(String id,String candidate){
        if(candidate.equals(activity.getPreferences(0).getString("rootPublic109."+key(id),"")))return true;
        try{
            JSONArray aliases=new JSONArray(activity.getPreferences(0).getString("rootAlias109."+key(id),"[]"));
            for(int i=0;i<aliases.length();i++)if(candidate.equals(aliases.getString(i)))return true;
        }catch(Exception ignored){}
        return false;
    }
    @JavascriptInterface public boolean rootMigrationPending109(){return rootFreeze109;}
    private File rootParent109(RootMigration109.Plan plan)throws Exception{
        return resolveLocal121(DocumentsContract.buildDocumentUri(RootMigration109.AUTHORITY,plan.parent),roots121());
    }
    private void rootEvent109(String phase,String message,RootMigrationJournal109 journal){
        try{
            JSONObject result=new JSONObject().put("phase",phase).put("message",message==null?"":message);
            if(journal!=null){
                result.put("token",journal.token).put("rows",RootMigrationTransaction109.rows(journal))
                    .put("oldName",journal.plan.previous.substring(journal.plan.previous.lastIndexOf('/')+1))
                    .put("newName",journal.plan.next.substring(journal.plan.next.lastIndexOf('/')+1));
            }
            evaluate("window.ForjaRootMigrationEvent109 && window.ForjaRootMigrationEvent109("+result+")");
        }catch(Exception e){evaluate("window.ForjaRootMigrationEvent109 && window.ForjaRootMigrationEvent109({phase:'blocked',message:'Registro de migração inválido.'})");}
    }
    private boolean rootIdle109(){
        try{if(pendingForCurrentRoot109())return false;}catch(Exception unavailable){return false;}
        return !closed&&activeVault108==null&&activeExtraction.get()==null&&publicExport84.get()==null&&
            vnPending102.get()==null&&rpgPending113.get()==null&&retroPending.get()==null&&
            !((MainActivity)activity).vnSessionActive110()&&!pcSaveBusy109.get()&&!translationBusy117.get()&&!externalBackupBusy109.get()&&
            upload90==null&&download90==null&&pendingBackup79==null&&pendingLargeBackup90==null;
    }
    private void rootRelease109(boolean release){
        if(release&&rootNewGrant109!=null&&!rootNewGrantWasPresent109&&
            !rootNewGrant109.toString().equals(activity.getPreferences(0).getString("forjaTree",null)))releaseTree(rootNewGrant109);
        rootPrepared109=null;rootInventory109=null;rootPlan109=null;rootRecoverPicker109=false;rootNewGrant109=null;
        cancelled106=false;rootFreeze109=false;
    }
    private void rootPicker109(RootMigration109.Plan plan,boolean recovery){
        rootRecoverPicker109=recovery;
        activity.runOnUiThread(()->{
            try{
                if(closed)return;
                Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
                intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI,DocumentsContract.buildDocumentUri(RootMigration109.AUTHORITY,plan.parent));
                activity.startActivityForResult(intent,ROOT_MIGRATION_REQUEST109);
            }catch(Exception ex){
                worker.execute(()->{
                    if(!recovery)rootRelease109(true);
                    rootEvent109(recovery?"blocked":"cancelled","Não foi possível abrir o seletor de pastas.",null);
                });
            }
        });
    }
    @JavascriptInterface public synchronized void beginRootMigration109(boolean visible,String inventory){
        if(!closed&&!rootFreeze109)rootEvent109("cancelled","A pasta padrão agora é .Forja. Nenhum arquivo foi movido.",null);
    }
    private static String rootMessage109(Exception e){
        String message=e.getMessage();
        return message==null||message.length()>350?"Não foi possível confirmar a migração. Nenhum dado deve ser apagado.":message;
    }
    private void rootPrepare109(Uri parent)throws Exception{
        if(!rootIdle109()||rootPlan109==null||rootInventory109==null)throw new IOException("Operação interrompida");
        RootMigration109.Plan plan=rootPlan109;
        RootMigrationAndroid109.checkParent(parent,plan);
        String stored=activity.getPreferences(0).getString("forjaTree",null);
        if(stored==null||!plan.previous.equals(rootId(Uri.parse(stored))))throw new IOException("Pasta Forja mudou");
        JSONArray inventory=new JSONArray(rootInventory109);
        JSONArray rows=RootMigrationAndroid109.rows(inventory,plan,parent);
        // Verify the actual parent contains exactly the old root, not both.
        File direct=rootParent109(plan);
        File[] children=direct.listFiles();
        if(children==null)throw new IOException("Não foi possível ler a pasta-pai");
        String oldName=plan.previous.substring(plan.previous.lastIndexOf('/')+1),newName=plan.next.substring(plan.next.lastIndexOf('/')+1);
        int oldCount=0;
        for(File child:children){
            if(child.getName().equalsIgnoreCase(newName))throw new IOException("Já existe uma pasta com o nome de destino.");
            if(child.getName().equalsIgnoreCase(oldName)){
                if(!child.getName().equals(oldName)||!LocalGameDiscovery121.safe(child)||!child.isDirectory())throw new IOException("Pasta original inválida");
                oldCount++;
            }
        }
        if(oldCount!=1)throw new IOException("Pasta original não localizada");
        RootMigrationTransaction109 transaction=new RootMigrationTransaction109(activity);
        rootPrepared109=transaction.plan(plan,Uri.parse(stored),parent,rows);
        rootEvent109("plan","",rootPrepared109);
    }
    void rootMigrationSelected109(int result,Intent data){
        if(!rootFreeze109)return;
        worker.execute(()->{
            boolean recovery=rootRecoverPicker109;rootRecoverPicker109=false;
            try{
                if(result!=Activity.RESULT_OK||data==null||data.getData()==null){
                    if(!recovery)rootRelease109(true);
                    rootEvent109(recovery?"blocked":"cancelled","Autorização cancelada.",null);return;
                }
                Uri parent=data.getData();
                RootMigration109.Plan plan=recovery?RootMigrationJournal109.read(new RootMigrationTransaction109(activity).journalFile()).plan:rootPlan109;
                if(plan==null)throw new IOException("Operação interrompida");
                RootMigrationAndroid109.checkParent(parent,plan);
                rootNewGrant109=parent;rootNewGrantWasPresent109=canRead(parent);
                int flags=data.getFlags()&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                if(flags!=(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION))throw new IOException("Autorize leitura e escrita.");
                activity.getContentResolver().takePersistableUriPermission(parent,Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                if(recovery)rootRecover109();else rootPrepare109(parent);
            }catch(Exception ex){
                if(!recovery)rootRelease109(true);
                rootEvent109(recovery?"blocked":"cancelled",rootMessage109(ex),null);
            }
        });
    }
    @JavascriptInterface public void commitRootMigration109(String token,boolean accept){
        if(!rootFreeze109)return;
        worker.execute(()->{
            RootMigrationJournal109 journal=rootPrepared109;
            if(journal==null||!journal.token.equals(token))return;
            rootPrepared109=null;
            if(!accept){rootRelease109(true);rootEvent109("cancelled","Migração cancelada. Pasta preservada.",null);return;}
            try{
                if(!rootIdle109())throw new IOException("Outra operação está em andamento.");
                RootMigrationTransaction109 transaction=new RootMigrationTransaction109(activity);
                RootMigrationJournal109 published=transaction.execute(rootParent109(journal.plan),journal);
                if(published==null){rootRelease109(true);rootEvent109("cancelled","O Android não renomeou a pasta.",null);return;}
                linked106.clear();ids.clear();tokens.clear();rootEvent109("ready","",published);
            }catch(Exception ex){rootRecover109();}
        });
    }
    private void rootRecover109(){
        try{
            RootMigrationTransaction109 transaction=new RootMigrationTransaction109(activity);
            if(!transaction.journalFile().exists()){rootRelease109(true);rootEvent109("cancelled","Nenhuma troca foi realizada.",null);return;}
            RootMigrationJournal109 journal=RootMigrationJournal109.read(transaction.journalFile());
            RootMigrationJournal109 published=transaction.recover(rootParent109(journal.plan),journal);
            if(published==null){rootRelease109(true);rootEvent109("cancelled","Troca interrompida antes de renomear. Pasta preservada.",null);return;}
            linked106.clear();ids.clear();tokens.clear();
            rootEvent109("ready","",published);
        }catch(Exception ex){rootEvent109("blocked",rootMessage109(ex),null);}
    }
    @JavascriptInterface public void resumeRootMigration109(){
        if(closed)return;
        worker.execute(this::rootRecover109);
    }
    @JavascriptInterface public void authorizeRootRecovery109(){
        if(closed||!rootFreeze109)return;
        worker.execute(()->{
            try{rootPicker109(RootMigrationJournal109.read(new RootMigrationTransaction109(activity).journalFile()).plan,true);}
            catch(Exception ex){rootEvent109("blocked",rootMessage109(ex),null);}
        });
    }
    @JavascriptInterface public void acknowledgeRootMigration109(String token){
        if(!rootFreeze109)return;
        worker.execute(()->{
            try{
                RootMigrationTransaction109 transaction=new RootMigrationTransaction109(activity);
                RootMigrationJournal109 journal=RootMigrationJournal109.read(transaction.journalFile());
                if(!journal.token.equals(token))throw new IOException("Confirmação de migração inválida");
                transaction.acknowledge(rootParent109(journal.plan),journal);
                if(!journal.previousTree.equals(journal.nextTree)&&journal.plan.previous.equals(DocumentsContract.getTreeDocumentId(Uri.parse(journal.previousTree))))releaseTree(Uri.parse(journal.previousTree));
                rootRelease109(false);rootEvent109("complete","Pasta Forja renomeada.",null);
            }catch(Exception ex){rootEvent109("blocked",rootMessage109(ex),null);}
        });
    }
    @JavascriptInterface public void list(String token, String request) {if(rootFreeze109)return;
        if (closed || token == null || request == null || token.length()>40 || request.length()>40) return;
        worker.execute(() -> {
            JSONObject result=new JSONObject();
            try {
                Uri tree=managedTree121();
                result.put("bound",tree!=null && canRead(tree));
                result.put("writable",tree!=null && canWrite(tree));
                JSONArray entries=new JSONArray();
                result.put("entries",entries);
                if (tree!=null) {
                    String root=rootId(tree);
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
        Uri tree=managedTree121();
        if(tree==null||!canWrite(tree))throw new SecurityException();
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
    @JavascriptInterface public void createFolder(String token,String name) {if(rootFreeze109)return;
        if(closed || token==null || token.length()>40) return;
        worker.execute(() -> {
            try {
                Uri tree=writableTree();
                String parent=token.isEmpty()?rootId(tree):ids.get(token);
                if(parent==null) throw new SecurityException();
                ensureDirectory(tree,parent,name);
                notifyWrite(token,"Pasta disponível.","");
            } catch(Exception ex) { notifyWrite(token,"","Não foi possível criar a pasta. Confira o nome e a permissão de escrita."); }
        });
    }
    @JavascriptInterface public void initialize(String json) {if(rootFreeze109)return;
        if(closed || json==null || json.length()>16000) return;
        worker.execute(() -> {
            try {
                if(directWrite111()){
                    initializeDirect149(interactiveRoot113(),json);
                    notifyWrite("","Estrutura .Forja preparada.","");
                    return;
                }
                Uri tree=writableTree();
                String root=rootId(tree);
                try(Cursor c=activity.getContentResolver().query(DocumentsContract.buildDocumentUriUsingTree(tree,root),new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)) {
                    if(c==null || !c.moveToFirst() || !LocalGameDiscovery121.library109(c.getString(0))) throw new IllegalArgumentException();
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
                try{
                    File base=resolveLocal121(DocumentsContract.buildDocumentUriUsingTree(tree,root),roots121());
                    if(LocalGameDiscovery121.safe(base)&&base.isDirectory()&&LocalGameDiscovery121.library109(base.getName()))
                        new File(base,".nomedia").createNewFile();
                }catch(IOException|SecurityException ignored){ /* Some providers only allow SAF access. */ }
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

    // Read-only direct storage discovery uses the same Android storage grant
    // already required to run unpacked PC games. SAF still owns write/delete.
    private boolean storageRead121(){
        return android.os.Build.VERSION.SDK_INT>=30?android.os.Environment.isExternalStorageManager():
            activity.checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE)==android.content.pm.PackageManager.PERMISSION_GRANTED;
    }
    private java.util.Map<String,java.io.File> roots121()throws java.io.IOException{
        if(!storageRead121())throw new SecurityException("Autorize arquivos, mídia e cartão SD.");
        java.util.Map<String,java.io.File> roots=new java.util.LinkedHashMap<>();
        java.io.File primary=android.os.Environment.getExternalStorageDirectory().getCanonicalFile();
        if(primary.isDirectory()&&primary.canRead())roots.put("primary",primary);
        android.os.storage.StorageManager manager=activity.getSystemService(android.os.storage.StorageManager.class);
        if(manager!=null)for(android.os.storage.StorageVolume volume:manager.getStorageVolumes()){
            String uuid=volume.getUuid();
            if(uuid==null||!uuid.matches("[A-Za-z0-9-]+"))continue;
            java.io.File path=android.os.Build.VERSION.SDK_INT>=30?volume.getDirectory():new java.io.File("/storage",uuid);
            if(path!=null){path=path.getCanonicalFile();if(path.isDirectory()&&path.canRead())roots.put(uuid,path);}
        }
        return roots;
    }
    private static boolean privateStorage121(String relative){
        String n=relative.toLowerCase(java.util.Locale.ROOT);
        return n.equals("android/data")||n.startsWith("android/data/")||n.equals("android/obb")||n.startsWith("android/obb/");
    }
    static java.io.File resolveLocal121(Uri uri,java.util.Map<String,java.io.File> roots)throws java.io.IOException{
        if(!"content".equals(uri.getScheme())||!"com.android.externalstorage.documents".equals(uri.getAuthority()))throw new SecurityException("Origem PC fora da autorização");
        String id=DocumentsContract.getDocumentId(uri);
        if(DocumentsContract.isTreeUri(uri)){
            // This is a direct filesystem read, independently authorized by
            // roots121(). Retain valid old tree URIs after reauthorizing .Forja,
            // but reject a document outside its own encoded tree boundary.
            if(!insideExternalRoot(uri,DocumentsContract.getTreeDocumentId(uri),id))
                throw new SecurityException("Origem PC fora da autorização");
        }
        return volumeFile113(id,roots);
    }
    private static File volumeFile113(String id,Map<String,File> roots)throws IOException{
        int split=id.indexOf(':');if(split<=0)throw new java.io.IOException("Volume PC inválido");
        String volume=id.substring(0,split),relative=id.substring(split+1);
        if(privateStorage121(relative))throw new SecurityException("Origem PC fora da autorização");
        java.io.File root=null;
        for(java.util.Map.Entry<String,java.io.File> e:roots.entrySet())if(volume.equalsIgnoreCase(e.getKey())){root=e.getValue();break;}
        if(root==null)throw new java.io.IOException("Volume PC indisponível");
        return relative.isEmpty()?root:VnLaunchSource.within(root,relative);
    }
    private Uri localUri121(java.io.File file,java.util.Map<String,java.io.File> roots)throws java.io.IOException{
        if(!LocalGameDiscovery121.safe(file))throw new java.io.IOException("Link simbólico não permitido");
        for(java.util.Map.Entry<String,java.io.File> row:roots.entrySet()){
            java.io.File root=row.getValue();if(!LocalGameDiscovery121.within(root,file))continue;
            String relative=file.equals(root)?"":file.getPath().substring(root.getPath().length()+1);
            if(privateStorage121(relative))throw new SecurityException("Origem PC fora da autorização");
            String id=row.getKey()+":"+relative;
            Uri tree=managedTree121();
            if(tree!=null&&insideExternalRoot(tree,rootId(tree),id))return DocumentsContract.buildDocumentUriUsingTree(tree,id);
            return DocumentsContract.buildDocumentUri("com.android.externalstorage.documents",id);
        }
        throw new SecurityException("Origem PC fora da autorização");
    }
    // Private cache of verified identities, never keyed by name or size alone.
    private android.content.SharedPreferences scanCache108(){
        return activity.getSharedPreferences("forja-scan-cache-108",Activity.MODE_PRIVATE);
    }
    private void flushScanCache108(ScanJob107 job){
        if(job.cacheWrite108!=null){job.cacheWrite108.apply();job.cacheWrite108=null;job.cacheWrites108=0;}
    }
    private void cacheIdentity108(String id,String stamp,String sha,String titleKey){
        if(stamp==null)return;
        ScanJob107 job=scanContext107.get();
        if(job==null)return;
        if(job.cacheWrite108==null)job.cacheWrite108=scanCache108().edit();
        job.cacheWrite108.putString(key(id),stamp+":"+sha+(titleKey==null?"":":"+titleKey));
        if(++job.cacheWrites108>=32)flushScanCache108(job);
    }
    private String stamp108(GameTree106 tree)throws IOException{
        java.security.MessageDigest md=GameTree106.digest();
        for(File file:tree.items){
            GameTree106.check(tree.stop);
            if(!tree.identityMember(file))continue;
            try{
                android.system.StructStat st=android.system.Os.lstat(file.getPath());
                if(!android.system.OsConstants.S_ISREG(st.st_mode)||st.st_ino==0||st.st_mtime<=0||st.st_ctime<=0)return null;
                String row=tree.relative(file)+"\u0000"+st.st_dev+":"+st.st_ino+":"+st.st_size+":"+st.st_mtime+":"+st.st_ctime+"\n";
                md.update(row.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }catch(android.system.ErrnoException|SecurityException e){return null;}
        }
        return GameTree106.hex(md.digest());
    }
    private String discStamp115(GameTree106 tree,String system)throws IOException{
        Cartridge105.Discs set=new Cartridge105.Discs(tree.root,null,tree.stop);
        set.metadataOnly=true;set.keepCue=Classic158.disc(system);set.floppies="x68".equals(system);
        set.add(tree.root.getCanonicalFile(),0);
        tree.size=set.totalBytes;
        for(File f:set.names.keySet())if(f.lastModified()<=0)return null;
        return set.hash();
    }
    private String scanIdentity108(GameTree106 tree,String system,String id)throws IOException{
        if("psp".equals(system)){
            // Avoid repeated full disc reads on slower devices.
            // Reuse only the already bound digest for an unchanged file.
            // PspLaunch140 independently hashes every byte before each launch.
            String stamp=stamp108(tree),old=activity.getPreferences(0).getString("game."+key(id),"");
            if(stamp!=null&&old.matches("[0-9a-f]{64}")&&(stamp+":"+old).equals(scanCache108().getString(key(id),"")))return old;
            String sha=tree.identity(system);
            if(stamp!=null&&stamp.equals(stamp108(tree)))cacheIdentity108(id,stamp,sha,null);
            return sha;
        }
        if("ps1".equals(system)||Classic158.disc(system,tree.root)){
            // The CUE or M3U may stay unchanged while a referenced track changes.
            String stamp=discStamp115(tree,system);
            String old=activity.getPreferences(0).getString("game."+key(id),"");
            if(stamp!=null&&old.matches("[0-9a-f]{64}")&&(stamp+":"+old).equals(scanCache108().getString(key(id),"")))return old;
            String sha=tree.identity(system);
            if(stamp!=null&&stamp.equals(discStamp115(tree,system)))cacheIdentity108(id,stamp,sha,null);
            return sha;
        }
        boolean pc=tree.root.isDirectory()&&Arrays.asList("vn","rpgm").contains(system);
        if(!pc&&(!tree.root.isFile()||!Arrays.asList("nes","snes","n64","gb","gbc","gba","ps1").contains(system)))return tree.identity(system);
        String stamp=stamp108(tree),cached=scanCache108().getString(key(id),"");
        String old=activity.getPreferences(0).getString("game."+key(id),"");
        if(stamp!=null&&cached.matches(pc?"[0-9a-f]{64}:[0-9a-f]{64}(:1)?":"[0-9a-f]{64}:[0-9a-f]{64}:[0-9a-f]{40}")&&cached.startsWith(stamp+":")){
            String sha=cached.substring(65,129);
            if(sha.equals(old)){
                if(!pc)tree.titleKey112=cached.substring(130);
                if(pc&&!cached.endsWith(":1")){
                    // Publish the reuse marker before exposing the candidate to the library.
                    scanCache108().edit().putString(key(id),stamp+":"+sha+":1").apply();
                }
                return sha;
            }
        }
        String sha=tree.identity(system);
        String after=stamp==null?null:stamp108(pc?new GameTree106(tree.root,tree.stop):tree);
        if(stamp!=null&&stamp.equals(after))cacheIdentity108(id,stamp,sha,tree.titleKey112);
        else if(pc)scanCache108().edit().remove(key(id)).apply();
        return sha;
    }
    // A metadata cache accelerates rescans, not restoration or launching a changed game.
    // Verify actual content before using a reused PC identity; also verify when attributes
    // differ since a full scan. Never use this path for extracted archive workspaces.
    private static boolean persistent117(String value,String system){
        return GameVault106.validPersistent(value,system);
    }
    private String persistentOwnerIdentity106(JSONObject data)throws Exception{
        String persistent=data.optString("persistentId106",""),system=data.optString("system","");
        if(!persistent117(persistent,system)||!data.has("brand"))return "";
        String currentId=data.getString("gameId"),digest=data.optString("sha106","");
        String found="";
        int matches=0;
        for(JSONObject binding:readPersistentBindings106(data)){
            if(!system.equals(binding.optString("system")))continue;
            String owner=binding.optString("owner","");
            if(!owner.startsWith("saf53:"+system+":content://")||owner.length()>8192)continue;
            boolean hasPersistent=binding.has("persistentId"),sameLocation=GameVault106.identityLocation106(binding,currentId,persistent);
            String bound=hasPersistent?binding.optString("persistentId",""):owner;
            boolean sameContent=GameVault106.identityHash106(digest)&&digest.equals(binding.optString("sha256"));
            if(hasPersistent&&binding.has("sha256")&&!GameVault106.identityHash106(binding.optString("sha256",""))&&(sameLocation||persistent.equals(bound)))throw new IOException("Identidade ambígua");
            if(hasPersistent&&!persistent117(bound,system)){
                if(sameContent||sameLocation)throw new IOException("Identidade ambígua");
                continue;
            }
            boolean samePersistent=hasPersistent&&persistent.equals(bound);
            if(hasPersistent&&!samePersistent){
                if(sameContent||sameLocation)throw new IOException("Identidade ambígua");
                continue;
            }
            if(!samePersistent&&!sameLocation)continue;
            matches++;
            if(matches>1)throw new IOException("Identidade ambígua");
            found=owner;
        }
        return found;
    }
    private boolean persistentConfirmed106(JSONObject data)throws Exception{
        return !persistentOwnerIdentity106(data).isEmpty();
    }
    private void verifyPcIdentity108(JSONObject data,java.util.function.BooleanSupplier cancelled)throws Exception{
        if(!data.has("sha106")||!data.optString("root","").isEmpty())return;
        String id=data.getString("gameId"),system=data.getString("system"),source=data.getString("uri");
        if(!Arrays.asList("vn","rpgm").contains(system)||!id.equals("saf53:"+system+":"+source))throw new SecurityException();
        String expected=data.getString("sha106");
        if(!expected.matches("[0-9a-f]{64}"))throw new IOException("Identidade inválida");
        File root=resolvePcFolder113(source,system);
        GameTree106 tree=new GameTree106(root,cancelled);
        String stamp=stamp108(tree),cached=scanCache108().getString(key(id),"");
        boolean confirmed=false;
        if(data.optBoolean("identityChange106",false))try{confirmed=persistentConfirmed106(data);}
        catch(Exception unavailable){
            data.remove("identityChange106");
            data.put("bindingUnavailable121",true);
            trace113(system,"Vínculo de dados indisponível durante a verificação",unavailable);
        }
        if(!confirmed&&stamp!=null&&cached.equals(stamp+":"+expected))return;
        String actual=tree.identity(system);
        if(!actual.equals(expected)&&!confirmed)throw new IOException("A pasta mudou. Localize a versão correta.");
        data.put("sha106",actual);
        String after=stamp==null?null:stamp108(new GameTree106(root,cancelled));
        if(stamp!=null&&stamp.equals(after))
            scanCache108().edit().putString(key(id),stamp+":"+actual).apply();
    }
    private void ensurePcLaunchBinding109(JSONObject data,java.util.function.BooleanSupplier cancelled)throws Exception{
        String id=data.getString("gameId"),system=data.getString("system"),uri=data.getString("uri");
        if(!Arrays.asList("vn","rpgm").contains(system)||!id.equals("saf53:"+system+":"+uri))throw new SecurityException("Identidade inválida");
        String persistent=data.optString("persistentId106",""),known=activity.getPreferences(0).getString("game."+key(id),"");
        boolean confirmed=false;
        if(directWrite111()){
            try{interactiveRoot113();}
            catch(java.io.InterruptedIOException cancelledRoot){throw new DataFailure113("Seleção da .Forja cancelada.",cancelledRoot);}
            catch(Exception unavailable){trace113(system,"Destino .Forja indisponível",unavailable);}
        }
        data.remove("bindingUnavailable121");
        try{
            if(persistent.isEmpty()){
                String found=persistentOwner106(data,id,data.optString("sha106",""),"");
                data.put("persistentId106",found.isEmpty()?"forja-"+UUID.randomUUID():found);
            }
            confirmed=persistentConfirmed106(data);
        }
        catch(Exception unavailable){
            // Data binding is separate from source identity. Never grant a
            // changed-hash exception here; vault106 will refuse writes and
            // prepareVault108 will refuse to start until the binding is available.
            data.put("bindingUnavailable121",true);
            trace113(system,"Vínculo de dados indisponível",unavailable);
        }
        if(confirmed)data.put("identityChange106",true);else data.remove("identityChange106");
        if(!data.optString("root","").isEmpty()){
            if(!known.isEmpty()&&!data.optString("sha106","").isEmpty()&&!known.equals(data.getString("sha106")))throw new IOException("A pasta mudou. Localize a versão correta.");
            if(data.optString("sha106","").isEmpty()){
                if(!known.matches("[0-9a-f]{64}"))return;
                data.put("sha106",known);
            }
            evaluate("window.ForjaHash106 && window.ForjaHash106("+JSONObject.quote(id)+","+JSONObject.quote(data.getString("sha106"))+")");
            return;
        }
        if(data.optString("sha106","").isEmpty()){
            if(known.matches("[0-9a-f]{64}"))data.put("sha106",known);
            else{
                if(!known.isEmpty()&&!confirmed)throw new IOException("Identidade anterior inválida; escaneie novamente.");
                File source=resolvePcFolder113(uri,system);
                GameTree106 tree=new GameTree106(source,cancelled);
                String stamp=stamp108(tree),hash=tree.identity(system);
                GameTree106.check(cancelled);
                if(stamp!=null&&stamp.equals(stamp108(new GameTree106(source,cancelled))))
                    scanCache108().edit().putString(key(id),stamp+":"+hash).apply();
                data.put("sha106",hash);
                if(!confirmed)bind106(id,hash);
            }
        }
        if(!confirmed&&!known.isEmpty()&&!known.equals(data.getString("sha106")))throw new IOException("A pasta mudou. Localize a versão correta.");
        verifyPcIdentity108(data,cancelled);
        if(!confirmed&&known.isEmpty())bind106(id,data.getString("sha106"));
        evaluate("window.ForjaHash106 && window.ForjaHash106("+JSONObject.quote(id)+","+JSONObject.quote(data.getString("sha106"))+")");
    }
    private final GameMetadata156 tags156=new GameMetadata156();
    private void addTags156(JSONObject out,String system,String sha1){
        try{
            JSONObject match=tags156.lookup(activity.getAssets(),system,sha1);
            if(match!=null)out.put("catalogue156",match);
        }catch(Exception invalid){trace113(system,"Catálogo opcional",invalid);}
    }
    private RomCatalog108 romCatalog108;
    private synchronized RomCatalog108 romCatalog108(){
        if(romCatalog108==null){
            try(java.io.InputStream in=activity.getAssets().open("metadata/rom-catalog-v1.tsv")){
                romCatalog108=RomCatalog108.read(in);
            }catch(IOException unavailable){romCatalog108=RomCatalog108.empty();}
        }
        return romCatalog108;
    }
    private String[] vnRuntimeMetadata109(String uri,String sha){
        String[] values={"",""};
        if(sha==null||!sha.matches("[a-f0-9]{64}"))return values;
        try{
            File dir=new File(activity.getFilesDir().getCanonicalFile(),"translation-data/vn/"+key("vn\n"+uri));
            if(!LocalGameDiscovery121.safe(dir)||!dir.isDirectory())return values;
            File file=ForjaTranslations.file(dir,"metadata109.json");
            if(!file.isFile()||file.length()>8192||!LocalGameDiscovery121.safe(file))return values;
            JSONObject data=GameVault106.read(file);
            if(!sha.equals(data.optString("sha")))return values;
            String[] keys={"name","version"};
            for(int i=0;i<keys.length;i++){
                Object raw=data.opt(keys[i]);
                if(!(raw instanceof String))continue;
                String value=((String)raw).trim();
                if(value.length()>0&&value.length()<=256&&value.indexOf('\ufffd')<0&&value.chars().noneMatch(Character::isISOControl)){
                    String lower=value.toLowerCase(java.util.Locale.ROOT);
                    if(i==0&&(lower.equals("version")||lower.equals("game")||lower.equals("windows")||lower.equals("pc")))continue;
                    values[i]=value;
                }
            }
        }catch(Exception unavailable){ /* Metadata is optional. */ }
        return values;
    }
    void returnVnMetadata109(String id){
        if(closed||id==null||!id.startsWith("saf53:vn:")||id.length()>8192)return;
        worker.execute(()->{
            String sha=activity.getPreferences(0).getString("game."+key(id),"");
            String[] values=vnRuntimeMetadata109(id.substring("saf53:vn:".length()),sha);
            if(!values[0].isEmpty()||!values[1].isEmpty())
                evaluate("window.ForjaVnMetadata109 && window.ForjaVnMetadata109("+JSONObject.quote(id)+","+JSONObject.quote(sha)+","+JSONObject.quote(values[0])+","+JSONObject.quote(values[1])+")");
        });
    }
    private List<JSONObject> readPersistentBindings106(JSONObject row)throws Exception{
        String system=row.optString("system",row.optString("id",""));
        if(!Arrays.asList("vn","rpgm").contains(system))return Collections.emptyList();
        return readPersistentBindingsAt121(dataRootRead121(false),row);
    }
    static List<JSONObject> readPersistentBindingsAt121(File root,JSONObject row)throws Exception{
        String system=row.optString("system",row.optString("id",""));
        if(!ScanRules.isPcSystem(system))return Collections.emptyList();
        File brand=LocalGameDiscovery121.existingDirectory(root,validName(row.getString("brand")));
        File console=LocalGameDiscovery121.existingDirectory(brand,validName(row.getString(row.has("console")?"console":"folder")));
        File data=LocalGameDiscovery121.existingDirectory(console,DATA);
        if(data==null)return Collections.emptyList();
        File[] dirs=data.listFiles();
        if(dirs==null||dirs.length>6000)throw new IOException();
        List<JSONObject> bindings=new ArrayList<>();
        for(File folder:dirs){
            if(!LocalGameDiscovery121.safe(folder)||!folder.isDirectory())continue;
            try{
                File file=GameVault106.identity153(folder);
                if(!file.isFile())continue;
                JSONObject binding=GameVault106.read(file);
                if(system.equals(binding.optString("system")))bindings.add(binding);
            }catch(IOException|JSONException broken){continue;}
        }
        return bindings;
    }
    private String persistentOwner106(JSONObject row,String id,String digest,String requested)throws Exception{
        return persistentOwner106(row,id,digest,requested,null);
    }
    private String persistentOwner106(JSONObject row,String id,String digest,String requested,List<JSONObject> bindings)throws Exception{
        if(row==null)return "";
        String system=row.optString("system",row.optString("id",""));
        if(!Arrays.asList("vn","rpgm").contains(system)||!requested.isEmpty()&&!persistent117(requested,system))return "";
        if(bindings==null)bindings=readPersistentBindings106(row);
        String found="";
        int matches=0;
        for(JSONObject binding:bindings){
            String owner=binding.optString("owner",id);
            if(!owner.startsWith("saf53:"+system+":content://")||owner.length()>8192)continue;
            boolean hasPersistent=binding.has("persistentId"),sameLocation=GameVault106.identityLocation106(binding,id,requested);
            String persistent=hasPersistent?binding.optString("persistentId",""):owner;
            boolean sameContent=GameVault106.identityHash106(digest)&&digest.equals(binding.optString("sha256"));
            if(hasPersistent&&binding.has("sha256")&&!GameVault106.identityHash106(binding.optString("sha256",""))&&(sameLocation||requested.equals(persistent)))throw new IOException("Identidade ambígua");
            if(hasPersistent&&!persistent117(persistent,system)){
                if(sameContent||sameLocation)throw new IOException("Identidade ambígua");
                continue;
            }
            boolean sameRequested=!requested.isEmpty()&&requested.equals(persistent);
            if(!requested.isEmpty()&&hasPersistent&&!sameRequested&&(sameContent||sameLocation))throw new IOException("Identidade ambígua");
            boolean confirmed=requested.isEmpty()?sameLocation:sameRequested||!hasPersistent&&sameLocation;
            if(!confirmed)continue;
            matches++;
            if(matches>1)throw new IOException("Identidade ambígua");
            found=requested.isEmpty()?persistent:requested;
        }
        return found;
    }
    private JSONObject localGroup121(LocalGameDiscovery121.Game game,java.util.Map<String,java.io.File> roots)throws Exception{
        return localGroup121(game,roots,"",null);
    }
    private JSONObject localGroup121(LocalGameDiscovery121.Game game,java.util.Map<String,java.io.File> roots,String requestedPersistent)throws Exception{
        return localGroup121(game,roots,requestedPersistent,null);
    }
    private JSONObject localGroup121(LocalGameDiscovery121.Game game,java.util.Map<String,java.io.File> roots,String requestedPersistent,JSONObject row)throws Exception{
        return localGroup121(game,roots,requestedPersistent,row,null);
    }
    private JSONObject localGroup121(LocalGameDiscovery121.Game game,java.util.Map<String,java.io.File> roots,String requestedPersistent,JSONObject row,List<JSONObject> persistentBindings)throws Exception{
        String uri=localUri121(game.root,roots).toString();
        String entry=localUri121(game.entry,roots).toString();
        String name=game.root.getName(),path=game.root.equals(game.entry)?name:game.entry.getPath().substring(game.root.getPath().length()+1);
        String title="",version="";
        if("vn".equals(game.system)){
            try{
                java.io.File content=VnLaunchSource.gameDirectory(game.root);
                if(content!=null){String[] metadata=VnLaunchSource.metadata(content);title=metadata[0];version=metadata[1];}
            }catch(java.io.IOException ignored){}
        }else if("rpgm".equals(game.system)){
            String[] metadata=RpgMetadata.read(game.root);title=metadata[0];version=metadata[1];
        }
        JSONObject info=new JSONObject();
        if("rpgm".equals(game.system)){
            JSONObject fields=RpgMetadata.catalogue156(game.root);
            if(fields!=null)info.put("catalogue156",fields);
        }
        for(File p=game.root.getParentFile();p!=null;p=p.getParentFile())
            if(LocalGameDiscovery121.library109(p.getName()))info.put("inside106",true);
        if(!info.has("inside106"))info.put("inside106",false);
        try{
            phase107("Identificando "+game.root.getName());
            if("psp".equals(game.system)){
                try{PspImage140.Info psp=PspImage140.inspect(game.root);title=psp.title;version=psp.version;info.put("headerVerified113",true);}
                catch(IOException invalid){
                    // The parser's bounded, controlled message distinguishes
                    // malformed metadata from an unreadable file.
                    String reason=invalid.getMessage();
                    throw new Cartridge105.Invalid(reason!=null&&reason.startsWith("Imagem PSP inválida:")?reason:"Imagem PSP inválida ou inacessível.");
                }
            }
            if("j2me".equals(game.system)){
                try{
                    Midlet158 midlet=Midlet158.inspect(game.root);
                    title=midlet.name;version=midlet.version;
                    info.put("headerVerified113",true).put("midletProfile158",midlet.profile);
                }catch(IOException e){throw new Cartridge105.Invalid(e.getMessage());}
            }
            if(Classic158.supports(game.system))Cartridge105.classic(game.root,game.system);
            if("ps1".equals(game.system)&&!Cartridge105.accepts("ps1",game.root.getName()))throw new Cartridge105.Invalid("Disco incompatível.");
            if("n64".equals(game.system)){
                String[] h=Cartridge105.header64(game.root);title=h[0];
                info.put("region106",h[1]).put("revision106",h[2]);
            }else if(Arrays.asList("gb","gbc","gba").contains(game.system)){
                String[] h=Cartridge105.handheld(game.root,"gba".equals(game.system));title=h[0];version=h[1];
            }else if("snes".equals(game.system)||"nes".equals(game.system))title=Cartridge105.inspect(game.root,"nes".equals(game.system));
            // A cartridge with a valid header can be listed even if a later
            // metadata/stat operation fails. Launch still verifies every byte.
            if(ScanRules.isCartridgeSystem(game.system))info.put("headerVerified113",true);
            GameTree106 tree=new GameTree106(game.root,this::stopped106);
            info.put("bytes106",tree.size).put("count106",tree.items.stream().filter(File::isFile).count());
            String id="saf53:"+game.system+":"+uri;
            String digest=scanIdentity108(tree,game.system,id);
            info.put("sha106",digest).put("bytes106",tree.size);
            try{
                String persistent=persistentOwner106(row,id,digest,requestedPersistent,persistentBindings);
                if(!persistent.isEmpty())info.put("persistentId106",persistent);
            }catch(Exception unavailable){
                // A verified game stays visible even if its save association
                // cannot be read. Never invent or merge a native identity.
                info.put("bindingUnavailable121",true);
                trace113(game.system,"Busca: vínculo de dados indisponível",unavailable);
            }
            if("vn".equals(game.system)){
                String[] runtime=vnRuntimeMetadata109(uri,digest);
                if(!runtime[0].isEmpty())title=runtime[0];
                if(!runtime[1].isEmpty())version=runtime[1];
            }
            if(Arrays.asList("nes","snes","n64","gb","gbc","gba").contains(game.system)){
                RomCatalog108.Entry metadata=romCatalog108().lookup(game.system,digest,tree.titleKey112);
                if(metadata!=null){
                    title=metadata.title;if(!metadata.version.isEmpty())version=metadata.version;
                    info.put("catalog108",true);
                    addTags156(info,game.system,tree.titleKey112);
                }
            }
            String previous=activity.getPreferences(0).getString("game."+key(id),"");
            // Keep the native association when reconciliation rejects a new version at the same URI.
            if(previous.isEmpty())bind106(id,digest);
        }catch(java.io.InterruptedIOException cancelled){throw cancelled;}
        catch(Cartridge105.Invalid invalid){throw invalid;}
        catch(IOException unknown){info.put("incomplete106",true);}
        return info.put("nativeTitle122",title).put("nativeVersion122",version)
            .put("system",game.system).put("name",name).put("uri",uri)
            .put("dir",game.root.isDirectory()).put("nativeValidated121",true).put("nativeEngine121",game.engine)
            .put("files",new JSONArray().put(new JSONObject().put("name",game.entry.getName()).put("path",path).put("uri",entry).put("size",game.entry.length())));
    }
    private static final int LIBRARY_SCAN_LIMIT108=4096;
    private final class LocalScan121 {
        final java.util.Map<String,java.io.File> roots;
        final java.util.Map<String,java.util.Set<String>> ext=new java.util.LinkedHashMap<>();
        final Map<String,JSONObject> catalog=new HashMap<>();
        final Map<String,List<JSONObject>> persistentIndex=new HashMap<>();
        final Set<String> unavailableBindings=new HashSet<>();
        final List<LocalGameDiscovery121.Game> detected=new ArrayList<>();
        boolean inspectOnly;
        final java.util.Map<String,String> folders=new java.util.HashMap<>();
        final JSONArray groups;
        final java.util.Set<String> seen=new java.util.HashSet<>();
        final Set<File> visitedDirectories=new HashSet<>();
        int budget=30000,gameLimit=1000,skippedArchives,invalidRoms;
        boolean partial,checkArchives;
        File archiveLibrary;
        final Map<File,String> archives112=new java.util.LinkedHashMap<>();
        void largeLibrary108(){budget=100000;gameLimit=LIBRARY_SCAN_LIMIT108;}
        LocalScan121(JSONArray config,JSONArray groups,java.util.Map<String,java.io.File> roots)throws Exception{
            this.groups=groups;this.roots=roots;
            if(config.length()>ScanRules.MAX_SYSTEMS)throw new IllegalArgumentException();
            for(int i=0;i<config.length();i++){
                JSONObject row=config.getJSONObject(i);String id=row.getString("id");
                if(!id.matches("[a-z0-9]{1,16}"))throw new IllegalArgumentException();
                java.util.Set<String> suffixes=new java.util.HashSet<>();
                JSONArray list=row.optJSONArray("ext");if(list!=null)for(int j=0;j<list.length();j++){
                    String e=list.getString(j);if(e.matches("[a-z0-9]{1,12}"))suffixes.add(e);
                }
                catalog.put(id,row);ext.put(id,suffixes);folders.put(row.getString("folder").toLowerCase(java.util.Locale.ROOT),id);
            }
            folders.put("ps1","ps1");folders.put("psx","ps1");folders.put("n64","n64");
        }
        List<JSONObject> persistentBindings(String system)throws Exception{
            if(!persistentIndex.containsKey(system)){
                JSONObject row=catalog.get(system);
                try{persistentIndex.put(system,row==null?Collections.emptyList():readPersistentBindings106(row));}
                catch(Exception unavailable){
                    partial=true;unavailableBindings.add(system);
                    trace113(system,"Busca: pasta de dados indisponível",unavailable);
                    persistentIndex.put(system,Collections.emptyList());
                }
            }
            return persistentIndex.get(system);
        }
        void add(LocalGameDiscovery121.Game game)throws Exception{
            if(game==null||!ext.containsKey(game.system))return;
            if(groups.length()>=gameLimit){partial=true;return;}
            String key=ScanRules.dedupeKey(game.system,game.root);
            if(key!=null&&seen.add(key)){
                if(inspectOnly){if(detected.size()>=gameLimit){partial=true;return;}detected.add(game);return;}
                JSONObject group=localGroup121(game,roots,"",catalog.get(game.system),persistentBindings(game.system));
                if(unavailableBindings.contains(game.system))group.put("bindingUnavailable121",true);
                partial|=group.optBoolean("incomplete106")||group.optBoolean("bindingUnavailable121");
                groups.put(group);
            }
        }
        // Discover before hashing, then identify small cartridges first.
        // Publish only verified groups; the final callback still reconciles aliases.
        void identify108()throws Exception{
            inspectOnly=false;
            detected.sort(java.util.Comparator.comparing((LocalGameDiscovery121.Game g)->g.root.isDirectory())
                .thenComparingLong(g->g.root.isFile()?g.root.length():0L));
            ScanJob107 job=scanContext107.get();
            if(job!=null){
                job.done108=0;job.total108=detected.size();
                job.phase="Identificando jogos locais";
                reportScan107(job,job.phase,false);
            }
            JSONArray batch=new JSONArray();
            for(LocalGameDiscovery121.Game game:detected){
                if(stopped106()||groups.length()>=gameLimit){partial=true;break;}
                try{
                    JSONObject group=localGroup121(game,roots,"",catalog.get(game.system),persistentBindings(game.system));
                    if(unavailableBindings.contains(game.system))group.put("bindingUnavailable121",true);
                    partial|=group.optBoolean("incomplete106")||group.optBoolean("bindingUnavailable121");
                    String sha=group.optString("sha106","");
                    groups.put(group);
                    if(sha.matches("[0-9a-f]{64}"))batch.put(group);
                }catch(java.io.InterruptedIOException cancelled){throw cancelled;}
                catch(Cartridge105.Invalid invalid){invalidRoms++;}
                catch(Exception unavailable){partial=true;}
                if(job!=null){
                    job.done108++;job.phase="Identificando jogos locais";
                    if(batch.length()>=16||job.done108==job.total108){
                        if(batch.length()>0&&currentScan107(job)){
                            evaluate("window.ForjaScanBatch108 && window.ForjaScanBatch108("+JSONObject.quote(job.request)+","+batch.toString()+")");
                        }
                        batch=new JSONArray();
                        reportScan107(job,job.phase,false);
                    }
                }
            }
            detected.clear();
            if(job!=null){
                job.done108=0;job.total108=0;
                job.phase="Conferindo demais arquivos";
                reportScan107(job,job.phase,false);
            }
        }

        void walk(java.io.File folder,int depth,boolean storageRoot)throws Exception{
            if(stopped106()||depth>60||groups.length()>=gameLimit){partial=true;return;}
            if(!LocalGameDiscovery121.safe(folder)||!folder.isDirectory()||!visitedDirectories.add(folder))return;
            phase107("Procurando em "+folder.getName());
            java.io.File[] entries=folder.listFiles();
            if(entries==null){partial=true;return;}
            if(budget<=0){partial=true;return;}
            if(LocalGameDiscovery121.mayContainPc(entries)){
                LocalGameDiscovery121.Game pc=LocalGameDiscovery121.pc(folder);
                if(pc!=null){add(pc);return;}
            }
            java.util.Arrays.sort(entries,java.util.Comparator.comparing(java.io.File::getName,String.CASE_INSENSITIVE_ORDER));
            LocalGameDiscovery121.DiscIndex135 discIndex=new LocalGameDiscovery121.DiscIndex135(folder,entries,()->stopped106());
            for(java.io.File entry:entries){
                if(stopped106()||groups.length()>=gameLimit||detected.size()>=gameLimit){partial=true;return;}
                if(ScanRules.ignored(entry))continue;
                if(budget<=0){partial=true;return;}
                budget--;
                if(!LocalGameDiscovery121.safe(entry))continue;
                if(entry.isDirectory()){
                    if(storageRoot&&entry.getName().equalsIgnoreCase("Android"))continue;
                    try{walk(entry,depth+1,false);}
                    catch(java.io.InterruptedIOException cancelled){throw cancelled;}
                    catch(Exception inaccessible){partial=true;}
                }else if(checkArchives&&Arrays.asList("zip","rar","7z","tar","gz").contains(LocalGameDiscovery121.extension(entry))){
                    File console=LocalGameDiscovery121.archiveConsole112(archiveLibrary,entry);
                    String system=console==null?null:folders.get(console.getName().toLowerCase(java.util.Locale.ROOT));
                    JSONObject row=catalog.get(system);
                    if(console==null||row==null||!console.getParentFile().getName().equalsIgnoreCase(row.optString("brand"))||
                       !console.getName().equalsIgnoreCase(row.optString("folder"))){skippedArchives++;continue;}
                    if(archives112.size()>=64){skippedArchives++;continue;}
                    archives112.put(entry,system);
                }else try{add(LocalGameDiscovery121.rom(entry,ext,folders,"",false,discIndex));}
                catch(Cartridge105.Invalid invalid){invalidRoms++;}
                catch(java.io.InterruptedIOException cancelled){throw cancelled;}
                catch(Exception inaccessible){partial=true;}
            }
        }
    }
    private void scanCallback121(String request,JSONObject result){
        ScanJob107 context=scanContext107.get();
        if(context!=null)flushScanCache108(context);
        synchronized(this){if(scanJob107!=null&&scanJob107.request.equals(request))scanJob107=null;}
        // Keep large final library results off a single WebView IPC message.
        JSONArray groups=result.optJSONArray("groups");
        if(groups!=null&&groups.length()>64){
            for(int i=0;i<groups.length();){
                JSONArray chunk=new JSONArray();
                int chars=0;
                while(i<groups.length()&&chunk.length()<64){
                    JSONObject row=groups.optJSONObject(i++);
                    if(row==null)continue;
                    chars+=row.toString().length();chunk.put(row);
                    if(chars>=160000)break;
                }
                if(chunk.length()>0)evaluate("window.ForjaScanFinalChunk108 && window.ForjaScanFinalChunk108("+JSONObject.quote(request)+","+chunk.toString()+")");
            }
            result.remove("groups");
        }
        evaluate("window.ForjaNativeScanResult && window.ForjaNativeScanResult("+JSONObject.quote(request)+","+result.toString()+")");
    }
    @JavascriptInterface public void refreshGame109(String system,String source,String request){refreshGamePersistent117(system,source,request,"");}
    @JavascriptInterface public void refreshGamePersistent117(String system,String source,String request,String persistent){
        if(rootFreeze109)return;
        if(closed||request==null||!request.matches("[0-9]{1,40}")||persistent==null||persistent.length()>8192)return;
        ScanJob107 job=newScan107(request);
        scanTask107(job,false,()->{
            try{
                if(source==null||source.length()>8192||(!ScanRules.isPcSystem(system)&&!ScanRules.isCartridgeSystem(system)&&!"psp".equals(system)&&!"j2me".equals(system)))throw new IOException();
                Map<String,File> roots=roots121();
                File file=resolveLocal121(Uri.parse(source),roots);
                if(!LocalGameDiscovery121.safe(file))throw new IOException();
                LocalGameDiscovery121.Game game;
                if(file.isDirectory())game=LocalGameDiscovery121.pc(file);
                else if(file.isFile()&&"j2me".equals(system)){
                    File jar=Midlet158.inspect(file).jar;
                    game=new LocalGameDiscovery121.Game(system,"MIDP",jar,jar);
                }
                else if(file.isFile()&&("psp".equals(system)?Arrays.asList("iso","cso","pbp").contains(LocalGameDiscovery121.extension(file)):Cartridge105.accepts(system,file.getName())))
                    game=new LocalGameDiscovery121.Game(system,"",file,file);
                else throw new IOException();
                if(game==null||!system.equals(game.system))throw new IOException();
                JSONObject row=new JSONObject().put("system",system).put("brand",ScanRules.isPcSystem(system)?"PC":"j2me".equals(system)?"Celular":Classic158.brand(system))
                    .put("console",system.equals("vn")?"Visual Novel":system.equals("rpgm")?"RPG Maker":system.equals("psp")?"PlayStation Portable":system.equals("j2me")?"Java ME":system);
                JSONObject group=localGroup121(game,roots,persistent,row);
                if(!group.has("sha106")||group.optBoolean("incomplete106"))throw new IOException();
                if(currentScan107(job))scanCallback121(request,new JSONObject().put("groups",new JSONArray().put(group)));
            }catch(Exception e){if(currentScan107(job))pickerError121(request,"Não foi possível identificar o jogo. Confira a pasta e as permissões.");}
        });
    }
    @JavascriptInterface public void scanGeneral121(String json,String request){if(rootFreeze109)return;
        if(closed||request==null||!request.matches("[0-9]{1,40}"))return;
        if(json==null||json.length()>16000){pickerError121(request,"Catálogo inválido.");return;}
        ScanJob107 job=newScan107(request);
        scanTask107(job,false,()->{
            JSONObject result=new JSONObject();try{
                java.util.Map<String,java.io.File> roots=roots121();
                JSONArray groups=new JSONArray();LocalScan121 scan=new LocalScan121(new JSONArray(json),groups,roots);
                if(roots.isEmpty())throw new java.io.IOException("Armazenamento indisponível");
                scan.largeLibrary108();scan.inspectOnly=true;
                // Look in the managed library before spending the traversal
                // budget in unrelated device directories.
                Uri selected=managedTree121();
                if(selected!=null)try{scan.walk(selectedLocal113(selected,roots),0,false);}
                catch(java.io.InterruptedIOException stop){throw stop;}
                catch(Exception unavailable){scan.partial=true;}
                for(File root:roots.values())for(File library:LocalGameDiscovery121.defaultLibraries(root)){
                    try{scan.walk(library,0,false);}
                    catch(java.io.InterruptedIOException stop){throw stop;}
                    catch(Exception unavailable){scan.partial=true;}
                }
                for(File root:roots.values()){
                    try{scan.walk(root,0,true);}
                    catch(java.io.InterruptedIOException stop){throw stop;}
                    catch(Exception unavailable){scan.partial=true;}
                }
                scan.identify108();
                result.put("groups",groups).put("partial",scan.partial).put("invalidRoms",scan.invalidRoms);
            }catch(Exception e){try{result.put("error","Não foi possível escanear. Autorize arquivos, mídia e cartão SD.");}catch(Exception ignored){}}
            if(stopped106())cancelPicker121(request);else scanCallback121(request,result);
        });
    }
    @JavascriptInterface public void chooseGame121(String json,String request,String preferred){if(rootFreeze109)return;
        if(closed||request==null||!request.matches("[0-9]{1,40}"))return;
        if(json==null||json.length()>16000||preferred==null||preferred.length()>16){pickerError121(request,"Seleção inválida.");return;}
        ScanJob107 job=newScan107(request);
        scanTask107(job,false,()->{
            try{
                java.util.Map<String,java.io.File> roots=roots121();
                LocalScan121 scan=new LocalScan121(new JSONArray(json),new JSONArray(),roots);
                if(roots.isEmpty())throw new java.io.IOException();
                java.util.List<java.io.File> paths=new java.util.ArrayList<>(roots.values());
                String[] labels=new String[paths.size()];int i=0;
                for(String id:roots.keySet())labels[i++]=id.equals("primary")?"Memória interna":"Cartão SD ("+id+")";
                activity.runOnUiThread(()->{
                    if(!currentScan107(job)||activity.isFinishing()){cancelPicker121(request);return;}
                    reportScan107(job,"Escolha o armazenamento.",true);
                    new android.app.AlertDialog.Builder(activity).setTitle("Escolher arquivo")
                        .setItems(labels,(d,n)->browseGame121(job,scan,paths.get(n),paths.get(n),request,preferred))
                        .setNegativeButton("Cancelar",(d,n)->cancelPicker121(request)).setOnCancelListener(d->cancelPicker121(request)).show();
                });
            }catch(Exception e){pickerError121(request,"Autorize arquivos, mídia e cartão SD.");}
        });
    }
    private void cancelPicker121(String request){
        try{scanCallback121(request,new JSONObject().put("cancelled",true));}catch(Exception ignored){}
    }
    private void pickerError121(String request,String message){
        try{scanCallback121(request,new JSONObject().put("error",message));}catch(Exception ignored){}
    }
    private void selectGame121(ScanJob107 job,LocalScan121 scan,File boundary,File chosen,String request,String preferred){
        scanTask107(job,false,()->{
            try{
                phase107("Reconhecendo "+chosen.getName());
                LocalGameDiscovery121.Game game=LocalGameDiscovery121.manualSelection149(chosen,boundary,scan.ext,scan.folders,preferred);
                if(game==null)throw new IOException();
                scan.add(game);
                if(scan.groups.length()!=1)throw new IOException();
                if(currentScan107(job))scanCallback121(request,new JSONObject().put("groups",scan.groups).put("partial",scan.partial));
            }catch(java.io.InterruptedIOException stop){if(currentScan107(job))cancelPicker121(request);}
            catch(Exception e){
                trace113(preferred,"Seleção manual: reconhecimento do jogo",e);
                if(currentScan107(job)){
                    String reason=e.getMessage();
                    if(reason!=null&&(reason.startsWith("Imagem PSP inválida")||reason.startsWith("A pasta contém vários jogos.")))
                        pickerError121(request,reason);
                    else if("psp".equals(preferred)||"iso".equals(LocalGameDiscovery121.extension(chosen)))
                        pickerError121(request,"Escolha a imagem de PSP em ISO, CSO ou PBP. Confira a leitura do arquivo e a permissão de armazenamento.");
                    else pickerError121(request,"Jogo não reconhecido. Escolha a pasta, o executável, arquivo inicial, ROM ou pacote ZIP, RAR ou 7z.");
                }
            }
        });
    }
    private void browseGame121(ScanJob107 job,LocalScan121 scan,java.io.File boundary,java.io.File folder,String request,String preferred){
        scanTask107(job,false,()->{
            try{
                if(!LocalGameDiscovery121.within(boundary,folder)||!LocalGameDiscovery121.safe(folder)||!folder.isDirectory())throw new java.io.IOException();
                java.io.File[] listed=folder.listFiles();if(listed==null||listed.length>12000)throw new java.io.IOException();
                java.util.Arrays.sort(listed,java.util.Comparator.comparing((java.io.File x)->!x.isDirectory()).thenComparing(java.io.File::getName,String.CASE_INSENSITIVE_ORDER));
                java.util.List<java.io.File> entries=new java.util.ArrayList<>();
                java.util.List<String> labels=new java.util.ArrayList<>();
                if(!folder.equals(boundary)){entries.add(folder.getParentFile());labels.add("↰ Pasta anterior");}
                for(java.io.File entry:listed){
                    if(!LocalGameDiscovery121.safe(entry)||LocalGameDiscovery121.ignored(entry))continue;
                    if(entry.isDirectory()&&folder.equals(boundary)&&entry.getName().equalsIgnoreCase("Android"))continue;
                    entries.add(entry);labels.add((entry.isDirectory()?"📁 ":"")+entry.getName());
                }
                activity.runOnUiThread(()->{
                    if(!currentScan107(job)||activity.isFinishing()){cancelPicker121(request);return;}
                    reportScan107(job,"Escolha o arquivo.",true);
                    android.app.AlertDialog.Builder dialog=new android.app.AlertDialog.Builder(activity).setTitle(folder.getName())
                        .setItems(labels.toArray(new String[0]),(d,n)->{
                            java.io.File chosen=entries.get(n);
                            if(chosen.isDirectory()){browseGame121(job,scan,boundary,chosen,request,preferred);return;}
                            if(!AdditionalArchives86.format(chosen.getName()).isEmpty()){
                                reportScan107(job,"Aguardando importação do pacote.",true);
                                scanTask107(job,true,()->{reportScan107(job,"Importação do pacote.",true);import106(scan,chosen,request);});
                                return;
                            }
                            selectGame121(job,scan,boundary,chosen,request,preferred);
                        }).setNegativeButton("Cancelar",(d,n)->cancelPicker121(request)).setOnCancelListener(d->cancelPicker121(request));
                    if(!folder.equals(boundary))dialog.setNeutralButton("Selecionar pasta",(d,n)->selectGame121(job,scan,boundary,folder,request,preferred));
                    dialog.show();
                });
            }catch(Exception e){pickerError121(request,"Não foi possível abrir esta pasta.");}
        });
    }
    private volatile String setupFolders121;
    @JavascriptInterface public void authorize121(String groups){if(rootFreeze109)return;
        if(closed||groups==null||groups.length()>16000)return;
        setupFolders121=groups;choose();
    }

    private static final class ScanEntry {
        String id,name,mime; long size,modified;
        File local112;
        boolean directory() { return DocumentsContract.Document.MIME_TYPE_DIR.equals(mime); }
    }
    private static final class ScanLimit {
        int remaining=20000;
        boolean partial;
        int zipAttempts,zipInspected,zipSkipped,otherArchives,invalidRoms;
        final Map<String,List<ScanEntry>> ancestors=new HashMap<>();
        long archiveCopied108;
    }
    private java.util.List<ScanEntry> scanChildren(Uri tree,String parent,ScanLimit limit) {
        java.util.List<ScanEntry> rows=new java.util.ArrayList<>();
        String[] columns={DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE,DocumentsContract.Document.COLUMN_SIZE,DocumentsContract.Document.COLUMN_LAST_MODIFIED};
        try(Cursor c=activity.getContentResolver().query(DocumentsContract.buildChildDocumentsUriUsingTree(tree,parent),columns,null,null,null,scanContext107.get()==null?null:scanContext107.get().signal)) {
            if(c==null) { limit.partial=true; return rows; }
            while(c.moveToNext()) {
                if(stopped106() || limit.remaining--<=0) { limit.partial=true; break; }
                ScanEntry row=new ScanEntry();row.id=c.getString(0);row.name=c.getString(1);row.mime=c.getString(2);row.size=c.isNull(3)?0:c.getLong(3);row.modified=c.isNull(4)?0:c.getLong(4);
                if(row.id!=null && row.name!=null && !row.name.startsWith(".") && !row.name.equalsIgnoreCase("- Dados dos Jogos") && !row.name.equalsIgnoreCase("- Dados") && !row.name.equalsIgnoreCase("- Capturas de Tela")) rows.add(row);
            }
        }
        return rows;
    }
    private ScanEntry scanDirectory(Uri tree,String parent,String name,ScanLimit limit) {
        List<ScanEntry> children=limit.ancestors.get(parent);
        if(children==null){
            children=scanChildren(tree,parent,limit);
            limit.ancestors.put(parent,children);
        }
        for(ScanEntry r:children)if(r.directory()&&r.name.equalsIgnoreCase(name))return r;
        return null;
    }
    private JSONObject scanFile(Uri tree,ScanEntry row,String path) throws Exception {
        JSONObject o=new JSONObject();o.put("name",row.name);o.put("path",path);o.put("size",row.size);
        o.put("uri",DocumentsContract.buildDocumentUriUsingTree(tree,row.id).toString());return o;
    }
    private void scanNested(Uri tree,String parent,String prefix,int depth,JSONArray files,ScanLimit limit,java.util.Set<String> visited) throws Exception {
        if(stopped106()||!visited.add(parent)) return;
        if(depth>5 || limit.remaining<=0) {limit.partial=true;return;}
        for(ScanEntry row:scanChildren(tree,parent,limit)) {
            if(row.directory()) scanNested(tree,row.id,prefix+row.name+"/",depth+1,files,limit,visited);
            else if(files.length()<3000) files.put(scanFile(tree,row,prefix+row.name));
            else {limit.partial=true;return;}
        }
    }
    private static final long ARCHIVE_COPY_BUDGET108=8L*1024*1024*1024;
    private JSONArray archiveIndex108(File source,String format,char[] password,ScanLimit limit)throws Exception{
        JSONArray files=new JSONArray();
        for(AdditionalArchives86.Entry e:AdditionalArchives86.inspect(source,format,password,this::stopped106)){
            if(stopped106()||limit.remaining--<=0)throw new IOException("Limite de entradas");
            if(!e.directory)files.put(new JSONObject().put("name",e.path.substring(e.path.lastIndexOf('/')+1)).put("path",e.path).put("size",e.size));
        }
        if(files.length()==0)throw new IOException("Arquivo sem entradas");
        return files;
    }
    private static ScanEntry archiveRow112(File file)throws IOException{
        if(!LocalGameDiscovery121.safe(file)||!file.isFile()||!file.canRead()||
           AdditionalArchives86.format(file.getName()).isEmpty())throw new IOException("Arquivo indisponível");
        ScanEntry row=new ScanEntry();
        row.name=file.getName();row.local112=file;row.size=file.length();row.modified=file.lastModified();
        return row;
    }
    private File checkedArchive112(Uri source,Uri tree,String brand,String console)throws Exception{
        Map<String,File> roots=roots121();
        File file=resolveLocal121(source,roots);
        if(!localUri121(file,roots).equals(source))throw new IOException("Origem alterada");
        List<File> libraries=new ArrayList<>();
        if(tree!=null){
            if(!DocumentsContract.isTreeUri(source))throw new SecurityException();
            libraries.add(selectedLocal113(tree,roots));
        }else for(File volume:roots.values())libraries.addAll(LocalGameDiscovery121.defaultLibraries(volume));
        for(File library:libraries){
            File dir=LocalGameDiscovery121.archiveConsole112(library,file);
            if(dir!=null&&dir.getName().equalsIgnoreCase(console)&&dir.getParentFile().getName().equalsIgnoreCase(brand))return file;
        }
        throw new IOException("Compactado fora da pasta do console");
    }
    private void inspectLocal112(File file,String system,Uri uri,ScanLimit limit,char[] password,JSONArray groups,JSONArray retry)throws Exception{
        if(stopped106()||limit.remaining<=0||groups.length()>=LIBRARY_SCAN_LIMIT108){limit.partial=true;return;}
        try{
            ScanEntry row=archiveRow112(file);
            JSONArray files=inspectZip(null,row,limit,password);
            groups.put(new JSONObject().put("system",system).put("name",row.name).put("uri",uri.toString())
                .put("dir",false).put("archive",true).put("archiveSize",row.size)
                .put("archiveModified",row.modified).put("files",files));
            limit.zipInspected++;
        }catch(java.io.InterruptedIOException cancelled){throw cancelled;}
        catch(Exception unavailable){
            limit.zipSkipped++;
            if(retry.length()<16)retry.put(new JSONObject().put("uri",uri.toString()).put("name",file.getName()).put("system",system));
        }
    }
    /** Index only: never extract, and never write to the user-authorized tree. */
    private JSONArray inspectZip(Uri tree,ScanEntry row,ScanLimit limit,char[] password) throws Exception {
        if(limit.zipAttempts>=64){limit.partial=true;throw new IOException("Limite de inspeções");}
        limit.zipAttempts++;
        phase107("Inspecionando "+row.name);
        String format=AdditionalArchives86.format(row.name);
        Uri uri=row.local112==null?DocumentsContract.buildDocumentUriUsingTree(tree,row.id):null;
        // ZIP/7z readers support a read-only seekable local file. Avoid copying
        // gigabytes solely to read their index. Keep RAR and other providers on
        // the private-copy path, including protected-header preparation.
        File direct=null;
        if(storageRead121()&&("zip".equals(format)||"7z".equals(format))){
            try{
                File candidate=row.local112!=null?row.local112:resolveLocal121(uri,roots121());
                if(LocalGameDiscovery121.safe(candidate)&&candidate.isFile()&&candidate.canRead()
                    &&(row.size<=0||row.size==candidate.length())
                    &&(row.modified<=0||row.modified==candidate.lastModified()))direct=candidate;
            }catch(Exception unavailable){}
        }
        if(direct!=null){
            long length=direct.length(),modified=direct.lastModified();
            JSONArray files=archiveIndex108(direct,format,password,limit);
            if(!LocalGameDiscovery121.safe(direct)||length!=direct.length()||modified!=direct.lastModified())
                throw new IOException("Origem alterada");
            return files;
        }
        if(row.size>ARCHIVE_COPY_BUDGET108-limit.archiveCopied108){limit.partial=true;throw new IOException("Limite de leitura de compactados");}
        if(!ZipExtraction.fits(activity.getCacheDir().getUsableSpace(),Math.max(0,row.size)))throw new IOException("Espaço insuficiente");
        java.io.File tmp=java.io.File.createTempFile("forja-index-","."+format,activity.getCacheDir());
        try {
            try(java.io.InputStream in=row.local112==null?activity.getContentResolver().openInputStream(uri):new FileInputStream(row.local112);java.io.OutputStream out=new java.io.FileOutputStream(tmp)) {
                if(in==null)throw new java.io.IOException();
                byte[] buffer=new byte[65536];long copied=0,nextSpaceCheck=0;int n;
                while((n=in.read(buffer))!=-1) {
                    if(stopped106()||row.size>0&&n>row.size-copied)throw new java.io.IOException();
                    if(row.size<=0||copied>=nextSpaceCheck){if(!ZipExtraction.fits(tmp.getUsableSpace(),Math.max(n,row.size-copied)))throw new java.io.IOException();nextSpaceCheck=copied+8L*1024*1024;}
                    if(n>ARCHIVE_COPY_BUDGET108-limit.archiveCopied108){limit.partial=true;throw new IOException("Limite de leitura de compactados");}
                    limit.archiveCopied108+=n;copied+=n;out.write(buffer,0,n);
                }
                if(row.size>0&&copied!=row.size)throw new java.io.IOException();
            }
            // Reject changed source metadata after reading the archive.
            if(row.local112!=null){
                ScanEntry after=archiveRow112(row.local112);
                if(after.size!=row.size||after.modified!=row.modified)throw new IOException("Origem alterada");
            }else try(Cursor c=activity.getContentResolver().query(uri,new String[]{DocumentsContract.Document.COLUMN_SIZE,DocumentsContract.Document.COLUMN_LAST_MODIFIED},null,null,null)){
                if(c==null||!c.moveToFirst()||row.size>0&&!c.isNull(0)&&row.size!=c.getLong(0)||row.modified>0&&!c.isNull(1)&&row.modified!=c.getLong(1))throw new java.io.IOException("Origem alterada");
            }
            return archiveIndex108(tmp,format,password,limit);
        } finally {if(!tmp.delete())android.util.Log.w("Forja","Temporary ZIP index could not be removed");}
    }
    private static String scanSignature(java.util.List<ScanEntry> entries) throws Exception {
        java.util.List<String> keys=new java.util.ArrayList<>();
        for(ScanEntry row:entries) keys.add(new JSONArray().put(row.id).put(row.name).put(row.mime).put(row.size).put(row.modified).toString());
        java.util.Collections.sort(keys);
        byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest(new JSONArray(keys).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        StringBuilder hex=new StringBuilder();
        for(byte b:hash) hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
        return hex.toString();
    }
    // Scan unpacked games before SAF enumeration. Some file providers
    // omit hidden folders or return no children for the PC directory.
    private boolean scanManagedPc(Uri tree,String root,JSONArray config,JSONArray groups,ScanLimit limit,JSONArray retry)throws Exception{
        java.util.Map<String,java.io.File> roots=roots121();
        java.util.List<java.io.File> libraries=new java.util.ArrayList<>();
        if(tree==null){
            for(java.io.File volume:roots.values())libraries.addAll(LocalGameDiscovery121.defaultLibraries(volume));
        }else if("com.android.externalstorage.documents".equals(tree.getAuthority())){
            try{libraries.add(selectedLocal113(tree,roots));}
            catch(Exception unavailable){
                limit.partial=true;
                for(File volume:roots.values())libraries.addAll(LocalGameDiscovery121.defaultLibraries(volume));
            }
        }
        if(libraries.isEmpty())return false;
        if(config.length()>0&&!config.getJSONObject(0).optBoolean("automatic")){
            LocalScan121 scanner=new LocalScan121(config,groups,roots);
            if(config.getJSONObject(0).optString("onlyUri87","").isEmpty())scanner.largeLibrary108();
            scanner.inspectOnly=true;
            scanner.checkArchives=true;
            for(File library:libraries){
                scanner.archiveLibrary=library;
                try{scanner.walk(library,0,false);}
                catch(java.io.InterruptedIOException cancelled){throw cancelled;}
                catch(Exception unavailable){scanner.partial=true;}
            }
            scanner.identify108();
            for(Map.Entry<File,String> archive:scanner.archives112.entrySet()){
                if(stopped106())break;
                try{inspectLocal112(archive.getKey(),archive.getValue(),localUri121(archive.getKey(),roots),limit,new char[0],groups,retry);}
                catch(java.io.InterruptedIOException cancelled){throw cancelled;}
                catch(Exception inaccessible){limit.partial=true;}
            }
            limit.otherArchives+=scanner.skippedArchives;
            limit.invalidRoms+=scanner.invalidRoms;
            limit.partial|=scanner.partial||scanner.skippedArchives>0;
            // Keep verified results even if other files were inaccessible.
            return true;
        }
        for(int i=0;i<config.length()&&!closed;i++){
            JSONObject row=config.getJSONObject(i);
            String system=row.getString("id");
            if((ScanRules.isCartridgeSystem(system)||"j2me".equals(system)||"psp".equals(system))&&row.optBoolean("automatic")){
                LocalScan121 carts=new LocalScan121(new JSONArray().put(row),groups,roots);
                carts.budget=4096;carts.gameLimit=128;
                for(File library:libraries){
                    File brand=PcGameValidator.directory(library,"j2me".equals(system)?"Celular":Classic158.brand(system));
                    for(File parent:new File[]{brand,library}){
                        File base=PcGameValidator.directory(parent,validName(row.getString("folder")));
                        if(base!=null)try{carts.walk(base,0,false);}
                        catch(java.io.InterruptedIOException stop){throw stop;}
                        catch(Exception unavailable){carts.partial=true;}
                    }
                }
                limit.partial|=carts.partial;
                continue;
            }
            if(!("vn".equals(system)||"rpgm".equals(system))||!row.optString("onlyUri87","").isEmpty())continue;
            LocalScan121 scanner=new LocalScan121(new JSONArray().put(row),groups,roots);
            scanner.largeLibrary108();
            scanner.inspectOnly=true;
            // Use the same traversal and identification as explicit scans.
            // The old 128-directory foreground probe could permanently miss
            // everything after the first titles in a large library.
            for(File library:libraries)for(File folder:LocalGameDiscovery121.pcFolders(library,system)){
                if(stopped106())break;
                try{scanner.walk(folder,0,false);}
                catch(java.io.InterruptedIOException stop){throw stop;}
                catch(Exception unavailable){scanner.partial=true;trace113(system,"Busca automática",unavailable);}
            }
            scanner.identify108();
            limit.partial|=scanner.partial;
        }
        return true;
    }
    @JavascriptInterface public void scanGames(String json,String request){if(rootFreeze109)return;scanGamesProtected87(json,request,"");}
    @JavascriptInterface public void scanGamesProtected87(String json,String request,String secret) {if(rootFreeze109)return;
        if(closed||request==null||!request.matches("[0-9]{1,40}"))return;
        if(json==null||json.length()>16000||secret==null||secret.length()>256){pickerError121(request,"Busca inválida.");return;}
        ScanJob107 job=newScan107(request);
        scanTask107(job,false,() -> {
            char[] password=secret.toCharArray();JSONObject result=new JSONObject();
            JSONArray groups=new JSONArray(),retry=new JSONArray();
            ScanLimit limit=new ScanLimit();
            try {
                JSONArray config=new JSONArray(json);
                if(config.length()>ScanRules.MAX_SYSTEMS||password.length>0&&(config.length()!=1||config.getJSONObject(0).optString("onlyUri87").isEmpty())) throw new IllegalArgumentException();
                Uri tree=managedTree121();
                String root=tree==null?null:rootId(tree);
                boolean localPc=false;
                boolean retried112=false;
                String onlyUri=config.length()==1?config.getJSONObject(0).optString("onlyUri87",""):"";
                if(storageRead121()&&!onlyUri.isEmpty()&&(tree==null||"com.android.externalstorage.documents".equals(tree.getAuthority()))){
                    JSONObject row=config.getJSONObject(0);
                    Uri uri=Uri.parse(onlyUri);
                    try{
                        File source=checkedArchive112(uri,tree,validName(row.getString("brand")),validName(row.getString("folder")));
                        inspectLocal112(source,row.getString("id"),uri,limit,password,groups,retry);
                        retried112=localPc=true;
                    }catch(java.io.InterruptedIOException cancelled){throw cancelled;}
                    catch(Exception unavailable){limit.partial=true;}
                }else if(storageRead121()&&password.length==0){
                    try{localPc=scanManagedPc(tree,root,config,groups,limit,retry);}
                    catch(Exception unavailable){limit.partial=true;}
                }
                // A completed local traversal includes archives. Never require
                // a second permission or query the same files through SAF.
                if(localPc)tree=null;
                if(tree==null){
                    if(!localPc)throw new SecurityException();
                }else{
                    try(Cursor c=activity.getContentResolver().query(DocumentsContract.buildDocumentUriUsingTree(tree,root),new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)) {
                        if(c==null || !c.moveToFirst() || !LocalGameDiscovery121.library109(c.getString(0)))throw new IllegalArgumentException();
                    }
                }
                for(int i=0;!retried112 && tree!=null && i<config.length() && limit.remaining>0 && !stopped106();i++) {
                    JSONObject p=config.getJSONObject(i);
                    String system=p.getString("id");
                    boolean pc="vn".equals(system)||"rpgm".equals(system);
                    if(p.optBoolean("automatic",false)&&(pc||localPc&&(ScanRules.isCartridgeSystem(system)||"j2me".equals(system))))continue;
                    ScanEntry brand=scanDirectory(tree,root,validName(p.getString("brand")),limit);
                    if(brand==null) continue;
                    ScanEntry console=scanDirectory(tree,brand.id,validName(p.getString("folder")),limit);
                    if(console==null) continue;
                    java.util.List<ScanEntry> entries=scanChildren(tree,console.id,limit);
                    if(config.length()==1 && p.optBoolean("automatic",false) && !limit.partial && limit.remaining>0) {
                        String signature=scanSignature(entries);
                        result.put("signature",signature);
                        if(signature.equals(p.optString("signature",""))) {
                            result.put("unchanged",true);
                            break;
                        }
                    }
                    for(ScanEntry entry:entries) {
                        if(stopped106())break;
                        String only=p.optString("onlyUri87","");
                        String uri=DocumentsContract.buildDocumentUriUsingTree(tree,entry.id).toString();
                        if(!only.isEmpty()&&!only.equals(uri))continue;
                        if(groups.length()>=LIBRARY_SCAN_LIMIT108) {limit.partial=true;break;}
                        JSONArray files=new JSONArray();
                        boolean archive=false;
                        String lower=entry.name.toLowerCase(java.util.Locale.ROOT);
                        if(!entry.directory()&&!AdditionalArchives86.format(lower).isEmpty()){
                            if(p.optBoolean("automatic",false))continue;
                            try{files=inspectZip(tree,entry,limit,password);archive=true;limit.zipInspected++;}
                            catch(Exception ex){limit.zipSkipped++;if(retry.length()<16)retry.put(new JSONObject().put("uri",uri).put("name",entry.name).put("system",p.getString("id")));continue;}
                        }else if(!entry.directory()&&(lower.endsWith(".tar")||lower.endsWith(".gz"))){
                            if(!p.optBoolean("automatic",false))limit.otherArchives++;
                            continue;
                        }else if(localPc&&!p.optBoolean("automatic")&&(ScanRules.isPcSystem(system)||ScanRules.isCartridgeSystem(system)||"j2me".equals(system))){
                            continue;
                        }else if(entry.directory()&&pc){
                            if(localPc)continue; // Direct walk above already covered these folders.
                            try{
                                java.util.Map<String,java.io.File> roots=roots121();
                                java.io.File local=resolveLocal121(Uri.parse(uri),roots);
                                JSONArray onlyPc=new JSONArray().put(new JSONObject().put("id",p.getString("id")).put("brand",p.getString("brand")).put("folder",p.getString("folder")));
                                LocalScan121 scanner=new LocalScan121(onlyPc,groups,roots);
                                scanner.budget=Math.max(0,limit.remaining);
                                scanner.walk(local,0,false);
                                limit.remaining=Math.min(limit.remaining,scanner.budget);limit.partial|=scanner.partial;
                            }catch(Exception ex){limit.partial=true;}
                            continue;
                        }else if(entry.directory()) scanNested(tree,entry.id,"",0,files,limit,new java.util.HashSet<>());
                        else files.put(scanFile(tree,entry,entry.name));
                        if(files.length()==0)continue;
                        JSONObject group=new JSONObject();
                        if(archive){group.put("archive",true);group.put("archiveSize",entry.size);group.put("archiveModified",entry.modified);}
                        group.put("system",p.getString("id"));group.put("name",entry.name);group.put("dir",entry.directory());
                        group.put("uri",DocumentsContract.buildDocumentUriUsingTree(tree,entry.id).toString());group.put("files",files);groups.put(group);
                    }
                    if(groups.length()>=LIBRARY_SCAN_LIMIT108)break;
                }
                result.put("groups",groups);result.put("partial",limit.partial || limit.remaining<=0 || groups.length()>=LIBRARY_SCAN_LIMIT108);
                result.put("invalidRoms",limit.invalidRoms).put("zipInspected",limit.zipInspected);result.put("zipSkipped",limit.zipSkipped);result.put("otherArchives",limit.otherArchives);result.put("retry87",retry);
            } catch(Exception ex) {
                try {
                    if(groups.length()>0)result.put("groups",groups).put("partial",true).put("retry87",retry);
                    else result.put("error","Autorize a pasta .Forja e confira a permissão de leitura antes de escanear.");
                }catch(Exception ignored){}
            }finally{java.util.Arrays.fill(password,'\0');}
            if(stopped106())cancelPicker121(request);else scanCallback121(request,result);
        });
    }
    /** Read-only bounded source verification; a failed query is not proof of deletion. */
    @JavascriptInterface public void checkSources(String json,String request) {if(rootFreeze109)return;
        if(closed || json==null || json.length()>160000 || request==null || request.length()>40) return;
        worker.execute(() -> {
            JSONObject result=new JSONObject();
            JSONArray rows=new JSONArray();
            try {
                String stored=activity.getPreferences(0).getString("forjaTree",null);
                Uri tree=stored==null?null:Uri.parse(stored);
                JSONArray items=new JSONArray(json);
                if(items.length()>64) throw new IllegalArgumentException();
                for(int i=0;i<items.length()&&!closed;i++) {
                    JSONObject item=items.getJSONObject(i),row=new JSONObject();
                    row.put("id",item.getString("id"));
                    String status="unknown";
                    try {
                        Uri doc=Uri.parse(item.getString("uri"));
                        if(!DocumentsContract.isTreeUri(doc)||storageRead121()&&"com.android.externalstorage.documents".equals(doc.getAuthority())){
                            java.io.File local=resolveLocal121(doc,roots121());
                            if(local.exists()&&local.canRead()){status="available";row.put("size",local.length());row.put("modified",local.lastModified());}
                            else if(local.getParentFile()!=null&&local.getParentFile().canRead())status="unavailable";
                            row.put("status",status);rows.put(row);continue;
                        }
                        if(tree==null||!"content".equals(doc.getScheme()) || !java.util.Objects.equals(tree.getAuthority(),doc.getAuthority()) || !DocumentsContract.getTreeDocumentId(tree).equals(DocumentsContract.getTreeDocumentId(doc))) throw new SecurityException();
                        String grant=DocumentsContract.getTreeDocumentId(tree),root=rootId(tree),document=DocumentsContract.getDocumentId(doc);
                        if(!root.equals(grant)&&!insideExternalRoot(tree,root,document))throw new SecurityException();
                        Uri safe=DocumentsContract.buildDocumentUriUsingTree(tree,document);
                        try(Cursor c=activity.getContentResolver().query(safe,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_SIZE,DocumentsContract.Document.COLUMN_LAST_MODIFIED},null,null,null)) {
                            if(c!=null && c.moveToFirst()){
                                status="available";
                                if(!c.isNull(1))row.put("size",c.getLong(1));
                                if(!c.isNull(2))row.put("modified",c.getLong(2));
                            }else if(c!=null) status="unavailable";
                        }
                    } catch(Exception ignored) {}
                    row.put("status",status);rows.put(row);
                }
                result.put("rows",rows);
            } catch(Exception ex) {try {result.put("error","Não foi possível verificar as origens.");}catch(Exception ignored){}}
            evaluate("window.ForjaNativeSourcesResult && window.ForjaNativeSourcesResult("+JSONObject.quote(request)+","+result.toString()+")");
        });
    }
    private String findDirectory(Uri tree,String parent,String name) {
        Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,parent);
        String[] cols={DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE};
        try(Cursor c=activity.getContentResolver().query(children,cols,null,null,null)) {
            if(c==null) throw new IllegalStateException();
            int remaining=20000;
            while(c.moveToNext()) {
                if(--remaining<0 || closed) throw new IllegalStateException();
                if(name.equalsIgnoreCase(c.getString(1)) && DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2))) return c.getString(0);
            }
        }
        throw new IllegalStateException("Pasta não encontrada");
    }
    private final java.util.concurrent.atomic.AtomicReference<String> vnPending102=new java.util.concurrent.atomic.AtomicReference<>();
    @JavascriptInterface public boolean vnRuntimeAvailable102(){
        return !closed&&((MainActivity)activity).hasVnRuntime102();
    }
    // WebView builds a fresh Java String on each call. Compare the value and
    // then atomically clear only the exact launch we observed.
    static void cancelLaunch(java.util.concurrent.atomic.AtomicReference<String> pending,String request){
        String active=pending.get();
        if(active!=null&&active.equals(request))pending.compareAndSet(active,null);
    }
    @JavascriptInterface public void cancelVn102(String request){if(rootFreeze109)return;cancelLaunch(vnPending102,request);}
    @JavascriptInterface public void launchVn102(String json,String request){if(rootFreeze109)return;
        if(closed||request==null||!request.matches("[0-9]{1,40}"))return;
        if(json==null||json.length()>64000){
            vnResult102(request,false,"A configuração da VN ultrapassa o limite. Reduza os comandos ou o tamanho do caminho.","");return;
        }
        if(!vnPending102.compareAndSet(null,request)){
            vnResult102(request,false,"Já existe uma preparação VN em andamento.","");return;
        }
        worker.execute(()->{
            try{
                if(vnPending102.get()!=request)return;
                if(pcSaveBusy109.get())throw new IOException("Outra operação em andamento");
                if(rpgPending113.get()!=null||((MainActivity)activity).vnSessionActive110())throw new java.io.IOException("Outra operação em andamento");
                if(!vnRuntimeAvailable102())throw new java.io.IOException("Motor VN indisponível neste APK");
                JSONObject data=new JSONObject(json);
                boolean showControls=data.optBoolean("showControls",false);
                String requestedKeyboard=data.optString("keyboardMode","manual");
                final String keyboardMode=java.util.Arrays.asList("android","auto","manual").contains(requestedKeyboard)?requestedKeyboard:"manual";
                final String controlDefaults=vnControlDefaults104(data.optJSONObject("controlDefaults")).toString();
                JSONObject requestedPerformance=data.optJSONObject("performance");
                JSONObject effectivePerformance=vnPerformance108(requestedPerformance);
                if(requestedPerformance!=null&&requestedPerformance.optBoolean("automatic",false)){
                    android.app.ActivityManager manager=activity.getSystemService(android.app.ActivityManager.class);
                    if(manager!=null){
                        android.app.ActivityManager.MemoryInfo ram=new android.app.ActivityManager.MemoryInfo();
                        manager.getMemoryInfo(ram);
                        if(manager.isLowRamDevice()||ram.lowMemory||(ram.totalMem>0&&ram.totalMem<=3072L*1024*1024))
                            effectivePerformance.put("limitedRam",true);
                    }
                }
                final String performance=effectivePerformance.toString();
                final String generalPerformance=vnPerformance108(data.optJSONObject("performanceGeneral")).toString();
                final boolean universal=data.optBoolean("universal112",false);
                ensurePcLaunchBinding109(data,()->closed||request!=vnPending102.get());
                final GameVault106 route=prepareVault108(data);
                final String captureDir=vnCaptureDir104(route,"vn");
                VnLaunchSource.Plan plan=prepareVnLaunch(data,route,()->closed||request!=vnPending102.get());
                // Original game-local saves are imported on the worker, never
                // overwritten, and remain separated by the selected engine.
                String imported="";
                if(!closed&&request==vnPending102.get())try{
                    if(!plan.saves.isDirectory()&&!plan.saves.mkdirs())throw new java.io.IOException("Pasta de saves indisponível");
                    RenPyOriginalSaves.Result result=RenPyOriginalSaves.run(plan.originalGame,plan.saves,()->closed||request!=vnPending102.get());
                    if(result.copied>0||result.conflicts>0)imported=result.message();
                }catch(java.io.IOException e){imported="Importação de saves originais incompleta; os arquivos originais foram preservados.";}
                final String importMessage=imported;
                activity.runOnUiThread(()->{
                    if(!vnPending102.compareAndSet(request,null)||closed){releaseVnWorkspace103(plan.workspace);return;}
                    try{
                        ((MainActivity)activity).openVn102(plan,showControls,keyboardMode,controlDefaults,captureDir,data.optString("name"),data.optString("gameId"),performance,generalPerformance,universal,data.optBoolean("portrait",false),data.optString("entry130","continue"));
                        if(!importMessage.isEmpty())ForjaDiagnostics116.record(activity,"vn",importMessage);
                        vnResult102(request,true,"",plan.engine);
                    }catch(Exception ex){releaseVnWorkspace103(plan.workspace);ForjaDiagnostics116.record(activity,"vn","Falha ao abrir o motor: "+ex.getClass().getSimpleName());vnResult102(request,false,"Não foi possível abrir o motor VN. Consulte o diagnóstico.","");}
                });
            }catch(Exception ex){
                if(vnPending102.compareAndSet(request,null)&&!closed){
                    String reason=vnPreparationReason120(ex);
                    // Do not put arbitrary provider paths, names or secrets in the report.
                    ForjaDiagnostics116.begin(activity,"vn","Preparação VN");
                    trace113("vn",reason,ex);
                    for(StackTraceElement frame:ex.getStackTrace())if(frame.getClassName().startsWith("com.mxlfall.")){
                        ForjaDiagnostics116.record(activity,"vn",frame.getClassName()+"."+frame.getMethodName()+":"+frame.getLineNumber());break;
                    }
                    vnResult102(request,false,reason+" Consulte o diagnóstico.","");
                }
            }
        });
    }
    private static String vnPreparationReason120(Exception ex){
        if(ex instanceof DataFailure113)return ex.getMessage();
        if(ex instanceof VnWorkspace103.InsufficientSpace)return "Espaço insuficiente para preparar o jogo VN.";
        String message=ex.getMessage();
        if(message!=null&&java.util.Arrays.asList("Arquivos-base VN ausentes","Entrada VN ausente","Origem PC fora da autorização","Pasta PC não encontrada","Autorize o acesso aos arquivos do aparelho","Autorize a pasta .Forja","Volume PC inválido","Volume PC indisponível","Cópia VN incompatível","Versão da cópia VN divergente","Cópia VN inválida","Extração VN alterada","Outra operação em andamento","Operação de arquivos em andamento","Motor VN indisponível neste APK","Mais de um jogo VN no caminho","Área VN indisponível","Link simbólico não permitido","Muitos arquivos na pasta VN","Nomes ambíguos na pasta VN","Pasta VN inacessível","Jogo VN inválido","Identidade VN inválida","Motor VN inválido","A pasta mudou. Localize a versão correta.","Identidade inválida","Identidade anterior inválida; escaneie novamente.").contains(message))return message+".";
        if(ex instanceof SecurityException)return "Não foi possível acessar a pasta do jogo. Confira a autorização de armazenamento.";
        return "Não foi possível preparar os arquivos da VN.";
    }
    void returnVnControlEdits107(String gameId,String raw){
        returnControlEdits107(gameId,raw,false);
    }
    void returnRpgControlEdits107(String gameId,String raw){
        returnControlEdits107(gameId,raw,true);
    }
    private void returnControlEdits107(String gameId,String raw,boolean rpg){
        String prefix=rpg?"saf53:rpgm:":"saf53:vn:";
        if(closed||gameId==null||!gameId.startsWith(prefix)||gameId.length()>8192||raw==null||raw.length()>12000)return;
        try{
            JSONObject received=new JSONObject(raw);
            JSONObject clean=controlDefaults116(received,rpg);
            java.util.Iterator<String> keys=clean.keys();
            while(keys.hasNext()){
                String key=keys.next();
                if(key.equals("joystick")||key.equals("joystick.dual")||(!key.startsWith("layout.v1.")&&!key.equals("controls.color")&&!key.startsWith("keyboard.")&&!key.equals("joystick.model")&&!key.equals("cursor.model")))keys.remove();
            }
            if(!rpg)for(String scope:new String[]{"game","general"}){
                String value=received.optString("performance."+scope,"");
                if(!value.isEmpty()&&value.length()<=256)try{clean.put("performance."+scope,vnPerformance108(new JSONObject(value)));}catch(Exception ignored){}
            }
            if(clean.length()>0){
                String handler=rpg?"ForjaRpgControlEdits107":"ForjaVnControlEdits107";
                evaluate("window."+handler+" && window."+handler+"("+JSONObject.quote(gameId)+","+clean.toString()+")");
            }
        }catch(Exception ignored){}
    }
    private static JSONObject vnPerformance108(JSONObject input)throws org.json.JSONException{
        int fps=input==null?0:input.optInt("fps",0),cache=input==null?0:input.optInt("cache",0),predict=input==null?-1:input.optInt("predict",-1);
        JSONObject clean=new JSONObject();
        clean.put("fps",java.util.Arrays.asList(0,15,20,30,60).contains(fps)?fps:0);
        clean.put("cache",java.util.Arrays.asList(0,64,128,160,256).contains(cache)?cache:0);
        clean.put("predict",java.util.Arrays.asList(-1,0,2,8,16,32).contains(predict)?predict:-1);
        clean.put("reduceTransitions",input!=null&&Boolean.TRUE.equals(input.opt("reduceTransitions")));
        return clean;
    }
    private static JSONObject vnControlDefaults104(JSONObject input)throws org.json.JSONException{return controlDefaults116(input,false);}
    private static JSONObject controlDefaults116(JSONObject input,boolean rpg)throws org.json.JSONException{
        JSONObject clean=new JSONObject();
        if(input==null||input.length()>140)return clean;
        String command=rpg?"(confirm|cancel|advance|menu|left|up|right|down|dash|pageup|pagedown)":"(confirm|cancel|advance|menu|left|up|right|down)";
        java.util.Iterator<String> keys=input.keys();
        while(keys.hasNext()){
            String key=keys.next(),value=input.optString(key,"");
            if(key.equals("controls.color")&&java.util.Arrays.asList("white","gold").contains(value)||
               key.equals("keyboard.mode")&&java.util.Arrays.asList("android","auto","manual").contains(value)||
               key.equals("keyboard.size")&&java.util.Arrays.asList("small","medium").contains(value)){clean.put(key,value);continue;}
            if((key.equals("joystick.model")&&value.matches("[1-5]"))||
               (key.equals("cursor.model")&&value.matches("[0-5]"))||
               ((key.equals("joystick")||key.equals("joystick.dual"))&&value.matches("true|false"))){clean.put(key,value);continue;}
            if(key.matches("pad\\.v1\\.standard:key:(19|20|21|22|96|97|99|100|102|103|104|105|106|107|108|109|110)")||
               key.matches("button\\.v1\\.(up|down|left|right|ok|back|advance|menu"+(rpg?"|dash|pageup|pagedown":"")+")")){
                String group=command+"(,"+command+"){0,5}",stage="100/([6-9][0-9]|[1-9][0-9]{2}|1000)/"+group;
                if(value.length()<=2048&&(value.matches("(|off|forja\\.(menu|capture|quick_save|quick_load|controls_hide)|"+group+")")||
                   value.matches("seq\\.v1:"+stage+"(;"+stage+"){0,5}")))
                    clean.put(key,value);
                continue;
            }
            if(!key.matches("layout\\.v1\\.(forja|capture|up|down|left|right|ok|back|advance|hide|keyboard|settings|slots|quick_save|quick_load|quit|controls_show|controls_hide|stick"+(rpg?"|menu|dash|pageup|pagedown":"")+")\\.(x|y|size|opacity)"))continue;
            try{
                double n=Double.parseDouble(value);
                if(Double.isNaN(n)||Double.isInfinite(n))continue;
                boolean position=key.endsWith(".x")||key.endsWith(".y");
                int min=position?0:key.endsWith(".size")?40:10,max=position?1:key.endsWith(".size")?200:100;
                if(n>=min&&n<=max)clean.put(key,value);
            }catch(NumberFormatException ignored){}
        }
        return clean;
    }
    private String vnCaptureDir104(GameVault106 vault,String system){
        try{
            File root=dataRoot111();
            if(vault!=null&&!LocalGameDiscovery121.within(root,vault.home))throw new IOException("Pasta .Forja mudou");
            File capture=LocalGameDiscovery121.existingDirectory(root,"- Capturas de Tela");
            if(capture==null)capture=directory(root,"- Capturas de Tela");
            LocalGameDiscovery121.verifyWritable139(capture);
            return capture.getPath();
        }catch(Exception unavailable){
            trace113(system,"Pasta de capturas indisponível",unavailable);
            activity.runOnUiThread(()->{
                if(!closed&&!activity.isFinishing())android.widget.Toast.makeText(activity,
                    "Capturas indisponíveis. Confira a pasta .Forja e a permissão de gravação.",android.widget.Toast.LENGTH_LONG).show();
            });
            return "";
        }
    }

    private void vnResult102(String request,boolean launched,String message,String engine){
        try{
            JSONObject result=new JSONObject().put("launched",launched).put("message",message).put("engine",engine);
            evaluate("window.ForjaVnResult102 && window.ForjaVnResult102("+JSONObject.quote(request)+","+result.toString()+")");
        }catch(org.json.JSONException ignored){}
    }

    /** Worker-only preparation for the non-exported VN runtime; never returns filesystem paths to JS. */
    void releaseVnWorkspace103(java.io.File workspace){
        if(workspace==null)return;
        try{worker.execute(()->{
            try{
                if(!workspace.equals(workspace.getCanonicalFile()))return;
                boolean known=false;
                for(java.io.File parent:mountedExtractionParents89()){
                    java.io.File expected=new java.io.File(parent.getCanonicalFile(),VnWorkspace103.PARENT);
                    if(expected.equals(workspace.getParentFile())){known=true;break;}
                }
                if(known&&!VnWorkspace103.discardIfIdle(workspace,new java.io.File(activity.getFilesDir(),"vn-leases")))
                    android.util.Log.w("Forja","VN workspace retained: engine lease active or storage unavailable");
            }catch(Exception ignored){}
        });}
        catch(java.util.concurrent.RejectedExecutionException ex){
            // Activity already destroyed: do not risk deleting a live runtime.
            android.util.Log.w("Forja","VN workspace retained after launcher shutdown");
        }
    }
    private static void prepareVnDirectories139(VnLaunchSource.Plan plan)throws IOException{
        for(File dir:new File[]{plan.saves,plan.slots}){
            if(!LocalGameDiscovery121.safe(dir)||(!dir.isDirectory()&&!dir.mkdirs()))throw new IOException("Pasta de saves/slots VN indisponível");
            LocalGameDiscovery121.verifyWritable139(dir);
        }
    }
    VnLaunchSource.Plan prepareVnLaunch(JSONObject data,GameVault106 route,java.util.function.BooleanSupplier cancelled) throws Exception {
        if(closed||activeExtraction.get()!=null||publicExport84.get()!=null)throw new java.io.IOException("Operação de arquivos em andamento");
        String id=data.getString("gameId"),source=data.getString("uri"),choice=data.optString("engine","auto");
        if(!"vn".equals(data.getString("system"))||!id.equals("saf53:vn:"+source)||id.length()>8192)throw new SecurityException("Identidade VN inválida");
        String ownerId=data.optString("owner106",id);
        if(!ownerId.startsWith("saf53:vn:content://")||ownerId.length()>8192)throw new SecurityException("Identidade VN inválida");
        if(route==null||!id.equals(route.id))throw new IOException("Dados VN incompatíveis");
        File direct=route.roots.get("pc");
        if(direct==null)throw new IOException("Pasta VN indisponível");
        java.io.File game;
        String token=data.optString("root","");
        if(!token.isEmpty()){
            java.io.File manifests=internalExtraction82();ZipExtraction.copyRoot(manifests,token);
            JSONObject owner=readCopyManifest(new java.io.File(manifests,token+".json"));
            String member=data.getString("member");
            if(!id.equals(owner.getString("gameId"))||!"vn".equals(owner.getString("system"))||!source.equals(owner.getString("uri"))||!member.equals(owner.getString("member")))throw new SecurityException("Cópia VN incompatível");
            if(data.optLong("archiveSize",-1)!=owner.optLong("archiveSize",-2)||data.optLong("archiveModified",-1)!=owner.optLong("archiveModified",-2))throw new java.io.IOException("Versão da cópia VN divergente");
            java.io.File root=ZipExtraction.copyRoot(manifestRoot82(owner),token);
            String hash=owner.optString("treeHash83","");
            if(cancelled.getAsBoolean()||!hash.matches("[0-9a-f]{64}"))throw new java.io.IOException("Cópia VN inválida");
            game=VnLaunchSource.archiveDirectory(root,member);
            VnLaunchSource.Plan original=VnLaunchSource.planAtHome(game,direct,ownerId,choice);
            if(route!=null&&!data.optBoolean("extractOnly113"))prepareVnDirectories139(original);
            java.io.File writable=VnWorkspace103.prepare(root,game,hash,cancelled);
            return VnLaunchSource.working(original,writable);
        }else{
            game=VnLaunchSource.gameDirectory(resolvePcFolder113(source,"Visual Novel"));

        }
        if(cancelled.getAsBoolean()||game==null)throw new java.io.IOException("Arquivos-base VN ausentes");
        VnLaunchSource.Plan plan=VnLaunchSource.planAtHome(game,direct,ownerId,choice);
        if(route!=null&&!data.optBoolean("extractOnly113"))prepareVnDirectories139(plan);
        return plan;
    }

    private java.io.File resolvePcFolder113(String source,String platform)throws Exception{
        java.io.File folder=resolveLocal121(Uri.parse(source),roots121());
        if(!folder.isDirectory()||!folder.canRead())throw new java.io.IOException("Pasta PC não encontrada");
        return folder;
    }
    private final java.util.concurrent.atomic.AtomicReference<String> rpgPending113=new java.util.concurrent.atomic.AtomicReference<>();
    private final java.util.concurrent.atomic.AtomicReference<String> retroPending=new java.util.concurrent.atomic.AtomicReference<>();
    private static final String RETRO="com.mxlfall.forja.RetroActivity";
    static final int FIRMWARE160=7160;
    @JavascriptInterface public void chooseFirmware160(){
        activity.runOnUiThread(()->{
            if(closed||rootFreeze109||activity.isFinishing())return;
            Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            try{activity.startActivityForResult(pick,FIRMWARE160);}
            catch(android.content.ActivityNotFoundException unavailable){reportFirmware160("Gerenciador de arquivos indisponível.");}
        });
    }
    private void reportFirmware160(String message){
        activity.runOnUiThread(()->{
            if(!closed&&!activity.isFinishing())new android.app.AlertDialog.Builder(activity)
                .setTitle("Firmware e BIOS").setMessage(message).setPositiveButton("Fechar",null).show();
        });
    }
    void importFirmware160(Uri uri){
        if(closed||rootFreeze109||uri==null||!"content".equals(uri.getScheme()))return;
        android.widget.Toast.makeText(activity,"Conferindo BIOS…",android.widget.Toast.LENGTH_SHORT).show();
        worker.execute(()->{
            try{
                File root=interactiveRoot113();
                String name;
                try(Cursor c=activity.getContentResolver().query(uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){
                    if(c==null||!c.moveToFirst()||c.isNull(0))throw new IOException("Nome do arquivo indisponível.");
                    name=c.getString(0);
                }
                try(InputStream in=activity.getContentResolver().openInputStream(uri)){
                    if(in==null||closed||rootFreeze109)throw new IOException("Importação indisponível.");
                    reportFirmware160(Firmware160.install(root,activity.getCacheDir(),name,in));
                }
            }catch(Exception failure){
                reportFirmware160(failure instanceof IOException&&failure.getMessage()!=null?
                    failure.getMessage():"Não foi possível importar o arquivo selecionado.");
            }
        });
    }
    @JavascriptInterface public void choosePsBios115(String id){
        if(closed||id==null||!id.startsWith("saf53:ps1:")||id.length()>8192)return;
        activity.runOnUiThread(()->{
            if(closed||activity.isFinishing())return;
            String hash=activity.getPreferences(0).getString("game."+key(id),"");
            if(!hash.matches("[a-f0-9]{64}")){
                android.widget.Toast.makeText(activity,"Escaneie ou extraia o jogo primeiro.",android.widget.Toast.LENGTH_SHORT).show();
                return;
            }
            android.content.SharedPreferences prefs=activity.getSharedPreferences("forja-console-v1",0);
            String name="ps1."+hash+".psBios115";
            boolean external=new File(activity.getFilesDir(),"ps1-bios.bin").isFile();
            String[] modes=external?new String[]{"Automática","HLE integrada","OpenBIOS integrada","BIOS externa"}:
                new String[]{"Automática","HLE integrada","OpenBIOS integrada"};
            new android.app.AlertDialog.Builder(activity).setTitle("BIOS deste jogo")
                .setSingleChoiceItems(modes,prefs.getInt(name,-1),(dialog,index)->{
                    prefs.edit().putInt(name,index).apply();dialog.dismiss();
                    android.widget.Toast.makeText(activity,"Próxima abertura • "+modes[index],android.widget.Toast.LENGTH_SHORT).show();
                }).setNeutralButton("Usar padrão",(dialog,index)->prefs.edit().remove(name).apply())
                .setNegativeButton("Cancelar",null).show();
        });
    }
    @JavascriptInterface public void cancelRetro105(String request){if(rootFreeze109)return;cancelLaunch(retroPending,request);}
    private void retroResult(String request,boolean ok,String message,String title){
        if(!closed&&retroPending.compareAndSet(request,null))
            evaluate("window.ForjaRetroResult105("+JSONObject.quote(request)+","+ok+","+JSONObject.quote(message)+","+JSONObject.quote(title)+")");
    }
    private File verifiedEntry115(JSONObject data,String token)throws Exception{
            java.io.File manifests=internalExtraction82();ZipExtraction.copyRoot(manifests,token);
            JSONObject owner=readCopyManifest(new java.io.File(manifests,token+".json"));
            String member=data.getString("member");
            for(String key:new String[]{"gameId","system","uri","member"})
                if(!data.getString(key).equals(owner.getString(key)))throw new SecurityException();
            if(data.getLong("archiveSize")!=owner.getLong("archiveSize")||data.getLong("archiveModified")!=owner.getLong("archiveModified"))throw new SecurityException();
            java.io.File root=ZipExtraction.copyRoot(manifestRoot82(owner),token);
            if(!ZipExtraction.hasEntry(root,member)||!owner.getString("treeHash83").equals(ZipExtraction.treeDigest83(root,()->closed)))throw new SecurityException();
            return VnLaunchSource.within(root,member);
    }
    private java.io.InputStream cartridgeStream(JSONObject data)throws Exception{
        String source=data.getString("uri"),token=data.optString("root","");
        if(!token.isEmpty())return new java.io.FileInputStream(verifiedEntry115(data,token));
        Uri uri=Uri.parse(source);
        if(!"content".equals(uri.getScheme()))throw new SecurityException();
        if(DocumentsContract.isTreeUri(uri)&&(!storageRead121()||!"com.android.externalstorage.documents".equals(uri.getAuthority()))){
            Uri tree=managedTree121();
            if(tree==null||!canRead(tree)||!insideExternalRoot(tree,rootId(tree),DocumentsContract.getDocumentId(uri))||
                !DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getDocumentId(uri)).equals(uri))throw new SecurityException();
            return activity.getContentResolver().openInputStream(uri);
        }
        java.io.File local=resolveLocal121(uri,roots121());
        if(!Cartridge105.accepts(data.getString("system"),local.getName()))throw new SecurityException();
        return new java.io.FileInputStream(local);
    }
    private static final String PSP146="com.mxlfall.forjaemulador.PspActivity146";
    @JavascriptInterface public boolean pspAvailable146(){
        try{
            android.app.ActivityManager am=(android.app.ActivityManager)activity.getSystemService(Activity.ACTIVITY_SERVICE);
            if(am==null||am.getDeviceConfigurationInfo().reqGlEsVersion<0x30000)return false;
            Class.forName(PSP146,false,activity.getClassLoader());
            File dir=new File(activity.getApplicationInfo().nativeLibraryDir);
            return new File(dir,"libforja_psp.so").isFile()&&new File(dir,"libforja_psp_bridge.so").isFile();
        }catch(Exception|LinkageError e){return false;}
    }
    private void launchPsp146(JSONObject data,String request)throws Exception{
        if(!pspAvailable146())throw new Cartridge105.Invalid("Núcleo PSP indisponível nesta compilação ou arquitetura.");
        String id=data.getString("gameId"),uri=data.getString("uri"),member=data.optString("member",""),token=data.optString("root","");
        String base="saf53:psp:"+uri;
        if(id.length()>8192||!(id.equals(base)||!member.isEmpty()&&id.equals(base+"\n"+member)))throw new SecurityException();
        if(!member.isEmpty()&&token.isEmpty())throw new Cartridge105.Invalid("Extraia o jogo PSP antes de abrir.");
        File source=token.isEmpty()?resolveLocal121(Uri.parse(uri),roots121()):verifiedEntry115(data,token);
        PspLaunch140 launch=PspLaunch140.prepare(activity.getCacheDir().getCanonicalFile(),source,()->closed||!request.equals(retroPending.get()));
        PspTicket146 ticket=null;
        try{
            if(!data.optString("sha106").isEmpty()&&!launch.hash.equals(data.optString("sha106")))throw new Cartridge105.Invalid("Jogo PSP alterado. Cadastre outra versão.");
            bind106(id,launch.hash);data.put("sha106",launch.hash);
            // PSP writes directly to its isolated authorized Memory Stick.
            // No private fallback is selected silently.
            data.put("extractOnly113",true);
            GameVault106 vault=prepareVault108(data);
            if(vault==null)throw new IOException("Pasta .Forja indisponível.");
            PspStorage140 storage=PspStorage140.prepare(vault.roots.get("psp"));
            String capture=vnCaptureDir104(vault,"psp");
            ticket=PspTicket146.issue(launch,storage,capture.isEmpty()?null:new File(capture));
            PspTicket146 issued=ticket;
            evaluate("window.ForjaHash106 && window.ForjaHash106("+JSONObject.quote(id)+","+JSONObject.quote(launch.hash)+")");
            android.content.Intent intent=new android.content.Intent().setClassName(activity,PSP146)
                .putExtra("pspTicket146",ticket.token).putExtra("id",id).putExtra("system","psp")
                .putExtra("name",data.optString("name",launch.info.title))
                .putExtra("forja_profiles_dir",vault.roots.get("profiles").getAbsolutePath())
                .putExtra("forja_controls_dir",vault.controlsDir147().getAbsolutePath())
                .putExtra("forja_control_defaults",data.optString("controls","{}"))
                .putExtra("forja_universal112",data.optBoolean("universal"))
                .putExtra("slots",data.optBoolean("slots")).putExtra("restart128",data.optBoolean("restart128"))
                .putExtra("ready",new android.os.ResultReceiver(new android.os.Handler(android.os.Looper.getMainLooper())){
                    @Override protected void onReceiveResult(int code,android.os.Bundle extra){retroResult(request,code==1,"Falha ao iniciar PSP.",launch.info.title);}
                });
            activity.runOnUiThread(()->{
                if(!request.equals(retroPending.get())||closed||activity.isFinishing()){try{issued.close();}catch(IOException ignored){}return;}
                try{activity.startActivity(intent);}
                catch(RuntimeException e){try{issued.close();}catch(IOException ignored){}retroResult(request,false,"Motor PSP indisponível.","");}
            });
        }catch(Exception e){if(ticket!=null)ticket.close();else launch.close();throw e;}
    }
    private void launchMidlet161(JSONObject data,String request)throws Exception{
        String id=data.getString("gameId"),uri=data.getString("uri");
        if(!id.equals("saf53:j2me:"+uri)||id.length()>8192||!data.optString("member").isEmpty())
            throw new SecurityException();
        Midlet158 suite;
        try{suite=Midlet158.inspect(resolveLocal121(Uri.parse(uri),roots121()));}
        catch(IOException invalid){throw new Cartridge105.Invalid("Verifique o JAR e o JAD local do jogo Java ME.");}
        String hash=GameTree106.sha(suite.jar,()->closed);
        if(!data.optString("sha106").isEmpty()&&!hash.equals(data.getString("sha106")))
            throw new Cartridge105.Invalid("O JAR mudou. Importe a nova versão separadamente.");
        data.put("brand","Celular").put("console","Java ME").put("sha106",hash);
        GameVault106 route=prepareVault108(data);
        evaluate("window.ForjaHash106 && window.ForjaHash106("+JSONObject.quote(id)+","+JSONObject.quote(hash)+")");
        android.content.Intent intent=new android.content.Intent().setClassName(activity,"com.mxlfall.forjaemulador.MidletActivity161")
            .putExtra("title",data.optString("name",suite.name)).putExtra("capture",vnCaptureDir104(route,"j2me"))
            .putExtra("jar",suite.jar.getAbsolutePath()).putExtra("sha",hash).putExtra("home",route.home.getAbsolutePath())
            .putExtra("ready",new android.os.ResultReceiver(new android.os.Handler(android.os.Looper.getMainLooper())){
                @Override protected void onReceiveResult(int code,android.os.Bundle extras){
                    retroResult(request,code==1,"Não foi possível iniciar este jogo Java ME.",suite.name);
                }
            });
        activity.runOnUiThread(()->{
            if(retroPending.get()!=request||closed||activity.isFinishing())return;
            try{activity.startActivity(intent);}
            catch(RuntimeException failure){retroResult(request,false,"Java ME indisponível nesta instalação.","");}
        });
    }
    @JavascriptInterface public void launchRetro105(String json,String request){if(rootFreeze109)return;
        if(closed||request==null||!request.matches("[0-9]{1,40}")||!retroPending.compareAndSet(null,request))return;
        worker.execute(()->{
            try{
                if(json==null||json.length()>64000||activeExtraction.get()!=null||((MainActivity)activity).vnSessionActive110())throw new SecurityException();
                JSONObject data=new JSONObject(json);
                String system=data.getString("system"),id=data.getString("gameId"),uri=data.getString("uri");
                if("psp".equals(system)){launchPsp146(data,request);return;}
                if("j2me".equals(system)){launchMidlet161(data,request);return;}
                String member=data.optString("member","");
                String base="saf53:"+system+":"+uri;
                if(!ScanRules.isCartridgeSystem(system)||id.length()>8192||
                    !(id.equals(base)||!member.isEmpty()&&id.equals(base+"\n"+member)))throw new SecurityException();
                Cartridge105 cart;
                if("ps1".equals(system)||Classic158.disc(system,new File(member.isEmpty()?data.optString("filename"):member))){
                    String token=data.optString("root","");
                    if(!member.isEmpty()&&token.isEmpty())throw new Cartridge105.Invalid("Extraia a pasta completa do jogo antes de abrir o disco.");
                    File local=token.isEmpty()?resolveLocal121(Uri.parse(uri),roots121()):verifiedEntry115(data,token);
                    cart=Cartridge105.disc(activity.getCacheDir(),local,()->closed,system);
                }else try(java.io.InputStream in=cartridgeStream(data)){
                    cart=Cartridge105.prepare(activity.getCacheDir(),in,system,member.isEmpty()?data.getString("filename"):member);
                }
                if(!data.optString("sha106").isEmpty()&&!data.getString("sha106").equals(cart.hash)){
                    cart.discard();
                    throw new Cartridge105.Invalid("ROM alterada. Importe a outra versão separadamente.");
                }
                final GameVault106 route;
                try{
                    bind106(id,cart.hash);
                    data.put("sha106",cart.hash);
                    route=prepareVault108(data);
                }catch(Exception failure){cart.discard();throw failure;}
                evaluate("window.ForjaHash106 && window.ForjaHash106("+JSONObject.quote(id)+","+JSONObject.quote(cart.hash)+")");
                android.content.Intent intent=new android.content.Intent().setClassName(activity,RETRO)
                    .putExtra("system",system).putExtra("id",id).putExtra("sha",cart.hash)
                    .putExtra("name",data.optString("name",cart.title))
                    .putExtra("vault109",route.home.getAbsolutePath())
                    .putExtra("forja_profiles_dir",route.roots.get("profiles").getAbsolutePath())
                    .putExtra("forja_controls_dir",route.controlsDir147().getAbsolutePath())
                    .putExtra("forja_storage_mode139","shared")
                    .putExtra("rom",cart.file.getPath()).putExtra("capture",vnCaptureDir104(route,system))
                    .putExtra("forja_universal112",data.optBoolean("universal"))
                    .putExtra("forja_control_defaults",data.optString("controls","{}"))
                    .putExtra("preset",data.optInt("preset",1)).putExtra("slots",data.optBoolean("slots"))
                    .putExtra("restart128",data.optBoolean("restart128")&&!data.optBoolean("slots"))
                    .putExtra("ready",new android.os.ResultReceiver(new android.os.Handler(android.os.Looper.getMainLooper())){
                        @Override protected void onReceiveResult(int code,android.os.Bundle extras){
                            retroResult(request,code==1,"Falha ao iniciar "+system.toUpperCase(java.util.Locale.ROOT)+". Consulte o diagnóstico.",cart.title);
                        }
                    });
                activity.runOnUiThread(()->{
                    if(retroPending.get()!=request||closed||activity.isFinishing()){cart.discard();return;}
                    try{activity.startActivity(intent);}
                    catch(RuntimeException failure){cart.discard();retroResult(request,false,"Motor ausente nesta instalação.","");}
                });
            }catch(Exception failure){
                String system="";
                try{system=new JSONObject(json).optString("system");}catch(Exception ignored){}
                if(ScanRules.isCartridgeSystem(system)||"psp".equals(system)){
                    ForjaDiagnostics116.begin(activity,system,"Preparação do jogo");
                    trace113(system,"Abertura",failure);
                }
                String reason=failure instanceof Cartridge105.Invalid||failure instanceof DataFailure113?failure.getMessage():
                    failure instanceof SecurityException?"Não foi possível acessar a origem. Confira a pasta selecionada.":
                    failure instanceof java.io.FileNotFoundException?"ROM não encontrada. Escaneie a pasta novamente.":
                    "Não foi possível ler a ROM ou a cópia extraída.";
                retroResult(request,false,reason,"");
            }
        });
    }
    @JavascriptInterface public boolean rpgRuntimeAvailable113(){return !closed&&(((MainActivity)activity).hasRpgActivity113("modern")||((MainActivity)activity).hasRpgActivity113("classic"));}
    @JavascriptInterface public void cancelRpg113(String request){if(rootFreeze109)return;cancelLaunch(rpgPending113,request);}
    @JavascriptInterface public void launchRpg113(String json,String request){if(rootFreeze109)return;
        if(closed||request==null||!request.matches("[0-9]{1,40}"))return;
        if(json==null||json.length()>64000){
            rpgResult113(request,false,"A configuração do RPG Maker ultrapassa o limite. Reduza os comandos ou o tamanho do caminho.");return;
        }
        if(!rpgPending113.compareAndSet(null,request)){rpgResult113(request,false,"Já existe uma preparação RPG Maker em andamento.");return;}
        worker.execute(()->{
            java.io.File workspace=null;
            try{
                if(rpgPending113.get()!=request)return;
                if(pcSaveBusy109.get())throw new IOException("Outra operação em andamento");
                if(activeExtraction.get()!=null||publicExport84.get()!=null||vnPending102.get()!=null||((MainActivity)activity).vnSessionActive110())throw new java.io.IOException("Outra operação em andamento");
                JSONObject data=new JSONObject(json);
                String id=data.getString("gameId"),source=data.getString("uri"),name=data.getString("name");
                if(!"rpgm".equals(data.getString("system"))||!id.equals("saf53:rpgm:"+source)||id.length()>8192||name.trim().isEmpty()||name.length()>256)throw new SecurityException("Identidade RPG Maker inválida");
                java.util.function.BooleanSupplier cancelled=()->closed||request!=rpgPending113.get();
                java.io.File game;String token=data.optString("root","");
                if(!token.isEmpty()){
                    java.io.File manifests=internalExtraction82();ZipExtraction.copyRoot(manifests,token);
                    JSONObject owner=readCopyManifest(new java.io.File(manifests,token+".json"));
                    String member=data.getString("member");
                    if(!id.equals(owner.getString("gameId"))||!"rpgm".equals(owner.getString("system"))||!source.equals(owner.getString("uri"))||!member.equals(owner.getString("member")))throw new SecurityException("Cópia RPG Maker incompatível");
                    if(data.optLong("archiveSize",-1)!=owner.optLong("archiveSize",-2)||data.optLong("archiveModified",-1)!=owner.optLong("archiveModified",-2))throw new java.io.IOException("Versão da cópia divergente");
                    java.io.File root=ZipExtraction.copyRoot(manifestRoot82(owner),token);
                    String hash=owner.optString("treeHash83","");
                    if(cancelled.getAsBoolean()||!hash.matches("[0-9a-f]{64}"))throw new java.io.IOException("Cópia inválida");
                    game=RpgLaunchSource113.archive(root,member);
                    String kind=RpgLaunchSource113.kind(game);
                    if(!((MainActivity)activity).hasRpgActivity113(kind))throw new java.io.IOException("Motor RPG Maker indisponível nesta compilação.");
                    game=VnWorkspace103.prepare(root,game,hash,cancelled);workspace=game.getParentFile();
                }else game=resolvePcFolder113(source,"RPG Maker");
                String kind=RpgLaunchSource113.kind(game);
                if(cancelled.getAsBoolean())throw new java.io.IOException("Preparação cancelada");
                if(!((MainActivity)activity).hasRpgActivity113(kind))throw new java.io.IOException("Motor RPG Maker indisponível nesta compilação.");
                ensurePcLaunchBinding109(data,cancelled);
                final GameVault106 route=prepareVault108(data);
                final java.io.File selected=game,cleanup=workspace;
                final java.io.File direct=route==null?null:route.roots.get("pc");
                if(route!=null&&direct==null)throw new IOException("Pasta RPG Maker indisponível");
                final String identity=route==null?source:route.owner.substring("saf53:rpgm:".length());
                final String capture=vnCaptureDir104(route,"rpgm");
                final String controls=controlDefaults116(data.optJSONObject("controlDefaults"),true).toString();
                final String performance=RpgSettings116.performance(data.optJSONObject("performance")).toString();
                final boolean show=data.optBoolean("showControls",false),universal=data.optBoolean("universal112",false);
                activity.runOnUiThread(()->{
                    if(!rpgPending113.compareAndSet(request,null)||closed){releaseVnWorkspace103(cleanup);return;}
                    try{
                        ((MainActivity)activity).openRpg113(selected,cleanup,kind,source,name,capture,controls,show,universal,performance,data.optBoolean("portrait",false),data.optString("entry130","continue"),direct,identity);
                        rpgResult113(request,true,"");
                    }catch(Exception ex){releaseVnWorkspace103(cleanup);ForjaDiagnostics116.failure(activity,"rpgm",ex);rpgResult113(request,false,"Não foi possível abrir o RPG Maker. Consulte o diagnóstico.");}
                });
            }catch(Exception ex){
                releaseVnWorkspace103(workspace);
                if(rpgPending113.compareAndSet(request,null)&&!closed){
                    ForjaDiagnostics116.begin(activity,"rpgm","Preparação RPG Maker");
                    trace113("rpgm","Preparação RPG Maker",ex);
                    String reason="Não foi possível preparar RPG Maker. Consulte o diagnóstico.";
                    if(ex instanceof DataFailure113)reason=ex.getMessage();
                    else if(ex instanceof VnWorkspace103.InsufficientSpace)reason="Espaço insuficiente para preparar a cópia RPG Maker.";
                    else if(RpgLaunchSource113.UNSUPPORTED.equals(ex.getMessage()))reason=RpgLaunchSource113.UNSUPPORTED;
                    else if("A pasta mudou. Localize a versão correta.".equals(ex.getMessage()))reason=ex.getMessage();
                    else if(ex instanceof SecurityException)reason="Confira a autorização da pasta do jogo RPG Maker.";
                    rpgResult113(request,false,reason);
                }
            }
        });
    }
    @JavascriptInterface public void showDiagnostic116(String system){if(rootFreeze109)return;
        if(!closed&&java.util.Arrays.asList("vn","rpgm","all").contains(system))activity.runOnUiThread(()->ForjaDiagnostics116.show(activity,system));
    }
    private void rpgResult113(String request,boolean launched,String message){
        try{JSONObject result=new JSONObject().put("launched",launched).put("message",message);
            evaluate("window.ForjaRpgResult113 && window.ForjaRpgResult113("+JSONObject.quote(request)+","+result.toString()+")");
        }catch(org.json.JSONException ignored){}
    }

    /** Read the most recent explicit export, without creating or modifying files. */
    @JavascriptInterface public void readGameData(String json,String request) {if(rootFreeze109)return; readGameVersion77(json,"",request,false); }
    @JavascriptInterface public void listGameVersions77(String json,String request) {if(rootFreeze109)return; readGameVersion77(json,"",request,true); }
    @JavascriptInterface public void readSelectedGameVersion77(String json,String filename,String request) {if(rootFreeze109)return; readGameVersion77(json,filename,request,false); }
    private static boolean validGameVersion77(String name){return name!=null&&name.matches("config-[0-9]{13}-[0-9a-fA-F-]{36}\\.json");}
    private void readGameVersion77(String json,String filename,String request,boolean list) {
        if(closed || json==null || json.length()>12000 || request==null || request.length()>40) return;
        worker.execute(() -> {
            JSONObject result=new JSONObject();
            try {
                JSONObject query=new JSONObject(json);
                String id=query.getString("gameId"),system=query.getString("system");
                if(id.isEmpty()||id.length()>4096||system.length()>64) throw new IllegalArgumentException();
                String stored=activity.getPreferences(0).getString("forjaTree",null);
                if(stored==null) throw new SecurityException();
                Uri tree=Uri.parse(stored);String root=rootId(tree);
                try(Cursor c=activity.getContentResolver().query(DocumentsContract.buildDocumentUriUsingTree(tree,root),new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)) {
                    if(c==null||!c.moveToFirst()||!LocalGameDiscovery121.library109(c.getString(0))) throw new IllegalArgumentException();
                }
                byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest((system+"\n"+id).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                StringBuilder hex=new StringBuilder("Jogo-");
                for(byte b:hash) hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
                String parent=findDirectory(tree,root,validName(query.getString("brand")));
                parent=findDirectory(tree,parent,validName(query.getString("console")));
                parent=findDirectory(tree,parent,"- Dados dos Jogos");
                parent=findDirectory(tree,parent,dataName106(query));
                parent=findDirectory(tree,parent,"Confs");
                if(filename==null||(!filename.isEmpty()&&!validGameVersion77(filename)))throw new SecurityException();
                ScanLimit limit=new ScanLimit();
                java.util.TreeMap<String,ScanEntry> versions=new java.util.TreeMap<>(java.util.Collections.reverseOrder());
                java.util.HashSet<String> duplicates=new java.util.HashSet<>();
                for(ScanEntry row:scanChildren(tree,parent,limit)){
                    if(row.directory()||!validGameVersion77(row.name))continue;
                    if(versions.containsKey(row.name))duplicates.add(row.name);
                    versions.put(row.name,row);
                }
                if(limit.partial)throw new java.io.IOException();
                if(list){
                    JSONArray items=new JSONArray();
                    for(ScanEntry row:versions.values()){
                        if(duplicates.contains(row.name)||row.size>512*1024)continue;
                        if(items.length()>=50)break;
                        items.put(new JSONObject().put("filename",row.name).put("size",row.size));
                    }
                    result.put("versions",items);
                    evaluate("window.ForjaNativeGameVersions77 && window.ForjaNativeGameVersions77("+JSONObject.quote(request)+","+result.toString()+")");
                    return;
                }
                String latest=filename.isEmpty()?(versions.isEmpty()?null:versions.firstKey()):filename;
                ScanEntry row=versions.get(latest==null?"":latest);
                if(row==null||duplicates.contains(latest)||row.size>512*1024)throw new java.io.IOException();
                String docId=row.id;
                java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
                try(java.io.InputStream in=activity.getContentResolver().openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree,docId))) {
                    if(in==null) throw new IllegalStateException();
                    byte[] buf=new byte[8192];int n;
                    while((n=in.read(buf))!=-1) {if(bytes.size()+n>512*1024||closed) throw new IllegalArgumentException();bytes.write(buf,0,n);}
                }
                JSONObject data=new JSONObject(new String(bytes.toByteArray(),java.nio.charset.StandardCharsets.UTF_8));
                String sourceId=data.optString("gameId");
                GameVault106 linked=linked106.get(id);
                if(linked!=null)linked.verifyBinding125();
                if(!sourceId.equals(id)&&((linked!=null&&linked.alias(sourceId))||previousRootIdentity109(id,sourceId))){
                    JSONObject c=data.getJSONObject("configuration");
                    if(!sourceId.equals(c.getString("gameId")))throw new IOException();
                    for(String scope:new String[]{"preferences","configuration","mappings","controlStyles"}){
                        JSONObject section=c.getJSONObject(scope),remapped=new JSONObject();
                        for(Iterator<String> it=section.keys();it.hasNext();){
                            String name=it.next(),prefix=name.startsWith("layout:")?"layout:game:":"game:";
                            if(!name.startsWith(prefix+sourceId))throw new IOException();
                            remapped.put(prefix+id+name.substring(prefix.length()+sourceId.length()),section.get(name));
                        }
                        c.put(scope,remapped);
                    }
                    c.put("gameId",id);data.put("gameId",id);
                }
                if(!"forja-game-config".equals(data.getString("format"))||data.getInt("version")!=1||!id.equals(data.getString("gameId"))||!system.equals(data.getString("system"))) throw new IllegalArgumentException();
                result.put("data",data);result.put("filename",latest);
            } catch(Exception ex) {try {result.put("error","Nenhuma cópia válida encontrada. Confira a autorização da .Forja e exporte uma configuração antes de restaurar.");}catch(Exception ignored){}}
            String callback=list?"ForjaNativeGameVersions77":"ForjaNativeRestoreResult";
            evaluate("window."+callback+" && window."+callback+"("+JSONObject.quote(request)+","+result.toString()+")");
        });
    }
    private android.util.AtomicFile localGameFile(String system,String id,boolean create) throws Exception {
        if(system.isEmpty()||system.length()>64||id.isEmpty()||id.length()>4096) throw new IllegalArgumentException();
        byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest((system+"\n"+id).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        StringBuilder hex=new StringBuilder();
        for(byte b:hash) hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
        java.io.File dir=new java.io.File(activity.getFilesDir(),"game-configs");
        if(create&&!dir.isDirectory()&&!dir.mkdirs()) throw new java.io.IOException();
        return new android.util.AtomicFile(new java.io.File(dir,hex+".json"));
    }
    @JavascriptInterface public void saveLocalGameData(String json,String request) {if(rootFreeze109)return;
        if(closed||json==null||json.length()>512*1024||request==null||request.length()>40)return;
        worker.execute(() -> {
            boolean ok=false;
            try {
                byte[] bytes=json.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if(bytes.length>512*1024)throw new IllegalArgumentException();
                JSONObject data=new JSONObject(json);
                if(!"forja-game-config".equals(data.getString("format"))||data.getInt("version")!=1)throw new IllegalArgumentException();
                android.util.AtomicFile file=localGameFile(data.getString("system"),data.getString("gameId"),true);
                java.io.FileOutputStream stream=null;
                try {stream=file.startWrite();stream.write(bytes);file.finishWrite(stream);ok=true;}
                catch(Exception ex){if(stream!=null)file.failWrite(stream);throw ex;}
                if(data.has("library106"))try{
                    GameVault106 v=existingVault150(data);
                    if(v!=null)GameVault106.write(v.snapshotFile(data),data);
                }catch(Exception unavailable){warn106();}
            }catch(Exception ignored){}
            evaluate("window.ForjaNativeLocalSaved59 && window.ForjaNativeLocalSaved59("+JSONObject.quote(request)+","+ok+")");
        });
    }
    @JavascriptInterface public void readLocalGameData(String json,String request) {if(rootFreeze109)return;
        if(closed||json==null||json.length()>12000||request==null||request.length()>40)return;
        worker.execute(() -> {
            JSONObject result=new JSONObject();
            try {
                JSONObject query=new JSONObject(json);
                String system=query.getString("system"),id=query.getString("gameId");
                android.util.AtomicFile file=localGameFile(system,id,false);
                java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
                try(java.io.InputStream in=file.openRead()){
                    byte[] buf=new byte[8192];int n;
                    while((n=in.read(buf))!=-1){if(bytes.size()+n>512*1024||closed)throw new IllegalArgumentException();bytes.write(buf,0,n);}
                }
                JSONObject data=new JSONObject(new String(bytes.toByteArray(),java.nio.charset.StandardCharsets.UTF_8));
                if(!id.equals(data.getString("gameId"))||!system.equals(data.getString("system")))throw new IllegalArgumentException();
                result.put("data",data);result.put("filename","Cópia automática local");
            }catch(Exception ex){try{result.put("error","Nenhuma cópia automática válida encontrada.");}catch(Exception ignored){}}
            evaluate("window.ForjaNativeRestoreResult && window.ForjaNativeRestoreResult("+JSONObject.quote(request)+","+result.toString()+")");
        });
    }
    /** Explicit export only: stable per-game directory, never replace user files. */
    @JavascriptInterface public void exportGameData(String json,String request) {if(rootFreeze109)return;
        if(closed || json==null || request==null || request.length()>40) return;
        worker.execute(() -> {
            JSONObject result=new JSONObject();
            Uri created=null;
            try {
                byte[] bytes=json.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if(bytes.length>512*1024) throw new IllegalArgumentException("Configuração acima do limite");
                JSONObject data=new JSONObject(json);
                if(data.getInt("version")!=1 || !"forja-game-config".equals(data.getString("format"))) throw new IllegalArgumentException();
                String gameId=data.getString("gameId");
                if(gameId.isEmpty() || gameId.length()>4096) throw new IllegalArgumentException();
                Uri tree=writableTree();
                String root=rootId(tree);
                try(Cursor c=activity.getContentResolver().query(DocumentsContract.buildDocumentUriUsingTree(tree,root),new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)) {
                    if(c==null || !c.moveToFirst() || !LocalGameDiscovery121.library109(c.getString(0))) throw new IllegalArgumentException();
                }
                String brandName=validName(data.getString("brand")),consoleName=validName(data.getString("console"));
                byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest((data.getString("system")+"\n"+gameId).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                StringBuilder hex=new StringBuilder("Jogo-");
                for(byte b:hash) hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
                String brand=ensureDirectory(tree,root,brandName);
                String console=ensureDirectory(tree,brand,consoleName);
                String games=ensureDirectory(tree,console,"- Dados dos Jogos");
                String gameFolder=dataName106(data);
                String game=ensureDirectory(tree,games,gameFolder);
                String confs=ensureDirectory(tree,game,"Confs");
                for(String sub:new String[]{"Saves","Slots","Capas"}) ensureDirectory(tree,game,sub);
                String filename="config-"+System.currentTimeMillis()+"-"+java.util.UUID.randomUUID()+".json";
                created=DocumentsContract.createDocument(activity.getContentResolver(),DocumentsContract.buildDocumentUriUsingTree(tree,confs),"application/json",filename);
                if(created==null) throw new IllegalStateException();
                try(java.io.OutputStream stream=activity.getContentResolver().openOutputStream(created,"w")) {
                    if(stream==null) throw new IllegalStateException();
                    stream.write(bytes);
                }
                result.put("path",brandName+"/"+consoleName+"/- Dados dos Jogos/"+gameFolder+"/Confs");
            } catch(Exception ex) {
                if(created!=null) try {DocumentsContract.deleteDocument(activity.getContentResolver(),created);}catch(Exception ignored){}
                try {result.put("error","Não foi possível exportar. Autorize .Forja com escrita e confira o espaço e o tamanho da configuração. Nenhuma configuração anterior foi substituída.");}catch(Exception ignored){}
            }
            evaluate("window.ForjaNativeGameDataResult && window.ForjaNativeGameDataResult("+JSONObject.quote(request)+","+result.toString()+")");
        });
    }
    @JavascriptInterface public void cancelExtraction(String request){if(rootFreeze109)return;
        if(request!=null&&request.equals(activeExtraction.get()))cancelledExtraction=request;
    }
    private boolean extractionCancelled(String request){return closed||request.equals(cancelledExtraction);}
    private void extractProgress(String request,String phase,long done,long total){
        evaluate("window.ForjaNativeExtractProgress63 && window.ForjaNativeExtractProgress63("+JSONObject.quote(request)+","+JSONObject.quote(phase)+","+done+","+total+")");
    }
    @JavascriptInterface public void extractGameZip(String json,String request){if(rootFreeze109)return;extractGameProtected87(json,request,"");}
    @JavascriptInterface public void extractGameProtected87(String json,String request,String secret) {if(rootFreeze109)return;
        if(closed||json==null||json.length()>16000||request==null||request.isEmpty()||request.length()>40||secret==null||secret.length()>256)return;
        if(!activeExtraction.compareAndSet(null,request)){
            evaluate("window.ForjaNativeExtractResult61 && window.ForjaNativeExtractResult61("+JSONObject.quote(request)+",{\"error\":\"Já existe uma extração em andamento.\"})");return;
        }
        worker.execute(() -> {
            JSONObject result=new JSONObject();char[] password=secret.toCharArray();
            java.io.File tmp=null,stage=null;Uri publicStage85=null;
            try {
                JSONObject data=new JSONObject(json);
                Uri tree=managedTree121();
                String brandName112=validName(data.getString("brand")),consoleName112=validName(data.getString("console"));
                Uri source=Uri.parse(data.getString("uri"));
                String console=null;
                ScanEntry match=null;
                if(tree!=null&&(!storageRead121()||!"com.android.externalstorage.documents".equals(tree.getAuthority())||
                        "public".equals(data.optString("destination82")))){
                    String root=rootId(tree);
                    try(Cursor c=activity.getContentResolver().query(DocumentsContract.buildDocumentUriUsingTree(tree,root),new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)){
                        if(c==null||!c.moveToFirst()||!LocalGameDiscovery121.library109(c.getString(0)))throw new SecurityException();
                    }
                    String brand=findDirectory(tree,root,brandName112);
                    console=findDirectory(tree,brand,consoleName112);
                    for(ScanEntry row:scanChildren(tree,console,new ScanLimit())){
                        if(!row.directory()&&!AdditionalArchives86.format(row.name).isEmpty()&&DocumentsContract.buildDocumentUriUsingTree(tree,row.id).equals(source)){match=row;break;}
                    }
                }
                if(match==null&&storageRead121())
                    match=archiveRow112(checkedArchive112(source,tree,brandName112,consoleName112));
                if(match==null)throw new IllegalArgumentException("Origem inválida");
                String format=AdditionalArchives86.format(match.name);
                String destination=data.optString("destination82","internal");
                if(tree==null&&destination.equals("public"))throw new IOException("Autorize a pasta para exportar.");
                if(!destination.equals("internal")&&!destination.equals("sd")&&!destination.equals("public"))throw new SecurityException();
                java.io.File manifestParent=internalExtraction82();
                java.io.File parent=destination.equals("sd")?sdExtraction82(null):manifestParent;
                if(!manifestParent.isDirectory()&&!manifestParent.mkdirs()||!parent.isDirectory()&&!parent.mkdirs())throw new java.io.IOException();
                String volume82=destination.equals("sd")?extractionVolume82(parent):"";
                java.io.File tempParent=destination.equals("sd")?parent:activity.getCacheDir();
                if(!ZipExtraction.fits(tempParent.getUsableSpace(),Math.max(0,match.size)))throw new java.io.IOException("Espaço insuficiente");
                if(data.optLong("archiveModified",-1)>0&&match.modified>0&&data.optLong("archiveModified")!=match.modified||data.optLong("archiveSize",-1)>0&&match.size>0&&data.optLong("archiveSize")!=match.size){result.put("changed",true);throw new java.io.IOException("ZIP alterado");}
                if(extractionCancelled(request))throw new java.io.IOException();
                extractProgress(request,"copy",0,match.size);
                tmp=java.io.File.createTempFile("forja-extract-","."+format,tempParent);
                java.security.MessageDigest archiveDigest83=java.security.MessageDigest.getInstance("SHA-256");
                try(java.io.InputStream in=match.local112!=null?new FileInputStream(match.local112):activity.getContentResolver().openInputStream(source);java.io.OutputStream out=new java.io.FileOutputStream(tmp)){
                    if(in==null)throw new java.io.IOException();
                    byte[] buffer=new byte[65536];long copied=0,last=0,nextSpaceCheck=0;int n;
                    while((n=in.read(buffer))!=-1){
                        if(extractionCancelled(request)||match.size>0&&n>match.size-copied)throw new java.io.IOException("Extração interrompida ou origem alterada");
                        if(match.size<=0||copied>=nextSpaceCheck){if(!ZipExtraction.fits(tmp.getUsableSpace(),Math.max(n,match.size-copied)))throw new java.io.IOException("Espaço insuficiente");nextSpaceCheck=copied+8L*1024*1024;}
                        out.write(buffer,0,n);archiveDigest83.update(buffer,0,n);copied+=n;
                        if(android.os.SystemClock.elapsedRealtime()-last>=250){last=android.os.SystemClock.elapsedRealtime();extractProgress(request,"copy",copied,match.size);}
                    }
                    if(match.size>0&&copied!=match.size)throw new java.io.IOException("Origem alterada");
                }
                String token="game-"+java.util.UUID.randomUUID();
                stage=new java.io.File(parent,token+".partial");
                java.io.File dest=new java.io.File(parent,token);
                ScanEntry after=null;
                if(match.local112!=null)after=archiveRow112(checkedArchive112(source,tree,brandName112,consoleName112));
                else for(ScanEntry row:scanChildren(tree,console,new ScanLimit()))if(row.id.equals(match.id)){after=row;break;}
                if(after==null||match.size>0&&after.size>0&&match.size!=after.size||match.modified>0&&after.modified>0&&match.modified!=after.modified){
                    result.put("changed",true);throw new java.io.IOException("ZIP alterado");
                }
                final long[] lastUpdate={0};
                if(destination.equals("public")){
                    if(tree==null||!tree.equals(writableTree()))throw new SecurityException();
                    String brandName=validName(data.getString("brand")),consoleName=validName(data.getString("console"));
                    String game=publicGameName109(data.getString("system"),data.getString("gameId"));
                    String publicParent=ensureDirectory(tree,console,"- Dados dos Jogos");
                    publicParent=ensureDirectory(tree,publicParent,game);publicParent=ensureDirectory(tree,publicParent,"Extraídos");
                    String folder="Extracao-"+java.util.UUID.randomUUID();
                    publicStage85=createExportEntry84(tree,publicParent,ZipExtraction.publicStage95(folder),DocumentsContract.Document.MIME_TYPE_DIR);
                    final String publicRoot=DocumentsContract.getDocumentId(publicStage85);
                    final java.util.Map<String,String> dirs=new java.util.HashMap<>();dirs.put("",publicRoot);
                    final java.util.Map<String,Uri> outputs=new java.util.HashMap<>();
                    ZipExtraction.PublicSink85 sink=new ZipExtraction.PublicSink85(){
                        private String ensure(String path) throws Exception{
                            String existing=dirs.get(path);if(existing!=null)return existing;
                            int at=path.lastIndexOf('/');String base=at<0?"":path.substring(0,at),name=path.substring(at+1);
                            String parent=ensure(base);
                            if(dirs.size()>=ZipExtraction.MAX_ENTRIES*4)throw new java.io.IOException("Limite de pastas");
                            Uri dir=createExportEntry84(tree,parent,name,DocumentsContract.Document.MIME_TYPE_DIR);
                            String id=DocumentsContract.getDocumentId(dir);dirs.put(path,id);return id;
                        }
                        public void directory(String path) throws Exception{ensure(path);}
                        public java.io.OutputStream open(String path) throws Exception{
                            int at=path.lastIndexOf('/');String base=at<0?"":path.substring(0,at);
                            Uri out=createExportEntry84(tree,ensure(base),path.substring(at+1),"application/octet-stream");
                            outputs.put(path,out);return activity.getContentResolver().openOutputStream(out,"w");
                        }
                        public java.io.InputStream read(String path) throws Exception{return activity.getContentResolver().openInputStream(outputs.get(path));}
                    };
                    ZipExtraction.Progress progress85=(done,total)->{
                        long now=android.os.SystemClock.elapsedRealtime();
                        if(done==0||done==total||now-lastUpdate[0]>=250){lastUpdate[0]=now;extractProgress(request,"extract",done,total);}
                    };
                    ZipExtraction.Result output=AdditionalArchives86.extract(tmp,format,data.getString("member"),password,()->extractionCancelled(request),progress85,sink);
                    if(extractionCancelled(request)||!tree.equals(writableTree()))throw new java.io.IOException();
                    Uri finalized=DocumentsContract.renameDocument(activity.getContentResolver(),publicStage85,folder);
                    if(finalized==null)throw new java.io.IOException("Provedor não finalizou a pasta pública");
                    publicStage85=finalized;
                    verifyPublicFolder95(publicStage85,folder);
                    if(extractionCancelled(request)||!tree.equals(writableTree()))throw new java.io.IOException("Extração interrompida");
                    recordPublic96(tree,publicStage85,folder,data,output.bytes,output.files,null,()->extractionCancelled(request));
                    result.put("publicPath85",rootName109(tree)+"/"+brandName+"/"+consoleName+"/- Dados dos Jogos/"+game+"/Extraídos/"+folder);
                    result.put("bytes",output.bytes);result.put("files",output.files);publicStage85=null;
                }else{
                ZipExtraction.Progress progress86=(done,total)->{
                    long now=android.os.SystemClock.elapsedRealtime();
                    if(done==0||done==total||now-lastUpdate[0]>=250){lastUpdate[0]=now;extractProgress(request,"extract",done,total);}
                };
                ZipExtraction.Result extracted=AdditionalArchives86.extractPrivate(tmp,format,stage,data.getString("member"),password,()->extractionCancelled(request),progress86);
                // Bind an extracted member to the same identity as a manual import.
                File identified=null;
                String system106=data.getString("system");
                if("vn".equals(data.getString("system"))){
                    java.io.File gameDir=VnLaunchSource.archiveDirectory(stage,data.getString("member"));
                    String[] metadata=VnLaunchSource.metadata(gameDir);
                    result.put("nativeTitle122",metadata[0]).put("nativeVersion122",metadata[1]);
                    result.put("nativeRenpy123",VnLaunchSource.detect(gameDir));
                    identified=gameDir;
                    if(!stage.equals(gameDir)&&gameDir.getName().equalsIgnoreCase("game"))identified=gameDir.getParentFile();
                }else if("rpgm".equals(data.getString("system"))){
                    identified=RpgLaunchSource113.archive(stage,data.getString("member"));
                    String[] metadata=RpgMetadata.read(identified);
                    JSONObject fields=RpgMetadata.catalogue156(identified);
                    if(fields!=null)result.put("catalogue156",fields);
                    result.put("nativeTitle122",metadata[0]).put("nativeVersion122",metadata[1]);
                }
                if(Classic158.supports(system106)){
                    identified=VnLaunchSource.within(stage,data.getString("member"));
                    Cartridge105.classic(identified,system106);
                }else if("ps1".equals(system106)){
                    identified=VnLaunchSource.within(stage,data.getString("member"));
                }else if(Arrays.asList("nes","snes","n64","gb","gbc","gba").contains(system106)){
                    identified=VnLaunchSource.within(stage,data.getString("member"));
                    if(system106.equals("n64")){
                        String[] h=Cartridge105.header64(identified);
                        result.put("nativeTitle122",h[0]).put("region106",h[1]).put("revision106",h[2]);
                    }else if(Arrays.asList("gb","gbc","gba").contains(system106)){
                        String[] h=Cartridge105.handheld(identified,"gba".equals(system106));
                        result.put("nativeTitle122",h[0]).put("nativeVersion122",h[1]);
                    }else result.put("nativeTitle122",Cartridge105.inspect(identified,"nes".equals(system106)));
                }
                if(identified!=null){
                    GameTree106 identifiedTree=new GameTree106(identified.getCanonicalFile(),()->extractionCancelled(request));
                    String digest=identifiedTree.identity(system106);
                    result.put("sha106",digest).put("gameBytes108",identifiedTree.size);
                    if(Arrays.asList("nes","snes","n64","gb","gbc","gba").contains(system106)){
                        RomCatalog108.Entry metadata=romCatalog108().lookup(system106,digest,identifiedTree.titleKey112);
                        if(metadata!=null){
                            result.put("nativeTitle122",metadata.title).put("catalog108",true);
                            addTags156(result,system106,identifiedTree.titleKey112);
                            if(!metadata.version.isEmpty())result.put("nativeVersion122",metadata.version);
                        }
                    }
                }
                String treeHash83=ZipExtraction.treeDigest83(stage,()->extractionCancelled(request));
                if(extractionCancelled(request))throw new java.io.IOException();
                JSONObject owner=new JSONObject();
                owner.put("gameId",data.getString("gameId"));owner.put("system",data.getString("system"));owner.put("uri",source.toString());owner.put("member",data.getString("member"));owner.put("bytes",extracted.bytes);owner.put("files",extracted.files);owner.put("archiveSize",match.size);owner.put("archiveModified",match.modified);owner.put("volume82",volume82);owner.put("archiveHash83",ZipExtraction.hex83(archiveDigest83.digest()));owner.put("treeHash83",treeHash83);
                try{
                    java.io.File manifest=new java.io.File(manifestParent,token+".json");
                    java.io.File pending=new java.io.File(manifestParent,token+".json.partial");
                    try{
                        if(manifest.exists()||!pending.createNewFile())throw new java.io.IOException();
                        try(java.io.FileOutputStream out=new java.io.FileOutputStream(pending)){out.write(owner.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));out.getFD().sync();}
                        if(extractionCancelled(request))throw new java.io.IOException("Extração cancelada");
                        if(dest.exists()||!stage.renameTo(dest))throw new java.io.IOException("Não foi possível finalizar");
                        stage=null;
                        if(manifest.exists()||!pending.renameTo(manifest))throw new java.io.IOException("Manifesto não finalizado");
                    }finally{if(pending.exists())pending.delete();}
                }catch(Exception ex){if(stage==null)try{ZipExtraction.remove(dest);}catch(RuntimeException ignored){}throw ex;}
                if(result.has("sha106"))bind106(data.getString("gameId"),result.getString("sha106"));
                result.put("root",token);result.put("member",data.getString("member"));result.put("bytes",extracted.bytes);result.put("files",extracted.files);result.put("archiveSize",match.size);result.put("archiveModified",match.modified);result.put("storage82",volume82.isEmpty()?"internal":"sd");
                }
            }catch(Exception ex){
                try{if(extractionCancelled(request))result.put("cancelled",true);else result.put("error","Não foi possível extrair. Confira a senha, integridade, formato e espaço livre. Algumas variantes de RAR protegido ou multipartes podem ser incompatíveis.");}catch(Exception ignored){}
            }finally{
                java.util.Arrays.fill(password,'\0');
                if(publicStage85!=null)try{if(!DocumentsContract.deleteDocument(activity.getContentResolver(),publicStage85))result.put("error","Extração pública incompleta; confira a pasta Extraídos. Original preservado.");}catch(Exception ignored){try{result.put("error","Extração pública incompleta; confira a pasta Extraídos. Original preservado.");}catch(Exception ignored2){}}
                if(stage!=null&&stage.exists())try{ZipExtraction.remove(stage);}catch(RuntimeException ignored){}
                if(tmp!=null&&!tmp.delete())android.util.Log.w("Forja","Temporary extraction ZIP could not be removed");
                if(request.equals(cancelledExtraction))cancelledExtraction="";
                activeExtraction.compareAndSet(request,null);
            }
            evaluate("window.ForjaNativeExtractResult61 && window.ForjaNativeExtractResult61("+JSONObject.quote(request)+","+result.toString()+")");
        });
    }
    /** Only completed private copies with matching ownership may be deleted. */
    @JavascriptInterface public void manageExtractedCopy(String json,String request) {if(rootFreeze109)return;
        if(closed||json==null||json.length()>16000||request==null||request.length()>40)return;
        worker.execute(() -> {
            JSONObject result=new JSONObject();
            try{
                JSONObject data=new JSONObject(json);
                String token=data.getString("root"),member=data.getString("member");
                java.io.File parent=new java.io.File(activity.getFilesDir(),"extracted-games");
                ZipExtraction.copyRoot(parent,token);
                java.io.File manifest=new java.io.File(parent,token+".json");
                JSONObject recorded=manifest.isFile()?readCopyManifest(manifest):null;
                if(recorded==null&&"sd".equals(data.optString("storage82")))throw new java.io.IOException("Manifesto indisponível");
                java.io.File root=ZipExtraction.copyRoot(manifestRoot82(recorded),token);
                boolean delete=data.optBoolean("delete",false);
                if(!root.exists()){
                    result.put("status","missing");
                }else{
                    boolean owned=false;JSONObject owner=recorded;
                    if(owner!=null){
                        owned=data.getString("gameId").equals(owner.optString("gameId"))&&data.getString("system").equals(owner.optString("system"))&&data.getString("uri").equals(owner.optString("uri"))&&member.equals(owner.optString("member"));
                        if(!owned)throw new SecurityException();
                    }
                    if(delete){
                        if(!owned)throw new SecurityException();
                        ZipExtraction.remove(root);
                        if(!manifest.delete())android.util.Log.w("Forja","Extraction manifest could not be removed");
                        result.put("status","removed");
                    }else{
                        ZipExtraction.Result measured=ZipExtraction.measure(root,()->closed);
                        boolean present=ZipExtraction.hasEntry(root,member);
                        boolean same=owned&&present&&ZipExtraction.matchesCopy94(root,measured,owner.optLong("bytes",-1),owner.optInt("files",-1),owner.optString("treeHash83"),()->closed);
                        result.put("status",same?"available":"incomplete");
                        result.put("bytes",measured.bytes);result.put("files",measured.files);result.put("owned",owned);result.put("deletable83",same&&owner.optString("archiveHash83").matches("[0-9a-f]{64}"));
                    }
                }
            }catch(Exception ex){try{result.put("error","Não foi possível verificar ou remover a cópia privada. Nenhum compactado original foi alterado.");}catch(Exception ignored){}}
            evaluate("window.ForjaNativeCopyResult62 && window.ForjaNativeCopyResult62("+JSONObject.quote(request)+","+result.toString()+")");
        });
    }
    /** Destructive operation only after explicit UI confirmation and full re-verification. */
    @JavascriptInterface public void removeOriginal83(String json,String request){if(rootFreeze109)return;
        if(closed||json==null||json.length()>16000||request==null||request.length()>40)return;
        worker.execute(()->{
            JSONObject result=new JSONObject();
            boolean removed=false;
            try{
                JSONObject data=new JSONObject(json);
                String token=data.getString("root"),id=data.getString("gameId"),system=data.getString("system"),member=data.getString("member");
                java.io.File manifests=internalExtraction82();ZipExtraction.copyRoot(manifests,token);
                java.io.File manifest=new java.io.File(manifests,token+".json");JSONObject owner=readCopyManifest(manifest);
                String uri=owner.getString("uri");
                if(!id.equals(owner.getString("gameId"))||!system.equals(owner.getString("system"))||!member.equals(owner.getString("member"))||!uri.equals(data.getString("uri"))||!id.equals("saf53:"+system+":"+uri))throw new SecurityException();
                // Refuse removal if any other owned copy references this archive.
                java.io.File[] related=manifests.listFiles();if(related==null||related.length>6000)throw new java.io.IOException("Não foi possível verificar cópias");
                for(java.io.File other:related){
                    if(closed)throw new java.io.IOException();
                    if(other.equals(manifest)||!other.getName().matches(StorageMaintenance89.TOKEN+"\\.json"))continue;
                    JSONObject recorded=readCopyManifest(other);
                    if(uri.equals(recorded.optString("uri")))throw new java.io.IOException("Compactado compartilhado");
                }
                String archiveHash=owner.optString("archiveHash83"),treeHash=owner.optString("treeHash83");
                if(!archiveHash.matches("[0-9a-f]{64}")||!treeHash.matches("[0-9a-f]{64}"))throw new java.io.IOException("Extração antiga sem verificação");
                Uri tree=writableTree();String root=backupRoot(tree);
                String parent=findDirectory(tree,root,validName(data.getString("brand")));
                parent=findDirectory(tree,parent,validName(data.getString("console")));
                Uri source=Uri.parse(uri);ScanEntry match=null;ScanLimit limit=new ScanLimit();
                for(ScanEntry row:scanChildren(tree,parent,limit))if(!row.directory()&&!AdditionalArchives86.format(row.name).isEmpty()&&DocumentsContract.buildDocumentUriUsingTree(tree,row.id).equals(source)){match=row;break;}
                if(match==null||limit.partial||match.size<=0||match.modified<=0||match.size!=owner.optLong("archiveSize",-1)||match.modified!=owner.optLong("archiveModified",-1))throw new java.io.IOException("Origem alterada");
                java.io.File copy=ZipExtraction.copyRoot(manifestRoot82(owner),token);
                if(!ZipExtraction.hasEntry(copy,member)||!treeHash.equals(ZipExtraction.treeDigest83(copy,()->closed)))throw new java.io.IOException("Cópia alterada");
                try(java.io.InputStream in=activity.getContentResolver().openInputStream(source)){
                    if(in==null||!archiveHash.equals(ZipExtraction.digest83(in,()->closed)))throw new java.io.IOException("Origem alterada");
                }
                ScanLimit finalLimit=new ScanLimit();ScanEntry after=null;
                for(ScanEntry row:scanChildren(tree,parent,finalLimit))if(row.id.equals(match.id)){after=row;break;}
                if(closed||finalLimit.partial||after==null||after.directory()||after.size!=match.size||after.modified!=match.modified||!tree.equals(writableTree()))throw new java.io.IOException("Origem alterada");
                if(!treeHash.equals(ZipExtraction.treeDigest83(copy,()->closed))||closed||!tree.equals(writableTree()))throw new java.io.IOException("Cópia alterada");
                if(!DocumentsContract.deleteDocument(activity.getContentResolver(),source))throw new java.io.IOException("Exclusão recusada");
                removed=true;result.put("originalRemoved",true);
                if(data.optBoolean("both",false)){
                    ZipExtraction.remove(copy);
                    if(!manifest.delete())android.util.Log.w("Forja","Manifesto não removido");
                    result.put("copyRemoved",true);
                }
            }catch(Exception ex){
                try{result.put("originalRemoved",removed);result.put("error",removed?"Compactado excluído, mas a remoção da cópia não foi concluída. Verifique os arquivos restantes.":"Exclusão não confirmada. Confira a permissão, a integridade e a versão dos arquivos.");}catch(Exception ignored){}
            }
            evaluate("window.ForjaNativeOriginalRemoved83 && window.ForjaNativeOriginalRemoved83("+JSONObject.quote(request)+","+result.toString()+")");
        });
    }
    private final java.util.concurrent.atomic.AtomicReference<String> publicExport84=new java.util.concurrent.atomic.AtomicReference<>();
    private volatile String cancelledExport84="";
    @JavascriptInterface public void cancelPublicExport84(String request){if(rootFreeze109)return;if(request!=null&&request.equals(publicExport84.get()))cancelledExport84=request;}
    private boolean exportCancelled84(String request){return closed||request.equals(cancelledExport84);}
    private Uri createExportEntry84(Uri tree,String parent,String name,String mime) throws Exception {
        validName(name);
        Uri uri=DocumentsContract.createDocument(activity.getContentResolver(),DocumentsContract.buildDocumentUriUsingTree(tree,parent),mime,name);
        if(uri==null)throw new java.io.IOException("Destino recusado");
        try(Cursor c=activity.getContentResolver().query(uri,new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)){
            if(c==null||!c.moveToFirst()||!name.equals(c.getString(0)))throw new java.io.IOException("Nome de destino alterado");
        }catch(Exception ex){try{DocumentsContract.deleteDocument(activity.getContentResolver(),uri);}catch(Exception ignored){}throw ex;}
        return uri;
    }
    /** List only named public extraction folders beneath the authorized game's exact directory. */
    @JavascriptInterface public void listPublicCopies95(String json,String request){if(rootFreeze109)return;
        if(closed||json==null||json.length()>16000||request==null||request.isEmpty()||request.length()>40)return;
        worker.execute(()->{
            JSONObject result=new JSONObject();
            try{
                JSONObject data=new JSONObject(json);
                String id=data.getString("gameId"),system=data.getString("system");
                if(id.isEmpty()||id.length()>4096||system.isEmpty()||system.length()>64)throw new IllegalArgumentException();
                String stored=activity.getPreferences(0).getString("forjaTree",null);
                if(stored==null)throw new SecurityException();
                Uri tree=Uri.parse(stored);
                String parent=backupRoot(tree);
                parent=findDirectory(tree,parent,validName(data.getString("brand")));
                parent=findDirectory(tree,parent,validName(data.getString("console")));
                parent=findDirectory(tree,parent,"- Dados dos Jogos");
                String game=publicGameName109(system,id);
                parent=findDirectory(tree,parent,game);
                parent=findDirectory(tree,parent,"Extraídos");
                ScanLimit limit=new ScanLimit();
                JSONArray rows=new JSONArray();
                java.util.HashSet<String> names=new java.util.HashSet<>();
                boolean truncated=false;
                for(ScanEntry row:scanChildren(tree,parent,limit)){
                    if(!row.directory()||!ZipExtraction.isPublicCopy95(row.name))continue;
                    if(!names.add(row.name))throw new java.io.IOException("Pasta pública ambígua");
                    if(rows.length()>=200){truncated=true;continue;}
                    boolean owned=false;
                    if(!row.name.endsWith(".partial"))try{owned=publicOwner96(readCopyManifest(publicRecord96(row.name)),data,tree,row);}catch(Exception ignored){}
                    rows.put(new JSONObject().put("name",row.name).put("partial",row.name.endsWith(".partial")).put("modified",row.modified).put("owned",owned));
                }
                if(closed||!stored.equals(activity.getPreferences(0).getString("forjaTree",null)))throw new SecurityException();
                result.put("rows",rows).put("partial",limit.partial||truncated);
            }catch(Exception ex){try{result.put("error","Pasta Extraídos ausente ou inacessível. Confira a autorização da .Forja.");}catch(Exception ignored){}}
            evaluate("window.ForjaPublicCopies95 && window.ForjaPublicCopies95("+JSONObject.quote(request)+","+result.toString()+")");
        });
    }
    // Public copies are independent documents. Only a verified, app-owned record can be removed here.
    private static final class PublicNode96 {
        final String id,path;final boolean dir;
        PublicNode96(String id,String path,boolean dir){this.id=id;this.path=path;this.dir=dir;}
    }
    private JSONObject publicDigest96(Uri tree,String root,java.util.function.BooleanSupplier stop)throws Exception{
        java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");
        java.util.ArrayDeque<PublicNode96> queue=new java.util.ArrayDeque<>();
        java.util.HashSet<String> seen=new java.util.HashSet<>();
        queue.add(new PublicNode96(root,"",true));seen.add(root);
        int entries=0,files=0;long total=0;byte[] buffer=new byte[65536];
        while(!queue.isEmpty()){
            if(stop.getAsBoolean()||++entries>ZipExtraction.MAX_ENTRIES*4)throw new java.io.IOException("Limite de verificação");
            PublicNode96 node=queue.removeFirst();
            ZipExtraction.digestNode96(digest,node.path,node.dir);
            if(node.dir){
                java.util.TreeMap<String,PublicNode96> children=new java.util.TreeMap<>();
                String[] cols={DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE};
                try(Cursor c=activity.getContentResolver().query(DocumentsContract.buildChildDocumentsUriUsingTree(tree,node.id),cols,null,null,null)){
                    if(c==null)throw new java.io.IOException("Pasta indisponível");
                    while(c.moveToNext()){
                        if(stop.getAsBoolean()||seen.size()>=ZipExtraction.MAX_ENTRIES*4)throw new java.io.IOException("Limite de verificação");
                        String id=c.getString(0),name=validName(c.getString(1));
                        String path=node.path.isEmpty()?name:node.path+"/"+name;
                        boolean dir=DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(2));
                        ZipExtraction.path(path,dir);
                        if(id==null||!seen.add(id)||children.putIfAbsent(name,new PublicNode96(id,path,dir))!=null)throw new java.io.IOException("Pasta ambígua");
                    }
                }
                queue.addAll(children.values());
            }else{
                if(++files>ZipExtraction.MAX_ENTRIES)throw new java.io.IOException("Limite de arquivos");
                java.security.MessageDigest content=java.security.MessageDigest.getInstance("SHA-256");
                try(java.io.InputStream in=activity.getContentResolver().openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree,node.id))){
                    if(in==null)throw new java.io.IOException("Arquivo indisponível");
                    int n;while((n=in.read(buffer))!=-1){
                        if(stop.getAsBoolean()||n>Long.MAX_VALUE-total)throw new java.io.IOException("Verificação interrompida");
                        content.update(buffer,0,n);total+=n;
                    }
                }
                digest.update(ZipExtraction.hex83(content.digest()).getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            }
        }
        return new JSONObject().put("hash",ZipExtraction.hex83(digest.digest())).put("bytes",total).put("files",files);
    }
    private java.io.File publicRecord96(String folder)throws Exception{
        if(!ZipExtraction.isPublicCopy95(folder)||folder.endsWith(".partial"))throw new java.io.IOException("Identificador inválido");
        java.io.File dir=new java.io.File(activity.getFilesDir(),"public-copy-records");
        if(!dir.isDirectory()&&!dir.mkdir()||java.nio.file.Files.isSymbolicLink(dir.toPath()))throw new java.io.IOException("Registro indisponível");
        return new java.io.File(dir,folder+".json");
    }
    private void recordPublic96(Uri tree,Uri uri,String folder,JSONObject data,long bytes,int files,String baseline,java.util.function.BooleanSupplier stop)throws Exception{
        JSONObject measured=publicDigest96(tree,DocumentsContract.getDocumentId(uri),stop);
        if(measured.getLong("bytes")!=bytes||measured.getInt("files")!=files||baseline!=null&&!baseline.equals(measured.getString("hash")))throw new java.io.IOException("Cópia pública alterada");
        if(stop.getAsBoolean()||!tree.equals(writableTree()))throw new java.io.IOException("Operação interrompida");
        JSONObject record=measured.put("gameId",data.getString("gameId")).put("system",data.getString("system")).put("tree",tree.toString()).put("document",DocumentsContract.getDocumentId(uri)).put("name",folder);
        java.io.File target=publicRecord96(folder),pending=new java.io.File(target.getParentFile(),folder+".pending");
        if(target.exists()||!pending.createNewFile())throw new java.io.IOException("Registro existente");
        try{
            try(java.io.FileOutputStream out=new java.io.FileOutputStream(pending)){out.write(record.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));out.getFD().sync();}
            if(stop.getAsBoolean()||!tree.equals(writableTree())||target.exists()||!pending.renameTo(target))throw new java.io.IOException("Registro não finalizado");
        }finally{if(pending.exists())pending.delete();}
    }
    private boolean publicOwner96(JSONObject record,JSONObject data,Uri tree,ScanEntry row){
        return record.optString("gameId").equals(data.optString("gameId"))&&record.optString("system").equals(data.optString("system"))&&record.optString("tree").equals(tree.toString())&&record.optString("document").equals(row.id)&&record.optString("name").equals(row.name)&&record.optString("hash").matches("[0-9a-f]{64}");
    }
    @JavascriptInterface public void managePublicCopy96(String json,String request){if(rootFreeze109)return;
        if(closed||json==null||json.length()>16000||request==null||request.isEmpty()||request.length()>40)return;
        worker.execute(()->{
            JSONObject result=new JSONObject();
            try{
                JSONObject data=new JSONObject(json);String name=data.getString("name");
                java.io.File manifest=publicRecord96(name);JSONObject record=readCopyManifest(manifest);
                String stored=activity.getPreferences(0).getString("forjaTree",null);if(stored==null)throw new SecurityException();
                Uri tree=Uri.parse(stored);String parent=backupRoot(tree);
                parent=findDirectory(tree,parent,validName(data.getString("brand")));
                parent=findDirectory(tree,parent,validName(data.getString("console")));
                parent=findDirectory(tree,parent,"- Dados dos Jogos");
                String game=publicGameName109(data.getString("system"),data.getString("gameId"));
                parent=findDirectory(tree,parent,game);parent=findDirectory(tree,parent,"Extraídos");
                ScanLimit limit=new ScanLimit();ScanEntry match=null;
                for(ScanEntry row:scanChildren(tree,parent,limit))if(name.equals(row.name)){
                    if(match!=null||!row.directory())throw new SecurityException();match=row;
                }
                if(limit.partial||match==null||!publicOwner96(record,data,tree,match))throw new SecurityException();
                JSONObject measured=publicDigest96(tree,match.id,()->closed);
                boolean verified=ZipExtraction.publicMatches96(record.getString("hash"),record.getLong("bytes"),record.getInt("files"),measured.getString("hash"),measured.getLong("bytes"),measured.getInt("files"));
                if(closed||!stored.equals(activity.getPreferences(0).getString("forjaTree",null)))throw new SecurityException();
                result.put("verified",verified).put("name",name).put("bytes",measured.getLong("bytes")).put("files",measured.getInt("files"));
                if(data.optBoolean("delete")){
                    if(!verified||!tree.equals(writableTree())||!record.getString("hash").equals(data.optString("confirmedHash")))throw new SecurityException();
                    Uri uri=DocumentsContract.buildDocumentUriUsingTree(tree,match.id);
                    verifyPublicFolder95(uri,name);
                    if(!DocumentsContract.deleteDocument(activity.getContentResolver(),uri))throw new java.io.IOException("Exclusão recusada");
                    result.put("removed",true);if(!manifest.delete())android.util.Log.w("Forja","Public copy record not removed");
                }else if(verified)result.put("hash",record.getString("hash"));
            }catch(Exception ex){try{result.put("error","Não foi possível verificar ou remover esta cópia pública. Compactado e cópia privada preservados; confira a pasta no gerenciador de arquivos.");}catch(Exception ignored){}}
            evaluate("window.ForjaPublicManaged96 && window.ForjaPublicManaged96("+JSONObject.quote(request)+","+result.toString()+")");
        });
    }
    private void verifyPublicFolder95(Uri uri,String name)throws Exception{
        try(Cursor c=activity.getContentResolver().query(uri,new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null)){
            if(c==null||!c.moveToFirst()||!name.equals(c.getString(0))||!DocumentsContract.Document.MIME_TYPE_DIR.equals(c.getString(1)))throw new java.io.IOException("Pasta pública não finalizada");
        }
    }
    @JavascriptInterface public void exportExtracted84(String json,String request){if(rootFreeze109)return;
        if(closed||json==null||json.length()>16000||request==null||request.length()>40)return;
        if(!publicExport84.compareAndSet(null,request))return;
        worker.execute(()->{
            JSONObject result=new JSONObject();Uri created=null;
            try{
                JSONObject data=new JSONObject(json);
                String token=data.getString("root"),id=data.getString("gameId"),sys=data.getString("system");
                java.io.File manifests=internalExtraction82();ZipExtraction.copyRoot(manifests,token);
                JSONObject owner=readCopyManifest(new java.io.File(manifests,token+".json"));
                if(!id.equals(owner.getString("gameId"))||!sys.equals(owner.getString("system"))||!data.getString("uri").equals(owner.getString("uri"))||!data.getString("member").equals(owner.getString("member")))throw new SecurityException();
                java.io.File source=ZipExtraction.copyRoot(manifestRoot82(owner),token);
                ZipExtraction.Result expected=ZipExtraction.measure(source,()->exportCancelled84(request));
                if(expected.bytes!=owner.optLong("bytes",-1)||expected.files!=owner.optInt("files",-1)||!ZipExtraction.hasEntry(source,owner.getString("member")))throw new java.io.IOException("Cópia incompleta");
                String baseline=ZipExtraction.treeDigest83(source,()->exportCancelled84(request));
                if(!owner.optString("treeHash83").matches("[0-9a-f]{64}")||!baseline.equals(owner.getString("treeHash83")))throw new java.io.IOException("Cópia alterada ou sem verificação");
                Uri tree=writableTree();String parent=backupRoot(tree);
                String brand=validName(data.getString("brand")),console=validName(data.getString("console"));
                parent=ensureDirectory(tree,parent,brand);parent=ensureDirectory(tree,parent,console);parent=ensureDirectory(tree,parent,"- Dados dos Jogos");
                String game=publicGameName109(sys,id);
                parent=ensureDirectory(tree,parent,game);parent=ensureDirectory(tree,parent,"Extraídos");
                String folder="Exportacao-"+java.util.UUID.randomUUID();
                created=createExportEntry84(tree,parent,ZipExtraction.publicStage95(folder),DocumentsContract.Document.MIME_TYPE_DIR);
                java.util.ArrayDeque<java.io.File> files=new java.util.ArrayDeque<>();
                java.util.ArrayDeque<String> parents=new java.util.ArrayDeque<>();
                files.add(source);parents.add(DocumentsContract.getDocumentId(created));
                int entries=0,count=0;long total=0,last=0;byte[] buffer=new byte[65536];
                while(!files.isEmpty()){
                    if(exportCancelled84(request)||++entries>ZipExtraction.MAX_ENTRIES*4)throw new java.io.IOException("Interrompido");
                    java.io.File dir=files.removeFirst();String dest=parents.removeFirst();
                    java.io.File[] children=dir.listFiles();if(children==null)throw new java.io.IOException();
                    for(java.io.File child:children){
                        if(exportCancelled84(request)||!child.getCanonicalFile().equals(child.getAbsoluteFile()))throw new java.io.IOException();
                        if(child.isDirectory()){
                            Uri sub=createExportEntry84(tree,dest,child.getName(),DocumentsContract.Document.MIME_TYPE_DIR);
                            files.add(child);parents.add(DocumentsContract.getDocumentId(sub));continue;
                        }
                        if(!child.isFile()||++count>expected.files)throw new java.io.IOException();
                        Uri outUri=createExportEntry84(tree,dest,child.getName(),"application/octet-stream");
                        java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");long size=0;
                        try(java.io.InputStream in=new java.io.FileInputStream(child);java.io.OutputStream out=activity.getContentResolver().openOutputStream(outUri,"w")){
                            if(out==null)throw new java.io.IOException();int n;
                            while((n=in.read(buffer))!=-1){
                                if(exportCancelled84(request)||n>expected.bytes-total)throw new java.io.IOException();
                                out.write(buffer,0,n);digest.update(buffer,0,n);total+=n;size+=n;
                                long now=android.os.SystemClock.elapsedRealtime();
                                if(now-last>=250){last=now;evaluate("window.ForjaPublicProgress84 && window.ForjaPublicProgress84("+JSONObject.quote(request)+","+total+","+expected.bytes+")");}
                            }
                        }
                        if(size!=child.length())throw new java.io.IOException("Origem alterada");
                        try(java.io.InputStream in=activity.getContentResolver().openInputStream(outUri)){
                            if(in==null||!ZipExtraction.hex83(digest.digest()).equals(ZipExtraction.digest83(in,()->exportCancelled84(request))))throw new java.io.IOException("Gravação incompleta");
                        }
                    }
                }
                if(exportCancelled84(request)||count!=expected.files||total!=expected.bytes||!baseline.equals(ZipExtraction.treeDigest83(source,()->exportCancelled84(request)))||!tree.equals(writableTree()))throw new java.io.IOException("Cópia alterada");
                Uri finalized=DocumentsContract.renameDocument(activity.getContentResolver(),created,folder);
                if(finalized==null)throw new java.io.IOException("Provedor não finalizou a pasta pública");
                created=finalized;
                verifyPublicFolder95(created,folder);
                if(exportCancelled84(request)||!tree.equals(writableTree()))throw new java.io.IOException("Exportação interrompida");
                recordPublic96(tree,created,folder,data,total,count,baseline,()->exportCancelled84(request));
                result.put("path",rootName109(tree)+"/"+brand+"/"+console+"/- Dados dos Jogos/"+game+"/Extraídos/"+folder);
                result.put("bytes",total);result.put("files",count);created=null;
            }catch(Exception ex){
                boolean partial=false;
                if(created!=null)try{partial=!DocumentsContract.deleteDocument(activity.getContentResolver(),created);}catch(Exception ignored){partial=true;}
                try{result.put("error",partial?"Exportação incompleta. Confira a pasta Extraídos; os originais foram preservados.":exportCancelled84(request)?"Exportação cancelada; originais preservados.":"Não foi possível exportar. Confira espaço, permissão e integridade; originais preservados.");}catch(Exception ignored){}
            }finally{publicExport84.compareAndSet(request,null);if(request.equals(cancelledExport84))cancelledExport84="";}
            evaluate("window.ForjaPublicExportResult84 && window.ForjaPublicExportResult84("+JSONObject.quote(request)+","+result.toString()+")");
        });
    }
    private JSONObject readCopyManifest(java.io.File file) throws Exception {
        if(!file.isFile()||java.nio.file.Files.isSymbolicLink(file.toPath())||file.length()>32768)throw new java.io.IOException();
        java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
        try(java.io.InputStream in=new java.io.FileInputStream(file)){
            byte[] buf=new byte[4096];int n;
            while((n=in.read(buf))!=-1){if(bytes.size()+n>32768||closed)throw new java.io.IOException();bytes.write(buf,0,n);}
        }
        return new JSONObject(new String(bytes.toByteArray(),java.nio.charset.StandardCharsets.UTF_8));
    }
    /** Discover an unlinked completed copy only for the exact current game and archive version. */
    @JavascriptInterface public void recoverExtractedCopy(String json,String request){if(rootFreeze109)return;
        if(closed||json==null||json.length()>16000||request==null||request.length()>40)return;
        worker.execute(()->{
            JSONObject result=new JSONObject();
            try{
                JSONObject data=new JSONObject(json);
                String id=data.getString("gameId"),system=data.getString("system"),uri=data.getString("uri"),member=data.getString("member");
                long size=data.optLong("archiveSize",0),modified=data.optLong("archiveModified",0);
                if(size<=0||modified<=0)throw new java.io.IOException("Versão desconhecida");
                java.io.File parent=new java.io.File(activity.getFilesDir(),"extracted-games");
                java.io.File[] files=parent.listFiles();
                JSONObject found=null;int checked=0,matches=0;
                if(files!=null)for(java.io.File manifest:files){
                    if(closed||++checked>6000)throw new java.io.IOException();
                    String name=manifest.getName();
                    if(!name.endsWith(".json"))continue;
                    String token=name.substring(0,name.length()-5);
                    try{
                        JSONObject owner=readCopyManifest(manifest);
                        java.io.File root=ZipExtraction.copyRoot(manifestRoot82(owner),token);
                        if(!id.equals(owner.optString("gameId"))||!system.equals(owner.optString("system"))||!uri.equals(owner.optString("uri"))||!member.equals(owner.optString("member"))||size!=owner.optLong("archiveSize",-1)||modified!=owner.optLong("archiveModified",-1))continue;
                        if(!ZipExtraction.hasEntry(root,member))continue;
                        ZipExtraction.Result measured=ZipExtraction.measure(root,()->closed);
                        if(measured.bytes!=owner.optLong("bytes",-1)||measured.files!=owner.optInt("files",-1))continue;
                        String expectedHash=owner.optString("treeHash83","");
                        if(!expectedHash.matches("[0-9a-f]{64}")||!expectedHash.equals(ZipExtraction.treeDigest83(root,()->closed)))continue;
                        if(++matches>1)break;
                        found=new JSONObject().put("root",token).put("member",member).put("bytes",measured.bytes).put("files",measured.files).put("archiveSize",size).put("archiveModified",modified).put("storage82",owner.optString("volume82","").isEmpty()?"internal":"sd");
                    }catch(Exception ignored){}
                }
                if(matches==1&&found!=null)result.put("copy",found);
                else result.put("error",matches>1?"Mais de uma cópia encontrada; nenhuma foi vinculada.":"Nenhuma cópia compatível encontrada.");
            }catch(Exception ex){try{result.put("error","Não foi possível recuperar a cópia. Atualize a biblioteca para confirmar a versão do compactado.");}catch(Exception ignored){}}
            evaluate("window.ForjaNativeRecover65 && window.ForjaNativeRecover65("+JSONObject.quote(request)+","+result.toString()+")");
        });
    }
    /** Bounded preview for the existing cover editor. Never modifies the original image. */
    private JSONObject coverPreview(Uri tree,ScanEntry row,String shape) throws Exception {
        final long inputLimit=20L*1024*1024;
        if(row.size>inputLimit)throw new java.io.IOException();
        java.io.File tmp=java.io.File.createTempFile("forja-cover-",".img",activity.getCacheDir());
        android.graphics.Bitmap bitmap=null;
        try{
            Uri uri=DocumentsContract.buildDocumentUriUsingTree(tree,row.id);
            try(java.io.InputStream in=activity.getContentResolver().openInputStream(uri);java.io.OutputStream out=new java.io.FileOutputStream(tmp)){
                if(in==null)throw new java.io.IOException();
                byte[] buffer=new byte[32768];long total=0;int n;
                while((n=in.read(buffer))!=-1){
                    if(closed||total+n>inputLimit)throw new java.io.IOException();
                    out.write(buffer,0,n);total+=n;
                }
            }
            android.graphics.BitmapFactory.Options bounds=new android.graphics.BitmapFactory.Options();bounds.inJustDecodeBounds=true;
            android.graphics.BitmapFactory.decodeFile(tmp.getPath(),bounds);
            String name=row.name.toLowerCase(java.util.Locale.ROOT),mime=bounds.outMimeType;
            boolean type=name.endsWith(".png")&&"image/png".equals(mime)||name.endsWith(".webp")&&"image/webp".equals(mime)||(name.endsWith(".jpg")||name.endsWith(".jpeg"))&&"image/jpeg".equals(mime);
            if(!type||bounds.outWidth<1||bounds.outHeight<1||(long)bounds.outWidth*bounds.outHeight>50000000L)throw new java.io.IOException();
            android.graphics.BitmapFactory.Options options=new android.graphics.BitmapFactory.Options();options.inSampleSize=1;
            while(Math.max(bounds.outWidth,bounds.outHeight)/options.inSampleSize>1024)options.inSampleSize*=2;
            bitmap=android.graphics.BitmapFactory.decodeFile(tmp.getPath(),options);
            if(bitmap==null)throw new java.io.IOException();
            for(int attempt=0;attempt<5;attempt++){
                int max=Math.max(bitmap.getWidth(),bitmap.getHeight());
                int target=attempt==0?Math.min(768,max):Math.max(1,max/2);
                if(target<max){
                    android.graphics.Bitmap scaled=android.graphics.Bitmap.createScaledBitmap(bitmap,Math.max(1,(int)((long)bitmap.getWidth()*target/max)),Math.max(1,(int)((long)bitmap.getHeight()*target/max)),true);
                    if(scaled!=bitmap){bitmap.recycle();bitmap=scaled;}
                }
                boolean alpha=bitmap.hasAlpha();
                java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
                if(!bitmap.compress(alpha?android.graphics.Bitmap.CompressFormat.PNG:android.graphics.Bitmap.CompressFormat.JPEG,85,out))throw new java.io.IOException();
                if(out.size()<=96*1024)return new JSONObject().put("shape",shape).put("ext",alpha?"png":"jpg").put("width",bitmap.getWidth()).put("height",bitmap.getHeight()).put("base64",android.util.Base64.encodeToString(out.toByteArray(),android.util.Base64.NO_WRAP));
            }
            throw new java.io.IOException();
        }finally{if(bitmap!=null)bitmap.recycle();if(!tmp.delete())android.util.Log.w("Forja","Temporary cover could not be removed");}
    }
    @JavascriptInterface public synchronized boolean setPulse109(int level){
        if(rootFreeze109)return false;
        if(closed||!(level==0||level==5||level==7||level==10||level==15))return false;
        android.util.AtomicFile file=new android.util.AtomicFile(new File(activity.getFilesDir(),"pulse109"));
        try(java.io.InputStream in=file.openRead()){if(in.read()==level)return true;}
        catch(IOException missing){}
        java.io.FileOutputStream out=null;
        try{
            out=file.startWrite();out.write(level);file.finishWrite(out);return true;
        }catch(IOException failure){if(out!=null)file.failWrite(out);return false;}
    }
    private final ExecutorService artWorker109=Executors.newSingleThreadExecutor();
    private final ConsoleArt109 art109=new ConsoleArt109();
    private String picker116;
    private String selection116="";
    private final List<Uri> images116=new ArrayList<>();
    private void reply116(String id,Object value){
        evaluate("window.ForjaImages116 && window.ForjaImages116("+JSONObject.quote(id)+","+
                (value instanceof JSONArray?value.toString():JSONObject.quote(String.valueOf(value)))+")");
    }
    @JavascriptInterface public void listImages116(String id,boolean captures){
        if(closed||id==null||!id.matches("[0-9]{1,40}"))return;
        activity.runOnUiThread(()->{
            if(picker116!=null||rootFreeze109){reply116(id,"");return;}
            picker116=id;
            if(captures){coverFolder116(null,true);return;}
            try{activity.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),7116);}
            catch(Exception e){coverFolder116(null,false);}
        });
    }
    private static boolean image116(String name){
        return name!=null&&name.length()<=300&&name.matches("(?i).+\\.(png|jpe?g|webp)");
    }
    void coverFolder116(Uri tree,boolean captures){
        String id=picker116;picker116=null;
        if(id==null||closed)return;
        artWorker109.execute(()->{
            images116.clear();selection116=id;
            JSONArray names=new JSONArray();
            try{
                if(captures){
                    File root=dataRootRead121(false);
                    File folder=LocalGameDiscovery121.existingDirectory(root,"- Capturas de Tela");
                    File[] files=folder==null?null:folder.listFiles();
                    if(files!=null){
                        Arrays.sort(files,(a,b)->Long.compare(b.lastModified(),a.lastModified()));
                        for(File f:files)if(image116(f.getName())&&f.isFile()&&PcGameValidator.safe(f)){
                            images116.add(Uri.fromFile(f));names.put(f.getName());
                            if(images116.size()>=4096)break;
                        }
                    }
                }else if(tree!=null){
                    Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));
                    String[] fields={DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME};
                    try(Cursor c=activity.getContentResolver().query(children,fields,null,null,null)){
                        if(c==null)throw new IOException();
                        while(images116.size()<4096&&c.moveToNext()){
                            String name=c.getString(1);
                            if(!image116(name))continue;
                            images116.add(DocumentsContract.buildDocumentUriUsingTree(tree,c.getString(0)));
                            names.put(name);
                        }
                    }
                }else{reply116(id,"");return;}
                reply116(id,names);
            }catch(Exception e){images116.clear();reply116(id,"");}
        });
    }
    @JavascriptInterface public void image116(String id,String source,int index){
        if(closed||id==null||!id.matches("[0-9]{1,40}")||source==null)return;
        artWorker109.execute(()->{
            String result="";
            File tmp=null;
            try{
                if(rootFreeze109)throw new IOException();
                if(source.matches("gb|gbc|gba|nes|snes|n64|ps1|ps1-alt")){
                    result=art109.preview(activity,source,index,true,false);
                }else if(selection116.equals(source)){
                    Uri uri=images116.get(index);
                    tmp=File.createTempFile("art116",".tmp",activity.getCacheDir());
                    try(InputStream in=activity.getContentResolver().openInputStream(uri);
                        FileOutputStream out=new FileOutputStream(tmp)){
                        byte[] buf=new byte[16384];int n,total=0;
                        while((n=in.read(buf))!=-1){
                            if((total+=n)>20*1024*1024)throw new IOException();
                            out.write(buf,0,n);
                        }
                    }
                    result=LocalGameCover.thumbnail(tmp);
                }
            }catch(Exception ignored){}finally{if(tmp!=null)tmp.delete();}
            reply116(id,result);
        });
    }
    @JavascriptInterface public void previewConsole109(String system,String source,int index,boolean online,boolean refresh,String request){if(rootFreeze109)return;
        if(closed||request==null||!request.matches("[0-9]{1,40}")||!ScanRules.isCartridgeSystem(system))return;
        artWorker109.execute(()->{
            String image="";boolean error=false;
            try{
                if(source!=null&&source.length()<=4096&&!source.isEmpty())
                    image=ConsoleArt109.adjacent(resolveLocal121(Uri.parse(source),roots121()),system);
            }catch(Exception ignored){ /* SAF-only storage may not expose a sibling file. */ }
            try{if(!closed&&image.isEmpty())image=art109.preview(activity,system,index,online,refresh);}
            catch(Exception unavailable){error=true;}
            if(!closed)evaluate("window.ForjaCoverPreview && window.ForjaCoverPreview("+JSONObject.quote(request)+","+JSONObject.quote(image)+","+error+")");
        });
    }
    @JavascriptInterface public void previewExtracted112(String json,String request){
        if(rootFreeze109||closed||request==null||!request.matches("[0-9]{1,40}"))return;
        worker.execute(()->{
            String image="";
            try{
                if(json==null||json.length()>65536)throw new IOException();
                JSONObject row=new JSONObject(json);
                String sys=row.getString("system"),token=row.getString("root"),member=row.getString("member");
                if(!ScanRules.isPcSystem(sys))throw new IOException();
                File manifests=internalExtraction82();
                ZipExtraction.copyRoot(manifests,token);
                JSONObject owner=readCopyManifest(child(manifests,token+".json"));
                for(String field:new String[]{"gameId","system","uri","member"})
                    if(!row.getString(field).equals(owner.getString(field)))throw new IOException();
                File extracted=ZipExtraction.copyRoot(manifestRoot82(owner),token);
                File game=sys.equals("vn")?VnLaunchSource.archiveDirectory(extracted,member):RpgLaunchSource113.archive(extracted,member);
                if(sys.equals("vn")&&!game.equals(extracted)&&game.getName().equalsIgnoreCase("game"))game=game.getParentFile();
                if(!closed&&LocalGameDiscovery121.within(extracted,game))image=LocalGameCover.find(game,sys);
            }catch(Exception ignored){}
            if(!closed)evaluate("window.ForjaCoverPreview && window.ForjaCoverPreview("+JSONObject.quote(request)+","+JSONObject.quote(image)+")");
        });
    }
    @JavascriptInterface public void previewLocalCover(String system,String source,String request){if(rootFreeze109)return;
        if(closed||request==null||!request.matches("[0-9]{1,40}"))return;
        worker.execute(()->{
            String image="";
            try{
                if(!closed&&source!=null&&source.length()<=4096&&("vn".equals(system)||"rpgm".equals(system))){
                    java.io.File root=resolveLocal121(Uri.parse(source),roots121());
                    image=LocalGameCover.find(root,system);
                }
            }catch(Exception ignored){}
            if(!closed)evaluate("window.ForjaCoverPreview && window.ForjaCoverPreview("+JSONObject.quote(request)+","+JSONObject.quote(image)+")");
        });
    }
    @JavascriptInterface public void readGameCovers(String json,String request){if(rootFreeze109)return;
        if(closed||json==null||json.length()>16000||request==null||request.length()>40)return;
        worker.execute(()->{
            JSONObject result=new JSONObject();
            try{
                JSONObject data=new JSONObject(json);
                String id=data.getString("gameId"),system=data.getString("system");
                if(id.isEmpty()||id.length()>4096||system.isEmpty()||system.length()>64)throw new java.io.IOException();
                String stored=activity.getPreferences(0).getString("forjaTree",null);
                if(stored==null)throw new SecurityException();
                Uri tree=Uri.parse(stored);String root=rootId(tree);
                try(Cursor c=activity.getContentResolver().query(DocumentsContract.buildDocumentUriUsingTree(tree,root),new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)){
                    if(c==null||!c.moveToFirst()||!LocalGameDiscovery121.library109(c.getString(0)))throw new SecurityException();
                }
                byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest((system+"\n"+id).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                StringBuilder hex=new StringBuilder("Jogo-");
                for(byte b:hash)hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
                String parent=findDirectory(tree,root,validName(data.getString("brand")));
                parent=findDirectory(tree,parent,validName(data.getString("console")));
                parent=findDirectory(tree,parent,"- Dados dos Jogos");
                parent=findDirectory(tree,parent,dataName106(data));
                parent=findDirectory(tree,parent,"Capas");
                java.util.Map<String,ScanEntry> chosen=new java.util.HashMap<>();
                ScanLimit limit=new ScanLimit();int duplicates=0,skipped=0;
                for(ScanEntry row:scanChildren(tree,parent,limit)){
                    String n=row.name.toLowerCase(java.util.Locale.ROOT);
                    if(row.directory()||!n.matches("(?:capa|(?:capa_)?(1x1|3x4|4x3))\\.(png|jpe?g|webp)"))continue;
                    String shape=n.startsWith("capa.")?"capa":n.startsWith("capa_")?n.substring(5,8):n.substring(0,3);ScanEntry old=chosen.get(shape);
                    if(old!=null){duplicates++;if(row.modified<old.modified||row.modified==old.modified&&row.name.compareTo(old.name)>=0)continue;}
                    chosen.put(shape,row);
                }
                if(limit.partial)throw new java.io.IOException();
                JSONArray covers=new JSONArray();
                for(String shape:new String[]{"capa","1x1","3x4","4x3"}){
                    ScanEntry row=chosen.get(shape);if(row==null)continue;
                    try{covers.put(coverPreview(tree,row,shape));}catch(Exception ex){skipped++;}
                }
                result.put("covers",covers);result.put("duplicates",duplicates);result.put("skipped",skipped);
            }catch(Exception ex){try{result.put("error","Pasta Capas não encontrada ou inacessível. Exporte a configuração do jogo para criar sua estrutura individual e confira a autorização da .Forja.");}catch(Exception ignored){}}
            evaluate("window.ForjaNativeCovers66 && window.ForjaNativeCovers66("+JSONObject.quote(request)+","+result.toString()+")");
        });
    }
    private String backupRoot(Uri tree) throws Exception {
        String root=rootId(tree);
        try(Cursor c=activity.getContentResolver().query(DocumentsContract.buildDocumentUriUsingTree(tree,root),new String[]{DocumentsContract.Document.COLUMN_DISPLAY_NAME},null,null,null)){
            if(c==null||!c.moveToFirst()||!LocalGameDiscovery121.library109(c.getString(0)))throw new SecurityException();
        }
        return root;
    }
    private static final int GENERAL_BACKUP_LIMIT78=8*1024*1024;
    private void backupChunkResult90(String request,JSONObject result){
        evaluate("window.ForjaBackupChunk90 && window.ForjaBackupChunk90("+JSONObject.quote(request)+","+result.toString()+")");
    }
    private void clearUpload90(){
        if(upload90!=null)upload90.close();upload90=null;uploadRequest90=null;uploadMode90=null;uploadTree90=null;
    }
    private void clearDownload90(){
        if(download90!=null)download90.delete();download90=null;downloadRequest90=null;downloadName90=null;downloadOffset90=0;
    }
    private void failChunk90(String request){
        JSONObject result=new JSONObject();
        try{result.put("error","Transferência do backup interrompida. Nenhum backup novo foi confirmado.");}catch(Exception ignored){}
        backupChunkResult90(request,result);
    }
    @JavascriptInterface public void beginBackup90(String request,long length,String mode){if(rootFreeze109)return;
        if(closed||request==null||!request.matches("[0-9]{1,40}"))return;
        worker.execute(()->{
            try{
                if(!"folder".equals(mode)&&!"file".equals(mode))throw new java.io.IOException();
                if(pendingBackupRequest79!=null)throw new java.io.IOException();
                clearUpload90();clearDownload90();
                upload90=new BackupTransfer90(activity.getCacheDir(),length);uploadRequest90=request;uploadMode90=mode;
                uploadTree90="folder".equals(mode)?writableTree().toString():null;
                backupChunkResult90(request,new JSONObject().put("offset",0));
            }catch(Exception ex){clearUpload90();failChunk90(request);}
        });
    }
    @JavascriptInterface public void appendBackup90(String request,long position,String block){if(rootFreeze109)return;
        if(closed||request==null||request.length()>40)return;
        worker.execute(()->{
            try{
                if(upload90==null||!request.equals(uploadRequest90))throw new java.io.IOException();
                upload90.append(position,block);
                backupChunkResult90(request,new JSONObject().put("offset",upload90.file.length()));
            }catch(Exception ex){if(request.equals(uploadRequest90))clearUpload90();failChunk90(request);}
        });
    }
    @JavascriptInterface public void cancelBackup90(String request){if(rootFreeze109)return;
        if(closed||request==null||request.length()>40)return;
        worker.execute(()->{if(request.equals(uploadRequest90))clearUpload90();if(request.equals(downloadRequest90))clearDownload90();});
    }
    private void writeVerifiedBackup90(java.io.File file,Uri target)throws Exception{
        long size=file.length();
        if(size<=0||size>BackupTransfer90.LIMIT)throw new java.io.IOException();
        java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");
        byte[] buffer=new byte[65536];long total=0;
        try(java.io.InputStream in=new java.io.FileInputStream(file);java.io.OutputStream out=activity.getContentResolver().openOutputStream(target,"wt")){
            if(out==null)throw new java.io.IOException();int n;
            while((n=in.read(buffer))!=-1){if(closed||n>size-total)throw new java.io.IOException();out.write(buffer,0,n);digest.update(buffer,0,n);total+=n;}
        }
        if(total!=size)throw new java.io.IOException();
        byte[] expected=digest.digest();total=0;
        try(java.io.InputStream in=activity.getContentResolver().openInputStream(target)){
            if(in==null)throw new java.io.IOException();int n;
            while((n=in.read(buffer))!=-1){if(closed||n>size-total)throw new java.io.IOException();digest.update(buffer,0,n);total+=n;}
        }
        if(total!=size||!java.security.MessageDigest.isEqual(expected,digest.digest()))throw new java.io.IOException();
    }
    @JavascriptInterface public void finishBackup90(String request){if(rootFreeze109)return;
        if(closed||request==null||request.length()>40)return;
        worker.execute(()->{
            JSONObject result=new JSONObject();Uri created=null;java.io.File file=null;
            try{
                if(upload90==null||!request.equals(uploadRequest90))throw new java.io.IOException();
                upload90.verify();String mode=uploadMode90;
                if("folder".equals(mode)&&!writableTree().toString().equals(uploadTree90))throw new java.io.IOException("Pasta autorizada mudou");
                file=upload90.file;upload90=null;uploadRequest90=null;uploadMode90=null;uploadTree90=null;
                if("file".equals(mode)){
                    final java.io.File staged=file;file=null;
                    activity.runOnUiThread(()->{
                        if(closed||pendingBackupRequest79!=null){staged.delete();backupExportResult79(request,"Exportação indisponível.",false);return;}
                        pendingLargeBackup90=staged;pendingBackupRequest79=request;
                        try{
                            Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);intent.addCategory(Intent.CATEGORY_OPENABLE);
                            intent.setType("application/json");intent.putExtra(Intent.EXTRA_TITLE,"forja-backup-"+System.currentTimeMillis()+".json");
                            activity.startActivityForResult(intent,BACKUP_EXPORT_REQUEST79);
                        }catch(RuntimeException ex){pendingLargeBackup90=null;pendingBackupRequest79=null;staged.delete();backupExportResult79(request,"Não foi possível abrir o seletor de arquivos.",false);}
                    });return;
                }
                Uri tree=writableTree();String parent=ensureDirectory(tree,backupRoot(tree),"- Dados");parent=ensureDirectory(tree,parent,"Backups");
                String name="backup-"+System.currentTimeMillis()+"-"+java.util.UUID.randomUUID()+".json";
                created=DocumentsContract.createDocument(activity.getContentResolver(),DocumentsContract.buildDocumentUriUsingTree(tree,parent),"application/json",name);
                if(created==null)throw new java.io.IOException();
                writeVerifiedBackup90(file,created);
                if(!tree.equals(writableTree()))throw new java.io.IOException();
                result.put("filename",name);created=null;
            }catch(Exception ex){
                if(created!=null)try{DocumentsContract.deleteDocument(activity.getContentResolver(),created);}catch(Exception ignored){}
                if(request.equals(uploadRequest90))clearUpload90();
                try{result.put("error","Não foi possível concluir o backup. Confira o espaço e a permissão de escrita.");}catch(Exception ignored){}
            }finally{if(file!=null)file.delete();}
            evaluate("window.ForjaNativeGeneralBackup67 && window.ForjaNativeGeneralBackup67("+JSONObject.quote(request)+","+result.toString()+")");
        });
    }
    @JavascriptInterface public void beginBackupRead90(String filename,String request){if(rootFreeze109)return;
        if(closed||request==null||!request.matches("[0-9]{1,40}"))return;
        worker.execute(()->{
            try{
                if(!validBackupName76(filename))throw new java.io.IOException();
                clearDownload90();clearUpload90();
                String stored=activity.getPreferences(0).getString("forjaTree",null);if(stored==null)throw new java.io.IOException();
                Uri tree=Uri.parse(stored);String parent=findDirectory(tree,backupRoot(tree),"- Dados");parent=findDirectory(tree,parent,"Backups");
                ScanLimit limit=new ScanLimit();ScanEntry match=null;int matches=0;
                for(ScanEntry row:scanChildren(tree,parent,limit))if(!row.directory()&&filename.equals(row.name)){match=row;matches++;}
                if(limit.partial||matches!=1||match==null||match.size>BackupTransfer90.LIMIT||!ZipExtraction.fits(activity.getCacheDir().getUsableSpace(),Math.max(0,match.size)))throw new java.io.IOException();
                download90=java.io.File.createTempFile("forja-backup-",".tmp",activity.getCacheDir());
                long total=0;
                try(java.io.InputStream in=activity.getContentResolver().openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree,match.id));java.io.OutputStream out=new java.io.FileOutputStream(download90)){
                    if(in==null)throw new java.io.IOException();byte[] b=new byte[65536];int n;
                    while((n=in.read(b))!=-1){if(closed||n>BackupTransfer90.LIMIT-total||!ZipExtraction.fits(download90.getUsableSpace(),n))throw new java.io.IOException();out.write(b,0,n);total+=n;}
                }
                if(total<=0||match.size>0&&match.size!=total||!stored.equals(activity.getPreferences(0).getString("forjaTree",null)))throw new java.io.IOException();
                downloadRequest90=request;downloadName90=filename;downloadOffset90=0;
                backupChunkResult90(request,new JSONObject().put("length",total).put("filename",filename));
            }catch(Exception ex){clearDownload90();failChunk90(request);}
        });
    }
    @JavascriptInterface public void readBackupBlock90(String request,long offset){if(rootFreeze109)return;
        if(closed||request==null||request.length()>40)return;
        worker.execute(()->{
            try{
                if(download90==null||!request.equals(downloadRequest90)||offset!=downloadOffset90||offset>=download90.length())throw new java.io.IOException();
                long next=Math.min(download90.length(),offset+BackupTransfer90.BLOCK);boolean done=next==download90.length();
                JSONObject result=new JSONObject().put("block",BackupTransfer90.block(download90,offset)).put("offset",next).put("done",done);
                downloadOffset90=next;if(done)clearDownload90();
                backupChunkResult90(request,result);
            }catch(Exception ex){if(request.equals(downloadRequest90))clearDownload90();failChunk90(request);}
        });
    }
    private void backupExportResult79(String request,String error,boolean cancelled){
        JSONObject result=new JSONObject();
        try{if(error!=null)result.put("error",error);result.put("cancelled",cancelled);}catch(Exception ignored){}
        evaluate("window.ForjaNativeBackupExport79 && window.ForjaNativeBackupExport79("+JSONObject.quote(request)+","+result.toString()+")");
    }
    @JavascriptInterface public void exportGeneralBackup79(String json,String request){if(rootFreeze109)return;
        if(closed||request==null||request.length()>40)return;
        if(json==null||json.length()>GENERAL_BACKUP_LIMIT78){backupExportResult79(request,"Backup acima do limite de 8 MiB.",false);return;}
        worker.execute(()->{
            try{
                byte[] bytes=json.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                JSONObject b=new JSONObject(json);
                if(bytes.length>GENERAL_BACKUP_LIMIT78||!"forja-backup".equals(b.optString("format"))||b.optInt("version")!=2||b.getJSONObject("data").optJSONArray("games")==null)throw new java.io.IOException();
                activity.runOnUiThread(()->{
                    if(closed)return;
                    if(pendingBackupRequest79!=null){backupExportResult79(request,"Já existe uma exportação em andamento.",false);return;}
                    pendingBackup79=bytes;pendingBackupRequest79=request;
                    try{
                        Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT);
                        intent.addCategory(Intent.CATEGORY_OPENABLE);
                        intent.setType("application/json");
                        intent.putExtra(Intent.EXTRA_TITLE,"forja-backup-"+System.currentTimeMillis()+".json");
                        activity.startActivityForResult(intent,BACKUP_EXPORT_REQUEST79);
                    }catch(RuntimeException ex){pendingBackup79=null;pendingBackupRequest79=null;backupExportResult79(request,"Não foi possível abrir o seletor de arquivos.",false);}
                });
            }catch(Exception ex){backupExportResult79(request,"Backup inválido ou acima do limite.",false);}
        });
    }
    void backupExportSelected79(int result,Intent data){
        if(rootFreeze109)return;
        final byte[] bytes=pendingBackup79;final String request=pendingBackupRequest79;
        final java.io.File staged=pendingLargeBackup90;
        pendingBackup79=null;pendingBackupRequest79=null;pendingLargeBackup90=null;
        if(staged!=null){
            if(closed||request==null){staged.delete();return;}
            if(result!=Activity.RESULT_OK||data==null||data.getData()==null){staged.delete();backupExportResult79(request,null,true);return;}
            final Uri destination=data.getData();
            if(!"content".equals(destination.getScheme())){staged.delete();backupExportResult79(request,"Destino não autorizado.",false);return;}
            worker.execute(()->{
                try{writeVerifiedBackup90(staged,destination);backupExportResult79(request,null,false);}
                catch(Exception ex){backupExportResult79(request,"Não foi possível confirmar a gravação do arquivo escolhido.",false);}
                finally{staged.delete();}
            });return;
        }
        if(closed||request==null||bytes==null)return;
        if(result!=Activity.RESULT_OK||data==null||data.getData()==null){backupExportResult79(request,null,true);return;}
        final Uri uri=data.getData();
        if(!"content".equals(uri.getScheme())){backupExportResult79(request,"Destino não autorizado.",false);return;}
        worker.execute(()->{
            try{
                try(java.io.OutputStream out=activity.getContentResolver().openOutputStream(uri,"wt")){
                    if(out==null)throw new java.io.IOException();out.write(bytes);
                }
                java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");
                byte[] expected=digest.digest(bytes),buffer=new byte[32768];long total=0;
                try(java.io.InputStream in=activity.getContentResolver().openInputStream(uri)){
                    if(in==null)throw new java.io.IOException();int n;
                    while((n=in.read(buffer))!=-1){total+=n;if(closed||total>bytes.length)throw new java.io.IOException();digest.update(buffer,0,n);}
                }
                if(total!=bytes.length||!java.security.MessageDigest.isEqual(expected,digest.digest()))throw new java.io.IOException();
                backupExportResult79(request,null,false);
            }catch(Exception ex){backupExportResult79(request,"Não foi possível confirmar a gravação do arquivo escolhido. Confira o destino.",false);}
        });
    }
    @JavascriptInterface public void writeGeneralBackup(String json,String request){if(rootFreeze109)return;
        if(closed||request==null||request.length()>40)return;
        worker.execute(()->{
            JSONObject result=new JSONObject();Uri created=null;
            try{
                if(json==null||json.length()>GENERAL_BACKUP_LIMIT78)throw new java.io.IOException();
                byte[] bytes=json.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if(bytes.length>GENERAL_BACKUP_LIMIT78)throw new java.io.IOException();
                JSONObject data=new JSONObject(json);
                if(!"forja-backup".equals(data.optString("format"))||(data.optInt("version")!=1&&data.optInt("version")!=2)||data.getJSONObject("data").optJSONArray("games")==null)throw new java.io.IOException();
                Uri tree=writableTree();String root=backupRoot(tree);
                String parent=ensureDirectory(tree,root,"- Dados");
                parent=ensureDirectory(tree,parent,"Backups");
                String name="backup-"+System.currentTimeMillis()+"-"+java.util.UUID.randomUUID()+".json";
                created=DocumentsContract.createDocument(activity.getContentResolver(),DocumentsContract.buildDocumentUriUsingTree(tree,parent),"application/json",name);
                if(created==null)throw new java.io.IOException();
                try(java.io.OutputStream out=activity.getContentResolver().openOutputStream(created,"w")){
                    if(out==null)throw new java.io.IOException();out.write(bytes);
                }
                // Confirmar que o provedor realmente gravou todos os bytes antes de anunciar sucesso.
                java.security.MessageDigest digest=java.security.MessageDigest.getInstance("SHA-256");
                byte[] expected=digest.digest(bytes);long total=0;byte[] buf=new byte[32768];
                try(java.io.InputStream in=activity.getContentResolver().openInputStream(created)){
                    if(in==null)throw new java.io.IOException();int n;
                    while((n=in.read(buf))!=-1){total+=n;if(closed||total>bytes.length)throw new java.io.IOException();digest.update(buf,0,n);}
                }
                if(total!=bytes.length||!java.security.MessageDigest.isEqual(expected,digest.digest()))throw new java.io.IOException();
                result.put("filename",name);
            }catch(Exception ex){
                if(created!=null)try{DocumentsContract.deleteDocument(activity.getContentResolver(),created);}catch(Exception ignored){}
                try{result.put("error","Não foi possível salvar o backup geral. Confira a permissão de escrita e o limite de 8 MiB.");}catch(Exception ignored){}
            }
            evaluate("window.ForjaNativeGeneralBackup67 && window.ForjaNativeGeneralBackup67("+JSONObject.quote(request)+","+result.toString()+")");
        });
    }
    @JavascriptInterface public void listGeneralBackups76(String request){if(rootFreeze109)return;
        if(closed||request==null||request.length()>40)return;
        worker.execute(()->{
            JSONObject result=new JSONObject();
            try{
                String stored=activity.getPreferences(0).getString("forjaTree",null);
                if(stored==null)throw new SecurityException();
                Uri tree=Uri.parse(stored);String root=backupRoot(tree);
                String parent=findDirectory(tree,root,"- Dados");parent=findDirectory(tree,parent,"Backups");
                ScanLimit limit=new ScanLimit();
                java.util.TreeMap<String,Long> versions=new java.util.TreeMap<>(java.util.Collections.reverseOrder());
                java.util.HashSet<String> duplicate=new java.util.HashSet<>();
                for(ScanEntry row:scanChildren(tree,parent,limit)){
                    if(row.directory()||!validBackupName76(row.name))continue;
                    if(versions.containsKey(row.name))duplicate.add(row.name);
                    versions.put(row.name,row.size);
                }
                if(limit.partial)throw new java.io.IOException();
                org.json.JSONArray items=new org.json.JSONArray();
                for(java.util.Map.Entry<String,Long> entry:versions.entrySet()){
                    if(duplicate.contains(entry.getKey())||entry.getValue()>BackupTransfer90.LIMIT)continue;
                    if(items.length()>=50)break;
                    items.put(new JSONObject().put("filename",entry.getKey()).put("size",entry.getValue()));
                }
                result.put("versions",items);
            }catch(Exception ex){try{result.put("error","Não foi possível listar os backups da pasta Forja.");}catch(Exception ignored){}}
            evaluate("window.ForjaNativeBackupVersions76 && window.ForjaNativeBackupVersions76("+JSONObject.quote(request)+","+result.toString()+")");
        });
    }
    private static boolean validBackupName76(String name){return name!=null&&name.matches("backup-[0-9]{13}-[0-9a-f-]{36}\\.json");}
    @JavascriptInterface public void readGeneralBackup(String request){if(rootFreeze109)return;readGeneralBackup76("",request);}
    @JavascriptInterface public void readGeneralBackup76(String filename,String request){if(rootFreeze109)return;
        if(closed||request==null||request.length()>40)return;
        worker.execute(()->{
            JSONObject result=new JSONObject();
            try{
                String stored=activity.getPreferences(0).getString("forjaTree",null);
                if(stored==null)throw new SecurityException();
                Uri tree=Uri.parse(stored);String root=backupRoot(tree);
                String parent=findDirectory(tree,root,"- Dados");parent=findDirectory(tree,parent,"Backups");
                if(filename==null||(!filename.isEmpty()&&!validBackupName76(filename)))throw new SecurityException();
                ScanLimit limit=new ScanLimit();ScanEntry latest=null;int matches=0;
                for(ScanEntry row:scanChildren(tree,parent,limit)){
                    if(row.directory()||!validBackupName76(row.name))continue;
                    if(!filename.isEmpty()){
                        if(filename.equals(row.name)){latest=row;matches++;}
                    }else if(latest==null||row.name.compareTo(latest.name)>0){latest=row;matches=1;}
                    else if(row.name.equals(latest.name))matches++;
                }
                if(matches!=1)throw new java.io.IOException();
                if(limit.partial||latest==null||latest.size>GENERAL_BACKUP_LIMIT78)throw new java.io.IOException();
                java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
                try(java.io.InputStream in=activity.getContentResolver().openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree,latest.id))){
                    if(in==null)throw new java.io.IOException();byte[] buf=new byte[8192];int n;
                    while((n=in.read(buf))!=-1){if(closed||bytes.size()+n>GENERAL_BACKUP_LIMIT78)throw new java.io.IOException();bytes.write(buf,0,n);}
                }
                JSONObject data=new JSONObject(new String(bytes.toByteArray(),java.nio.charset.StandardCharsets.UTF_8));
                result.put("backup",data);result.put("filename",latest.name);
            }catch(Exception ex){try{result.put("error","Nenhum backup geral acessível na pasta .Forja/- Dados/Backups.");}catch(Exception ignored){}}
            evaluate("window.ForjaNativeGeneralRead67 && window.ForjaNativeGeneralRead67("+JSONObject.quote(request)+","+result.toString()+")");
        });
    }
    private void notifyWrite(String token,String message,String error) {
        evaluate("window.ForjaNativeFolderWrite && window.ForjaNativeFolderWrite("+JSONObject.quote(token)+","+JSONObject.quote(message)+","+JSONObject.quote(error)+")");
    }
    private void notifyChange(String error) { evaluate("window.ForjaNativeFolderChanged && window.ForjaNativeFolderChanged("+JSONObject.quote(error)+")"); }
    private void evaluate(String script) { activity.runOnUiThread(() -> { if(!closed) web.evaluateJavascript(script,null); }); }
    void close() { closed=true;artWorker109.shutdownNow();cancel106();scanWorker107.shutdownNow();vnPending102.set(null);rpgPending113.set(null);pendingBackup79=null;pendingBackupRequest79=null;if(pendingLargeBackup90!=null)pendingLargeBackup90.delete();pendingLargeBackup90=null;worker.execute(()->{stopLive109();clearUpload90();clearDownload90();});worker.shutdown(); }

    static final int TRANSLATION_REQUEST117=117;
    /** Translation tools also write when the game is closed. Bind to the same
     * verified vault; a failed external copy must not erase a private edit. */
    private final class TextMirror109 implements TranslationManager117.SaveHook{
        final JSONObject row;final GameVault106 vault;
        final String root;File record;
        TextMirror109(JSONObject data,File folder,boolean restore)throws Exception{
            row=data;GameVault106 resolved=null;String path="";
            try{
                String id=data.getString("gameId");
                String known=activity.getPreferences(0).getString("game."+key(id),"");
                if(!known.matches("[0-9a-f]{64}")||!data.optString("sha106",known).equals(known))throw new IOException("Identidade não confirmada");
                data.put("sha106",known);
                GameVault106 candidate=vault106(data);
                if(!folder.getCanonicalFile().equals(candidate.roots.get("text").getCanonicalFile()))throw new IOException("Catálogo divergente");
                path=dataRoot111().getCanonicalPath();
                if(restore)restoreGameData122(candidate);
                resolved=candidate;
            }catch(Exception unavailable){throw new IOException("Pasta externa da tradução indisponível.",unavailable);}
            vault=resolved;root=path;
        }
        @Override public void begin()throws Exception{
            if(closed||rootFreeze109||activeVault108!=null||((MainActivity)activity).vnSessionActive110())
                throw new IOException("Aguarde o término da operação atual.");
            if(vault==null){backupEvent109(row.optString("gameId"),row.optString("sha106"),backupError109());warn106();return;}
            if(!vault.currentSha.equals(activity.getPreferences(0).getString("game."+key(vault.id),"")))
                throw new IOException("Identidade do jogo mudou. Reabra a tradução.");
            try{
                if(!root.equals(dataRoot111().getCanonicalPath())||!LocalGameDiscovery121.within(dataRoot111(),vault.home))
                    throw new IOException("Raiz mudou");
                record=new VaultPending109(activity.getFilesDir()).record(row,dataRoot111(),vault);
            }catch(Exception unavailable){record=null;backupEvent109(vault.id,vault.currentSha,backupError109());warn106();}
        }
        @Override public void finish(){
            if(vault==null||record==null)return;
            try{
                if(!root.equals(dataRoot111().getCanonicalPath())||
                    !vault.currentSha.equals(activity.getPreferences(0).getString("game."+key(vault.id),""))||
                    !LocalGameDiscovery121.within(dataRoot111(),vault.home))throw new IOException("Raiz mudou");
                JSONObject status=backupLocation109(vault,vault.backup109(vault.snapshot109(null)));
                VaultPending109.finish(record);record=null;warned106=false;
                backupEvent109(vault.id,vault.currentSha,status.put("live",true));
            }catch(Exception unavailable){backupEvent109(vault.id,vault.currentSha,backupError109());warn106();}
        }
    }
    private TextMirror109 translationPendingMirror109;
    private java.io.File translationPending117;
    private boolean translationImport117,translationRpg117;
    private String translationExportMode117=ForjaTranslationStudio.REVIEW;
    private final java.util.concurrent.atomic.AtomicBoolean translationBusy117=new java.util.concurrent.atomic.AtomicBoolean();
    private void translationMessage117(String m){activity.runOnUiThread(()->{if(!closed&&!activity.isFinishing())new android.app.AlertDialog.Builder(activity).setTitle("Tradução").setMessage(m).setPositiveButton("Fechar",null).show();});}
    @JavascriptInterface public void translation117(String json,String action){if(rootFreeze109)return;
        if(closed||json==null||json.length()>64000||!java.util.Arrays.asList("extract","export","missing","prompt","import","manage","toggle","offline").contains(action))return;
        if(!translationBusy117.compareAndSet(false,true)){
            activity.runOnUiThread(()->{if(!closed)android.widget.Toast.makeText(activity,"Aguarde a tradução em andamento.",android.widget.Toast.LENGTH_SHORT).show();});return;
        }
        worker.execute(()->{boolean pending=false;try{
            if(rootFreeze109||activeVault108!=null||retroPending.get()!=null||vnPending102.get()!=null||rpgPending113.get()!=null||((MainActivity)activity).vnSessionActive110())throw new java.io.IOException("Feche o jogo ou conclua a operação atual antes de editar a tradução.");
            JSONObject data=new JSONObject(json);String sys=data.getString("system"),uri=data.getString("uri"),id=data.getString("gameId");
            if(!java.util.Arrays.asList("vn","rpgm").contains(sys)||!id.equals("saf53:"+sys+":"+uri)||id.length()>8192)throw new SecurityException("Identidade inválida");
            boolean rpg="rpgm".equals(sys);
            File textDir=null;
            if(!"prompt".equals(action)){
                GameVault106 textVault;
                if("extract".equals(action)){
                    // A first extraction can precede the first play session.
                    // Verify the source and its identity before creating a vault.
                    ensurePcLaunchBinding109(data,()->closed);
                    textVault=vault106(data);
                }else{
                    // An existing catalog belongs to the verified vault. It
                    // remains exportable after the temporary game copy is gone.
                    if(persistentConfirmed106(data))data.put("identityChange106",true);
                    textVault=existingVault150(data);
                    if(textVault==null)throw new IOException("Use Preparar textos do jogo antes de exportar ou editar.");
                }
                restoreGameData122(textVault);
                if(!"extract".equals(action)&&!textVault.roots.get("text").isDirectory())
                    throw new IOException("Use Preparar textos do jogo antes de exportar ou editar.");
                textDir=textVault.prepareText147();
            }
            final File dir=textDir;
            if("prompt".equals(action)){
                String prompt="Traduza os arquivos deste jogo fictício para PT-BR, seguindo todas as instruções do arquivo INSTRUÇÕES.txt contido no ZIP. Preserve a estrutura, os códigos e o conteúdo narrativo original. Devolva o ZIP traduzido, pronto para importação no Forja. Caso encontre limitações, oriente-me sobre como continuar a tradução.";
                activity.runOnUiThread(()->{android.content.ClipboardManager c=(android.content.ClipboardManager)activity.getSystemService(android.content.Context.CLIPBOARD_SERVICE);if(c!=null)c.setPrimaryClip(android.content.ClipData.newPlainText("Forja",prompt));android.widget.Toast.makeText(activity,"Comando copiado",android.widget.Toast.LENGTH_SHORT).show();});
            }else if("offline".equals(action)){
                TextMirror109 mirror=new TextMirror109(data,dir,true);mirror.begin();
                pending=true;
                activity.runOnUiThread(()->{
                    try{if(closed||activity.isFinishing())throw new IllegalStateException();
                        ForjaTranslationCenter.open(activity,dir,rpg,()->{
                            if(closed){translationBusy117.set(false);return;}
                            try{worker.execute(()->{try{mirror.finish();}finally{translationBusy117.set(false);}});}
                            catch(java.util.concurrent.RejectedExecutionException gone){translationBusy117.set(false);}
                        });
                    }catch(Exception|LinkageError ex){translationBusy117.set(false);translationMessage117("Tradutor offline indisponível. A tradução por ZIP continua disponível.");}
                });
            }
            else if("extract".equals(action)){
                if(!rpg){
                    verifyPcIdentity108(data,()->closed);
                final GameVault106 route=prepareVault108(data.put("extractOnly113",true));
                VnLaunchSource.Plan plan;
                try{plan=prepareVnLaunch(data,route,()->closed);}catch(Exception failure){returned106();throw failure;}
                    pending=true;
                    activity.runOnUiThread(()->{try{
                        ((MainActivity)activity).openVn117(plan,false,"android","{}",null,"",id,"{}","{}",false,false,true);
                    }catch(Exception e){releaseVnWorkspace103(plan.workspace);returned106();translationBusy117.set(false);translationMessage117("Não foi possível iniciar a extração VN.");}});
                    return;
                }
                java.io.File game,workspace=null;
                String token=data.optString("root","");
                if(token.isEmpty()){verifyPcIdentity108(data,()->closed);game=resolvePcFolder113(uri,"RPG Maker");}
                else{
                    java.io.File manifests=internalExtraction82();ZipExtraction.copyRoot(manifests,token);
                    JSONObject owner=readCopyManifest(new java.io.File(manifests,token+".json"));
                    String member=data.getString("member");
                    if(!id.equals(owner.getString("gameId"))||!"rpgm".equals(owner.getString("system"))||!uri.equals(owner.getString("uri"))||!member.equals(owner.getString("member")))throw new SecurityException("Cópia incompatível.");
                    if(data.optLong("archiveSize",-1)!=owner.optLong("archiveSize",-2)||data.optLong("archiveModified",-1)!=owner.optLong("archiveModified",-2))throw new java.io.IOException("Versão da cópia divergente.");
                    java.io.File root=ZipExtraction.copyRoot(manifestRoot82(owner),token);
                    String hash=owner.optString("treeHash83","");
                    if(!hash.matches("[0-9a-f]{64}")||closed)throw new java.io.IOException("Cópia inválida.");
                    game=RpgLaunchSource113.archive(root,member);
                    game=VnWorkspace103.prepare(root,game,hash,()->closed);
                    workspace=game.getParentFile();
                }
                String kind;
                try{
                    kind=RpgLaunchSource113.kind(game);
                    if("modern".equals(kind)){
                        TextMirror109 mirror=new TextMirror109(data,dir,true);mirror.begin();
                        Object count=Class.forName("com.mxlfall.forja.RpgModernTranslations").getMethod("extractGame",java.io.File.class,java.io.File.class).invoke(null,game,dir);
                        mirror.finish();releaseVnWorkspace103(workspace);translationMessage117(count+" textos preparados, sem abrir o jogo.");return;
                    }
                    if(!"classic".equals(kind))throw new java.io.IOException("Motor não disponível.");
                }catch(Exception e){releaseVnWorkspace103(workspace);throw e;}
                final java.io.File chosen=game,cleanup=workspace;final String title=data.getString("name");
                prepareVault108(data.put("extractOnly113",true));
                pending=true;
                activity.runOnUiThread(()->{try{
                    ((MainActivity)activity).openRpg117(chosen,cleanup,"classic",uri,title,null,"{}",false,false,"{}",false,true);
                }catch(Exception e){releaseVnWorkspace103(cleanup);returned106();translationBusy117.set(false);translationMessage117("Não foi possível iniciar a extração RPG Maker.");}});
            }else if("toggle".equals(action)){
                TextMirror109 mirror=new TextMirror109(data,dir,true);
                boolean enabled=ForjaTranslations.enabled(dir);if(!enabled&&ForjaTranslations.patch(dir).length()==0)throw new java.io.IOException("Importe ou edite uma tradução primeiro.");
                mirror.begin();ForjaTranslations.enable(dir,!enabled);mirror.finish();translationMessage117(enabled?"Tradução desativada; textos mantidos.":"Tradução ativada na próxima abertura.");
            }else if("manage".equals(action)){new TranslationManager117(activity,worker,dir,rpg,new TextMirror109(data,dir,true)).open("",0,0);}
            else {
                if("export".equals(action)||"missing".equals(action)){
                    // Use the restored catalog even if the extraction workspace has expired.
                    String mode="missing".equals(action)?ForjaTranslationStudio.MISSING:ForjaTranslationStudio.REVIEW;
                    ForjaTranslations.catalog(dir);
                    final String exportName=TranslationExport147.name(data.optString("name"),System.currentTimeMillis(),UUID.randomUUID().toString().substring(0,8));
                    pending=true;
                    activity.runOnUiThread(()->{
                        if(closed||activity.isFinishing()){translationBusy117.set(false);return;}
                        new android.app.AlertDialog.Builder(activity).setTitle("Exportar ZIP").setItems(new String[]{"Salvar no Forja","Escolher pasta"},(d,n)->{
                            if(n==0)worker.execute(()->{File temp=null;try{
                                File root=dataRoot111();
                                File parent=GameTree106.directory(GameTree106.directory(root,"- Dados"),"Traduções");
                                LocalGameDiscovery121.verifyWritable139(parent);
                                File dest=GameTree106.child(parent,exportName);
                                temp=File.createTempFile(".forja-translation-", ".part",parent);
                                try(FileOutputStream out=new FileOutputStream(temp)){ForjaTranslations.exportZip(dir,out,mode);}
                                if(!root.equals(dataRoot111())||!LocalGameDiscovery121.within(root,dir))throw new IOException("Raiz modificada");
                                GameTree106.publish(temp,dest,false);
                                translationMessage117("ZIP salvo em "+dest.getAbsolutePath());
                            }catch(Exception ex){trace113(sys,"Exportação ZIP",ex);translationMessage117("Não foi possível salvar o ZIP na .Forja. "+(ex.getMessage()==null?"Confira o espaço livre.":ex.getMessage()));}finally{if(temp!=null&&temp.exists())temp.delete();translationBusy117.set(false);}});
                            else {translationExportMode117=mode;openTranslationPicker117(dir,false,rpg,null,exportName);}
                        }).setNegativeButton("Cancelar",(d,w)->translationBusy117.set(false)).setOnCancelListener(d->translationBusy117.set(false)).show();
                    });
                }else{TextMirror109 mirror=new TextMirror109(data,dir,true);pending=true;activity.runOnUiThread(()->openTranslationPicker117(dir,true,rpg,mirror,null));}
            }
        }catch(Exception ex){
            Throwable cause=ex instanceof java.lang.reflect.InvocationTargetException&&ex.getCause()!=null?ex.getCause():ex;
            translationMessage117(cause instanceof IOException&&cause.getMessage()!=null?cause.getMessage():"Não foi possível preparar a tradução ("+cause.getClass().getSimpleName()+").");
        }
        finally{if(!pending)translationBusy117.set(false);}});
    }
    void translationExtractionReturned117(java.io.File dir,boolean classic,long started){
        worker.execute(()->{try{
            if(classic){
                java.io.File raw=ForjaTranslations.file(dir,"rgss-catalog.hex");
                if(!raw.isFile()||raw.lastModified()<started)throw new java.io.IOException("Extração incompleta");
                ForjaTranslations.prepareClassicCatalog(dir);
            }else{
                JSONObject report=new JSONObject(TranslationFiles.read(ForjaTranslations.file(dir,"extract-result.json"),4096));
                if(!report.optBoolean("ok"))throw new java.io.IOException("Extração incompleta");
            }
            int total=ForjaTranslations.catalog(dir).size();
            translationMessage117(total+" textos preparados. Exporte o ZIP ou edite a tradução.");
        }catch(Exception e){translationMessage117("Não foi possível confirmar a extração. A tradução anterior foi preservada. Consulte o diagnóstico.");}
        finally{translationBusy117.set(false);}});
    }
    private void openTranslationPicker117(java.io.File dir,boolean importing,boolean rpg,TextMirror109 mirror,String exportName){
        if(closed||activity.isFinishing()){translationBusy117.set(false);return;}
        translationPending117=dir;translationImport117=importing;translationRpg117=rpg;translationPendingMirror109=mirror;
        try{Intent i=new Intent(importing?Intent.ACTION_OPEN_DOCUMENT:Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(importing?"*/*":"application/zip");if(!importing)i.putExtra(Intent.EXTRA_TITLE,exportName);activity.startActivityForResult(i,TRANSLATION_REQUEST117);}
        catch(RuntimeException e){translationPending117=null;translationPendingMirror109=null;translationBusy117.set(false);translationMessage117("Seletor indisponível.");}
    }
    void translationSelected117(int result,Intent data){
        if(rootFreeze109)return;
        java.io.File dir=translationPending117;boolean importing=translationImport117,rpg=translationRpg117;String mode=translationExportMode117;TextMirror109 mirror=translationPendingMirror109;translationPending117=null;translationPendingMirror109=null;translationExportMode117=ForjaTranslationStudio.REVIEW;
        if(dir==null||result!=Activity.RESULT_OK||data==null||data.getData()==null||!"content".equals(data.getData().getScheme())){translationBusy117.set(false);return;}
        Uri uri=data.getData();
        worker.execute(()->{try{
            if(importing)try(java.io.InputStream in=activity.getContentResolver().openInputStream(uri)){if(in==null)throw new java.io.IOException("ZIP indisponível");if(mirror!=null)mirror.begin();if(rpg)ForjaTranslations.prepareClassicCatalog(dir);String message=ForjaTranslations.importZip(dir,in,rpg).message();if(mirror!=null)mirror.finish();translationMessage117(message);}
            else {
                // Finish the ZIP before touching a provider document and
                // report success only after the provider has closed it.
                File tmp=File.createTempFile("translation-", ".zip",activity.getCacheDir());
                try{
                    try(FileOutputStream out=new FileOutputStream(tmp)){ForjaTranslations.exportZip(dir,out,mode);}
                    try(OutputStream out=activity.getContentResolver().openOutputStream(uri,"wt")){
                        if(out==null)throw new IOException("Destino inválido");
                        Files.copy(tmp.toPath(),out);
                    }
                    translationMessage117("ZIP exportado.");
                }finally{tmp.delete();}
            }
        }catch(Exception e){translationMessage117(e instanceof IOException&&e.getMessage()!=null?e.getMessage():"Não foi possível concluir a operação. Confira o catálogo e o ZIP.");}finally{translationBusy117.set(false);}});
    }

}
