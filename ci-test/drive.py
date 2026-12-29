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
get('set?docked');sh(f'am start -n {P}/.MainActivity');time.sleep(14)
tap('Robot');tap('Manual control');tap('Enable manual control');check('enabled',moves()[-1][1]['action']=='enable')
q=find('Joystick\\. Drag');x,y=q[0],q[1]
hold=subprocess.Popen(['adb','shell',f'input swipe {x} {y} {x} {y-260} 7000']);time.sleep(3.5)
n=moves();check('driving forward',n[-1][1].get('vector',{}).get('velocity',0)>0,n[-1]);t=time.time()*1000
sh('input keyevent HOME');time.sleep(3);n=moves();check('Home button: wheels stopped, control off',n[-1][1]['action']=='disable' and n[-2][1].get('vector')=={'velocity':0,'angle':0},[n[-2:], 'ms after key: %d'%(n[-2][2]-t)])
k=len(n);hold.wait();time.sleep(3);check('nothing sent afterwards',len(moves())==k)
sh(f'am start -n {P}/.MainActivity');time.sleep(5);k=len(moves());check('stays off after reopening',moves()[-1][1]['action']=='disable')
get('set?docked');time.sleep(4);tap('Enable manual control');q=find('Joystick\\. Drag');hold=subprocess.Popen(['adb','shell',f'input swipe {q[0]} {q[1]} {q[0]} {q[1]-260} 5000']);time.sleep(3)
sh('input keyevent 26');time.sleep(3);n=moves();check('screen off: stopped',n[-1][1]['action']=='disable' and n[-2][1].get('vector')=={'velocity':0,'angle':0},n[-2:])
log=sh('logcat -d');check('no crash',not('FATAL EXCEPTION' in log and P in log.split('FATAL EXCEPTION')[1][:400]))
print('RESULT',bad or 'all passed');sys.exit(bool(bad))
