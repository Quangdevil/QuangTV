package app.tvviewer.player;
import android.app.Activity;import android.os.*;import android.Manifest;import android.content.pm.PackageManager;
/** The user grants Android microphone permission once, on the phone. */
public final class QuangVoicePermissionActivity extends Activity {
 private ResultReceiver reply;
 public void onCreate(Bundle saved){super.onCreate(saved);reply=getIntent().getParcelableExtra("reply");if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)done(true);else if(saved==null)requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},19);}
 public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){super.onRequestPermissionsResult(request,permissions,grants);if(request==19)done(grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED);}
 private void done(boolean granted){if(reply!=null){reply.send(granted?1:0,Bundle.EMPTY);reply=null;}finish();}
}
