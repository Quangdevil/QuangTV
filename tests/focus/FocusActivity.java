package app.quangtv.focusfixture;
import android.app.Activity;
import android.os.Bundle;
import android.media.*;
import android.widget.TextView;
/** Synthetic focus competitor: owns no audio device and plays no sound. */
public final class FocusActivity extends Activity {
 private AudioFocusRequest request;
 @Override public void onCreate(Bundle state){super.onCreate(state);TextView label=new TextView(this);label.setText("SYNTHETIC audio-focus competitor — no sound");setContentView(label);}
 @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused&&request==null){request=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()).setOnAudioFocusChangeListener(value->{}).build();int result=getSystemService(AudioManager.class).requestAudioFocus(request);android.util.Log.i("QuangFocusQA","request="+result);}}
 @Override public void onDestroy(){if(request!=null)getSystemService(AudioManager.class).abandonAudioFocusRequest(request);super.onDestroy();}
}
