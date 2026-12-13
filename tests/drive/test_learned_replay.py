from pathlib import Path
import json,xml.etree.ElementTree as E,time,subprocess
exec(Path('tests/drive/run_fixture.py').read_text().split('assert sh(')[0])
assert sh('getprop','ro.kernel.qemu').strip()=='1', 'Isolated emulator required'
assert '.Fixture' in sh('cmd','package','resolve-activity','--brief','vn.vietmap.live'), 'Synthetic fixture required'
root=E.fromstring(prefs('app.quangtv.driveqa','quang_drive_v1'));p=json.loads(next(n.text for n in root if n.get('name')=='profile'))
assert [s['label'] for s in p['settings']]==['Cài đặt','Camera','Giữ nhạc','Ngưỡng','3 km/h','Trở về']
Path('.local-tests/drive/learned-profile.json').write_text(json.dumps(p,ensure_ascii=False,indent=2))
sh('am','start','-n','vn.vietmap.live/.Fixture');time.sleep(.5)
sh('uiautomator','dump','/sdcard/replay-start.xml')
if any(n.get('text')=='Đăng xuất thử' for n in E.fromstring(sh('cat','/sdcard/replay-start.xml')).iter('node')):tap('Đăng xuất thử')
sh('am','start','-n','app.quangtv.driveqa/app.tvviewer.player.QuangDriveActivity');time.sleep(.5);tap('Chạy mode ngay')
end=time.monotonic()+40
while time.monotonic()<end:
 s=prefs('app.quangtv.driveqa','quang_drive_v1')
 if 'hoàn tất bộ thao tác' in s:break
 time.sleep(.6)
else:raise AssertionError(s)
actual=prefs('vn.vietmap.live','Fixture')
assert 'name="camera" value="true"' in actual and 'name="music" value="true"' in actual and 'name="speed" value="3"' in actual,actual
Path('.local-tests/drive/learned-replay-result.json').write_text(json.dumps({'fixtureOnly':True,'learnedViaPicker':True,'replayedAfterLogout':True,'camera':True,'music':True,'speed':3},indent=2))
print('PASS: replayed the phone-taught profile after simulated logout and settings reset')
