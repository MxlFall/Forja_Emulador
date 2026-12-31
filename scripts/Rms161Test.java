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
        System.out.println("PASS RMS reopen, overwrite, deletion, failed write rollback, truncation");
    }
}
