// node multi.js <how many> <raw files...> : keeps the best teamwork levels, all different, and writes app/src/main/assets/multi.txt
const fs=require('fs'),T=require('./team.js');const N=+process.argv[2],all=[],seen=new Set();let bad=0,twin=0;
const names='After You,Two Keys,Left Behind,Trust Me,Meet Me There,My Turn,The Long Way,Stay Put,Swap,Backstage,Heave Ho,Lend a Hand,Bridge Builders,Special Delivery,Dead Weight,Handle with Care,No Way Back,Room for One,Leap of Faith,Chain of Favors,The Big Push,Burning Bridges,Home at Last'.split(',');
for(const f of process.argv.slice(3))for(const row of fs.readFileSync(f,'utf8').trim().split('\n')){let[v,d,w,h,g,x]=row.split('|');w=+w;h=+h;g=g.split(',').map(Number);x=x.split(',').map(Number);
 const col=c=>g.every((q,i)=>i%w!=c||q==1),line=r=>g.slice(r*w,r*w+w).every(q=>q==1);let a=0,b=w-1,t=0,u=h-1;while(col(a))a++;while(col(b))b--;while(line(t))t++;while(line(u))u--;
 const W=b-a+1,H=u-t+1,G=[];for(let r=t;r<=u;r++)G.push(...g.slice(r*w+a,r*w+b+1));const X=x.map(i=>((i/w|0)-t)*W+i%w-a);
 // The same board turned over or with its colours swapped is the same level.
 const forms=[];for(let m=0;m<8;m++){const at=i=>{let p=i%W,q=i/W|0;if(m&1)p=W-1-p;if(m&2)q=H-1-q;return m&4?p*H+q:q*W+p};const q=[];G.forEach((c,i)=>q[at(i)]=c);const map={};let k=0;forms.push((m&4?H:W)+':'+q.map(c=>c<10?c:(c<20?'p':'d')+(map[c%10]??=k++)).join()+'/'+at(X[0])+','+at(X[1])+'/'+X.slice(2).map(at).sort((p,q)=>p-q))}
 const key=forms.sort()[0];if(seen.has(key)){twin++;continue}seen.add(key);
 const L=T.make(W,H,G,X),y=T.solve(L,L.start,200000);if(!y||y.over||y.moves.length>48||y.turns<5){bad++;continue}
 const same=(g2,x2)=>{const M=T.make(W,H,g2,x2),z=T.solve(M,M.start,200000);return z&&(z.over||z.turns>=y.turns&&z.moves.length>=y.moves.length)};
 let ok=true;for(let i=2;i<X.length&&ok;i++)if(same(G,X.filter((_,k)=>k!=i)))ok=false;for(let i=0;i<G.length&&ok;i++)if(G[i]>=10){const q=G.slice();q[i]=0;if(same(q,X))ok=false}
 if(!ok){bad++;continue}all.push({v:+v,W,H,G,X,y,c:X.length-2})}
const load=q=>q.y.turns*2+q.y.moves.length*.5+q.v*.05+q.G.filter(t=>t>3).length+q.c*3;
all.sort((p,q)=>load(q)-load(p));const kept=all.slice(0,N).reverse(),out=[];
for(const[d,a,b]of[[3,0,.3],[4,.3,.65],[5,.65,1]])kept.slice(Math.round(a*kept.length),Math.round(b*kept.length)).forEach((l,i)=>out.push([`multi-${d}-${i+1}`,'TEAM',d,names[(i*7+d)%names.length],l.W,l.H,l.G.join(','),l.X.join(','),l.y.moves.map(m=>m[0]+':'+m[1]).join(',')].join('|')));
fs.writeFileSync(__dirname+'/../../app/src/main/assets/multi.txt',out.join('\n')+'\n');
const st=a=>{a=a.slice().sort((x,y)=>x-y);return`${a[0]}/${a[a.length>>1]}/${a[a.length-1]}`};
console.log(all.length+bad+twin,'raw,',twin,'twins,',bad,'dropped,',kept.length,'kept; crates',JSON.stringify(kept.reduce((o,l)=>(o[l.c]=(o[l.c]||0)+1,o),{})),'steps',st(kept.map(l=>l.y.moves.length)),'hand-overs',st(kept.map(l=>l.y.turns)));
