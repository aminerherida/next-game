// Reads the models and pictures made in the workshop (art/*.py) and gives them their surfaces.
import*as THREE from'three';import{SUN}from'./sun.js';
const CLS=['matte','wood','cloth','metal','leaf','paint','lens','red','glass'];
export const pics={};
const bytes=async u=>{const r=await fetch(u);if(!r.ok)throw Error(u+' '+r.status);return r};
function geometry(it,buf){const N=it.groups.reduce((a,g)=>a+g.n,0),I=it.groups.reduce((a,g)=>a+g.i,0),P=new Float32Array(N*3),R=new Int8Array(N*4),C=new Uint8Array(N*4),G=new Float32Array(N*2),K=new Float32Array(N),X=new Uint32Array(I);let n=0,i=0;
  for(const g of it.groups){const p=new Int16Array(buf,g.p,g.n*4),t=new Int16Array(buf,g.t,g.n*2),x=new(g.big?Uint32Array:Uint16Array)(buf,g.x,g.i);R.set(new Int8Array(buf,g.nr,g.n*4),n*4);C.set(new Uint8Array(buf,g.c,g.n*4),n*4);
    for(let k=0;k<g.n;k++){for(let q=0;q<3;q++)P[(n+k)*3+q]=p[k*4+q]*it.scale;G[(n+k)*2]=t[k*2]*it.uv;G[(n+k)*2+1]=t[k*2+1]*it.uv}
    K.fill(CLS.indexOf(g.k),n,n+g.n);for(let k=0;k<g.i;k++)X[i+k]=x[k]+n;n+=g.n;i+=g.i}
  const bone=it.groups[0].b!==undefined,SI=bone&&new Uint8Array(N*4),SW=bone&&new Uint8Array(N*4);if(bone){let k=0;for(const g of it.groups){SI.set(new Uint8Array(buf,g.b,g.n*4),k*4);SW.set(new Uint8Array(buf,g.w,g.n*4),k*4);k+=g.n}}
  const o=new THREE.BufferGeometry(),B=(a,s,z)=>new THREE.BufferAttribute(a,s,z);o.setAttribute('position',B(P,3));o.setAttribute('normal',B(R,4,true));o.setAttribute('tone',B(C,4,true));o.setAttribute('grain',B(G,2));o.setAttribute('cls',B(K,1));o.setIndex(B(N>65535?X:new Uint16Array(X),1));if(bone){o.setAttribute('skinIndex',B(SI,4));o.setAttribute('skinWeight',B(SW,4,true))}o.userData=it;return o}
async function pack(n){const[j,b]=await Promise.all([bytes(`assets/${n}.json`).then(r=>r.json()),bytes(`assets/${n}.bin`).then(r=>r.arrayBuffer())]),o={};for(const k in j.items)o[k]=geometry(j.items[k],b);return o}
const cars={};export const vehicle=id=>cars[id]??=pack(id).catch(e=>{delete cars[id];throw e});
const pic=(n,o={})=>new THREE.TextureLoader().loadAsync(`assets/${n}.webp`).then(t=>{t.wrapS=t.wrapT=THREE.RepeatWrapping;t.anisotropy=8;Object.assign(t,o);pics[n]=t});
export async function load(step){let n=0;const L=[pack('props'),pack('kit-a'),pack('kit-b'),pack('kit-c'),pack('people'),...['sand_ripple','sand_near','foam','puffs','wood'].map(k=>pic(k)),pic('grass',{colorSpace:THREE.SRGBColorSpace,wrapS:THREE.ClampToEdgeWrapping,wrapT:THREE.ClampToEdgeWrapping}),pic('sky',{generateMipmaps:false,minFilter:THREE.LinearFilter,wrapT:THREE.ClampToEdgeWrapping,anisotropy:1})];
  const r=await Promise.all(L.map(p=>p.then(v=>{step(++n/L.length);return v})));return{props:Object.assign({},r[0],r[1],r[2],r[3]),people:r[4]}}
// One surface for everything: colour, hollows and roughness come with the shape; wood, cloth, metal, leaves and paint each answer the light their own way.
export function skin(U={}){const m=new THREE.MeshStandardMaterial({roughness:1,metalness:1,side:THREE.DoubleSide});U.dust??={value:0};U.brake??={value:0};U.paint??={value:new THREE.Color('#fff')};m.userData=U;
  m.onBeforeCompile=s=>{Object.assign(s.uniforms,{tW:{value:pics.wood},tB:{value:pics.sand_near},uDust:U.dust,uBrake:U.brake,uPaint:U.paint,uSun:{value:SUN}});
    s.vertexShader=s.vertexShader.replace('#include <common>','#include <common>\nattribute vec4 tone;attribute vec2 grain;attribute float cls;varying vec4 vT;varying vec2 vG;varying float vC;varying vec3 vL;').replace('#include <begin_vertex>','#include <begin_vertex>\nvT=vec4(tone.rgb*tone.rgb,tone.a);vG=grain;vC=cls;vL=position;');
    s.fragmentShader=s.fragmentShader.replace('#include <common>','#include <common>\nvarying vec4 vT;varying vec2 vG;varying float vC;varying vec3 vL;uniform sampler2D tW,tB;uniform float uDust,uBrake;uniform vec3 uSun,uPaint;float gH,gDu;bool is(float k){return abs(vC-k)<.5;}')
    .replace('#include <color_fragment>',`gH=0.;vec3 tc=vT.rgb;if(is(5.))tc*=uPaint;
      if(is(1.)){float g=texture2D(tW,vG*vec2(.31,.83)).r,f=texture2D(tW,vG*vec2(1.3,5.7)+.37).r;tc*=.82+.62*g+.4*f;gH=(g*.6+f*.4)*.005;}
      else if(is(2.)){vec2 w=vG*vec2(420.);float fade=1.-smoothstep(.3,1.2,length(fwidth(w)));gH=sin(w.x)*sin(w.y)*.0004*fade;tc*=.93+.13*texture2D(tB,vG*.9).b;}
      else if(is(0.)){tc*=.9+.2*texture2D(tB,vL.xz*1.1+vL.y*.7).b;}
      float n1=texture2D(tB,vL.zy*.37+vL.x*.21).b,n2=texture2D(tB,vL.xz*.13).b;gDu=clamp((1.-smoothstep(-.42,.62,vL.y+(n1-.5)*.9+(n2-.5)*.5))*uDust*1.25+uDust*.1,0.,.86);if(is(6.)||is(8.))gDu*=.35;tc=mix(tc,vec3(.60,.38,.18),gDu);
      if(is(6.))tc*=.5;diffuseColor.rgb=tc;`)
    .replace('#include <roughnessmap_fragment>','float roughnessFactor=mix(clamp(vT.a,.04,1.),.95,gDu);')
    .replace('#include <metalnessmap_fragment>','float metalnessFactor=is(3.)?1.-gDu:0.;')
    .replace('#include <normal_fragment_maps>',`if(gH!=0.){vec3 dx=dFdx(-vViewPosition),dy=dFdy(-vViewPosition),r1=cross(dy,normal),r2=cross(normal,dx);float det=dot(dx,r1);normal=normalize(abs(det)*normal-sign(det)*(dFdx(gH)*r1+dFdy(gH)*r2));}`)
    .replace('#include <emissivemap_fragment>',`if(is(7.))totalEmissiveRadiance+=vec3(1.,.03,.015)*(.06+uBrake*1.6);if(is(6.))totalEmissiveRadiance+=vec3(.04);
      if(is(2.)||is(4.)){float th=max(dot(normal,-(viewMatrix*vec4(uSun,0.)).xyz),0.);totalEmissiveRadiance+=diffuseColor.rgb*vec3(1.05,1.,.7)*th*(is(4.)?1.1:.55);}`)};
  return m}
// A vehicle: body, windows, wheels, and a bull bar as wide as its nose. Its skin can be repainted, dented and repaired.
export function carModel(G,bar){const f=G.body.userData.frame,root=new THREE.Group(),body=new THREE.Group(),U={dust:{value:.3},brake:{value:0}},m=skin(U),glass=new THREE.MeshStandardMaterial({color:'#07100f',roughness:.05,metalness:.1,transparent:true,opacity:.55,envMapIntensity:1.6,depthWrite:false});
  const a=new THREE.Mesh(G.body,m),s=new THREE.Mesh(G.shadow,new THREE.MeshBasicMaterial({colorWrite:false,depthWrite:false})),soft=[G.body];a.receiveShadow=true;s.castShadow=true;body.add(a,s);if(G.glass){const g=new THREE.Mesh(G.glass,glass);g.renderOrder=3;body.add(g);soft.push(G.glass)}
  const front=new THREE.Mesh(bar,m);front.scale.set(f.x*1.02/.95,Math.max(.9,f.x),1);front.position.set(0,f.low+.42*Math.max(.9,f.x),f.nose+.03);front.castShadow=true;front.visible=false;body.add(front);root.add(body);
  const wheels=G.wheel?[0,1,2,3].map(i=>{const hub=new THREE.Group(),sp=new THREE.Group(),w=new THREE.Mesh(i>1&&G.rear||G.wheel,m);w.scale.setScalar(.985);w.castShadow=w.receiveShadow=true;sp.add(w);hub.add(sp);root.add(hub);hub.userData={spin:sp,w};return hub}):[];
  const whole=soft.map(g=>g.attributes.position.array.slice());let dents=0;
  // pushes the metal in around the point that was hit (point and direction in the car's own axes)
  const dent=(p,d,deep,wide)=>{if(dents>70)return;dents++;soft.forEach((g,k)=>{const P=g.attributes.position,A=P.array,O=whole[k];for(let i=0;i<A.length;i+=3){const x=O[i]-p[0],y=O[i+1]-p[1],z=O[i+2]-p[2],q=x*x+y*y+z*z;if(q>wide*wide)continue;const e=1-q/(wide*wide),j=.75+.5*Math.sin(O[i]*23+O[i+1]*31+p[1]*9)*Math.sin(O[i+2]*19+p[0]*7),w=e*e*deep*j;
      A[i]+=d[0]*w;A[i+1]+=d[1]*w-w*.18;A[i+2]+=d[2]*w;const l=Math.hypot(A[i]-O[i],A[i+1]-O[i+1],A[i+2]-O[i+2]),m=.34;if(l>m)for(let c=0;c<3;c++)A[i+c]=O[i+c]+(A[i+c]-O[i+c])*m/l}P.needsUpdate=true})};
  const mend=()=>{if(dents)soft.forEach((g,k)=>{g.attributes.position.array.set(whole[k]);g.attributes.position.needsUpdate=true});dents=0};mend();
  return{root,body,wheels,front,frame:f,dent,mend,dust:U.dust,brake:U.brake,paint:U.paint}}
