from pathlib import Path
import subprocess,time,json,xml.etree.ElementTree as E,re
adb='../.tools/sdk/platform-tools/adb'
def sh(*a):return subprocess.check_output([adb,'shell',*a],text=True)
def prefs(pkg,file):return sh('run-as',pkg,'cat','shared_prefs/'+file+'.xml')
def tap(label):
 for _ in range(12):
  sh('uiautomator','dump','/sdcard/drive-test.xml');root=E.fromstring(sh('cat','/sdcard/drive-test.xml'))
  for n in root.iter('node'):
   if n.get('text')==label:
    b=list(map(int,re.findall(r'\d+',n.get('bounds'))));sh('input','tap',str((b[0]+b[2])//2),str((b[1]+b[3])//2));return
  sh('input','swipe','500','1700','500','650','250');time.sleep(.3)
 raise AssertionError('missing '+label)
assert sh("getprop","ro.kernel.qemu").strip()=="1", "Run only on an isolated emulator"
assert ".Fixture" in sh("cmd","package","resolve-activity","--brief","vn.vietmap.live"), "Synthetic fixture required"
# Seed the same schema saved by phone calibration, with nonpersonal fixture labels only.
profile={'version':1,'home':'Trang chính thử nghiệm','finish':'Trang chính thử nghiệm','login':[{'id':'old.generated.login.id','label':'  Đăng\nnhập  '}],'settings':[{'label':'Cài đặt'},{'label':'Camera','checked':True},{'label':'Giữ nhạc','checked':True},{'label':'Ngưỡng'},{'label':'3 km/h'},{'label':'Trở về'}]}
sh('am','force-stop','app.quangtv.driveqa')
root=E.Element('map');E.SubElement(root,'boolean',name='enabled',value='true');E.SubElement(root,'string',name='profile').text=json.dumps(profile,ensure_ascii=False)
p=Path('.local-tests/drive/prefs.xml');E.ElementTree(root).write(p,encoding='utf-8',xml_declaration=True)
subprocess.run([adb,'push',str(p),'/data/local/tmp/drive-prefs.xml'],check=True,stdout=subprocess.DEVNULL)
sh('run-as','app.quangtv.driveqa','mkdir','-p','shared_prefs')
sh('run-as','app.quangtv.driveqa','cp','/data/local/tmp/drive-prefs.xml','shared_prefs/quang_drive_v1.xml')
sh('am','start','-n','app.quangtv.driveqa/app.tvviewer.player.QuangDriveActivity');time.sleep(2)
sh('settings','put','secure','enabled_accessibility_services','app.quangtv.driveqa/app.tvviewer.player.QuangDriveAccessibilityService');sh('settings','put','secure','accessibility_enabled','1');time.sleep(2)
tap('Chạy mode ngay')
end=time.monotonic()+45
while time.monotonic()<end:
 s=prefs('app.quangtv.driveqa','quang_drive_v1')
 if 'hoàn tất bộ thao tác' in s:break
 time.sleep(1)
else:raise AssertionError(s)
actual=prefs('vn.vietmap.live','Fixture')
assert 'name="camera" value="true"' in actual,actual
assert 'name="music" value="true"' in actual,actual
assert 'name="speed" value="3"' in actual,actual
Path('.local-tests/drive/runtime-result.json').write_text(json.dumps({'fixtureOnly':True,'login':True,'camera':True,'keepMusicSetting':True,'speedThreshold':3,'realVietmapTested':False},indent=2))
Path('.local-tests/drive/fixture-result.png').write_bytes(subprocess.check_output([adb,'exec-out','screencap','-p']))
print(s);print(actual);print('PASS simulated login and settings restore')
