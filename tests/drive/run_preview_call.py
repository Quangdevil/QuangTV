from pathlib import Path
import subprocess as S,time,re,xml.etree.ElementTree as E,json,os
adb='../.tools/sdk/platform-tools/adb';pkg='com.quangduren.quangtv.autopreview2';out=Path(os.environ.get('QUANGTV_QA_OUTPUT','.local-tests/vml78'));out.mkdir(parents=True,exist_ok=True)
def sh(*args):return S.check_output([adb,'shell',*args],text=True)
def find(label,scroll=False):
 for retry in range(9):
  sh('uiautomator','dump','/sdcard/preview-drive-ui.xml');tree=E.fromstring(sh('cat','/sdcard/preview-drive-ui.xml'))
  for n in tree.iter('node'):
   if n.get('text','').split('\n')[0].casefold()==label.casefold() or n.get('content-desc','').split('\n')[0].casefold()==label.casefold():
    a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds')))
    if c>a and d>b:return str((a+c)//2),str((b+d)//2)
  if scroll:sh('input','swipe','500','1850','500','700','250')
  time.sleep(.4)
 raise AssertionError('Missing '+label)
def tap(label):sh('input','-d','0','tap',*find(label))
assert sh('getprop','ro.kernel.qemu').strip()=='1'
assert '.Fixture' in sh('cmd','package','resolve-activity','--brief','vn.vietmap.live')
sh('settings','put','secure','enabled_accessibility_services','null');sh('am','force-stop',pkg)
S.run([adb,'install','-r','.local-tests/drive/preview-seed/app.apk'],check=True,stdout=S.DEVNULL)
seed=sh('am','instrument','-w','app.quangtv.drivefixtureseed/.SeedPreviewFixture');assert 'Synthetic profile seeded' in seed,seed
sh('am','force-stop',pkg);sh('am','force-stop','vn.vietmap.live');sh('am','start','-n','vn.vietmap.live/.Fixture');time.sleep(.5)
sh('uiautomator','dump','/sdcard/preview-drive-ui.xml');tree=E.fromstring(sh('cat','/sdcard/preview-drive-ui.xml'))
n=next(n for n in tree.iter('node') if n.get('text')=='Đăng nhập' and n.get('clickable')=='true');a,b,c,d=map(int,re.findall(r'\d+',n.get('bounds')));sh('input','tap',str((a+c)//2),str((b+d)//2))
sh('am','start','-n',pkg+'/app.tvviewer.player.MainActivity');time.sleep(2)
tap('Cài đặt');tap('Lên xe · Vietmap');point=find('Thử khôi phục bộ cài đặt (khi xe đỗ)',True)
sh('settings','put','secure','enabled_accessibility_services',pkg+'/app.tvviewer.player.QuangDriveAccessibilityService');sh('settings','put','secure','accessibility_enabled','1');time.sleep(1.5);sh('logcat','-c')
sh('input','-d','0','tap',*point)
try:
 S.check_output([adb,'emu','gsm','call','5551234']);time.sleep(2.5)
 sh('am','start','-a','android.intent.action.DIAL');time.sleep(.5)
 before=sh('dumpsys','audio');assert re.search(r'mAudioModeOwner:.*mMode=1[,\]]',before),before[-2000:]
 frozen=sh('run-as','vn.vietmap.live','cat','shared_prefs/Fixture.xml');time.sleep(3)
 assert frozen==sh('run-as','vn.vietmap.live','cat','shared_prefs/Fixture.xml'),'Fixture changed during call'
 out.joinpath('call-audio.txt').write_text(before)
finally:S.check_output([adb,'emu','gsm','cancel','5551234'])
# Do not return to the fixture manually; verify automatic return after the interruption.
end=time.monotonic()+25
while time.monotonic()<end:
 logs=sh('logcat','-d','-s','QuangDrive:I','*:S')
 check=sh('run-as','vn.vietmap.live','cat','shared_prefs/Fixture.xml')
 if all(f'name=\"{k}\" value=\"{v}\"' in check for k,v in [('camera','true'),('music','true'),('speed','3')]):break
 time.sleep(.6)
else:raise AssertionError(logs)
actual=sh('run-as','vn.vietmap.live','cat','shared_prefs/Fixture.xml');assert all(f'name="{k}" value="{v}"' in actual for k,v in [('camera','true'),('music','true'),('speed','3')]),actual
out.joinpath('full-apk-call.log').write_text(logs);out.joinpath('full-apk-call.json').write_text(json.dumps({'actualPreviewApk':True,'syntheticVietmap':True,'emulatedIncomingCall':True,'paused':True,'noSettingsChangesDuringCall':True,'automaticReturnAfterCall':True,'camera':True,'music':True,'speed':3,'realSamsungTested':False},indent=2))
time.sleep(7);sh('input','-d','0','keyevent','KEYCODE_BACK');time.sleep(1)
out.joinpath('completed-phone.png').write_bytes(S.check_output([adb,'exec-out','screencap','-p']))
print('PASS exact Preview APK: settings-only replay paused during emulator GSM call, no fixture settings changed during call, returned to VML and completed all settings')
