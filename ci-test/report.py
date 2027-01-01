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
if api<30:
    go('report');x=lg('OLD report done',150);print(x[-3000:]);check('report',x.count('OLD ok')==3 and 'OLD FAIL' not in x)
else:
    sh(f'am start -n {P}/.MainActivity');time.sleep(25)
    for _ in range(4):
        t=text()
        if 'Wait' in t:tap('Wait');time.sleep(12)
        elif 'Count me in?' not in t:print('APP',sh(f'pidof {P}').strip(),flush=True);sh(f'am start -n {P}/.MainActivity');time.sleep(18)
    shot('q_ask');print(text());has('asks about stats','Count me in?');tap('NO THANKS' if 'NO THANKS' in text() else 'No thanks');time.sleep(12)
    tap('Settings');time.sleep(1);sh('input swipe 500 1700 500 500');time.sleep(1);tap('About This app[^"]*');time.sleep(2);shot('q_about');tap('Write a report');time.sleep(2);shot('q_write');sh('input swipe 500 1700 500 700');time.sleep(1.5);shot('q_write2')
    tap('Send');x=lg('Report sent',60);check('report sent','Report sent' in x,x[-600:]);time.sleep(2);shot('q_sent');print([q for q in text() if 'report number' in q])
    time.sleep(2);sh(f'am force-stop {P}');sh(f'am start -n {P}/.MainActivity');time.sleep(20);check('asks only once','Count me in?' not in text());check('sends only once',sh('logcat -d -s S5Vacuum').count('Usage stats sent')==0)
l=sh('logcat -d');k=[b for b in l.split('FATAL EXCEPTION')[1:] if P in b[:400]];check('no crash',not k,k[0][:1500] if k else '')
print('RESULT',bad or 'all passed');_exit(bool(bad))
