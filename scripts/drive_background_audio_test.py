"""Exercise real Home/screen-off/return; never changes playback or driving signals."""
import os,pathlib,subprocess,time,threading
out=pathlib.Path(os.environ['QUANGTV_EVIDENCE']);log=out/'browser-logcat.txt';log.touch(exist_ok=True)
def adb(*args):return subprocess.check_output(['adb',*args],timeout=30)
def snapshot(name):
 for service in ['media_session','audio']:(out/(name+'-'+service+'.txt')).write_bytes(adb('shell','dumpsys',service))
def return_task(index):
 time.sleep(2)
 snapshot('phone-background-'+str(index))
 adb('shell','input','keyevent','223')
 time.sleep(6)
 snapshot('phone-screen-off-'+str(index))
 adb('shell','input','keyevent','224');adb('shell','wm','dismiss-keyguard')
 adb('shell','am','start','-n','com.quangduren.quangtv.debug/app.tvviewer.player.MainActivity','-f','0x20020000')
index=0
with log.open(errors='replace') as stream:
 while True:
  line=stream.readline()
  if not line:time.sleep(.1);continue
  if 'QUANGTV_PHONE_UI_READY' in line:(out/'phone-background-controls.png').write_bytes(adb('exec-out','screencap','-p'))
  if 'QUANGTV_PHONE_BACKGROUND_REQUEST' in line:
   index+=1;threading.Thread(target=return_task,args=(index,),daemon=True).start()
