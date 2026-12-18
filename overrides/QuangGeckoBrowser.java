package app.tvviewer.player;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.lang.ref.WeakReference;
import java.util.*;
import org.json.*;
import org.mozilla.geckoview.*;

/** Native browser chrome and home; Gecko is bundled, Android WebView is not used. */
public final class QuangGeckoBrowser extends LinearLayout {
    public interface Listener { void fullscreen(boolean full); default void searchRequested() {} default void voiceSearchRequested() {} }
    private static final int BG=0xff0b111a, PANEL=0xff14232d, MINT=0xff8ae4d1, TEXT=0xffedf5f5;
    private static GeckoRuntime runtime;
    private static GeckoResult<WebExtension> extension;
    private static WebExtension installedExtension;
    private final Map<GeckoSession,WebExtension.Port> controls=new IdentityHashMap<>();
    private boolean showingHome;
    private static WeakReference<QuangGeckoBrowser> focused=new WeakReference<>(null);
    private final ArrayList<GeckoSession> tabs=new ArrayList<>();
    private final Map<GeckoSession,String> urls=new IdentityHashMap<>(), titles=new IdentityHashMap<>();
    private final LinkedHashMap<String,JSONObject> media=new LinkedHashMap<>();
    private final GeckoView view;
    private final FrameLayout page;
    private final LinearLayout header, tools;
    private final EditText address;
    private final TextView state;
    private final Button tabButton, exit;
    private Listener listener;
    private final boolean carPlayback;
    private String pendingCarChannel;
    private String carTitle="";
    private String pendingTubeId;private boolean userPlaybackRequested;
    private long pendingTubePosition;
    private final Map<GeckoSession,org.mozilla.geckoview.MediaSession> players=new IdentityHashMap<>();
    private void pauseTab(GeckoSession tab){org.mozilla.geckoview.MediaSession media=players.get(tab);if(media!=null)media.pause();WebExtension.Port port=controls.get(tab);if(port!=null)try{port.postMessage(new JSONObject().put("op","pause-page"));}catch(JSONException ignored){}}
    private final Map<GeckoSession,Boolean> canBack=new IdentityHashMap<>();
    private GeckoSession session;
    private boolean carAudioOnly, pendingFullscreen;private boolean full, appPage, active=true, closed, ready;
    private String pending;

    public QuangGeckoBrowser(Context context, boolean applicationPage, Listener listener) {
        this(context,applicationPage,listener,false);
    }
    public QuangGeckoBrowser(Context context, boolean applicationPage, Listener listener, boolean carPlayback) {
        super(context);this.listener=listener;appPage=applicationPage;this.carPlayback=carPlayback;
        setOrientation(VERTICAL);setBackgroundColor(BG);setFocusableInTouchMode(true);requestFocus();
        header=new LinearLayout(context);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(8),dp(6),dp(8),dp(6));
        Button home=button("☁", "Trang đầu Mây", this::home);header.addView(home,new LayoutParams(dp(48),dp(48)));
        address=new EditText(context);address.setTextColor(TEXT);address.setHintTextColor(0xff93a7b3);address.setTextSize(15);
        address.setSingleLine(true);address.setHint("Tìm kiếm hoặc nhập địa chỉ");address.setBackground(shape(PANEL));address.setPadding(dp(14),0,dp(8),0);
        address.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
        address.setImeOptions(EditorInfo.IME_ACTION_GO|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        address.setOnEditorActionListener((v,action,event)->{if(action==EditorInfo.IME_ACTION_GO){navigate(address.getText().toString());return true;}return false;});
        address.setOnClickListener(v->{if(listener!=null)listener.searchRequested();});
        header.addView(address,new LayoutParams(0,dp(48),1));
        header.addView(button("→","Truy cập",()->navigate(address.getText().toString())),new LayoutParams(dp(48),dp(48)));
        tabButton=button("1","Các tab",this::showTabs);header.addView(tabButton,new LayoutParams(dp(48),dp(48)));
        addView(header,new LayoutParams(-1,-2));
        state=new TextView(context);state.setTextColor(MINT);state.setTextSize(12);state.setPadding(dp(12),0,dp(12),dp(4));addView(state);
        page=new FrameLayout(context);addView(page,new LayoutParams(-1,0,1));
        view=new GeckoView(new android.view.ContextThemeWrapper(context,android.R.style.Theme_Material_NoActionBar));
        // TextureView composes into Android Auto's projected view hierarchy.
        view.setViewBackend(GeckoView.BACKEND_TEXTURE_VIEW);view.coverUntilFirstPaint(BG);
        page.addView(view,new FrameLayout.LayoutParams(-1,-1));
        exit=button("×","Thoát toàn màn hình",()->{if(session!=null)session.exitFullScreen();setFull(false);});
        if(carPlayback){exit.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,28);exit.setMinHeight(0);exit.setMinimumHeight(0);exit.setPadding(0,0,0,0);exit.setAlpha(.72f);}
        FrameLayout.LayoutParams ep=new FrameLayout.LayoutParams(carPlayback?48:dp(48),carPlayback?48:dp(48),Gravity.TOP|Gravity.END);page.addView(exit,ep);exit.setVisibility(GONE);
        tools=new LinearLayout(context);tools.setGravity(Gravity.CENTER);tools.setBackgroundColor(PANEL);
        tools.addView(button("‹","Quay lại",this::back),new LayoutParams(0,dp(48),1));
        tools.addView(button("›","Tiến tới",()->{if(session!=null)session.goForward();}),new LayoutParams(0,dp(48),1));
        tools.addView(button("↻","Tải lại",()->{if(session!=null)session.reload();}),new LayoutParams(0,dp(48),1));
        tools.addView(button("Tải video","Video trong trang",this::showMedia),new LayoutParams(0,dp(48),2));
        tools.addView(button("⋮","Tùy chọn",this::options),new LayoutParams(0,dp(48),1));addView(tools,new LayoutParams(-1,-2));
        if(applicationPage){header.setVisibility(GONE);tools.setVisibility(GONE);}
        focused=new WeakReference<>(this);state.setText("Đang khởi động Mây…");
        try {
            if(runtime==null)runtime=GeckoRuntime.create(context.getApplicationContext(),new GeckoRuntimeSettings.Builder().remoteDebuggingEnabled(false).build());
            if(extension==null)extension=runtime.getWebExtensionController().ensureBuiltIn("resource://android/assets/may_gecko/","may-native@quangtv");
            extension.accept(ext->{
                installedExtension=ext;
                ext.setMessageDelegate(new WebExtension.MessageDelegate(){
                    @Override public GeckoResult<Object> onMessage(String app,Object raw,WebExtension.MessageSender sender){
                        if(!(raw instanceof JSONObject))return GeckoResult.fromValue(null);
                        JSONObject data=(JSONObject)raw;QuangGeckoBrowser browser=focused.get();
                        if("config".equals(data.optString("op"))){
                            JSONObject config=new JSONObject();
                            try {Map<String,Object> proxy=QuangProxy.INSTANCE.state(context.getApplicationContext());config.put("enabled",Boolean.TRUE.equals(proxy.get("enabled")));config.put("port",proxy.get("localPort"));}
                            catch(Exception error){try{config.put("enabled",true).put("port",9);}catch(JSONException ignored){}}
                            return GeckoResult.fromValue(config.toString());
                        }
                        if(browser!=null&&!browser.closed&&"media".equals(data.optString("op")))browser.receiveMedia(data);
                        return GeckoResult.fromValue(null);
                    }
                },"may");
                if(closed)return;ready=true;newTab(false);if(pending!=null){String target=pending;pending=null;navigate(target);}else if(!appPage)home();if(pendingFullscreen){pendingFullscreen=false;setFull(true);}
            },error->{if(!closed)state.setText("Không khởi động được trình duyệt. Đóng và mở lại Mây.");});
        }catch(RuntimeException error){state.setText("Không khởi động được trình duyệt.");}
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(12));return d;}
    private Button button(String text,String hint,Runnable action){Button b=new Button(getContext());b.setText(text);b.setTextColor(MINT);b.setTextSize(14);b.setAllCaps(false);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(6),0,dp(6),0);b.setBackground(shape(PANEL));b.setContentDescription(hint);b.setOnClickListener(v->{focused=new WeakReference<>(this);action.run();});return b;}
    private void newTab(boolean privateMode){
        if(tabs.size()>=16){state.setText("Đóng bớt tab trước khi mở thêm.");return;}
        GeckoSession next=new GeckoSession(new GeckoSessionSettings.Builder().usePrivateMode(privateMode).useTrackingProtection(true).suspendMediaWhenInactive(!carPlayback).fullAccessibilityTree(true).build());
        if(carPlayback)next.setMediaSessionDelegate(new org.mozilla.geckoview.MediaSession.Delegate(){
            public void onActivated(GeckoSession s,org.mozilla.geckoview.MediaSession m){}
            public void onPlay(GeckoSession s,org.mozilla.geckoview.MediaSession m){players.put(s,m);if(s==session)QuangCarMediaService.observe(getContext(),QuangGeckoBrowser.this,s,m,"play");else m.pause();}
            public void onPause(GeckoSession s,org.mozilla.geckoview.MediaSession m){QuangCarMediaService.observe(getContext(),QuangGeckoBrowser.this,s,m,"pause");}
            public void onStop(GeckoSession s,org.mozilla.geckoview.MediaSession m){QuangCarMediaService.observe(getContext(),QuangGeckoBrowser.this,s,m,"stop");}
            public void onDeactivated(GeckoSession s,org.mozilla.geckoview.MediaSession m){QuangCarMediaService.observe(getContext(),QuangGeckoBrowser.this,s,m,"deactivate");}
            public void onMetadata(GeckoSession s,org.mozilla.geckoview.MediaSession m,org.mozilla.geckoview.MediaSession.Metadata data){QuangCarMediaService.metadata(s,data);}
            public void onPositionState(GeckoSession s,org.mozilla.geckoview.MediaSession m,org.mozilla.geckoview.MediaSession.PositionState data){QuangCarMediaService.position(s,data);}
        });
        if(carPlayback)next.setPermissionDelegate(new GeckoSession.PermissionDelegate(){
            @Override public GeckoResult<Integer> onContentPermissionRequest(GeckoSession s,ContentPermission permission){String top=urls.get(s);boolean autoplay=permission.permission==PERMISSION_AUTOPLAY_AUDIBLE||permission.permission==PERMISSION_AUTOPLAY_INAUDIBLE;String host=permission.uri==null?null:Uri.parse(permission.uri).getHost();boolean trusted="may-viet-web-proxy.daquang.workers.dev".equals(host)||"www.youtube.com".equals(host)||"www.youtube-nocookie.com".equals(host);boolean allow=autoplay&&active&&s==session&&userPlaybackRequested&&top!=null&&"may-viet-web-proxy.daquang.workers.dev".equals(Uri.parse(top).getHost())&&trusted;if(autoplay)QuangAutoDiagnostics.record(getContext(),"autoplay.allow="+allow+" requested="+userPlaybackRequested+" active="+active,null);return GeckoResult.fromValue(allow?ContentPermission.VALUE_ALLOW:ContentPermission.VALUE_DENY);}
        });
        next.setContentDelegate(new GeckoSession.ContentDelegate(){
            @Override public void onTitleChange(GeckoSession s,String title){titles.put(s,title);}
            @Override public void onFullScreen(GeckoSession s,boolean value){if(s==session)setFull(value);}
            @Override public void onCrash(GeckoSession s){state.setText("Trang đã dừng. Bấm tải lại để thử lại.");}
            @Override public void onExternalResponse(GeckoSession s,WebResponse response){
                if(response.uri==null||!http(response.uri))return;
                try{JSONObject item=new JSONObject().put("url",response.uri).put("page",urls.get(s)).put("title",titles.get(s));receiveMedia(item);if(s==session)showMedia();}catch(JSONException ignored){}
            }
        });
        next.setNavigationDelegate(new GeckoSession.NavigationDelegate(){
            @Override public void onCanGoBack(GeckoSession s,boolean value){canBack.put(s,value);}
            @Override public void onLocationChange(GeckoSession s,String url,List<GeckoSession.PermissionDelegate.ContentPermission> permissions,Boolean gesture){urls.put(s,url);if(s==session&&!address.hasFocus())address.setText(url);}
            @Override public GeckoResult<AllowOrDeny> onSubframeLoadRequest(GeckoSession s,LoadRequest request){
                String top=urls.get(s);
                if(carPlayback&&s==session&&top!=null){android.net.Uri page=android.net.Uri.parse(top);if("https".equals(page.getScheme())&&"may-viet-web-proxy.daquang.workers.dev".equals(page.getHost())&&page.getPath()!=null&&page.getPath().startsWith("/tube"))QuangCarMediaService.tubeFrame(getContext(),QuangGeckoBrowser.this,request.uri);}
                return GeckoResult.fromValue(http(request.uri)||"about:blank".equals(request.uri)?AllowOrDeny.ALLOW:AllowOrDeny.DENY);
            }
            @Override public GeckoResult<AllowOrDeny> onLoadRequest(GeckoSession s,LoadRequest request){return GeckoResult.fromValue(http(request.uri)||"about:blank".equals(request.uri)?AllowOrDeny.ALLOW:AllowOrDeny.DENY);}
            @Override public GeckoResult<GeckoSession> onNewSession(GeckoSession s,String uri){return null;}
            @Override public GeckoResult<String> onLoadError(GeckoSession s,String uri,WebRequestError error){if(s==session)state.setText("Không tải được trang. Kiểm tra mạng/proxy hoặc tải lại.");return null;}
        });
        next.setProgressDelegate(new GeckoSession.ProgressDelegate(){
            @Override public void onPageStart(GeckoSession s,String url){if(s==session)state.setText("Đang tải…");}
            @Override public void onPageStop(GeckoSession s,boolean success){if(s==session)state.setText(success?"": "Trang chưa tải xong. Kiểm tra mạng hoặc tải lại.");}
        });
        if(installedExtension!=null)next.getWebExtensionController().setMessageDelegate(installedExtension,new WebExtension.MessageDelegate(){
            @Override public void onConnect(WebExtension.Port port){controls.put(next,port);try{port.postMessage(new JSONObject().put("op","car-controls").put("enabled",carPlayback));}catch(JSONException ignored){}if(next==session){sendFullscreen();sendPendingTube();}if(next==session&&pendingCarChannel!=null)sendCarChannel();port.setDelegate(new WebExtension.PortDelegate(){@Override public void onPortMessage(Object raw,WebExtension.Port source){if(carPlayback&&raw instanceof JSONObject){JSONObject value=(JSONObject)raw;if("voice-search".equals(value.optString("op"))&&listener!=null&&active&&next==session&&urls.get(next)!=null&&android.net.Uri.parse(urls.get(next)).getHost().equals("may-viet-web-proxy.daquang.workers.dev")&&android.net.Uri.parse(urls.get(next)).getPath().startsWith("/tube")){listener.voiceSearchRequested();}else if("tube".equals(value.optString("op"))&&next==session&&(active||(carAudioOnly&&QuangCarMediaService.canKeepAudio(QuangGeckoBrowser.this)))&&urls.get(next)!=null&&"may-viet-web-proxy.daquang.workers.dev".equals(Uri.parse(urls.get(next)).getHost())&&Uri.parse(urls.get(next)).getPath().startsWith("/tube")){QuangCarMediaService.tubeState(getContext(),QuangGeckoBrowser.this,value.optString("id"),value.optString("title","QuangTube"),value.optBoolean("playing"),value.optDouble("position",0),value.optDouble("duration",0));}else if("now".equals(value.optString("op"))){carTitle=value.optString("title").substring(0,Math.min(300,value.optString("title").length()));QuangCarMediaService.title(QuangGeckoBrowser.this,carTitle);}}}@Override public void onDisconnect(WebExtension.Port gone){if(controls.get(next)==gone)controls.remove(next);}});}
        },"mayControl");
        next.open(runtime);tabs.add(next);switchTab(next);
    }
    private void switchTab(GeckoSession next){if(session!=null){pauseTab(session);session.setActive(false);}view.releaseSession();session=next;view.setSession(next);next.setActive(active);address.setText(urls.get(next));tabButton.setText(String.valueOf(tabs.size()));media.clear();}
    public static boolean http(String raw){if(raw==null)return false;try{Uri u=Uri.parse(raw);return ("https".equalsIgnoreCase(u.getScheme())||"http".equalsIgnoreCase(u.getScheme()))&&u.getHost()!=null&&u.getUserInfo()==null;}catch(RuntimeException e){return false;}}
    public void navigate(String raw){
        String target=raw==null?"":raw.trim();if(target.isEmpty()){home();return;}
        if(!http(target)){if(!target.contains(" ")&&target.contains(".")&&!target.contains("://"))target="https://"+target;else target="https://duckduckgo.com/?q="+Uri.encode(target);}
        if(!ready){pending=target;return;}if(!http(target))return;
        if(pendingTubeId==null)userPlaybackRequested=false;focused=new WeakReference<>(this);pageHome(false);media.clear();address.setText(target);address.clearFocus();
        InputMethodManager ime=(InputMethodManager)getContext().getSystemService(Context.INPUT_METHOD_SERVICE);if(ime!=null)ime.hideSoftInputFromWindow(address.getWindowToken(),0);
        pauseTab(session);session.setActive(active);session.loadUri(target);view.requestFocus();
    }
    private View homeView;
    private void pageHome(boolean home){showingHome=home;if(homeView!=null)homeView.setVisibility(home?VISIBLE:GONE);view.setVisibility(home?INVISIBLE:VISIBLE);}
    public void home(){
        if(!ready)return;setFull(false);session.setActive(false);
        if(homeView==null){
            ScrollView scroll=new ScrollView(getContext());LinearLayout list=new LinearLayout(getContext());list.setPadding(dp(24),dp(24),dp(24),dp(24));list.setOrientation(VERTICAL);scroll.addView(list);
            TextView title=new TextView(getContext());title.setText("☁  Mây");title.setTextSize(32);title.setTextColor(TEXT);list.addView(title);
            TextView caption=new TextView(getContext());caption.setText("Một không gian · Nhiều cảm hứng\nTìm kiếm hoặc nhập địa chỉ phía trên.");caption.setTextColor(0xff93a7b3);caption.setPadding(0,dp(12),0,dp(22));list.addView(caption);
            list.addView(button("Tab riêng tư","Mở tab riêng tư",()->{newTab(true);pageHome(false);session.loadUri("about:blank");address.requestFocus();}));
            list.addView(button("Dấu trang","Dấu trang",this::bookmarks));list.addView(button("Đã tải","Đã tải",this::downloads));
            homeView=scroll;page.addView(scroll,new FrameLayout.LayoutParams(-1,-1));exit.bringToFront();
        }pageHome(true);address.setText("");state.setText("");
    }
    public void submitSearch(String text){
        WebExtension.Port port=controls.get(session);String current=urls.get(session);
        if(appPage&&current!=null&&Uri.parse(current).getPath().startsWith("/tube")&&port!=null){
            try{port.postMessage(new JSONObject().put("op","search").put("query",text));}catch(JSONException ignored){}
        }else navigate(text);
    }
    public boolean back(){if(menuView!=null){page.removeView(menuView);menuView=null;return true;}if(full){session.exitFullScreen();setFull(false);return true;}if(homeView!=null&&homeView.getVisibility()==VISIBLE)return false;if(session!=null&&Boolean.TRUE.equals(canBack.get(session)))session.goBack();else home();return true;}
    public boolean isTubePage() {
        return "https://may-viet-web-proxy.daquang.workers.dev/tube".equals(urls.get(session));
    }
    public void openTube(String id,long positionMs){if(!id.matches("[A-Za-z0-9_-]{11}"))return;pauseTab(session);userPlaybackRequested=true;pendingTubeId=id;pendingTubePosition=Math.max(0,positionMs);sendPendingTube();}
    private void sendPendingTube(){WebExtension.Port port=controls.get(session);if(port==null||pendingTubeId==null)return;try{port.postMessage(new JSONObject().put("op","open-tube").put("id",pendingTubeId).put("position",pendingTubePosition/1000.0));pendingTubeId=null;}catch(JSONException ignored){}}
    public void controlTube(String action,double seconds){WebExtension.Port port=controls.get(session);if(port!=null)try{port.postMessage(new JSONObject().put("op","tube-control").put("action",action).put("position",Math.max(0,seconds)));}catch(JSONException ignored){}}
    public String carTitle(){return carTitle;}
    public boolean isCarActive(){return active||carAudioOnly;}
    public void cancelCarSelection(){pendingCarChannel=null;WebExtension.Port port=controls.get(session);if(port!=null)try{port.postMessage(new JSONObject().put("op","cancel-channel"));}catch(JSONException ignored){}}
    public void attachCarListener(Listener value){listener=value;}
    public boolean retainForAudio(){
        if(!carPlayback||!QuangCarMediaService.keep(this))return false;
        listener=null;
        if(getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)getParent()).removeView(this);
        setActive(false);return true;
    }
    public void selectCarChannel(String title){
        if(!carPlayback||title==null||title.length()>300)return;
        pendingCarChannel=title;
        String current=urls.get(session);
        if(current==null||!current.startsWith("https://may-viet-web-proxy.daquang.workers.dev/")||(!"/".equals(Uri.parse(current).getPath())&&!"/iptv".equals(Uri.parse(current).getPath()))||current.contains("tab="))navigate("https://may-viet-web-proxy.daquang.workers.dev/");
        else sendCarChannel();
    }
    private void sendCarChannel(){WebExtension.Port port=controls.get(session);if(port==null||pendingCarChannel==null)return;try{port.postMessage(new JSONObject().put("op","channel").put("title",pendingCarChannel));pendingCarChannel=null;}catch(JSONException ignored){}}
    public void setActive(boolean value){active=value;carAudioOnly=false;if(session!=null)session.setActive(value&&!showingHome);}
    public void setCarPresentation(boolean showVideo) {
        boolean keepAudio = !showVideo && QuangCarMediaService.canKeepAudio(this);
        // TextureView must stay attached and visible to preserve its decoder. Hide
        // the composited pixels and remove focus and accessibility before doing so.
        setAlpha(showVideo ? 1f : 0f);
        setVisibility(showVideo || keepAudio ? VISIBLE : INVISIBLE);
        setDescendantFocusability(showVideo ? FOCUS_BEFORE_DESCENDANTS : FOCUS_BLOCK_DESCENDANTS);
        setImportantForAccessibility(showVideo ? IMPORTANT_FOR_ACCESSIBILITY_AUTO : IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        if (!showVideo) clearFocus();
        active = showVideo;
        carAudioOnly = keepAudio;
        if (session != null) session.setActive((showVideo || keepAudio) && !showingHome);
    }
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        return (!carPlayback || active) && super.dispatchTouchEvent(event);
    }
    public void enterFullscreen(){if(!ready)pendingFullscreen=true;setFull(true);}
    public void exitFullscreen(){if(!full&&!pendingFullscreen)return;pendingFullscreen=false;if(session!=null)session.exitFullScreen();setFull(false);}
    private void sendFullscreen(){WebExtension.Port port=controls.get(session);if(carPlayback&&port!=null)try{port.postMessage(new JSONObject().put("op","car-fullscreen").put("enabled",full));}catch(JSONException ignored){}}
    private void setFull(boolean value){full=value;sendFullscreen();header.setVisibility(value||appPage?GONE:VISIBLE);tools.setVisibility(value||appPage?GONE:VISIBLE);state.setVisibility(value?GONE:VISIBLE);exit.setVisibility(value?VISIBLE:GONE);if(listener!=null)listener.fullscreen(value);}
    private View menuView;
    private void choose(String title,String[] items,java.util.function.IntConsumer action){
        if(menuView!=null)page.removeView(menuView);
        ScrollView scroll=new ScrollView(getContext());scroll.setBackgroundColor(BG);LinearLayout list=new LinearLayout(getContext());list.setOrientation(VERTICAL);list.setPadding(dp(16),dp(16),dp(16),dp(16));scroll.addView(list);
        list.addView(button("×  "+title,"Đóng "+title,()->{page.removeView(scroll);menuView=null;}));
        for(int i=0;i<items.length;i++){final int n=i;Button row=button(items[i],items[i],()->{page.removeView(scroll);menuView=null;action.accept(n);});LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(56));lp.topMargin=dp(8);list.addView(row,lp);}
        menuView=scroll;page.addView(scroll,new FrameLayout.LayoutParams(-1,-1));
    }
    private void showTabs(){String[] names=new String[tabs.size()+2];for(int i=0;i<tabs.size();i++)names[i]=(tabs.get(i)==session?"● ":"")+titles.getOrDefault(tabs.get(i),"Tab "+(i+1));names[tabs.size()]="+ Tab mới";names[tabs.size()+1]="Đóng tab hiện tại";choose("Các tab",names,n->{if(n<tabs.size()){switchTab(tabs.get(n));pageHome(false);}else if(n==tabs.size()){newTab(false);home();}else closeTab();});}
    private void closeTab(){if(tabs.size()==1){home();return;}GeckoSession old=session;view.releaseSession();tabs.remove(old);urls.remove(old);titles.remove(old);old.close();session=null;switchTab(tabs.get(tabs.size()-1));pageHome(false);}
    private void options(){choose("Mây",new String[]{"Trang đầu","Thêm dấu trang","Dấu trang","Đã tải","Tab riêng tư","Về trình duyệt"},n->{switch(n){case 0:home();break;case 1:saveBookmark();break;case 2:bookmarks();break;case 3:downloads();break;case 4:newTab(true);home();break;default:choose("Mây · Gecko 159 · MPL 2.0",new String[]{"Giao diện native · Bộ máy Firefox/Gecko"},i->{});}});}
    private android.content.SharedPreferences prefs(){return getContext().getSharedPreferences("may_native_browser",Context.MODE_PRIVATE);}
    private void saveBookmark(){String url=urls.get(session);if(!http(url))return;try{JSONObject saved=new JSONObject(prefs().getString("bookmarks","{}"));saved.put(url,titles.getOrDefault(session,url));prefs().edit().putString("bookmarks",saved.toString()).apply();state.setText("Đã thêm dấu trang");}catch(JSONException ignored){}}
    private void bookmarks(){try{JSONObject saved=new JSONObject(prefs().getString("bookmarks","{}"));ArrayList<String> keys=new ArrayList<>(),labels=new ArrayList<>();Iterator<String> it=saved.keys();while(it.hasNext()){String k=it.next();keys.add(k);labels.add(saved.optString(k,k));}choose("Dấu trang",labels.toArray(new String[0]),n->navigate(keys.get(n)));}catch(JSONException ignored){}}
    private void downloads(){try{getContext().startActivity(new Intent(getContext(),QuangDownloadsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(RuntimeException error){state.setText("Mở Đã tải trong ứng dụng trên điện thoại.");}}
    private void receiveMedia(JSONObject item){String url=item.optString("url");if(!http(url))return;String owner=item.optString("page");if(!owner.isEmpty()&&!Objects.equals(owner,urls.get(session)))return;if(media.size()<100)media.put(url,item);}
    private void showMedia(){if(media.isEmpty()){state.setText("Chưa tìm thấy video có thể tải trong trang này.");return;}ArrayList<JSONObject> items=new ArrayList<>(media.values());String[] labels=new String[items.size()];for(int i=0;i<items.size();i++){Uri u=Uri.parse(items.get(i).optString("url"));labels[i]=(u.getLastPathSegment()==null?"Video":u.getLastPathSegment());}choose("Video trong trang",labels,n->{JSONObject item=items.get(n);choose("Video",new String[]{"Mở video","Tải về"},action->{if(action==0)navigate(item.optString("url"));else enqueue(item);});});}
    private void enqueue(JSONObject item){try{Map<String,String> headers=new HashMap<>();JSONObject h=item.optJSONObject("headers");if(h!=null)for(String k:new String[]{"User-Agent","Referer","Cookie","Authorization"}){String v=h.optString(k);if(!v.isEmpty()&&v.length()<16000)headers.put(k,v);}QuangDownloads.INSTANCE.enqueue(getContext(),item.getString("url"),headers,"May-video.mp4");state.setText("Đã thêm vào Đã tải");}catch(Exception error){state.setText("Không thêm được tải xuống. Hãy thử lại từ trang gốc.");}}
    public void close(){if(closed)return;closed=true;QuangCarMediaService.forget(this);view.releaseSession();for(GeckoSession s:tabs)s.close();tabs.clear();if(focused.get()==this)focused.clear();}
}
