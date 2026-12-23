// The 4x4: four sprung wheels, engine, gears, tyres that slip on sand, water that holds it back.
import{Body,dot,hit}from'./body.js';import*as W from'./world.js';
const G=9.81,GEAR=[3.6,2.2,1.5,1.12,.86],FINAL=4.1;
// sizes of the 4x4; other cars bring their own (half width, floor, belt, roof, tail, nose, cabin, wheels)
export const FRAME={x:.86,low:-.18,mid:.35,back:-2.2,nose:2.25,cab:[.68,1.38,-1.95,.5],wx:.78,wf:1.38,wr:-1.38,rad:.42};
export class Car extends Body{
  constructor(o={}){const f={...FRAME,...o.frame},m=o.m||2100,k=m/2100,lx=f.nose-f.back,hy=f.cab[1]-f.low,wd=f.x*2;super(m,m*(lx*lx+hy*hy)/13.9,m*(lx*lx+wd*wd)/13.0,m*(wd*wd+hy*hy)/10.8);this.f=f;this.k=k;this.hp=o.hp||1;this.ram=o.ram||1;
    this.corners=[];for(const x of[-f.x,f.x])for(const z of[f.back,f.nose])this.corners.push([x,f.low,z],[x,f.mid,z]);for(const x of[-f.cab[0],f.cab[0]])for(const z of[f.cab[2],f.cab[3]])this.corners.push([x,f.cab[1],z]);
    this.box=[[[0,(f.low+f.mid)/2+.055,(f.back+f.nose)/2],[f.x+.04,(f.mid-f.low)/2+.175,lx/2+.015]],[[0,(f.mid+f.cab[1])/2+.115,(f.cab[2]+f.cab[3])/2],[f.cab[0]+.08,(f.cab[1]-f.mid)/2-.015,(f.cab[3]-f.cab[2])/2+.075]]];this.reach=Math.hypot(f.x,Math.max(f.nose,-f.back))+.3;
    this.gear=1;this.rpm=800;this.steer=0;this.shift=0;this.crash=0;this.wade=0;
    this.wheels=[[f.wx,f.wf],[-f.wx,f.wf],[f.wx,f.wr],[-f.wx,f.wr]].map(([x,z])=>({x,z,front:z===f.wf,L:.42,comp:0,w:0,a:0,N:0,on:false,slip:0,dig:0,c:[0,0,0],deep:0,wet:0,side:0}))}
  put(x,z,yaw=0){this.p=[x,W.height(x,z)+.95,z];this.q=[0,Math.sin(yaw/2),0,Math.cos(yaw/2)];this.v=[0,0,0];this.w=[0,0,0];for(const w of this.wheels){w.w=0;w.dig=0;w.comp=0}this.gear=1;this.turn()}
  get speed(){const f=this.out(0,0,1);return dot(this.v,f)}
  step(dt,input,t){
    const RAD=this.f.rad,K=this.k,v0=this.speed,av=Math.abs(v0),fast=W.clamp(av/32,0,1);
    // steering gets gentler with speed, and helps a little to catch a slide
    const side=this.into(...this.v)[0],slide=av>4?Math.atan2(side,av):0;
    const aim=W.clamp(input.steer*W.mix(.62,.17,Math.sqrt(fast))*Math.min(1.25,(this.f.wf-this.f.wr)/2.76*.5+.5)+W.clamp(slide,-.5,.5)*.55*(v0>0?1:0),-.65,.65);
    this.steer+=W.clamp(aim-this.steer,-2.6*dt,2.6*dt);
    let gas=input.gas,brake=input.brake;
    if(brake>.1&&v0<1&&this.gear>0&&gas<.1)this.gear=-1;else if(this.gear<0&&(gas>.1&&v0>-1))this.gear=1;
    if(this.gear<0){const b=brake;brake=gas;gas=b}
    const rest=av<.6&&gas<.05;if(rest)brake=Math.max(brake,.5);
    let spin=0;for(const w of this.wheels)spin+=w.w/4;
    const ratio=(this.gear<0?-GEAR[0]:GEAR[this.gear-1])*FINAL;let rpm=Math.abs(spin*ratio)*9.549;
    this.shift=Math.max(0,this.shift-dt);
    if(this.gear>0&&!this.shift){const road=Math.abs(v0)/RAD*Math.abs(ratio)*9.549;
      if(rpm>3700&&road>2300&&this.gear<5){this.gear++;this.shift=.28}else if(rpm<1500&&this.gear>1){this.gear--;this.shift=.2}}
    const load=this.shift>0?0:gas,clutch=Math.max(rpm,900+gas*1300);this.rpm+=(clutch-this.rpm)*Math.min(1,dt*9);
    const torque=390*W.clamp(.55+clutch/2600,0,1)*(1-W.smooth(3700,4400,rpm))*load-(gas<.05?W.clamp(rpm/4000,0,1)*55:0)*(spin*ratio>0?1:-1);
    const drive=torque*ratio*.88/4*this.hp*K*RAD/.42;
    const F=[0,-this.m*G,0],T=[0,0,0],X=this.out(1,0,0),Y=this.out(0,1,0),Z=this.out(0,0,1),n=[0,1,0];
    const add=(f,r)=>{F[0]+=f[0];F[1]+=f[1];F[2]+=f[2];T[0]+=r[1]*f[2]-r[2]*f[1];T[1]+=r[2]*f[0]-r[0]*f[2];T[2]+=r[0]*f[1]-r[1]*f[0]};
    const old=this.wheels.map(w=>w.comp);
    this.wheels.forEach((w,i)=>{
      const hub=this.out(w.x,.12,w.z),a=[this.p[0]+hub[0],this.p[1]+hub[1],this.p[2]+hub[2]];
      let L=.62,on=false;
      if(Y[1]>.25){let g=(a[1]-W.height(a[0],a[2]))/Y[1];for(let k=0;k<2;k++){const h=W.height(a[0]-Y[0]*g,a[2]-Y[2]*g);g+=(a[1]-Y[1]*g-h)/Y[1]}
        L=g-RAD;on=L<.62;L=Math.min(L,.62)}
      const c=[a[0]-Y[0]*(L+RAD),a[1]-Y[1]*(L+RAD),a[2]-Y[2]*(L+RAD)];w.c=c;w.L=Math.max(L,.18);w.on=on;w.N=0;
      const lvl=W.water(c[0],c[2],t);w.deep=Math.max(0,lvl-c[1]);
      let Fx=0,dF=0;
      if(on){W.normal(c[0],c[2],n);const r=[c[0]-this.p[0],c[1]-this.p[1],c[2]-this.p[2]],vp=this.at(r);
        w.comp=.62-L;const rate=-dot(vp,n)/Math.max(.4,dot(Y,n)),bar=(old[i]-old[i^1])*9000*K;
        let N=(30000*w.comp+(rate>0?2900:4300)*rate)*K+bar;if(L<.2)N+=(.2-L)*220000*K;N=w.N=W.clamp(N,0,60000*K);
        const st=w.front?this.steer:0,cs=Math.cos(st),sn=Math.sin(st);
        let f=[Z[0]*cs+X[0]*sn,Z[1]*cs+X[1]*sn,Z[2]*cs+X[2]*sn];const fn=dot(f,n);f=f.map((q,k)=>q-n[k]*fn);const fl=Math.hypot(...f)||1;f=f.map(q=>q/fl);
        const s=[n[1]*f[2]-n[2]*f[1],n[2]*f[0]-n[0]*f[2],n[0]*f[1]-n[1]*f[0]];
        const vl=dot(vp,f),vs=dot(vp,s);w.wet=W.wet(c[1]);
        let mu=W.mix(.66,.86,w.wet);if(w.deep>.1)mu*=.8;
        const den=Math.max(Math.hypot(vl,vs),rest?.25:1),k=(w.w*RAD-vl)/den/.16,b=vs/den/.17,sl=Math.hypot(k,b),c1=mu*N/Math.sqrt(1+sl*sl);
        Fx=c1*k;let Fy=-c1*b;dF=c1*RAD/(den*.16);
        w.slip=Math.abs(w.w*RAD-vl);w.side=Math.abs(vs);
        // a wheel that spins on the spot digs itself in, then has to climb out
        w.dig=W.clamp(w.dig+dt*((1-w.wet)*Math.max(0,w.slip-3)*.05/(1+Math.abs(vl)*.6)-w.dig*(.25+Math.abs(vl)*.4)),0,.14);
        const roll=(W.mix(.062,.022,w.wet)+w.dig*.9)*N*vl/(Math.abs(vl)+.4),plough=(1-w.wet)*.012*N*vs*Math.min(1,Math.abs(vs)/6);
        const fo=[0,1,2].map(q=>n[q]*N+f[q]*(Fx-roll)+s[q]*(Fy-plough));
        add(fo,[r[0]+Y[0]*.16,r[1]+Y[1]*.16,r[2]+Y[2]*.16]);
      }else{w.comp=0;w.slip=0;w.side=0}
      const I=3.2*K*RAD*RAD/.1764+dt*dF*RAD;w.w+=dt*(drive-Fx*RAD)/I;
      const hold=(brake*(w.front?2600:1700)+(input.hand&&!w.front?4200:0)+(on?0:15))*K*RAD/.42*dt/I;w.w-=W.clamp(w.w,-hold,hold);
      w.w=W.clamp(w.w,-160,160);w.a+=w.w*dt});
    // locked differentials keep the wheels turning together
    {let m=0;for(const w of this.wheels)m+=w.w/4;const k=Math.min(1,dt*(input.hand?0:5));for(const w of this.wheels)w.w+=(m-w.w)*k}
    const sp=Math.hypot(...this.v);for(let i=0;i<3;i++)F[i]-=this.v[i]*sp*1.05*Math.pow(K,.8);
    // water: slows the car, then lifts it
    const deep=W.water(this.p[0],this.p[2],t)-(this.p[1]-.75);this.wade=deep;
    if(deep>0){const d=Math.min(deep,1.6),k=(70+d*640*(1+sp*.28))*K;for(let i=0;i<3;i++)F[i]-=this.v[i]*k*(i==1?1.6:1);
      F[1]+=Math.max(0,d-.55)*this.m*G*.85;for(let i=0;i<3;i++)T[i]-=this.w[i]*d*2600*K;if(d>.6){T[0]-=Y[2]*6000*K;T[2]+=Y[0]*6000*K}}
    // gentle help so it stays drivable with two thumbs
    if(!input.hand){const y=dot(this.w,Y);for(let i=0;i<3;i++)T[i]-=Y[i]*y*900*K*fast*4}
    for(let i=0;i<3;i++)this.v[i]+=F[i]*this.im*dt;const s=this.spin(...T);for(let i=0;i<3;i++)this.w[i]=(this.w[i]+s[i]*dt)*(1-.12*dt);
    this.crash=0;
    for(const q of this.corners){const r=this.out(...q),x=this.p[0]+r[0],y=this.p[1]+r[1],z=this.p[2]+r[2],d=W.height(x,z)-y;if(d>0){W.normal(x,z,n);
      const j=hit(this,r,null,null,n,.05,.45);this.crash=Math.max(this.crash,j*this.im);for(let i=0;i<3;i++)this.p[i]+=n[i]*Math.min(d,.2)*.12}}
    this.move(dt)}
}
