package com.example.rokidkeyboardbridge;

/** Display-only labels. Never changes routing coordinates or the stored destination. */
public final class NavigationCompactDisplay {
    public static String destination(String text) {
        String value=text==null?"":text.trim();
        value=value.replaceFirst("(?s)[\\r\\n].*$", "").replaceFirst("[\\s,、（(]*〒.*$", "").trim();
        value=value.replaceFirst("[\\s,、（(]+(?:日本[\\s,、]*)?(?:東京都|北海道|大阪府|京都府|.{2,3}県).*$", "").trim();
        value=value.replaceFirst("[\\s,、（(]+[^\\s,、（）()]{1,20}[市区町村][^\\s]*[0-9０-９].*$", "").trim();
        if(value.matches("^(?:日本[\\s,、]*)?(?:東京都|北海道|大阪府|京都府|.{2,3}県).*[0-9０-９].*$"))return "目的地点";
        return NavigationHudText.endEllipsis(value,32);
    }
    public static String bicycle(String instruction,String distance,float metresPerSecond,boolean fresh) {
        String value=distance==null?"":distance.trim();
        String metric=value.isEmpty()?"距離確認中":value+"先";
        double metres=NavigationTurnCue.metres(value);
        if(fresh&&metres>=0&&metresPerSecond>=1&&metresPerSecond<=20)
            metric+="・約"+Math.max(1,(long)Math.ceil(metres/metresPerSecond/60))+"分（現在の速度）";
        return (metres>=0&&metres<=30?"まもなく：":"次：")+NavigationHudText.instruction(instruction,"",value)+"\n"+metric;
    }
    private NavigationCompactDisplay(){}
}
