// node scripts/team/spare.js : after roads.py, the levels no road uses that are rich enough (two crates pushed, long, many hand-overs; portals and ice are loved, so they come with a little less) go to the games for two.
const fs=require('fs'),T=require('./team.js'),A=__dirname+'/../../app/src/main/assets/',C=__dirname+'/../../content/',nums=s=>s.split(',').map(Number);
const read=f=>fs.readFileSync(f,'utf8').split('\n').map(l=>l.trim()).filter(Boolean),write=(f,l)=>fs.writeFileSync(f,l.join('\n')+'\n');
const road=new Set([...read(A+'adventure.txt'),...read(A+'mix.txt')]),eff=new Map(read(C+'effort.txt').map(l=>[l.split(' ')[0],l.split(' ')])),multi=read(A+'multi.txt');
const n={};for(const l of multi){const[,d,k]=l.split('|')[0].split('-');n[d]=Math.max(n[d]||0,+k)}
let moved=0;const kept=read(A+'levels.txt').filter(l=>{const q=l.split('|');if(q[1]!='TEAM'||road.has(q[0]))return true;const e=eff.get(q[0]);const fun=nums(q[6]).some(c=>c==8||c==9);if(!e||+e[1]<3||+e[2]<(fun?14:18)||+e[3]<(fun?5:6))return true;
 const L=T.make(+q[4],+q[5],nums(q[6]),nums(q[7])),used=new Set();let s=L.start;for(const m of q[8].split(',')){const t=T.apply(L,s,...m.split(':').map(Number));for(let i=2;i<L.k;i++)if(t[i]!=s[i])used.add(i);s=t}
 if(used.size<(fun?1:2))return true;const d=+e[1]<4?3:+e[1]<4.8?4:5,id=`multi-${d}-${n[d]=(n[d]||0)+1}`;eff.delete(q[0]);eff.set(id,[id,...e.slice(1)]);q[0]=id;q[2]=d;multi.push(q.join('|'));moved++;return false});
multi.sort((p,q)=>p.split('|')[2]-q.split('|')[2]);write(A+'levels.txt',kept);write(C+'team.txt',kept.filter(l=>l.split('|')[1]=='TEAM'));write(A+'multi.txt',multi);write(C+'effort.txt',[...eff.values()].map(e=>e.join(' ')));console.log('moved',moved,'now for two',multi.length);
