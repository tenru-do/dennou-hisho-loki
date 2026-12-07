import java.util.*;
public class R08ProtocolChecks {
 static int n;static void ok(boolean value){n++;if(!value)throw new AssertionError("R08 packet check "+n);}
 public static void main(String[] args){
 byte[] battery=R08Protocol.battery();ok(battery.length==16&&battery[0]==3&&battery[15]==3);ok(R08Protocol.valid(battery));
 byte[] read=R08Protocol.touchSettings();ok(read[0]==0x3b&&read[1]==1&&read[2]==0&&(read[15]&255)==0x3c);ok(R08Protocol.valid(read));
 byte[] mode=R08Protocol.touchMode(1,5);ok(mode[1]==2&&mode[2]==0&&mode[3]==1&&mode[4]==5&&(mode[15]&255)==0x43);ok(R08Protocol.valid(mode));ok(R08Protocol.valid(R08Protocol.gestureSettings()));
 for(int i=0;i<16;i++){byte[] bad=mode.clone();bad[i]^=1;ok(!R08Protocol.valid(bad));}
 ok(!R08Protocol.valid(null));ok(!R08Protocol.valid(new byte[15]));
 boolean rejected=false;try{R08Protocol.touchMode(-1,5);}catch(IllegalArgumentException e){rejected=true;}ok(rejected);
 rejected=false;try{R08Protocol.touchMode(1,256);}catch(IllegalArgumentException e){rejected=true;}ok(rejected);
 System.out.println("PASS "+n+" offline R08 protocol checks; no device access");
 }
}
