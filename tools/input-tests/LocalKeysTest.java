package com.example.lokiinput;
import java.util.*;

public final class LocalKeysTest {
    public static void main(String[] args){
        Set<Character> reachable=new HashSet<>();reachable.add(' ');
        for(boolean symbols:new boolean[]{false,true})for(boolean upper:new boolean[]{false,true})for(boolean extra:new boolean[]{false,true}){
            String[] rows=LocalKeys.rows(symbols,upper,extra);
            if(rows.length!=3)throw new AssertionError("keyboard height changed");
            for(String row:rows){if(row.isEmpty()||row.length()>10)throw new AssertionError("key width");for(char c:row.toCharArray())reachable.add(c);}
        }
        for(char c=32;c<127;c++)if(!reachable.contains(c))throw new AssertionError("unreachable ASCII: "+(int)c);
        System.out.println("PASS LocalKeys: all 95 printable ASCII characters reachable; fixed three-row layout");
    }
}
