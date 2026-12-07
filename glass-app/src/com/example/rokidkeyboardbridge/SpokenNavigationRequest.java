package com.example.rokidkeyboardbridge;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class SpokenNavigationRequest {
    static final String[] MODES = {"walking", "bicycling", "driving", "transit"};
    static final String[] LABELS = {"徒歩", "自転車", "車", "公共交通"};
    private static final Pattern PREFIX = Pattern.compile("^(徒歩|歩き|自転車|車|クルマ|電車|バス|公共交通機関|公共交通)で\\s*[、,]?\\s*");
    private static final Pattern EXPLICIT = Pattern.compile("^(.{1,100}?)(?:まで|へ|に)(?:の)?\\s*(?:ナビ(?:して|を開始して|をお願い(?:します)?)|案内(?:して|をお願い(?:します)?))(?:ください|お願いします)?$");
    private static final Pattern SHORT = Pattern.compile("^(.{1,100}?)(?:まで|へ)$");
    final String destination;
    final int mode;

    private SpokenNavigationRequest(String destination, int mode) {
        this.destination = destination;
        this.mode = mode;
    }

    static SpokenNavigationRequest parse(String text) {
        if (ConversationEntryPolicy.discussion(text)) return null;
        String value = text == null ? "" : text.trim().replaceFirst("[。！!]+$", "");
        if (value.matches(".*[？?].*") || value.matches(".*(?:何分|何時間|何キロ|どれくらい|最短|昨日|明後日|明日|さっき|行った|行くん|行こう|行ける|行きたい|もし|それから).*")) return null;
        Matcher prefix = PREFIX.matcher(value);
        int mode = -1;
        if (prefix.find()) {
            String method = prefix.group(1);
            mode = method.equals("徒歩") || method.equals("歩き") ? 0
                    : method.equals("自転車") ? 1 : method.equals("車") || method.equals("クルマ") ? 2 : 3;
            value = value.substring(prefix.end());
        }
        Matcher destination = EXPLICIT.matcher(value);
        if (!destination.matches()) {
            if (mode < 0) return null;
            destination = SHORT.matcher(value);
            if (!destination.matches()) return null;
        }
        String target = destination.group(1).trim();
        return target.isEmpty() ? null : new SpokenNavigationRequest(target, mode);
    }

    static int correctionMode(String answer) {
        switch (answer) {
            case "徒歩で": case "歩きで": return 0;
            case "自転車で": return 1;
            case "車で": case "クルマで": return 2;
            case "電車で": case "バスで": case "公共交通で": return 3;
            default: return -1;
        }
    }

    static int candidate(String answer, String[] labels) {
        String value = java.text.Normalizer.normalize(answer, java.text.Normalizer.Form.NFKC)
                .replaceFirst("(?:を選んで|でお願いします|で)$", "");
        if (value.matches("[1-5]番(?:目)?")) {
            int index = value.charAt(0) - '1';
            return index < labels.length ? index : -1;
        }
        if (value.matches("[一二三四五]番(?:目)?")) {
            int index = "一二三四五".indexOf(value.charAt(0));
            return index < labels.length ? index : -1;
        }
        if (!value.matches(".{2,40}") || value.matches("はい|いいえ|キャンセル")) return -1;
        int match = -1;
        for (int i = 0; i < labels.length; i++) {
            if (!answer(labels[i]).contains(value)) continue;
            if (match >= 0) return -1;
            match = i;
        }
        return match;
    }

    static String answer(String text) {
        return text == null ? "" : text.replaceAll("[\\s　。！!]", "");
    }
}
