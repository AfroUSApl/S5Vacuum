import subprocess,time,re,urllib.request,json,sys
P='com.afrousapl.s5vacuum';U='http://127.0.0.1:8801/';fails=[]
sh=lambda c:subprocess.run(['adb','shell',c],capture_output=True,text=True).stdout
get=lambda p:urllib.request.urlopen(U+p).read().decode()
def shot(n):
    with open(f'shots/{n}.png','wb') as f:f.write(subprocess.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout)
def notes():
    d=sh('dumpsys notification --noredact');return re.findall(r'pkg='+re.escape(P)+r'.*?android\.title=String \((.*?)\).*?android\.text=String \((.*?)\)',d.split('Notification List:')[-1].split('mArchive')[0],re.S)
def until(want,s=45,no=False):
    for _ in range(s):
        n=notes()
        if any(want in t+' '+x for t,x in n)!=no:print('ok  ',('gone ' if no else ''),want,n,flush=True);return
        time.sleep(1)
    print('FAIL',want,n,flush=True);fails.append(want)
def tap(text,again=True):
    sh('uiautomator dump /sdcard/u.xml');x=sh('cat /sdcard/u.xml');m=re.search(r'(?:text|content-desc)="'+text+r'"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x,re.I)
    if not m and again and text in('Pause','Resume'):
        e=re.search(r'content-desc="Expand"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x[max(0,x.find('S5 Vacuum')-3000):])
        if e:a=list(map(int,e.groups()));sh(f'input tap {(a[0]+a[2])//2} {(a[1]+a[3])//2}')
        time.sleep(2);return tap(text,False)
    if not m:print('FAIL no button',text);fails.append('button '+text);return
    a=list(map(int,m.groups()));sh(f'input tap {(a[0]+a[2])//2} {(a[1]+a[3])//2}')
svc=lambda:'.WatchService' in sh(f'dumpsys activity services {P}')
subprocess.run('mkdir -p shots; adb install -r app/build/outputs/apk/debug/app-debug.apk',shell=True)
xml="<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><string name=\"base\">http://10.0.2.2:8801</string><string name=\"user\"></string></map>"
open('robot.xml','w').write(xml);subprocess.run(['adb','push','robot.xml','/data/local/tmp/robot.xml']);sh(f'chmod 644 /data/local/tmp/robot.xml; run-as {P} mkdir -p shared_prefs; run-as {P} cp /data/local/tmp/robot.xml shared_prefs/robot.xml')
sh('logcat -c')
print('--- permission is asked when the vacuum is cleaning');get('set?cleaning');sh(f'am start -n {P}/.MainActivity');time.sleep(14);shot('1_ask');tap('Allow');time.sleep(5)
until('Cleaning');shot('2_app');sh('input keyevent HOME');time.sleep(2);sh('cmd statusbar expand-notifications');time.sleep(3);shot('3_live')
print('--- buttons');tap('Pause');until('Paused',20);print((json.loads(get('log')) or ['no command'])[-1]);tap('Resume');until('Cleaning',20);sh('cmd statusbar collapse')
print('--- finish in the background, screen off');sh('input keyevent 26');get('set?returning');until('Going back');get('set?docked');until('back on its dock');time.sleep(2)
if svc():print('FAIL service still running');fails.append('service')
sh('input keyevent 224; wm dismiss-keyguard');time.sleep(2);sh('cmd statusbar expand-notifications');time.sleep(3);shot('4_done');sh('cmd statusbar collapse')
print('--- stuck');get('set?cleaning');sh(f'am start -n {P}/.MainActivity');until('Cleaning');until('back on its dock',5,True);sh('input keyevent HOME');get('set?error');until('needs help');sh('cmd statusbar expand-notifications');time.sleep(3);shot('5_help')
log=sh('logcat -d');open('shots/log.txt','w').write(log);print('\n'.join(l for l in log.splitlines() if 'S5Vacuum' in l or 'AndroidRuntime' in l)[-5000:])
if 'FATAL EXCEPTION' in log and P in log.split('FATAL EXCEPTION')[1][:400]:fails.append('crash')
print('RESULT',fails or 'all passed');sys.exit(bool(fails))
