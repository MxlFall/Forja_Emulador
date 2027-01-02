import java.util.*;
import javax.microedition.rms.*;
public class Rms161Test {
    public static void main(String[] args)throws Exception{
        byte[][] disk={new byte[0]};
        RecordStore.Writer write=b->{disk[0]=b;return true;};
        RecordStore.init161(disk[0],write);
        RecordStore s=RecordStore.openRecordStore("save",true);
        int first=s.addRecord(new byte[]{42},0,1);
        s.setRecord(first,new byte[]{21},0,1);
        s.deleteRecord(s.addRecord(new byte[]{1},0,1));s.closeRecordStore();
        RecordStore.init161(disk[0],b->false);
        s=RecordStore.openRecordStore("save",false);
        try{s.setRecord(first,new byte[]{4},0,1);throw new AssertionError();}catch(RecordStoreException ok){}
        if(s.getNumRecords()!=1||s.getRecord(1)[0]!=21||s.getNextRecordID()!=3)throw new AssertionError();
        try{RecordStore.init161(Arrays.copyOf(disk[0],disk[0].length-1),write);throw new AssertionError();}catch(java.io.IOException ok){}
        RecordStore.init161(disk[0],write);
        s=RecordStore.openRecordStore("save",false);
        RecordEnumeration snapshot=s.enumerateRecords(null,null,false);
        RecordEnumeration live=s.enumerateRecords(v->{boolean ok=v[0]>2;v[0]=0;return ok;},
                (a,b)->Byte.compare(a[0],b[0]),true);
        int small=s.addRecord(new byte[]{5},0,1);
        s.addRecord(new byte[]{1},0,1);
        if(snapshot.numRecords()!=1||live.numRecords()!=2||live.nextRecordId()!=small)throw new AssertionError();
        s.deleteRecord(small);
        if(live.numRecords()!=1||live.nextRecord()[0]!=21||live.hasNextElement())throw new AssertionError();
        if(!live.hasPreviousElement()||live.previousRecordId()!=first)throw new AssertionError();
        snapshot.keepUpdated(true);
        if(!snapshot.isKeptUpdated()||snapshot.numRecords()!=2)throw new AssertionError();
        s.setRecord(first,new byte[]{2},0,1);
        if(live.numRecords()!=0||s.getRecord(first)[0]!=2)throw new AssertionError();
        snapshot.destroy();
        try{snapshot.reset();throw new AssertionError();}catch(IllegalStateException ok){}
        live.destroy();s.closeRecordStore();
        System.out.println("PASS RMS live enumeration, snapshots, filters, sorting");
        System.out.println("PASS RMS reopen, overwrite, deletion, failed write rollback, truncation");
    }
}
