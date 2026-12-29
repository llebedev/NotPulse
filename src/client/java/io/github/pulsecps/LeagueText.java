package io.github.pulsecps;

import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Display-only translations. Commands, roster entries and edit boxes keep their original values. */
final class LeagueText {
    private static final Map<String,String> words=new HashMap<>();
    private static final Map<String,String> cache=new LinkedHashMap<>();
    private static int longest;
    static {
        try(var in=LeagueText.class.getResourceAsStream("/assets/pulsecps/phl_en.json")){
            if(in!=null)JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject()
                .entrySet().forEach(e->{
                    words.put(e.getKey(),e.getValue().getAsString());
                    longest=Math.max(longest,e.getKey().length());
                });
        }catch(Exception e){org.slf4j.LoggerFactory.getLogger("pulsecps").warn("Cannot load PHL translations",e);}
    }
    static boolean english(){
        var mc=Minecraft.getInstance();
        return mc!=null && mc.options!=null && !mc.options.languageCode.startsWith("ru");
    }
    static String show(String text){
        if(!english())return text;
        for(int i=0;i<text.length();i++)if(cyr(text.charAt(i)))return translate(text);
        return text;
    }
    private static boolean cyr(char c){return c>=0x400 && c<0x500;}
    private static boolean edge(String text,int i){
        return i==0 || i>=text.length() || !Character.isLetter(text.charAt(i-1)) || !Character.isLetter(text.charAt(i));
    }
    static synchronized String translate(String text){
        String exact=words.get(text);
        if(exact!=null)return exact;
        var hit=cache.get(text);
        if(hit!=null)return hit;
        var out=new StringBuilder();
        for(int i=0;i<text.length();){
            char ch=text.charAt(i);
            boolean found=false;
            if(edge(text,i) && (Character.isLetter(ch) || ch=='▶')){
                for(int end=Math.min(text.length(),i+longest);end>i;end--){
                    if(!edge(text,end) || Character.isWhitespace(text.charAt(end-1)))continue;
                    String entry=words.get(text.substring(i,end));
                    if(entry!=null){
                        out.append(entry);
                        i=end;found=true;break;
                    }
                }
            }
            if(!found){out.append(ch=='№'?'#':ch);i++;}
        }
        if(cache.size()>=1024)cache.remove(cache.keySet().iterator().next());
        String value=out.toString();
        cache.put(text,value);
        return value;
    }
    private LeagueText(){}
}
