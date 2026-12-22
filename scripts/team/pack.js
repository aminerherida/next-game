// node pack.js <raw files...> : crops the boards, drops every level with something useless, writes content/team.txt
const fs=require('fs'),T=require('./team.js');const by={};let bad=0;
for(const f of process.argv.slice(2))for(const row of fs.readFileSync(f,'utf8').trim().split('\n')){let[v,d,w,h,g,x]=row.split('|');w=+w;h=+h;/* easy recipes 6-9 are difficulty 1; the others are shared out below */const recipe=+d;d=+d>5?1:2;g=g.split(',').map(Number);x=x.split(',').map(Number);
 const col=c=>g.every((q,i)=>i%w!=c||q==1),line=r=>g.slice(r*w,r*w+w).every(q=>q==1);let a=0,b=w-1,t=0,u=h-1;while(col(a))a++;while(col(b))b--;while(line(t))t++;while(line(u))u--;
 const W=b-a+1,H=u-t+1,G=[];for(let r=t;r<=u;r++)G.push(...g.slice(r*w+a,r*w+b+1));const X=x.map(i=>((i/w|0)-t)*W+i%w-a);
 const L=T.make(W,H,G,X),y=T.solve(L,L.start,60000);if(!y||y.over||y.turns>12||y.moves.length>48){bad++;continue} // players gave up on anything longer
 const same=(g2,x2)=>{const M=T.make(W,H,g2,x2),z=T.solve(M,M.start,90000);return z&&!z.over&&z.turns==y.turns&&z.moves.length==y.moves.length};
 let ok=true;for(let i=2;i<X.length&&ok;i++)if(same(G,X.filter((_,k)=>k!=i)))ok=false;for(let i=0;i<G.length&&ok;i++)if(G[i]>=4){const q=G.slice();q[i]=0;if(same(q,X))ok=false}
 if(!ok){bad++;continue}(by[d]??=[]).push({recipe,v:+v,d,W,H,G,X,y})}
// How much one has to keep in mind, from the easiest to the hardest, in four parts.
const load=q=>q.y.turns*2+q.y.moves.length*.5+q.v*.05+q.G.filter(t=>t>3).length;const all=(by[2]||[]).sort((p,q)=>load(p)-load(q));
[.14,.36,.66,1].reduce((a,b,i)=>{by[i+2]=all.slice(Math.round(a*all.length),Math.round(b*all.length));return b},0);
const out=[];for(const d in by)by[d].sort((p,q)=>d==1?(p.recipe-q.recipe)*99+p.y.turns*3+p.y.moves.length-q.y.turns*3-q.y.moves.length:load(p)-load(q)).forEach((l,i)=>out.push([`team-${d}-${i+1}`,'TEAM',d,'',l.W,l.H,l.G.join(','),l.X.join(','),l.y.moves.map(m=>m[0]+':'+m[1]).join(',')].join('|')));
fs.writeFileSync(__dirname+'/../../content/team.txt',out.join('\n')+'\n');console.log(out.length,'levels kept,',bad,'dropped',Object.entries(by).map(([d,l])=>`${d}: ${l.length} (steps ${Math.min(...l.map(q=>q.y.moves.length))}-${Math.max(...l.map(q=>q.y.moves.length))}, turns ${Math.min(...l.map(q=>q.y.turns))}-${Math.max(...l.map(q=>q.y.turns))})`).join('; '));
