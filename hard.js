// How hard is a teamwork board really? Two questions, asked of the board and not of the recipe that made it.
// 1. gaps(L): pieces a player can simply walk around. A door, hole or reserved passage bricked up, or a crate nailed down, must make the level impossible.
// 2. luck(L): somebody who tries sensible things at random (push, step on a plate, pass a door, go home) and starts over when stuck: how many tries until it works?
const T=require('./team.js');
const BIG=400000;
function gaps(L,limit=BIG){const n=L.w*L.h,x=L.start.slice(0,L.k),out=[];const can=(g,e)=>{const M=T.make(L.w,L.h,g,e),y=T.solve(M,M.start,limit);return !!y};
 for(let i=0;i<n;i++){const t=L.g[i];if(t==7||t==4||t==5||t>=20){if(x.slice(2).includes(i))continue;const g=L.g.slice();g[i]=1;if(can(g,x))out.push(i)}}
 // Portals bricked up must close the way; ice turned into plain floor must change it.
 if(L.g.includes(9)&&can(L.g.map(t=>t==9?1:t),x))out.push('portal');
 if(L.g.includes(8)){const y=T.solve(L,L.start,limit),M=T.make(L.w,L.h,L.g.map(t=>t==8?0:t),x),z=T.solve(M,M.start,limit);if(y&&z&&!y.over&&!z.over&&z.moves.length<=y.moves.length+1&&z.turns<=y.turns)out.push('ice')}
 // All doors of a colour together: one of two twin doors may be walked around, a whole colour may not.
 for(let c=2;c<x.length;c++){const g=L.g.slice(),b=x[c];const plate=g[b]>=10&&g[b]<20;if(plate){continue}g[b]=1;if(can(g,x.filter((_,i)=>i!=c)))out.push(-c)}
 return out}
function room(L,s,who){ // Everywhere this one can walk with the other standing still; a cracked tile ends the walk.
 const from=new Int32Array(L.n).fill(-1),by=new Int8Array(L.n),q=[s[who]];from[s[who]]=s[who];const push=[];
 for(let i=0;i<q.length;i++){const p=q[i];const here=s.slice();here[who]=p;const soft=p!=s[who]&&L.idx[p]>=0&&s[L.k+L.idx[p]]==0;if(soft)continue;
  for(let d=0;d<4;d++){const t=L.near[p*4+d];if(t<0)continue;let c=false;for(let k=2;k<L.k;k++)if(s[k]==t)c=true;const z=T.apply(L,here,who,d);if(!z)continue;
   if(c)push.push([p,d]);else if(from[z[who]]<0){from[z[who]]=p;by[z[who]]=d;q.push(z[who])}}}
 return{q,from,by,push}}
function walk(L,s,who,r,to){const way=[];let p=to;while(p!=s[who]){way.push(r.by[p]);p=r.from[p]}way.reverse();for(const d of way){s=T.apply(L,s,who,d);if(!s)return null}return s}
function luck(L,runs=80,most=20000,seed=5){let sd=seed;const R=n=>{sd^=sd<<13;sd^=sd>>>17;sd^=sd<<5;return(sd>>>1)%n};
 const door=new Set();for(let i=0;i<L.n;i++)if(L.g[i]>=20)for(let d=0;d<4;d++){const t=L.near[i*4+d];if(t>=0&&L.g[t]!=1)door.add(t)}
 let acts=0,won=0,left=0;const cap=70;let s=L.start,k=0;
 while(acts<most&&won<runs){if(k++>=cap){s=L.start;k=1}acts++;
  const a=[];let homes=0;const rs=[0,1].map(w=>room(L,s,w));
  for(const w of[0,1]){const r=rs[w];if(r.from[L.g.indexOf(2+w)]>=0)homes|=1<<w;for(const p of r.q){if(p==s[w])continue;const g=L.g[p];if(g>=10&&g<20)a.push([w,p,-1],[w,p,-1]);else if(g==6||g==9||door.has(p))a.push([w,p,-1]);else if(g==2+w)a.push([w,p,-1])}for(const[p,d]of r.push)a.push([w,p,d],[w,p,d]);if(r.q.length>1){const p=r.q[1+R(r.q.length-1)];a.push([w,p,-1])} /* step aside */}
  if(homes==3){ // Anybody sees that both can go home.
   for(const o of[[0,1],[1,0]]){let z=walk(L,s,o[0],rs[o[0]],L.g.indexOf(2+o[0]));if(!z)continue;const r=room(L,z,o[1]);const h=L.g.indexOf(2+o[1]);if(r.from[h]<0)continue;z=walk(L,z,o[1],r,h);if(z&&T.solved(L,z)){won++;k=cap;break}}
   if(k==cap)continue}
  if(!a.length){k=cap;continue}
  const[w,p,d]=a[R(a.length)];let z=walk(L,s,w,rs[w],p);if(z&&d>=0)z=T.apply(L,z,w,d);if(!z){continue}s=z;if(T.solved(L,s)){won++;k=cap}}
 return won?acts/won:most*2}
// Boards from which the level can still be won, out of all that can be reached.
function dead(L,limit=300000){const id=new Map(),st=[L.start],back=[[]];const key=s=>s.join();id.set(key(L.start),0);for(let i=0;i<st.length;i++){if(st.length>limit)return -1;for(let w=0;w<2;w++)for(let d=0;d<4;d++){const t=T.apply(L,st[i],w,d);if(!t)continue;const c=t.slice(2,L.k).sort((a,b)=>a-b);for(let q=2;q<L.k;q++)t[q]=c[q-2];const k=key(t);let j=id.get(k);if(j===undefined){j=st.length;id.set(k,j);st.push(t);back.push([])}back[j].push(i)}}
 const ok=new Uint8Array(st.length),q=[];st.forEach((s,i)=>{if(T.solved(L,s)){ok[i]=1;q.push(i)}});while(q.length)for(const j of back[q.pop()])if(!ok[j]){ok[j]=1;q.push(j)}let g=0;for(const o of ok)g+=o;return 1-g/st.length}
module.exports={gaps,luck,dead,room};
if(require.main===module){const fs=require('fs');for(const f of process.argv.slice(2))for(const r of fs.readFileSync(f,'utf8').trim().split('\n')){const[i,k,d,t,w,h,g,x]=r.split('|');if(k!='TEAM')continue;const L=T.make(+w,+h,g.split(',').map(Number),x.split(',').map(Number)),y=T.solve(L,L.start,BIG);
 console.log([i,y.turns,y.moves.length,gaps(L).join(' ')||'-',luck(L).toFixed(1),dead(L).toFixed(2)].join('|'))}}
