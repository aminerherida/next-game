// Dust, flying sand, spray, and sound made from nothing (no sound files).
import*as THREE from'three';import*as W from'./world.js';
export class Bits{
  constructor(scene,max){this.max=max;this.i=0;this.b=[...Array(max)].map(()=>({life:0}));const g=this.g=new THREE.BufferGeometry();this.p=new Float32Array(max*3);this.c=new Float32Array(max*4);this.s=new Float32Array(max*2);g.setAttribute('position',new THREE.BufferAttribute(this.p,3));g.setAttribute('col',new THREE.BufferAttribute(this.c,4));g.setAttribute('siz',new THREE.BufferAttribute(this.s,2));
    this.u={k:{value:600}};const m=new THREE.ShaderMaterial({transparent:true,depthWrite:false,uniforms:this.u,vertexShader:'attribute vec4 col;attribute vec2 siz;uniform float k;varying vec4 c;varying float q;void main(){c=col;q=siz.y;vec4 v=modelViewMatrix*vec4(position,1.);gl_Position=projectionMatrix*v;gl_PointSize=min(siz.x*k/max(.1,-v.z),q<0.?k*.012:k*.7);c.a*=smoothstep(.8,3.5,-v.z);}',
      fragmentShader:`varying vec4 c;varying float q;void main(){vec2 p=gl_PointCoord-.5;float r=length(p)*2.;float a=atan(p.y,p.x);float e=1.-smoothstep(.15,1.,r);e*=.72+.28*sin(p.x*9.+q)*sin(p.y*8.+q*2.);if(q<0.)e=1.-smoothstep(.6,1.,r);gl_FragColor=vec4(c.rgb*(1.+.12*(-p.y)),c.a*e);
      #include <tonemapping_fragment>
      #include <colorspace_fragment>
      }`});this.o=new THREE.Points(g,m);this.o.frustumCulled=false;this.o.renderOrder=5;scene.add(this.o)}
  add(p,v,o){const b=this.b[this.i];this.i=(this.i+1)%this.max;Object.assign(b,{p:[...p],v:[...v],life:o.life,all:o.life,size:o.size,grow:o.grow||0,col:o.col,a:o.a,g:o.g||0,drag:o.drag||0,seed:o.hard?-1:Math.random()*20+.1})}
  update(dt,h){this.u.k.value=h;for(let i=0;i<this.max;i++){const b=this.b[i];if(b.life<=0){this.c[i*4+3]=0;this.s[i*2]=0;continue}b.life-=dt;const k=1-Math.min(1,b.drag*dt);b.v[1]-=b.g*dt;for(let q=0;q<3;q++){b.v[q]*=k;b.p[q]+=b.v[q]*dt}b.size+=b.grow*dt;const f=Math.max(0,b.life/b.all);if(b.g>5&&b.p[1]<W.height(b.p[0],b.p[2])-.05)b.life=0;
      this.p.set(b.p,i*3);this.c.set([...b.col,b.a*Math.min(1,f*1.6)*Math.min(1,(1-f)*9+.15)],i*4);this.s[i*2]=b.size;this.s[i*2+1]=b.seed}
    for(const k in this.g.attributes)this.g.attributes[k].needsUpdate=true}
}
const SAND=[.78,.56,.31],DARK=[.5,.3,.14],FOAM=[.93,.97,.98],r=()=>Math.random()-.5;
export function carBits(bits,car,dt,rate){for(const w of car.wheels){if(!w.on)continue;const v=car.v,sp=Math.hypot(v[0],v[2]),work=w.slip*.7+w.side*.9+sp*.16,c=w.c,Z=car.out(0,0,1),dir=w.w>=0?-1:1,f=Math.min(1,w.slip/8);
    if(w.deep>.05){let n=Math.min(sp*w.deep*1.8,16)*dt*60*.6*rate;for(;Math.random()<n;n--){const X=car.out(w.x>0?1:-1,0,0),u=1+Math.random()*2.6;bits.add([c[0]+r()*.5,c[1]+w.deep,c[2]+r()*.5],[v[0]*.45+X[0]*u*sp*.13+r()*2,1.2+Math.random()*sp*.26,v[2]*.45+X[2]*u*sp*.13+r()*2],{life:.55+Math.random()*.5,size:.07+Math.random()*.3,grow:.8,col:FOAM,a:.7,g:9.8,drag:.7})}continue}
    const dry=1-w.wet;let n=Math.max(0,work-1.2)*dry*dt*7*rate;for(;Math.random()<n;n--)bits.add([c[0]+r()*.35,c[1]+.1,c[2]+r()*.35],[v[0]*.22+Z[0]*dir*f*3+r()*1.3,.5+Math.random()*1.3,v[2]*.22+Z[2]*dir*f*3+r()*1.3],{life:1.1+Math.random()*1.5,size:.55,grow:2.1+sp*.03,col:SAND,a:.3+.14*f,g:-.12,drag:1.1});
    n=Math.max(0,w.slip+w.side*.8-1.6)*dt*7*rate;for(;Math.random()<n;n--)bits.add([c[0]+r()*.25,c[1]+.06,c[2]+r()*.25],[v[0]*.4+Z[0]*dir*(1+w.slip*.32)+r()*2.2,1+Math.random()*2.6,v[2]*.4+Z[2]*dir*(1+w.slip*.32)+r()*2.2],{life:.9,size:.035+Math.random()*.06,col:w.wet>.5?DARK:SAND,a:.95,g:9.8,hard:1})}}
export function burst(bits,p,sp,wood){const n=Math.min(26,6+sp);for(let i=0;i<n;i++){bits.add([p[0]+r(),p[1]+r()*.6,p[2]+r()],[r()*sp*.5,Math.random()*sp*.28+1,r()*sp*.5],{life:1,size:.04+Math.random()*.07,col:wood?[.45,.32,.19]:SAND,a:1,g:9.8,hard:1});if(i%3==0)bits.add(p,[r()*4,1,r()*4],{life:1.3,size:.8,grow:2,col:SAND,a:.25,drag:1})}}
export class Sound{
  start(){if(this.x)return this.x.resume();const A=window.AudioContext||window.webkitAudioContext;if(!A)return;const x=this.x=new A(),out=this.out=x.createGain();out.gain.value=.55;const cp=x.createDynamicsCompressor();out.connect(cp).connect(x.destination);
    const nb=this.nb=x.createBuffer(1,x.sampleRate*3,x.sampleRate),d=nb.getChannelData(0);for(let i=0;i<d.length;i++)d[i]=Math.random()*2-1;
    const noise=(type,f,q)=>{const s=x.createBufferSource();s.buffer=nb;s.loop=true;const b=x.createBiquadFilter();b.type=type;b.frequency.value=f;b.Q.value=q;const g=x.createGain();g.gain.value=0;s.connect(b).connect(g).connect(out);s.start();return{f:b.frequency,g:g.gain}};
    this.surf=noise('lowpass',650,.3);this.roll=noise('bandpass',420,.6);this.splash=noise('highpass',1500,.3);this.wind=noise('bandpass',900,.4);
    const lp=x.createBiquadFilter();lp.type='lowpass';lp.frequency.value=500;const ws=x.createWaveShaper(),c=new Float32Array(257);for(let i=0;i<257;i++)c[i]=Math.tanh((i/128-1)*2.4);ws.curve=c;const g=x.createGain();g.gain.value=0;ws.connect(lp).connect(g).connect(out);
    this.osc=[[1,'sawtooth',.4],[.5,'square',.35],[2.01,'sawtooth',.14]].map(([k,ty,v])=>{const o=x.createOscillator();o.type=ty;const a=x.createGain();a.gain.value=v;o.connect(a).connect(ws);o.start();return[o,k]});this.lp=lp.frequency;this.eng=g.gain}
  update(car,gas,t){const x=this.x;if(!x)return;const n=x.currentTime,to=(p,v)=>p.setTargetAtTime(v,n,.05),sp=Math.hypot(...car.v),on=car.wheels.filter(w=>w.on),slip=on.reduce((a,w)=>a+w.slip+w.side,0)/4,dry=on.filter(w=>w.deep<.05).length/4,wet=on.filter(w=>w.deep>=.05).length/4;
    for(const[o,k]of this.osc)to(o.frequency,car.rpm/60*2*k);to(this.lp,260+car.rpm*.16+gas*700);to(this.eng,.1+gas*.13);to(this.roll.g,dry*Math.min(.5,sp*.011+slip*.035));to(this.roll.f,260+sp*22);to(this.splash.g,wet*Math.min(.4,sp*.03));to(this.wind.g,Math.min(.14,sp*sp*.00016));
    const e=Math.max(0,W.inland(car.p[0],car.p[2]));to(this.surf.g,(.2+.13*Math.sin(t*.55)+.05*Math.sin(t*1.3))*Math.exp(-e/70))}
  knock(sp,wood){const x=this.x;if(!x||sp<1)return;if(this.last>x.currentTime-.05)return;this.last=x.currentTime;const s=x.createBufferSource();s.buffer=this.nb;const b=x.createBiquadFilter();b.type='lowpass';b.frequency.value=wood?1500:420;const g=x.createGain(),n=x.currentTime,v=Math.min(.9,.12+sp*.035);g.gain.setValueAtTime(v,n);g.gain.exponentialRampToValueAtTime(.001,n+(wood?.28:.4));s.connect(b).connect(g).connect(this.out);s.start(n,Math.random()*2,.5)}
  mute(m){if(this.out)this.out.gain.value=m?0:.55}
}
