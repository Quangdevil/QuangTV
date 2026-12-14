package app.quangtv.aaprobe;
import android.app.*;import android.os.*;import android.view.accessibility.*;import java.util.*;
public final class AaProbe extends Instrumentation {
 String wanted;public void onCreate(Bundle args){super.onCreate(args);wanted=args.getString("label","Mây · Video");start();}
 public void onStart(){Bundle out=new Bundle();try{
  UiAutomation ui=getUiAutomation(UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES);
  android.accessibilityservice.AccessibilityServiceInfo info=ui.getServiceInfo();info.flags|=android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;ui.setServiceInfo(info);
  List<String> seen=new ArrayList<>();boolean clicked=false;
  for(int retry=0;retry<10&&!clicked;retry++){
   android.util.SparseArray<List<AccessibilityWindowInfo>> all=ui.getWindowsOnAllDisplays();
   for(int i=0;i<all.size();i++)for(AccessibilityWindowInfo w:all.valueAt(i)){
    ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();if(w.getRoot()!=null)q.add(w.getRoot());int count=0;
    while(!q.isEmpty()&&count++<3000){AccessibilityNodeInfo n=q.removeFirst();String text=String.valueOf(n.getText()),desc=String.valueOf(n.getContentDescription());if(seen.size()<120&&(!"null".equals(text)||!"null".equals(desc)))seen.add("display="+all.keyAt(i)+" "+text+" / "+desc);
     if(text.contains(wanted)||desc.contains(wanted)){AccessibilityNodeInfo t=n;for(int j=0;j<5&&t!=null&&!t.isClickable();j++)t=t.getParent();if(t!=null&&t.performAction(AccessibilityNodeInfo.ACTION_CLICK)){clicked=true;out.putString("stream","Clicked "+wanted+" on display "+all.keyAt(i)+"\n");break;}}
     for(int c=0;c<n.getChildCount();c++){AccessibilityNodeInfo child=n.getChild(c);if(child!=null)q.add(child);}
    }
    if(clicked)break;
   }
   if(!clicked)Thread.sleep(500);
  }
  if(!clicked)out.putString("stream","NOT FOUND "+wanted+"\n"+String.join("\n",seen));finish(clicked?Activity.RESULT_OK:Activity.RESULT_CANCELED,out);
 }catch(Throwable e){out.putString("stream",e.toString());finish(Activity.RESULT_CANCELED,out);}}
}
