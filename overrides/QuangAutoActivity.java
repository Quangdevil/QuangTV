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
 private LinearLayout root,rail;
 private FrameLayout content;
 private TextView blocked;
 private LinearLayout audioPanel;
 private QuangGeckoBrowser.Listener browserListener;
 private QuangGeckoBrowser browser;
 private LegacyParkedSensors sensors;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private String lastGate="";
 private boolean wasAllowed;
 private boolean libraryOpen,destroyed;
 private int libraryRequest;
 private String libraryParent="root";
 private final Runnable poll=new Runnable(){public void run(){if(sensors!=null)sensors.monitor.tick(SystemClock.uptimeMillis());handler.postDelayed(this,1000);}};
 @Override public void onCreate(Bundle saved){
  super.onCreate(saved);QuangAutoDiagnostics.record(this,"activity.onCreate.nativeGecko",null);setIgnoreConfigChanges(0xffffffff);
  try{getCarUiController().getStatusBarController().hideAppHeader();getCarUiController().getMenuController().hideMenuButton();}catch(RuntimeException ignored){}
  root=new LinearLayout(this);root.setBackgroundColor(0xff0b111a);root.setOrientation(LinearLayout.VERTICAL);
  rail=new LinearLayout(this);rail.setOrientation(LinearLayout.HORIZONTAL);rail.setPadding(dp(4),dp(2),dp(4),dp(2));
  task("QuangTV",MAY);task("QuangTube",MAY+"tube");task("Podcast",MAY+"iptv?tab=podcast");task("Radio",MAY+"iptv?tab=radio");task("Private",MAY+"iptv?tab=private");task("Trình duyệt",null);
  Button history=new Button(this);history.setText("Đã nghe / tiếp tục");history.setOnClickListener(v->showAudioLibrary("aa:history"));styleButton(history);rail.addView(history,new LinearLayout.LayoutParams(dp(150),dp(52)));
  HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setHorizontalScrollBarEnabled(false);scroll.addView(rail);root.addView(scroll,new LinearLayout.LayoutParams(-1,dp(56)));
  Button search=new Button(this);search.setText("Tìm / URL");search.setAllCaps(false);search.setTextColor(0xff8ae4d1);search.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff14232d));search.setOnClickListener(v->startSearch());rail.addView(search,new LinearLayout.LayoutParams(dp(110),dp(52)));
  Button expand=new Button(this);expand.setText("Toàn màn ứng dụng");expand.setAllCaps(false);expand.setTextSize(13);expand.setTextColor(0xff8ae4d1);expand.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff14232d));expand.setOnClickListener(v->{if(allowed()&&browser!=null)browser.enterFullscreen();});rail.addView(expand,new LinearLayout.LayoutParams(dp(160),dp(52)));
  browserListener=new QuangGeckoBrowser.Listener(){public void fullscreen(boolean full){if(rail.getParent() instanceof View)((View)rail.getParent()).setVisibility(full?View.GONE:View.VISIBLE);}public void searchRequested(){startSearch();}};
  content=new FrameLayout(this);root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
  blocked=new TextView(this);blocked.setBackgroundColor(0xff0b111a);blocked.setTextColor(Color.WHITE);blocked.setTextSize(20);blocked.setGravity(Gravity.CENTER);blocked.setText("Chỉ mở nội dung khi xe đã đỗ.\nĐang chờ trạng thái từ Android Auto…");audioPanel=new LinearLayout(this);audioPanel.setOrientation(LinearLayout.VERTICAL);audioPanel.setGravity(Gravity.CENTER);audioPanel.setBackgroundColor(0xff0b111a);audioPanel.addView(blocked,new LinearLayout.LayoutParams(-1,dp(84)));
  LinearLayout transport=new LinearLayout(this);audioPanel.addView(transport);
  Button previous=new Button(this);previous.setText("◀ Trước");styleButton(previous);previous.setOnClickListener(v->QuangCarMediaService.skip(-1));transport.addView(previous,new LinearLayout.LayoutParams(0,dp(48),1));
  Button audioToggle=new Button(this);audioToggle.setText("Phát / Tạm dừng tiếng");styleButton(audioToggle);audioToggle.setOnClickListener(v->QuangCarMediaService.toggle());transport.addView(audioToggle,new LinearLayout.LayoutParams(0,dp(48),2));
  Button next=new Button(this);next.setText("Sau ▶");styleButton(next);next.setOnClickListener(v->QuangCarMediaService.skip(1));transport.addView(next,new LinearLayout.LayoutParams(0,dp(48),1));
  Button audioStop=new Button(this);audioStop.setText("Dừng phát");styleButton(audioStop);audioStop.setOnClickListener(v->QuangCarMediaService.stopCurrent());audioPanel.addView(audioStop);
  Button channels=new Button(this);channels.setText("Chọn nguồn âm thanh");styleButton(channels);channels.setOnClickListener(v->showAudioLibrary(null));audioPanel.addView(channels);
  Button up=new Button(this);up.setText("◀ Danh mục / đóng danh sách");styleButton(up);up.setOnClickListener(v->{if(!"root".equals(libraryParent))showAudioLibrary(null);else{libraryOpen=false;updateGate();}});audioPanel.addView(up);
  content.addView(audioPanel,new FrameLayout.LayoutParams(-1,-1));
  setContentView(root);
  getCarUiController().getSearchController().setSearchCallback(new SearchCallback(){public void onSearchItemSelected(SearchItem item){}public void onSearchTextChanged(String text){}public boolean onSearchSubmitted(String text){getCarUiController().getSearchController().stopSearch();getCarUiController().getStatusBarController().hideAppHeader();if(allowed()&&!libraryOpen&&browser!=null)browser.submitSearch(text);else{libraryOpen=true;final int request=++libraryRequest;blocked.setText("Đang tìm: "+text);QuangCarMediaService.search(QuangAutoActivity.this,text,items->{if(!destroyed&&request==libraryRequest)displayAudioItems(items);});updateGate();}return true;}});
  sensors=new LegacyParkedSensors(this,new ParkedSensorMonitor.Listener(){
   public void changed(){updateGate();}
   public void trace(String key,String value){QuangAutoDiagnostics.record(QuangAutoActivity.this,key+"="+value,null);}
  });
  updateGate();
 }
 private ListView audioList;
 private void startSearch(){try{getCarUiController().getStatusBarController().showAppHeader();getCarUiController().getSearchController().showSearchBox();getCarUiController().getSearchController().setSearchHint("Tìm bài / VTV / Radio");getCarUiController().getSearchController().startSearch("");}catch(RuntimeException error){blocked.setText("Không mở được tìm kiếm Android Auto. Dùng danh mục hoặc nút micro của Android Auto.");}}
 private void showAudioLibrary(String parent){
  libraryOpen=true;libraryParent=parent==null?"root":parent;final int request=++libraryRequest;
  if(browser!=null)QuangCarMediaService.enterAudioOnly(browser);
  blocked.setText("Đang tải danh sách…");updateGate();
  QuangCarMediaService.chooseChildren(this,parent,items->{if(!destroyed&&request==libraryRequest)displayAudioItems(items);});
 }
 private void displayAudioItems(java.util.List<android.media.browse.MediaBrowser.MediaItem> items){
  if(audioList!=null)audioPanel.removeView(audioList);audioList=new ListView(this);java.util.ArrayList<String> names=new java.util.ArrayList<>();for(android.media.browse.MediaBrowser.MediaItem item:items)names.add((item.isBrowsable()?"▸ ":"")+item.getDescription().getTitle());
  audioList.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,names){public View getView(int p,View v,android.view.ViewGroup g){TextView row=(TextView)super.getView(p,v,g);row.setTextColor(Color.WHITE);row.setTextSize(18);row.setMinHeight(dp(52));return row;}});
  audioPanel.addView(audioList,new LinearLayout.LayoutParams(-1,0,1));
  blocked.setText(items.isEmpty()?"Chưa tải được nội dung. Chọn lại danh mục để thử lại.":"Chọn bài / kênh để nghe");
  audioList.setOnItemClickListener((list,row,index,id)->{android.media.browse.MediaBrowser.MediaItem item=items.get(index);if(item.isBrowsable())showAudioLibrary(item.getMediaId());else{if(allowed()&&"aa:history".equals(libraryParent)&&item.getMediaId().startsWith("tube:")){String video=item.getMediaId().substring(5);libraryOpen=false;open(MAY+"tube");browser.openTube(video,QuangAutoAudioBridge.resumePosition(this,video));return;}QuangCarMediaService.selectChannel(this,item.getMediaId());blocked.setText("Đang mở: "+item.getDescription().getTitle());}});
 }
 private void styleButton(Button b){b.setAllCaps(false);b.setTextSize(15);b.setTextColor(0xff8ae4d1);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff14232d));}
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private void task(String title,String url){Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(15);b.setTextColor(0xff8ae4d1);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff14232d));b.setOnClickListener(v->{getCarUiController().getSearchController().hideSearchBox();getCarUiController().getStatusBarController().hideAppHeader();if(!allowed()){String group="QuangTV".equals(title)?"aa:tv":"QuangTube".equals(title)?"aa:tube":"Radio".equals(title)?"aa:radio":"Podcast".equals(title)?"aa:podcast":null;if(group!=null)showAudioLibrary(group);else updateGate();}else{libraryOpen=false;open(url);}});rail.addView(b,new LinearLayout.LayoutParams(dp(108),dp(52)));}
 private boolean allowed(){return sensors!=null&&sensors.monitor.allowed();}
 private void open(String url){
  if(!allowed()){updateGate();return;}
  if(browser!=null){browser.close();content.removeView(browser);browser=null;}
  if(MAY.equals(url))browser=QuangCarMediaService.takeRetained();
  boolean restored=browser!=null;
  if(!restored)browser=new QuangGeckoBrowser(new android.view.ContextThemeWrapper(getApplicationContext(),android.R.style.Theme_Material_NoActionBar),url!=null,browserListener,true);
  else browser.attachCarListener(browserListener);
  content.addView(browser,0,new FrameLayout.LayoutParams(-1,-1));
  if(!restored&&url!=null)browser.navigate(url);updateGate();
 }

 private void updateGate(){
  if(blocked==null)return;
  boolean allow=allowed();String gate=sensors==null?"connecting":sensors.monitor.reason();
  boolean beganMoving=wasAllowed&&!allow;wasAllowed=allow;
  if(beganMoving&&!libraryOpen){showAudioLibrary(QuangCarMediaService.currentGroup());return;}
  if(!gate.equals(lastGate)){lastGate=gate;QuangAutoDiagnostics.record(this,"gate="+gate,null);}
  blocked.setText("waiting-for-status".equals(gate)||"connecting".equals(gate)?"Đang kết nối lại tín hiệu đỗ từ Android Auto…\nCác mục Mây ở cột bên trái.\nXem Chẩn đoán Android Auto trên điện thoại nếu xe không cấp tín hiệu.":"Chỉ mở video và trình duyệt khi xe đã đỗ.");
  if(!allow&&QuangCarMediaService.isPlaying())blocked.setText("Đang nghe: "+QuangCarMediaService.currentTitle()+"\nHình ảnh và trình duyệt chỉ hiện khi xe đã đỗ. Không cần chọn lại kênh.");
  audioPanel.setVisibility(allow&&!libraryOpen?View.GONE:View.VISIBLE);
  if(browser!=null){if(allow&&!libraryOpen)QuangCarMediaService.resumeParkedTube(browser);else QuangCarMediaService.enterAudioOnly(browser);browser.setActive(allow&&!libraryOpen);browser.setVisibility(allow&&!libraryOpen?View.VISIBLE:View.INVISIBLE);}
  if(allow&&browser==null&&content!=null)open(MAY);
 }
 @Override public void onResume(){super.onResume();handler.removeCallbacks(poll);if(sensors!=null)sensors.monitor.resume();handler.post(poll);}
 @Override public void onStop(){if(browser!=null){QuangCarMediaService.enterAudioOnly(browser);browser.setActive(false);}handler.removeCallbacks(poll);if(sensors!=null)sensors.monitor.stop();super.onStop();}
 @Override public void onBackPressed(){if(browser!=null&&browser.back())return;super.onBackPressed();}
 @Override public void onDestroy(){destroyed=true;libraryRequest++;handler.removeCallbacks(poll);if(sensors!=null)sensors.monitor.stop();if(browser!=null&&!browser.retainForAudio())browser.close();browser=null;browserListener=null;super.onDestroy();}
}
