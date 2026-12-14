package app.tvviewer.player;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.view.accessibility.*;
import java.util.*;
import org.json.*;

/** Opt-in, package-scoped automation. All selectors are taught on the installed Vietmap UI. */
public final class QuangDriveAccessibilityService extends AccessibilityService {
    static final String VML="vn.vietmap.live", PREF="quang_drive_v1";
    static QuangDriveAccessibilityService instance;
    private final Handler handler=new Handler(Looper.getMainLooper());

    private boolean car, manual, pending, recording, busy, clicked, confirmed;
    private String recordingKind="", phase="";
    private JSONArray draft=new JSONArray(), steps=new JSONArray();
    private int index, generation, scrolls;
    private boolean awaitingStart;
    private long initialDeadline;
    private String lookupReason="Chưa đọc nút";
    private long deadline, lastNotice = -120000, lastTreeWrite, pausedAt=-1;
    private boolean sawVietmap, pausedForCall, returnedAfterCall;
    private android.media.browse.MediaBrowser carMedia;private android.media.session.MediaController carController;
    private AsyncQueryHandler connection;
    private android.view.View awakeView, teachingView;
    private final BroadcastReceiver receiver=new BroadcastReceiver(){public void onReceive(Context c,Intent i){queryConnection();}};
    static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREF,0);}
    static void status(Context c,String value){if(!value.equals(prefs(c).getString("status",""))){android.util.Log.i("QuangDrive",value);prefs(c).edit().putString("status",value).apply();}}
    static String label(AccessibilityNodeInfo n){CharSequence t=n.getText();if(t==null||t.length()==0)t=n.getContentDescription();return t==null?"":t.toString().trim();}
    static String id(AccessibilityNodeInfo n){return n.getViewIdResourceName()==null?"":n.getViewIdResourceName();}
    private long version(){try{return (Build.VERSION.SDK_INT>=28?getPackageManager().getPackageInfo(VML,0).getLongVersionCode():getPackageManager().getPackageInfo(VML,0).versionCode);}catch(Exception e){return -1;}}
    @Override protected void onServiceConnected(){
        instance=this;
        AccessibilityServiceInfo info=getServiceInfo();
        info.packageNames=new String[]{VML};
        info.eventTypes=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED|AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED|AccessibilityEvent.TYPE_VIEW_CLICKED|AccessibilityEvent.TYPE_VIEW_SCROLLED|AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED;
        info.flags|=AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS|AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS|AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS;
        setServiceInfo(info);
        connection=new AsyncQueryHandler(getContentResolver()){
            @Override protected void onQueryComplete(int token,Object cookie,Cursor cursor){
                boolean connected=false;
                if(cursor!=null)try(Cursor c=cursor){int column=c.getColumnIndex("CarConnectionState");connected=column>=0&&c.moveToFirst()&&c.getInt(column)==2;}catch(RuntimeException ignored){}
                boolean start=connected&&!car;car=connected;android.util.Log.d("QuangDrive","car="+car+" manual="+manual);
                if(start){restoreCarMedia();request(false);}
                if(!connected)stopCarMedia();
                if(!car&&!manual&&!recording&&(busy||awaitingStart||pending)){pending=false;cancel();status(QuangDriveAccessibilityService.this,"Android Auto đã ngắt; đã dừng tự động hóa.");}
                updateAwake();
            }
        };
        IntentFilter filter=new IntentFilter("androidx.car.app.connection.action.CAR_CONNECTION_UPDATED");
        if(Build.VERSION.SDK_INT>=33)registerReceiver(receiver,filter,Context.RECEIVER_EXPORTED);else registerReceiver(receiver,filter);
        queryConnection();handler.post(tick);
        status(this,"Trợ năng đã bật. Chưa xác minh Vietmap.");
    }
    private void restoreCarMedia(){
        if(!getSharedPreferences("quangtv_car_resume",0).getBoolean("resume_on_connect",false))return;
        String id=getSharedPreferences("quangtv_car_resume",0).getString("id","");
        if(id.isEmpty()){status(this,"Chưa có nội dung QuangTV đã lưu để khôi phục phát.");return;}
        if(carMedia!=null)return;
        carMedia=new android.media.browse.MediaBrowser(this,new ComponentName(getPackageName(),"app.tvviewer.player.QuangCarMediaService"),new android.media.browse.MediaBrowser.ConnectionCallback(){
            public void onConnected(){if(!car||carMedia==null)return;carController=new android.media.session.MediaController(QuangDriveAccessibilityService.this,carMedia.getSessionToken());carController.getTransportControls().playFromMediaId(id,null);}
            public void onConnectionFailed(){stopCarMedia();}
        },null);carMedia.connect();
    }
    private void stopCarMedia(){if(carController!=null){carController.getTransportControls().stop();carController=null;}if(carMedia!=null){carMedia.disconnect();carMedia=null;}}
    private void queryConnection(){try{connection.cancelOperation(1);connection.startQuery(1,null,Uri.parse("content://androidx.car.app.connection"),new String[]{"CarConnectionState"},null,null,null);}catch(RuntimeException e){car=false;}}
    private final Runnable tick=new Runnable(){public void run(){
        if(!prefs(QuangDriveAccessibilityService.this).getBoolean("enabled",false)&&!recording&&(busy||awaitingStart||pending||manual)){pending=false;manual=false;cancel();}
        else if(pending&&!locked()&&audioMode()==0){pending=false;openVietmap();}
        updateAwake();rememberVisibleTree();
        if(awaitingStart&&automationReady()&&SystemClock.elapsedRealtime()>initialDeadline)fail("Không nhận diện được nút đăng nhập đã học. "+lookupReason+". Lần học chưa được xác nhận hoạt động.");
        if(busy)advance();else if((car||manual)&&!recording)inspectLogin();
        handler.postDelayed(this,1500);
    }};
    private void updateAwake(){
        boolean wanted=car&&prefs(this).getBoolean("enabled",false)&&prefs(this).getBoolean("keep_awake",false)&&!locked();
        android.view.WindowManager wm=(android.view.WindowManager)getSystemService(WINDOW_SERVICE);
        if(wanted&&awakeView==null){
            awakeView=new android.view.View(this);
            android.view.WindowManager.LayoutParams lp=new android.view.WindowManager.LayoutParams(1,1,
                android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON|android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                android.graphics.PixelFormat.TRANSLUCENT);
            try{wm.addView(awakeView,lp);}catch(RuntimeException e){awakeView=null;}
        }else if(!wanted&&awakeView!=null){try{wm.removeView(awakeView);}catch(RuntimeException ignored){}awakeView=null;}
    }
    private boolean locked(){KeyguardManager k=(KeyguardManager)getSystemService(KEYGUARD_SERVICE);return k!=null&&k.isKeyguardLocked();}
    void enabledChanged(boolean enabled){if(!enabled){pending=false;manual=false;recording=false;hideTeaching();draft=new JSONArray();cancel();updateAwake();status(this,"Đã dừng mode Lên xe.");}else if(car)request(false);}
    void request(boolean user){
        if(!prefs(this).getBoolean("enabled",false))return;
        if(busy||recording)return;
        manual=user;
        if(locked()||audioMode()!=0){pending=true;status(this,"Chờ hết cuộc gọi và mở khóa điện thoại để kiểm tra Vietmap.");return;}
        openVietmap();
    }
    private void openVietmap(){
        Intent launch=getPackageManager().getLaunchIntentForPackage(VML);
        if(launch==null){status(this,"Chưa cài Vietmap Live.");return;}
        try{startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));if(!recording&&!busy){awaitingStart=true;initialDeadline=SystemClock.elapsedRealtime()+20000;lookupReason="Chưa thấy giao diện Vietmap";status(this,"Đã yêu cầu mở Vietmap; đang chờ giao diện để kiểm tra đăng nhập.");}else if(busy){awaitingStart=false;status(this,"Đã yêu cầu mở Vietmap; đang khôi phục cài đặt cảnh báo đã học.");}}
        catch(RuntimeException e){if(busy)fail("Android chưa cho mở Vietmap; chưa chạy được bộ cài đặt.");else status(this,"Android chưa cho mở Vietmap. Kiểm tra quyền chạy nền khi xe đỗ.");}
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event){
        if(!VML.contentEquals(event.getPackageName()==null?"":event.getPackageName()))return;
        rememberVisibleTree();
        if(recording)return;
        if(!prefs(this).getBoolean("enabled",false)||recording||!(car||manual))return;
        if(event.getEventType()==AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED){
            String message=event.getText().toString().toLowerCase(Locale.ROOT);
            if(message.contains("đăng nhập trên thiết bị khác")||message.contains("phiên đăng nhập đã hết hạn")){
                if(!busy&&SystemClock.elapsedRealtime()-lastNotice>=120000){lastNotice=SystemClock.elapsedRealtime();pending=true;status(this,"Vietmap thông báo mất phiên; đang thử mở lại.");}
            }
        }
        if(busy)advance();else inspectLogin();
    }
    private AccessibilityNodeInfo root(){
        AccessibilityNodeInfo best=null;int score=-1;
        for(AccessibilityWindowInfo w:getWindows()){
            // Vietmap's warning bubble belongs to the same package but is not the login screen.
            if(w.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION||(!recording&&(!w.isActive()||!w.isFocused())))continue;
            AccessibilityNodeInfo n=w.getRoot();
            if(n==null||!VML.contentEquals(n.getPackageName()==null?"":n.getPackageName())||!n.isVisibleToUser())continue;
            int candidate=(w.isActive()?2:0)+(w.isFocused()?1:0);
            if(candidate>score){best=n;score=candidate;}
        }
        return best;
    }
    private int audioMode(){try{return getSystemService(android.media.AudioManager.class).getMode();}catch(RuntimeException e){return -1;}}
    private boolean automationReady(){
        long now=SystemClock.elapsedRealtime();boolean phone=audioMode()!=0,locked=locked();boolean visible=root()!=null;
        if(pausedAt>=0&&now-pausedAt>=300000){fail("Đã dừng sau 5 phút tạm ngưng. Khi sẵn sàng, mở Vietmap và thử lại.");return false;}
        if(phone)pausedForCall=true;
        if(pausedForCall&&!phone&&!locked&&!visible&&!returnedAfterCall&&prefs(this).getBoolean("return_after_call",true)){returnedAfterCall=true;openVietmap();return false;}
        if(!phone&&!locked&&visible){
            sawVietmap=true;
            if(pausedAt>=0){long delay=now-pausedAt;deadline+=delay;initialDeadline+=delay;pausedAt=-1;status(this,"Tiếp tục "+("settings".equals(phase)?"cài đặt cảnh báo":"kiểm tra đăng nhập")+" khi Vietmap ở phía trước.");}
            return true;
        }
        if(!sawVietmap&&!phone&&!locked&&pausedAt<0){
            if(now>(busy?deadline:initialDeadline))fail("Chưa thấy cửa sổ Vietmap ở phía trước; chưa thực hiện được thao tác. Mở Vietmap rồi thử lại khi xe đỗ.");
            return false;
        }
        if(pausedAt<0)pausedAt=now;
        if(now-pausedAt>=300000){fail("Đã dừng sau 5 phút tạm ngưng. Khi sẵn sàng, mở Vietmap và thử lại.");return false;}
        status(this,"Tạm dừng tự bấm: "+(phone?"đang có cuộc gọi hoặc âm thanh thoại":locked?"điện thoại đang khóa":"Vietmap không ở phía trước")+". Sẽ tiếp tục khi hết gián đoạn và Vietmap ở phía trước (tối đa 5 phút).");
        return false;
    }
    private void rememberVisibleTree(){
        if(SystemClock.elapsedRealtime()-lastTreeWrite<1000)return;
        AccessibilityNodeInfo tree=root();if(tree==null)return;
        int count=nodes(tree).size();lastTreeWrite=SystemClock.elapsedRealtime();
        prefs(this).edit().putInt("last_tree_count",count).putLong("last_tree_at",System.currentTimeMillis()).apply();
    }
    private List<AccessibilityNodeInfo> nodes(AccessibilityNodeInfo root){
        ArrayList<AccessibilityNodeInfo> out=new ArrayList<>();
        if(root==null)return out;
        ArrayDeque<AccessibilityNodeInfo> queue=new ArrayDeque<>();queue.add(root);
        while(!queue.isEmpty()&&out.size()<1500){AccessibilityNodeInfo n=queue.removeFirst();out.add(n);for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)queue.add(c);}}
        return out;
    }
    private AccessibilityNodeInfo actionTarget(AccessibilityNodeInfo n){
        AccessibilityNodeInfo target=n;
        for(int i=0;i<7&&target!=null;i++){if(target.isClickable()&&target.isEnabled())return target;target=target.getParent();}
        return null;
    }
    private AccessibilityNodeInfo find(JSONObject selector){
        AccessibilityNodeInfo found=findCandidate(selector,false);
        if(found!=null||lookupReason.startsWith("Có nhiều"))return found;
        // Generated resource IDs can change after login or a screen recreation.
        // Text fallback is allowed only for one actionable target, never coordinates.
        if(!selector.optString("id").isEmpty()&&!selector.optString("label").isEmpty())return findCandidate(selector,true);
        return null;
    }
    private AccessibilityNodeInfo findCandidate(JSONObject selector,boolean textOnly){
        AccessibilityNodeInfo found=null,foundTarget=null;boolean scroll="scroll".equals(selector.optString("action"));
        for(AccessibilityNodeInfo n:nodes(root())){
            if(!n.isVisibleToUser()||!n.isEnabled()||n.isPassword())continue;
            boolean match=scroll?(n.isScrollable()&&selector.optString("class").equals(String.valueOf(n.getClassName()))&&(selector.optString("id").isEmpty()||selector.optString("id").equals(id(n)))):
                (textOnly?QuangDrivePolicy.normalize(selector.optString("label")).equals(QuangDrivePolicy.normalize(label(n))):QuangDrivePolicy.matches(selector.optString("id"),selector.optString("label"),id(n),label(n)));
            if(!match)continue;
            AccessibilityNodeInfo target=scroll?n:actionTarget(n);if(target==null)continue;
            if(found!=null&&!target.equals(foundTarget)){lookupReason="Có nhiều nút khác nhau cùng khớp";return null;}
            if(found==null){found=n;foundTarget=target;}
        }
        lookupReason=found==null?"Không có nút bấm khớp trong giao diện đọc được":(textOnly?"Đã nhận diện bằng nhãn khi mã nút thay đổi":"Đã nhận diện nút");
        return found;
    }
    private JSONArray screenAnchors(){
        JSONArray out=new JSONArray();HashSet<String> seen=new HashSet<>();
        for(AccessibilityNodeInfo n:nodes(root())){
            String text=label(n);
            if(!n.isVisibleToUser()||n.isPassword()||String.valueOf(n.getClassName()).contains("EditText")||text.length()<2||text.length()>64||text.matches(".*[0-9@].*")||QuangDrivePolicy.normalize(text).equals("đăng nhập"))continue;
            if(seen.add(QuangDrivePolicy.normalize(text)))out.put(text);
            if(out.length()>=6)break;
        }
        return out;
    }
    private boolean checkpoint(JSONObject p,String phase){
        JSONArray anchors=p.optJSONArray("login".equals(phase)?"homeAnchors":"finishAnchors");
        if(anchors!=null&&anchors.length()>=2){int matches=0;for(int i=0;i<anchors.length();i++)if(marker(anchors.optString(i)))matches++;return matches>=Math.min(3,anchors.length());}
        return marker(p.optString("login".equals(phase)?"home":"finish"));
    }
    private boolean marker(String text){
        if(text.trim().isEmpty())return false;
        for(AccessibilityNodeInfo n:nodes(root()))if(n.isVisibleToUser()&&!n.isPassword()&&QuangDrivePolicy.normalize(text).equals(QuangDrivePolicy.normalize(label(n))))return true;
        return false;
    }
    private AccessibilityNodeInfo checkedNode(AccessibilityNodeInfo n){
        AccessibilityNodeInfo target=n;
        for(int i=0;i<4&&target!=null;i++){
            if(target.isCheckable())return target;
            if(target.isClickable())break;
            target=target.getParent();
        }
        AccessibilityNodeInfo found=null;
        for(AccessibilityNodeInfo child:nodes(target))if(child.isCheckable()&&child.isVisibleToUser()){if(found!=null)return null;found=child;}
        return found;
    }
    private JSONObject profile(){
        try{
            JSONObject p=new JSONObject(prefs(this).getString("profile","{}"));
            if(p.optLong("version",-2)!=version()){status(this,"Chưa học thao tác cho phiên bản Vietmap đang cài.");return null;}
            return p;
        }catch(JSONException e){return null;}
    }
    private boolean acquireAttempt(){
        SharedPreferences p=prefs(this);
        QuangDrivePolicy budget=new QuangDrivePolicy(p.getLong("retry_start",-1),p.getLong("retry_last",-1),p.getInt("retry_count",0));
        if(!budget.acquire(System.currentTimeMillis()))return false;
        return p.edit().putLong("retry_start",budget.windowStart()).putLong("retry_last",budget.lastAttempt()).putInt("retry_count",budget.attempts()).commit();
    }
    private void inspectLogin(){
        if(locked()||audioMode()!=0||root()==null)return;
        JSONObject p=profile();if(p==null){awaitingStart=false;return;}
        JSONArray login=p.optJSONArray("login");
        if(login==null||login.length()==0){awaitingStart=false;status(this,"Chưa lưu thao tác đăng nhập Vietmap. Hãy học đăng nhập một lần.");return;}
        JSONObject first=login.optJSONObject(0);
        if(first!=null&&find(first)!=null){
            if(!acquireAttempt()){awaitingStart=false;status(this,"Đã giới hạn đăng nhập lại: tối đa 3 lần/15 phút, cách nhau 2 phút.");return;}
            awaitingStart=false;confirmed=false;begin("login",login);
        }else if(!confirmed&&checkpoint(p,"login")){awaitingStart=false;status(this,"Đã nhận diện trang Vietmap đã học. Không cần bấm đăng nhập lại.");}
    }
    private void begin(String kind,JSONArray recipe){awaitingStart=false;pausedAt=-1;sawVietmap=false;pausedForCall=false;returnedAfterCall=false;phase=kind;steps=recipe;index=0;scrolls=0;busy=true;clicked=false;deadline=SystemClock.elapsedRealtime()+20000;status(this,"Đang "+("login".equals(kind)?"đăng nhập lại":"khôi phục cài đặt")+" Vietmap.");}
    private void cancel(){generation++;awaitingStart=false;busy=false;clicked=false;confirmed=false;pausedAt=-1;sawVietmap=false;pausedForCall=false;returnedAfterCall=false;}
    private void fail(String reason){cancel();manual=false;status(this,reason);notifyStatus(reason);}
    private void advance(){
        if(!busy)return;
        if(!automationReady())return;
        JSONObject p=profile();if(p==null){fail("Phiên bản Vietmap thay đổi; cần học lại thao tác khi xe đỗ.");return;}
        if(SystemClock.elapsedRealtime()>deadline){fail("Chưa hoàn tất "+("settings".equals(phase)?"cài đặt cảnh báo":"đăng nhập")+" · bước "+Math.min(index+1,steps.length())+"/"+steps.length()+". "+lookupReason+"; đã dừng tự bấm.");return;}
        if(index>=steps.length()){
            if(!checkpoint(p,phase))return;
            if("login".equals(phase)){
                prefs(this).edit().putBoolean("login_replay_verified",true).apply();
                JSONArray settings=p.optJSONArray("settings");
                if(settings==null||settings.length()==0){busy=false;manual=false;confirmed=true;status(this,"Đã phát lại đăng nhập và nhận diện trang đã học. Chưa lưu bộ cài đặt cảnh báo.");notifyStatus("Đã hoàn tất thao tác đăng nhập đã học.");return;}
                begin("settings",settings);return;
            }
            busy=false;manual=false;confirmed=true;status(this,"Đã hoàn tất bộ thao tác cài đặt đã học. Chưa xác minh âm thanh/GPS nền.");
            notifyStatus("Đã khôi phục bộ cài đặt Vietmap đã học.");return;
        }
        JSONObject step=steps.optJSONObject(index);if(step==null){fail("Bộ thao tác không hợp lệ.");return;}
        AccessibilityNodeInfo n=find(step);if(n==null)return;
        if("scroll".equals(step.optString("action"))){
            JSONObject next=steps.optJSONObject(index+1);
            if(next!=null&&find(next)!=null){index++;scrolls=0;clicked=false;return;}
            if(clicked)return;
            if(scrolls>=6||!n.performAction(step.optInt("direction",1)>0?AccessibilityNodeInfo.ACTION_SCROLL_FORWARD:AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)){
                fail("Không tìm thấy mục cài đặt sau khi cuộn; đã dừng.");return;
            }
            scrolls++;clicked=true;final int token=generation,at=index;
            handler.postDelayed(()->{if(busy&&generation==token&&index==at){clicked=false;if(next==null){index++;scrolls=0;}}},900);
            return;
        }
        if(step.has("checked")){
            AccessibilityNodeInfo state=checkedNode(n);
            if(state==null){fail("Công tắc Vietmap đã đổi; cần học lại.");return;}
            if(state.isChecked()==step.optBoolean("checked")){index++;scrolls=0;clicked=false;deadline=SystemClock.elapsedRealtime()+20000;return;}
        }
        if(clicked)return;
        AccessibilityNodeInfo target=actionTarget(n);
        if(target==null||!target.isClickable()||!target.performAction(AccessibilityNodeInfo.ACTION_CLICK)){fail("Không bấm được nút Vietmap đã học.");return;}
        clicked=true;
        if(!step.has("checked")){
            final int token=generation, at=index;
            handler.postDelayed(()->{if(busy&&generation==token&&index==at){index++;scrolls=0;clicked=false;deadline=SystemClock.elapsedRealtime()+20000;}},900);
        }
    }
    void startRecording(String kind){
        cancel();hideTeaching();recording=true;recordingKind=kind;draft=new JSONArray();manual=false;
        status(this,"Đang học "+("login".equals(kind)?"đăng nhập":"cài đặt")+". Dùng bảng chọn nổi để ghi nhận từng nút.");openVietmap();handler.postDelayed(()->showTeaching(false),600);
    }
    void stopRecording(String home,String finish){
        if(!recording){status(this,"Chưa có lần học đang chạy.");return;}
        recording=false;hideTeaching();
        if(draft.length()==0){status(this,"Chưa học được bước nào; giữ bộ thao tác cũ.");return;}
        try{
            JSONObject p=new JSONObject(prefs(this).getString("profile","{}"));
            if(p.optLong("version",-1)!=version())p=new JSONObject();
            p.put("version",version()).put(recordingKind,draft);
            if(!home.trim().isEmpty())p.put("home",home.trim());if(!finish.trim().isEmpty())p.put("finish",finish.trim());
            if("login".equals(recordingKind))prefs(this).edit().putBoolean("login_replay_verified",false).apply();
            prefs(this).edit().putString("profile",p.toString()).apply();
            status(this,"Đã lưu "+draft.length()+" bước "+("login".equals(recordingKind)?"đăng nhập":"cài đặt")+" trên máy này.");
        }catch(JSONException e){status(this,"Không lưu được bộ thao tác.");}
        draft=new JSONArray();
    }
    void discardRecording(){generation++;recording=false;hideTeaching();draft=new JSONArray();status(this,"Đã hủy lần học; giữ bộ cài đặt trước.");}
    private void hideTeaching(){
        if(teachingView!=null){try{((android.view.WindowManager)getSystemService(WINDOW_SERVICE)).removeView(teachingView);}catch(RuntimeException ignored){}teachingView=null;}
    }
    private void showTeaching(boolean picker){
        hideTeaching();if(!recording)return;
        android.widget.LinearLayout layout=new android.widget.LinearLayout(this);layout.setOrientation(1);layout.setPadding(12,12,12,12);layout.setBackgroundColor(0xffeeeeee);
        teachButton(layout,"Đóng bảng nổi",this::discardRecording);
        if(picker){
            java.util.HashSet<String> seen=new java.util.HashSet<>();
            for(AccessibilityNodeInfo n:nodes(root())){
                if(!n.isVisibleToUser()||!n.isEnabled()||n.isPassword()||label(n).isEmpty()||String.valueOf(n.getClassName()).contains("EditText"))continue;
                AccessibilityNodeInfo target=n;
                for(int i=0;i<4&&!target.isClickable();i++){target=target.getParent();if(target==null)break;}
                if(target==null||!target.isClickable())continue;
                try{
                    JSONObject step=new JSONObject().put("id",id(n)).put("label",label(n));
                    if(n.isCheckable())step.put("checked",!n.isChecked());
                    if(seen.add(step.toString()))teachButton(layout,label(n),()->teachStep(step));
                }catch(JSONException ignored){}
            }
            teachButton(layout,"Đóng danh sách",()->showTeaching(false));
        }else{
            teachButton(layout,"Chọn bước ("+draft.length()+")",()->showTeaching(true));
            teachButton(layout,"Cuộn xuống",()->teachScroll(1));
            teachButton(layout,"Cuộn lên",()->teachScroll(-1));
            teachButton(layout,"Hoàn tất và lưu",this::finishTeaching);
        }
        android.widget.ScrollView scroll=new android.widget.ScrollView(this);scroll.addView(layout);teachingView=scroll;
        android.view.WindowManager.LayoutParams lp=new android.view.WindowManager.LayoutParams(
            picker?(int)(getResources().getDisplayMetrics().widthPixels*.85):android.view.WindowManager.LayoutParams.WRAP_CONTENT,
            picker?(int)(getResources().getDisplayMetrics().heightPixels*.65):android.view.WindowManager.LayoutParams.WRAP_CONTENT,
            android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,android.graphics.PixelFormat.TRANSLUCENT);
        lp.gravity=picker?android.view.Gravity.CENTER:android.view.Gravity.RIGHT|android.view.Gravity.CENTER_VERTICAL;
        try{((android.view.WindowManager)getSystemService(WINDOW_SERVICE)).addView(scroll,lp);}catch(RuntimeException e){teachingView=null;status(this,"Không mở được bảng học thao tác.");}
    }
    private void finishTeaching(){
        if(!recording||draft.length()==0){status(this,"Chưa có bước nào để lưu.");return;}
        JSONArray anchors=screenAnchors();
        if(anchors.length()<2){status(this,"Chưa đọc đủ nội dung trang kết thúc. Chưa lưu lần học; hãy quay về trang chính Vietmap.");return;}
        try{
            JSONObject p=new JSONObject(prefs(this).getString("profile","{}"));if(p.optLong("version",-1)!=version())p=new JSONObject();
            p.put("version",version()).put("login".equals(recordingKind)?"homeAnchors":"finishAnchors",anchors).put(recordingKind,draft);
            int count=draft.length();
            SharedPreferences.Editor editor=prefs(this).edit().putString("profile",p.toString());if("login".equals(recordingKind))editor.putBoolean("login_replay_verified",false);editor.apply();
            generation++;recording=false;hideTeaching();draft=new JSONArray();
            status(this,"Đã lưu "+count+" bước "+("login".equals(recordingKind)?"đăng nhập":"cài đặt")+" trên máy này. Bấm Chạy mode ngay để kiểm tra.");
            startActivity(new Intent(this,QuangDriveActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));
        }catch(JSONException e){status(this,"Không lưu được trang kết thúc.");}
    }
    static String profileSummary(Context c){
        try{JSONObject p=new JSONObject(prefs(c).getString("profile","{}"));JSONArray a=p.optJSONArray("login"),b=p.optJSONArray("settings");
            return "Đã lưu: "+(a==null?0:a.length())+" bước đăng nhập, "+(b==null?0:b.length())+" bước cảnh báo.\n"+(prefs(c).getBoolean("login_replay_verified",false)?"Đã phát lại và nhận diện trang đã học.":"Chưa xác nhận lần học đăng nhập chạy thành công.");
        }catch(JSONException e){return "Chưa có bộ thao tác hợp lệ.";}
    }
    private void teachButton(android.widget.LinearLayout layout,String text,Runnable action){
        android.widget.Button b=new android.widget.Button(this);b.setText(text);b.setOnClickListener(v->action.run());layout.addView(b);
    }
    private void teachScroll(int direction){
        for(AccessibilityNodeInfo n:nodes(root()))if(n.isVisibleToUser()&&n.isScrollable())try{
            teachStep(new JSONObject().put("action","scroll").put("class",String.valueOf(n.getClassName())).put("id",id(n)).put("direction",direction));return;
        }catch(JSONException ignored){}
        status(this,"Không tìm thấy danh sách có thể cuộn.");
    }
    private void teachStep(JSONObject step){
        final int token=generation;
        hideTeaching();handler.postDelayed(()->{
            if(!recording||generation!=token)return;
            AccessibilityNodeInfo n=find(step);
            if(n==null){status(this,"Nút thiếu hoặc trùng nhãn; chưa lưu bước này.");showTeaching(false);return;}
            if(draft.length()>=60){discardRecording();status(this,"Quá 60 bước; đã hủy học thao tác.");return;}
            AccessibilityNodeInfo target=n;
            if(!"scroll".equals(step.optString("action")))for(int i=0;i<4&&!target.isClickable();i++){target=target.getParent();if(target==null)break;}
            if(!"scroll".equals(step.optString("action"))){AccessibilityNodeInfo state=checkedNode(n);if(state!=null)try{step.put("checked",!state.isChecked());}catch(JSONException ignored){}}
            int action="scroll".equals(step.optString("action"))?(step.optInt("direction")>0?AccessibilityNodeInfo.ACTION_SCROLL_FORWARD:AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD):AccessibilityNodeInfo.ACTION_CLICK;
            if(target==null||!target.performAction(action)){status(this,"Không thực hiện được bước đã chọn.");showTeaching(false);return;}
            draft.put(step);status(this,"Đã học "+draft.length()+" bước.");
            handler.postDelayed(()->{
                if(!recording||generation!=token)return;
                if(step.has("checked")){
                    AccessibilityNodeInfo matched=find(step);AccessibilityNodeInfo checked=matched==null?null:checkedNode(matched);
                    if(checked==null||!checked.isCheckable()||checked.isChecked()!=step.optBoolean("checked")){discardRecording();status(this,"Chưa xác nhận được công tắc; đã hủy lần học.");return;}
                }
                showTeaching(false);
            },700);
        },200);
    }
    void testSettings(){if(locked()||audioMode()!=0){status(this,"Chưa thử cài đặt: hãy kết thúc cuộc gọi và mở khóa điện thoại trước.");return;}if(!prefs(this).getBoolean("enabled",false)){status(this,"Bật mode trước khi thử cài đặt.");return;}JSONObject p=profile();if(p!=null&&p.optJSONArray("settings")!=null){manual=true;begin("settings",p.optJSONArray("settings"));openVietmap();}}
    static String diagnostic(Context c){
        QuangDriveAccessibilityService s=instance;
        long observed=prefs(c).getLong("last_tree_at",0);
        String last=observed==0?"Chưa ghi nhận cây giao diện Vietmap":"Lần thấy VML gần nhất: "+android.text.format.DateFormat.format("dd/MM HH:mm:ss",observed)+" · "+prefs(c).getInt("last_tree_count",0)+" nút";
        return "Lên xe · Vietmap\n"+profileSummary(c)+"\n"+prefs(c).getString("status","")+"\nTrợ năng: "+(s!=null)+
            "\nTự chạy: "+prefs(c).getBoolean("enabled",false)+"\n"+last+
            (s==null?"":"\nAA hiện tại: "+s.car+"; khóa: "+s.locked()+"; cây VML hiện tại: "+s.nodes(s.root()).size()+" nút (có thể bằng 0 khi đang ở QuangTV)\nTác vụ: "+(s.busy?(s.pausedAt>=0?"tạm dừng · ":"")+s.phase+" · bước "+Math.min(s.index+1,s.steps.length())+"/"+s.steps.length():s.awaitingStart?"chờ giao diện đăng nhập":"không chạy")+"\nNhận diện: "+s.lookupReason);
    }
    private void notifyStatus(String message){
        NotificationManager manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("quang_drive","Lên xe · Vietmap",NotificationManager.IMPORTANCE_DEFAULT));
        Intent intent=new Intent(this,QuangDriveActivity.class);
        Notification n=new Notification.Builder(this,"quang_drive").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Lên xe · Vietmap").setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message)).setContentIntent(PendingIntent.getActivity(this,0,intent,PendingIntent.FLAG_IMMUTABLE)).setAutoCancel(true).build();
        try{manager.notify(2708,n);}catch(SecurityException ignored){}
    }
    @Override public void onInterrupt(){hideTeaching();recording=false;cancel();status(this,"Trợ năng bị ngắt; chưa xác minh Vietmap.");}
    @Override public void onDestroy(){stopCarMedia();hideTeaching();handler.removeCallbacksAndMessages(null);if(connection!=null)connection.cancelOperation(1);try{unregisterReceiver(receiver);}catch(IllegalArgumentException ignored){}if(instance==this)instance=null;car=false;updateAwake();super.onDestroy();}
}
