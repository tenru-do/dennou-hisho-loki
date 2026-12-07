package com.example.lokiinput;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.*;

/** Offline scratch form. No login, submission, persistence or network requests. */
public final class InputTestActivity extends Activity {
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(12,12,12,12);
        TextView title=new TextView(this);title.setText("入力の練習（保存・外部送信なし）");root.addView(title);
        EditText text=new EditText(this);text.setHint("日本語・英数字の練習");text.setContentDescription("練習用テキスト");
        text.setInputType(InputType.TYPE_CLASS_TEXT);text.setImeOptions(EditorInfo.IME_ACTION_NEXT);text.setSaveEnabled(false);root.addView(text);
        EditText password=new EditText(this);password.setHint("パスワードの練習（仮の文字のみ）");password.setContentDescription("練習用パスワード");
        password.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);password.setImeOptions(EditorInfo.IME_ACTION_DONE);password.setSaveEnabled(false);root.addView(password);
        TextView result=new TextView(this);root.addView(result);
        password.setOnEditorActionListener((v,action,event)->{result.setText("決定キーを受け付けました（送信なし）");return true;});
        Button clear=new Button(this);clear.setText("練習した文字を消す");clear.setOnClickListener(v->{text.setText("");password.setText("");result.setText("");});root.addView(clear);
        setContentView(root);
    }
}
