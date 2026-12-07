package com.example.lokiinput;

/** Printable ASCII is available locally, including punctuation used in passwords. */
final class LocalKeys {
    static String[] rows(boolean symbols,boolean upper,boolean extraSymbols){
        if(symbols)return extraSymbols?new String[]{"1234567890","[]{}<>\\|","\"'`~^"}
            :new String[]{"1234567890","@._-/:?&=","!#$%+*,;()"};
        return upper?new String[]{"QWERTYUIOP","ASDFGHJKL","ZXCVBNM"}
            :new String[]{"qwertyuiop","asdfghjkl","zxcvbnm"};
    }
    private LocalKeys(){}
}
