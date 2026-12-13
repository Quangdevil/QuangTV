from pathlib import Path
import json,xml.etree.ElementTree as E,time,subprocess
exec(Path('tests/drive/run_fixture.py').read_text().split('assert sh(')[0])
assert sh('getprop','ro.kernel.qemu').strip()=='1', 'Isolated emulator required'
assert '.Fixture' in sh('cmd','package','resolve-activity','--brief','vn.vietmap.live'), 'Synthetic fixture required'
p=json.loads(Path('.local-tests/drive/learned-profile.json').read_text());p['settings']=[{'label':'This control does not exist'}]
root=E.Element('map');E.SubElement(root,'boolean',name='enabled',value='true');E.SubElement(root,'string',name='profile').text=json.dumps(p,ensure_ascii=False)
f=Path('.local-tests/drive/failure-prefs.xml');E.ElementTree(root).write(f,encoding='utf-8',xml_declaration=True)
sh('am','force-stop','app.quangtv.driveqa');sh('am','force-stop','vn.vietmap.live')
subprocess.run([adb,'push',str(f),'/data/local/tmp/drive-failure.xml'],check=True,stdout=subprocess.DEVNULL)
sh('run-as','app.quangtv.driveqa','cp','/data/local/tmp/drive-failure.xml','shared_prefs/quang_drive_v1.xml')
sh('am','start','-n','app.quangtv.driveqa/app.tvviewer.player.QuangDriveActivity');time.sleep(1)
sh('settings','put','secure','enabled_accessibility_services','null');sh('settings','put','secure','enabled_accessibility_services','app.quangtv.driveqa/app.tvviewer.player.QuangDriveAccessibilityService');time.sleep(1)
tap('Chạy mode ngay')
end=time.monotonic()+35
while time.monotonic()<end:
 s=prefs('app.quangtv.driveqa','quang_drive_v1')
 if 'đã dừng tự bấm' in s:break
 time.sleep(.6)
else:raise AssertionError(s)
actual=prefs('vn.vietmap.live','Fixture')
assert 'value="true"' not in actual and 'name="speed"' not in actual,actual
assert 'hoàn tất bộ thao tác' not in s,s
Path('.local-tests/drive/failure-result.json').write_text(json.dumps({'fixtureOnly':True,'missingControlTimedOut':True,'noFalseSuccess':True,'noUnrelatedSettingsChanged':True},indent=2))
print('PASS: missing control timed out; no false readiness or unrelated settings changes')
