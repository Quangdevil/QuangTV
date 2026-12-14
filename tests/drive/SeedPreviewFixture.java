package app.quangtv.drivefixtureseed;
import android.app.*;import android.os.*;import android.content.*;
/** Isolated emulator setup only; never packaged in Preview. */
public final class SeedPreviewFixture extends Instrumentation {
 public void onCreate(Bundle arguments){super.onCreate(arguments);start();}
 public void onStart(){Bundle out=new Bundle();try{
  Context c=getTargetContext();if(!Build.HARDWARE.contains("ranchu")&&!Build.HARDWARE.contains("goldfish"))throw new SecurityException("Emulator only");
  if(!c.getPackageName().equals("com.quangduren.quangtv.autopreview2"))throw new SecurityException("Preview only");
  if(!c.getPackageManager().getLaunchIntentForPackage("vn.vietmap.live").getComponent().getClassName().equals("vn.vietmap.live.Fixture"))throw new SecurityException("Synthetic fixture required");
  String profile="{\"version\":1,\"home\":\"Trang chính thử nghiệm\",\"finish\":\"Trang chính thử nghiệm\",\"login\":[{\"label\":\"LOGIN MUST NOT RUN\"}],\"settings\":[{\"label\":\"Cài đặt\"},{\"label\":\"Camera\",\"checked\":true},{\"label\":\"Giữ nhạc\",\"checked\":true},{\"label\":\"Ngưỡng\"},{\"label\":\"3 km/h\"},{\"label\":\"Trở về\"}]}";
  c.getSharedPreferences("quang_drive_v1",0).edit().clear().putBoolean("enabled",true).putString("profile",profile).commit();out.putString("stream","Synthetic profile seeded in isolated Preview emulator\n");finish(Activity.RESULT_OK,out);
 }catch(Throwable e){out.putString("stream","FAIL "+e);finish(Activity.RESULT_CANCELED,out);}}
}
