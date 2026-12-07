package com.example.lokiinput.tests;

import android.app.Instrumentation;
import android.app.UiAutomation;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;

/** Separate test-only APK. Operates solely on com.example.lokiinput's sender UI. */
public final class InputDriver extends Instrumentation {
    private static final String TARGET_DESCRIPTION_PREFIX = "グラスの入力先：";
    private static final String DRAFT_DESCRIPTION = "送信用テキスト";
    private static final String SEND_LABEL = "文字を送る";
    private Bundle arguments;
    @Override public void onCreate(Bundle args){arguments=args==null?new Bundle():args;super.onCreate(args);start();}
    @Override public void onStart(){
        Bundle result=new Bundle();UiAutomation ui=null;
        try{
            ui=getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES);
            boolean clear="true".equals(arguments.getString("clear"));
            boolean expectError="true".equals(arguments.getString("expect_error"));
            boolean targetOnly = "true".equals(arguments.getString("target_only"));
            boolean expectBlocked = "true".equals(arguments.getString("expect_blocked"));
            String targetText = arguments.getString("expect_target", "");
            String forbiddenTargetText = arguments.getString("forbid_target", "");
            verifyTarget(ui, targetText, forbiddenTargetText);
            if (targetOnly) {
                if (expectBlocked) verifySendBlocked(ui);
                result.putString("result","PASS sender displays expected input target");
                finish(-1, result);
                return;
            }
            if ("Tab".equals(arguments.getString("key"))) {
                String expectedAfter = arguments.getString("expect_target_after", "");
                if (expectedAfter.isEmpty()) throw new IllegalArgumentException("Tab requires an expected target after moving focus");
                click(ui, "Tab");
                verifyTarget(ui, expectedAfter, forbiddenTargetText);
                result.putString("result", "PASS Tab changed the displayed input target");
                finish(-1, result);
                return;
            }
            String value=clear?"":arguments.getString("text","日本語テスト😀𠮷");
            AccessibilityNodeInfo root=null,input=null;
            for(int i=0;i<30 && input==null;i++){
                if(root!=null)root.recycle();SystemClock.sleep(100);root=ui.getRootInActiveWindow();input=find(root,DRAFT_DESCRIPTION,true);
            }
            if(input==null)throw new IllegalStateException("sender input missing");
            Bundle edit=new Bundle();edit.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value);
            if(!input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,edit))throw new IllegalStateException("set text failed");
            input.recycle();root.recycle();SystemClock.sleep(300);
            if(clear){result.putString("result","PASS cleared synthetic sender draft");finish(-1,result);return;}
            if ("true".equals(arguments.getString("draft_only"))){
                result.putString("result","PASS staged synthetic sender draft");
                finish(-1,result);
                return;
            }
            if (expectBlocked) {
                verifySendBlocked(ui);
                AccessibilityNodeInfo currentDraft = locate(ui, DRAFT_DESCRIPTION, true);
                try {
                    if (currentDraft == null || !value.contentEquals(nodeText(currentDraft))) {
                        throw new IllegalStateException("sender draft did not survive blocked send");
                    }
                } finally {
                    if (currentDraft != null) currentDraft.recycle();
                }
                result.putString("result", "PASS send disabled and sender draft retained");
                finish(-1, result);
                return;
            }
            root=ui.getRootInActiveWindow();AccessibilityNodeInfo send=find(root,SEND_LABEL,false);
            if(send==null||!send.performAction(AccessibilityNodeInfo.ACTION_CLICK))throw new IllegalStateException("send click failed");
            send.recycle();root.recycle();boolean confirmed=false;
            for(int i=0;i<80;i++){
                SystemClock.sleep(100);root=ui.getRootInActiveWindow();input=find(root,DRAFT_DESCRIPTION,true);
                AccessibilityNodeInfo status=find(root,arguments.getString("expect_status",expectError?"入力できません。グラスの入力欄とキーボードを確認してください":"入力欄が受け付けました"),false);
                boolean empty=input!=null&&(input.isShowingHintText()||input.getText()==null||input.getText().length()==0);
                confirmed=input!=null&&status!=null&&(expectError?value.contentEquals(input.getText()==null?"":input.getText()):empty);
                if(input!=null)input.recycle();if(status!=null)status.recycle();if(root!=null)root.recycle();
                if(confirmed)break;
            }
            if(!confirmed)throw new IllegalStateException("no confirmed input acknowledgement");
            result.putString("result",expectError?"PASS missing editor rejected; sender draft retained":"PASS sender UI -> Bluetooth -> receiver input acknowledgement");finish(-1,result);
        }catch(Exception e){result.putString("result","FAIL "+e.getClass().getSimpleName()+": "+e.getMessage());finish(1,result);}
    }
    private void verifyTarget(UiAutomation ui, String expected, String forbidden) {
        if (expected.isEmpty() && forbidden.isEmpty()) return;
        for (int attempt = 0; attempt < 40; attempt++) {
            AccessibilityNodeInfo target = locate(ui, TARGET_DESCRIPTION_PREFIX, true, true);
            if (target != null) {
                try {
                    String displayed = nodeText(target);
                    if (displayed.contains(expected) && (forbidden.isEmpty() || !displayed.contains(forbidden))) return;
                } finally {
                    target.recycle();
                }
            }
            SystemClock.sleep(100);
        }
        throw new IllegalStateException("sender target label did not match the expected display");
    }
    private void verifySendBlocked(UiAutomation ui) {
        AccessibilityNodeInfo send = locate(ui, SEND_LABEL, false);
        try {
            if (send == null || send.isEnabled()) throw new IllegalStateException("sender did not disable send");
        } finally {
            if (send != null) send.recycle();
        }
    }
    private AccessibilityNodeInfo locate(UiAutomation ui, String value, boolean description) {
        return locate(ui, value, description, false);
    }
    private AccessibilityNodeInfo locate(UiAutomation ui, String value, boolean description, boolean prefix) {
        AccessibilityNodeInfo root = ui.getRootInActiveWindow();
        try {
            return find(root, value, description, prefix);
        } finally {
            if (root != null) root.recycle();
        }
    }
    private static String nodeText(AccessibilityNodeInfo node) {
        CharSequence text = node.getText();
        return text == null ? "" : text.toString();
    }
    private void click(UiAutomation ui, String buttonLabel) {
        AccessibilityNodeInfo button = locate(ui, buttonLabel, false);
        try {
            if (button == null || !button.isEnabled() || !button.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                throw new IllegalStateException("sender button could not be pressed");
            }
        } finally {
            if (button != null) button.recycle();
        }
    }
    private AccessibilityNodeInfo find(AccessibilityNodeInfo root,String value,boolean description){
        return find(root, value, description, false);
    }
    private AccessibilityNodeInfo find(AccessibilityNodeInfo root,String value,boolean description,boolean prefix){
        if(root==null)return null;
        CharSequence candidate=description?root.getContentDescription():root.getText();
        boolean matches = candidate != null && (prefix ? candidate.toString().startsWith(value) : value.contentEquals(candidate));
        if(matches && "com.example.lokiinput".contentEquals(root.getPackageName()==null?"":root.getPackageName()))return AccessibilityNodeInfo.obtain(root);
        for(int i=0;i<root.getChildCount();i++){AccessibilityNodeInfo child=root.getChild(i);AccessibilityNodeInfo found=find(child,value,description,prefix);if(child!=null)child.recycle();if(found!=null)return found;}
        return null;
    }
}
