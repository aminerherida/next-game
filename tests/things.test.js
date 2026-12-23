import{Car}from'../js/car.js';import{Things,Thing,KIND,plant}from'../js/things.js';import*as W from'../js/world.js';
const dt=1/180;let bad=0;const ok=(n,c,v)=>{console.log((c?'ok  ':'FAIL')+' '+n+'  '+v);if(!c)bad++};
const fine=c=>[...c.p,...c.v,...c.q,...c.w].every(Number.isFinite);
const count={};for(let i=-30;i<30;i++)for(let j=-2;j<8;j++)for(const o of plant(i,j)){count[o.kind]=(count[o.kind]||0)+1}
ok('beach is furnished',['parasol','bed','boat','crate','post','palm','rock','log'].every(k=>count[k]>8),JSON.stringify(count));
for(const kind of['parasol','bed','boat','crate','barrel','log','palm','rock','post','wall','roof'])for(const kmh of[8,60,100]){
  const x=400,z=W.shore(x)+18,c=new Car(),T=new Things();c.put(x-9,W.shore(x)+18,Math.PI/2);for(let i=0;i<120;i++)c.step(dt,{steer:0,gas:0,brake:1,hand:0},0);
  T.list=[new Thing(kind,{x,z:c.p[2]+.2,y:W.height(x,z)+KIND[kind].h[1],yaw:.4,id:'t'})];c.v[0]=kmh/3.6;for(const w of c.wheels)w.w=kmh/3.6/.42;
  let vmax=0,low=1;const v0=c.speed;for(let i=0;i<180*5;i++){c.step(dt,{steer:0,gas:.35,brake:0,hand:0},i*dt);T.step(dt,i*dt,c);low=Math.min(low,c.out(0,1,0)[1]);for(const b of T.list)vmax=Math.max(vmax,Math.hypot(...b.v))}
  const sunk=T.list.some(b=>!b.K.rigid&&b.p[1]<W.height(b.p[0],b.p[2])-.5),good=fine(c)&&T.list.every(fine)&&!sunk&&low>.5&&vmax<kmh/3.6*2.2+6;
  const rest=T.list.filter(b=>!b.still&&!b.K.rigid).length;
  ok(kind+' at '+kmh,good&&(!KIND[kind].rigid||c.speed<v0*.75),'pieces '+T.list.length+', fastest '+vmax.toFixed(0)+' m/s, car '+(c.speed*3.6).toFixed(0)+' km/h, still moving '+rest+', tilt '+low.toFixed(2)+(sunk?' SUNK':''))}
{// a real drive through the furniture
 const c=new Car(),T=new Things();c.put(0,W.shore(0)+14,Math.PI/2);let t=0,ms=0,n=0;for(;t<60;t+=dt){const a=c.p[0]+16,z=W.shore(a)+14,f=c.out(0,0,1);let d=Math.atan2(16,z-c.p[2])-Math.atan2(f[0],f[2]);while(d>Math.PI)d-=6.2832;while(d<-Math.PI)d+=6.2832;c.step(dt,{steer:W.clamp(d*2.5,-1,1),gas:1,brake:0,hand:0},t);const s=performance.now();if(n%20==0)T.around(c.p[0],c.p[2],130);T.step(dt,t,c);ms+=performance.now()-s;n++;T.events.length=0}
 ok('one minute of mess',fine(c)&&T.list.every(fine)&&T.broken>5,T.broken+' broken, '+c.p[0].toFixed(0)+' m, '+T.list.length+' things, '+(ms/n*1000).toFixed(0)+' us per step')}
process.exit(bad?1:0)
