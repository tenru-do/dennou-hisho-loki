package com.example.rokidgeminisecretary;
import android.content.Context;import android.location.*;import org.json.*;import java.util.*;
/** Only searches the place from a freshly resolved calendar ticket. No route starts here. */
final class CalendarPlaceChoices {
 static JSONObject response(Context context, String token) throws Exception {
     JSONObject resolved = CalendarNavigation.resolve(context, token);
     if (!"selected".equals(resolved.optString("status"))) return resolved;
     return search(context, resolved.getJSONObject("item").getString("location"), true);
 }

 static JSONObject search(Context context, String query, boolean showCoordinates) throws Exception {
     List<Address> places = GoogleNavigationClient.enabled(context)
             ? GoogleNavigationClient.searchPlaces(context, query)
             : new Geocoder(context, Locale.JAPAN).getFromLocationName(query, 5);
     JSONArray choices = new JSONArray();
     if (places != null) for (Address address : places) {
         if (choices.length() >= 5) break;
         if (!address.hasLatitude() || !address.hasLongitude()
                 || !Double.isFinite(address.getLatitude()) || !Double.isFinite(address.getLongitude())) continue;
         String line = address.getAddressLine(0) == null ? query : address.getAddressLine(0);
         String label = query.substring(0, Math.min(80, query.length())) + " / "
                 + line.substring(0, Math.min(90, line.length())).replace('\n', ' ') + " [" + choices.length() + "]";
         if (showCoordinates) GoogleNavigationClient.rememberDestination(label, address);
         else label = address.getLatitude() + "," + address.getLongitude();
         String name = showCoordinates ? line + "\n" + address.getLatitude() + ", " + address.getLongitude() : line;
         if (!showCoordinates) {
             java.util.regex.Matcher detail = java.util.regex.Pattern
                     .compile("(正面玄関|[東西南北]口|駐輪場|駐車場|入口)$").matcher(query);
             if (detail.find() && (address.getFeatureName() == null || !address.getFeatureName().contains(detail.group(1))))
                 name = "指定の" + detail.group(1) + "は未確認。地図の候補は" + line;
         }
         if (!showCoordinates && name.length() > 200) name = name.substring(0, 200);
         choices.put(new JSONObject().put("destination", label).put("name", name));
     }
     return new JSONObject().put("ok", true).put("status", choices.length() > 0 ? "places" : "empty")
             .put("message", "施設・支店・住所を確認して選んでください。まだ案内は開始していません。")
             .put("choices", choices);
 }
 private CalendarPlaceChoices(){}
}
