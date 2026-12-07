package com.example.lokiinput;
import java.io.*;
import java.util.Random;

public final class WireTest {
    static int checks;
    static void check(boolean value){checks++;if(!value)throw new AssertionError("check "+checks);}
    static byte[] encode(Wire.Packet p)throws Exception{ByteArrayOutputStream out=new ByteArrayOutputStream();Wire.write(out,p);return out.toByteArray();}
    static void rejects(byte[] bytes)throws Exception{checks++;try{Wire.read(new ByteArrayInputStream(bytes));throw new AssertionError("accepted invalid packet");}catch(IOException expected){}}
    static void rejectsWrite(Wire.Packet packet)throws Exception{checks++;try{encode(packet);throw new AssertionError("accepted invalid command");}catch(IOException expected){}}
    public static void main(String[] args)throws Exception{
        String[] texts={"日本語の入力", "Wi-Fi@example.com", "a\n\t\"\\", "顔😀・𠮷・e\u0301", new String(new char[4096]).replace('\0','あ')};
        for(String text:texts){Wire.Packet p=Wire.read(new ByteArrayInputStream(encode(new Wire.Packet(Wire.TEXT,42,text))));check(p.type==Wire.TEXT&&p.id==42&&p.value.equals(text));}
        for(String key:new String[]{"DEL","ENTER","TAB","LEFT","RIGHT","UP","DOWN","HIDE"})check(Wire.read(new ByteArrayInputStream(encode(new Wire.Packet(Wire.KEY,1,key)))).value.equals(key));
        rejectsWrite(new Wire.Packet(Wire.KEY,1,"HOME"));rejectsWrite(new Wire.Packet(Wire.TEXT,1,""));
        rejectsWrite(new Wire.Packet(Wire.TEXT,0,"x"));rejectsWrite(new Wire.Packet(Wire.TEXT,-1,"x"));
        rejectsWrite(new Wire.Packet(Wire.TEXT,1,new String(new char[4097])));
        rejectsWrite(new Wire.Packet(Wire.TEXT,1,"\ud800"));rejectsWrite(new Wire.Packet(99,1,"x"));
        check(Wire.read(new ByteArrayInputStream(encode(new Wire.Packet(Wire.HELLO,1,Wire.HELLO_VERSION)))).value.equals("loki-input-2"));
        rejectsWrite(new Wire.Packet(Wire.HELLO,1,"loki-input-1"));
        rejectsWrite(new Wire.Packet(Wire.HELLO,1,"loki-input-3"));
        checkTargets();
        for(int length:new int[]{Integer.MIN_VALUE,-1,0,12,Wire.MAX_FRAME+1,Integer.MAX_VALUE}){
            ByteArrayOutputStream out=new ByteArrayOutputStream();new DataOutputStream(out).writeInt(length);rejects(out.toByteArray());
        }
        byte[] valid=encode(new Wire.Packet(Wire.TEXT,1,"日本語😀"));
        for(int end=0;end<valid.length;end++)rejects(java.util.Arrays.copyOf(valid,end));
        byte[] wrong=valid.clone();wrong[4]=0;rejects(wrong);
        wrong=encode(new Wire.Packet(Wire.TEXT,1,"A"));wrong[wrong.length-1]=(byte)0xff;rejects(wrong);
        ByteArrayOutputStream stream=new ByteArrayOutputStream();Wire.write(stream,new Wire.Packet(Wire.TEXT,1,"一"));Wire.write(stream,new Wire.Packet(Wire.TEXT,2,"二"));
        ByteArrayInputStream in=new ByteArrayInputStream(stream.toByteArray());check(Wire.read(in).value.equals("一"));check(Wire.read(in).value.equals("二"));check(in.available()==0);
        Random random=new Random(61121);for(int i=0;i<2000;i++){byte[] fuzz=new byte[random.nextInt(80)];random.nextBytes(fuzz);rejects(fuzz);}
        System.out.println("PASS Wire: "+checks+" checks (Unicode, bounds, target binding, malformed/truncated frames, command allowlist, fuzz)");
    }

    private static void checkTargets() throws Exception {
        String token = "11000000-0000-4000-8000-000000000001";
        String anotherEditor = "22000000-0000-4000-8000-000000000002";
        String label = "ロキ入力（パスワード欄）";
        Wire.Packet status = Wire.read(new ByteArrayInputStream(encode(new Wire.Packet(Wire.STATUS, 2, ""))));
        check(status.type == Wire.STATUS && status.id == 2 && status.value.isEmpty());
        rejectsWrite(new Wire.Packet(Wire.STATUS, 2, "unrelated payload"));
        rejectsWrite(new Wire.Packet(Wire.STATUS, 0, ""));

        Wire.Packet unavailable = Wire.read(new ByteArrayInputStream(encode(new Wire.Packet(Wire.TARGET, 2, ""))));
        check(unavailable.type == Wire.TARGET && Wire.parseTarget(unavailable.value) == null);
        Wire.Packet destination = Wire.read(new ByteArrayInputStream(encode(new Wire.Packet(Wire.TARGET, 3, Wire.bind(token, label)))));
        Wire.Target target = Wire.parseTarget(destination.value);
        check(destination.id == 3 && token.equals(target.token) && label.equals(target.label));
        rejectsWrite(new Wire.Packet(Wire.TARGET, 3, token));
        rejectsWrite(new Wire.Packet(Wire.TARGET, 3, Wire.bind("invalid", label)));
        rejectsWrite(new Wire.Packet(Wire.TARGET, 3, Wire.bind(token, "")));
        rejectsWrite(new Wire.Packet(Wire.TARGET, 3, Wire.bind(token, "app\nextra line")));
        String labelAtLimit = new String(new char[Wire.MAX_TARGET_LABEL]).replace('\0', '界');
        check(Wire.parseTarget(Wire.bind(token, labelAtLimit)).label.equals(labelAtLimit));
        rejectsWrite(new Wire.Packet(Wire.TARGET, 3, Wire.bind(token, labelAtLimit + "X")));

        // Changing either the app or the editor within one app yields a different token.
        String text = "日本語😀\n住所の仮入力";
        Wire.Packet boundText = Wire.read(new ByteArrayInputStream(encode(new Wire.Packet(Wire.TEXT_TO, 4, Wire.bind(token, text)))));
        Wire.Packet matched = Wire.forTarget(boundText, token);
        check(matched != null && matched.type == Wire.TEXT && matched.id == 4 && matched.value.equals(text));
        check(Wire.forTarget(boundText, anotherEditor) == null);
        check(Wire.forTarget(boundText, null) == null);
        Wire.Packet boundKey = Wire.read(new ByteArrayInputStream(encode(new Wire.Packet(Wire.KEY_TO, 5, Wire.bind(token, "ENTER")))));
        matched = Wire.forTarget(boundKey, token);
        check(matched != null && matched.type == Wire.KEY && matched.id == 5 && matched.value.equals("ENTER"));
        check(Wire.forTarget(boundKey, anotherEditor) == null);
        check(Wire.forTarget(boundKey, null) == null);
        rejectsWrite(new Wire.Packet(Wire.TEXT_TO, 6, Wire.bind(token, "")));
        rejectsWrite(new Wire.Packet(Wire.KEY_TO, 6, Wire.bind(token, "HOME")));
        rejectsWrite(new Wire.Packet(Wire.KEY_TO, 6, Wire.bind("invalid", "TAB")));
        String longestText = new String(new char[Wire.MAX_CHARS]).replace('\0', 'あ');
        Wire.Packet max = Wire.read(new ByteArrayInputStream(encode(new Wire.Packet(Wire.TEXT_TO, 6, Wire.bind(token, longestText)))));
        check(Wire.forTarget(max, token).value.equals(longestText));
        rejectsWrite(new Wire.Packet(Wire.TEXT_TO, 6, Wire.bind(token, longestText + "x")));
    }
}
