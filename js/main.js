import*as THREE from'three';import*as W from'./world.js';import{Car}from'./car.js';import{Things,KIND}from'./things.js';import{View}from'./view.js';import{SUN}from'./sun.js';import{load,skin,carModel}from'./assets.js';import{gull}from'./models.js';import{Bits,carBits,burst,Sound}from'./fx.js';
const $=i=>document.getElementById(i),cv=$('c');
const art=await load(k=>{$('bar').style.width=k*55+'%'}).catch(e=>{$('err').hidden=false;$('err').textContent='Le jeu ne démarre pas : une image ou un modèle n\'a pas pu se charger. Vérifie ta connexion et recharge la page.';throw e});
const renderer=new THREE.WebGLRenderer({canvas:cv,antialias:true,powerPreference:'high-performance'});
renderer.toneMapping=THREE.NeutralToneMapping;renderer.toneMappingExposure=.92;renderer.shadowMap.enabled=true;renderer.shadowMap.type=THREE.PCFSoftShadowMap;
const scene=new THREE.Scene(),cam=new THREE.PerspectiveCamera(58,1,.25,1900),view=new View(renderer,scene);
const sun=new THREE.DirectionalLight('#ffe7c4',3.5);sun.castShadow=true;sun.shadow.mapSize.set(2048,2048);sun.shadow.bias=-.0007;sun.shadow.normalBias=.06;scene.add(sun,sun.target,new THREE.HemisphereLight('#bfe0f5','#c98f55',.6));
const car=new Car(),things=new Things(),model=carModel(art.car),bits=new Bits(scene,900),sound=new Sound();scene.add(model.root);
// every kind of object is drawn in one go
const mat=skin(),pool={},S=art.props,M=new THREE.Matrix4(),Q=new THREE.Quaternion(),V=new THREE.Vector3(),ONE=new THREE.Vector3(1,1,1),E=new THREE.Euler();
for(const k in KIND){const m=new THREE.InstancedMesh(S[k],mat,k==='wall'?420:140);m.count=0;m.castShadow=m.receiveShadow=true;m.frustumCulled=false;scene.add(m);pool[k]={m,l:[],all:new Float32Array(m.instanceMatrix.array.length),far:k==='palm'||k==='roof'?6:2.5}}
// only what can be seen, or what throws a shadow nearby, is drawn
const fr=new THREE.Frustum(),ball=new THREE.Sphere();function pick(){cam.updateMatrixWorld();fr.setFromProjectionMatrix(M.multiplyMatrices(cam.projectionMatrix,cam.matrixWorldInverse));for(const k in pool){const P=pool[k],A=P.all,B=P.m.instanceMatrix.array;let n=0;for(let i=0;i<P.l.length;i++){const o=i*16,x=A[o+12],y=A[o+13],z=A[o+14];ball.center.set(x,y,z);ball.radius=P.far;if(vi===0&&!P.l[i].fixed&&!P.l[i].K.rigid&&(x-cam.position.x)**2+(y-cam.position.y)**2+(z-cam.position.z)**2<(1.6+P.l[i].r)**2)continue;const dx=x-car.p[0],dz=z-car.p[2];if(dx*dx+dz*dz<900||fr.intersectsSphere(ball)){for(let q=0;q<16;q++)B[n*16+q]=A[o+q];n++}}P.m.count=n;P.m.visible=n>0;if(n){P.m.instanceMatrix.clearUpdateRanges();P.m.instanceMatrix.addUpdateRange(0,n*16);P.m.instanceMatrix.needsUpdate=true}}}
const show=b=>{const P=pool[b.kind];if(b.slot===undefined)return;Q.set(...b.q);if(b.sway>.01){E.set(0,0,Math.sin(view.t.value*9)*b.sway*.07);Q.multiply(new THREE.Quaternion().setFromEuler(E))}M.compose(V.set(...b.p),Q,ONE);M.toArray(P.all,b.slot*16)};
function events(){for(const e of things.events){const b=e.thing;if(e.type==='new'){const P=pool[b.kind];if(P.l.length>=P.m.instanceMatrix.count)continue;b.slot=P.l.length;P.l.push(b);show(b)}
    else if(e.type==='gone'){if(b.slot===undefined)continue;const P=pool[b.kind],z=P.l.pop();if(z!==b){z.slot=b.slot;P.l[b.slot]=z;show(z)}b.slot=undefined}
    else if(e.type==='break'){burst(bits,e.p,e.speed,e.kind!=='parasol'&&e.kind!=='bed');sound.knock(e.speed*1.3,true);shake=Math.min(1,shake+e.speed*.012);buzz(20)}
    else if(e.type==='thud'){sound.knock(e.speed,KIND[e.kind].m<100);if(e.speed>4){shake=Math.min(1,shake+e.speed*.03);buzz(Math.min(60,e.speed*5))}}}things.events.length=0}
const buzz=n=>{try{navigator.vibrate&&navigator.vibrate(n)}catch{}};
// gulls: they rest in groups and leave when the car comes
const GN=36,gm=new THREE.InstancedMesh(gull(),new THREE.MeshLambertMaterial({vertexColors:true,side:THREE.DoubleSide}),GN);gm.frustumCulled=false;gm.castShadow=true;const flap=new THREE.InstancedBufferAttribute(new Float32Array(GN),1);gm.geometry.setAttribute('flap',flap);
gm.material.onBeforeCompile=s=>{s.vertexShader=s.vertexShader.replace('#include <common>','#include <common>\nattribute float flap;').replace('#include <begin_vertex>','#include <begin_vertex>\nif(flap<-5.)transformed.x*=.22;else transformed.y+=abs(position.x)*flap;')};scene.add(gm);
const gulls=[...Array(GN)].map((_,i)=>({i,p:[0,-50,0],v:[0,0,0],up:false,g:Math.floor(i/6),yaw:0}));
const settle=(g,near)=>{const a=car.p[0]+(Math.random()<.5&&!near?-1:1)*(near?30+g*22:110+Math.random()*80),far=Math.random()<.5,z=far?W.shore(a)+W.width(a)-6:W.shore(a)+6;for(const b of gulls)if(b.g===g){const x=a+Math.random()*7,q=z+Math.random()*5-2.5;b.p=[x,W.height(x,q)+.12,q];b.v=[0,0,0];b.up=false;b.yaw=Math.random()*6.3}};
function birds(dt,t){for(let g=0;g<GN/6;g++){const f=gulls[g*6],d=Math.hypot(f.p[0]-car.p[0],f.p[2]-car.p[2]);if(!f.up&&d<17+Math.hypot(...car.v)*.5)for(const b of gulls)if(b.g===g){b.up=true;const a=Math.atan2(b.p[2]-car.p[2],b.p[0]-car.p[0])+Math.random()-.5,s=6+Math.random()*3;b.v=[Math.cos(a)*s,2.4+Math.random()*2,Math.sin(a)*s]}if(d>230||f.p[1]>60||f.p[1]<-9)settle(g)}
  for(const b of gulls){if(b.up){for(let i=0;i<3;i++)b.p[i]+=b.v[i]*dt;b.v[1]=W.mix(b.v[1],1.6,dt*.6);b.yaw=Math.atan2(b.v[0],b.v[2])}flap.array[b.i]=b.up?Math.sin(t*15+b.i)*.7+.15:-9;Q.setFromEuler(E.set(0,b.yaw,0));M.compose(V.set(...b.p),Q,ONE);gm.setMatrixAt(b.i,M)}gm.instanceMatrix.needsUpdate=flap.needsUpdate=true}
// controls: thumbs, keyboard, gamepad
const key={},touch={steer:0,gas:0,brake:0,hand:0},input={steer:0,gas:0,brake:0,hand:false};
addEventListener('keydown',e=>{if(!e.repeat){if(e.code==='KeyC')nextView();if(e.code==='KeyV')nextHigh();if(e.code==='KeyR')rescue()}key[e.code]=1;if(/Arrow|Space/.test(e.code))e.preventDefault()});addEventListener('keyup',e=>key[e.code]=0);addEventListener('blur',()=>{for(const k in key)key[k]=0});
// one finger does it all: the stick appears where it lands. Forward speeds up, back brakes then reverses, sides steer.
{let id=null,x0=0,y0=0;const z=$('pad'),k=$('stick'),R=66,put=(x,y)=>{k.style.transform=`translate(${x0}px,${y0}px)`;$('knob').style.transform=`translate(${x}px,${y}px)`};
  const end=e=>{if(e.pointerId!==id)return;id=null;touch.steer=touch.gas=touch.brake=0;k.classList.remove('on')};
  z.addEventListener('pointerdown',e=>{if(id!==null)return;id=e.pointerId;try{z.setPointerCapture(id)}catch{}x0=e.clientX;y0=e.clientY;k.classList.add('on');put(0,0);$('hint').classList.add('off');e.preventDefault()});
  z.addEventListener('pointermove',e=>{if(e.pointerId!==id)return;let x=e.clientX-x0,y=e.clientY-y0;const l=Math.hypot(x,y);if(l>R){x*=R/l;y*=R/l}put(x,y);
    const f=v=>Math.sign(v)*Math.max(0,Math.abs(v)-.1)/.9,sx=f(x/R),up=f(-y/R);touch.steer=-Math.sign(sx)*Math.pow(Math.abs(sx),1.25);touch.gas=up>=0?Math.max(Math.min(1,up*1.12),Math.abs(sx)*.25):0;touch.brake=up<0?Math.min(1,-up*1.1):0});
  for(const u of['pointerup','pointercancel','lostpointercapture'])z.addEventListener(u,end)}
addEventListener('contextmenu',e=>e.preventDefault());
let padWas={};function read(dt){const p=[...(navigator.getGamepads?.()||[])].find(Boolean),P=i=>p?.buttons[i]?.value||0,ax=p&&Math.abs(p.axes[0])>.1?-p.axes[0]:0;
  for(const[i,f]of[[3,nextView],[5,nextHigh],[8,rescue]]){const on=P(i)>.5;if(on&&!padWas[i])f();padWas[i]=on}
  const k=(key.ArrowLeft||key.KeyA||key.KeyQ?1:0)-(key.ArrowRight||key.KeyD?1:0),aim=W.clamp(k+touch.steer+ax,-1,1),q=k?3.2:9;input.steer+=W.clamp(aim-input.steer,-q*dt,q*dt);
  input.gas=Math.max(key.ArrowUp||key.KeyW||key.KeyZ?1:0,touch.gas,P(7));input.brake=Math.max(key.ArrowDown||key.KeyS?1:0,touch.brake,P(6));input.hand=!!(key.Space||touch.hand||P(0)>.5)}
// views
const VIEWS=['Derrière','Drone','Dessus','Capot'],HIGH=[['Basse',15],['Moyenne',24],['Haute',38],['Très haute',60]];let vi=0,hi=1,shake=0,told=0;const cp=new THREE.Vector3(),look=new THREE.Vector3();let yaw=0,zoom=24,fresh=true,pitch=0;
const tell=s=>{$('tell').textContent=s;$('tell').classList.add('on');told=1.6};
const nextView=()=>{vi=(vi+1)%4;fresh=true;tell('Vue : '+VIEWS[vi]);$('high').hidden=vi===0||vi===3};
const nextHigh=()=>{if(vi===0||vi===3)return;hi=(hi+1)%4;tell('Hauteur : '+HIGH[hi][0])};
const rescue=()=>{const f=car.out(0,0,1);let z=car.p[2];const e=W.inland(car.p[0],z);if(e<9)z+=(z-W.shore(car.p[0])<W.width(car.p[0])/2?1:-1)*(9-e);car.put(car.p[0],z,Math.atan2(f[0],f[2]));fresh=true;view.ruts.last=null;tell('Voiture replacée')};
$('view').onclick=nextView;$('high').onclick=nextHigh;$('reset').onclick=rescue;let quiet=false;$('snd').onclick=()=>{quiet=!quiet;sound.mute(quiet);$('snd').textContent=quiet?'Son coupé':'Son'};
function camera(dt,p){const f=car.out(0,0,1),sp=Math.hypot(...car.v),k=fresh?1:0,ease=r=>k||1-Math.exp(-r*dt),tall=cam.aspect<1;let fov=58;
  if(vi===0){const back=car.speed<-1.5,vy=sp>4&&!back?Math.atan2(f[0]*.55+car.v[0]/sp*.45,f[2]*.55+car.v[2]/sp*.45):Math.atan2(f[0],f[2]);let d=vy-yaw;while(d>Math.PI)d-=2*Math.PI;while(d<-Math.PI)d+=2*Math.PI;yaw+=d*ease(4.5);
    const L=(tall?8.4:6.7)+sp*.055,H=2.35+sp*.012,x=p[0]-Math.sin(yaw)*L,z=p[2]-Math.cos(yaw)*L;const y=Math.max(p[1]+H,W.height(x,z)+1.0);pitch=k?y:pitch+(y-pitch)*ease(7);cp.set(x,Math.max(pitch,W.height(x,z)+.7),z);look.set(p[0]+Math.sin(yaw)*4,p[1]+.75,p[2]+Math.cos(yaw)*4);fov=(tall?70:56)+Math.min(16,sp*.5);cam.up.set(0,1,0)}
  else if(vi===3){const o=car.out(0,.78,.62),u=car.out(0,.62,12);cp.set(p[0]+o[0],p[1]+o[1],p[2]+o[2]);look.set(p[0]+u[0],p[1]+u[1],p[2]+u[2]);const Y=car.out(0,1,0);cam.up.set(...Y);fov=68}
  else{zoom+=(HIGH[hi][1]*(tall?1.35:1)-zoom)*ease(3);const ax=p[0]+car.v[0]*.45,az=p[2]+car.v[2]*.45;if(k)look.set(ax,p[1],az);else{look.x+=(ax-look.x)*ease(5);look.y+=(p[1]-look.y)*ease(4);look.z+=(az-look.z)*ease(5)}
    if(vi===2){cp.set(look.x,look.y+zoom,look.z);cam.up.set(0,0,-1)}else{let d=Math.atan2(f[0],f[2])-yaw;while(d>Math.PI)d-=2*Math.PI;while(d<-Math.PI)d+=2*Math.PI;yaw+=d*ease(1.6);cp.set(look.x-Math.sin(yaw)*zoom*.62,look.y+zoom*.78,look.z-Math.cos(yaw)*zoom*.62);cam.up.set(0,1,0)}fov=48}
  fresh=false;cam.position.copy(cp);if(shake>.01){const s=shake*shake*.22;cam.position.x+=(Math.random()-.5)*s;cam.position.y+=(Math.random()-.5)*s;shake*=Math.exp(-5*dt)}cam.lookAt(look);if(Math.abs(cam.fov-fov)>.05){cam.fov+=(fov-cam.fov)*ease(4);cam.updateProjectionMatrix()}}
const DT=1/180;let time=20,left=0,frame=0,playing=false,flipped=0;
function tick(dt){read(dt);advance(dt)}
function advance(dt){left=Math.min(left+dt,.07);const v=[...car.v];while(left>=DT){car.step(DT,input,time);things.step(DT,time,car);if(car.crash>2.5){shake=Math.min(1,shake+car.crash*.05);sound.knock(car.crash,false);if(vi===0)buzz(20)}time+=DT;left-=DT}
  const p=[car.p[0]+car.v[0]*left,car.p[1]+car.v[1]*left,car.p[2]+car.v[2]*left];
  if(frame++%8===0)things.around(car.p[0],car.p[2],170);events();for(const b of things.active)if(!b.dead&&(!b.still||b.sway>.01||b.moved)){show(b);b.moved=!b.still}
  view.around(car.p[0],car.p[2],1);birds(dt,time);
  model.root.position.set(...p);model.root.quaternion.set(...car.q);car.wheels.forEach((w,i)=>{const h=model.wheels[i];h.position.set(w.x,.12-w.L-(w.on?(1-w.wet)*.035+w.dig:0),w.z>0?1.44:-1.42);h.userData.w.rotation.y=w.x>0?0:Math.PI;h.rotation.y=w.front?car.steer:0;h.userData.spin.rotation.x=w.a});
  const washed=car.wade>.35;model.dust.value=W.clamp(model.dust.value+(washed?-dt*.4:Math.hypot(...car.v)*dt*.0012),.08,1);model.brake.value=(car.gear>0?input.brake:input.gas)>.1?1:0;
  carBits(bits,car,dt,quality);bits.update(dt,cv.height/(2*Math.tan(cam.fov*Math.PI/360)));camera(dt,p);view.update(time,car,cam);
  const r=vi===0||vi===3?34:Math.max(30,zoom*1.05),s=sun.shadow.camera,fx=vi===0||vi===3?Math.sin(yaw)*r*.55:0,fz=vi===0||vi===3?Math.cos(yaw)*r*.55:0;if(s.right!==r){s.left=s.bottom=-r;s.right=s.top=r;s.near=1;s.far=190;s.updateProjectionMatrix()}
  const g=r*2/1024;sun.target.position.set(Math.round((p[0]+fx)/g)*g,Math.round(p[1]),Math.round((p[2]+fz)/g)*g);sun.position.copy(sun.target.position).addScaledVector(SUN,95);
  sound.update(car,car.gear>0?input.gas:input.brake,time);
  $('kmh').textContent=Math.round(Math.abs(car.speed)*3.6);$('gear').textContent=car.gear<0?'R':car.gear;if(told>0&&(told-=dt)<=0)$('tell').classList.remove('on');
  flipped=car.out(0,1,0)[1]<.35?flipped+dt:0;if(flipped>1.5){rescue();flipped=0}
  if(!game.blind){pick();if(frame%15===1){view.lush=quality;view.thin(car.p[0],car.p[2])}renderer.render(scene,cam)}}
// sharpness follows what the phone can do
let ratio=Math.min(devicePixelRatio||1,2),quality=1,slow=0,seen=0,sum=0;
const size=()=>{renderer.setPixelRatio(ratio);renderer.setSize(innerWidth,innerHeight,false);cam.aspect=innerWidth/innerHeight;cam.updateProjectionMatrix()};addEventListener('resize',()=>{size();fresh=true});size();
function pace(dt){if(dt>.25)return;sum+=dt;if(++seen<45)return;const fps=seen/sum;game.fps=fps;seen=sum=0;if(fps<48&&ratio>.7){if(++slow>1){ratio=Math.max(.7,ratio*.85);if(fps<32)quality=Math.max(.45,quality*.8);if(ratio<1.1&&sun.shadow.mapSize.x>1024){sun.shadow.mapSize.set(1024,1024);sun.shadow.map?.dispose();sun.shadow.map=null}size();slow=0}}else slow=0}
let prev=0;function loop(now){requestAnimationFrame(loop);const dt=Math.min(.1,(now-prev)/1000||.016);if(playing)pace((now-prev)/1000);prev=now;if(!document.hidden&&!window.__fast)tick(dt)}
const x0=30;car.put(x0,W.shore(x0)+14,Math.PI/2);yaw=Math.PI/2;for(let i=0;i<20;i++)things.around(x0,car.p[2],170);for(let g=0;g<6;g++)settle(g,true);
const all=view.around(car.p[0],car.p[2],8);let first=all;(function fill(){const n=view.around(car.p[0],car.p[2],6);$('bar').style.width=55+(1-n/first)*45+'%';if(n>0&&!window.__fast)setTimeout(fill,0);else{while(window.__fast&&view.around(car.p[0],car.p[2],20)>0);$('go').disabled=false;$('go').textContent='Jouer';$('load').hidden=true;requestAnimationFrame(loop)}})();
$('go').onclick=()=>{playing=true;$('start').hidden=true;$('hud').hidden=false;$('high').hidden=true;sound.start();if(matchMedia('(pointer:coarse)').matches){try{document.documentElement.requestFullscreen?.()?.then(()=>screen.orientation?.lock?.('landscape').catch(()=>{})).catch(()=>{})}catch{}}};
// for tests: play some seconds with given controls, without waiting for the screen
const game=window.game={blind:false,THREE,W,view,shoot(p,l,f=45){cam.position.set(...p);cam.up.set(0,1,0);cam.lookAt(...l);cam.fov=f;cam.updateProjectionMatrix();view.dome.position.copy(cam.position);pick();view.thin(car.p[0],car.p[2]);renderer.render(scene,cam)},car,things,model,renderer,scene,cam,input,fps:0,set:(a,b)=>{vi=a;hi=b??hi;fresh=true;$('high').hidden=a===0||a===3},fast:()=>window.__fast,info:()=>renderer.info.render,run(s,o={}){for(let t=0;t<s;t+=1/30){Object.assign(input,{steer:0,gas:0,brake:0,hand:false},typeof o==='function'?o(t):o);advance(1/30)}return{kmh:car.speed*3.6,p:car.p.map(v=>+v.toFixed(1)),broken:things.broken}},level:()=>[ratio,quality]};
