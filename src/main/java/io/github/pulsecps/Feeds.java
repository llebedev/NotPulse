package io.github.pulsecps;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** Only explicit city searches and enabled feeds. No IP geolocation or player identifiers. */
public final class Feeds {
    public record Place(String name,String region,double latitude,double longitude) {}
    public record Weather(int temperature,int code,boolean day){}
    private static class Net {
        static final HttpClient CLIENT=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER).build();
    }
    private static JsonObject get(String url) throws Exception {
        var request=HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(9))
                .header("Accept","application/json").header("User-Agent","NotPulse/2.7").build();
        var result=Net.CLIENT.send(request,HttpResponse.BodyHandlers.limiting(
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8),96_000));
        if(result.statusCode()!=200)throw new java.io.IOException("HTTP "+result.statusCode());
        return JsonParser.parseString(result.body()).getAsJsonObject();
    }
    private static <T> CompletableFuture<T> task(Callable<T> work){
        return CompletableFuture.supplyAsync(()->{
            try{return work.call();}catch(Exception e){throw new CompletionException(e);}
        },r->Thread.startVirtualThread(r));
    }
    static List<Place> locations(JsonObject response) {
        var choices=new ArrayList<Place>();
        if(response.has("results"))for(var e:response.getAsJsonArray("results")){
            var loc=e.getAsJsonObject();
            String name=loc.get("name").getAsString();
            String area=(loc.has("admin1")?loc.get("admin1").getAsString()+", ":"")+
                    (loc.has("country_code")?loc.get("country_code").getAsString():"");
            double x=loc.get("latitude").getAsDouble(),y=loc.get("longitude").getAsDouble();
            if(Math.abs(x)<=90 && Math.abs(y)<=180 && !name.isBlank() && name.length()<=64)
                choices.add(new Place(name,area,x,y));
            if(choices.size()>=5)break;
        }
        return choices;
    }
    public static CompletableFuture<List<Place>> find(String input,boolean ru) {
        String q=URLEncoder.encode(input.strip(),StandardCharsets.UTF_8);
        return task(()->locations(get("https://geocoding-api.open-meteo.com/v1/search?name="+q+
                "&count=5&format=json&language="+(ru?"ru":"en"))));
    }
    public static CompletableFuture<Weather> temperature(double lat,double lon){
        return task(()->{
            var json=get("https://api.open-meteo.com/v1/forecast?latitude="+lat+"&longitude="+lon+
                    "&current=temperature_2m,weather_code,is_day&forecast_days=1").getAsJsonObject("current");
            double c=json.get("temperature_2m").getAsDouble();
            if(!Double.isFinite(c) || Math.abs(c)>110)throw new IllegalArgumentException();
            return new Weather((int)Math.round(c),json.get("weather_code").getAsInt(),json.get("is_day").getAsInt()==1);
        });
    }
    static String format(JsonObject data,String iso) {
        if(!"BTC".equals(data.get("base").getAsString()) || !iso.equals(data.get("currency").getAsString()))
            throw new IllegalArgumentException("Unexpected trading pair");
        var amount=data.get("amount").getAsBigDecimal();
        if(amount.signum()<=0 || amount.precision()>32 || Math.abs((long)amount.scale())>30)throw new IllegalArgumentException();
        var fmt=NumberFormat.getIntegerInstance(Locale.US);
        return fmt.format(amount).replace(',',' ')+" "+iso;
    }
    public static CompletableFuture<String> bitcoin(String currency) {
        if(!Set.of("USD","RUB","EUR").contains(currency))throw new IllegalArgumentException("Currency");
        return task(()->format(get("https://api.coinbase.com/v2/prices/BTC-"+currency+"/spot")
                .getAsJsonObject("data"),currency));
    }
}
