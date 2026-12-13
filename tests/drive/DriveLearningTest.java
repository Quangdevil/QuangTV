package app.quangtv.drivetests;
import android.app.*;import android.content.*;import android.os.*;import android.view.accessibility.*;import java.util.*;import org.json.*;

/** Isolated synthetic UI only; never attach this instrumentation to a personal installation. */
public final class DriveLearningTest extends Instrumentation {
 private UiAutomation ui;
 public void onCreate(Bundle arguments){super.onCreate(arguments);start();}
 public void onStart(){
  Bundle result=new Bundle();
  try{
   ui=getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES);
   android.accessibilityservice.AccessibilityServiceInfo info=ui.getServiceInfo();info.flags|=android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;ui.setServiceInfo(info);
   getTargetContext().startActivity(new Intent().setClassName("app.quangtv.driveqa","app.tvviewer.player.QuangDriveActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));Thread.sleep(1000);
   click("3. Học bộ cài đặt cảnh báo","app.quangtv.driveqa",true);Thread.sleep(1200);
   String[] labels={"Cài đặt","Camera","Camera","Giữ nhạc","Giữ nhạc","Ngưỡng","3 km/h","Trở về"};
   for(int i=0;i<labels.length;i++){
    click("Chọn bước ("+i+")","app.quangtv.driveqa",false);Thread.sleep(300);
    click(labels[i],"app.quangtv.driveqa",true);Thread.sleep(1200);
   }
   click("Về QuangTV để lưu","app.quangtv.driveqa",false);Thread.sleep(500);
   click("Lưu lần học vừa thực hiện","app.quangtv.driveqa",true);Thread.sleep(500);
   JSONObject profile=new JSONObject(getTargetContext().getSharedPreferences("quang_drive_v1",0).getString("profile","{}"));JSONArray settings=profile.getJSONArray("settings");
   if(settings.length()!=labels.length)throw new AssertionError("Expected 8 learned steps, got "+settings);
   for(int i=0;i<labels.length;i++)if(!labels[i].equals(settings.getJSONObject(i).optString("label")))throw new AssertionError(settings.toString());
   if(settings.getJSONObject(1).getBoolean("checked")||!settings.getJSONObject(2).getBoolean("checked"))throw new AssertionError("Camera states not learned");
   if(settings.getJSONObject(3).getBoolean("checked")||!settings.getJSONObject(4).getBoolean("checked"))throw new AssertionError("Music states not learned");
   result.putString("stream","PASS: floating picker learned navigation, toggle states and threshold selection from synthetic UI\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable e){result.putString("stream","FAIL: "+e+"\n");finish(Activity.RESULT_CANCELED,result);}
 }
 private List<AccessibilityNodeInfo> nodes(){
  List<AccessibilityNodeInfo> out=new ArrayList<>();ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();
  for(AccessibilityWindowInfo w:ui.getWindows()){AccessibilityNodeInfo n=w.getRoot();if(n!=null)q.add(n);}
  while(!q.isEmpty()&&out.size()<2500){AccessibilityNodeInfo n=q.removeFirst();out.add(n);for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo c=n.getChild(i);if(c!=null)q.add(c);}}return out;
 }
 private void click(String label,String pkg,boolean scroll)throws Exception{
  for(int attempt=0;attempt<16;attempt++){
   List<AccessibilityNodeInfo> list=nodes();
   for(AccessibilityNodeInfo n:list)if(pkg.contentEquals(n.getPackageName()==null?"":n.getPackageName())&&label.contentEquals(n.getText()==null?"":n.getText())&&n.isVisibleToUser()){
    AccessibilityNodeInfo target=n;for(int i=0;i<4&&!target.isClickable();i++){target=target.getParent();if(target==null)break;}
    if(target!=null&&target.performAction(AccessibilityNodeInfo.ACTION_CLICK))return;
   }
   if(scroll)for(AccessibilityNodeInfo n:list)if(pkg.contentEquals(n.getPackageName()==null?"":n.getPackageName())&&n.isScrollable()&&n.isVisibleToUser())n.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);
   Thread.sleep(400);
  }
  throw new AssertionError("Missing "+label);
 }
}
