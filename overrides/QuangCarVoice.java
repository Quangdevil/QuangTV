package app.tvviewer.player;
import android.Manifest;import android.content.*;import android.content.pm.PackageManager;import android.media.AudioFormat;import android.os.*;import android.speech.*;
import com.google.android.apps.auto.sdk.CarActivity;import com.google.android.gms.car.*;
import java.util.*;import java.io.*;
/** Explicit user-initiated car PCM -> system speech recognizer. No saved audio. */
final class QuangCarVoice implements AutoCloseable {
 interface Listener {void status(String value);void result(String value,boolean complete);void error(String value);}
 private final CarActivity activity;private final Listener listener;private final Handler main=new Handler(Looper.getMainLooper());
 private SpeechRecognizer recognizer;private volatile CarAudioRecord record;private ParcelFileDescriptor input,output;private volatile boolean running;private int generation;private boolean closed;private String draft="";private Runnable settle,finishDraft;
 QuangCarVoice(CarActivity a,Listener l){activity=a;listener=l;}
 void start(){if(closed)return;cancel();draft="";final int request=++generation;
  if(Build.VERSION.SDK_INT<33){listener.error("Nhận giọng nói từ micro xe cần Android 13 trở lên.");return;}
  if(!SpeechRecognizer.isRecognitionAvailable(activity)){listener.error("Điện thoại chưa có dịch vụ nhận giọng nói. Kiểm tra Dịch vụ giọng nói Google.");return;}
  if(activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){listener.error("Cấp quyền micro một lần trên điện thoại: QuangTV → Chẩn đoán Android Auto → Cấp quyền micro. Sau đó chạm micro trên xe để thử lại.");return;}begin();
 }
 private void begin(){final int request=generation;try{
  CarAudioManager manager=(CarAudioManager)activity.a("audio");if(manager==null)throw new IOException("car audio unavailable");
  int stream=-1,index=-1,rate=0;
  outer:for(int s:manager.getAudioRecordStreams()){CarAudioConfig[] configs=manager.getAudioRecordConfigurations(s);for(int i=0;i<configs.length;i++){CarAudioConfig c=configs[i];if(c.audioFormat==AudioFormat.ENCODING_PCM_16BIT&&(c.channelConfig==AudioFormat.CHANNEL_IN_MONO||c.channelConfig==1)){if(index<0||c.sampleRate==16000){stream=s;index=i;rate=c.sampleRate;}if(rate==16000)break outer;}}}
  if(index<0)throw new IOException("no mono PCM car microphone");
  int size=Math.max(3200,manager.getAudioRecordMinBufferSize(stream,index));record=manager.createCarAudioRecord(stream,index,size);
  ParcelFileDescriptor[] pipe=ParcelFileDescriptor.createPipe();input=pipe[0];output=pipe[1];
  Intent intent=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"vi-VN").putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true).putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3).putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION,RecognizerIntent.EXTRA_AUDIO_SOURCE)
   .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE,input).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT,1).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING,AudioFormat.ENCODING_PCM_16BIT).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE,rate);
  recognizer=SpeechRecognizer.createSpeechRecognizer(activity);recognizer.setRecognitionListener(new RecognitionListener(){
   private boolean current(){return !closed&&request==generation;}
   public void onReadyForSpeech(Bundle b){if(current())listener.status("Đang nghe micro xe… Nói tên bài, kênh hoặc nghệ sĩ.");}
   public void onBeginningOfSpeech(){}public void onRmsChanged(float value){}public void onBufferReceived(byte[] b){}public void onEvent(int t,Bundle b){}
   public void onEndOfSpeech(){if(current()){listener.status("Đang nhận dạng…");stopInput();awaitFinal();}}
   public void onPartialResults(Bundle b){if(!current())return;ArrayList<String> values=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(values!=null&&!values.isEmpty()){String next=values.get(0).trim();listener.status("Đã nghe: "+next);if(!next.isEmpty()&&!next.equals(draft)){draft=next;if(settle!=null)main.removeCallbacks(settle);settle=()->{if(current()){stopInput();if(recognizer!=null)recognizer.stopListening();awaitFinal();}};main.postDelayed(settle,1200);}}}
   public void onResults(Bundle b){if(current())complete(b);}
   public void onSegmentResults(Bundle b){if(current())complete(b);}
   public void onEndOfSegmentedSession(){if(current()){if(!draft.isEmpty())submitDraft();else {cancel();listener.error("Chưa nghe rõ. Chạm micro để thử lại.");}}}
   public void onError(int code){if(!current())return;if(!draft.isEmpty()&&(code==SpeechRecognizer.ERROR_NO_MATCH||code==SpeechRecognizer.ERROR_SPEECH_TIMEOUT||code==SpeechRecognizer.ERROR_NETWORK||code==SpeechRecognizer.ERROR_NETWORK_TIMEOUT||code==SpeechRecognizer.ERROR_SERVER)){submitDraft();return;}cancel();listener.error(errorText(code));}
  });
  running=true;record.startRecording();recognizer.startListening(intent);listener.status("Đang mở micro xe…");
  final CarAudioRecord source=record;final ParcelFileDescriptor sink=output;
  Thread reader=new Thread(()->{try(OutputStream out=new ParcelFileDescriptor.AutoCloseOutputStream(sink)){byte[] bytes=new byte[Math.min(8192,Math.max(512,source.getBufferSize()))];while(running&&request==generation){int n=source.read(bytes,0,bytes.length);if(n<0)throw new IOException("car mic read");if(n==0){Thread.sleep(15);continue;}out.write(bytes,0,n);}}catch(Exception e){main.post(()->{if(!closed&&running&&request==generation){cancel();listener.error("Luồng micro xe bị ngắt. Chạm micro để thử lại.");}});}},"QuangCarVoice");reader.setDaemon(true);reader.start();
  main.postDelayed(()->{if(!closed&&request==generation){if(!draft.isEmpty()){submitDraft();return;}cancel();listener.error("Chưa nhận được câu nói. Kiểm tra quyền micro và dịch vụ giọng nói trên điện thoại.");}},18000);
 }catch(Exception e){cancel();listener.error("Android Auto chưa mở được micro xe. Kiểm tra quyền micro QuangTV và kết nối xe.");}}
 private void complete(Bundle b){ArrayList<String> values=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);String value=values==null||values.isEmpty()?draft:values.get(0).trim();if(value.isEmpty()){cancel();listener.error("Chưa nghe rõ. Chạm micro để thử lại.");return;}cancel();listener.result(value,true);}
 private void awaitFinal(){if(finishDraft!=null)main.removeCallbacks(finishDraft);finishDraft=()->{if(!closed&&!draft.isEmpty())submitDraft();};main.postDelayed(finishDraft,800);}
 void submitDraft(){if(draft.isEmpty()){listener.status("Chưa có câu để tìm. Hãy nói tên bài hoặc kênh.");return;}String value=draft;cancel();listener.result(value,false);}
 private void stopInput(){running=false;CarAudioRecord old=record;record=null;ParcelFileDescriptor sink=output;output=null;if(sink!=null)try{sink.close();}catch(IOException ignored){}if(old!=null){Thread cleanup=new Thread(()->{try{old.stop();}catch(Exception ignored){}try{old.release();}catch(Exception ignored){}},"QuangCarMicCleanup");cleanup.setDaemon(true);cleanup.start();}}

 void cancel(){generation++;main.removeCallbacksAndMessages(null);stopInput();if(recognizer!=null){try{recognizer.cancel();recognizer.destroy();}catch(RuntimeException ignored){}recognizer=null;}if(input!=null){try{input.close();}catch(IOException ignored){}input=null;}}
 public void close(){cancel();closed=true;}
 private static String errorText(int code){switch(code){case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS:return "QuangTV chưa được cấp quyền micro.";case SpeechRecognizer.ERROR_NO_MATCH:case SpeechRecognizer.ERROR_SPEECH_TIMEOUT:return "Chưa nghe rõ. Chạm micro và nói lại.";case SpeechRecognizer.ERROR_NETWORK:case SpeechRecognizer.ERROR_NETWORK_TIMEOUT:return "Nhận giọng nói chưa kết nối được mạng. Thử lại khi mạng ổn định.";case SpeechRecognizer.ERROR_RECOGNIZER_BUSY:return "Dịch vụ giọng nói đang bận. Đợi một chút rồi thử lại.";default:return "Không nhận được giọng nói ("+code+"). Kiểm tra dịch vụ nhận giọng nói trên điện thoại.";}}
}
