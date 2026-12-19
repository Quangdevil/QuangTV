package app.tvviewer.player;
import android.graphics.Color;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import com.google.android.apps.auto.sdk.CarActivity;
import com.google.android.apps.auto.sdk.SearchCallback;
import com.google.android.apps.auto.sdk.SearchItem;
import app.quangtv.car.LegacyParkedSensors;
import app.quangtv.car.ParkedSensorMonitor;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/** Native task rail, bundled Gecko content, and a fail-closed parked-state gate. */
public final class QuangAutoActivity extends CarActivity {
 private static final String MAY="https://may-viet-web-proxy.daquang.workers.dev/";
 private LinearLayout root,rail,utility;private View taskStrip;private Button fullButton;
 private FrameLayout content;
 private TextView blocked,libraryTitle,nowTitle,nowSubtitle;
 private ImageView nowArt;
 private String artworkId="";
 private LinearLayout seekControls;
 private SeekBar seekBar;
 private TextView seekTime, seekTarget;
 private Button transportPlay;
 private boolean seeking,fullscreen;
 private Button playButton,videoButton;private TextView gateStatus;
 private ProgressBar loading;
 private boolean searching;
 private int suggestRequest;
 private Runnable suggestTask;
 private String activeTask="QuangTube";
 private QuangCarVoice voice;
 private LinearLayout voicePanel;
 private TextView voiceStatus;
 private Runnable resumeVoice;
 private String voiceSource="";
 private final java.util.Map<String,java.util.List<android.media.browse.MediaBrowser.MediaItem>> libraryCache=new java.util.HashMap<>();
 private LinearLayout audioPanel;
 private QuangGeckoBrowser.Listener browserListener;
 private QuangGeckoBrowser browser;
 private LegacyParkedSensors sensors;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private String lastGate="";
 private final java.util.Map<String,String> diagnostics=new java.util.HashMap<>();
 private boolean wasAllowed,restoreVideo,firstResume=true;
 private boolean libraryOpen=true,destroyed,pendingTask;private String pendingTaskUrl;
 private int libraryRequest;
 private String libraryParent="root";
 private final Runnable poll=new Runnable(){public void run(){if(sensors!=null)sensors.monitor.tick(SystemClock.uptimeMillis());if(restoreVideo&&allowed()&&!searching&&voicePanel.getVisibility()!=View.VISIBLE)updateGate();else updateNowPlaying();handler.postDelayed(this,1000);}};
 @Override public void onCreate(Bundle saved){
  super.onCreate(saved);QuangAutoDiagnostics.record(this,"activity.onCreate.nativeGecko",null);setIgnoreConfigChanges(0xffffffff);
  try{getCarUiController().getStatusBarController().hideAppHeader();getCarUiController().getMenuController().hideMenuButton();}catch(RuntimeException ignored){}
  root=new LinearLayout(this);root.setBackgroundColor(0xff0b111a);root.setOrientation(LinearLayout.VERTICAL);
  rail=new LinearLayout(this);rail.setOrientation(LinearLayout.HORIZONTAL);rail.setPadding(dp(4),dp(2),dp(4),dp(2));
  task("QuangTube",MAY+"tube");task("QuangTV",MAY);task("Podcast",MAY+"iptv?tab=podcast");task("Radio",MAY+"iptv?tab=radio");task("Private",MAY+"iptv?tab=private");task("Trình duyệt",null);
  Button history=new Button(this);history.setText("Đã nghe");history.setOnClickListener(v->showAudioLibrary("aa:history"));styleButton(history);rail.addView(history,new LinearLayout.LayoutParams(dp(96),dp(52)));
  HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setHorizontalScrollBarEnabled(false);scroll.addView(rail);root.addView(scroll,new LinearLayout.LayoutParams(-1,dp(56)));taskStrip=scroll;
  utility=new LinearLayout(this);utility.setPadding(dp(8),dp(4),dp(8),dp(4));utility.setBackgroundColor(0xff101b24);
  utility.addView(microphone(()->startVoice(voiceScope())),new LinearLayout.LayoutParams(0,dp(64),1));
  Button search=action("Tìm","Tìm nội dung",()->startSearch());search.setTextSize(20);utility.addView(search,new LinearLayout.LayoutParams(0,dp(64),1));
  fullButton=action("Toàn màn","Toàn màn ứng dụng",()->expandApplication());fullButton.setTextSize(20);utility.addView(fullButton,new LinearLayout.LayoutParams(0,dp(64),1));
  browserListener=new QuangGeckoBrowser.Listener(){public void fullscreen(boolean full){fullscreen=full;refreshSeekControls();taskStrip.setVisibility(full?View.GONE:View.VISIBLE);utility.setVisibility(full?View.GONE:View.VISIBLE);}public void searchRequested(){startSearch();}public void voiceSearchRequested(){startVoice("aa:tube");}};
  content=new FrameLayout(this);root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
  createAudioPanel();
  content.addView(audioPanel,new FrameLayout.LayoutParams(-1,-1));
  voice=new QuangCarVoice(this,new QuangCarVoice.Listener(){public void status(String text){voiceStatus.setText(text);}public void result(String text,boolean complete){voiceResult(text,complete);}public void error(String text){voiceStatus.setText(text);resumeVoice();}});
  voicePanel=new LinearLayout(this);voicePanel.setOrientation(LinearLayout.VERTICAL);voicePanel.setGravity(Gravity.CENTER);voicePanel.setPadding(dp(28),dp(28),dp(28),dp(28));voicePanel.setBackground(background(0xff101b24,20));voiceStatus=label("Đang mở micro…",22,Color.WHITE);voiceStatus.setMaxLines(4);voiceStatus.setGravity(Gravity.CENTER);voicePanel.addView(voiceStatus,new LinearLayout.LayoutParams(-1,dp(140)));LinearLayout voiceActions=new LinearLayout(this);voiceActions.addView(microphone(()->startVoice(voiceSource)),new LinearLayout.LayoutParams(0,dp(64),1));((Button)voiceActions.getChildAt(0)).setText("Nói lại");voiceActions.addView(action("Tìm ngay","Tìm câu vừa nhận",()->voice.submitDraft()),new LinearLayout.LayoutParams(0,dp(64),1));voiceActions.addView(action("Đóng","Hủy tìm giọng nói",()->cancelVoice()),new LinearLayout.LayoutParams(0,dp(64),1));voicePanel.addView(voiceActions,new LinearLayout.LayoutParams(-1,dp(64)));FrameLayout.LayoutParams vp=new FrameLayout.LayoutParams(-1,-1);content.addView(voicePanel,vp);voicePanel.setVisibility(View.GONE);
  createSeekControls();
  root.addView(utility,new LinearLayout.LayoutParams(-1,dp(72)));
  setContentView(root);
  getCarUiController().getSearchController().setSearchCallback(new SearchCallback(){
   public void onSearchItemSelected(SearchItem item){String query=item.getExtras()==null?String.valueOf(item.getTitle()):item.getExtras().getString("query",String.valueOf(item.getTitle()));submitSearch(query);}
   public void onSearchTextChanged(String text){queueSuggestions(text);}
   public boolean onSearchSubmitted(String text){submitSearch(text);return true;}
  });
  sensors=new LegacyParkedSensors(this,new ParkedSensorMonitor.Listener(){
   public void changed(){updateGate();}
   public void trace(String key,String value){if(!value.equals(diagnostics.put(key,value)))QuangAutoDiagnostics.record(QuangAutoActivity.this,key+"="+value,null);}
  });
  showAudioLibrary("aa:tube");
 }
 private ListView audioList;
 private android.graphics.drawable.GradientDrawable background(int color,int radius){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 private TextView label(String text,int size,int color){TextView v=new TextView(this);v.setText(text);v.setTextSize(size);v.setTextColor(color);v.setMaxLines(1);v.setEllipsize(android.text.TextUtils.TruncateAt.END);return v;}
 private Button action(String text,String description,Runnable run){Button b=new Button(this);b.setText(text);b.setContentDescription(description);styleButton(b);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(8),0,dp(8),0);b.setOnClickListener(v->run.run());return b;}
 private Button microphone(Runnable run){Button b=action("Nói","Tìm bằng giọng nói",run);b.setTextSize(20);b.setCompoundDrawablePadding(dp(8));android.graphics.drawable.Drawable icon=new android.graphics.drawable.Drawable(){private final android.graphics.Paint paint=new android.graphics.Paint(3);public void draw(android.graphics.Canvas canvas){canvas.save();canvas.translate(getBounds().left,getBounds().top);canvas.scale(getBounds().width()/32f,getBounds().height()/32f);paint.setColor(0xff8ae4d1);paint.setStyle(android.graphics.Paint.Style.STROKE);paint.setStrokeWidth(2.5f);paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);canvas.drawRoundRect(11,2,21,19,5,5,paint);canvas.drawArc(new android.graphics.RectF(6,9,26,25),0,180,false,paint);canvas.drawLine(16,25,16,30,paint);canvas.drawLine(11,30,21,30,paint);canvas.restore();}public void setAlpha(int value){paint.setAlpha(value);}public void setColorFilter(android.graphics.ColorFilter value){paint.setColorFilter(value);}public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}};icon.setBounds(0,0,dp(32),dp(32));b.setCompoundDrawables(icon,null,null,null);return b;}
 private void expandApplication(){if(!allowed())return;if(libraryOpen||browser==null){if("Trình duyệt".equals(activeTask)){libraryOpen=false;open(null);}else showCurrentVideo();}if(browser!=null)browser.enterFullscreen();}
 private void createAudioPanel(){
  audioPanel=new LinearLayout(this);audioPanel.setOrientation(LinearLayout.VERTICAL);audioPanel.setBackgroundColor(0xff101114);audioPanel.setPadding(dp(16),dp(6),dp(16),dp(8));
  LinearLayout heading=new LinearLayout(this);heading.setGravity(Gravity.CENTER_VERTICAL);
  heading.addView(action("‹","Quay lại danh mục",()->libraryBack()),new LinearLayout.LayoutParams(dp(48),dp(48)));
  libraryTitle=label("Khám phá",22,Color.WHITE);libraryTitle.setTypeface(null,android.graphics.Typeface.BOLD);libraryTitle.setPadding(dp(12),0,0,0);heading.addView(libraryTitle,new LinearLayout.LayoutParams(0,dp(48),1));
  videoButton=action("Xem video","Trở lại video khi AA cho phép",()->showCurrentVideo());heading.addView(videoButton,new LinearLayout.LayoutParams(dp(104),dp(48)));
  audioPanel.addView(heading);gateStatus=label("Đang chờ AA…",13,0xff8ae4d1);audioPanel.addView(gateStatus,new LinearLayout.LayoutParams(-1,dp(28)));
  blocked=label("Chọn QuangTube, TV, Radio hoặc Podcast",13,0xffa9adb7);blocked.setPadding(dp(12),dp(2),dp(12),dp(4));audioPanel.addView(blocked,new LinearLayout.LayoutParams(-1,dp(28)));
  loading=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);loading.setIndeterminate(true);loading.setVisibility(View.INVISIBLE);audioPanel.addView(loading,new LinearLayout.LayoutParams(-1,dp(3)));
  audioList=new ListView(this);audioList.setDivider(null);audioList.setDrawSelectorOnTop(true);audioList.setSelector(new android.graphics.drawable.ColorDrawable(0x338ae4d1));audioList.setCacheColorHint(Color.TRANSPARENT);audioList.setPadding(0,dp(4),0,dp(4));audioList.setClipToPadding(false);audioPanel.addView(audioList,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout mini=new LinearLayout(this);mini.setGravity(Gravity.CENTER_VERTICAL);mini.setPadding(dp(12),dp(4),dp(4),dp(4));mini.setBackground(background(0xff24262c,16));
  TextView disc=label("♫",28,0xff8ae4d1);disc.setGravity(Gravity.CENTER);FrameLayout art=new FrameLayout(this);art.setBackground(background(0xff29323f,10));art.setClipToOutline(true);art.addView(disc,new FrameLayout.LayoutParams(-1,-1));nowArt=new ImageView(this);nowArt.setScaleType(ImageView.ScaleType.CENTER_CROP);art.addView(nowArt,new FrameLayout.LayoutParams(-1,-1));mini.addView(art,new LinearLayout.LayoutParams(dp(52),dp(52)));
  LinearLayout info=new LinearLayout(this);info.setOrientation(LinearLayout.VERTICAL);info.setPadding(dp(10),0,dp(8),0);nowTitle=label("Chọn bài để nghe",16,Color.WHITE);nowTitle.setTypeface(null,android.graphics.Typeface.BOLD);nowSubtitle=label("QuangTube · TV · Radio · Podcast",12,0xffa9adb7);info.addView(nowTitle);info.addView(nowSubtitle);mini.addView(info,new LinearLayout.LayoutParams(0,-2,1));
  mini.addView(action("|‹","Bài trước",()->skipTrack(-1)),new LinearLayout.LayoutParams(dp(52),dp(56)));
  playButton=action("▶","Phát hoặc tạm dừng",()->QuangCarMediaService.toggle());mini.addView(playButton,new LinearLayout.LayoutParams(dp(60),dp(56)));
  mini.addView(action("›|","Bài tiếp theo",()->skipTrack(1)),new LinearLayout.LayoutParams(dp(52),dp(56)));
  mini.addView(action("■","Dừng phát",()->QuangCarMediaService.stopCurrent()),new LinearLayout.LayoutParams(dp(48),dp(56)));audioPanel.addView(mini,new LinearLayout.LayoutParams(-1,dp(72)));
 }
 private void createSeekControls() {
  seekControls=new LinearLayout(this);
  seekControls.setOrientation(LinearLayout.VERTICAL);
  seekControls.setBackgroundColor(0xff101b24);
  LinearLayout timeline=new LinearLayout(this);
  timeline.setGravity(Gravity.CENTER_VERTICAL);
  seekTime=label("",16,Color.WHITE);
  seekTime.setGravity(Gravity.CENTER);
  timeline.addView(seekTime,new LinearLayout.LayoutParams(dp(106),dp(44)));
  seekBar=new SeekBar(this);
  seekBar.setMax(1000);
  seekBar.setContentDescription("Vị trí phát");
  timeline.addView(seekBar,new LinearLayout.LayoutParams(0,dp(44),1));
  seekTarget=label("",16,0xff8ae4d1);
  seekTarget.setGravity(Gravity.CENTER);
  seekTarget.setVisibility(View.INVISIBLE);
  timeline.addView(seekTarget,new LinearLayout.LayoutParams(dp(112),dp(44)));
  seekControls.addView(timeline,new LinearLayout.LayoutParams(-1,dp(44)));

  LinearLayout transport=new LinearLayout(this);
  transport.addView(action("|‹","Bài trước",()->skipTrack(-1)),new LinearLayout.LayoutParams(0,dp(48),1));
  transport.addView(action("−15 s","Lùi 15 giây",()->QuangCarMediaService.seekBy(-15000)),new LinearLayout.LayoutParams(0,dp(48),1));
  transportPlay=action("▶","Phát hoặc tạm dừng",()->QuangCarMediaService.toggle());
  transport.addView(transportPlay,new LinearLayout.LayoutParams(0,dp(48),1));
  transport.addView(action("+15 s","Tiến 15 giây",()->QuangCarMediaService.seekBy(15000)),new LinearLayout.LayoutParams(0,dp(48),1));
  transport.addView(action("›|","Bài tiếp theo",()->skipTrack(1)),new LinearLayout.LayoutParams(0,dp(48),1));
  seekControls.addView(transport,new LinearLayout.LayoutParams(-1,dp(48)));
  seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
   private String track="";
   public void onStartTrackingTouch(SeekBar bar){seeking=true;track=QuangCarMediaService.currentMediaId();}
   public void onProgressChanged(SeekBar bar,int value,boolean user){
    if(!user)return;
    long total=QuangCarMediaService.seekDuration();
    long destination=total*value/1000;
    seekTarget.setText("Tới "+formatTime(destination));
    seekTarget.setVisibility(seeking?View.VISIBLE:View.INVISIBLE);
    if(!seeking)QuangCarMediaService.seekTo(destination);
   }
   public void onStopTrackingTouch(SeekBar bar){
    seeking=false;
    seekTarget.setVisibility(View.INVISIBLE);
    if(track.equals(QuangCarMediaService.currentMediaId()))QuangCarMediaService.seekTo(QuangCarMediaService.seekDuration()*bar.getProgress()/1000);
    refreshSeekControls();
   }
  });
  root.addView(seekControls,new LinearLayout.LayoutParams(-1,dp(92)));
  seekControls.setVisibility(View.GONE);
 }
 private static String formatTime(long ms) {
  long seconds=ms/1000;
  return String.format(java.util.Locale.ROOT,"%d:%02d",seconds/60,seconds%60);
 }
 private void refreshSeekControls() {
  if(seekControls==null)return;
  long total=QuangCarMediaService.seekDuration();
  seekControls.setVisibility(!fullscreen&&total>0?View.VISIBLE:View.GONE);
  if(total<=0||fullscreen)return;
  transportPlay.setText(QuangCarMediaService.isPlaying()?"Ⅱ":"▶");
  long position=QuangCarMediaService.seekPosition();
  if(!seeking)seekBar.setProgress((int)(position*1000/total));
  String time=formatTime(position)+" / "+formatTime(total);
  if(!time.contentEquals(seekTime.getText()))seekTime.setText(time);
 }
 private void updateNowPlaying(){if(nowTitle==null)return;refreshSeekControls();String title=QuangCarMediaService.currentTitle();boolean playing=QuangCarMediaService.isPlaying();nowTitle.setText(title==null||title.trim().isEmpty()?"Chọn bài để nghe":title);nowSubtitle.setText(playing?"Đang phát âm thanh":"Sẵn sàng phát");playButton.setText(playing?"Ⅱ":"▶");String id=QuangCarMediaService.currentMediaId();if(!artworkId.equals(id)){artworkId=id;nowArt.setImageDrawable(null);QuangCarArtwork.load(nowArt,id.startsWith("tube:")?"https://i.ytimg.com/vi/"+id.substring(5)+"/hqdefault.jpg":"");}}
 private void libraryBack(){if(libraryParent.startsWith("aa:podcast:"))showAudioLibrary("aa:podcast");else if("aa:history".equals(libraryParent))showAudioLibrary("aa:tube");else if(!"root".equals(libraryParent))showAudioLibrary(null);else if(allowed()){libraryOpen=false;updateGate();}}
 private String groupTitle(){return "aa:tube".equals(libraryParent)?"Dành cho bạn":"aa:history".equals(libraryParent)?"Đã nghe":"aa:tv".equals(libraryParent)?"Truyền hình":"aa:radio".equals(libraryParent)?"Radio":libraryParent.startsWith("aa:podcast")?"Podcast":"search".equals(libraryParent)?"Kết quả tìm kiếm":"Khám phá";}
 private void startSearch(){if(!allowed()&&("Trình duyệt".equals(activeTask)||"Private".equals(activeTask))){gateStatus.setText("AA đang hạn chế mục này; không gửi nội dung sang tìm kiếm âm thanh.");return;}cancelVoice();try{searching=true;getCarUiController().getStatusBarController().showAppHeader();getCarUiController().getSearchController().showSearchBox();getCarUiController().getSearchController().setSearchHint("Tìm bài, nghệ sĩ, kênh…");getCarUiController().getSearchController().startSearch("");}catch(RuntimeException error){blocked.setText("Dùng micro hoặc tìm kiếm của Android Auto.");}}
 private String voiceScope(){if(libraryOpen){if(libraryParent.equals("aa:history"))return "aa:tube";if(libraryParent.startsWith("aa:podcast"))return "aa:podcast";if(java.util.Arrays.asList("aa:tv","aa:tube","aa:radio").contains(libraryParent))return libraryParent;}return "QuangTube".equals(activeTask)?"aa:tube":"Radio".equals(activeTask)?"aa:radio":"Podcast".equals(activeTask)?"aa:podcast":"QuangTV".equals(activeTask)?"aa:tv":"";}
 private void startVoice(String source){voiceSource=source;if(source.isEmpty()){voicePanel.setVisibility(View.VISIBLE);voicePanel.bringToFront();voiceStatus.setText("Micro hỗ trợ QuangTube, TV, Radio và Podcast; không gửi tìm kiếm riêng tư.");return;}if(voicePanel.getVisibility()==View.VISIBLE){voice.cancel();voicePanel.setVisibility(View.GONE);}searching=false;suggestRequest++;libraryRequest++;getCarUiController().getSearchController().stopSearch();getCarUiController().getSearchController().hideSearchBox();getCarUiController().getStatusBarController().hideAppHeader();voiceSource=source;voicePanel.setVisibility(View.VISIBLE);voicePanel.bringToFront();if(resumeVoice==null)resumeVoice=QuangCarMediaService.pauseForVoice();voice.start();}
 private void resumeVoice(){if(resumeVoice!=null){Runnable old=resumeVoice;resumeVoice=null;old.run();}}
 private void cancelVoice(){if(voice!=null)voice.cancel();if(voicePanel!=null)voicePanel.setVisibility(View.GONE);resumeVoice();}
 private void voiceResult(String raw,boolean complete){voicePanel.setVisibility(View.GONE);QuangVoiceQuery query=QuangVoiceQuery.parse(raw,voiceSource);
  if(complete)switch(query.action){case "pause":resumeVoice=null;return;case "stop":resumeVoice=null;QuangCarMediaService.stopCurrent();return;case "resume":resumeVoice=null;QuangCarMediaService.playCurrentFromUi();return;case "next":resumeVoice=null;skipTrack(1);return;case "previous":resumeVoice=null;skipTrack(-1);return;default:break;}
  if(query.query.isEmpty()){resumeVoice();return;}libraryOpen=true;libraryParent="search";libraryTitle.setText("Kết quả giọng nói");blocked.setText("Đang tìm “"+query.query+"”…");loading.setVisibility(View.VISIBLE);final int request=++libraryRequest;updateGate();
  QuangCarMediaService.search(this,query.query,query.source,items->{if(destroyed||request!=libraryRequest)return;displayAudioItems(items);if(complete&&query.action.equals("play")){for(android.media.browse.MediaBrowser.MediaItem item:items)if(item.isPlayable()){resumeVoice=null;QuangCarMediaService.selectChannel(this,item.getMediaId());return;}}resumeVoice();});
 }
 private void queueSuggestions(String raw){final int request=++suggestRequest;if(suggestTask!=null)handler.removeCallbacks(suggestTask);String query=raw==null?"":raw.trim();getCarUiController().getSearchController().setSearchItems(java.util.Collections.emptyList());if((allowed()&&!libraryOpen&&("Private".equals(activeTask)||"Trình duyệt".equals(activeTask)))||!searching||query.length()<2||query.length()>100||query.contains("://"))return;
  suggestTask=()->QuangAutoAudioBridge.suggest(query,rows->{if(destroyed||!searching||request!=suggestRequest)return;java.util.ArrayList<SearchItem> hints=new java.util.ArrayList<>();for(String text:rows){Bundle extra=new Bundle();extra.putString("query",text);hints.add(new SearchItem.Builder().setTitle(text).setSubtitle("Gợi ý tìm kiếm").setExtras(extra).build());}getCarUiController().getSearchController().setSearchItems(hints);});handler.postDelayed(suggestTask,300);
 }
 private void submitSearch(String raw){String text=raw==null?"":raw.trim();if(text.isEmpty())return;searching=false;suggestRequest++;if(suggestTask!=null)handler.removeCallbacks(suggestTask);getCarUiController().getSearchController().stopSearch();getCarUiController().getSearchController().hideSearchBox();getCarUiController().getStatusBarController().hideAppHeader();
  if(allowed()&&!libraryOpen&&browser!=null){browser.submitSearch(text);return;}libraryOpen=true;libraryParent="search";final int request=++libraryRequest;libraryTitle.setText("Kết quả tìm kiếm");blocked.setText("Đang tìm “"+text+"”…");loading.setVisibility(View.VISIBLE);updateGate();QuangCarMediaService.search(this,text,items->{if(!destroyed&&request==libraryRequest)displayAudioItems(items);});
 }
 private void showAudioLibrary(String parent){
  libraryOpen=true;libraryParent=parent==null?"root":parent;final int request=++libraryRequest;
  libraryTitle.setText(groupTitle());java.util.List<android.media.browse.MediaBrowser.MediaItem> cached=libraryCache.get(libraryParent);if(cached!=null)displayAudioItems(cached);else{audioList.setAdapter(null);blocked.setVisibility(View.VISIBLE);blocked.setText("Đang tải nội dung…");}loading.setVisibility(View.VISIBLE);updateGate();
  QuangCarMediaService.chooseChildren(this,parent,items->{if(!destroyed&&request==libraryRequest){if(!items.isEmpty())libraryCache.put(libraryParent,items);if(!items.isEmpty()||cached==null)displayAudioItems(items);else loading.setVisibility(View.INVISIBLE);}});
 }
 private View mediaRow(android.media.browse.MediaBrowser.MediaItem item){
  android.media.MediaDescription description=item.getDescription();String id=item.getMediaId(),title=String.valueOf(description.getTitle());
  LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(10),dp(6),dp(10),dp(6));row.setBackground(background(0xff17191f,12));row.setMinimumHeight(dp(88));
  FrameLayout cover=new FrameLayout(this);cover.setBackground(background(0xff29323f,12));cover.setClipToOutline(true);TextView icon=label(item.isBrowsable()?"▤":id.startsWith("tube:")?"▶":id.startsWith("aa:radio:")?"FM":"♫",24,0xff8ae4d1);icon.setGravity(Gravity.CENTER);cover.addView(icon,new FrameLayout.LayoutParams(-1,-1));
  ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);cover.addView(image,new FrameLayout.LayoutParams(-1,-1));row.addView(cover,new LinearLayout.LayoutParams(dp(72),dp(72)));
  String art=description.getIconUri()==null?"":description.getIconUri().toString();if(id.startsWith("tube:")&&id.substring(5).matches("[A-Za-z0-9_-]{11}"))art="https://i.ytimg.com/vi/"+id.substring(5)+"/hqdefault.jpg";QuangCarArtwork.load(image,art);
  LinearLayout info=new LinearLayout(this);info.setOrientation(LinearLayout.VERTICAL);info.setPadding(dp(16),0,dp(12),0);TextView name=label(title,18,Color.WHITE);name.setTypeface(null,android.graphics.Typeface.BOLD);info.addView(name);
  Bundle extras=description.getExtras();String subtitle=description.getSubtitle()==null?"":description.getSubtitle().toString();if(subtitle.isEmpty()&&extras!=null)subtitle=extras.getString("author","");if(subtitle.isEmpty())subtitle=item.isBrowsable()?"Mở danh sách":id.startsWith("tube:")?"QuangTube":id.startsWith("aa:radio:")?"Radio":id.startsWith("aa:episode:")?"Podcast":"Truyền hình";
  Object duration=extras==null?null:extras.get("durationMs");if(duration instanceof Number&&((Number)duration).longValue()>0){long seconds=((Number)duration).longValue()/1000;subtitle+="  ·  "+(seconds/60)+":"+String.format(java.util.Locale.ROOT,"%02d",seconds%60);}TextView detail=label(subtitle,13,0xffa9adb7);detail.setPadding(0,dp(6),0,0);info.addView(detail);row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
  TextView end=label(item.isBrowsable()?"›":"▶",22,0xffdce3ee);end.setGravity(Gravity.CENTER);row.addView(end,new LinearLayout.LayoutParams(dp(44),dp(48)));row.setContentDescription(title+", "+subtitle);return row;
 }
 private void displayAudioItems(java.util.List<android.media.browse.MediaBrowser.MediaItem> items){
  loading.setVisibility(View.INVISIBLE);libraryTitle.setText(groupTitle());blocked.setVisibility(items.isEmpty()?View.VISIBLE:View.GONE);
  blocked.setText("Chưa tải được nội dung. Chạm danh mục để thử lại.");
  final java.util.List<android.media.browse.MediaBrowser.MediaItem> visibleItems;
  if("aa:tube".equals(libraryParent)){
   visibleItems=new java.util.ArrayList<>(items);
   visibleItems.removeIf(item->"aa:history".equals(item.getMediaId()));
  }else visibleItems=items;
  audioList.setAdapter(new BaseAdapter(){public int getCount(){return visibleItems.size();}public Object getItem(int p){return visibleItems.get(p);}public long getItemId(int p){return p;}public View getView(int p,View v,android.view.ViewGroup group){LinearLayout wrap=new LinearLayout(QuangAutoActivity.this);wrap.setPadding(0,0,0,dp(6));wrap.addView(mediaRow(visibleItems.get(p)),new LinearLayout.LayoutParams(-1,dp(88)));return wrap;}});
  audioList.setOnItemClickListener((list,row,index,id)->{android.media.browse.MediaBrowser.MediaItem item=visibleItems.get(index);if(item.isBrowsable())showAudioLibrary(item.getMediaId());else{QuangCarMediaService.setSelectedQueue(visibleItems);restoreVideo=!allowed()&&(item.getMediaId().startsWith("tube:")||item.getMediaId().startsWith("http"));if(allowed()&&showVideoItem(item.getMediaId(),String.valueOf(item.getDescription().getTitle())))return;QuangCarMediaService.selectChannel(this,item.getMediaId());nowTitle.setText(item.getDescription().getTitle());nowSubtitle.setText("Đang mở…");}});
 }
 private android.graphics.drawable.StateListDrawable buttonBackground(int color){android.graphics.drawable.StateListDrawable state=new android.graphics.drawable.StateListDrawable();state.addState(new int[]{android.R.attr.state_pressed},background(0xff465a58,16));state.addState(new int[]{android.R.attr.state_focused},background(0xff465a58,16));state.addState(new int[]{},background(color,16));return state;}
 private void styleButton(Button b){b.setAllCaps(false);b.setTextSize(15);b.setTextColor(0xff8ae4d1);b.setBackground(buttonBackground(0xff252830));}
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private void task(String title,String url){Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(15);b.setTextColor(0xff8ae4d1);b.setBackground(buttonBackground(0xff252830));b.setOnClickListener(v->{cancelVoice();pendingTask=false;restoreVideo=false;activeTask=title;for(int i=0;i<rail.getChildCount();i++){View child=rail.getChildAt(i);if(child instanceof Button)child.setBackground(buttonBackground(child==b?0xff38504b:0xff252830));}getCarUiController().getSearchController().hideSearchBox();getCarUiController().getStatusBarController().hideAppHeader();if("QuangTube".equals(title)){showAudioLibrary("aa:tube");return;}if(!allowed()){String group="QuangTV".equals(title)?"aa:tv":"QuangTube".equals(title)?"aa:tube":"Radio".equals(title)?"aa:radio":"Podcast".equals(title)?"aa:podcast":null;if(group!=null)showAudioLibrary(group);else{pendingTask=true;pendingTaskUrl=url;libraryOpen=true;updateGate();}}else{libraryOpen=false;open(url);}});rail.addView(b,new LinearLayout.LayoutParams(dp(108),dp(52)));}
 private boolean allowed(){return sensors!=null&&sensors.monitor.allowed();}
 private void open(String url){
  if(!allowed()){updateGate();return;}
  if(browser!=null){browser.close();content.removeView(browser);browser=null;}
  QuangGeckoBrowser retained=QuangCarMediaService.takeRetained();
  if(retained!=null&&((MAY+"tube").equals(url)?retained.isTubePage():MAY.equals(url)&&!retained.isTubePage()))browser=retained;
  boolean restored=browser!=null;
  if(!restored)browser=new QuangGeckoBrowser(new android.view.ContextThemeWrapper(getApplicationContext(),android.R.style.Theme_Material_NoActionBar),url!=null,browserListener,true);
  else browser.attachCarListener(browserListener);
  content.addView(browser,0,new FrameLayout.LayoutParams(-1,-1));
  if(!restored&&url!=null)browser.navigate(url);updateGate();
 }

 private void skipTrack(int direction){
  QuangCarMediaService.skip(direction,item->{
   if(destroyed)return false;
   String id=item.getMediaId();
   if(allowed())return showVideoItem(id,String.valueOf(item.getDescription().getTitle()));
   restoreVideo=id.startsWith("tube:")||id.startsWith("http://")||id.startsWith("https://");
   return false;
  });
 }
 private boolean showVideoItem(String id,String title){if(!allowed())return false;if(id.startsWith("tube:")){activeTask="QuangTube";libraryOpen=false;if(browser==null||!browser.isTubePage())open(MAY+"tube");else updateGate();browser.openTube(id.substring(5),QuangAutoAudioBridge.resumePosition(this,id.substring(5)));return true;}if(id.startsWith("http://")||id.startsWith("https://")){activeTask="QuangTV";libraryOpen=false;open(MAY);browser.selectCarChannel(title);return true;}return false;}
 private static boolean currentHasVideo(){
  String id=QuangCarMediaService.currentMediaId();
  return id.startsWith("tube:")||id.startsWith("http://")||id.startsWith("https://");
 }
 private void showCurrentVideo(){if(!allowed())return;
  if(browser==null){
   QuangGeckoBrowser retained=QuangCarMediaService.takeRetained();
   if(retained!=null&&retained.isTubePage()&&QuangCarMediaService.canRestoreVideo(retained)){
    activeTask="QuangTube";libraryOpen=false;open(MAY+"tube");return;
   }
  }if(browser!=null&&QuangCarMediaService.canRestoreVideo(browser)){libraryOpen=false;updateGate();return;}if("Trình duyệt".equals(activeTask)){libraryOpen=false;open(null);return;}if(showVideoItem(QuangCarMediaService.currentMediaId(),String.valueOf(QuangCarMediaService.currentTitle())))return;libraryOpen=false;open("QuangTube".equals(activeTask)?MAY+"tube":MAY);}
 private void updateGate(){
  if(blocked==null)return;
  boolean allow=allowed();if(!allow&&browser!=null){browser.setCarPresentation(false);browser.exitFullscreen();}if(allow&&pendingTask){pendingTask=false;libraryOpen=false;cancelVoice();open(pendingTaskUrl);return;}String gate=sensors==null?"connecting":sensors.monitor.reason();
  fullButton.setEnabled(allow);fullButton.setText("Toàn màn");fullButton.setVisibility(allow?View.VISIBLE:View.GONE);videoButton.setText("Trình duyệt".equals(activeTask)?"Mở Mây":"Xem video");videoButton.setVisibility(allow?View.VISIBLE:View.GONE);gateStatus.setVisibility(allow?View.GONE:View.VISIBLE);gateStatus.setText(allow?"":"restricted".equals(gate)?("Trình duyệt".equals(activeTask)?"AA đang hạn chế trình duyệt · Chưa mở trang":"AA đang cấm video · Tiếp tục chọn nội dung âm thanh"):"Đang chờ trạng thái AA cho phép video");
  boolean beganMoving=wasAllowed&&!allow&&!"stopped".equals(gate);wasAllowed=allow;
  if(allow&&restoreVideo&&!searching&&voicePanel.getVisibility()!=View.VISIBLE){restoreVideo=false;showCurrentVideo();return;}
  if(beganMoving&&!libraryOpen){restoreVideo=true;showAudioLibrary(QuangCarMediaService.currentGroup());return;}
  if(!gate.equals(lastGate)){lastGate=gate;QuangAutoDiagnostics.record(this,"gate="+gate,null);}
  if(!libraryOpen)blocked.setText("waiting-for-status".equals(gate)||"connecting".equals(gate)?"Đang chờ trạng thái đỗ · Có thể chọn nội dung âm thanh":"Chọn một danh mục để nghe");
  updateNowPlaying();
  audioPanel.setVisibility(allow&&!libraryOpen?View.GONE:View.VISIBLE);
  if(browser!=null){
   boolean showVideo=allow&&!libraryOpen;
   browser.setCarPresentation(showVideo);
   // Keep the existing audio source through a driving-state transition.
   if(showVideo)QuangCarMediaService.resumeParkedTube(browser);
  }
  if(allow&&!libraryOpen&&browser==null&&content!=null)open("QuangTube".equals(activeTask)?MAY+"tube":MAY);
 }
 @Override public void onResume(){super.onResume();if(firstResume){firstResume=false;restoreVideo=currentHasVideo()&&QuangCarMediaService.isPlaying();}handler.removeCallbacks(poll);if(sensors!=null)sensors.monitor.resume();handler.post(poll);}
 @Override public void onStop(){cancelVoice();if(browser!=null){if(!libraryOpen&&currentHasVideo()&&QuangCarMediaService.isPlaying()){restoreVideo=true;libraryOpen=true;}QuangCarMediaService.enterAudioOnly(browser);browser.setCarPresentation(false);browser.setActive(false);}handler.removeCallbacks(poll);if(sensors!=null)sensors.monitor.stop();super.onStop();}
 @Override public void onBackPressed(){if(voicePanel!=null&&voicePanel.getVisibility()==View.VISIBLE){cancelVoice();return;}if(libraryOpen){libraryBack();return;}if(browser!=null&&browser.back())return;super.onBackPressed();}
 @Override public void onDestroy(){destroyed=true;if(voice!=null)voice.close();resumeVoice=null;searching=false;suggestRequest++;libraryRequest++;handler.removeCallbacksAndMessages(null);if(sensors!=null)sensors.monitor.stop();if(browser!=null&&!browser.retainForAudio())browser.close();browser=null;browserListener=null;super.onDestroy();}
}
