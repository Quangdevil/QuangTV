from pathlib import Path
exec(Path('tests/drive/build_harness.py').read_text().split("xml='''")[0])
manifest=Path('.local-tests/drive/harness/AndroidManifest.xml').read_text()
manifest=manifest.replace('</application>','<receiver android:name="app.quangtv.driveqa.DriveReplayProbe" android:exported="true"/></application>')
sources=list((r/'overrides').glob('QuangDrive*.java'))+[r/'tests/drive/DriveReplayProbe.java']
print(build('replay-probe','app.quangtv.driveqa',sources,manifest,{'xml/drive.xml':Path('.local-tests/drive/harness/res/xml/drive.xml').read_text()}))
