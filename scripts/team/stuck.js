// node scripts/team/stuck.js : a level of the first part of the road that two or three steps can spoil for good: its number, the size of the board, then every step as "x y x y". For the robot that checks the help.
const fs=require('fs'),T=require('./team.js'),A=__dirname+'/../../app/src/main/assets/',n=s=>s.split(',').map(Number);
const rows=new Map(fs.readFileSync(A+'levels.txt','utf8').trim().split('\n').map(l=>{const q=l.trim().split('|');return[q[0],q]})),road=fs.readFileSync(A+'adventure.txt','utf8').trim().split('\n').map(x=>x.trim());
for(let i=4;i<60;i++){const q=rows.get(road[i]);if(q[1]!='TEAM'||n(q[6]).includes(9))continue;const L=T.make(+q[4],+q[5],n(q[6]),n(q[7]));let line=[[L.start,[]]];
 for(let depth=0;depth<3;depth++){const next=[];for(const[s,way]of line)for(let w=0;w<2;w++)for(let d=0;d<4;d++){const t=T.apply(L,s,w,d);if(!t)continue;const steps=[...way,[s[w]%L.w,s[w]/L.w|0,t[w]%L.w,t[w]/L.w|0]];
   if([...t.slice(2,L.k)].some((c,k)=>c!=s[k+2])&&!T.solve(L,t,200000)){console.log(i+1,L.w,q[5],steps.map(x=>x.join(' ')).join(' '));process.exit()}next.push([t,steps])}line=next.slice(0,60)}}
process.exit(1);
