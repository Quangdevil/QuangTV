package app.tvviewer.player;

import com.google.android.apps.auto.sdk.CarActivity;
import com.google.android.apps.auto.sdk.CarActivityService;

/** Android Auto projection entry point, hosted by Android Auto on the phone. */
public final class QuangAutoService extends CarActivityService {
    private android.media.browse.MediaBrowser audio;

    @Override public void onCreate() {
        QuangAutoDiagnostics.record(this, "service.onCreate", null);
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            QuangAutoDiagnostics.record(this, "process.uncaught", error);
            if (previous != null) previous.uncaughtException(thread, error);
        });
        try {
            super.onCreate();
            // Retain the shared transport while AA is connected, including dashboard.
            audio=new android.media.browse.MediaBrowser(getApplicationContext(),
                new android.content.ComponentName(this,QuangCarMediaService.class),
                new android.media.browse.MediaBrowser.ConnectionCallback(){},null);
            audio.connect();
        }
        catch (RuntimeException | LinkageError error) {
            QuangAutoDiagnostics.record(this, "service.startup.failed", error);
            throw error;
        }
    }
    @Override public boolean onUnbind(android.content.Intent intent){QuangCarMediaService.disconnectCar();return super.onUnbind(intent);}
    @Override public void onDestroy() {
        QuangCarMediaService.disconnectCar();
        if(audio!=null){audio.disconnect();audio=null;}
        super.onDestroy();
    }
    @Override public Class<? extends CarActivity> getCarActivity() {
        QuangAutoDiagnostics.record(this, "service.getCarActivity", null);
        return QuangAutoActivity.class;
    }
}
