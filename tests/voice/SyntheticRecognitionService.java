package app.quangtv.voicefixture;
import android.speech.*;import android.content.*;import android.os.*;import java.util.*;
/** Test-only recognizer: never opens a microphone, returns a fixed transcript. */
public final class SyntheticRecognitionService extends RecognitionService {
 private final Handler main=new Handler(Looper.getMainLooper());
 protected void onStartListening(Intent intent,Callback callback){
  try{
   if(!intent.hasExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE)||intent.getIntExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT,0)!=1)throw new IllegalArgumentException("Missing car PCM source");
   android.util.Log.i("QuangVoiceFixture","external PCM descriptor received; rate="+intent.getIntExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE,0));
   // A synthetic external source never opens a device microphone.
   createContext(new ContextParams.Builder().setNextAttributionSource(callback.getCallingAttributionSource()).build());
   callback.readyForSpeech(Bundle.EMPTY);
   main.postDelayed(()->{try{Bundle result=new Bundle();result.putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION,new ArrayList<>(Arrays.asList("Phát bài Nắng Ấm Xa Dần")));String mode=getSharedPreferences("fixture",0).getString("mode","final");if(mode.equals("partial-network")){callback.partialResults(result);callback.error(SpeechRecognizer.ERROR_NETWORK);}else if(mode.equals("error"))callback.error(SpeechRecognizer.ERROR_NETWORK);else if(mode.equals("partial"))callback.partialResults(result);else if(mode.equals("segment")){callback.segmentResults(result);callback.endOfSegmentedSession();}else callback.results(result);}catch(Exception e){throw new RuntimeException(e);}},1200);
  }catch(Exception e){try{callback.error(SpeechRecognizer.ERROR_CLIENT);}catch(Exception ignored){}}
 }
 protected void onStopListening(Callback callback){}
 protected void onCancel(Callback callback){main.removeCallbacksAndMessages(null);}
}
