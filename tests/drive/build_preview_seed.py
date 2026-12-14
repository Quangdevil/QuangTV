from pathlib import Path
exec(Path('tests/drive/build_harness.py').read_text().split("xml='''")[0])
print(build('preview-seed','app.quangtv.drivefixtureseed',[r/'tests/drive/SeedPreviewFixture.java'],'''<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="app.quangtv.drivefixtureseed"><uses-sdk android:minSdkVersion="30" android:targetSdkVersion="35"/><application/><instrumentation android:name=".SeedPreviewFixture" android:targetPackage="com.quangduren.quangtv.autopreview2"/></manifest>''',{'xml/empty.xml':'<empty />'}))
