/** Offline protocol feasibility only. No Android/Bluetooth calls and no device writes.
 * Packet facts: Anezium/R08-Access-Bridge plans/001-qring-ring-battery-and-sleep.md
 * Implementation written independently from the published packet description.
 */
public final class R08Protocol {
 public static byte[] battery(){return frame(0x03);}
 public static byte[] touchSettings(){return frame(0x3b,1,0);}
 public static byte[] gestureSettings(){return frame(0x3b,1,1);}
 public static byte[] touchMode(int appType,int sleepMinutes){return frame(0x3b,2,0,appType,sleepMinutes);}
 static byte[] frame(int command,int... payload){
  if(command<0||command>255||payload==null||payload.length>14)throw new IllegalArgumentException("packet bounds");
  byte[] data=new byte[16];data[0]=(byte)command;int sum=command;
  for(int i=0;i<payload.length;i++){if(payload[i]<0||payload[i]>255)throw new IllegalArgumentException("byte bounds");data[i+1]=(byte)payload[i];sum+=payload[i];}
  data[15]=(byte)(sum&255);return data;
 }
 public static boolean valid(byte[] data){if(data==null||data.length!=16)return false;int sum=0;for(int i=0;i<15;i++)sum+=data[i]&255;return (sum&255)==(data[15]&255);}
 private R08Protocol(){}
}
