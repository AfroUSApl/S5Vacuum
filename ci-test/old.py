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
sh(f'am start -n {P}/.MainActivity');time.sleep(12);[print('FATAL',x[:1500],flush=True) for x in sh('logcat -d').split('FATAL EXCEPTION')[1:3]];crash();shot(f'a{api}_app');t=text();print(t)
if any('is available' in x for x in t):tap('LATER' if 'LATER' in t else 'Later');shot(f'a{api}_app2');t=text();print(t)
old=any('WebView is' in x for x in t);print('page',"needs a newer WebView, says so" if old else 'shown');check('app opens and is not empty',old or any('Clean everywhere' in x for x in t),t);print(re.findall(r'(?:mCurrentOrientation|mLastOrientation|mRotation)=\S+',sh('dumpsys window'))[:4],re.findall(r'requestedOrientation=-?\d+|mOrientation=-?\d+',sh('dumpsys activity activities')+sh('dumpsys window'))[:6])
if old:tap('Close') if any(x=='Close' for x in t) else tap('CLOSE')
time.sleep(2);t=text()
if any('is available' in x for x in t):tap('LATER' if 'LATER' in t else 'Later')
sh('input keyevent 3')
go('net');o=lg('OLD net done',150);print(o[-3500:]);check('network',o.count('OLD ok')>=5 and 'OLD FAIL' not in o)
get('set?cleaning');go('watch');note('Cleaning');check('service',' .WatchService'.strip() in sh(f'dumpsys activity services {P}'));sh('service call statusbar 1; cmd statusbar expand-notifications');time.sleep(3);shot(f'a{api}_note');get('set?returning');note('Going back');get('set?docked');note('back on its dock');time.sleep(2);check('service ended','.WatchService' not in sh(f'dumpsys activity services {P}'));sh('service call statusbar 2')
go('alert');note('Test from Vacuum');go('noteset');time.sleep(4);shot(f'a{api}_noteset');check('notification settings','Vacuum' in ' '.join(text()),text()[:10]);sh('input keyevent 3')
sh(f'appwidget grantbind --package {P} --user 0');sh(f'am start -n {P}/.WidgetHost');time.sleep(12);has('widgets','100%','Stop','Living room','Total area');shot(f'a{api}_widgets');tap('Find');time.sleep(2);check('widget Find',json.loads(get('log'))[-1][0]=='LocateCapability');sh('input keyevent 3')
sh('settings put secure install_non_market_apps 0');go('update');tapre('Download and install');has('asks for Unknown sources','Unknown sources');shot(f'a{api}_ask');tapre('Open settings');time.sleep(3);shot(f'a{api}_security');sh('input keyevent 3')
sh('settings put secure install_non_market_apps 1');go('app');time.sleep(24);o=lg('OLD list');print(o[-900:]);check('More apps says it needs a newer Android','Needs a newer Android' in o or 'asking you' in o);shot(f'a{api}_polperro');sh('input keyevent 4');time.sleep(1);sh('input keyevent 3')
print('before',code());go('update');tapre('Download and install');time.sleep(8);shot(f'a{api}_confirm');tapre('Next') if any(x.lower()=='next' for x in text()) else 0;tapre('Install|Update');time.sleep(12);shot(f'a{api}_done');print('after',code(),text()[:12]);check('updated itself',code()==['900'],code())
sh(f'am start -n {P}/.MainActivity');time.sleep(8);shot(f'a{api}_new');t=text();check('says what is new',any('Updated to' in x for x in t) or any('WebView is' in x for x in t),t)
l=sh('logcat -d');k=[b for b in l.split('FATAL EXCEPTION')[1:] if P in b[:400]];check('no crash',not k,k[0][:1200] if k else '');print('\n'.join(x for x in l.splitlines() if 'S5Vacuum' in x and '!' in x)[-2500:])
print('RESULT',bad or 'all passed');_exit(bool(bad))
