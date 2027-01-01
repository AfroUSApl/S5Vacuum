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
forms=lambda:open('/tmp/forms.txt').read() if __import__('os').path.exists('/tmp/forms.txt') else ''
def notes():
    d=sh('dumpsys notification --noredact') ;d=d if 'NotificationRecord' in d else sh('dumpsys notification')
    return d.split('mArchive')[0]
page=api>=30
if page:
    for _ in range(5):
        sh(f'am start -n {P}/.MainActivity');time.sleep(20);t=text()
        if 'Wait' in t:tap('Wait')
        if 'Count me in?' in t:break
    has('asks','Count me in?');tap('YES, COUNT ME' if 'YES, COUNT ME' in t else 'Yes, count me');sh('input keyevent 3');time.sleep(6)
    check('stats at once, app left right away','event=install; version=0.27' in forms() and forms().count('event=')==1,forms()[-500:])
# stopping by itself is news; stopping by the user is not
get('set?cleaning');go('watch');time.sleep(14);get('set?idle');time.sleep(28);check('stopped by itself: told','has stopped' in notes());sh(f'am force-stop {P}');time.sleep(2)
get('set?cleaning')
if page:
    sh(f'am start -n {P}/.MainActivity');time.sleep(16);check('watching',".WatchService" in sh(f'dumpsys activity services {P}'));tap('Stop')
else:go('watch');time.sleep(14);go('stop')
time.sleep(30);n=notes();check('stopped by me: quiet','has stopped' not in n or 'pkg='+P not in n,[x for x in n.splitlines() if 'has stopped' in x][:3]);check('watching ended','.WatchService' not in sh(f'dumpsys activity services {P}'))
x=sh('logcat -d -s S5Vacuum');print('\n'.join('S5LOG '+q[19:] for q in x.splitlines()[-25:]))
if page:
    get('set?docked');sh('svc wifi disable; svc data disable');time.sleep(14);t=text();shot('n_off');check('says no network',any('no network' in q for q in t),t[:12])
    sh('svc wifi enable; svc data enable');time.sleep(25);check('comes back',any('Docked' in q for q in text()),text()[:8])
    tap('Settings');time.sleep(1);tap('About This app[^"]*');time.sleep(2);tap('Write a report');time.sleep(2);sh('input swipe 500 1700 500 700');time.sleep(1.5);shot('n_rep');tap('Send');time.sleep(5)
    f=forms().split('====')[-2];print('S5LOG '+f.replace('\n','\nS5LOG '));check('report',all(q in f for q in('Network: same as the vacuum','Screen: ','Map drawing: ','BasicControlCapability stop ok','network: none')) and '10.0.2' not in f)
l=sh('logcat -d');k=[b for b in l.split('FATAL EXCEPTION')[1:] if P in b[:400]];check('no crash',not k,k[0][:1500] if k else '')
print('RESULT',bad or 'all passed');_exit(bool(bad))
