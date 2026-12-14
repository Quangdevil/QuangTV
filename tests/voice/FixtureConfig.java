package app.quangtv.voicefixture;
import android.app.Activity;import android.os.Bundle;
/** Test-only configuration; opens no audio device. */
public final class FixtureConfig extends Activity {public void onCreate(Bundle state){super.onCreate(state);getSharedPreferences("fixture",0).edit().putString("mode",getIntent().getStringExtra("mode")).commit();finish();}}
