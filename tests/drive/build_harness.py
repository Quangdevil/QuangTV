from pathlib import Path
import subprocess,shutil,os
r=Path.cwd();base=r/'.local-tests/drive';sdk=Path(os.environ.get('ANDROID_HOME',str(Path.home()/'.local/share/autodev/android-sdk')));bt=sdk/'build-tools/36.0.0';java=Path(os.environ.get('JAVA_HOME',str(Path.home()/'.local/share/autodev/jdk-17/Contents/Home')))/'bin';jar=sdk/'platforms/android-36/android.jar'
os.environ['JAVA_HOME']=str(java.parent);os.environ['PATH']=str(java)+':'+os.environ['PATH']
def run(*args):subprocess.run([str(a) for a in args],check=True,stdout=subprocess.DEVNULL)
def build(name,package,sources,manifest,resources):
 d=base/name;d.mkdir(exist_ok=True);(d/'classes').mkdir(exist_ok=True);(d/'res/xml').mkdir(parents=True,exist_ok=True)
 (d/'AndroidManifest.xml').write_text(manifest)
 for path,value in resources.items():p=d/'res'/path;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(value)
 run(bt/'aapt2','compile','--dir',d/'res','-o',d/'res.zip')
 run(bt/'aapt2','link','-I',jar,'--manifest',d/'AndroidManifest.xml','-o',d/'base.apk',d/'res.zip')
 run(java/'javac','-cp',jar,'-d',d/'classes',*sources)
 run(bt/'d8','--lib',jar,'--min-api','26','--output',d,*list((d/'classes').rglob('*.class')))
 shutil.copyfile(d/'base.apk',d/'app.apk')
 import zipfile
 with zipfile.ZipFile(d/'app.apk','a') as z:z.write(d/'classes.dex','classes.dex')
 run(bt/'apksigner','sign','--ks',r/'vendor/android-auto/preview-only.jks','--ks-pass','pass:android','--key-pass','pass:android',d/'app.apk')
 return d/'app.apk'
xml='''<accessibility-service xmlns:android="http://schemas.android.com/apk/res/android" android:accessibilityEventTypes="typeAllMask" android:packageNames="vn.vietmap.live" android:accessibilityFeedbackType="feedbackGeneric" android:canRetrieveWindowContent="true" android:accessibilityFlags="flagReportViewIds|flagRetrieveInteractiveWindows" />'''
qa=build('harness','app.quangtv.driveqa',list((r/'overrides').glob('QuangDrive*.java')),'''<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="app.quangtv.driveqa"><uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35"/><uses-permission android:name="android.permission.POST_NOTIFICATIONS"/><queries><package android:name="vn.vietmap.live"/><provider android:authorities="androidx.car.app.connection"/></queries><application android:debuggable="true" android:label="Drive QA"><activity android:name="app.tvviewer.player.QuangDriveActivity" android:exported="true"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity><service android:name="app.tvviewer.player.QuangDriveAccessibilityService" android:exported="true" android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE"><intent-filter><action android:name="android.accessibilityservice.AccessibilityService"/></intent-filter><meta-data android:name="android.accessibilityservice" android:resource="@xml/drive"/></service></application></manifest>''',{'xml/drive.xml':xml})
fixture=base/'Fixture.java';fixture.write_text('''package vn.vietmap.live;
import android.app.*;import android.os.*;import android.widget.*;import android.content.*;
public final class Fixture extends Activity {
 LinearLayout body;
 public void onCreate(Bundle b){super.onCreate(b);login();}
 void screen(){body=new LinearLayout(this);body.setOrientation(1);body.setPadding(0,300,0,0);setContentView(body);}
 void button(String text,Runnable action){Button b=new Button(this);b.setText(text);b.setOnClickListener(v->action.run());body.addView(b);}
 void text(String value){TextView t=new TextView(this);t.setText(value);body.addView(t);}
 void login(){screen();text("SIMULATION ONLY - NOT VIETMAP");text("Đăng nhập");button("Đăng nhập",()->{getPreferences(0).edit().clear().apply();home();});}
 void home(){screen();text("Trang chính thử nghiệm");button("Cài đặt",()->settings());button("Đăng xuất thử",()->login());}
 void settings(){screen();toggle("Camera", "camera");toggle("Giữ nhạc", "music");button("Ngưỡng",()->threshold());button("Trở về",()->home());}
 void threshold(){screen();button("3 km/h",()->{getPreferences(0).edit().putInt("speed",3).apply();settings();});}
 void toggle(String name,String key){Switch s=new Switch(this);s.setText(name);s.setChecked(getPreferences(0).getBoolean(key,false));s.setOnCheckedChangeListener((v,on)->getPreferences(0).edit().putBoolean(key,on).apply());body.addView(s);}
}''')
fixtureapk=build('fixture','vn.vietmap.live',[fixture],'''<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="vn.vietmap.live" android:versionCode="1"><uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35"/><application android:debuggable="true" android:label="SIMULATED Vietmap"><activity android:name="vn.vietmap.live.Fixture" android:exported="true" android:launchMode="singleTask"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity></application></manifest>''',{'xml/empty.xml':'<empty />'})
print(qa);print(fixtureapk)
instrumentation=build('instrumentation','app.quangtv.drivetests',[r/'tests/drive/DriveLearningTest.java',r/'tests/drive/DriveStopTest.java'],'''<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="app.quangtv.drivetests"><uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35"/><application android:label="Drive QA instrumentation"/><instrumentation android:name="app.quangtv.drivetests.DriveLearningTest" android:targetPackage="vn.vietmap.live"/><instrumentation android:name="app.quangtv.drivetests.DriveStopTest" android:targetPackage="vn.vietmap.live"/></manifest>''',{'xml/empty.xml':'<empty />'})
print(instrumentation)
