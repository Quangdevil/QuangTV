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
    private long deadline, lastNotice = -120000;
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
        info.flags|=AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS|AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
        setServiceInfo(info);
        connection=new AsyncQueryHandler(getContentResolver()){
            @Override protected void onQueryComplete(int token,Object cookie,Cursor cursor){
                boolean connected=false;
                if(cursor!=null)try(Cursor c=cursor){int column=c.getColumnIndex("CarConnectionState");connected=column>=0&&c.moveToFirst()&&c.getInt(column)==2;}catch(RuntimeException ignored){}
                boolean start=connected&&!car;car=connected;android.util.Log.d("QuangDrive","car="+car+" manual="+manual);
                if(start)request(false);
                if(!car&&!manual){pending=false;cancel();}
                updateAwake();
            }
        };
        IntentFilter filter=new IntentFilter("androidx.car.app.connection.action.CAR_CONNECTION_UPDATED");
        if(Build.VERSION.SDK_INT>=33)registerReceiver(receiver,filter,Context.RECEIVER_EXPORTED);else registerReceiver(receiver,filter);
        queryConnection();handler.post(tick);
        status(this,"Trợ năng đã bật. Chưa xác minh Vietmap.");
    }
    private void queryConnection(){try{connection.cancelOperation(1);connection.startQuery(1,null,Uri.parse("content://androidx.car.app.connection"),new String[]{"CarConnectionState"},null,null,null);}catch(RuntimeException e){car=false;}}
    private final Runnable tick=new Runnable(){public void run(){
        if(!prefs(QuangDriveAccessibilityService.this).getBoolean("enabled",false)){pending=false;cancel();}
        else if(pending&&!locked()){pending=false;openVietmap();}
        updateAwake();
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
        if(locked()){pending=true;status(this,"Điện thoại đang khóa; chờ mở khóa để kiểm tra Vietmap.");return;}
        openVietmap();
    }
    private void openVietmap(){
        Intent launch=getPackageManager().getLaunchIntentForPackage(VML);
        if(launch==null){status(this,"Chưa cài Vietmap Live.");return;}
        try{startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));status(this,"Đã mở Vietmap; đang chờ nhận diện phiên đăng nhập.");}
        catch(RuntimeException e){status(this,"Android chưa cho mở Vietmap. Kiểm tra quyền chạy nền khi xe đỗ.");}
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent event){
        if(!VML.contentEquals(event.getPackageName()==null?"":event.getPackageName()))return;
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
        for(AccessibilityWindowInfo w:getWindows()){
            AccessibilityNodeInfo n=w.getRoot();
            if(n!=null&&VML.contentEquals(n.getPackageName()==null?"":n.getPackageName())&&n.isVisibleToUser())return n;
        }
        AccessibilityNodeInfo n=getRootInActiveWindow();
        return n!=null&&VML.contentEquals(n.getPackageName()==null?"":n.getPackageName())?n:null;
    }
    private List<AccessibilityNodeInfo> nodes(AccessibilityNodeInfo root){
        ArrayList<AccessibilityNodeInfo> out=new ArrayList<>();
        if(root==null)return out;
        ArrayDeque<AccessibilityNodeInfo> queue=new ArrayDeque<>();queue.add(root);
        while(!queue.isEmpty()&&out.size()<1500){AccessibilityNodeInfo n=queue.removeFirst();out.add(n);for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)queue.add(c);}}
        return out;
    }
    private AccessibilityNodeInfo find(JSONObject selector){
        AccessibilityNodeInfo found=null;
        for(AccessibilityNodeInfo n:nodes(root()))if(n.isVisibleToUser()&&n.isEnabled()&&!n.isPassword()&&("scroll".equals(selector.optString("action"))?(n.isScrollable()&&selector.optString("class").equals(String.valueOf(n.getClassName()))&&(selector.optString("id").isEmpty()||selector.optString("id").equals(id(n)))):QuangDrivePolicy.matches(selector.optString("id"),selector.optString("label"),id(n),label(n)))){
            if(found!=null)return null;found=n;
        }
        return found;
    }
    private boolean marker(String text){
        if(text.trim().isEmpty())return false;
        for(AccessibilityNodeInfo n:nodes(root()))if(n.isVisibleToUser()&&!n.isPassword()&&text.equals(label(n)))return true;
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
        if(locked()||root()==null)return;
        JSONObject p=profile();if(p==null)return;
        JSONArray login=p.optJSONArray("login");
        if(login==null||login.length()==0){status(this,"Chưa học nút đăng nhập Vietmap.");return;}
        JSONObject first=login.optJSONObject(0);
        if(first!=null&&find(first)!=null){
            if(!acquireAttempt()){status(this,"Đã giới hạn đăng nhập lại: tối đa 3 lần/15 phút, cách nhau 2 phút.");return;}
            confirmed=false;begin("login",login);
        }else if(!confirmed&&marker(p.optString("home"))){status(this,"Đã nhận diện màn hình Vietmap đã đăng nhập. Chưa kiểm tra lại toàn bộ cài đặt.");}
    }
    private void begin(String kind,JSONArray recipe){phase=kind;steps=recipe;index=0;scrolls=0;busy=true;clicked=false;deadline=SystemClock.elapsedRealtime()+20000;status(this,"Đang "+("login".equals(kind)?"đăng nhập lại":"khôi phục cài đặt")+" Vietmap.");}
    private void cancel(){generation++;busy=false;clicked=false;confirmed=false;}
    private void fail(String reason){cancel();manual=false;status(this,reason);notifyStatus(reason);}
    private void advance(){
        if(!busy)return;
        if(locked()){fail("Chưa hoàn tất: điện thoại đã khóa. Không tự mở khóa.");return;}
        JSONObject p=profile();if(p==null){fail("Phiên bản Vietmap thay đổi; cần học lại thao tác khi xe đỗ.");return;}
        if(SystemClock.elapsedRealtime()>deadline){fail("Chưa xác minh được thao tác Vietmap; đã dừng tự bấm.");return;}
        if(index>=steps.length()){
            String expected=p.optString("login".equals(phase)?"home":"finish");
            if(!marker(expected))return;
            if("login".equals(phase)){
                JSONArray settings=p.optJSONArray("settings");
                if(settings==null||settings.length()==0){fail("Đã đăng nhập; chưa có bộ cài đặt đã học để khôi phục.");return;}
                begin("settings",settings);return;
            }
            busy=false;manual=false;confirmed=true;status(this,"Đã xác nhận đăng nhập và hoàn tất bộ thao tác cài đặt đã học. Chưa xác minh âm thanh/GPS nền.");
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
        AccessibilityNodeInfo target=n;
        for(int i=0;i<4&&!target.isClickable();i++){target=target.getParent();if(target==null)return;}
        if(!target.isClickable()||!target.performAction(AccessibilityNodeInfo.ACTION_CLICK)){fail("Không bấm được nút Vietmap đã học.");return;}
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
            p.put("version",version()).put("home",home.trim()).put("finish",finish.trim()).put(recordingKind,draft);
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
            teachButton(layout,"Về QuangTV để lưu",()->{hideTeaching();startActivity(new Intent(this,QuangDriveActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_REORDER_TO_FRONT));});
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
    void testSettings(){if(!prefs(this).getBoolean("enabled",false)){status(this,"Bật mode trước khi thử cài đặt.");return;}JSONObject p=profile();if(p!=null&&p.optJSONArray("settings")!=null){manual=true;begin("settings",p.optJSONArray("settings"));openVietmap();}}
    private void notifyStatus(String message){
        NotificationManager manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("quang_drive","Lên xe · Vietmap",NotificationManager.IMPORTANCE_DEFAULT));
        Intent intent=new Intent(this,QuangDriveActivity.class);
        Notification n=new Notification.Builder(this,"quang_drive").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Lên xe · Vietmap").setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message)).setContentIntent(PendingIntent.getActivity(this,0,intent,PendingIntent.FLAG_IMMUTABLE)).setAutoCancel(true).build();
        try{manager.notify(2708,n);}catch(SecurityException ignored){}
    }
    @Override public void onInterrupt(){hideTeaching();recording=false;cancel();status(this,"Trợ năng bị ngắt; chưa xác minh Vietmap.");}
    @Override public void onDestroy(){hideTeaching();handler.removeCallbacksAndMessages(null);if(connection!=null)connection.cancelOperation(1);try{unregisterReceiver(receiver);}catch(IllegalArgumentException ignored){}if(instance==this)instance=null;car=false;updateAwake();super.onDestroy();}
}
