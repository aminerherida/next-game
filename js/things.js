// Everything on the beach that can be hit, pushed or broken.
import{Body,dot,hit}from'./body.js';import*as W from'./world.js';
// h: half sizes, m: kilos, air: how much the wind holds it, snap: speed (m/s) that breaks it, into: pieces [kind,x,y,z]
export const KIND={
  parasol:{h:[1.25,1.2,1.25],m:14,fixed:1,snap:1.2,into:[['canopy',0,.95,0],['pole',0,-.2,0]],core:[.12,1.2,.12]},
  canopy:{h:[1.2,.22,1.2],m:5,air:5},pole:{h:[.035,1.15,.035],m:7},
  bed:{h:[.34,.24,.95],m:11,snap:5,into:[['bedback',0,.12,-.6],['bedseat',0,0,.25],['slat',.3,-.12,0],['slat',-.3,-.12,0],['cushion',0,.2,.2]]},
  bedback:{h:[.32,.05,.36],m:3,air:.6},bedseat:{h:[.32,.05,.58],m:4,air:.6},slat:{h:[.035,.035,.55],m:1.5},cushion:{h:[.3,.06,.6],m:1.5,air:1.6},
  boat:{h:[.78,.36,2.1],m:190,snap:11,into:[['hull',0,0,1.05],['hull',0,0,-1.05],['plank',.6,.1,.3],['plank',-.6,.1,-.4],['plank',.5,.15,-1],['plank',-.5,.2,1],['slab',0,.2,0]]},
  hull:{h:[.7,.3,.95],m:55},plank:{h:[.08,.03,.95],m:6,air:.4},slab:{h:[.6,.03,.14],m:5,air:.3},
  crate:{h:[.42,.42,.42],m:32,snap:7,into:[['side',.4,0,0],['side',-.4,0,0],['side',0,0,.4],['side',0,0,-.4],['side',0,.4,0]]},side:{h:[.38,.38,.03],m:5,air:.7},
  barrel:{h:[.3,.44,.3],m:26},log:{h:[1.1,.25,.25],m:95},
  post:{h:[.09,1.35,.09],m:24,fixed:1,snap:1.5},wall:{h:[1.05,.14,.035],m:9,fixed:1,snap:1,air:.5},roof:{h:[1.75,.06,1.25],m:42,fixed:1,snap:1,air:1.2,into:[-1.45,-.87,-.29,.29,.87,1.45].map(x=>['rafter',x,0,0])},rafter:{h:[.27,.04,1.2],m:7,air:.8},
  palm:{h:[.2,3.4,.2],m:1e6,rigid:1,r:.24},rock:{h:[.9,.6,.9],m:1e6,rigid:1,r:.95}};
// money for breaking it, wear it costs the car at 50 km/h
const WORTH={parasol:[15,.3],bed:[8,.3],boat:[90,5],crate:[12,.9],barrel:[10,1],log:[15,5],post:[20,1.2],wall:[4,.15],roof:[60,1],palm:[0,26],rock:[0,30]};for(const k in WORTH)[KIND[k].pay,KIND[k].hurt]=WORTH[k];
KIND.boat.E=70;delete KIND.boat.snap;
// Big things made in the workshop. E: energy (kJ) it takes to break; without E it is only pushed.
const BIG={tour:{E:330,pay:900,hurt:20,fixed:1,core:.82},cabine:{E:170,pay:380,hurt:11,fixed:1},resto:{E:1150,pay:2400,hurt:45,fixed:1,core:.8},paillote:{E:210,pay:500,hurt:13,fixed:1,core:.8},jus:{E:95,pay:260,hurt:7,fixed:1,core:.75},table:{E:3,pay:45,hurt:.8},chariot:{E:16,pay:120,hurt:2},planches:{E:5,pay:70,hurt:.6,fixed:1},filet:{E:1.5,pay:60,hurt:.5,fixed:1},chateau:{E:.4,pay:10,hurt:.1,fixed:1},benne:{pay:110,hurt:7},jetski:{pay:220,hurt:4}};
export function register(items){for(const n in items){const I=items[n];if(!I.half)continue;const b=n.replace(/_\d+$/,''),B=BIG[b];if(!B)continue;
  if(n!==b)KIND[n]={h:I.half,m:Math.max(1.5,I.kg),air:.35,bit:1};
  else{const K=KIND[n]={h:I.half,m:I.kg,...B,big:B.E>60};if(I.into)K.into=I.into;if(B.core)K.core=[I.half[0]*B.core,I.half[1],I.half[2]*B.core]}}}
export const CELL=48;
// What stands in one square of beach: always the same for the same square.
export function plant(cx,cz){const out=[];let k=0;const R=()=>W.hash(cx*31+7*k++,cz*57+k*13);
  const put=(kind,x,z,yaw,y=0,group,tilt=0)=>out.push({kind,x,z,yaw,y:W.height(x,z)+KIND[kind].h[1]+y,group,tilt,id:cx+','+cz+','+out.length});
  const x0=cx*CELL,z0=cz*CELL,mid=x0+CELL/2;
  // the big ones: at the top of the beach, facing the sea
  const busy=[],free=(x,z,q)=>busy.every(b=>Math.hypot(b[0]-x,b[1]-z)>b[2]+q);
  const set=(kind,x,z,yaw)=>{const K=KIND[kind];if(!K)return;const c=Math.cos(yaw),s=Math.sin(yaw);let y=1e9;for(const a of[-1,1])for(const b of[-1,1])y=Math.min(y,W.height(x+a*K.h[0]*.7*c+b*K.h[2]*.7*s,z-a*K.h[0]*.7*s+b*K.h[2]*.7*c));out.push({kind,x,z,yaw,y:y+K.h[1]-(K.big?.03:0),tilt:0,id:cx+','+cz+','+out.length});busy.push([x,z,Math.hypot(K.h[0],K.h[2])])};
  if(KIND.tour)for(const far of[0,1]){const at=(x,e)=>far?W.shore(x)+W.width(x)-e:W.shore(x)+e;if(Math.floor(at(mid,26)/CELL)!==cz)continue;const S=far?0:Math.PI,x=x0+17+R()*12,q=W.hash(cx*5+far,cz*11+77);
    if(q<.18)set('tour',x,at(x,24),S);
    else if(q<.36)for(let i=0;i<4;i++)set('cabine',x-6+i*3.7,at(x-6+i*3.7,27),S);
    else if(q<.52){set('resto',x,at(x,31),S);for(let i=0;i<4;i++){const a=x-8+i*5.2,e=21.5-(i%2)*2.6;set('table',a,at(a,e),S+R()*.4);if(i%2)put('parasol',a+1.7,at(a+1.7,e+.6),R()*6)}set('benne',x+9,at(x+9,33),S+.2)}
    else if(q<.66){set('paillote',x,at(x,25),S);set('chariot',x-6,at(x-6,23),S+.5);set('table',x+5,at(x+5,22),S+.3)}
    else if(q<.8){set('jus',x,at(x,24),S);set('planches',x+5,at(x+5,23),S+.4)}
    else if(q<.92)set('filet',x,at(x,24),S+Math.PI/2);
    if(R()<.35){const a=x0+5+R()*9;set('benne',a,at(a,25),R()*6)}
    if(R()<.3){const a=x0+33+R()*12;set('jetski',a,at(a,8.5),S+R()*.8-.4)}
    if(R()<.4){const a=x0+4+R()*40;set('chateau',a,at(a,8),R()*6)}
    if(R()<.3){const a=x0+36+R()*8;set('chariot',a,at(a,18.5),R()*6)}}
  for(const far of[0,1]){const line=x=>far?W.shore(x)+W.width(x)-13:W.shore(x)+13,z=line(mid);if(Math.floor(z/CELL)!==cz)continue;
    const r=W.hash(cx*3+far,991);
    if(r<.42){const n=3+Math.floor(R()*4);for(let i=0;i<n;i++){const x=x0+5+i*6.2+R(),zz=line(x)+(i%2?4.5:0)*(far?-1:1)+R(),yaw=(far?0:Math.PI)+R()*.3-.15;put('parasol',x,zz,R()*6);for(const s of[-1,1])put('bed',x+s*1.15,zz+(far?.9:-.9),yaw)}}
    else if(r<.72){const n=1+Math.floor(R()*3);for(let i=0;i<n;i++){const x=x0+8+i*13+R()*4;put('boat',x,line(x)+(R()*8-2)*(far?-1:1),R()*6.3)}}
    else if(r<.86){for(let i=0;i<5;i++){const x=x0+20+R()*7;put(R()<.6?'crate':'barrel',x,line(x)+R()*5,R()*6)}}}
  const spot=()=>{for(let i=0;i<4;i++){const x=x0+4+R()*40,z=z0+4+R()*40;if(W.inland(x,z)>19&&free(x,z,3.2))return[x,z]}};
  if(R()<.3){const s=spot();if(s)hutAt(s[0],s[1],Math.floor(R()*4)*Math.PI/2)}
  for(let i=R()*3|0;i>0;i--){const s=spot();if(s)put('palm',s[0],s[1],R()*6)}
  if(R()<.3){const s=spot();if(s)put('rock',s[0],s[1],R()*6,-.35)}
  if(R()<.5){const s=spot();if(s)put('log',s[0],s[1],R()*6)}
  function hutAt(x,z,yaw){const g='hut'+cx+','+cz,c=Math.cos(yaw),s=Math.sin(yaw),base=Math.max(...[[-1.6,-1.2],[1.6,-1.2],[-1.6,1.2],[1.6,1.2]].map(([a,b])=>W.height(x+a,z+b)));
    const at=(kind,a,y,b,turn=0,tilt=0)=>out.push({kind,x:x+a*c+b*s,z:z-a*s+b*c,y:base+y,yaw:yaw+turn,group:g,tilt,id:cx+','+cz+','+out.length});
    for(const a of[-1.6,1.6])for(const b of[-1.2,1.2])at('post',a,1.2,b);
    for(let i=0;i<5;i++){at('wall',-.56,.35+i*.3,-1.2);at('wall',.62,.35+i*.3,-1.2);at('wall',-1.6,.35+i*.3,0,Math.PI/2);if(i<3)at('wall',1.6,.35+i*.3,0,Math.PI/2);if(i<3)at('wall',0,.35+i*.3,1.2)}
    at('roof',0,2.95,.78,0,.42);at('roof',0,2.95,-.78,0,-.42);at('crate',.5,.42,0);at('barrel',-.8,.44,-.4)}
  return out}
export class Thing extends Body{
  constructor(kind,o){const K=KIND[kind],[a,b,c]=K.h,m=K.m;super(m,m/3*(b*b+c*c)+.02,m/3*(a*a+c*c)+.02,m/3*(a*a+b*b)+.02);
    this.kind=kind;this.K=K;this.still=true;this.fixed=!!K.fixed;this.calm=0;this.group=o&&o.group;this.id=o&&o.id;this.r=Math.hypot(a,b,c);this.sway=0;
    if(o){const c1=Math.cos(o.yaw/2),s1=Math.sin(o.yaw/2),c2=Math.cos((o.tilt||0)/2),s2=Math.sin((o.tilt||0)/2);this.p=[o.x,o.y,o.z];this.q=[c1*s2,s1*c2,-s1*s2,c1*c2];this.turn()}}
  step(dt,t){if(this.still)return;const K=this.K,v=this.v,w=this.w;v[1]-=9.81*dt;
    const lvl=W.water(this.p[0],this.p[2],t)-this.p[1];
    if(lvl>-.1&&W.inland(this.p[0],this.p[2])<6){const k=1-Math.min(1,dt*2.2);v[0]*=k;v[2]*=k;v[1]=v[1]*k+Math.min(1.5,(lvl+.1)*3)*9.81*dt;w[0]*=k;w[1]*=k;w[2]*=k}
    const s=Math.hypot(...v),a=Math.min(.2,(K.air||.05)*s*dt*.35);v[0]-=v[0]*a;v[1]-=v[1]*a;v[2]-=v[2]*a;const sp=Math.hypot(...w);if(sp>18){const k=18/sp;w[0]*=k;w[1]*=k;w[2]*=k}
    const[hx,hy,hz]=K.h,n=[0,1,0];let touch=0;
    if(this.p[1]-this.r<W.height(this.p[0],this.p[2])+.6)for(let i=0;i<8;i++){const r=this.out(i&1?hx:-hx,i&2?hy:-hy,i&4?hz:-hz),x=this.p[0]+r[0],y=this.p[1]+r[1],z=this.p[2]+r[2],d=W.height(x,z)-y;
      if(d>0){touch++;W.normal(x,z,n);hit(this,r,null,null,n,.22,.6);for(let q=0;q<3;q++)this.p[q]+=n[q]*Math.min(d,.15)*.25}}
    if(touch){const k=1-Math.min(1,dt*1.6);w[0]*=k;w[1]*=k;w[2]*=k}
    this.move(dt);
    this.calm=touch>1&&s<.25&&sp<.5?this.calm+dt:0;if(this.calm>.6){this.still=true;v.fill(0);w.fill(0)}}
}
// Two boxes: is there contact, how deep, which way (from b to a)?
function overlap(pa,Ra,ha,b,hb){const d=[pa[0]-b.p[0],pa[1]-b.p[1],pa[2]-b.p[2]];let best=1e9,n=null;
  for(let k=0;k<6;k++){const R=k<3?Ra:b.R,i=k%3,ax=[R[i],R[i+3],R[i+6]];let s=0;for(let q=0;q<3;q++)s+=ha[q]*Math.abs(ax[0]*Ra[q]+ax[1]*Ra[q+3]+ax[2]*Ra[q+6])+hb[q]*Math.abs(ax[0]*b.R[q]+ax[1]*b.R[q+3]+ax[2]*b.R[q+6]);
    const c=dot(ax,d),o=s-Math.abs(c);if(o<=0)return null;if(o<best){best=o;const g=c<0?-1:1;n=[ax[0]*g,ax[1]*g,ax[2]*g]}}
  return{deep:best,n}}
const near=(p,R,h,x)=>{const d=[x[0]-p[0],x[1]-p[1],x[2]-p[2]],o=[...p];for(let i=0;i<3;i++){const k=W.clamp(d[0]*R[i]+d[1]*R[i+3]+d[2]*R[i+6],-h[i],h[i]);o[0]+=R[i]*k;o[1]+=R[i+3]*k;o[2]+=R[i+6]*k}return o};
export class Things{
  constructor(){this.cells=new Map();this.list=[];this.gone=new Set();this.events=[];this.broken=0;this.active=[];this.n=0;this.dice=1}
  // keeps the squares around the car, forgets the far ones
  around(x,z,reach){const cx=Math.floor(x/CELL),cz=Math.floor(z/CELL),n=Math.ceil(reach/CELL),want=new Set();let made=0;
    for(let i=-n;i<=n;i++)for(let j=-n;j<=n;j++){const k=(cx+i)+','+(cz+j);want.add(k);if(!this.cells.has(k)&&made<3){made++;const c=[];for(const o of plant(cx+i,cz+j)){if(this.gone.has(o.id))continue;const t=new Thing(o.kind,o);t.cell=k;c.push(t);this.list.push(t);this.events.push({type:'new',thing:t})}this.cells.set(k,c)}}
    if(this.cells.size>want.size)for(const k of[...this.cells.keys()])if(!want.has(k)){this.cells.delete(k);this.list=this.list.filter(t=>{if(t.cell!==k)return true;t.dead=true;this.events.push({type:'gone',thing:t});return false})}}
  reset(){for(const t of this.list){t.dead=true;this.events.push({type:'gone',thing:t})}this.list=[];this.active=[];this.size=0;this.cells.clear();this.gone.clear()}
  wake(t){if(t.fixed){t.fixed=false}t.still=false;t.calm=0;if(t.id)this.gone.add(t.id)}
  smash(t,car,speed){this.broken++;this.events.push({type:'break',kind:t.kind,big:!!t.K.big,p:[...t.p],speed});
    const into=t.K.into;if(!into){this.wake(t);return}
    this.list.splice(this.list.indexOf(t),1);if(t.id)this.gone.add(t.id);t.dead=true;this.events.push({type:'gone',thing:t});
    into.forEach(([kind,x,y,z],i)=>{const b=new Thing(kind);const r=t.out(x,y,z);b.p=[t.p[0]+r[0],t.p[1]+r[1],t.p[2]+r[2]];b.q=[...t.q];if(kind==='side'&&i<2||kind==='side'&&i===4){const a=Math.SQRT1_2,[qx,qy,qz,qw]=t.q;b.q=i<2?[qx*a-qz*a,qy*a+qw*a,qz*a+qx*a,qw*a-qy*a]:[qx*a+qw*a,qy*a+qz*a,qz*a-qy*a,qw*a-qx*a]}b.turn();
      const h=()=>W.hash(Math.floor(b.p[0]*97)+i*17,this.dice++)-.5;
      const u=t.at(r);b.v=[u[0]+car.v[0]*.28+h()*speed*.35+r[0]*2,u[1]+speed*(.12+.2*Math.abs(h()))+1,u[2]+car.v[2]*.28+h()*speed*.35+r[2]*2];b.w=[h()*speed*.9,h()*speed*.7,h()*speed*.9];
      b.still=false;b.cell=t.cell;this.list.push(b);this.events.push({type:'new',thing:b})});
    const live=this.list.filter(b=>!b.id);for(let i=0;i<live.length-130;i++){const b=live[i];this.list.splice(this.list.indexOf(b),1);b.dead=true;this.events.push({type:'gone',thing:b})}}
  step(dt,t,car){
    if(this.n++%12===0)this.active=this.list.filter(b=>!b.still||b.sway>.01||(b.p[0]-car.p[0])**2+(b.p[2]-car.p[2])**2<(12+b.r+car.reach)**2);else if(this.size!==this.list.length)this.active=this.active.concat(this.list.filter(b=>!b.id&&!this.active.includes(b)));
    this.size=this.list.length;
    for(const b of[...this.active]){if(b.dead)continue;b.step(dt,t);if(b.sway)b.sway*=1-dt*1.5;
      const dx=b.p[0]-car.p[0],dy=b.p[1]-car.p[1],dz=b.p[2]-car.p[2],far=b.r+car.reach+.1;if(dx*dx+dz*dz>far*far||Math.abs(dy)>far+1)continue;
      if(b.K.rigid){const f=car.f,o0=car.out(0,0,(f.nose+f.back)/2),pt=[b.p[0],W.clamp(car.p[1]+.1,b.p[1]-b.K.h[1],b.p[1]+b.K.h[1]),b.p[2]],c=near([car.p[0]+o0[0],car.p[1]+o0[1],car.p[2]+o0[2]],car.R,[f.x+.04,.6,(f.nose-f.back)/2],pt),n=[c[0]-pt[0],0,c[2]-pt[2]],l=Math.hypot(n[0],n[2]);if(l<b.K.r){
          if(l<1e-3){const u=Math.hypot(dx,dz)||1;n[0]=-dx/u;n[2]=-dz/u}else{n[0]/=l;n[2]/=l}
          const j=hit(car,[c[0]-car.p[0],c[1]-car.p[1],c[2]-car.p[2]],null,null,n,.12,.4)*car.im;for(let i=0;i<3;i+=2)car.p[i]+=n[i]*(b.K.r-l)*.5;if(j>1){b.sway=Math.min(1,j/8);this.events.push({type:'thud',kind:b.kind,speed:j,p:c,hurt:b.K.hurt})}}continue}
      for(const[at,h]of car.box){const o=car.out(...at),pa=[car.p[0]+o[0],car.p[1]+o[1],car.p[2]+o[2]],hb=b.fixed&&b.K.core||b.K.h,c=overlap(pa,car.R,h,b,hb);if(!c)continue;
        const m=near(b.p,b.R,hb,pa),x=near(pa,car.R,h,m),ra=[x[0]-car.p[0],x[1]-car.p[1],x[2]-car.p[2]],rb=[x[0]-b.p[0],x[1]-b.p[1],x[2]-b.p[2]],va=car.at(ra),vb=b.at(rb),sp=-dot([va[0]-vb[0],va[1]-vb[1],va[2]-vb[2]],c.n);
        const was=b.fixed;if(was&&sp<=.05)continue;
        const rel=Math.hypot(va[0]-vb[0],va[2]-vb[2]),K=b.K;let down=false;
        if(K.E){const e=.0005*car.m*car.ram*Math.max(sp,rel*.55)**2;if(sp>1&&e>K.E*.06&&!(b.rest>t)){b.left=(b.left??K.E)-e;b.rest=t+.25;down=b.left<=0}}else down=K.snap&&rel>K.snap&&(K.into||was);
        if(sp>.05){if(b.still&&!(was&&K.E&&!down)){this.wake(b);b.fixed=was}
          if(was&&K.E&&!down)hit(car,ra,null,null,c.n,.12,.35);else hit(car,ra,b,rb,c.n,.15,.45);
          if(sp>1.5)this.events.push({type:'thud',kind:b.kind,speed:sp,p:x,hurt:K.bit?0:K.hurt,down,left:K.E&&!down?Math.max(0,b.left??K.E)/K.E:null,b})
          if(!K.E&&!K.snap&&K.pay&&sp>2.5&&!b.paid){b.paid=true;this.events.push({type:'pay',kind:b.kind,p:[...b.p]})}}
        if(was&&K.E&&!down)for(let i=0;i<3;i+=2)car.p[i]+=c.n[i]*Math.min(c.deep,.2)*.5;
        else for(let i=0;i<3;i++)b.p[i]-=c.n[i]*c.deep*(was?0:.5);
        if(down){b.fixed=false;this.smash(b,car,rel);if(b.group)this.loosen(b.group,car,rel);break}
        else if(was&&sp>0){b.v.fill(0);b.w.fill(0);b.still=true}}}}
  // a hut falls once two of its posts are gone
  loosen(group,car,speed){const g=this.list.filter(b=>b.group===group),up=g.filter(b=>b.kind==='post'&&b.fixed).length;
    if(up<3)for(const b of g)if(b.fixed){if(b.kind==='roof'){this.smash(b,car,2);continue}this.wake(b);b.v=[car.v[0]*.12+(W.hash(b.p[0]*50,1)-.5)*2,W.hash(b.p[2]*50,2),car.v[2]*.12+(W.hash(b.p[0]*50,3)-.5)*2];b.w=[(W.hash(b.p[1]*50,4)-.5)*3,0,(W.hash(b.p[1]*50,5)-.5)*3]}}
}
