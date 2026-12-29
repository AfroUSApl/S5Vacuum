const http=require('http'),fs=require('fs');const U={next:'latest',s:{__class:'ValetudoUpdaterIdleState',timestamp:'t0',currentVersion:'2026.10.0'}};let st='docked',flag='none',fan='high',bat=100;const log=[];let down=false;
const caps=["FanSpeedControlCapability","BasicControlCapability","LocateCapability","WaterUsageControlCapability","MapSegmentationCapability","ZoneCleaningCapability","GoToLocationCapability","ConsumableMonitoringCapability","CurrentStatisticsCapability","TotalStatisticsCapability","HighResolutionManualControlCapability","CarpetModeControlCapability","SpeakerVolumeControlCapability","SpeakerTestCapability","DoNotDisturbCapability"];const X={carpet:true,vol:90,dnd:{enabled:true,start:{hour:22,minute:0},end:{hour:8,minute:0}},man:false};const K={"brush/main":11000,"brush/side_right":900,"filter/main":-120,"sensor/all":1500};
const rooms=[["16","Living room"],["17","Kitchen"],["19","Bathroom"],["20","Hallway"],["21","Bedroom"],["22"],["23"],["24"],["25"]].map(([id,name])=>({__class:"ValetudoMapSegment",metaData:{},id,...(name&&{name})}));
http.createServer((q,r)=>{let b='';q.on('data',d=>b+=d).on('end',()=>{const u=q.url,J=o=>{r.setHeader('content-type','application/json');r.end(JSON.stringify(o))};
if(u=='/')return r.end(fs.readFileSync(process.env.HOME+'/../home/claude/s5vacuum/app/src/main/assets/index.html'));
if(u=='/log')return J(log);if(u.startsWith('/set?')){st=u.slice(5);return J(1)}
if(process.argv[3]&&q.headers.authorization!='Basic '+Buffer.from('tom:pä').toString('base64')){r.statusCode=401;return r.end()}
const c=u.replace('/api/v2/robot','').replace('/capabilities/','');
if(u.startsWith('/upd?')){U.next=u.slice(5);U.s={__class:'ValetudoUpdaterIdleState',timestamp:'t0',currentVersion:'2026.10.0'};return J(1)}
if(u=='/api/v2/valetudo/config/customizations'){if(q.method=='PUT'){U.name=JSON.parse(b).friendlyName;log.push(['name',U.name]);return r.end('OK')}return J({friendlyName:U.name||''})}
if(u=='/api/v2/updater/state')return J(U.s);
if(u=='/api/v2/updater'){log.push(['updater',JSON.parse(b)]);setTimeout(()=>{U.s={latest:{__class:'ValetudoUpdaterNoUpdateRequiredState',timestamp:'t'+Math.random(),currentVersion:'2026.10.0'},new:{__class:'ValetudoUpdaterApprovalPendingState',timestamp:'t2',version:'2026.12.0',releaseTimestamp:'2026-12-20T10:00:00Z',changelog:'## Features\r\n* **ui**: Better `map` ([abc123](https://x/y))\n<img src=x onerror=alert(1)>* Fixes',downloadUrl:'x'},error:{__class:'ValetudoUpdaterErrorState',timestamp:'t3',type:'unknown',message:'No internet'}}[U.next]},700);return r.end('OK')}
if(q.method=='PUT'){const o=JSON.parse(b);log.push([c,o]);if(c.startsWith('ConsumableMonitoringCapability/'))K[c.slice(31)]=c.endsWith('filter/main')?9000:1800;if(c=='CarpetModeControlCapability')X.carpet=o.action=='enable';if(c=='SpeakerVolumeControlCapability')X.vol=o.value;if(c=='DoNotDisturbCapability')X.dnd=o;if(c.startsWith('HighRes')){if(o.action=='enable')st='manual_control';if(o.action=='disable')st='idle';log[log.length-1].push(Date.now())}if(c=='BasicControlCapability')st={start:'cleaning',stop:'idle',pause:'paused',home:'returning'}[o.action];
if(c=="MapSegmentationCapability"||c=="ZoneCleaningCapability")st="cleaning";if(c=="GoToLocationCapability")st="moving";if(c.startsWith('Fan'))fan=o.name;return r.end('OK')}
if(u=='/api/v2/valetudo/version')return J({release:'2026.10.0'});if(u=='/api/v2/robot')return J({manufacturer:'Roborock',modelName:'S5 Max'});
if(c=='ZoneCleaningCapability/properties')return J({zoneCount:{min:1,max:5},iterationCount:{min:1,max:3}});
if(c=='ConsumableMonitoringCapability')return J(Object.entries(K).map(([k,v])=>({__class:'ValetudoConsumable',metaData:{},type:k.split('/')[0],subType:k.split('/')[1],remaining:{value:v,unit:'minutes'}})));
if(c=='ConsumableMonitoringCapability/properties')return J({availableConsumables:[['brush','main',18000],['brush','side_right',12000],['filter','main',9000],['sensor','all',1800]].map(([type,subType,maxValue])=>({type,subType,unit:'minutes',maxValue}))});
if(c=='CurrentStatisticsCapability')return J([{type:'time',value:1930},{type:'area',value:284500}]);
if(c=='TotalStatisticsCapability')return J([{type:'time',value:4123456},{type:'area',value:512340000},{type:'count',value:1284}]);
if(c=='CarpetModeControlCapability')return J({enabled:X.carpet});if(c=='SpeakerVolumeControlCapability')return J({volume:X.vol});if(c=='DoNotDisturbCapability')return J(X.dnd);
if(c=='/state/map')return process.env.NOMAP?(r.statusCode=500,r.end()):J(JSON.parse(fs.readFileSync('map.json')));
if(c=='/capabilities')return J(caps);if(c=='MapSegmentationCapability')return J(rooms);
if(c=='MapSegmentationCapability/properties')return J({iterationCount:{min:1,max:3},customOrderSupport:true});
if(c=='FanSpeedControlCapability/presets')return J(["low","medium","high","max","off"]);if(c=='WaterUsageControlCapability/presets')return J(["low","medium","high"]);
if(c=='/state/attributes')return J([{__class:"AttachmentStateAttribute",type:"watertank",attached:false},{__class:"StatusStateAttribute",metaData:{},value:st,flag},{__class:"BatteryStateAttribute",level:bat,flag:"charged"},{__class:"PresetSelectionStateAttribute",type:"fan_speed",value:fan},{__class:"PresetSelectionStateAttribute",type:"water_grade",value:"low"}]);
r.statusCode=404;r.end()})}).listen(+process.argv[2]);
