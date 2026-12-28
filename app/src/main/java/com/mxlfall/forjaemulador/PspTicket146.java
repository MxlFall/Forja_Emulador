package com.mxlfall.forjaemulador;

import java.io.*;
import java.util.UUID;

/** Single-process lease transferred from the authorized launcher to the
 * non-exported PSP activity. A raw Intent never grants filesystem access. */
final class PspTicket146 implements AutoCloseable {
    private static PspTicket146 active;
    final String token=UUID.randomUUID().toString();
    final PspLaunch140 launch;
    final PspStorage140 storage;
    final File capture;
    private boolean claimed;
    private PspTicket146(PspLaunch140 launch,PspStorage140 storage,File capture){this.launch=launch;this.storage=storage;this.capture=capture;}
    static synchronized PspTicket146 issue(PspLaunch140 launch,PspStorage140 storage,File capture)throws IOException{
        if(active!=null)throw new IOException("Já existe uma sessão PSP");
        launch.recheck();return active=new PspTicket146(launch,storage,capture);
    }
    static synchronized PspTicket146 claim(String token)throws IOException{
        if(active==null||active.claimed||!active.token.equals(token))throw new IOException("Sessão PSP inválida");
        active.launch.recheck();active.claimed=true;return active;
    }
    static synchronized boolean active(){return active!=null;}
    @Override public void close()throws IOException{
        synchronized(PspTicket146.class){if(active!=this)return;try{launch.close();}finally{active=null;}}
    }
}
