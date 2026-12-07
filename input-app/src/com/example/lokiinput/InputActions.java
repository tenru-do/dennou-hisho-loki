package com.example.lokiinput;

import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

final class InputActions {
    static boolean apply(InputConnection input,EditorInfo editor,Wire.Packet command) {
        if(input==null || editor==null || editor.inputType==0)return false;
        if(command.type==Wire.TEXT)return input.commitText(command.value,1);
        if(command.type!=Wire.KEY)return false;
        String key=command.value;
        if("ENTER".equals(key)) {
            int action=editor.imeOptions & EditorInfo.IME_MASK_ACTION;
            if((editor.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION)==0
                && action!=EditorInfo.IME_ACTION_NONE && action!=EditorInfo.IME_ACTION_UNSPECIFIED)
                return input.performEditorAction(action);
            return press(input,KeyEvent.KEYCODE_ENTER);
        }
        int code="DEL".equals(key)?KeyEvent.KEYCODE_DEL:"TAB".equals(key)?KeyEvent.KEYCODE_TAB
            :"LEFT".equals(key)?KeyEvent.KEYCODE_DPAD_LEFT:"RIGHT".equals(key)?KeyEvent.KEYCODE_DPAD_RIGHT
            :"UP".equals(key)?KeyEvent.KEYCODE_DPAD_UP:"DOWN".equals(key)?KeyEvent.KEYCODE_DPAD_DOWN:0;
        return code!=0 && press(input,code);
    }
    private static boolean press(InputConnection input,int code) {
        boolean down=input.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,code));
        boolean up=input.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,code));return down && up;
    }
    private InputActions() {}
}
