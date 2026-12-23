// Opens the real game in Chrome, drives it, and takes pictures. One scene per call: node tests/look.mjs <scene>
import{chromium}from'playwright';import{mkdirSync}from'fs';const only=process.argv[2];mkdirSync('out',{recursive:true});
const S={
 depart:{raw:1},doigts:{w:844,h:390,touch:1,live:1},telephone:{w:844,h:390,touch:1,go:async g=>{await g.drive(5,14)}},debout:{w:390,h:844,touch:1,go:async g=>{await g.drive(5,14)}},
 derriere:{go:async g=>{await g.drive(7,11)}},derapage:{go:async g=>{await g.drive(5,24);game.run(1.3,{gas:1,steer:1,hand:false});game.run(.5,{gas:1,steer:.6})}},
 voiture:{go:async g=>{await g.drive(3,14);game.run(2.5,{brake:.4});const c=game.car.p,f=game.car.out(-2.9,.75,4.6);game.blind=false;game.shoot([c[0]+f[0],c[1]+f[1],c[2]+f[2]],[c[0],c[1]+.15,c[2]],42)}},
 arriere:{go:async g=>{await g.drive(3,14);const c=game.car.p,f=game.car.out(2.6,1.3,-4.6);game.blind=false;game.shoot([c[0]+f[0],c[1]+f[1],c[2]+f[2]],[c[0],c[1]+.1,c[2]],45)}},
 dessus:{go:async g=>{game.set(2,1);await g.drive(6,14)}},haut:{go:async g=>{game.set(2,3);await g.drive(8,14)}},drone:{go:async g=>{game.set(1,1);await g.drive(7,20)}},capot:{go:async g=>{game.set(3);await g.drive(5,12)}},
 parasols:{go:async g=>{await g.to('parasol',22,.28)}},barque:{go:async g=>{await g.to('boat',20,.22)}},cabane:{go:async g=>{await g.to('post',22,.5)}},
 eau:{go:async g=>{await g.drive(4,9);game.run(1.1,{gas:1,steer:game.car.out(0,0,1)[2]>-.35?.7:0});game.run(1.2,{gas:1})}},dunes:{go:async g=>{await g.drive(9,62)}},
 plage:{go:async g=>{await g.drive(3,14);const c=game.car.p;game.blind=false;game.shoot([c[0]-14,c[1]+7,c[2]+16],[c[0]+20,0,c[2]-14],55)}}};
const o=S[only],b=await chromium.launch({channel:'chrome',args:['--use-angle=swiftshader','--enable-unsafe-swiftshader','--ignore-gpu-blocklist']}),x=await b.newContext({viewport:{width:o.w||1120,height:o.h||630},hasTouch:!!o.touch,isMobile:!!o.touch}),p=await x.newPage();const bad=[];
p.on('console',m=>{if(m.type()==='error'||/THREE|shader/i.test(m.text()))bad.push(m.text().slice(0,900))});p.on('pageerror',e=>bad.push('PAGE '+e.stack));
await p.addInitScript(()=>{window.__fast=true});await p.goto('http://127.0.0.1:8437/index.html');
try{await p.waitForFunction(()=>window.game&&!document.getElementById('go').disabled,null,{timeout:120000})}catch{bad.push('never ready')}
if(o.live&&!bad.length){// the real loop, with real presses on the screen
 await p.evaluate(()=>{window.__fast=false});await p.click('#go');await p.evaluate(()=>{window.__fast=false;game.view.ruts});const at=async q=>{const b=await p.locator(q).boundingBox();return[b.x+b.width/2,b.y+b.height/2]},see=()=>p.evaluate(()=>({kmh:game.car.speed*3.6,yaw:Math.atan2(game.car.out(0,0,1)[0],game.car.out(0,0,1)[2]),steer:game.input.steer}));
 const until=async(f,s)=>{let v;for(let i=0;i<s*4;i++){v=await see();if(f(v))return v;await p.waitForTimeout(250)}return v};await p.evaluate(()=>requestAnimationFrame(()=>{}));
 await p.mouse.move(300,260);await p.mouse.down();await p.mouse.move(300,195,{steps:4});const a=await until(v=>v.kmh>18,45);await p.mouse.move(255,212,{steps:4});await p.screenshot({path:'out/joystick.jpg',type:'jpeg',quality:82,timeout:60000});const c=await until(v=>v.steer>.4&&Math.sin(v.yaw-a.yaw)>.12,30);await p.mouse.move(300,325,{steps:4});const e=await until(v=>v.kmh<-3,40);await p.mouse.up();const d=await until(v=>Math.abs(v.steer)<.05,10);await p.click('#view');const label=await p.textContent('#tell');
 console.log('INFO doigts',JSON.stringify({a,c,e,d,label}));if(!(a.kmh>18))bad.push('stick forward does nothing');if(!(e.kmh<-3))bad.push('stick back does not reverse');if(!(Math.sin(c.yaw-a.yaw)>.12))bad.push('left thumb does not turn left');if(Math.abs(d.steer)>.05)bad.push('wheel does not come back');if(!/Drone/.test(label))bad.push('view button');}
if(!bad.length&&!o.raw&&!o.live){await p.click('#go');const info=await p.evaluate(async src=>{const W=game.W,c=game.car,g={
   steer(e){const a=c.p[0]+16,z=W.shore(a)+e,f=c.out(0,0,1);let d=Math.atan2(16,z-c.p[2])-Math.atan2(f[0],f[2]);while(d>Math.PI)d-=2*Math.PI;while(d<-Math.PI)d+=2*Math.PI;return W.clamp(d*2.5,-1,1)},
   async drive(s,e){game.blind=true;game.run(s,()=>({gas:1,steer:g.steer(e)}))},
   async to(kind,v,after){for(let i=0;i<60;i++){const t=game.things.list.find(t=>t.kind===kind&&t.fixed!==(kind==='boat')&&t.p[0]>c.p[0]-30);if(t){const y=.6;c.put(t.p[0]-24*Math.sin(y),t.p[2]-24*Math.cos(y),y);c.p[1]+=.05;c.v=[v*Math.sin(y),0,v*Math.cos(y)];for(const w of c.wheels)w.w=v/.42;game.set(0);game.blind=true;const n=game.things.broken;for(let k=0;k<80&&game.things.broken===n;k++)game.run(.03,{gas:.7});game.run(after,{gas:.5});return}c.p[0]+=60;c.p[2]=W.shore(c.p[0])+14;game.things.around(c.p[0],c.p[2],170)}throw Error('no '+kind)}};
   await(0,eval)('('+src+')')(g);while(game.view.around(c.p[0],c.p[2],20)>0);if(game.blind){game.blind=false;game.run(.03,{gas:.8})}
   return JSON.stringify({kmh:Math.round(c.speed*3.6),broken:game.things.broken,...game.info()})},o.go.toString());console.log('INFO',only,info)}
if(o.raw&&!bad.length)await p.evaluate(()=>{game.run(.03,{})});await p.waitForTimeout(300);await p.screenshot({path:'out/'+only+'.jpg',type:'jpeg',quality:82,timeout:60000});await b.close();
for(const m of new Set(bad))console.log('BAD',only,m);process.exit(bad.length?1:0);
