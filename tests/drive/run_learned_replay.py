from pathlib import Path
import json,xml.etree.ElementTree as E,time,subprocess
exec(Path('tests/drive/run_fixture.py').read_text().split('assert sh(')[0])
assert sh('getprop','ro.kernel.qemu').strip()=='1'
root=E.fromstring(prefs('app.quangtv.driveqa','quang_drive_v1'));p=json.loads(next(n.text for n in root if n.get('name')=='profile'))
assert [s['label'] for s in p['settings']]==['Cài đặt','Camera','Giữ nhạc','Ngưỡng','3 km/h','Trở về']
Path('.local-tests/drive/learned-profile.json').write_text(json.dumps(p,ensure_ascii=False,indent=2))
assert p.get('homeAnchors') and p.get('finishAnchors'), 'Automatic end-screen capture missing'
root=E.Element('map');E.SubElement(root,'boolean',name='enabled',value='true');E.SubElement(root,'string',name='profile').text=json.dumps(p,ensure_ascii=False)
f=Path('.local-tests/drive/replay-prefs.xml');E.ElementTree(root).write(f,encoding='utf-8',xml_declaration=True)
sh('am','force-stop','app.quangtv.driveqa');sh('am','force-stop','vn.vietmap.live')
subprocess.run([adb,'push',str(f),'/data/local/tmp/drive-replay.xml'],check=True,stdout=subprocess.DEVNULL)
sh('run-as','app.quangtv.driveqa','cp','/data/local/tmp/drive-replay.xml','shared_prefs/quang_drive_v1.xml')
sh('settings','put','secure','enabled_accessibility_services','null')
sh('settings','put','secure','enabled_accessibility_services','app.quangtv.driveqa/app.tvviewer.player.QuangDriveAccessibilityService');time.sleep(1)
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
