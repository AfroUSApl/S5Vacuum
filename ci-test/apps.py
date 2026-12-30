import subprocess,time,re,urllib.request,json,sys
P='com.afrousapl.s5vacuum';U='http://127.0.0.1:8801/';bad=[]
sh=lambda c:subprocess.run(['adb','shell',c],capture_output=True,text=True).stdout
get=lambda p:urllib.request.urlopen(U+p).read().decode()
moves=lambda:[x for x in json.loads(get('log')) if x[0].startswith('HighRes')]
def find(t):
    for _ in range(5):
        sh('uiautomator dump /sdcard/u.xml');x=sh('cat /sdcard/u.xml');m=re.search(r'(?:text|content-desc)="'+(t if '"' in t else '[^"]*(?:'+t+')[^"]*"')+r'[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)
        if m:a=list(map(int,m.groups()));return (a[0]+a[2])//2,(a[1]+a[3])//2,a
        time.sleep(1.5)
    print('FAIL not on screen',t,re.findall(r'(?:text|content-desc)="([^"]+)"',x)[:30]);sys.exit(1)
def tap(t):q=find(t);sh(f'input tap {q[0]} {q[1]}');time.sleep(1.5)
def check(n,ok,x=''):print('ok  ' if ok else 'FAIL',n,x,flush=True);ok or bad.append(n)
subprocess.run('mkdir -p shots; adb install -r app/build/outputs/apk/debug/app-debug.apk',shell=True)
open('robot.xml','w').write("<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><string name=\"base\">http://10.0.2.2:8801</string><string name=\"user\"></string></map>")
subprocess.run(['adb','push','robot.xml','/data/local/tmp/robot.xml']);sh(f'chmod 644 /data/local/tmp/robot.xml; run-as {P} mkdir -p shared_prefs; run-as {P} cp /data/local/tmp/robot.xml shared_prefs/robot.xml; logcat -c')

def shot(n):open(f'shots/{n}.png','wb').write(subprocess.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout)
def text():sh('uiautomator dump /sdcard/u.xml');return re.findall(r'(?:text|content-desc)="([^"]+)"',sh('cat /sdcard/u.xml'))
def sees(n,w):
    for _ in range(10):
        t=text()
        if any(w in y for y in t):return check(n,True)
        time.sleep(1.5)
    check(n,False,t)

O='com.afrousapl.polperro30l'
inst=lambda:O in sh('pm list packages '+O)
sh('settings put global hide_error_dialogs 1');sh(f'appops set {P} REQUEST_INSTALL_PACKAGES allow');get('set?docked');sh(f'am start -n {P}/.MainActivity');time.sleep(14)
tap('Settings');tap('This app, the vacuum');time.sleep(6);sees('newest versions read from GitHub','Not installed, newest version');shot('a_list');print([t for t in text() if 'version' in t or 'Installed' in t])
def install():
    for _ in range(6):sh('input swipe 500 1700 500 500 250')
    time.sleep(1);sh('input swipe 500 900 500 1150 300');time.sleep(1)
    sh('uiautomator dump /sdcard/u.xml');x=sh('cat /sdcard/u.xml');m=re.findall(r'text="Install"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x);print('install buttons',len(m));a=list(map(int,m[-1]));sh(f'input tap {(a[0]+a[2])//2} {(a[1]+a[3])//2}')
install();time.sleep(12);shot('a_ask');t=text();print(t);check('Android asks','Polperro 30L' in ' '.join(t) and any(w in t for w in('Install','INSTALL')))
tap('Cancel"');time.sleep(4);check('cancelled, nothing installed',not inst());sees('says cancelled','Install cancelled')
install();time.sleep(12);tap('Install"');
for _ in range(30):
    if inst():break
    time.sleep(2)
check('installed',inst(),sh('dumpsys package '+O+' | grep versionName'));time.sleep(6);print(text()[:12])
sh(f'am start -n {P}/.MainActivity');time.sleep(3)
for _ in range(6):sh('input swipe 500 1700 500 500 250')
sees('page says installed','up to date');shot('a_done');sh('uiautomator dump /sdcard/u.xml');x=sh('cat /sdcard/u.xml');m=re.findall(r'text="Open"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x);check('one Open button',len(m)==1)
if m:
    a=list(map(int,m[0]));sh(f'input tap {(a[0]+a[2])//2} {(a[1]+a[3])//2}');time.sleep(6);check('opens it',O in sh('dumpsys activity activities | grep -i resumed'))
lg=sh('logcat -d');check('no crash',P+',' not in (lg.split('FATAL EXCEPTION')+[''])[1][:400]);print('\n'.join(l for l in lg.splitlines() if 'S5Vacuum' in l and ('answer' in l or 'handed' in l or '!' in l))[-2500:])
print('RESULT',bad or 'all passed');sys.exit(bool(bad))
