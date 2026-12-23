// Writes team levels: node gen.js <difficulty> <seed> <count> <file>. Slow on purpose: every level climbs, then loses all that is useless.
const fs=require('fs');
const T=require('./team.js');const D=+process.argv[2],N=+process.argv[4]||2,OUT=process.argv[5];let sd=(+process.argv[3]||1)*7919+D;
const R=n=>{sd^=sd<<13;sd^=sd>>>17;sd^=sd<<5;return(sd>>>1)%n},pick=a=>a[R(a.length)];
const C={1:{w:5,h:6,wall:20,cr:1,col:1,doors:1,hole:0,crack:0,own:0,goal:17},2:{w:6,h:7,wall:25,cr:2,col:1,doors:1,hole:1,crack:0,own:1,goal:28},3:{w:6,h:8,wall:27,cr:2,col:2,doors:1,hole:1,crack:1,own:1,goal:38},4:{w:7,h:8,wall:28,cr:2,col:2,doors:2,hole:1,crack:2,own:2,goal:48},5:{w:7,h:9,wall:29,cr:3,col:3,doors:1,hole:2,crack:2,own:2,goal:60},
 6:{w:5,h:5,wall:22,cr:1,col:1,doors:1,hole:0,crack:0,own:0,goal:9},7:{w:5,h:5,wall:26,cr:1,col:0,doors:0,hole:1,crack:0,own:0,goal:7},8:{w:5,h:5,wall:24,cr:1,col:1,doors:1,hole:0,crack:1,own:0,goal:13},9:{w:5,h:6,wall:24,cr:1,col:1,doors:1,hole:1,crack:0,own:0,goal:14},
 // Multiplayer: two or three crates that all have a job, and both players have to help each other.
 10:{w:6,h:7,wall:24,cr:2,col:2,doors:1,hole:0,crack:0,own:0,goal:34},11:{w:6,h:7,wall:24,cr:2,col:1,doors:1,hole:1,crack:0,own:0,goal:32},12:{w:7,h:7,wall:26,cr:3,col:2,doors:1,hole:1,crack:0,own:0,goal:40},
 13:{w:7,h:8,wall:28,cr:3,col:2,doors:1,hole:1,crack:1,own:1,goal:42},14:{w:6,h:8,wall:26,cr:2,col:2,doors:1,hole:1,crack:1,own:1,goal:38},15:{w:7,h:8,wall:28,cr:3,col:3,doors:1,hole:0,crack:0,own:0,goal:42},
 // Short but sly: small boards where the obvious push is the wrong one. `one` = one-way squares.
 20:{w:5,h:6,wall:24,cr:1,col:1,doors:1,hole:0,crack:0,own:0,one:2,goal:20},21:{w:5,h:6,wall:22,cr:2,col:1,doors:1,hole:1,crack:0,own:0,goal:24},22:{w:6,h:6,wall:24,cr:2,col:2,doors:1,hole:0,crack:0,own:0,goal:26},
 23:{w:6,h:6,wall:24,cr:2,col:1,doors:1,hole:1,crack:0,own:0,one:2,goal:28},24:{w:6,h:7,wall:26,cr:2,col:2,doors:1,hole:0,crack:1,own:0,one:2,goal:32},25:{w:6,h:7,wall:26,cr:3,col:2,doors:1,hole:1,crack:0,own:0,one:1,goal:36},26:{w:7,h:7,wall:27,cr:3,col:2,doors:1,hole:1,crack:0,own:1,one:3,goal:40},
 // Chapters: every new thing first alone and simple, then with what is already known.
 30:{w:5,h:5,wall:22,cr:1,col:1,doors:1,goal:11,easy:1},31:{w:5,h:5,wall:22,cr:0,col:1,doors:1,one:2,goal:9,easy:1},32:{w:5,h:5,wall:22,cr:1,col:1,doors:1,one:2,goal:12,easy:1},33:{w:5,h:5,wall:22,cr:1,col:0,doors:0,hole:1,goal:8,easy:1},34:{w:5,h:6,wall:22,cr:1,col:1,doors:1,hole:1,goal:13,easy:1},
 35:{w:5,h:5,wall:22,cr:0,col:1,doors:1,crack:2,goal:9,easy:1},36:{w:5,h:6,wall:22,cr:1,col:1,doors:1,crack:2,goal:14,easy:1},37:{w:5,h:5,wall:26,cr:0,col:1,doors:1,port:1,goal:10,easy:1},38:{w:5,h:6,wall:24,cr:1,col:1,doors:1,port:1,goal:15,easy:1},39:{w:6,h:6,wall:24,cr:2,col:1,doors:1,port:1,one:1,goal:22},
 40:{w:5,h:5,wall:16,cr:1,col:1,doors:1,ice:4,goal:11,easy:1},41:{w:6,h:6,wall:20,cr:2,col:1,doors:1,ice:5,goal:20},42:{w:6,h:6,wall:20,cr:2,col:1,doors:1,hole:1,ice:4,one:2,goal:23},43:{w:5,h:5,wall:20,cr:0,col:1,doors:1,own:2,goal:9,easy:1},44:{w:5,h:6,wall:22,cr:1,col:1,doors:1,own:2,goal:15,easy:1},
 45:{w:6,h:7,wall:22,cr:2,col:1,doors:1,port:1,ice:4,goal:24},46:{w:6,h:7,wall:24,cr:2,col:1,doors:1,port:1,crack:2,one:1,goal:25},47:{w:7,h:7,wall:24,cr:3,col:2,doors:1,hole:1,port:1,ice:4,goal:31},48:{w:6,h:6,wall:22,cr:2,col:1,doors:1,hole:1,crack:2,goal:23},49:{w:6,h:7,wall:22,cr:2,col:2,doors:1,own:2,port:1,goal:27}}[D];
for(const k of['hole','crack','own','one','port','ice'])C[k]??=0;
const SLY=D>=20,MULTI=D>=10&&!SLY,H=require('./hard.js'),SENSE=require('./sense.js');
// Every piece must have a job a person can guess: a crate holds a door or fills a hole, a portal leads somewhere, both help each other.
const odd=(L,y)=>SENSE.faults(L,y.moves).out.length;
const EASY=D>5&&!MULTI&&!SLY;
const LIM=SLY?(C.cr>2?25000:C.easy?4000:12000):MULTI?(C.cr>2?40000:20000):EASY?3000:[0,4000,12000,25000,30000,40000][D];
// What happens along the way: pushes in different directions, crates put down for good, doors passed thanks to the other one.
function read(L,y){let s=L.start,ev={port:0,slide:0,used:new Set(),runs:0,pushH:0,pushA:0,helpH:0,helpA:0,fill:0,crack:0,park:0};let last='';
 for(const[who,d]of y.moves){const r=T.apply(L,s,who,d);let c=-1;for(let i=2;i<L.k;i++)if(r[i]!=s[i])c=i;if(L.twin[L.near[s[who]*4+d]]>=0)ev.port++;if(c>=0&&r[c]>=0&&L.near[L.near[s[who]*4+d]*4+d]!=r[c])ev.slide++;
  if(c>=0){ev.used.add(c);const k=who+'.'+c+'.'+d;if(k!=last)ev.runs++;last=k;ev[who?'pushA':'pushH']++;if(r[c]<0)ev.fill++;else if(L.g[r[c]]>=10&&L.g[r[c]]<20)ev.park++}else last='';
  const g=L.g[r[who]];if(g>=20&&g<30&&T.open(L,s,g-20,who,-1)){const o=s[1-who];if(L.g[o]==g-10)ev[who?'helpA':'helpH']++}
  for(let i=L.k;i<s.length;i++)if(s[i]==0&&r[i]==1)ev.crack++;s=r}
 return ev}
function worth(L,y){const v=value(L,y);return y&&!y.over&&v>3?Math.max(3,v-odd(L,y)*4):v}
function value(L,y){if(!y||y.over)return 0;const e=read(L,y),extra=Math.min(e.port,3)*2.5+Math.min(e.slide,3)*3;if(C.port&&!e.port||C.ice&&!e.slide)return 1+Math.min(e.runs,3);
 if(!C.cr)return y.turns<2?1:y.turns*2+(e.helpH+e.helpA)*1.5+extra+e.crack*1.5+Math.min(y.moves.length,16)*.15;if(!e.runs||!(e.helpH+e.helpA+e.park+e.fill))return 1+Math.min(e.runs,5);
 let v=extra+y.turns*2+Math.min(e.runs,12)*2.5+(e.fill+e.park)*2+e.crack*1.5+(e.helpH&&e.helpA?6:0)+(e.pushH&&e.pushA?4:0);const long=EASY?14:SLY?(D>24?34:24):MULTI?40:20+8*D;if(EASY&&y.turns>(D>7?5:4))return 1;if(y.moves.length>long)v-=(y.moves.length-long);return v}
const mk=(g,x)=>T.make(C.w,C.h,g,x);
// Everything that can be taken away without making the level easier is taken away.
function prune(g,x){let L=mk(g,x),y=T.solve(L,L.start,LIM*2);if(!y||y.over)return null;let v=worth(L,y);
 for(let again=true;again;){again=false;const tries=[];
  for(let c=2;c<x.length;c++){tries.push([g,x.filter((_,i)=>i!=c)]);const q=g.slice();if(q[x[c]]==0){q[x[c]]=1;tries.push([q,x.filter((_,i)=>i!=c)])}}
  if(g.includes(9))tries.push([g.map(t=>t==9?0:t),x]);
  g.forEach((t,i)=>{if(t>=4&&t!=9){for(const z of[0,1]){const q=g.slice();q[i]=z;if(!x.includes(i)||z==0)tries.push([q,x])}}});
  for(const[a,b]of tries){const M=mk(a,b),z=T.solve(M,M.start,LIM*2);if(z&&!z.over){const u=worth(M,z);if(u>=v-.01||(z.turns==y.turns&&z.moves.length==y.moves.length)){g=a;x=b;v=u;y=z;L=M;again=true;break}}}}
 return{g,x,L,y,v}}
function attempt(){const n=C.w*C.h;let g=Array(n).fill(0),x=[];const free=()=>{for(;;){const i=R(n);if(g[i]==0&&!x.includes(i))return i}};
 for(let i=0;i<n*C.wall/100;i++)g[R(n)]=1;g[free()]=2;g[free()]=3;x=[];x.push(free());x.push(free());for(let i=0;i<C.cr;i++)x.push(free());
 for(let c=0;c<C.col;c++){g[free()]=10+c;for(let i=0;i<C.doors;i++)g[free()]=20+c}for(let i=0;i<C.hole;i++)g[free()]=7;for(let i=0;i<C.crack;i++)g[free()]=6;for(let i=0;i<C.own;i++)g[free()]=4+i%2;for(let i=0;i<(C.one||0);i++)g[free()]=30+R(4);for(let i=0;i<C.port*2;i++)g[free()]=9;if(C.ice){let i=free();for(let k=0;k<C.ice;k++){if(g[i]==0)g[i]=8;const t=[1,-1,C.w,-C.w][R(4)]+i;if(t>=0&&t<n&&(g[t]==0||g[t]==8))i=t}}
 let L=mk(g,x),y=T.solve(L,L.start,LIM),v=worth(L,y),stale=0;
 for(let t=0;t<700&&stale<220&&v<C.goal*(EASY?1.02:1.1);t++){const G=g.slice(),X=x.slice();
  for(let r=0;r<1+R(3);r++){const z=R(10);if(z<4){const i=R(x.length);x[i]=-9;x[i]=free()}else if(z<8){const s=g.map((q,i)=>q>1?i:-1).filter(i=>i>=0);const i=pick(s);if(x.includes(i))continue;const q=g[i];g[i]=0;g[free()]=q>=30?30+R(4):q}
   else{const i=R(n);if(g[i]==1){g[i]=0;g[free()]=1}else if(g[i]==0&&!x.includes(i)&&R(2))g[i]=1}}
  const M=mk(g,x),z=T.solve(M,M.start,LIM),u=worth(M,z);if(u>v)stale=0;else stale++;if(u>=v){v=u;y=z;L=M}else{g=G;x=X}}
 return v>=C.goal*.8?prune(g,x):null}
// Floor nobody can ever stand on or push to is only noise.
function tidy(r){const seen=new Set([r.L.start[0],r.L.start[1]]),q=[...seen];while(q.length){const p=q.pop();for(let d=0;d<4;d++){const t=r.L.near[p*4+d];if(t>=0&&r.g[t]!=1&&!seen.has(t)){seen.add(t);q.push(t)}}}
 const g=r.g.map((v,i)=>v==0&&!seen.has(i)&&!r.x.includes(i)?1:v);if(g.every((v,i)=>v==r.g[i]))return r;const L=mk(g,r.x),y=T.solve(L,L.start,LIM*2);return y&&!y.over&&worth(L,y)>=r.v-.01?{g,x:r.x,L,y,v:r.v}:null}
const t0=Date.now();let got=0,a=0;
const END=t0+(+process.argv[6]||1e9)*1000;
while(got<N&&Date.now()<END){a++;let r=attempt();if(!r||r.v<C.goal*.8)continue;r=tidy(r);if(!r)continue;const e=read(r.L,r.y);if(C.cr&&!e.pushH&&!e.pushA||r.y.turns<(EASY||C.easy?2:SLY?4:D>1?5:3)||MULTI&&(e.used.size<2||r.x.length<4||!(e.pushH+e.helpH)||!(e.pushA+e.helpA)||!(e.helpH+e.helpA)||r.y.moves.length<18||r.y.moves.length>48||r.y.turns>13)||EASY&&(r.y.moves.length>20||r.y.moves.length<7))continue;
 // Nothing may be walked around, and good luck must not be enough.
 if(odd(r.L,r.y))continue;if(H.gaps(r.L).length)continue;const lu=H.luck(r.L,40,24000);if(C.easy?lu<9:SLY&&lu<120)continue;if(C.port&&!r.g.includes(9)||C.ice&&!r.g.includes(8)||!C.cr&&C.one&&!r.g.some(t=>t>=30)||!C.cr&&C.crack&&!r.g.includes(6)||!C.cr&&C.own&&!r.g.some(t=>t==4||t==5)||C.hole&&C.easy&&!r.g.includes(7))continue;got++;
 fs.appendFileSync(OUT,[Math.round(r.v*10),D,C.w,C.h,r.g.join(','),r.x.join(','),r.y.moves.map(m=>m[0]+':'+m[1]).join(','),Math.round(lu)].join('|')+'\n')}
console.log(`difficulty ${D}: ${got} levels, ${a} attempts, ${(Date.now()-t0)/1000|0}s`);
