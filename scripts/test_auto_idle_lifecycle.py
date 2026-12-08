"""Exercise real MediaBrowser transport commands against an installed Preview APK.

Emulator only. Uses the existing preview signer; no notification/channel permission
or installer identity is changed. It sends no playback URL and plays no media.
"""
import argparse,os,subprocess,zipfile
from pathlib import Path
root=Path(__file__).resolve().parents[1]
parser=argparse.ArgumentParser();parser.add_argument('--serial',default='emulator-5554');parser.add_argument('--library',action='store_true');parser.add_argument('--logs',action='store_true');parser.add_argument('--voice',action='store_true');parser.add_argument('--history',action='store_true');args=parser.parse_args()
if not args.serial.startswith('emulator-'):raise SystemExit('This regression is restricted to an emulator.')
sdk=Path(os.environ.get('ANDROID_HOME') or os.environ['ANDROID_SDK_ROOT']);java=Path(os.environ['JAVA_HOME'])
versions=lambda p:tuple(int(n) for n in p.name.split('.') if n.isdigit())
tools=max((sdk/'build-tools').iterdir(),key=versions)
platform=max((sdk/'platforms').iterdir(),key=lambda p:int(p.name.split('-')[-1].split('.')[0]))/'android.jar'
work=root/'.local-tests/idle-probe';work.mkdir(parents=True,exist_ok=True)
for name in ['classes','dex']:(work/name).mkdir(exist_ok=True)
env=dict(os.environ,PATH=str(java/'bin')+':'+os.environ['PATH'])
def run(*parts,**kwargs):return subprocess.run(list(map(str,parts)),check=True,env=env,**kwargs)
source=root/'tests/auto_probe/lifecycle'
run(java/'bin/javac','-source','8','-target','8','-cp',platform,'-d',work/'classes',source/'Probe.java')
run(tools/'d8','--lib',platform,'--output',work/'dex',*list((work/'classes').rglob('*.class')))
run(tools/'aapt','package','-f','-M',source/'AndroidManifest.xml','-I',platform,'-F',work/'unsigned.apk')
with zipfile.ZipFile(work/'unsigned.apk','a') as archive:archive.write(work/'dex/classes.dex','classes.dex')
run(tools/'apksigner','sign','--ks',root/'vendor/android-auto/preview-only.jks','--ks-pass','pass:android','--key-pass','pass:android','--out',work/'probe.apk',work/'unsigned.apk')
adb=sdk/'platform-tools/adb'
run(adb,'-s',args.serial,'install','-r',work/'probe.apk')
run(adb,'-s',args.serial,'shell','am','force-stop','com.quangduren.quangtv.autopreview2')
result=run(adb,'-s',args.serial,'shell','am','instrument','-w','-r',*(['-e','logs','1'] if args.logs else ['-e','history','1'] if args.history else ['-e','voice','1'] if args.voice else ['-e','library','1'] if args.library else []),'app.quangtv.lifecycleprobe/app.quangtv.lifecycleprobe.Probe',capture_output=True,text=True,timeout=80)
(work/'result.txt').write_text(result.stdout+result.stderr);print(result.stdout)
if not args.logs and ('history_passed=true' if args.history else 'voice_passed=true' if args.voice else 'library_passed=true' if args.library else 'idle_lifecycle_passed=true') not in result.stdout or 'INSTRUMENTATION_CODE: -1' not in result.stdout:raise SystemExit('Idle media lifecycle failed; see result.txt')
