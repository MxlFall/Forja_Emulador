package javax.microedition.rms;

import java.io.*;
import java.util.*;

/** Per-suite RMS. Serialize through the isolated service, never accept game paths. */
public final class RecordStore {
    public interface Writer { boolean commit(byte[] bytes); }
    public static final int LIMIT=192*1024;
    private static final Map<String,Data> stores=new LinkedHashMap<>();
    private static Writer sink;
    private static final class Data {
        int next=1,open,revision;
        final Map<Integer,byte[]> map=new LinkedHashMap<>();
    }
    private final String name;
    private Data data;
    private RecordStore(String name,Data data){this.name=name;this.data=data;data.open++;}
    public static void init161(byte[] bytes,Writer writer)throws IOException{
        synchronized(stores){
            stores.clear();sink=writer;
            if(bytes.length==0)return;
            if(bytes.length>LIMIT)throw new IOException("RMS size");
            DataInputStream in=new DataInputStream(new ByteArrayInputStream(bytes));
            if(in.readInt()!=0x524d5301)throw new IOException("RMS version");
            int count=in.readUnsignedShort();
            for(int i=0;i<count;i++){
                String key=in.readUTF();
                Data d=new Data();
                if(key.length()>32||stores.put(key,d)!=null)throw new IOException("RMS name");
                d.next=in.readInt();
                int n=in.readUnsignedShort();
                if(d.next<1)throw new IOException("RMS id");
                for(int j=0;j<n;j++){
                    int id=in.readInt(),len=in.readInt();
                    if(id<1||id>=d.next||len<0||len>in.available()||d.map.containsKey(id))throw new IOException("RMS record");
                    byte[] b=new byte[len];in.readFully(b);d.map.put(id,b);
                }
            }
            if(in.available()!=0)throw new IOException("RMS trailing bytes");
        }
    }
    private static void save() throws RecordStoreException{
        try{
            ByteArrayOutputStream buf=new ByteArrayOutputStream();
            DataOutputStream out=new DataOutputStream(buf);
            out.writeInt(0x524d5301);out.writeShort(stores.size());
            for(Map.Entry<String,Data> item:stores.entrySet()){
                Data d=item.getValue();
                out.writeUTF(item.getKey());out.writeInt(d.next);out.writeShort(d.map.size());
                for(Map.Entry<Integer,byte[]> r:d.map.entrySet()){
                    out.writeInt(r.getKey());out.writeInt(r.getValue().length);out.write(r.getValue());
                }
            }
            if(buf.size()>LIMIT)throw new RecordStoreFullException();
            if(!sink.commit(buf.toByteArray()))throw new RecordStoreException("RMS write failed");
        }catch(IOException e){throw new RecordStoreException(e.getMessage());}
    }
    public static RecordStore openRecordStore(String name,boolean create)throws RecordStoreException{
        synchronized(stores){
            if(name==null||name.isEmpty()||name.length()>32)throw new IllegalArgumentException();
            Data d=stores.get(name);
            if(d==null){
                if(!create)throw new RecordStoreNotFoundException();
                d=new Data();stores.put(name,d);
                try{save();}catch(RecordStoreException e){stores.remove(name);throw e;}
            }
            return new RecordStore(name,d);
        }
    }
    public static void deleteRecordStore(String name)throws RecordStoreException{
        synchronized(stores){
            Data d=stores.get(name);
            if(d==null)throw new RecordStoreNotFoundException();
            if(d.open>0)throw new RecordStoreException("RMS open");
            stores.remove(name);
            try{save();}catch(RecordStoreException e){stores.put(name,d);throw e;}
        }
    }
    public static String[] listRecordStores(){synchronized(stores){return stores.isEmpty()?null:stores.keySet().toArray(new String[0]);}}
    private Data active()throws RecordStoreNotOpenException{if(data==null)throw new RecordStoreNotOpenException();return data;}
    public void closeRecordStore()throws RecordStoreException{synchronized(stores){active().open--;data=null;}}
    public int getNumRecords()throws RecordStoreException{synchronized(stores){return active().map.size();}}
    public int getNextRecordID()throws RecordStoreException{synchronized(stores){return active().next;}}
    public String getName(){return name;}
    public int getSizeAvailable()throws RecordStoreException{
        synchronized(stores){
            active();int left=LIMIT-6;
            for(Data d:stores.values()){left-=104;for(byte[] b:d.map.values())left-=8+b.length;}
            return Math.max(0,left);
        }
    }
    public byte[] getRecord(int id)throws RecordStoreException{
        synchronized(stores){byte[] old=active().map.get(id);if(old==null)throw new InvalidRecordIDException();return old.clone();}
    }
    public int getRecordSize(int id)throws RecordStoreException{return getRecord(id).length;}
    public int getRecord(int id,byte[] target,int offset)throws RecordStoreException{
        byte[] b=getRecord(id);System.arraycopy(b,0,target,offset,b.length);return b.length;
    }
    private static byte[] copy(byte[] b,int off,int n)throws RecordStoreException{
        if(n>LIMIT)throw new RecordStoreFullException();
        byte[] bytes=new byte[n];if(n>0)System.arraycopy(b,off,bytes,0,n);return bytes;
    }
    public int addRecord(byte[] b,int off,int n)throws RecordStoreException{
        synchronized(stores){
            Data d=active();byte[] bytes=copy(b,off,n);
            int id=d.next++;d.map.put(id,bytes);
            try{save();}catch(RecordStoreException e){d.next--;d.map.remove(id);throw e;}
            d.revision++;return id;
        }
    }
    public void setRecord(int id,byte[] b,int off,int n)throws RecordStoreException{change(id,copy(b,off,n));}
    public void deleteRecord(int id)throws RecordStoreException{change(id,null);}
    private void change(int id,byte[] value)throws RecordStoreException{
        synchronized(stores){
            Data d=active();byte[] old=d.map.get(id);
            if(old==null)throw new InvalidRecordIDException();
            if(value==null)d.map.remove(id);else d.map.put(id,value);
            try{save();}catch(RecordStoreException e){d.map.put(id,old);throw e;}
            d.revision++;
        }
    }
    public RecordEnumeration enumerateRecords(RecordFilter filter,RecordComparator order,boolean keep)
            throws RecordStoreNotOpenException {
        synchronized(stores){active();}
        return new RecordEnumeration(){
            private List<Integer> ids;
            private boolean live=keep,dead;
            private int index,revision;
            { rebuild(); }
            private void check(){
                if(dead)throw new IllegalStateException();
                if(live)refresh(false);
            }
            private void refresh(boolean reset){
                Map<Integer,byte[]> values;
                int version;
                synchronized(stores){
                    if(data==null)throw new IllegalStateException();
                    version=data.revision;
                    if(!reset&&revision==version)return;
                    values=new LinkedHashMap<>(data.map);
                }
                Integer last=!reset&&index>0?ids.get(index-1):null;
                List<Integer> fresh=new ArrayList<>();
                for(Map.Entry<Integer,byte[]> row:values.entrySet())
                    if(filter==null||filter.matches(row.getValue().clone()))fresh.add(row.getKey());
                if(order!=null)fresh.sort((a,b)->order.compare(values.get(a).clone(),values.get(b).clone()));
                index=last==null?0:fresh.indexOf(last)+1;
                if(last!=null&&index==0){
                    for(int k=ids.indexOf(last)-1;k>=0;k--){
                        int at=fresh.indexOf(ids.get(k));
                        if(at>=0){index=at+1;break;}
                    }
                }
                revision=version;ids=fresh;
            }
            public synchronized int numRecords(){check();return ids.size();}
            public synchronized boolean hasNextElement(){check();return index<ids.size();}
            public synchronized boolean hasPreviousElement(){check();return index>0;}
            public synchronized int nextRecordId()throws InvalidRecordIDException{
                if(!hasNextElement())throw new InvalidRecordIDException();
                return ids.get(index++);
            }
            public synchronized int previousRecordId()throws InvalidRecordIDException{
                if(!hasPreviousElement())throw new InvalidRecordIDException();
                return ids.get(--index);
            }
            public byte[] nextRecord()throws RecordStoreException{return getRecord(nextRecordId());}
            public byte[] previousRecord()throws RecordStoreException{return getRecord(previousRecordId());}
            public synchronized void reset(){check();index=0;}
            public synchronized void rebuild(){if(dead)throw new IllegalStateException();refresh(true);}
            public synchronized void keepUpdated(boolean value){check();if(value&&!live)rebuild();live=value;}
            public synchronized boolean isKeptUpdated(){check();return live;}
            public synchronized void destroy(){dead=true;ids=null;}
        };
    }
}
