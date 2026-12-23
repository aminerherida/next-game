// Tells levels in words, for a reader who judges them: node scripts/team/tell.js <road positions or ids...>
const fs=require('fs'),T=require('./team.js'),S=require('./sense.js'),H=require('./hard.js'),A=__dirname+'/../../app/src/main/assets/';
const rows=new Map();for(const f of['levels.txt','multi.txt'])for(const l of fs.readFileSync(A+f,'utf8').trim().split('\n')){const q=l.trim().split('|');rows.set(q[0],q)}
const road=fs.readFileSync(A+'adventure.txt','utf8').trim().split('\n').map(x=>x.trim());
console.log(T.LEGEND+'\n@ portal, always two: who steps on one stands on the other. = ice: a crate slides on. ^ > v <: nobody moves against the arrow.\nGoal: both stand on their own home at the same time.\n');
for(const a of process.argv.slice(2)){const id=/^\d+$/.test(a)?road[a-1]:a,q=rows.get(id);if(!q)continue;if(q[1]!='TEAM'){console.log('--- level',a,id,q[1],'(another game)\n');continue}
 const L=T.make(+q[4],+q[5],q[6].split(',').map(Number),q[7].split(',').map(Number)),m=q[8].split(',').map(x=>x.split(':').map(Number)),r=S.faults(L,m);
 let s=L.start,last=-1,out=[];for(const[w,d]of m){const n=T.apply(L,s,w,d);let t='↑→↓←'[d];for(let i=2;i<L.k;i++)if(n[i]!=s[i])t+='P';if(w!=last){out.push((w?'!':'?')+' ');last=w}out[out.length-1]+=t;s=n}
 console.log('--- level',a,id,'| steps',m.length,'| hand-overs',r.turns,'| tries by luck',H.luck(L,20,8000).toFixed(0),'| dead ends',(H.dead(L,40000)*100).toFixed(0)+'%\n'+T.show(L,L.start)+'way: '+out.join(' / ')+'  (P = pushes a crate)\n')}
