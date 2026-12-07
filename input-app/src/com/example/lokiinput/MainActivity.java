package com.example.lokiinput;

import android.Manifest;
import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.method.PasswordTransformationMethod;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public final class MainActivity extends Activity {
    private enum ConnectionIssue {
        NONE("", ""),
        TIMEOUT("グラスからの応答が時間切れになりました", "グラスで「接続診断」を開き、受信の準備を確認してください。"),
        LINK("グラスへのBluetooth接続を開始できませんでした", "グラスが近くで起動していることを確認し、グラスでも「接続診断」を開いてください。"),
        REPLY("Bluetooth接続後、ロキ入力の応答を確認できませんでした", "両端末のロキ入力の版と、グラスで受信を許可したスマホを確認してください。"),
        LOST("グラスとの接続が切れました", "グラスの状態を確認し、「接続」を押してください。"),
        INPUT_REPLY("直前の送信結果を確認できません", "グラスで入力結果を確認してから操作してください。"),
        TARGET_CHANGED("直前の送信は入力先が変わったため保留しました", "スマホに表示された入力先を確認してから送り直してください。");

        final String summary, guidance;
        ConnectionIssue(String summary,String guidance){this.summary=summary;this.guidance=guidance;}
    }

    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final ArrayList<BluetoothDevice> devices=new ArrayList<>();
    private final ArrayList<Button> commandButtons=new ArrayList<>();
    private Spinner deviceList;
    private TextView state, targetView;
    private EditText draft;
    private Button connect;
    private boolean receiverMode,busy,connected,destroyed;
    private volatile BluetoothSocket socket;
    private long sequence;
    private volatile long connectionGeneration;
    private final PasswordDraftTarget draftTarget=new PasswordDraftTarget();
    private AlertDialog passwordConfirmation;
    private Wire.Target target;
    private boolean checkingTarget,targetKnown;
    private ConnectionIssue connectionIssue=ConnectionIssue.NONE;
    private final Runnable targetPoll=this::checkTarget;

    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        receiverMode="glasses".equalsIgnoreCase(Build.DEVICE)||Build.MODEL.toLowerCase(Locale.ROOT).contains("glasses")
            ||"receiver".equals(getIntent().getStringExtra("mode"));
        render();
    }
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private void render(){
        commandButtons.clear();
        draftTarget.reset();
        connect=null;draft=null;targetView=null;
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(18),dp(12),dp(18),dp(18));
        root.setBackgroundColor(Color.rgb(244,248,250));
        root.setOnApplyWindowInsetsListener((view,insets)->{view.setPadding(dp(18)+insets.getSystemWindowInsetLeft(),dp(12)+insets.getSystemWindowInsetTop(),dp(18)+insets.getSystemWindowInsetRight(),dp(18)+insets.getSystemWindowInsetBottom());return insets;});
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.addView(root);setContentView(scroll);
        TextView title=label(root,"ロキ入力",25);title.setTextColor(Color.rgb(18,61,80));
        label(root,receiverMode?"グラスで受け取る":"スマホからグラスへ",18);
        label(root,receiverMode?"受信を許可するスマホを選び、ロキ入力をキーボードに設定してください。":"Bluetoothで直接送信します。Wi-Fi・Gemini APIは使いません。",14);
        if(receiverMode){
            LinearLayout shortcuts=row(root);
            splitButton(shortcuts,"Wi-Fi接続の補助",()->open(new Intent(this,WifiHelpActivity.class)));
            splitButton(shortcuts,"接続診断",this::showConnectionDiagnosis);
        }
        state=label(root,"接続する端末を選択してください",14);
        state.setLines(3);
        deviceList=new Spinner(this);root.addView(deviceList);
        button(root,"端末一覧を更新",()->loadDevices(true));
        if(receiverMode){
            button(root,"このスマホからの入力を許可",()->{
                BluetoothDevice device=selected();if(device==null)return;
                getSharedPreferences("input",MODE_PRIVATE).edit().putString("trusted",device.getAddress()).apply();
                RemoteIme.refresh();
                state.setText("受信するスマホを保存しました。キーボードの状態は「接続診断」で確認できます。");
            });
            button(root,"① キーボードを有効にする",()->open(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
            button(root,"② ロキ入力に切り替える",this::showKeyboardPicker);
            button(root,"入力を練習する",()->open(new Intent(this,InputTestActivity.class)));
            button(root,"スマホからの受信を停止",()->{getSharedPreferences("input",MODE_PRIVATE).edit().remove("trusted").apply();RemoteIme.refresh();state.setText("スマホからの受信を停止しました");});
            label(root,"グラスだけでも英数字を入力できます。日本語はスマホで変換してから送信します。「切替」で元のキーボードに戻せます。",13);
        }else{
            LinearLayout shortcuts=row(root);
            connect=splitButton(shortcuts,"接続",()->{
                if(connected||busy){
                    disconnect();
                    connectionIssue=ConnectionIssue.NONE;
                    state.setText("切断しました");
                }else connectDevice();
            });
            splitButton(shortcuts,"接続診断",this::showConnectionDiagnosis);
            targetView=label(root,"",15);
            targetView.setLines(2);
            targetView.setEllipsize(TextUtils.TruncateAt.END);
            showTarget("グラスに未接続");
            draft=new EditText(this);draft.setHint("ここに入力してから送信");draft.setContentDescription("送信用テキスト");draft.setTextSize(19);draft.setMinLines(2);draft.setMaxLines(4);
            draft.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            draft.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
            draft.setFilters(new InputFilter[]{new InputFilter.LengthFilter(Wire.MAX_CHARS)});draft.setSaveEnabled(false);root.addView(draft);
            draft.addTextChangedListener(new TextWatcher(){
                @Override public void beforeTextChanged(CharSequence text,int start,int count,int after){}
                @Override public void onTextChanged(CharSequence text,int start,int before,int count){
                    draftTarget.textChanged(text.length()>0,targetToken());
                }
                @Override public void afterTextChanged(Editable text){}
            });
            CheckBox password=new CheckBox(this);password.setText("入力を隠す（パスワード用）");root.addView(password);
            password.setOnCheckedChangeListener((view,checked)->{
                draftTarget.setPasswordMode(checked);
                draft.setInputType(checked?InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD
                    :InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
                draft.setTransformationMethod(checked?PasswordTransformationMethod.getInstance():null);
                draft.setSelection(draft.length());
            });
            commandButtons.add(button(root,"文字を送る",this::sendTextDraft));
            LinearLayout keys=row(root);key(keys,"⌫ 削除","DEL");key(keys,"Tab","TAB");key(keys,"Enter／決定","ENTER");
            keys=row(root);key(keys,"←","LEFT");key(keys,"↑","UP");key(keys,"↓","DOWN");key(keys,"→","RIGHT");
            commandButtons.add(button(root,"グラスのキーボードを閉じる",()->send(Wire.KEY,"HIDE")));
            label(root,"先にグラスの入力欄を選択してください。文字の送信だけではフォームを確定しません。Enter／決定は画面によってログインや送信を実行します。",13);
            label(root,"入力内容はこのアプリでは保存しません。送信が確認できると入力欄を空にします。スマホを離れると接続を終了します。",13);
        }
        button(root,"Bluetooth設定",()->open(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        button(root,receiverMode?"スマホの送信画面に切替":"グラスの受信設定に切替",()->{
            disconnect();
            connectionIssue=ConnectionIssue.NONE;
            receiverMode=!receiverMode;
            render();
        });
        loadDevices(false);updateButtons();
    }
    private TextView label(LinearLayout root,String text,int size){TextView view=new TextView(this);view.setText(text);view.setTextSize(size);view.setTextColor(Color.rgb(35,53,65));view.setPadding(0,dp(5),0,dp(6));root.addView(view);return view;}
    private Button button(LinearLayout root,String text,Runnable action){Button view=new Button(this);view.setText(text);view.setAllCaps(false);view.setOnClickListener(v->action.run());root.addView(view);return view;}
    private LinearLayout row(LinearLayout root){LinearLayout row=new LinearLayout(this);root.addView(row);return row;}
    private Button splitButton(LinearLayout row,String text,Runnable action){
        Button view=button(row,text,action);
        view.setMinWidth(0);
        view.setMinimumWidth(0);
        view.setPadding(dp(2),0,dp(2),0);
        view.setLayoutParams(new LinearLayout.LayoutParams(0,dp(48),1));
        return view;
    }
    private void key(LinearLayout root,String label,String key){Button view=button(root,label,()->send(Wire.KEY,key));view.setPadding(0,0,0,0);view.setMinWidth(0);view.setMinimumWidth(0);view.setLayoutParams(new LinearLayout.LayoutParams(0,dp(48),1));commandButtons.add(view);}
    private void open(Intent intent){
        try{startActivity(intent);}
        catch(ActivityNotFoundException|SecurityException e){state.setText("この端末では設定画面を開けません");}
    }
    private void showKeyboardPicker(){
        InputMethodManager keyboards=getSystemService(InputMethodManager.class);
        if(keyboards!=null)keyboards.showInputMethodPicker();
    }
    private void loadDevices(boolean ask){
        if(connected || busy)return;
        BluetoothDevice current=selectedDevice();
        String saved=savedAddress();
        String preferred=current==null?saved:current.getAddress();
        ConnectionChecks.BluetoothStatus bluetooth=ConnectionChecks.bluetooth(this);
        devices.clear();
        ArrayList<String> labels=new ArrayList<>();
        labels.add(receiverMode?"受信するスマホを選択":"接続するグラスを選択");
        if(bluetooth.state==ConnectionChecks.BluetoothState.READY){
            devices.addAll(bluetooth.paired);
            devices.sort((a,b)->name(a).compareToIgnoreCase(name(b)));
            for(BluetoothDevice device:devices)labels.add(name(device)+"\n"+device.getAddress());
        }
        deviceList.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels));
        for(int i=0;i<devices.size();i++){
            if(devices.get(i).getAddress().equals(preferred))deviceList.setSelection(i+1);
        }
        if(bluetooth.state!=ConnectionChecks.BluetoothState.READY){
            state.setText(bluetooth.state.nextStep());
            if(ask && bluetooth.state==ConnectionChecks.BluetoothState.PERMISSION){
                requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},1);
            }
        }else if(devices.isEmpty()){
            state.setText("ペアリング済み端末がありません。Bluetooth設定でスマホとグラスをペアリングしてください。");
        }else if(receiverMode){
            state.setText(bluetooth.hasPairedAddress(saved)?"受信するスマホは保存済みです":"受信を許可するスマホを選択してください");
        }else{
            state.setText("「接続」を押してください。つながらない場合は「接続診断」を開いてください。");
        }
    }
    private String name(BluetoothDevice device){
        try {
            String value=device.getName();
            return value==null?"Bluetooth端末":value;
        }catch(SecurityException e){return "Bluetooth端末";}
    }
    private String savedAddress(){
        if(!ConnectionChecks.userUnlocked(this))return "";
        return getSharedPreferences("input",MODE_PRIVATE).getString(receiverMode?"trusted":"target","");
    }
    private BluetoothDevice selectedDevice(){
        int index=deviceList.getSelectedItemPosition()-1;
        return index>=0 && index<devices.size()?devices.get(index):null;
    }
    private BluetoothDevice selected(){
        ConnectionChecks.BluetoothStatus bluetooth=ConnectionChecks.bluetooth(this);
        if(bluetooth.state!=ConnectionChecks.BluetoothState.READY){
            state.setText(bluetooth.state.nextStep());
            return null;
        }
        BluetoothDevice device=selectedDevice();
        if(device!=null && bluetooth.hasPairedAddress(device.getAddress()))return device;
        if(bluetooth.paired.isEmpty())state.setText("Bluetooth設定でスマホとグラスをペアリングしてください。");
        else if(device==null)state.setText(receiverMode?"受信するスマホを選択してください。":"接続するグラスを選択してください。");
        else state.setText("選んだ端末は現在ペアリングされていません。「端末一覧を更新」を押してください。");
        return null;
    }
    private void showConnectionDiagnosis(){
        ConnectionChecks.BluetoothStatus bluetooth=ConnectionChecks.bluetooth(this);
        StringBuilder details=new StringBuilder(receiverMode?"グラスのBluetooth：":"スマホのBluetooth：");
        details.append(bluetooth.state.label);
        AlertDialog.Builder dialog=new AlertDialog.Builder(this)
            .setTitle("接続診断")
            .setNeutralButton("再確認",(d,w)->showConnectionDiagnosis())
            .setNegativeButton("閉じる",null);
        if(receiverMode)describeReceiver(details,bluetooth,dialog);
        else describeSender(details,bluetooth,dialog);
        if(bluetooth.state==ConnectionChecks.BluetoothState.PERMISSION){
            details.append("\n\n").append(bluetooth.state.nextStep());
            dialog.setPositiveButton("アプリの権限設定",(d,w)->open(new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.fromParts("package",getPackageName(),null))));
        }else if(bluetooth.state==ConnectionChecks.BluetoothState.OFF || bluetooth.state==ConnectionChecks.BluetoothState.UNKNOWN){
            details.append("\n\n").append(bluetooth.state.nextStep());
            dialog.setPositiveButton("Bluetooth設定",(d,w)->open(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        }else if(bluetooth.state!=ConnectionChecks.BluetoothState.READY){
            details.append("\n\n").append(bluetooth.state.nextStep());
        }
        dialog.setMessage(details.toString()).show();
    }
    private void describeReceiver(StringBuilder details,ConnectionChecks.BluetoothStatus bluetooth,AlertDialog.Builder dialog){
        if(!ConnectionChecks.userUnlocked(this)){
            details.append("\n受信：グラスのロックを解除してください");
            return;
        }
        String trusted=savedAddress();
        if(trusted.isEmpty()){
            details.append("\n受信するスマホ：未選択");
        }else if(bluetooth.state!=ConnectionChecks.BluetoothState.READY){
            details.append("\n受信するスマホ：設定済み（ペアリング未確認）");
        }else if(bluetooth.hasPairedAddress(trusted)){
            details.append("\n受信するスマホ：ペアリングを確認");
        }else{
            details.append("\n受信するスマホ：設定済みの端末が見つかりません");
        }
        ConnectionChecks.KeyboardState keyboard=ConnectionChecks.keyboard(this);
        details.append("\nキーボード：").append(keyboard.label);
        if(bluetooth.state!=ConnectionChecks.BluetoothState.READY)return;
        if(bluetooth.paired.isEmpty() || (!trusted.isEmpty()&&!bluetooth.hasPairedAddress(trusted))){
            details.append("\n\nBluetooth設定でスマホとグラスをペアリングしてください。");
            dialog.setPositiveButton("Bluetooth設定",(d,w)->open(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        }else if(trusted.isEmpty()){
            details.append("\n\n受信画面でスマホを選び、「このスマホからの入力を許可」を押してください。");
        }else if(keyboard==ConnectionChecks.KeyboardState.DISABLED){
            details.append("\n\nキーボード設定で「ロキ入力」を有効にしてください。");
            dialog.setPositiveButton("キーボード設定",(d,w)->open(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        }else if(keyboard==ConnectionChecks.KeyboardState.OTHER_SELECTED){
            details.append("\n\n使うキーボードを「ロキ入力」に切り替えてください。");
            dialog.setPositiveButton("キーボードを切り替える",(d,w)->showKeyboardPicker());
        }else if(keyboard==ConnectionChecks.KeyboardState.ACTIVE){
            RemoteIme.ReceiverState receiver=RemoteIme.currentReceiverState();
            details.append("\n受信：").append(receiver.label);
            if(receiver==RemoteIme.ReceiverState.OTHER_PHONE){
                details.append("\n\n受信を許可したスマホを確認してください。");
            }else if(receiver==RemoteIme.ReceiverState.INACTIVE || receiver==RemoteIme.ReceiverState.FAILED){
                dialog.setPositiveButton("入力を練習する",(d,w)->open(new Intent(this,InputTestActivity.class)));
            }
        }else{
            details.append("\n\nキーボード設定で「ロキ入力」が選ばれていることを確認してください。");
            dialog.setPositiveButton("キーボード設定",(d,w)->open(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
        }
    }
    private void describeSender(StringBuilder details,ConnectionChecks.BluetoothStatus bluetooth,AlertDialog.Builder dialog){
        BluetoothDevice selected=selectedDevice();
        if(bluetooth.state==ConnectionChecks.BluetoothState.READY){
            if(bluetooth.paired.isEmpty()){
                details.append("\n接続するグラス：ペアリング済み端末なし");
                details.append("\n\nBluetooth設定でスマホとグラスをペアリングしてください。");
                dialog.setPositiveButton("Bluetooth設定",(d,w)->open(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
            }else if(selected==null){
                details.append("\n接続するグラス：未選択");
                details.append("\n\n端末一覧でグラスを選び、「接続」を押してください。");
                dialog.setPositiveButton("端末一覧を更新",(d,w)->loadDevices(true));
            }else if(!bluetooth.hasPairedAddress(selected.getAddress())){
                details.append("\n接続するグラス：選んだ端末のペアリングを確認できません");
                dialog.setPositiveButton("端末一覧を更新",(d,w)->loadDevices(true));
            }else{
                details.append("\n接続するグラス：").append(name(selected));
            }
        }
        details.append("\nグラスとの接続：").append(connected?"接続済み":busy?"接続中":"未接続");
        if(connected){
            details.append("\n入力欄：").append(!targetKnown?"確認中":target==null?"グラスで入力欄を選んでください":target.label);
        }
        if(connectionIssue!=ConnectionIssue.NONE){
            details.append("\n\n").append(connectionIssue.summary).append("。").append(connectionIssue.guidance);
        }else if(bluetooth.state==ConnectionChecks.BluetoothState.READY && !connected && !busy
            && selected!=null && bluetooth.hasPairedAddress(selected.getAddress())){
            details.append("\n\nグラス側の受信準備は、グラスの「接続診断」で確認できます。");
        }
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){super.onRequestPermissionsResult(request,permissions,grants);loadDevices(false);RemoteIme.refresh();}
    private void updateButtons(){
        if(connect!=null)connect.setText(busy?"中止":connected?"切断":"接続");
        for(Button button:commandButtons)button.setEnabled(connected&&!busy&&target!=null);
        if(deviceList!=null)deviceList.setEnabled(!connected&&!busy);
    }
    private void showTarget(String text){
        if(targetView==null)return;
        String display="グラスの入力先："+text;
        if(!display.contentEquals(targetView.getText())){
            targetView.setText(display);
            targetView.setContentDescription(display);
        }
    }
    private void checkTargetSoon(long delayMs){
        main.removeCallbacks(targetPoll);
        if(connected)main.postDelayed(targetPoll,delayMs);
    }
    private void checkTarget(){
        if(!connected || socket==null || checkingTarget)return;
        if(busy){checkTargetSoon(200);return;}
        BluetoothSocket active=socket;
        long generation=connectionGeneration;
        long id=++sequence;
        checkingTarget=true;
        Runnable timeout=()->{
            if(connectionGeneration==generation){
                recordConnectionFailure(busy?ConnectionIssue.INPUT_REPLY:ConnectionIssue.TIMEOUT);
            }
        };
        main.postDelayed(timeout,4500);
        worker.execute(()->{
            try {
                Wire.Packet reply=exchange(active,new Wire.Packet(Wire.STATUS,id,""));
                if(reply.type!=Wire.TARGET)throw new IOException("target reply");
                Wire.Target selected=Wire.parseTarget(reply.value);
                main.post(()->{
                    if(connectionGeneration!=generation)return;
                    main.removeCallbacks(timeout);
                    checkingTarget=false;
                    target=selected;
                    draftTarget.observeTarget(targetToken());
                    targetKnown=true;
                    showTarget(selected==null?"グラスで入力欄を選んでください":selected.label);
                    updateButtons();
                    checkTargetSoon(1100);
                });
            }catch(IOException|SecurityException e){
                main.post(()->{
                    if(connectionGeneration!=generation)return;
                    main.removeCallbacks(timeout);
                    recordConnectionFailure(busy?ConnectionIssue.INPUT_REPLY:ConnectionIssue.LOST);
                });
            }
        });
    }
    private static Wire.Packet exchange(BluetoothSocket active,Wire.Packet request) throws IOException{
        Wire.write(active.getOutputStream(),request);
        Wire.Packet reply=Wire.read(active.getInputStream());
        if(reply.id!=request.id)throw new IOException("mismatched reply");
        return reply;
    }
    private void recordConnectionFailure(ConnectionIssue issue){
        disconnect();
        connectionIssue=issue;
        ConnectionChecks.BluetoothStatus bluetooth=ConnectionChecks.bluetooth(this);
        String message=bluetooth.state==ConnectionChecks.BluetoothState.READY
            ?issue.summary+"。「接続診断」で確認できます。":bluetooth.state.nextStep();
        state.setText(message);
    }
    private void connectDevice(){
        if(!ConnectionChecks.hasBluetoothPermission(this)){loadDevices(true);return;}
        BluetoothDevice device=selected();
        if(device==null)return;
        final long generation=++connectionGeneration;
        long id=++sequence;
        connectionIssue=ConnectionIssue.NONE;
        busy=true;updateButtons();state.setText("接続しています…");
        Runnable timeout=()->{
            if(connectionGeneration==generation)recordConnectionFailure(ConnectionIssue.TIMEOUT);
        };
        main.postDelayed(timeout,15000);
        worker.execute(()->{
            boolean linkOpened=false;
            try {
                BluetoothSocket candidate=device.createRfcommSocketToServiceRecord(Wire.SERVICE);
                synchronized(this){if(connectionGeneration!=generation){candidate.close();return;}socket=candidate;}
                candidate.connect();
                linkOpened=true;
                Wire.Packet reply=exchange(candidate,new Wire.Packet(Wire.HELLO,id,Wire.HELLO_VERSION));
                if(reply.type!=Wire.ACK)throw new IOException("handshake");
                main.post(()->{if(connectionGeneration!=generation)return;main.removeCallbacks(timeout);connected=true;busy=false;
                    getSharedPreferences("input",MODE_PRIVATE).edit().putString("target",device.getAddress()).apply();
                    state.setText(reply.value);showTarget("確認中…");updateButtons();checkTargetSoon(0);});
            }catch(IOException|SecurityException e){
                ConnectionIssue problem=linkOpened?ConnectionIssue.REPLY:ConnectionIssue.LINK;
                main.post(()->{
                    if(connectionGeneration!=generation)return;
                    main.removeCallbacks(timeout);
                    recordConnectionFailure(problem);
                });
            }
        });
    }
    private String targetToken(){
        return target==null?null:target.token;
    }
    private boolean canSend(){
        return connected&&!busy&&socket!=null&&target!=null;
    }
    private void sendTextDraft(){
        if(draft.length()==0){
            state.setText("送る文字を入力してください");
            return;
        }
        if(!canSend()||passwordConfirmation!=null)return;
        Wire.Target shownTarget=target;
        if(!draftTarget.requiresConfirmation(shownTarget.token)){
            send(Wire.TEXT,draft.getText().toString());
            return;
        }
        long shownRevision=draftTarget.revision();
        long generation=connectionGeneration;
        AlertDialog confirmation=new AlertDialog.Builder(this)
            .setTitle("パスワードの送信先が変わりました")
            .setMessage("現在の入力先\n"+shownTarget.label+"\n\nこの入力先に下書きを送りますか？")
            .setNegativeButton("戻る",null)
            .setPositiveButton("この入力先に送る",(dialog,which)->{
                if(connectionGeneration!=generation||!canSend()
                    ||!draftTarget.permitsApprovedSend(shownRevision,shownTarget.token,targetToken())){
                    state.setText("入力先または下書きが変わりました。表示を確認してください。");
                    return;
                }
                send(Wire.TEXT,draft.getText().toString());
            })
            .create();
        passwordConfirmation=confirmation;
        confirmation.setOnDismissListener(dialog->{
            if(passwordConfirmation==confirmation)passwordConfirmation=null;
        });
        if(confirmation.getWindow()!=null)confirmation.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        confirmation.show();
    }
    private void send(int type,String value){
        if(!canSend())return;
        final BluetoothSocket active=socket;final long generation=connectionGeneration;final long id=++sequence;
        final long sentRevision=draftTarget.revision();
        Wire.Packet request=new Wire.Packet(type==Wire.TEXT?Wire.TEXT_TO:Wire.KEY_TO,id,Wire.bind(target.token,value));
        connectionIssue=ConnectionIssue.NONE;
        busy=true;updateButtons();state.setText("入力の結果を確認しています…");
        Runnable timeout=()->{
            if(connectionGeneration==generation)recordConnectionFailure(ConnectionIssue.INPUT_REPLY);
        };
        main.postDelayed(timeout,8000);
        worker.execute(()->{
            try {
                if(connectionGeneration!=generation)return;
                Wire.Packet reply=exchange(active,request);
                if(reply.type!=Wire.ACK&&reply.type!=Wire.ERROR)throw new IOException("reply");
                main.post(()->{if(connectionGeneration!=generation)return;main.removeCallbacks(timeout);busy=false;
                    if(reply.type==Wire.ACK && type==Wire.TEXT && draftTarget.revision()==sentRevision)draft.setText("");
                    boolean targetChanged=Wire.TARGET_CHANGED.equals(reply.value);
                    if(targetChanged)connectionIssue=ConnectionIssue.TARGET_CHANGED;
                    if(reply.type==Wire.ACK || targetChanged){
                        target=null;
                        targetKnown=false;
                        showTarget("確認中…");
                    }
                    state.setText(reply.value);updateButtons();checkTargetSoon(0);});
            }catch(IOException|SecurityException e){
                main.post(()->{
                    if(connectionGeneration!=generation)return;
                    main.removeCallbacks(timeout);
                    recordConnectionFailure(ConnectionIssue.INPUT_REPLY);
                });
            }
        });
    }
    private synchronized void disconnect(){
        connectionGeneration++;
        main.removeCallbacks(targetPoll);
        BluetoothSocket old=socket;socket=null;
        if(old!=null)try{old.close();}catch(IOException ignored){}
        connected=false;busy=false;checkingTarget=false;targetKnown=false;target=null;
        if(passwordConfirmation!=null)passwordConfirmation.dismiss();
        if(!destroyed){showTarget("グラスに未接続");updateButtons();}
    }
    @Override protected void onStop(){
        super.onStop();boolean hadConnection=connected||busy;disconnect();
        if(hadConnection&&!receiverMode&&state!=null)state.setText("画面を離れたため切断しました。「接続」で再接続できます。");
    }
    @Override protected void onDestroy(){destroyed=true;disconnect();worker.shutdownNow();main.removeCallbacksAndMessages(null);super.onDestroy();}
}
