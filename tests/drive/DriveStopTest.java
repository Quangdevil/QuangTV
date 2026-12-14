package app.quangtv.drivetests;
import android.app.*;import android.content.*;import android.os.*;import android.view.accessibility.*;import java.util.*;import org.json.*;

/** Isolated synthetic UI only; never attach this instrumentation to a personal installation. */
public final class DriveStopTest extends Instrumentation {
 private UiAutomation ui;
 public void onCreate(Bundle arguments){super.onCreate(arguments);start();}
 public void onStart(){
  Bundle result=new Bundle();
  try{
   ui=getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES);
   android.accessibilityservice.AccessibilityServiceInfo info=ui.getServiceInfo();info.flags|=android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;ui.setServiceInfo(info);
   Intent setup=new Intent().setClassName("app.quangtv.driveqa","app.tvviewer.player.QuangDriveActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);
   getTargetContext().startActivity(setup);Thread.sleep(700);
   click("3. Học bộ cài đặt cảnh báo","app.quangtv.driveqa",true);Thread.sleep(900);
   getTargetContext().startActivity(setup);Thread.sleep(500);
   click("Dừng mode","app.quangtv.driveqa",true);Thread.sleep(1500);
   assertClosed();
   result.putString("stream","PASS: Stop mode dismissed the active teaching overlay and it stayed closed\n");finish(Activity.RESULT_OK,result);
  }catch(Throwable e){result.putString("stream","FAIL: "+e+"\n");finish(Activity.RESULT_CANCELED,result);}
 }
 private void assertClosed(){
  for(AccessibilityNodeInfo n:nodes())if(n.isVisibleToUser()&&"app.quangtv.driveqa".contentEquals(n.getPackageName()==null?"":n.getPackageName())&&(String.valueOf(n.getText()).startsWith("Chọn bước (")||"Đóng bảng nổi".contentEquals(n.getText()==null?"":n.getText())))throw new AssertionError("Overlay remained after close");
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
