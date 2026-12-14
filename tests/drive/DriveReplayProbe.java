package app.quangtv.driveqa;
import android.content.*;import org.json.*;import java.lang.reflect.*;
/** QA harness only. Never packaged in the Preview APK. */
public final class DriveReplayProbe extends BroadcastReceiver {
 public void onReceive(Context context,Intent intent){try{
  Class<?> type=Class.forName("app.tvviewer.player.QuangDriveAccessibilityService");Field instance=type.getDeclaredField("instance");instance.setAccessible(true);Object service=instance.get(null);if(service==null)throw new IllegalStateException("QA service not connected");
  if("settings".equals(intent.getStringExtra("op"))){Method method=type.getDeclaredMethod("testSettings");method.setAccessible(true);method.invoke(service);}
  JSONObject result=new JSONObject();for(String name:new String[]{"awaitingStart","busy","phase","index","pausedAt","deadline"}){Field f=type.getDeclaredField(name);f.setAccessible(true);result.put(name,f.get(service));}
  Method audio=type.getDeclaredMethod("audioMode");audio.setAccessible(true);result.put("audioMode",audio.invoke(service));
  result.put("status",context.getSharedPreferences("quang_drive_v1",0).getString("status",""));
  Method diagnostic=type.getDeclaredMethod("diagnostic",Context.class);diagnostic.setAccessible(true);result.put("diagnostic",diagnostic.invoke(null,context));setResultData(result.toString());
 }catch(Exception e){setResultData("ERROR "+e);}}
}
