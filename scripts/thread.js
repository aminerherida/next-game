// node scripts/thread.js <seed> <seconds> <file> : thread levels with one single answer and as few numbers as possible.
const fs=require('fs');let sd=+process.argv[2]*7919+3;const R=n=>{sd^=sd<<13;sd^=sd>>>17;sd^=sd<<5;return(sd>>>1)%n};
function nearOf(w,h){return Array.from({length:w*h},(_,i)=>{const o=[],x=i%w,y=i/w|0;if(y)o.push(i-w);if(x<w-1)o.push(i+1);if(y<h-1)o.push(i+w);if(x)o.push(i-1);return o})}
function path(w,h,holes){const N=nearOf(w,h);let p=[];for(let y=0;y<h;y++)for(let x=0;x<w;x++)p.push(y*w+(y%2?w-1-x:x));
 const mix=n=>{for(let t=0;t<n;t++){if(R(2))p.reverse();const e=p[p.length-1],c=N[e].filter(q=>p.includes(q)&&q!=p[p.length-2]);if(!c.length)continue;const j=p.indexOf(c[R(c.length)]);p=p.slice(0,j+1).concat(p.slice(j+1).reverse())}};
 mix(w*h*12);for(let i=0;i<holes;i++){R(2)?p.pop():p.shift();mix(w*h*3)}return p}
// Counts the answers, up to two. Returns [answers, squares tried]; answers is 9 when there was too much to try.
function count(w,h,free,beads,max){const N=nearOf(w,h),n=w*h,total=free.length,used=new Uint8Array(n).fill(1);free.forEach(i=>used[i]=0);const rank=new Int8Array(n);beads.forEach((b,i)=>rank[b]=i+1);const end=beads[beads.length-1];
 let found=0,tried=0;const mark=new Int32Array(n);let stamp=0,st=new Int16Array(n);
 function ok(at,left){ // Everything left hangs together, and no square but the end has less than two ways.
  stamp++;let sp=0,c=0;for(const q of N[at])if(!used[q]&&mark[q]!=stamp){if(sp||c)continue;mark[q]=stamp;st[sp++]=q}
  while(sp){const p=st[--sp];c++;let deg=0;for(const q of N[p]){if(q==at)deg++;if(!used[q]){deg++;if(mark[q]!=stamp){mark[q]=stamp;st[sp++]=q}}}if(deg<(p==end?1:2))return false}
  return c==left}
 (function go(at,next,done){if(found>1||tried>max)return;tried++;if(done==total){if(at==end)found++;return}if(at==end)return;
  if(!ok(at,total-done))return;for(const q of N[at])if(!used[q]&&(!rank[q]||rank[q]==next+1)){used[q]=1;go(q,rank[q]?next+1:next,done+1);used[q]=0}})(beads[0],1,(used[beads[0]]=1,1));
 return[tried>max?9:found,tried]}
const SIZES=[[5,5,0],[5,5,2],[5,6,0],[5,6,3],[6,6,0],[6,6,3],[6,7,0],[6,7,4],[6,8,3],[7,7,0],[7,7,5],[7,8,4],[7,9,5],[8,9,6]];
const end=Date.now()+process.argv[3]*1000;let made=0;
for(let k=0;Date.now()<end;k++){const[w,h,o]=SIZES[k%SIZES.length],MAX=60000,p=path(w,h,o),L=p.length;
 let at=[0];for(let i=3+R(3);i<L-3;i+=3+R(3))at.push(i);at.push(L-1);const run=a=>count(w,h,p,a.map(i=>p[i]),MAX);let r=run(at);if(r[0]!=1)continue;
 const order=at.slice(1,-1);for(let i=order.length-1;i>0;i--){const j=R(i+1);[order[i],order[j]]=[order[j],order[i]]}
 for(const i of order){const a=at.filter(q=>q!=i),z=run(a);if(z[0]==1){at=a;r=z}}
 if(at.length>9||at.length<3)continue;made++;fs.appendFileSync(process.argv[4],[r[1],w,h,o,at.map(i=>p[i]).join(','),p.join(',')].join('|')+'\n')}
console.log(made)
