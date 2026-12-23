// The shapes: the 4x4 and everything on the beach, built here piece by piece (nothing copied, no brand).
import*as THREE from'three';import{mergeGeometries}from'three/addons/utils/BufferGeometryUtils.js';import{RoundedBoxGeometry}from'three/addons/geometries/RoundedBoxGeometry.js';import*as W from'./world.js';
const place=(g,p=[0,0,0],r=[0,0,0])=>{g.applyMatrix4(new THREE.Matrix4().compose(new THREE.Vector3(...p),new THREE.Quaternion().setFromEuler(new THREE.Euler(...r)),new THREE.Vector3(1,1,1)));return g};
const plain=g=>{if(g.index)g=g.toNonIndexed();for(const k of Object.keys(g.attributes))if(!['position','normal','color'].includes(k))g.deleteAttribute(k);return g};
const box=(x,y,z,r=0)=>r?new RoundedBoxGeometry(x,y,z,2,r):new THREE.BoxGeometry(x,y,z),tube=(a,b,h,n=14)=>new THREE.CylinderGeometry(a,b,h,n);
function tint(g,c,vary=0){g=plain(g);const n=g.attributes.position.count,a=new Float32Array(n*3),k=new THREE.Color(c);for(let i=0;i<n;i++){const f=1-vary*W.hash(Math.floor(i/6),7);a[i*3]=k.r*f;a[i*3+1]=k.g*f;a[i*3+2]=k.b*f}g.setAttribute('color',new THREE.BufferAttribute(a,3));return g}
const join=l=>mergeGeometries(l);
export function shapes(){const S={},wood='#9a7a55',grey='#8d8272',white='#f4f1ea',blue='#2f74bd';
  {const L=[],n=8;for(let i=0;i<n;i++){const a=i/n*6.2832,b=(i+1)/n*6.2832,p=(q,r,y)=>[Math.cos(q)*r,y,Math.sin(q)*r],m=(a+b)/2,g=new THREE.BufferGeometry(),T=[0,.27,0],A=p(a,.72,.1),B=p(b,.72,.1),C=p(a,1.25,-.17),D=p(b,1.25,-.17),E=p(a,1.25,-.32),F=p(b,1.25,-.32),M=p(m,1.17,-.17);const v=[T,B,A,A,B,M,A,M,C,B,D,M,C,M,E,M,F,E,M,D,F];g.setAttribute('position',new THREE.Float32BufferAttribute([...v,...[...v].reverse().map(q=>[q[0],q[1]-.012,q[2]])].flat(),3));g.computeVertexNormals();L.push(tint(g,i%2?blue:white))}
    L.push(tint(place(tube(.03,.03,.12,8),[0,.31,0]),white));S.canopy=join(L)}
  S.pole=tint(tube(.03,.03,2.3,8),white);
  S.parasol=join([place(S.canopy.clone(),[0,.95,0]),place(S.pole.clone(),[0,-.1,0])]);
  const slats=(n,w,z,l)=>{const L=[];for(let i=0;i<n;i++)L.push(tint(place(box(w,.03,l/n*.72),[0,0,z-l/2+(i+.5)*l/n]),'#c69c6b',.15));return L};
  S.bedseat=join(slats(9,.62,0,1.15));S.bedback=join(slats(6,.62,0,.72));S.slat=tint(box(.06,.06,1.1),'#a87c4e');S.cushion=tint(box(.58,.1,1.15,.04),white);
  S.bed=join([place(S.bedseat.clone(),[0,.02,.3]),place(S.bedback.clone(),[0,.2,-.6],[.6,0,0]),place(S.slat.clone(),[.3,-.02,.3]),place(S.slat.clone(),[-.3,-.02,.3]),place(S.cushion.clone(),[0,.09,.3]),place(tint(box(.58,.09,.72,.04),white),[0,.28,-.6],[.6,0,0]),...[[.28,.75],[-.28,.75],[.28,-.4],[-.28,-.4]].map(([x,z])=>tint(place(box(.05,.24,.05),[x,-.12,z]),'#a87c4e'))]);
  {// a rowing boat, drawn rib by rib
    const hull=(z0,z1,c)=>{const P=[],nz=14,na=10,g=new THREE.BufferGeometry(),pt=(u,k,o)=>{const z=W.mix(z0,z1,u),f=z/2.1,w=.76*Math.pow(Math.max(0,1-Math.pow(Math.abs(f),z>0?2.6:4)),.7)*(1-o)+.01,d=.62*(1-.25*f*f)-o*.5,a=(k/na-.5)*Math.PI,lift=.2*f*f;return[Math.sin(a)*w,.32+lift-Math.pow(Math.cos(a),.65)*d,z]};
      for(const o of[0,.07])for(let i=0;i<nz;i++)for(let k=0;k<na;k++){const A=pt(i/nz,k,o),B=pt((i+1)/nz,k,o),C=pt(i/nz,k+1,o),D=pt((i+1)/nz,k+1,o);o?P.push(A,C,B,B,C,D):P.push(A,B,C,B,D,C)}
      for(let i=0;i<nz;i++)for(const k of[0,na]){const A=pt(i/nz,k,0),B=pt((i+1)/nz,k,0),C=pt(i/nz,k,.07),D=pt((i+1)/nz,k,.07);P.push(A,B,C,B,D,C,A,C,B,B,C,D)}
      g.setAttribute('position',new THREE.Float32BufferAttribute(P.flat(),3));g.computeVertexNormals();return tint(g,c,.18)};
    const bench=z=>tint(place(box(1.25,.04,.24),[0,.12,z]),'#b08b5e');
    S.boat=join([hull(-2.1,2.1,grey),bench(-.95),bench(.05),bench(1),tint(place(box(.05,.05,2.6),[.35,.22,0],[0,.1,0]),'#c9a676')]);S.hull=place(hull(0,2.1,grey),[0,0,-1.05]);}
  S.plank=tint(box(.15,.045,1.9),grey);S.slab=tint(box(1.2,.045,.26),'#b08b5e');
  {const L=[],f=(p,r)=>{for(let i=0;i<4;i++)L.push(place(tint(place(box(.8,.18,.03),[0,-.3+i*.2,0]),wood,.2),p,r));L.push(place(tint(place(box(.1,.8,.05),[.33,0,.01]),wood),p,r),place(tint(place(box(.1,.8,.05),[-.33,0,.01]),wood),p,r))};S.side=(()=>{f([0,0,0],[0,0,0]);const g=join(L);L.length=0;return g})();
    f([0,0,.4],[0,0,0]);f([0,0,-.4],[0,Math.PI,0]);f([.4,0,0],[0,Math.PI/2,0]);f([-.4,0,0],[0,-Math.PI/2,0]);f([0,.4,0],[-Math.PI/2,0,0]);S.crate=join(L)}
  S.barrel=join([tint(tube(.3,.3,.88,18),'#3f7f9c'),...[-.3,0,.3].map(y=>tint(place(tube(.315,.315,.05,18),[0,y,0]),'#356c86')),tint(place(tube(.26,.26,.02,18),[0,.44,0]),'#2d5a70')]);
  {const g=new THREE.CylinderGeometry(.2,.25,2.2,10,5);const a=g.attributes.position;for(let i=0;i<a.count;i++){const y=a.getY(i);a.setX(i,a.getX(i)*(1+.2*Math.sin(y*4))+Math.sin(y*1.7)*.06)}g.computeVertexNormals();S.log=join([tint(place(g,[0,0,0],[0,0,Math.PI/2]),'#a08a6d',.15),tint(place(tube(.03,.07,.6,6),[.3,.25,0],[.5,0,-.4]),'#a08a6d')])}
  S.post=tint(tube(.08,.1,2.7,8),'#7d6244');S.wall=tint(box(2.1,.27,.05),'#a98a66',.12);
  S.rafter=tint(box(.52,.07,2.4),'#b79a72',.15);S.roof=join([...Array(9)].map((_,i)=>tint(place(box(.37,.07,2.5),[-1.55+i*.388,.02*(i%2),0]),'#b79a72',.2)));
  {const L=[],N=9;let x=0,y=-3.4,a=0;for(let i=0;i<N;i++){const h=.76,x1=x+Math.sin(a)*h,y1=y+Math.cos(a)*h;L.push(tint(place(tube(.13+.09*(1-i/N),.17+.11*(1-i/N)+(i?0:.1),h*1.03,9),[(x+x1)/2,(y+y1)/2,0],[0,0,-a]),i%2?'#8d7050':'#9c7f5c',.1));x=x1;y=y1;a+=.035}
    for(let k=0;k<13;k++){const A=k*2.4,up=.55-.75*(k/13),P=[];let r=0,h=0,s=up;const pts=[];for(let i=0;i<=8;i++){pts.push([r,h]);r+=.36*Math.cos(s);h+=.36*Math.sin(s);s-=.21}
      for(let i=0;i<8;i++)for(let j=0;j<3;j++)for(const sd of[-1,1]){const u=(i+j/3)/8,[r0,h0]=pts[i],[r1,h1]=pts[i+1],f=j/3,R0=W.mix(r0,r1,f),H0=W.mix(h0,h1,f),l=.62*Math.sin(Math.PI*Math.min(1,u*.9+.12));P.push([R0,H0,0],[R0+.09,H0+.01,0],[R0+.25*l+.12,H0-.42*l,sd*l*.85])}
      const g=new THREE.BufferGeometry();g.setAttribute('position',new THREE.Float32BufferAttribute(P.flat(),3));g.computeVertexNormals();const n=g.attributes.normal;for(let i=0;i<n.count;i++)n.setXYZ(i,.2,.95,.1);L.push(tint(place(g,[x,y,0],[0,A,0]),k<3?'#a5893f':k%2?'#4f7f34':'#638f3d',.25))}
    for(let k=0;k<4;k++)L.push(tint(place(new THREE.SphereGeometry(.12,8,6),[x+Math.cos(k*1.6)*.2,y-.15,Math.sin(k*1.6)*.2]),'#6b4a28'));S.palm=join(L)}
  {const g=new THREE.IcosahedronGeometry(1,3),a=g.attributes.position;for(let i=0;i<a.count;i++){const x=a.getX(i),y=a.getY(i),z=a.getZ(i),k=.78+.5*W.noise(x*1.7+9,z*1.7+y*2.1+5);a.setXYZ(i,x*k,y*k*.85,z*k)}g.computeVertexNormals();S.rock=tint(g,'#8f8376',.08)}
  return S}
export function gull(){const T=(v,w)=>{const g=new THREE.BufferGeometry();g.setAttribute('position',new THREE.Float32BufferAttribute(v.flat(),3));g.computeVertexNormals();return tint(g,w)};
  const L=[tint(new THREE.SphereGeometry(.1,8,6).scale(1,1,2.2),'#ffffff'),tint(place(new THREE.SphereGeometry(.07,8,6),[0,.07,.22]),'#ffffff'),tint(place(new THREE.ConeGeometry(.02,.1,5),[0,.06,.32],[Math.PI/2,0,0]),'#e8a12c')];
  for(const s of[-1,1])L.push(T([[0,.03,.12],[s*.42,.03,.14],[0,.03,-.12],[s*.42,.03,.14],[s*.42,.03,-.06],[0,.03,-.12]],'#dfe3e6'),T([[s*.42,.03,.14],[s*.8,.03,-.08],[s*.42,.03,-.06]],'#4a4f55'));return join(L)}
export function carModel(){const root=new THREE.Group(),B={};const add=(m,g,p,r)=>{(B[m]=B[m]||[]).push(plain(place(g,p,r)))};
  const taper=g=>{const a=g.attributes.position;for(let i=0;i<a.count;i++){const y=a.getY(i);if(y>.42)a.setX(i,a.getX(i)*(1-.11*Math.min(1,(y-.42)/.72)))}g.computeVertexNormals();return g};
  const side=(pts,w,arches,bevel=.03)=>{const s=new THREE.Shape();s.moveTo(...pts[0]);if(arches){s.lineTo(-1.38-.55,-.24);s.absarc(-1.38,-.3,.555,Math.PI-.11,.11,true);s.lineTo(1.38-.55,-.24);s.absarc(1.38,-.3,.555,Math.PI-.11,.11,true)}for(const p of pts.slice(1))s.lineTo(...p);s.closePath();
    const g=new THREE.ExtrudeGeometry(s,{depth:w-2*bevel,bevelEnabled:bevel>0,bevelThickness:bevel,bevelSize:bevel,bevelSegments:2,curveSegments:14});g.translate(0,0,-(w-2*bevel)/2);g.rotateY(-Math.PI/2);return g};
  add('paint',side([[-2.1,-.24],[2.1,-.24],[2.13,-.02],[2.1,.3],[2.02,.37],[.8,.44],[-2.1,.44]],1.64,true));
  add('under',box(1.3,.2,3.9),[0,-.2,0]);for(const z of[1.38,-1.38]){add('under',box(1.45,.62,1.0),[0,.02,z]);add('under',tube(.06,.06,1.5,8),[0,-.33,z],[0,0,Math.PI/2]);add('under',new THREE.SphereGeometry(.16,10,8),[.18,-.33,z])}
  add('paint',taper(side([[-2.07,.42],[.8,.42],[.5,1.08],[.42,1.12],[-2.02,1.12],[-2.07,1.06]],1.58,false,.035)));
  add('roof',box(1.42,.07,2.44,.03),[0,1.145,-.8]);
  // bonnet, vents, grille, lights
  add('paint',box(1.12,.05,1.1,.02),[0,.425,1.4],[.055,0,0]);add('black',box(.3,.02,.1),[.3,.465,1.0],[.055,0,0]);add('black',box(.3,.02,.1),[-.3,.465,1.0],[.055,0,0]);
  add('black',box(1.5,.36,.05,.02),[0,.14,2.135]);for(let i=0;i<5;i++)add('steel',box(.8,.018,.03),[0,.03+i*.055,2.165]);
  for(const s of[-1,1]){add('steel',tube(.125,.125,.05,20),[s*.58,.15,2.16],[Math.PI/2,0,0]);add('lamp',new THREE.SphereGeometry(.105,16,10).scale(1,1,.45),[s*.58,.15,2.18]);add('amber',box(.09,.09,.04,.015),[s*.74,.31,2.13]);
    add('red',box(.09,.2,.04,.015),[s*.73,.2,-2.15]);add('amber',box(.09,.08,.04,.015),[s*.73,.36,-2.15]);add('white',box(.09,.07,.04,.015),[s*.73,.06,-2.15]);
    // wheel arches, sills, mud flaps, mirrors, handles, snorkel
    for(const z of[1.38,-1.38]){const g=new THREE.TorusGeometry(.6,.055,8,20,Math.PI-.1);g.scale(1,1,2.1);add('black',g,[s*.87,-.3,z],[0,Math.PI/2,0]);add('black',box(.24,.3,.02),[s*.8,-.32,z-.62])}
    add('black',box(.13,.07,1.55,.02),[s*.86,-.27,0]);add('black',box(.04,.03,.22),[s*.92,.67,.72],[0,0,0]);add('black',box(.07,.24,.16,.03),[s*.99,.72,.7]);
    for(const z of[.0,-.95])add('black',box(.03,.035,.15,.01),[s*.835,.33,z-.3]);for(const z of[.68,-.32,-1.2])add('seam',box(.012,.62,.014),[s*.826,.11,z]);
    // side windows
    const win=(z0,z1,t0=z0,t1=z1)=>{const g=new THREE.Shape([[z0,.53],[z1,.53],[t1,.99],[t0,.99]].map(q=>new THREE.Vector2(...q)));const e=new THREE.ExtrudeGeometry(g,{depth:.012,bevelEnabled:false});e.rotateY(-Math.PI/2);e.translate(s*.794+.006,0,0);add('glass',taper(e))};win(-.27,.6,-.27,.42);win(-1.13,-.37);win(-1.95,-1.23);
    add('black',box(.05,.05,2.5,.015),[s*.66,1.28,-.8])}
  add('glass',box(1.32,.56,.015),[0,.775,.683],[-.427,0,0]);add('glass',box(1.08,.4,.02),[0,.8,-2.108]);add('seam',box(.012,.98,.012),[.4,.5,-2.108]);add('seam',box(.012,.98,.012),[-.62,.5,-2.108]);for(const x of[-.3,.25])add('black',box(.5,.012,.02),[x,.6,.79],[-.427,0,.35]);
  add('black',box(1.8,.17,.2,.04),[0,-.1,2.26]);add('black',box(1.76,.16,.17,.04),[0,-.12,-2.2]);add('steel',tube(.035,.035,1.1,10),[0,.12,2.36],[0,0,Math.PI/2]);for(const s of[-1,1]){add('steel',tube(.03,.03,.3,8),[s*.5,.0,2.34]);add('red',tube(.03,.03,.04,12),[s*.55,-.1,2.37],[Math.PI/2,0,0])}
  add('white',box(.46,.11,.01),[0,-.12,-2.292]);add('white',box(.46,.11,.01),[0,-.12,2.363]);
  add('black',tube(.045,.045,.75,10),[.76,.82,.72],[-.427,0,0]);add('black',box(.1,.14,.13,.03),[.72,1.22,.53]);
  // spare wheel on the back door, ladder
  add('rubber',new THREE.TorusGeometry(.31,.11,12,28),[-.14,.27,-2.28]);add('steel',tube(.22,.22,.12,18),[-.14,.27,-2.27],[Math.PI/2,0,0]);
  for(const x of[.5,.72])add('steel',tube(.018,.018,1.2,8),[x*.95,.72,-2.17]);for(let i=0;i<5;i++)add('steel',tube(.014,.014,.2,8),[.58,.28+i*.22,-2.17],[0,0,Math.PI/2]);
  // roof rack and luggage
  for(let i=0;i<8;i++)add('black',box(1.32,.025,.05),[0,1.25,-1.95+i*.33]);for(const z of[-2,.42])add('black',box(1.36,.05,.05,.015),[0,1.28,z]);for(const s of[-1,1])for(const z of[-1.9,-.8,.3])add('black',box(.04,.1,.04),[s*.66,1.21,z]);
  add('tan',box(.62,.24,.7,.05),[.27,1.39,-1.55]);add('olive',box(.55,.3,.62,.07),[-.33,1.42,-1.55]);add('tan',box(.5,.2,.5,.04),[-.34,1.37,-.92]);add('olive',new THREE.CapsuleGeometry(.13,.85,4,12),[.1,1.4,-.38],[0,0,Math.PI/2]);
  for(let i=0;i<3;i++)add(i==1?'red2':'olive',box(.17,.34,.4,.03),[.1+i*.2,1.43,-.94]);for(const x of[-.45,-.15,.15,.45]){add('black',box(.2,.13,.08,.03),[x,1.33,.47]);add('lamp',box(.16,.09,.02,.008),[x,1.33,.515])}
  const std=o=>new THREE.MeshStandardMaterial(o);
  const M={paint:std({color:'#5f7358',roughness:.27,metalness:.35,envMapIntensity:1.7}),roof:std({color:'#e8e1cf',roughness:.4}),under:std({color:'#17181a',roughness:.9}),black:std({color:'#1d1f21',roughness:.62}),seam:std({color:'#2a3328',roughness:.9}),steel:std({color:'#c9ccce',roughness:.28,metalness:.9}),glass:std({color:'#0d1518',roughness:.05,metalness:.5,envMapIntensity:2}),
    lamp:std({color:'#ffffff',roughness:.12,metalness:.2,emissive:'#fff2d0',emissiveIntensity:.25}),amber:std({color:'#e98a1c',roughness:.3}),red:std({color:'#9d1414',roughness:.3,emissive:'#ff1a10',emissiveIntensity:.1}),white:std({color:'#eeeeea',roughness:.5}),rubber:std({color:'#1b1a19',roughness:.92}),tan:std({color:'#a9764a',roughness:.8}),olive:std({color:'#5d5a3c',roughness:.9}),red2:std({color:'#b3301f',roughness:.5})};
  // sand dust gathers low on the body
  const dusty=m=>{m.onBeforeCompile=s=>{s.uniforms.uDust=dust;s.vertexShader=s.vertexShader.replace('#include <common>','#include <common>\nvarying vec3 vL;').replace('#include <begin_vertex>','#include <begin_vertex>\nvL=position;');
    s.fragmentShader=s.fragmentShader.replace('#include <common>','#include <common>\nvarying vec3 vL;uniform float uDust;').replace('#include <color_fragment>','#include <color_fragment>\nfloat du=clamp((1.-smoothstep(-.3,.75,vL.y+.12*sin(vL.z*5.)*sin(vL.z*2.3+vL.x)))*uDust,0.,.85);diffuseColor.rgb=mix(diffuseColor.rgb,vec3(.66,.45,.24),du);').replace('#include <roughnessmap_fragment>','#include <roughnessmap_fragment>\nroughnessFactor=mix(roughnessFactor,.95,du);')}};
  const dust={value:.35};for(const k of['paint','black','glass','under','steel'])dusty(M[k]);
  const body=new THREE.Group();for(const k in B){const m=new THREE.Mesh(mergeGeometries(B[k]),M[k]);m.castShadow=k!=='seam';m.receiveShadow=true;body.add(m)}root.add(body);
  const T=[],R=[];{const p=[[.24,-.13],[.36,-.145],[.405,-.12],[.415,-.06],[.415,.06],[.405,.12],[.36,.145],[.24,.13]].map(q=>new THREE.Vector2(...q));T.push(plain(new THREE.LatheGeometry(p,30)));for(let i=0;i<26;i++)for(const s of[-1,1]){const a=(i+(s>0?.5:0))/26*6.2832;T.push(plain(place(place(box(.05,.105,.05),[.41,s*.07,0]),[0,0,0],[0,a,0])))}
    R.push(plain(new THREE.LatheGeometry([[.0,.05],[.09,.06],[.1,.03],[.19,.02],[.225,.1],[.25,.135],[.25,-.135],[.2,-.1]].map(q=>new THREE.Vector2(...q)).reverse(),28)));for(let i=0;i<5;i++){const a=i/5*6.2832;R.push(plain(place(tube(.013,.013,.03,6),[Math.cos(a)*.065,.065,Math.sin(a)*.065])))}}
  const tg=mergeGeometries(T),rg=mergeGeometries(R),rim=std({color:'#d8d4c8',roughness:.4,metalness:.35,side:THREE.DoubleSide}),hole=std({color:'#1a1a1a',roughness:1});const hg=mergeGeometries([...Array(8)].map((_,i)=>plain(place(tube(.022,.022,.02,10),[Math.cos(i*.785)*.152,.035,Math.sin(i*.785)*.152]))));
  const wheels=[0,1,2,3].map(i=>{const hub=new THREE.Group(),sp=new THREE.Group(),f=new THREE.Group();for(const[g,m]of[[tg,M.rubber],[rg,rim],[hg,hole]]){const o=new THREE.Mesh(g,m);o.castShadow=o.receiveShadow=true;f.add(o)}f.rotation.z=i%2?Math.PI/2:-Math.PI/2;sp.add(f);hub.add(sp);root.add(hub);hub.userData.spin=sp;return hub});
  return{root,body,wheels,dust,brake:M.red}}
