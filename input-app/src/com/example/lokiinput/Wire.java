package com.example.lokiinput;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.UUID;
import java.util.regex.Pattern;

/** Bounded, versioned packets. No Java serialization, network discovery or text logging. */
public final class Wire {
    public static final UUID SERVICE = UUID.fromString("a3d53cb5-448b-48bb-905c-608612f09c51");
    public static final String HELLO_VERSION = "loki-input-2";
    public static final int TEXT=1, KEY=2, HELLO=3, ACK=4, ERROR=5;
    public static final int STATUS=6, TARGET=7, TEXT_TO=8, KEY_TO=9;
    public static final int MAX_CHARS=4096, MAX_FRAME=16416;
    public static final int MAX_TARGET_LABEL=140;
    public static final String TARGET_CHANGED="グラスの入力先が変わりました。表示を確認してから送り直してください。";
    private static final int TOKEN_LENGTH=36;
    private static final Pattern TOKEN=Pattern.compile("[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}");
    private static final int MAGIC=0x4c4b4931;
    public static final class Packet {
        public final int type; public final long id; public final String value;
        public Packet(int type,long id,String value) {this.type=type;this.id=id;this.value=value;}
    }
    public static final class Target {
        public final String token, label;
        private Target(String token, String label){this.token=token;this.label=label;}
    }

    public static String bind(String token,String payload){return token+"\n"+payload;}

    public static Target parseTarget(String value) throws IOException {
        if(value.isEmpty())return null;
        String token=readToken(value);
        String label=value.substring(TOKEN_LENGTH+1);
        if(label.trim().isEmpty() || label.length()>MAX_TARGET_LABEL || label.codePoints().anyMatch(Wire::unsafeLabelCodePoint)){
            throw new IOException("invalid target label");
        }
        return new Target(token,label);
    }

    static boolean unsafeLabelCodePoint(int cp){
        return Character.isISOControl(cp) || Character.getType(cp)==Character.FORMAT || cp==0x2028 || cp==0x2029;
    }

    public static Packet forTarget(Packet command,String currentToken) throws IOException {
        if(command.type!=TEXT_TO && command.type!=KEY_TO)return null;
        validate(command);
        if(!readToken(command.value).equals(currentToken))return null;
        return new Packet(command.type==TEXT_TO?TEXT:KEY, command.id, command.value.substring(TOKEN_LENGTH+1));
    }

    private static String readToken(String value) throws IOException {
        if(value.length()<=TOKEN_LENGTH || value.charAt(TOKEN_LENGTH)!='\n'){
            throw new IOException("invalid target reference");
        }
        String token=value.substring(0,TOKEN_LENGTH);
        if(!TOKEN.matcher(token).matches())throw new IOException("invalid target reference");
        return token;
    }
    public static boolean keyAllowed(String key) {
        return "DEL".equals(key)||"ENTER".equals(key)||"TAB".equals(key)||"LEFT".equals(key)
            ||"RIGHT".equals(key)||"UP".equals(key)||"DOWN".equals(key)||"HIDE".equals(key);
    }
    private static void validate(Packet p) throws IOException {
        if(p.id<1 || p.value==null || p.value.length()>MAX_CHARS+TOKEN_LENGTH+1)throw new IOException("invalid packet");
        if(p.type!=TEXT_TO && p.value.length()>MAX_CHARS)throw new IOException("invalid packet");
        if(p.type==TEXT){if(p.value.isEmpty())throw new IOException("empty text");}
        else if(p.type==KEY){if(!keyAllowed(p.value))throw new IOException("unknown key");}
        else if(p.type==HELLO){if(!HELLO_VERSION.equals(p.value))throw new IOException("version");}
        else if(p.type==STATUS){if(!p.value.isEmpty())throw new IOException("status request must be empty");}
        else if(p.type==TARGET){parseTarget(p.value);}
        else if(p.type==TEXT_TO || p.type==KEY_TO){
            readToken(p.value);
            String value=p.value.substring(TOKEN_LENGTH+1);
            if(value.isEmpty() || (p.type==KEY_TO && !keyAllowed(value)))throw new IOException("invalid input command");
        }
        else if(p.type!=ACK && p.type!=ERROR)throw new IOException("unknown operation");
    }
    public static void write(OutputStream stream,Packet p) throws IOException {
        validate(p);
        ByteBuffer encoded=StandardCharsets.UTF_8.newEncoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).encode(java.nio.CharBuffer.wrap(p.value));
        byte[] bytes=new byte[encoded.remaining()];encoded.get(bytes);
        int size=13+bytes.length;if(size>MAX_FRAME)throw new IOException("frame too large");
        DataOutputStream out=new DataOutputStream(stream);out.writeInt(size);out.writeInt(MAGIC);
        out.writeByte(p.type);out.writeLong(p.id);out.write(bytes);out.flush();
    }
    public static Packet read(InputStream stream) throws IOException {
        DataInputStream in=new DataInputStream(stream);int size=in.readInt();
        if(size<13 || size>MAX_FRAME)throw new IOException("frame size");
        byte[] bytes=new byte[size];in.readFully(bytes);
        DataInputStream body=new DataInputStream(new ByteArrayInputStream(bytes));
        if(body.readInt()!=MAGIC)throw new IOException("version");
        int type=body.readUnsignedByte();long id=body.readLong();
        String value=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes,13,size-13)).toString();
        Packet packet=new Packet(type,id,value);validate(packet);return packet;
    }
    private Wire() {}
}
