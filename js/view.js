// What the beach looks like: sky, sand with real ruts, two seas, grass.
import*as THREE from'three';import*as W from'./world.js';import{SUN,HAZE}from'./sun.js';import{pics}from'./assets.js';
const field=(x,z,e)=>e<12?0:W.smooth(.54,.7,W.noise(x/15,z/11)+W.smooth(13,45,e)*.09)*W.smooth(12,17,e);
const COAST=`
float shore(float x){return 22.*sin(x*.0061)+10.*sin(x*.0173+1.3);}
float wide(float x){return 190.+35.*sin(x*.0043+2.);}
float inland(vec2 p){float d=p.y-shore(p.x);return min(d,wide(p.x)-d);}
float side(vec2 p){float d=p.y-shore(p.x);return d<wide(p.x)-d?0.:2.;}
float bed(float e){return e>0.?1.9*(1.-exp(-e*.0263)):-3.5*(1.-exp(e*.0143));}
float phase(vec2 p,float s,float q,float t){return s*.2+t*1.1+1.6*sin(p.x*.021+q)+.8*sin(p.x*.047+1.);}
float level(vec2 p,float t){float q=side(p),s=-inland(p);float y=.17*sin(t*.55+p.x*.012+q)+.06*sin(t*.9+p.x*.05);
 if(s>4.){float a=.75*smoothstep(4.,22.,s)*(1.-.6*smoothstep(50.,110.,s));y+=a*pow(.5+.5*sin(phase(p,s,q,t)),4.);}return y;}`;
// one repeating picture: r fine grain, g wind ripples, b soft patches, a foam lace
function noiseTexture(){const n=512,d=new Uint8Array(n*n*4),m=(a,b)=>((a%b)+b)%b;
  const tile=(x,y,p,s)=>{const i=Math.floor(x),j=Math.floor(y);let u=x-i,v=y-j;u=u*u*(3-2*u);v=v*v*(3-2*v);const h=(a,b)=>W.hash(m(a,p)+s,m(b,p)+s*3);return W.mix(W.mix(h(i,j),h(i+1,j),u),W.mix(h(i,j+1),h(i+1,j+1),u),v)};
  const C=11,pts=[];for(let j=0;j<C;j++)for(let i=0;i<C;i++)pts.push([W.hash(i,j+77),W.hash(i+55,j)]);
  for(let y=0;y<n;y++)for(let x=0;x<n;x++){const u=x/n,v=y/n,k=(y*n+x)*4;
    d[k]=W.hash(x,y+9)*150+tile(u*128,v*128,128,3)*105;
    const w=tile(u*6,v*6,6,5)*1.6+tile(u*14,v*14,14,6)*.5;d[k+1]=(.5+.5*Math.sin((v*22+w)*6.2832))*(.45+.55*tile(u*8,v*8,8,8))*255;
    d[k+2]=(tile(u*4,v*4,4,1)*.5+tile(u*9,v*9,9,2)*.3+tile(u*24,v*24,24,4)*.2)*255;
    const wx=u*C+(tile(u*20,v*20,20,11)-.5)*.5,wy=v*C+(tile(u*20,v*20,20,12)-.5)*.5,ci=Math.floor(wx),cj=Math.floor(wy);let a=9,b=9;for(let j=-1;j<2;j++)for(let i=-1;i<2;i++){const q=pts[m(cj+j,C)*C+m(ci+i,C)],D=Math.hypot(ci+i+q[0]-wx,cj+j+q[1]-wy);if(D<a){b=a;a=D}else if(D<b)b=D}
    d[k+3]=(1-W.smooth(0,.34,b-a))*255}
  const t=new THREE.DataTexture(d,n,n);t.wrapS=t.wrapT=THREE.RepeatWrapping;t.magFilter=THREE.LinearFilter;t.minFilter=THREE.LinearMipmapLinearFilter;t.generateMipmaps=true;t.anisotropy=4;t.needsUpdate=true;return t}
// Tyre marks, kept in a picture that wraps around the car: depth in red, pushed-up edge in green.
export const RUT=96;
class Ruts{
  constructor(r,size){this.r=r;this.map=new THREE.WebGLRenderTarget(size,size,{depthBuffer:false,wrapS:THREE.RepeatWrapping,wrapT:THREE.RepeatWrapping,magFilter:THREE.LinearFilter,minFilter:THREE.LinearFilter});
    this.cam=new THREE.OrthographicCamera(0,RUT,RUT,0,-1,1);this.scene=new THREE.Scene();this.max=160;this.pos=new Float32Array(this.max*12);this.uv=new Float32Array(this.max*16);const ix=[];for(let i=0;i<this.max;i++)ix.push(i*4,i*4+1,i*4+2,i*4+1,i*4+3,i*4+2);
    const g=this.g=new THREE.BufferGeometry();g.setAttribute('position',new THREE.BufferAttribute(this.pos,3));g.setAttribute('k',new THREE.BufferAttribute(this.uv,4));g.setIndex(ix);
    const mat=(o)=>new THREE.ShaderMaterial({depthTest:false,depthWrite:false,side:THREE.DoubleSide,transparent:true,...o});
    this.pen=mat({vertexShader:'attribute vec4 k;varying vec4 v;void main(){v=k;gl_Position=projectionMatrix*vec4(position,1.);}',fragmentShader:`varying vec4 v;void main(){float a=abs(v.x);float r=(1.-smoothstep(.5,.66,a))*v.z;float tread=.72+.28*step(.35,fract(v.y*5.+abs(v.x)*.8));float b=smoothstep(.55,.72,a)*(1.-smoothstep(.75,1.,a))*v.z;gl_FragColor=vec4(r*mix(tread,1.,v.w),b,0.,1.);}`,blending:THREE.CustomBlending,blendEquation:THREE.MaxEquation,blendSrc:THREE.OneFactor,blendDst:THREE.OneFactor});
    this.rub=mat({vertexShader:'void main(){gl_Position=projectionMatrix*vec4(position,1.);}',fragmentShader:'void main(){gl_FragColor=vec4(0.);}',blending:THREE.NoBlending});
    this.mesh=new THREE.Mesh(g,this.pen);this.mesh.frustumCulled=false;this.scene.add(this.mesh);this.n=0;this.last=null;this.cell=null}
  quad(p,k){if(this.n>=this.max)return;this.pos.set(p,this.n*12);this.uv.set(k,this.n*16);this.n++}
  draw(mat){if(!this.n)return;this.g.setDrawRange(0,this.n*6);this.g.attributes.position.needsUpdate=this.g.attributes.k.needsUpdate=true;this.mesh.material=mat;const r=this.r,o=r.getRenderTarget(),a=r.autoClear;r.autoClear=false;r.setRenderTarget(this.map);r.render(this.scene,this.cam);r.setRenderTarget(o);r.autoClear=a;this.n=0}
  wipe(){const r=this.r,o=r.getRenderTarget();r.setRenderTarget(this.map);r.setClearColor(0,0);r.clear();r.setRenderTarget(o);this.last=null}
  update(car){const S=6,cx=Math.floor(car.p[0]/S),cz=Math.floor(car.p[2]/S),half=RUT/S/2;
    if(!this.cell||Math.abs(cx-this.cell[0])>6||Math.abs(cz-this.cell[1])>6)this.wipe();
    else{const m=v=>((v%(RUT/S))+RUT/S)%(RUT/S)*S,z4=new Array(16).fill(0),bar=(c,ax)=>{const a=m(c),b=a+S;this.quad(ax?[0,a,0,RUT,a,0,0,b,0,RUT,b,0]:[a,0,0,b,0,0,a,RUT,0,b,RUT,0],z4)};
      for(let c=this.cell[0];c<cx;c++)bar(c+half,0);for(let c=this.cell[0];c>cx;c--)bar(c-half-1,0);for(let c=this.cell[1];c<cz;c++)bar(c+half,1);for(let c=this.cell[1];c>cz;c--)bar(c-half-1,1);this.draw(this.rub)}
    this.cell=[cx,cz];const now=car.wheels.map(w=>({x:w.c[0],z:w.c[2],on:w.on&&w.deep<.08,w}));
    if(this.last)now.forEach((a,i)=>{const b=this.last[i],dx=a.x-b.x,dz=a.z-b.z,l=Math.hypot(dx,dz);if(!a.on||!b.on||l>4){return}if(l<.06){now[i]=b;return}
      const nx=dz/l,nz=-dx/l,sl=Math.min(1,(a.w.slip+a.w.side)/5),h=.26+a.w.side*.02,deep=W.mix(.95,.6,a.w.wet)*(.62+.38*sl),d0=b.d||0,d1=d0+l;a.d=d1%100;const ex=dx/l*.05,ez=dz/l*.05;
      const ox=Math.floor(a.x/RUT)*RUT,oz=Math.floor(a.z/RUT)*RUT;for(const sx of[-RUT,0,RUT])for(const sz of[-RUT,0,RUT]){const x0=b.x-ox+sx-ex,z0=b.z-oz+sz-ez,x1=a.x-ox+sx+ex,z1=a.z-oz+sz+ez;if(Math.max(x0,x1)<-1||Math.min(x0,x1)>RUT+1||Math.max(z0,z1)<-1||Math.min(z0,z1)>RUT+1)continue;
        this.quad([x0-nx*h,z0-nz*h,0,x0+nx*h,z0+nz*h,0,x1-nx*h,z1-nz*h,0,x1+nx*h,z1+nz*h,0],[-1,d0,deep,sl,1,d0,deep,sl,-1,d1,deep,sl,1,d1,deep,sl])}});
    this.draw(this.pen);this.last=now}
}
export class View{
  constructor(renderer,scene){this.r=renderer;this.scene=scene;this.t={value:0};this.car={value:new THREE.Vector3()};this.fwd={value:new THREE.Vector2(0,1)};this.noise={value:noiseTexture()};this.ruts=new Ruts(renderer,2048);this.rut={value:this.ruts.map.texture};
    scene.fog=new THREE.FogExp2(HAZE,.0021);this.sky();this.sand();this.sea();this.grass();this.tiles=new Map();this.lush=1}
  sky(){const m=new THREE.ShaderMaterial({side:THREE.BackSide,depthWrite:false,depthTest:false,fog:false,uniforms:{sun:{value:SUN},haze:{value:HAZE},sky:{value:pics.sky},env:{value:0}},vertexShader:'varying vec3 d;void main(){d=position;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}',
      fragmentShader:`varying vec3 d;uniform vec3 sun,haze;uniform sampler2D sky;uniform float env;void main(){vec3 v=normalize(d);float h=max(v.y,0.),up=asin(clamp(v.y,0.,1.))*57.2958;
      vec2 q=vec2(atan(v.z,v.x)*.1591549+.5+.4797,1.-(90.-up)/180.*2048./1040.);vec3 c=texture2D(sky,q).rgb;c=c*c*4.44;c=mix(c,vec3(dot(c,vec3(.3,.5,.2))),-.12)*vec3(1.32,1.34,1.3);
      c=mix(haze,c,smoothstep(-.01,.16,h));float s=max(dot(v,sun),0.);c+=vec3(1.,.85,.62)*(pow(s,10.)*.12+(env>.5?0.:pow(s,1400.)*9.));if(env>.5&&v.y<0.)c=mix(haze,vec3(.60,.37,.17)*1.15,smoothstep(0.,-.12,v.y));gl_FragColor=vec4(c,1.);
      #include <tonemapping_fragment>
      #include <colorspace_fragment>
      }`});
    this.dome=new THREE.Mesh(new THREE.SphereGeometry(900,32,20),m);this.dome.frustumCulled=false;this.dome.renderOrder=-10;
    const s=new THREE.Scene();s.add(this.dome);m.uniforms.env.value=1;const tm=this.r.toneMapping;const p=new THREE.PMREMGenerator(this.r);this.scene.environment=p.fromScene(s,0,.1,2000).texture;this.scene.environmentIntensity=.8;m.uniforms.env.value=0;this.r.toneMapping=tm;this.scene.add(this.dome)}
  sand(){const m=this.ground=new THREE.MeshStandardMaterial({color:0xffffff,roughness:1});m.onBeforeCompile=s=>{Object.assign(s.uniforms,{tN:this.noise,tR:this.rut,uCar:this.car,uFwd:this.fwd,uT:this.t,tS:{value:pics.sand_ripple},tG:{value:pics.sand_near}});
      s.vertexShader=s.vertexShader.replace('#include <common>','#include <common>\nattribute float den;varying float vD;varying vec3 vW;').replace('#include <begin_vertex>','#include <begin_vertex>\nvW=(modelMatrix*vec4(position,1.)).xyz;vD=den;');
      s.fragmentShader=s.fragmentShader.replace('#include <common>',`#include <common>\nvarying vec3 vW;varying float vD;uniform sampler2D tN,tR,tS,tG;uniform vec3 uCar;uniform vec2 uFwd;vec3 gS,gO,gG,gF;uniform float uT;${COAST}
        float gSoak,gKeep;vec2 rutAt(vec2 p){return texture2D(tR,p/${RUT}.).rg;}float rutH(vec2 p){vec2 r=rutAt(p);return r.g*.055-r.r*.085;}`)
      .replace('#include <map_fragment>',`vec2 p=vW.xz;float nb=texture2D(tN,p/61.).b,nm=texture2D(tN,p/13.).b,gr=texture2D(tN,p/1.9).r,gr2=texture2D(tN,p/.47).r;
        gS=texture2D(tS,p/19.).rgb;{vec2 k=mat2(.8,.6,-.6,.8)*p;gO=texture2D(tS,k/71.).rgb;}gG=texture2D(tG,p/2.3).rgb;gF=texture2D(tG,(mat2(.6,.8,-.8,.6)*p)/.61).rgb;
        float e=inland(p);float swash=.17*sin(uT*.55+p.x*.012+side(p))+.06*sin(uT*.9+p.x*.05);
        float damp=1.-smoothstep(.2,.62,vW.y+(nb-.5)*.5);gSoak=1.-smoothstep(.02,.16,vW.y-max(swash,.02)+(nm-.5)*.08);
        vec3 dry=mix(vec3(.64,.37,.15),vec3(.78,.51,.245),smoothstep(.25,.75,nb*.6+nm*.4));dry=mix(dry,vec3(.84,.57,.28),smoothstep(1.8,6.,vW.y)*.5);
        vec3 c=mix(dry,vec3(.47,.19,.052),damp*.88);c=mix(c,vec3(.27,.13,.05),gSoak*.8);c*=.93+.09*gr+.05*gr2;c*=1.+(gS.b-.5)*.5*(1.-damp)+(gO.b-.5)*.6+(gG.b-.5)*.32;c=mix(c,c*vec3(.70,.66,.60)+vec3(.015,.012,0.),vD*(.55+.45*smoothstep(.35,.65,nm)));
        {vec2 d=p-uCar.xz,l=abs(vec2(dot(d,vec2(uFwd.y,-uFwd.x)),dot(d,uFwd)));float o=1.-smoothstep(0.,.75,length(max(l-vec2(.62,1.95),0.)));c*=1.-.55*o*(1.-smoothstep(.9,1.8,uCar.y-vW.y));}
        vec2 far=abs(p-uCar.xz);gKeep=(1.-smoothstep(${RUT/2-9}.,${RUT/2-6}.,max(far.x,far.y)))*(1.-gSoak*.85);vec2 ru=rutAt(p)*gKeep;c*=1.-ru.r*mix(.34,.42,damp);c*=1.+ru.g*.16;
        diffuseColor.rgb=c;`)
      .replace('#include <roughnessmap_fragment>','float roughnessFactor=mix(mix(.96,.7,damp),.2,gSoak);')
      .replace('#include <normal_fragment_maps>',`{float k=.055;vec2 g=vec2(rutH(p+vec2(k,0.))-rutH(p-vec2(k,0.)),rutH(p+vec2(0.,k))-rutH(p-vec2(0.,k)))/(2.*k)*gKeep*1.5;
        float q=1./512.;vec2 u=p/9.;float ri=(1.-damp)*.07*(1.-ru.r),fl=(1.-gSoak)*(1.-ru.r*.7);g+=vec2(texture2D(tN,u+vec2(q,0.)).g-texture2D(tN,u-vec2(q,0.)).g,texture2D(tN,u+vec2(0.,q)).g-texture2D(tN,u-vec2(0.,q)).g)*ri;
        vec2 f=p/2.3;g+=vec2(texture2D(tN,f+vec2(q,0.)).r-texture2D(tN,f).r,texture2D(tN,f+vec2(0.,q)).r-texture2D(tN,f).r)*.22*(1.-gSoak);
        vec2 oo=mat2(.8,-.6,.6,.8)*(gO.rg-.5),ff=mat2(.6,-.8,.8,.6)*(gF.rg-.5);g-=((gS.rg-.5)*1.15*(1.-damp*.8)+oo*.5+(gG.rg-.5)*.62+ff*.4)*fl;
        normal=normalize(normal-(viewMatrix*vec4(g.x,0.,g.y,0.)).xyz);}`)}}
  sea(){const n=150,g=new THREE.PlaneGeometry(2,2,n,n);g.rotateX(-Math.PI/2);const a=g.attributes.position;for(let i=0;i<a.count;i++){const f=v=>Math.sign(v)*(Math.abs(v)*70+Math.pow(Math.abs(v),4)*900);a.setXYZ(i,f(a.getX(i)),0,f(a.getZ(i)))}
    const m=new THREE.ShaderMaterial({transparent:true,depthWrite:false,uniforms:{t:this.t,tN:this.noise,tF:{value:pics.foam},tG:{value:pics.sand_near},sun:{value:SUN},haze:{value:HAZE},car:this.car,wake:this.wake={value:0}},
      vertexShader:`uniform float t;varying vec3 w;varying vec2 sl;${COAST}void main(){vec4 q=modelMatrix*vec4(position,1.);float y=level(q.xz,t);sl=vec2(level(q.xz+vec2(1.,0.),t)-y,level(q.xz+vec2(0.,1.),t)-y);q.y=y;w=q.xyz;gl_Position=projectionMatrix*viewMatrix*q;}`,
      fragmentShader:`uniform float t,wake;uniform sampler2D tN,tF,tG;uniform vec3 sun,haze,car;varying vec3 w;varying vec2 sl;${COAST}
      void main(){vec2 p=w.xz;float e=inland(p),s=-e,q=side(p),deep=w.y-bed(e);if(deep<.0)discard;float dist=length(cameraPosition-w);
        float nb=texture2D(tN,p/47.+t*.004).b,n2=texture2D(tN,p/19.-t*.007).b;
        vec2 r=((texture2D(tG,p/6.+t*vec2(.012,.03)).rg-.5)*.34+(texture2D(tG,p.yx/15.-t*vec2(.011,.008)).rg-.5)*.42+(texture2D(tG,p/2.1-t*vec2(.05,.03)).rg-.5)*.2*(1.-smoothstep(10.,45.,dist)))/(1.+dist*.01);
        vec3 n=normalize(vec3(-sl.x*1.2-r.x,1.,-sl.y*1.2-r.y)),v=normalize(cameraPosition-w);
        vec3 c=mix(vec3(.42,.62,.46),vec3(.075,.47,.43),smoothstep(.1,1.1,deep));c=mix(c,vec3(.012,.25,.32),smoothstep(1.,3.1,deep+nb*.8-.4));c*=.72+.42*max(dot(n,sun),0.);
        float fr=.03+.75*pow(1.-max(dot(n,v),0.),5.);vec3 rf=reflect(-v,n);c=mix(c,mix(haze,vec3(.2,.45,.75),pow(max(rf.y,0.),.6)),fr);
        float gl=pow(max(dot(rf,sun),0.),240.)*1.5*(1.-smoothstep(120.,400.,dist)*.6);
        float ph=phase(p,s,q,t),cr=.5+.5*sin(ph);vec2 wv=vec2(n2-.5,nb-.5)*2.6;
        float F1=texture2D(tF,(p+wv)/11.+vec2(0.,t*.008)).r,F2=texture2D(tF,(p.yx-wv)/4.3-vec2(t*.011,0.)).r,F3=texture2D(tF,(p+wv.yx)/1.7).r,F=F1*.42+F2*.36+F3*.22,big=texture2D(tF,p/63.+t*.002).g;
        float zone=smoothstep(5.,14.,s)*(1.-smoothstep(38.,62.,s+nb*22.));
        float lead=smoothstep(.78,.97,cr+(n2-.5)*.34)*zone,back=smoothstep(-.1,1.,cos(ph))*smoothstep(.1,.75,cr)*zone,run=1.-smoothstep(.05,.34+.3*nb,deep);
        float amt=max(max(lead*1.45,back*.72),max(run*1.0,(1.-smoothstep(4.,20.,s))*.3))*(.72+.56*big);amt=max(amt,wake*(1.-smoothstep(1.4,4.8,length(p-car.xz)))*.95);amt=clamp(amt,0.,1.1);
        float th=.80-amt*.66,foam=smoothstep(th,th+.2,F)*smoothstep(.02,.16,amt);foam=max(foam,(1.-smoothstep(.0,.03,deep))*smoothstep(.3,.62,F1*.5+big*.5)*.6);
        vec3 fc=vec3(.93,.96,.97)*(.62+.2*F+.3*max(dot(normalize(n+vec3(0.,.4,0.)),sun),0.));
        c=mix(c+gl*vec3(1.,.9,.7),fc,foam);float a=max(1.-exp(-deep*2.3),max(foam,fr));a=mix(a,1.,smoothstep(1.5,3.,deep))*smoothstep(0.,.018,deep);
        float f=1.-exp(-pow(dist*.0021,2.));c=mix(c,haze,f);gl_FragColor=vec4(c,a);
        #include <tonemapping_fragment>
        #include <colorspace_fragment>
      }`});this.water=new THREE.Mesh(g,m);this.water.frustumCulled=false;this.water.renderOrder=2;this.scene.add(this.water)}
  grass(){const P=[],U=[],N=[],I=[];for(let i=0;i<5;i++){const a=i*2.5,c=Math.cos(a),n=Math.sin(a),l=.1+.42*(i%3)/2,h=.86-.16*(i%3),w=.5;for(const[u,v]of[[-1,0],[1,0],[-1,1],[1,1]]){const f=v*l;P.push(-n*u*w+c*(f+.04),v*h,c*u*w+n*(f+.04));U.push(u*.5+.5,v);N.push(c*.35,1,n*.35)}const k=i*4;I.push(k,k+1,k+2,k+1,k+3,k+2)}
    const g=this.tuft=new THREE.BufferGeometry();g.setAttribute('position',new THREE.Float32BufferAttribute(P,3));g.setAttribute('uv',new THREE.Float32BufferAttribute(U,2));g.setAttribute('normal',new THREE.Float32BufferAttribute(N,3));g.setIndex(I);
    const m=this.hay=new THREE.MeshLambertMaterial({map:pics.grass,alphaTest:.33,side:THREE.DoubleSide});m.onBeforeCompile=s=>{Object.assign(s.uniforms,{tR:this.rut,uCar:this.car,uT:this.t});
      s.fragmentShader=s.fragmentShader.replace('#include <map_fragment>','#include <map_fragment>\n{vec2 q=fwidth(vMapUv)*512.;diffuseColor.a*=1.+.2*clamp(log2(max(max(q.x,q.y),1.)),0.,4.);}').replace('#include <normal_fragment_begin>','vec3 normal=normalize(vNormal);vec3 nonPerturbedNormal=normal;');
      s.vertexShader=s.vertexShader.replace('#include <common>','#include <common>\nuniform sampler2D tR;uniform vec3 uCar;uniform float uT;').replace('#include <begin_vertex>',`#include <begin_vertex>
        {vec3 o=instanceMatrix[3].xyz;float k=position.y*position.y*1.6;vec2 b=vec2(sin(uT*1.9+o.x*.35+o.z*.2)*.07+.09,cos(uT*1.4+o.z*.4)*.05)*k;vec2 d=o.xz-uCar.xz;float l=length(d);b+=d/max(l,.1)*(1.-smoothstep(.9,2.1,l))*k*1.5;
        float fl=texture2D(tR,o.xz/${RUT}.).r*step(max(abs(d.x),abs(d.y)),${RUT/2-6}.);transformed.y*=1.-.72*fl;mat3 im=mat3(instanceMatrix);transformed+=transpose(im)*vec3(b.x,0.,b.y)/dot(im[0],im[0]);}`)}}
  tile(cx,cz,far){const S=48,n=far?12:32,q=S/n,x0=cx*S,z0=cz*S,H=new Float32Array((n+3)**2),P=[],N=[],I=[];let i=0;for(let z=-1;z<=n+1;z++)for(let x=-1;x<=n+1;x++)H[i++]=W.height(x0+x*q,z0+z*q);
    const D=[];const at=(x,z)=>H[(z+1)*(n+3)+x+1];for(let z=0;z<=n;z++)for(let x=0;x<=n;x++){P.push(x*q,at(x,z),z*q);D.push(field(x0+x*q,z0+z*q,W.inland(x0+x*q,z0+z*q)));const a=at(x-1,z)-at(x+1,z),b=at(x,z-1)-at(x,z+1),l=1/Math.hypot(a,b,2*q);N.push(a*l,2*q*l,b*l)}
    for(let z=0;z<n;z++)for(let x=0;x<n;x++){const a=z*(n+1)+x,b=a+n+1;I.push(a,b,a+1,a+1,b,b+1)}
    // a short curtain under each edge hides the gaps between fine and coarse squares
    const edge=(f)=>{const s=P.length/3;for(let k=0;k<=n;k++){const v=f(k);P.push(P[v*3],P[v*3+1]-1,P[v*3+2]);D.push(D[v]);N.push(N[v*3],N[v*3+1],N[v*3+2])}for(let k=0;k<n;k++){const a=f(k),b=f(k+1),c=s+k,d=s+k+1;I.push(a,b,c,b,d,c,a,c,b,b,c,d)}};
    edge(k=>k);edge(k=>n*(n+1)+k);edge(k=>k*(n+1));edge(k=>k*(n+1)+n);
    const g=new THREE.BufferGeometry();g.setAttribute('position',new THREE.Float32BufferAttribute(P,3));g.setAttribute('normal',new THREE.Float32BufferAttribute(N,3));g.setAttribute('den',new THREE.Float32BufferAttribute(D,1));g.setIndex(I);const o=new THREE.Mesh(g,this.ground);o.position.set(x0,0,z0);o.receiveShadow=true;o.castShadow=!far&&W.inland(x0+24,z0+24)>20;this.scene.add(o);
    if(!far){const M=new THREE.Matrix4(),L=[];for(let k=0;k<1700;k++){const x=x0+W.hash(cx*991+k,cz)*S,z=z0+W.hash(cx,cz*991+k)*S,e=W.inland(x,z);if(e<13)continue;const d=W.noise(x/15,z/11);if(d<.6-W.smooth(13,45,e)*.09)continue;L.push([x,z,.42+W.hash(k,cx+cz*7)*.55,W.hash(k,5)*6.3,W.hash(k,cz+3)])}
      if(L.length){const f=new THREE.InstancedMesh(this.tuft,this.hay,L.length),c=new THREE.Color();L.forEach(([x,z,s,y,h],k)=>{M.makeRotationY(y).scale(new THREE.Vector3(s,s*(.8+h*.5),s)).setPosition(x,W.height(x,z)-.02,z);f.setMatrixAt(k,M);c.setRGB(1.12+h*.3,1.06+h*.25,.92+h*.2);f.setColorAt(k,c)});f.receiveShadow=true;f.castShadow=true;f.computeBoundingSphere();this.scene.add(f);o.userData.f=f}}
    return o}
  thin(x,z){for(const o of this.tiles.values()){const f=o.userData.f;if(f){const d=Math.max(Math.abs(o.position.x+24-x),Math.abs(o.position.z+24-z));f.count=Math.ceil(f.instanceMatrix.count*(d<62?1:d<110?.6:.38)*this.lush);f.castShadow=d<62&&this.lush>.6}}}
  drop(o){this.scene.remove(o);o.geometry.dispose();if(o.userData.f){this.scene.remove(o.userData.f);o.userData.f.dispose()}}
  // builds the squares around the car, the nearest first
  around(x,z,budget){const cx=Math.floor(x/48),cz=Math.floor(z/48),todo=[];for(let i=-6;i<=6;i++)for(let j=-6;j<=6;j++){const d=Math.max(Math.abs(i),Math.abs(j)),k=(cx+i)+','+(cz+j),o=this.tiles.get(k),far=o?(o.userData.far?d>2:d>3):d>2;
        if((!o||o.userData.far!==far)&&W.inland((cx+i)*48+24,(cz+j)*48+24)>-150)todo.push([d,cx+i,cz+j,far,k])}
    todo.sort((a,b)=>a[0]-b[0]);for(const[,a,b,far,k]of todo.slice(0,budget)){const o=this.tile(a,b,far);o.userData.far=far;if(this.tiles.has(k))this.drop(this.tiles.get(k));this.tiles.set(k,o)}
    if(this.tiles.size>200)for(const[k,o]of this.tiles){const[a,b]=k.split(',').map(Number);if(Math.max(Math.abs(a-cx),Math.abs(b-cz))>7){this.drop(o);this.tiles.delete(k)}}
    const fx=Math.round(x/96)*96;if(this.farAt!==fx){this.farAt=fx;this.horizon(fx)}return todo.length}
  horizon(fx){const nx=120,nz=52,P=[],I=[],D=[];for(let j=0;j<=nz;j++)for(let i=0;i<=nx;i++){const x=fx+(i/nx-.5)*2000,d=(j/nz)*(W.width(x)+130)-65,z=W.shore(x)+d,a=Math.abs(x-fx);P.push(x,W.height(x,z)-1.3*(1-W.smooth(170,240,a)),z);D.push(field(x,z,W.inland(x,z)))}
    for(let j=0;j<nz;j++)for(let i=0;i<nx;i++){const a=j*(nx+1)+i,b=a+nx+1;I.push(a,b,a+1,a+1,b,b+1)}
    const g=new THREE.BufferGeometry();g.setAttribute('position',new THREE.Float32BufferAttribute(P,3));g.setAttribute('den',new THREE.Float32BufferAttribute(D,1));g.setIndex(I);g.computeVertexNormals();if(this.back){this.back.geometry.dispose();this.back.geometry=g}else{this.back=new THREE.Mesh(g,this.ground);this.back.frustumCulled=false;this.scene.add(this.back)}}
  update(t,car,cam){this.t.value=t;this.car.value.set(...car.p);{const f=car.out(0,0,1),l=Math.hypot(f[0],f[2])||1;this.fwd.value.set(f[0]/l,f[2]/l)}this.dome.position.copy(cam.position);this.water.position.set(car.p[0],0,car.p[2]);this.wake.value=W.smooth(.15,.5,car.wade)*W.smooth(1,6,Math.hypot(...car.v));this.ruts.update(car)}
}
