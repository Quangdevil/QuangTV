from pathlib import Path
import subprocess as S,json,time,re,xml.etree.ElementTree as E
adb='../.tools/sdk/platform-tools/adb';base=Path('.local-tests/drive')
def sh(*args):return S.check_output([adb,'shell',*args],text=True)
def probe(op=''):
 raw=sh('am','broadcast','-n','app.quangtv.driveqa/.DriveReplayProbe','--es','op',op or 'status')
 match=re.search(r'data="(.*)"',raw);assert match,raw
 return json.loads(match.group(1))
def seed(settings):
 sh('settings','put','secure','enabled_accessibility_services','null');sh('am','force-stop','app.quangtv.driveqa')
 sh('am','force-stop','vn.vietmap.live');sh('am','start','-n','vn.vietmap.live/.Fixture');time.sleep(.5)
 sh('uiautomator','dump','/sdcard/drive-probe-ui.xml');tree=E.fromstring(sh('cat','/sdcard/drive-probe-ui.xml'))
 button=next(n for n in tree.iter('node') if n.get('text')=='Đăng nhập' and n.get('clickable')=='true')
 a,b,c,d=map(int,re.findall(r'\d+',button.get('bounds')));sh('input','-d','0','tap',str((a+c)//2),str((b+d)//2));time.sleep(.3)
 profile={'version':1,'home':'Trang chính thử nghiệm','finish':'Trang chính thử nghiệm','login':[{'label':'LOGIN MUST NOT RUN'}],'settings':settings}
 root=E.Element('map');E.SubElement(root,'boolean',name='enabled',value='true');E.SubElement(root,'string',name='profile').text=json.dumps(profile,ensure_ascii=False)
 file=base/'probe-prefs.xml';E.ElementTree(root).write(file,encoding='utf-8',xml_declaration=True)
 S.run([adb,'push',str(file),'/data/local/tmp/drive-probe.xml'],check=True,stdout=S.DEVNULL)
 sh('run-as','app.quangtv.driveqa','mkdir','-p','shared_prefs');sh('run-as','app.quangtv.driveqa','cp','/data/local/tmp/drive-probe.xml','shared_prefs/quang_drive_v1.xml')
 sh('settings','put','secure','enabled_accessibility_services','app.quangtv.driveqa/app.tvviewer.player.QuangDriveAccessibilityService');sh('settings','put','secure','accessibility_enabled','1');time.sleep(1.5)
assert sh('getprop','ro.kernel.qemu').strip()=='1'
assert '.Fixture' in sh('cmd','package','resolve-activity','--brief','vn.vietmap.live')
settings=[{'label':'Cài đặt'},{'label':'Camera','checked':True},{'label':'Giữ nhạc','checked':True},{'label':'Ngưỡng'},{'label':'3 km/h'},{'label':'Trở về'}]
seed(settings)
first=probe('settings');assert first['busy'] and first['phase']=='settings' and not first['awaitingStart'],first
assert 'khôi phục cài đặt' in first['status'] and 'đăng nhập' not in first['status'],first
end=time.monotonic()+30
while time.monotonic()<end:
 state=probe()
 if not state['busy']:break
 time.sleep(.5)
assert 'hoàn tất bộ thao tác' in state['status'],state
actual=sh('run-as','vn.vietmap.live','cat','shared_prefs/Fixture.xml')
assert all(f'name="{k}" value="{v}"' in actual for k,v in [('camera','true'),('music','true'),('speed','3')]),actual
sh('am','start','-n','app.quangtv.driveqa/app.tvviewer.player.QuangDriveActivity');time.sleep(.7)
report=probe()['diagnostic'];assert 'Lần thấy VML gần nhất:' in report and 'cây VML hiện tại: 0 nút' in report,report
seed(settings);probe('settings')
try:
 S.check_output([adb,'emu','gsm','call','5551234']);time.sleep(2.5)
 sh('am','start','-a','android.intent.action.DIAL');time.sleep(.5)
 paused=probe();assert paused['busy'] and paused['pausedAt']>=0 and paused['audioMode']!=0,paused
 held=sh('run-as','vn.vietmap.live','cat','shared_prefs/Fixture.xml');time.sleep(3)
 still=probe();assert still['index']==paused['index'] and still['busy'] and still['pausedAt']>=0,still
 assert sh('run-as','vn.vietmap.live','cat','shared_prefs/Fixture.xml')==held,'Fixture changed during call'
finally:S.check_output([adb,'emu','gsm','cancel','5551234'])
# No manual return: the service must bring the interrupted fixture back once the call ends.
end=time.monotonic()+30
while time.monotonic()<end:
 resumed=probe()
 if not resumed['busy']:break
 time.sleep(.5)
assert 'hoàn tất bộ thao tác' in resumed['status'] and resumed['pausedAt']==-1,resumed
seed([{'label':'THIS CONTROL DOES NOT EXIST'}]);first=probe('settings');assert not first['awaitingStart'],first
end=time.monotonic()+28
while time.monotonic()<end:
 failure=probe()
 if not failure['busy']:break
 time.sleep(.6)
assert 'cài đặt cảnh báo · bước 1/1' in failure['status'] and 'Không có nút bấm khớp' in failure['status'],failure
out={'fixtureOnly':True,'realVietmapTested':False,'initial':first,'completed':state,'callPaused':paused,'callStable':still,'callResumed':resumed,'reportAfterReturn':report,'missingControl':failure}
(base/'settings-replay-regression.json').write_text(json.dumps(out,ensure_ascii=False,indent=2))
print('PASS: settings-only replay, no login wait, preserved tree snapshot after returning, and phase-specific missing-control timeout')
