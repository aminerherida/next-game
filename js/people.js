// People and dogs on the beach. They stroll, step aside, run; hit by a car they fly like rag dolls, then get up again. No blood, no wounds.
import*as W from'./world.js';
const N=['hips','chest','neck','head','shL','elL','haL','shR','elR','haR','hiL','knL','foL','hiR','knR','foR'],
 FROM=['Hips','Chest','Neck',null,'UpperArm_L','LowerArm_L','Hand_L','UpperArm_R','LowerArm_R','Hand_R','UpperLeg_L','LowerLeg_L','Foot_L','UpperLeg_R','LowerLeg_R','Foot_R'],
 STICK=[[0,1],[1,2],[2,3],[1,3],[4,7],[4,1],[7,1],[4,2],[7,2],[4,0],[7,0],[10,13],[10,0],[13,0],[10,1],[13,1],[4,10],[7,13],[4,13],[7,10],[4,5],[5,6],[7,8],[8,9],[10,11],[11,12],[13,14],[14,15]],
 KEEP=[[4,6,.35],[7,9,.35],[10,12,.45],[13,15,.45],[11,14,.12],[12,15,.12],[3,0,.62],[11,1,.4],[14,1,.4],[5,0,.22],[8,0,.22]];
const len=(a,b)=>Math.hypot(a[0]-b[0],a[1]-b[1],a[2]-b[2]);
export class Crowd{
  constructor(pack,n=14,dogs=3){this.events=[];this.n=0;this.left=0;const it=k=>pack[k].userData||pack[k],men=Object.keys(pack).filter(k=>/homme|femme/.test(k));
    this.all=[];for(let i=0;i<n+dogs;i++){const kind=i<n?men[i%men.length]:'chien',B=it(kind).bones,o={i,kind,dog:i>=n,tall:it(kind).tall,p:[0,-99,0],yaw:0,v:[0,0],pace:0,want:0,state:'none',phase:i*1.7,t:0,nerve:.15+(i*37%17)/17*.75,q:null,x:null};
      if(!o.dog){o.rest=FROM.map(f=>{const b=B.find(b=>b[0]===(f||'Head'));return[b[2],b[3]+(f?0:.2),b[4]]});o.L=STICK.map(([a,b])=>len(o.rest[a],o.rest[b]))}this.all.push(o)}}
  reset(){for(const o of this.all)o.state='none'}
  // brings them ahead of the car, forgets those far behind
  around(x,z){for(const o of this.all){const d=Math.hypot(o.p[0]-x,o.p[2]-z);if(o.state!=='none'&&d<195)continue;const early=o.state==='none'&&this.n<400,side=Math.random()<.86?1:-1,a=x+side*(early?22+Math.random()*130:95+Math.random()*90),far=Math.random()<.2,e=5+Math.random()**1.5*26;
      const mate=this.all.find(q=>q!==o&&q.state!=='none'&&!q.mate&&!q.dog&&Math.abs(q.p[0]-a)<60&&Math.random()<.5&&Math.hypot(q.p[0]-x,q.p[2]-z)>60);o.mate=!!mate;
      const px=mate?mate.p[0]+1+Math.random():a,pz=mate?mate.p[2]+Math.random()-.5:far?W.shore(a)+W.width(a)-e:W.shore(a)+e;o.p=[px,W.height(px,pz),pz];o.yaw=Math.random()*6.3;o.state='calm';o.t=Math.random()*5;o.want=0;o.pace=0;o.q=null;o.blend=0;break}}
  step(dt,t,car,things){this.n++;this.left+=dt;if(this.left<1/60)return;const h=this.left;this.left=0;const cs=Math.hypot(car.v[0],car.v[2]);
    for(const o of this.all){if(o.state==='none')continue;const dx=o.p[0]-car.p[0],dz=o.p[2]-car.p[2],d=Math.hypot(dx,dz);
      if(o.state==='fly'){this.doll(o,h,t,car);continue}
      if(o.state==='up'){o.blend=Math.max(0,o.blend-h/1.1);if(!o.blend){o.state='calm';o.t=.2;o.q=null}}
      if(d>130)continue;o.t-=h;
      // is it coming this way?
      const near=cs>2.5&&d<9+cs*1.5&&(dx*car.v[0]+dz*car.v[2])/(d*cs+.01)>.45||d<car.reach+1.2&&cs>1;
      if(near&&o.state==='calm'){o.scare=(o.scare||0)+h*(o.dog?3:1);if(o.scare>o.nerve){o.state='run';o.t=1.6+Math.random()*1.4;const s=dx*car.v[2]-dz*car.v[0]>0?1:-1,a=Math.atan2(car.v[2]*s,-car.v[0]*s),l=Math.atan2(dx,dz);let b=Math.atan2(Math.cos(a),Math.sin(a));o.dir=b+Math.sin(l-b)*.35;o.top=o.dog?8.5:4.2+(o.i*13%7)*.3}}
      else if(!near){o.scare=0;if(o.state==='run'&&o.t<0){o.state='calm';o.t=1+Math.random()*3;o.want=0}}
      if(o.state==='run'){o.want=o.top;const e=W.inland(o.p[0]+Math.sin(o.dir)*3,o.p[2]+Math.cos(o.dir)*3);if(e<1)o.dir=dx>0?1.57:-1.57}
      else if(o.t<0){o.t=2+Math.random()*7;o.want=Math.random()<.45?0:o.dog?1.8:1.15;o.dir=(Math.random()<.5?1.57:-1.57)+(Math.random()-.5)*.9;const e=W.inland(o.p[0],o.p[2]);if(e<4||e>34)o.dir=(W.inland(o.p[0],o.p[2]+1)>e)===(e<4)?0:Math.PI}
      if(o.state==='up')o.want=0;o.pace+=W.clamp(o.want-o.pace,-9*h,(o.dog?14:7)*h);
      if(o.want>.1){let k=o.dir-o.yaw;while(k>Math.PI)k-=2*Math.PI;while(k<-Math.PI)k+=2*Math.PI;o.yaw+=W.clamp(k,-9*h,9*h)}
      o.v=[Math.sin(o.yaw)*o.pace,Math.cos(o.yaw)*o.pace];o.p[0]+=o.v[0]*h;o.p[2]+=o.v[1]*h;o.p[1]=W.height(o.p[0],o.p[2]);o.phase+=h*(o.dog?3.2+o.pace*2.1:o.pace*2.35+(o.pace>.2?1.4:0));
      if(d<car.reach+1){const m=car.into(dx,o.p[1]+.6-car.p[1],dz),f=car.f,w=o.dog?.3:.26,ox=f.x+w-Math.abs(m[0]),a=f.nose+w-m[2],b=m[2]-f.back+w;if(ox>0&&a>0&&b>0&&m[1]<f.cab[1]+.4){const u=car.at(car.out(...m)),rel=Math.hypot(u[0]-o.v[0],u[2]-o.v[1]);
          if(rel>2.6&&!o.dog)this.hit(o,car,u,rel);else{const s=Math.sign(m[0])||1,k=Math.min(a,b)<ox?[0,0,a<b?a:-b]:[s*ox,0,0],q=car.out(...k),n=o.dog?1.4:1;o.p[0]+=q[0]*n;o.p[2]+=q[2]*n;if(rel>.5){o.state='run';o.t=1.5;o.dir=Math.atan2(q[0],q[2]);o.top=o.dog?8.5:4.5}}}}}}
  // where the joints stand right now
  joints(o){const c=Math.cos(o.yaw),s=Math.sin(o.yaw);return o.rest.map(r=>[o.p[0]+r[0]*c+r[2]*s,o.p[1]+r[1],o.p[2]-r[0]*s+r[2]*c])}
  hit(o,car,u,rel){o.state='fly';o.t=0;o.side=0;o.quiet=0;o.blend=1;o.x=this.joints(o);const hood=car.p[1]+car.f.mid,side=(Math.random()-.5)*.25,h=1/60,up=Math.min(4.6,.8+rel*.14),kk=rel>20?20/rel:1;
    o.old=o.x.map((p,i)=>{const low=W.clamp((hood+.35-p[1])/.6+.5,0,1),k=(.62+.42*low)*kk+(Math.random()-.5)*.08;return[p[0]-(u[0]*k+u[2]*side)*h,p[1]-(up*(.8+.4*low))*h,p[2]-(u[2]*k-u[0]*side)*h]});
    this.events.push({type:'hit',p:[...o.x[1]],speed:rel})}
  doll(o,h,t,car){const X=o.x,O=o.old;o.t+=h;let fast=0;
    for(let i=0;i<16;i++){const p=X[i],q=O[i],wet=W.inland(p[0],p[2])<4?W.water(p[0],p[2],t)-p[1]:-1,k=wet>0?.93:.9985,v=[(p[0]-q[0])*k,(p[1]-q[1])*k,(p[2]-q[2])*k],l=Math.hypot(...v),m=30*h;if(l>m)for(let a=0;a<3;a++)v[a]*=m/l;v[1]=Math.min(v[1],5.2*h);fast+=Math.min(l,m)/h/16;O[i]=[...p];p[0]+=v[0];p[1]+=v[1]+(wet>0?Math.min(4,wet*14)-9.81*.35:-9.81)*h*h;p[2]+=v[2]}
    for(let n=0;n<6;n++){STICK.forEach(([a,b],i)=>{const A=X[a],B=X[b],d=len(A,B)||1e-4,k=(d-o.L[i])/d*.5;for(let c=0;c<3;c++){const m=(B[c]-A[c])*k;A[c]+=m;B[c]-=m}});
      for(const[a,b,r]of KEEP){const A=X[a],B=X[b],d=len(A,B)||1e-4,m=r*o.tall/1.75;if(d<m*1){const k=(d-m)/d*.3;for(let c=0;c<3;c++){const q=(B[c]-A[c])*k;A[c]+=q;B[c]-=q}}}
      for(let i=0;i<16;i++){const p=X[i],r=i===3?.09:i<3?.13:.055,y=W.height(p[0],p[2])+r;if(p[1]<y){p[1]=y;const q=O[i];q[0]+=(p[0]-q[0])*.19;q[2]+=(p[2]-q[2])*.19;if(p[1]-q[1]<0)q[1]=p[1]+(p[1]-q[1])*.25}}
      if(n%2)for(const[at,hb]of car.box){const w=car.out(...at),cx=car.p[0]+w[0],cy=car.p[1]+w[1],cz=car.p[2]+w[2];for(let i=0;i<16;i++){const p=X[i],m=car.into(p[0]-cx,p[1]-cy,p[2]-cz),g=[hb[0]+.06-Math.abs(m[0]),hb[1]+.06-Math.abs(m[1]),hb[2]+.06-Math.abs(m[2])];if(g[0]<=0||g[1]<=0||g[2]<=0)continue;
          const a=g[1]<.5&&m[1]>0?1:g[0]<g[2]?0:2,k=[0,0,0];k[a]=g[a]*(m[a]<0?-1:1);if(o.t>.25){k[0]+=(o.side||(o.side=m[0]<0?-1:1))*(a===1?3.2:2.2)*h/3}const q=car.out(...k),u=car.at([p[0]-car.p[0],p[1]-car.p[1],p[2]-car.p[2]]);for(let c=0;c<3;c++){p[c]+=q[c];O[i][c]+=(p[c]-u[c]*h-O[i][c])*(a===1?.03:.1)}}}}
    o.p=[X[0][0],W.height(X[0][0],X[0][2]),X[0][2]];o.quiet=fast<.55?o.quiet+h:0;const away=Math.hypot(o.p[0]-car.p[0],o.p[2]-car.p[2])>car.reach+1.5;
    if(away&&(o.quiet>1.1||o.t>7)){o.state='up';o.pace=0;o.want=0;o.t=1.2;o.yaw=Math.atan2(X[1][0]-X[0][0],X[1][2]-X[0][2])}}
}
