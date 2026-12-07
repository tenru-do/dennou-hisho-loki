package com.example.lokiinput;

import android.app.KeyguardManager;
import android.bluetooth.*;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.inputmethodservice.InputMethodService;
import android.os.*;
import android.graphics.Color;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.io.*;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class RemoteIme extends InputMethodService {
    enum ReceiverState {
        INACTIVE("まだ開始されていません。グラスで入力欄を開いてください"),
        STARTING("開始中"),
        WAITING("スマホからの接続待ち"),
        CONNECTED("スマホ接続中"),
        OTHER_PHONE("許可されていないスマホとの接続を拒否しました"),
        FAILED("受信を開始できません。グラスで入力欄を開き直してください");

        final String label;
        ReceiverState(String label){this.label=label;}
    }

    static volatile RemoteIme current;
    private final Handler main=new Handler(Looper.getMainLooper());
    private boolean inputActive;
    private String editorToken;
    private String editorDescription="";
    private Receiver receiver;
    private ReceiverState receiverState=ReceiverState.INACTIVE;
    private TextView status;
    private LinearLayout keyboard;
    private boolean symbols,upper,extraSymbols;
    private String message="スマホからの入力待ち";

    @Override public void onCreate(){super.onCreate();current=this;refreshReceiver();}
    @Override public void onDestroy(){current=null;if(receiver!=null)receiver.close();super.onDestroy();}
    @Override public void onStartInput(EditorInfo info,boolean restarting){
        super.onStartInput(info,restarting);
        inputActive=info!=null && info.inputType!=InputType.TYPE_NULL;
        editorToken=inputActive?UUID.randomUUID().toString():null;
        editorDescription=inputActive?describeEditor(info):"";
        refreshReceiver();
    }
    @Override public void onFinishInput(){inputActive=false;editorToken=null;editorDescription="";super.onFinishInput();}
    @Override public boolean onEvaluateFullscreenMode(){return false;}
    @Override public boolean onEvaluateInputViewShown(){return true;}
    static void refresh(){RemoteIme ime=current;if(ime!=null)ime.main.post(()->{if(ime.receiver!=null){ime.receiver.close();ime.receiver=null;}ime.refreshReceiver();});}
    static ReceiverState currentReceiverState(){
        RemoteIme ime=current;
        return ime==null?ReceiverState.INACTIVE:ime.receiverState;
    }
    private void refreshReceiver(){
        if(receiver!=null)return;
        receiverState=ReceiverState.INACTIVE;
        if(!ConnectionChecks.userUnlocked(this)){
            showStatus("グラスのロックを解除してください");
            return;
        }
        String trusted=getSharedPreferences("input",MODE_PRIVATE).getString("trusted","");
        if(trusted.isEmpty()){showStatus("グラスの「ロキ入力」で受信するスマホを選択");return;}
        ConnectionChecks.BluetoothStatus bluetooth=ConnectionChecks.bluetooth(this);
        if(bluetooth.state!=ConnectionChecks.BluetoothState.READY){showStatus(bluetooth.state.nextStep());return;}
        if(!bluetooth.hasPairedAddress(trusted)){
            showStatus("設定済みのスマホが見つかりません。Bluetoothでペアリングしてください");
            return;
        }
        setReceiverState(ReceiverState.STARTING);
        receiver=new Receiver(bluetooth.adapter,trusted);
        new Thread(receiver,"LokiInputReceiver").start();
    }
    private void showStatus(String text){message=text;if(status!=null)status.setText(text);}
    private void setReceiverState(ReceiverState state){
        receiverState=state;
        showStatus(state.label);
    }
    private void report(Receiver source,ReceiverState state){
        main.post(()->{if(receiver==source)setReceiverState(state);});
    }
    @Override public View onCreateInputView(){
        keyboard=new LinearLayout(this);keyboard.setOrientation(LinearLayout.VERTICAL);
        keyboard.setPadding(3,3,3,3);keyboard.setBackgroundColor(Color.rgb(18,35,46));
        status=new TextView(this);status.setTextColor(Color.WHITE);status.setTextSize(12);status.setText(message);
        keyboard.addView(status);renderKeys();return keyboard;
    }
    private void renderKeys(){
        while(keyboard.getChildCount()>1)keyboard.removeViewAt(1);
        String[] rows=LocalKeys.rows(symbols,upper,extraSymbols);
        for(String row:rows){LinearLayout line=line();for(int i=0;i<row.length();i++){String value=row.substring(i,i+1);add(line,value,()->local(Wire.TEXT,value));}}
        LinearLayout controls=line();add(controls,symbols?"ABC":"123",()->{symbols=!symbols;extraSymbols=false;renderKeys();});
        add(controls,symbols?(extraSymbols?"記号1":"記号2"):(upper?"abc":"ABC"),()->{if(symbols)extraSymbols=!extraSymbols;else upper=!upper;renderKeys();});
        add(controls,"空白",()->local(Wire.TEXT," "));add(controls,"⌫",()->local(Wire.KEY,"DEL"));add(controls,"確定",()->local(Wire.KEY,"ENTER"));
        LinearLayout navigation=line();add(navigation,"←",()->local(Wire.KEY,"LEFT"));add(navigation,"→",()->local(Wire.KEY,"RIGHT"));
        add(navigation,"Tab",()->local(Wire.KEY,"TAB"));
        add(navigation,"切替",()->((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker());
        add(navigation,"閉じる",()->requestHideSelf(0));
    }
    private LinearLayout line(){LinearLayout line=new LinearLayout(this);keyboard.addView(line);return line;}
    private void add(LinearLayout row,String label,Runnable action){
        Button button=new Button(this);button.setText(label);button.setTextSize(13);button.setAllCaps(false);
        button.setPadding(0,0,0,0);button.setMinWidth(0);button.setMinimumWidth(0);button.setMinHeight(0);button.setMinimumHeight(0);
        row.addView(button,new LinearLayout.LayoutParams(0,dp(34),1));button.setOnClickListener(v->action.run());
    }
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private void local(int type,String value){
        boolean accepted=inputActive && InputActions.apply(getCurrentInputConnection(),getCurrentInputEditorInfo(),new Wire.Packet(type,1,value));
        if(!accepted)showStatus("入力欄を選択してください");
    }

    private String describeEditor(EditorInfo info) {
        String packageName=info.packageName;
        String name=packageName==null?"名前を取得できないアプリ":packageName;
        if(packageName!=null){
            PackageManager packages=getPackageManager();
            try {
                ApplicationInfo app=packages.getApplicationInfo(packageName,0);
                CharSequence label=packages.getApplicationLabel(app);
                if(label!=null && label.length()>0)name=label.toString();
            } catch(PackageManager.NameNotFoundException|SecurityException ignored) {
                // Android can limit label lookup. Keep the verified package name.
            }
        }
        if("com.android.captiveportallogin".equals(packageName)
            ||"com.google.android.captiveportallogin".equals(packageName)
            ||"com.android.hotspot2.osulogin".equals(packageName))name="Wi-Fi認証";
        int type=info.inputType & InputType.TYPE_MASK_CLASS;
        int variation=info.inputType & InputType.TYPE_MASK_VARIATION;
        boolean password=(type==InputType.TYPE_CLASS_TEXT &&
            (variation==InputType.TYPE_TEXT_VARIATION_PASSWORD ||
             variation==InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
             variation==InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD))
            ||(type==InputType.TYPE_CLASS_NUMBER && variation==InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        String suffix=password?" ／ パスワード欄":" ／ 入力欄";
        int limit=Wire.MAX_TARGET_LABEL-suffix.length();
        StringBuilder clean=new StringBuilder();
        for(int offset=0;offset<name.length() && clean.length()<limit;){
            int cp=name.codePointAt(offset);
            offset+=Character.charCount(cp);
            if(Wire.unsafeLabelCodePoint(cp))cp=' ';
            if(clean.length()+Character.charCount(cp)>limit)break;
            clean.appendCodePoint(cp);
        }
        String label=clean.toString().trim();
        return (label.isEmpty()?"名前を取得できないアプリ":label)+suffix;
    }

    private boolean editorAvailable(){
        if(!inputActive || editorToken==null || getCurrentInputConnection()==null)return false;
        PowerManager power=getSystemService(PowerManager.class);
        KeyguardManager keyguard=getSystemService(KeyguardManager.class);
        return (power==null || power.isInteractive()) && (keyguard==null || !keyguard.isDeviceLocked());
    }

    private Wire.Packet respond(Wire.Packet request) throws IOException {
        boolean available=editorAvailable();
        if(request.type==Wire.STATUS){
            String target=available?Wire.bind(editorToken,editorDescription):"";
            return new Wire.Packet(Wire.TARGET,request.id,target);
        }
        Wire.Packet action=Wire.forTarget(request,available?editorToken:null);
        if(action==null)return new Wire.Packet(Wire.ERROR,request.id,Wire.TARGET_CHANGED);
        boolean success;
        if(action.type==Wire.KEY && "HIDE".equals(action.value)){
            requestHideSelf(0);
            success=true;
        }else{
            success=InputActions.apply(getCurrentInputConnection(),getCurrentInputEditorInfo(),action);
        }
        return new Wire.Packet(success?Wire.ACK:Wire.ERROR,request.id,success?
            "入力欄が受け付けました":"入力できません。グラスの入力欄とキーボードを確認してください");
    }
    private final class Receiver implements Runnable {
        private final BluetoothAdapter adapter;
        private final String trusted;
        private volatile boolean closed;
        private BluetoothServerSocket server;
        private BluetoothSocket client;
        Receiver(BluetoothAdapter adapter,String trusted){this.adapter=adapter;this.trusted=trusted;}
        synchronized void close(){closed=true;closeQuietly(client);closeQuietly(server);}
        private synchronized boolean installServer(BluetoothServerSocket value){if(closed){closeQuietly(value);return false;}server=value;return true;}
        private synchronized boolean installClient(BluetoothSocket value){if(closed){closeQuietly(value);return false;}client=value;return true;}
        private synchronized void closeClient(BluetoothSocket value){closeQuietly(value);if(client==value)client=null;}
        @Override public void run(){
            try {
                BluetoothServerSocket listening=adapter.listenUsingRfcommWithServiceRecord("Loki Input",Wire.SERVICE);
                if(!installServer(listening))return;
                report(this,ReceiverState.WAITING);
                while(!closed){
                    BluetoothSocket socket=listening.accept();
                    if(!installClient(socket))break;
                    ReceiverState next=ReceiverState.WAITING;
                    try {
                        BluetoothDevice peer=socket.getRemoteDevice();
                        if(peer.getBondState()!=BluetoothDevice.BOND_BONDED || !trusted.equals(peer.getAddress())){
                            next=ReceiverState.OTHER_PHONE;
                            continue;
                        }
                        InputStream in=socket.getInputStream();OutputStream out=socket.getOutputStream();
                        Runnable handshakeTimeout=()->closeClient(socket);main.postDelayed(handshakeTimeout,10000);
                        Wire.Packet hello;
                        try{hello=Wire.read(in);}finally{main.removeCallbacks(handshakeTimeout);}
                        if(hello.type!=Wire.HELLO)throw new IOException("handshake");
                        Wire.write(out,new Wire.Packet(Wire.ACK,hello.id,"接続済み。グラスの入力欄を選択してください"));
                        report(this,ReceiverState.CONNECTED);long lastId=hello.id;
                        while(!closed){
                            Wire.Packet command=Wire.read(in);
                            if(command.id<=lastId || (command.type!=Wire.STATUS && command.type!=Wire.TEXT_TO && command.type!=Wire.KEY_TO)){
                                throw new IOException("unexpected request");
                            }
                            lastId=command.id;
                            AtomicBoolean waiting=new AtomicBoolean(true);
                            CountDownLatch done=new CountDownLatch(1);
                            Wire.Packet[] reply={null};
                            main.post(()->{
                                if(!waiting.compareAndSet(true,false)){done.countDown();return;}
                                try {
                                    if(!closed)reply[0]=respond(command);
                                }catch(IOException|RuntimeException ignored){
                                    reply[0]=new Wire.Packet(Wire.ERROR,command.id,"グラスで入力先を確認できませんでした");
                                }finally{done.countDown();}
                            });
                            if(!done.await(3,TimeUnit.SECONDS)){waiting.set(false);throw new IOException("input timeout");}
                            if(reply[0]==null)throw new IOException("receiver closed");
                            Wire.write(out,reply[0]);
                        }
                    }catch(IOException|InterruptedException|SecurityException ignored){/* Never log text or credential data. */}
                    finally{closeClient(socket);if(!closed)report(this,next);}
                }
            }catch(IOException|SecurityException ignored){if(!closed)report(this,ReceiverState.FAILED);}
            finally{close();main.post(()->{if(receiver==this)receiver=null;});}
        }
    }
    private static void closeQuietly(Closeable value){if(value!=null)try{value.close();}catch(IOException ignored){}}
}
