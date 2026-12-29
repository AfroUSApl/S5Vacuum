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
sh('settings put global hide_error_dialogs 1');get('set?docked');sh(f'am start -n {P}/.MainActivity');time.sleep(14)
tap('Settings');tap('Save, export and restore');tap('Save backup file');time.sleep(4);shot('s_save');print(text()[:20]);tap('SAVE|Save');time.sleep(4)
ls=sh('ls -l /sdcard/Download');print(ls);check('backup saved','S5Vacuum_map_' in ls and '.json' in ls);name=re.search(r'S5Vacuum_map_[\d-]+\.json',ls);j=json.loads(sh('cat /sdcard/Download/'+name[0]));check('file is complete',j['type']=='map-backup' and len(j['map']['layers'])>5 and len(j['restrictions']['restrictedZones'])==2)
tap('Save map as a picture');time.sleep(4);tap('SAVE|Save');time.sleep(4);subprocess.run(['adb','pull','/sdcard/Download/'+name[0].replace('json','png'),'shots/exported.png']);b=open('shots/exported.png','rb').read();check('picture is a PNG',b[:4]==b'\x89PNG' and len(b)>5000,len(b))
req=urllib.request.Request(U+'api/v2/robot/capabilities/CombinedVirtualRestrictionsCapability',b'{"virtualWalls":[],"restrictedZones":[]}',method='PUT');urllib.request.urlopen(req)
tap('Choose a backup file');time.sleep(4);shot('s_open');print(text()[:25]);tap(re.escape(name[0])+'"');time.sleep(5);sees('file read','matches your current map by 100%');shot('s_found')
sh('input swipe 500 1700 500 700 300');time.sleep(1);tap('Restore"[^>]*class="android.widget.Button');time.sleep(4);v=json.loads(get('areas'))[0];check('areas are back',len(v['virtualWalls'])==1 and len(v['restrictedZones'])==2,v);sees('says so','Restored');shot('s_done')
tap('Undo the restore');time.sleep(3);check('undone',json.loads(get('areas'))[0]['restrictedZones']==[])
sh('input swipe 500 700 500 1900 300');time.sleep(1);tap('Save backup file');time.sleep(3);sh('input keyevent 4');time.sleep(3);sees('cancel comes back to the app','Save backup file')
lg=sh('logcat -d');check('no crash',P not in (lg.split('FATAL EXCEPTION')+[''])[1][:400]);print('\n'.join(l for l in lg.splitlines() if 'S5Vacuum' in l and '!' in l)[-1500:])
print('RESULT',bad or 'all passed');sys.exit(bool(bad))
