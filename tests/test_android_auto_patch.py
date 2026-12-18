import importlib.util
from pathlib import Path
import tempfile
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
spec = importlib.util.spec_from_file_location('auto_patch', ROOT / 'scripts/patch_android_auto.py')
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)
A = '{http://schemas.android.com/apk/res/android}'


class AutoPatchTest(unittest.TestCase):
    def test_patch_preserves_phone_entry_and_is_repeatable(self):
        with tempfile.TemporaryDirectory() as folder:
            app = Path(folder)
            main = app / 'src/main'
            main.mkdir(parents=True)
            manifest = main / 'AndroidManifest.xml'
            manifest.write_text('''<manifest xmlns:android="http://schemas.android.com/apk/res/android">
              <application android:name="${applicationName}">
                <activity android:name=".MainActivity" android:exported="true"/>
                <service android:name="com.ryanheise.audioservice.AudioService"
                    android:exported="false" android:foregroundServiceType="mediaPlayback">
                  <intent-filter><action android:name="android.media.browse.MediaBrowserService"/></intent-filter>
                </service>
              </application></manifest>''')
            (app / 'build.gradle').write_text('plugins {}\n')
            (app / 'proguard-rules.pro').write_text('')
            module.patch(app)
            first = {p.relative_to(app): p.read_bytes() for p in app.rglob('*') if p.is_file()}
            module.patch(app)
            self.assertEqual(first, {p.relative_to(app): p.read_bytes() for p in app.rglob('*') if p.is_file()})
            application = ET.parse(manifest).getroot().find('application')
            self.assertEqual('${applicationName}', application.get(A + 'name'))
            self.assertEqual('.MainActivity', application.find('activity').get(A + 'name'))
            self.assertEqual(6, len(application.findall('activity')))
            voice = application.find("activity[@" + A + "name='app.tvviewer.player.QuangVoicePlayActivity']")
            self.assertEqual('true', voice.get(A + 'exported'))
            self.assertEqual('android.media.action.MEDIA_PLAY_FROM_SEARCH', voice.find('intent-filter/action').get(A + 'name'))
            self.assertNotIn('android.intent.category.LAUNCHER', [c.get(A + 'name') for c in voice.findall('intent-filter/category')])
            drive = application.find("service[@" + A + "name='app.tvviewer.player.QuangDriveAccessibilityService']")
            self.assertEqual('android.permission.BIND_ACCESSIBILITY_SERVICE', drive.get(A + 'permission'))
            accessibility = ET.parse(app / 'src/main/res/xml/quang_drive_accessibility.xml').getroot()
            self.assertIsNone(accessibility.get(A + 'packageNames'))
            self.assertIsNone(accessibility.get(A + 'accessibilityEventTypes'))
            self.assertEqual('false', accessibility.get(A + 'canRetrieveWindowContent'))
            self.assertIsNone(accessibility.get(A + 'canPerformGestures'))
            self.assertIn('androidx.car.app.connection', manifest.read_text())
            audio = application.find("service[@" + A + "name='com.ryanheise.audioservice.AudioService']")
            self.assertEqual('false', audio.get(A + 'exported'))
            self.assertEqual('mediaPlayback', audio.get(A + 'foregroundServiceType'))
            self.assertIsNone(audio.find('intent-filter'))
            unified = application.find("service[@" + A + "name='app.tvviewer.player.QuangCarMediaService']")
            self.assertEqual('true', unified.get(A + 'exported'))
            self.assertIsNone(unified.find('intent-filter'))
            service = application.find("service[@" + A + "name='app.tvviewer.player.QuangAutoService']")
            self.assertEqual('true', service.get(A + 'exported'))
            self.assertEqual('com.google.android.gms.car.category.CATEGORY_PROJECTION',
                             service.find('intent-filter/category').get(A + 'name'))
            self.assertIn('com.google.android.gms.car.category.CATEGORY_PROJECTION_OEM',
                          [c.get(A + 'name') for c in service.findall('intent-filter/category')])
            diagnostics = application.find("activity[@" + A + "name='app.tvviewer.player.QuangAutoDiagnosticsActivity']")
            self.assertEqual('false', diagnostics.get(A + 'exported'))
            self.assertIsNone(diagnostics.find('intent-filter'))
            self.assertEqual('video', application.get(A + 'appCategory'))
            self.assertIn('android.intent.category.CAR_LAUNCHER', manifest.read_text())
            self.assertIn('com.example.kinginstaller', manifest.read_text())
            self.assertIn('org.mozilla.geckoview:geckoview:159.0.20261022150525', (app / 'build.gradle').read_text())
            self.assertTrue((app / 'src/main/assets/may_gecko/background.js').is_file())
            descriptor = ET.parse(app / 'src/main/res/xml/quangtv_automotive_app.xml').getroot()
            self.assertEqual({'media', 'projection'}, {node.get('name') for node in descriptor.findall('uses')})
            self.assertFalse(list(application.iter('uses-feature')))
            self.assertTrue((app / 'src/main/java/app/tvviewer/player/QuangAutoActivity.java').is_file())


if __name__ == '__main__':
    unittest.main()
