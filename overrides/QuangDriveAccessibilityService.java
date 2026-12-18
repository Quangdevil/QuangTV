package app.tvviewer.player;

import android.accessibilityservice.AccessibilityService;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.view.accessibility.AccessibilityEvent;

/** Keeps the opt-in media resume preference without interacting with Vietmap. */
public final class QuangDriveAccessibilityService extends AccessibilityService {
    private AsyncQueryHandler connection;
    private boolean car;
    private android.media.browse.MediaBrowser carMedia;
    private android.media.session.MediaController carController;
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { queryConnection(); }
    };

    @Override protected void onServiceConnected() {
        connection = new AsyncQueryHandler(getContentResolver()) {
            @Override protected void onQueryComplete(int token, Object cookie, Cursor cursor) {
                boolean connected = false;
                if (cursor != null) try (Cursor result = cursor) {
                    int column = result.getColumnIndex("CarConnectionState");
                    connected = column >= 0 && result.moveToFirst() && result.getInt(column) == 2;
                } catch (RuntimeException ignored) {}
                boolean starting = connected && !car;
                car = connected;
                if (starting) restoreCarMedia();
                if (!connected) stopCarMedia();
            }
        };
        IntentFilter filter = new IntentFilter("androidx.car.app.connection.action.CAR_CONNECTION_UPDATED");
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
        else registerReceiver(receiver, filter);
        queryConnection();
    }

    private void restoreCarMedia(){
        if(!getSharedPreferences("quangtv_car_resume",0).getBoolean("resume_on_connect",false))return;
        String id=getSharedPreferences("quangtv_car_resume",0).getString("id","");
        if(id.isEmpty())return;
        if(carMedia!=null||getSystemService(android.media.AudioManager.class).getMode()!=android.media.AudioManager.MODE_NORMAL)return;
        carMedia=new android.media.browse.MediaBrowser(this,new ComponentName(getPackageName(),"app.tvviewer.player.QuangCarMediaService"),new android.media.browse.MediaBrowser.ConnectionCallback(){
            public void onConnected(){if(!car||carMedia==null)return;carController=new android.media.session.MediaController(QuangDriveAccessibilityService.this,carMedia.getSessionToken());carController.getTransportControls().playFromMediaId(id,null);}
            public void onConnectionFailed(){stopCarMedia();}
        },null);carMedia.connect();
    }
    private void stopCarMedia(){if(carController!=null){carController.getTransportControls().stop();carController=null;}if(carMedia!=null){carMedia.disconnect();carMedia=null;}}
    private void queryConnection(){try{connection.cancelOperation(1);connection.startQuery(1,null,Uri.parse("content://androidx.car.app.connection"),new String[]{"CarConnectionState"},null,null,null);}catch(RuntimeException e){car=false;}}

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {}
    @Override public void onInterrupt() {}
    @Override public void onDestroy() {
        stopCarMedia();
        if (connection != null) connection.cancelOperation(1);
        try { unregisterReceiver(receiver); } catch (IllegalArgumentException ignored) {}
        super.onDestroy();
    }
}
