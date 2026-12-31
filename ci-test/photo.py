import subprocess,time
# Android 6 encrypts itself and restarts after its first start: wait until it stays up with everything installed
_s=lambda c:subprocess.run(['adb','shell',c],capture_output=True,text=True).stdout
good=0
for _ in range(60):
    good=good+1 if _s('getprop sys.boot_completed').strip()=='1' and 'webview' in _s('pm list packages webview') and _s('getprop init.svc.bootanim').strip()=='stopped' else 0
    if good>=9:break
    time.sleep(5)
print('settled',good,_s('uptime'))
import re
src=open('ci-test/widgets.py').read();exec(src[:src.index("sh('settings put global hide_error")])
api=int(sh('getprop ro.build.version.sdk'));print('ANDROID',sh('getprop ro.build.version.release').strip(),'sw',sh('wm size'),sh('wm density'))
def lg(x,s=60):
    for _ in range(s):
        o=sh('logcat -d -s S5Vacuum')
        if x in o:return o
        time.sleep(1)
    return o
def go(w):sh(f'am start -n {P}/.OldTest --es what {w} -f 0x14000000')
code=lambda:re.findall(r'versionCode=(\d+)',sh(f'dumpsys package {P}'))[:1]
def note(w,s=40):
    for _ in range(s):
        d=sh('dumpsys notification --noredact') ;d=d if w in d else sh('dumpsys notification')
        if w in d.split('mArchive')[0] or w in d:return check('notification '+w,True)
        time.sleep(1)
    check('notification '+w,False,re.findall(r'(?:title|tickerText|text)=.*',d)[:12])
_exit=sys.exit
crash=lambda:[print('FATAL',x[:1500],flush=True) for x in sh('logcat -d').split('FATAL EXCEPTION')[1:3]]
def stop(c=0):
    print('PROC',*[x for x in sh('logcat -b all -d').splitlines() if any(k in x for k in('has died','am_proc_died','am_crash','WATCHDOG','Fatal signal','am_kill','am_wtf','lowmemory','>>> '))][:25],sep='\nPROC ')
    crash();print('RESULT',bad or c);_exit(c)
sys.exit=stop
def text():
    sh('uiautomator dump /sdcard/u.xml');x=sh('cat /sdcard/u.xml');return re.findall(r'(?:text|content-desc)="([^"]+)"',x)+re.findall(r"(?:text|content-desc)='([^']+)'",x)
def tapre(r):
    for _ in range(12):
        sh('uiautomator dump /sdcard/u.xml');x=sh('cat /sdcard/u.xml');m=re.search(r'text="('+r+r')"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x,re.I)
        if m:a=list(map(int,m.groups()[1:]));sh(f'input tap {(a[0]+a[2])//2} {(a[1]+a[3])//2}');time.sleep(1.5);return True
        time.sleep(1.5)
    check('tap '+r,False,re.findall(r'text="([^"]+)"',x)[:20]);return False
print('PROC0',sh('service list').count('activity'),sh('pm list packages webview'),sh('cat /proc/meminfo | head -2'))
sh('input keyevent 82; svc power stayon true')
sh(f'pm grant {P} android.permission.POST_NOTIFICATIONS')
go('photo');x=lg('OLD photo done',120);print(x[-2500:]);check('photo',x.count('OLD ok')==7 and 'OLD FAIL' not in x);sh(f'run-as {P} rm -f files/vacuum.jpg')
if api>=33:
    from PIL import Image
    Image.new('RGB',(1200,900),(230,60,60)).save('vacphoto.jpg');subprocess.run(['adb','push','vacphoto.jpg','/sdcard/Download/vacphoto.jpg']);sh('am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Download/vacphoto.jpg')
    sh(f'am start -n {P}/.MainActivity');time.sleep(9);shot('p_home');tap('Change the picture');time.sleep(2);sh('input swipe 500 1600 500 700');time.sleep(1.5);shot('p_set');tap('Use my own photo');time.sleep(5);shot('p_pick')
    t=text();print(t[:25])
    if not any('vacphoto' in q for q in t):
        tapre('Show roots');time.sleep(1.5);tapre('Downloads');time.sleep(3)
    tap('vacphoto.jpg, [^"]*');time.sleep(5);shot('p_done');n=sh(f'run-as {P} ls -l files/vacuum.jpg');check('photo chosen',' files/vacuum.jpg' in n and 'No such' not in n,n);tap('Home');time.sleep(2);shot('p_home2')
l=sh('logcat -d');k=[b for b in l.split('FATAL EXCEPTION')[1:] if P in b[:400]];check('no crash',not k,k[0][:1500] if k else '')
print('RESULT',bad or 'all passed');_exit(bool(bad))
