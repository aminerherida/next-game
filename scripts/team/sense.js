// Does a teamwork level make sense to a person? "Needed" is not enough: every piece must have a job one can guess.
// node scripts/team/sense.js [show <id>] : judges the solution kept with every level of levels.txt and multi.txt.
const fs=require('fs'),T=require('./team.js');
const DX=[0,1,0,-1],DY=[-1,0,1,0];
/** Plays the way home and writes down what every piece was good for. */
function read(L,moves){let s=L.start.slice();const n=L.k-2,crates=[...Array(n)].map(()=>({push:0,hold:0,fill:0,door:0})),trips=[[],[]];let help=[0,0],hops=0,filled={},turns=0,last=-1,log=[];const bounce=[0,0],did=[0,0];let doors=0;
 moves.forEach(([who,d],step)=>{const r=T.apply(L,s,who,d);if(!r)throw Error('bad move '+step);const a=s[who],t=L.near[a*4+d],g=L.g[t];if(who!=last){turns++;last=who}
  for(let i=2;i<L.k;i++)if(r[i]!=s[i]){const c=crates[i-2];c.push++;did[who]++;if(r[i]<0){let u=t;do{u=L.near[u*4+d]}while(u>=0&&!(L.idx[u]>=0&&s[L.k+L.idx[u]]==1));filled[u]=i-2}}
  // Who holds the door that is being crossed?
  if(g>=20&&g<30&&!s.slice(2,L.k).includes(t)){doors++;const c=g-20;for(let i=0;i<L.k;i++)if(i!=who&&s[i]>=0&&L.g[s[i]]==10+c){if(i<2){help[i]++;did[i]++}else crates[i-2].hold++}}
  if(filled[t]!==undefined)crates[filled[t]].fill++;
  if(g==9){const q=trips[who];hops++;if(q.length&&q[q.length-1]!=t&&!did[who])bounce[who]++;q.push(t);did[who]=0}
  s=r});
 // Pushing a crate through a door the friend holds is teamwork; leaving it in the doorway is only odd.
 crates.forEach((c,i)=>{const p=s[i+2];if(p>=0&&L.g[p]>=20&&L.g[p]<30)c.door=1});
 return{crates,help,hops,bounce,turns,doors,end:s}}
/** Steps between two squares for somebody who only minds the walls. */
function walk(L,a,b){const far=new Map([[a,0]]),line=[a];for(const i of line){if(i==b)return far.get(i);for(let d=0;d<4;d++){const x=i%L.w+DX[d],y=(i/L.w|0)+DY[d],t=y*L.w+x;if(x>=0&&y>=0&&x<L.w&&y<L.g.length/L.w&&L.g[t]!=1&&!far.has(t)){far.set(t,far.get(i)+1);line.push(t)}}}return 99}
/** The reasons why a person would say "that makes no sense". */
function faults(L,moves){const q=read(L,moves),out=[];
 q.crates.forEach((c,i)=>{if(!c.push)out.push('crate-never-moved');else if(!c.hold&&!c.fill)out.push('crate-without-job');if(c.door)out.push('crate-in-a-door')});
 if(q.bounce[0]+q.bounce[1]>0)out.push('there-and-back-through-the-portal');
 const both=(q.help[0]>0)+(q.help[1]>0),jobs=q.crates.filter(c=>c.hold||c.fill).length;
 if(both+jobs==0)out.push('nobody-helps');
 // Somebody who takes three steps and waits is not playing.
 const n=[0,0];for(const[w]of moves)n[w]++;for(const w of[0,1])if(n[w]<3||!q.help[w]&&(n[w]<4||n[w]<moves.length*.2))out.push('idle-hero');
 // Two portals a few steps apart are a joke, not a journey.
 const gate=L.g.map((c,i)=>c==9?i:-1).filter(i=>i>=0);if(gate.length==2&&walk(L,...gate)<4)out.push('portal-to-next-door');return{...q,both,jobs,out}}
module.exports={read,faults};
if(require.main===module){const A=__dirname+'/../../app/src/main/assets/',road=fs.readFileSync(A+'adventure.txt','utf8').trim().split('\n').map(x=>x.trim());const pos=new Map(road.map((x,i)=>[x,i+1]));
 for(const f of['levels.txt','multi.txt']){const n={},why={},bad=[];let all=0;const early=[];
  for(const l of fs.readFileSync(A+f,'utf8').trim().split('\n')){const q=l.trim().split('|');if(q[1]!='TEAM')continue;all++;const L=T.make(+q[4],+q[5],q[6].split(',').map(Number),q[7].split(',').map(Number)),m=q[8].split(',').map(x=>x.split(':').map(Number));const r=faults(L,m);if(process.argv[2]=='show'&&q[0]==process.argv[3])console.log(q[0],JSON.stringify(r));
   for(const x of new Set(r.out))why[x]=(why[x]||0)+1;if(r.out.length){bad.push(q[0]);if(pos.get(q[0])<=60)early.push(pos.get(q[0])+':'+r.out.join('+'))}}
  console.log(f,all,'levels,',bad.length,'without sense',why);if(bad.length&&process.argv[2]!='show')process.exitCode=1;if(early.length)console.log(' early:',early.sort((a,b)=>parseInt(a)-parseInt(b)).join('  '))}}
