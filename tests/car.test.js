import{Car}from'../js/car.js';import*as W from'../js/world.js';
const dt=1/180;let bad=0;const ok=(n,c,v)=>{console.log((c?'ok  ':'FAIL')+' '+n+'  '+v);if(!c)bad++};
const I=o=>({steer:0,gas:0,brake:0,hand:false,...o});
const up=c=>c.out(0,1,0)[1],fine=c=>[...c.p,...c.v,...c.q,...c.w].every(Number.isFinite);
// keeps the car along the shore at a chosen distance inland
const follow=(c,e)=>{const f=c.out(0,0,1),ahead=c.p[0]+18,z=W.shore(ahead)+e,want=Math.atan2(18,z-c.p[2]),yaw=Math.atan2(f[0],f[2]);let d=want-yaw;while(d>Math.PI)d-=2*Math.PI;while(d<-Math.PI)d+=2*Math.PI;return W.clamp(d*2.5,-1,1)};
{const c=new Car();c.put(0,W.shore(0)+18,Math.PI/2);for(let i=0;i<180*4;i++)c.step(dt,I(),i*dt);const p=[...c.p];for(let i=0;i<180*3;i++)c.step(dt,I(),i*dt);
 ok('stands still',Math.hypot(c.p[0]-p[0],c.p[2]-p[2])<.15&&up(c)>.98,'drift '+Math.hypot(c.p[0]-p[0],c.p[2]-p[2]).toFixed(3)+' m, ride '+(c.p[1]-W.height(c.p[0],c.p[2])).toFixed(2)+' susp '+c.wheels.map(w=>w.L.toFixed(2)))}
for(const[name,e]of[['wet sand',9],['dry sand',22]]){const c=new Car();c.put(0,W.shore(0)+e,Math.PI/2);let t=0,t60=0,g='';
 while(t<30){c.step(dt,I({gas:1,steer:follow(c,e)}),t);t+=dt;if(!t60&&c.speed>16.67)t60=t}g=c.gear;const top=c.speed*3.6;
 ok(name+' 0-60',t60>3&&t60<14,t60.toFixed(1)+' s');ok(name+' top speed',top>80&&top<150,top.toFixed(0)+' km/h gear '+g);
 const x=[...c.p];let b=0;while(c.speed>.5&&b<20){c.step(dt,I({brake:1,steer:follow(c,e)}),t);t+=dt;b+=dt}ok(name+' brakes',b<9&&fine(c)&&up(c)>.9,b.toFixed(1)+' s, '+Math.hypot(c.p[0]-x[0],c.p[2]-x[2]).toFixed(0)+' m')}
{const c=new Car();c.put(0,W.shore(0)+18,Math.PI/2);let t=0;for(;t<5;t+=dt)c.step(dt,I({gas:.8}),t);let max=0,y0=Math.atan2(c.out(0,0,1)[0],c.out(0,0,1)[2]);for(;t<6.5;t+=dt){c.step(dt,I({gas:.6,steer:1,hand:t<5.8}),t);const l=c.into(...c.v);max=Math.max(max,Math.abs(Math.atan2(l[0],Math.abs(l[2]))))}
 const y1=Math.atan2(c.out(0,0,1)[0],c.out(0,0,1)[2]);ok('left is left',Math.sin(y1-y0)>0,(y1-y0).toFixed(2));ok('drifts',max>.25&&up(c)>.8,(max*57.3).toFixed(0)+' deg')}
{const c=new Car();c.put(0,W.shore(0)+18,Math.PI/2);let t=0;for(;t<4;t+=dt)c.step(dt,I({brake:1}),t);ok('reverses',c.speed<-1.5,(c.speed*3.6).toFixed(0)+' km/h')}
{const c=new Car();c.put(0,W.shore(0)+3,Math.PI);let t=0,d=0;for(;t<14;t+=dt){c.step(dt,I({gas:1}),t);d=Math.max(d,c.wade)}ok('wades',fine(c)&&up(c)>.8,'deepest '+d.toFixed(2)+' m, '+(c.speed*3.6).toFixed(0)+' km/h');const s=W.inland(c.p[0],c.p[2]);for(;t<44;t+=dt)c.step(dt,I({brake:1}),t);ok('comes back out',W.inland(c.p[0],c.p[2])>s+15,s.toFixed(0)+' -> '+W.inland(c.p[0],c.p[2]).toFixed(0))}
let over=0,air=0,runs=30,n=0,ms=performance.now();
for(let k=0;k<runs;k++){const c=new Car();c.put(k*137,W.shore(k*137)+30+k%60,k);let s=0,g=1,a=0;for(let i=0;i<180*25;i++,n++){if(i%120==0){s=W.hash(i,k)*2-1;g=W.hash(i,k+99)}const e=W.inland(c.p[0],c.p[2]);if(e<5)s=1;c.step(dt,I({steer:s,gas:g>.2?1:0,brake:g<.1?1:0,hand:g>.9}),i*dt);if(!c.wheels.some(w=>w.on))a+=dt;if(!fine(c)){ok('no blow-up',false,'run '+k);break}}
 if(up(c)<.3)over++;air+=a}
ms=(performance.now()-ms)/n;ok('wild driving in the dunes',over<=4,over+'/'+runs+' upside down, '+(air/runs).toFixed(1)+' s in the air per run');ok('cheap enough',ms<.1,(ms*1000).toFixed(0)+' us per step');
process.exit(bad?1:0)
