from pathlib import Path
Path('.local-tests/drive').mkdir(parents=True,exist_ok=True)
exec(Path('tests/drive/build_harness.py').read_text().split("xml='''")[0])
print(build('focus-fixture','app.quangtv.focusfixture',[r/'tests/focus/FocusActivity.java'],'''<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="app.quangtv.focusfixture"><uses-sdk android:minSdkVersion="26" android:targetSdkVersion="35"/><application android:label="SYNTHETIC focus QA"><activity android:name=".FocusActivity" android:exported="true"/></application></manifest>''',{'xml/empty.xml':'<empty />'}))
