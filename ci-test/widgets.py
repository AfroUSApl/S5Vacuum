import subprocess,time,re,urllib.request,json,sys
P='com.afrousapl.s5vacuum';U='http://127.0.0.1:8801/';bad=[]
sh=lambda c:subprocess.run(['adb','shell',c],capture_output=True,text=True).stdout
get=lambda p:urllib.request.urlopen(U+p).read().decode()
moves=lambda:[x for x in json.loads(get('log')) if x[0].startswith('HighRes')]
def find(t):
    for _ in range(5):
        sh('uiautomator dump /sdcard/u.xml');x=sh('cat /sdcard/u.xml');m=re.search(r'(?:text|content-desc)="[^"]*'+t+r'[^"]*"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)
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
log=lambda:json.loads(get('log'))
def has(n,*w):
    for _ in range(10):
        t=text()
        if all(any(x in y for y in t) for x in w):return check(n,True)
        time.sleep(1.5)
    check(n,False,t)
sh('settings put global hide_error_dialogs 1; am crash com.google.android.apps.nexuslauncher');time.sleep(3);sh('input keyevent 4')
get('set?docked');sh(f'appwidget grantbind --package {P} --user 0; pm grant {P} android.permission.POST_NOTIFICATIONS; cmd uimode night no');sh(f'am start -n {P}/.WidgetHost');time.sleep(12)
has('all widgets have data','100%','Stop','Living room','Kitchen','Room 22','Total area','1,284','Last clean');shot('w_light');print(text())
tap('Find');time.sleep(2);check('Find',log()[-1][0]=='LocateCapability',log()[-1])
tap('Kitchen');time.sleep(3);L=[x for x in log() if x[0]=='MapSegmentationCapability'];check('room starts',L and L[-1][1]['segment_ids']==['17'],L[-1:])
has('widgets show cleaning','Cleaning','This clean');time.sleep(2);check('watching started','.WatchService' in sh(f'dumpsys activity services {P}'))
n=len(log());tap('Living room');time.sleep(3);check('second room refused while busy',not[x for x in log()[n:] if x[0]=='MapSegmentationCapability'])
tap('Dock');has('Dock','Going home');check('Dock sent',log()[-1][1]=={'action':'home'},log()[-1]);tap('Stop');has('Stop','Idle')
get('set?docked');time.sleep(1);sh('cmd uimode night yes');time.sleep(5);tap('Find');has('dark, up to date','Docked');shot('w_dark');sh('cmd uimode night no')
sh(f'am start -n {P}/.MainActivity');time.sleep(8);shot('app_light');tap('Settings');tap('App update');has('changelog in the real app','Version 0.15');shot('app_log')
lg=sh('logcat -d');check('no crash',not('FATAL EXCEPTION' in lg and P in lg.split('FATAL EXCEPTION')[1][:400]),lg.split('FATAL EXCEPTION')[1][:900] if 'FATAL EXCEPTION' in lg else '');print('\n'.join(l for l in lg.splitlines() if 'S5Vacuum' in l and '!' in l)[-1500:])
print('RESULT',bad or 'all passed');sys.exit(bool(bad))
