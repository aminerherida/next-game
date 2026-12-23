// node scripts/team/pick.js <raw new levels> : adds new boards to the ones already in the game, a few of every blend and of every difficulty,
// (`check` only prints the raw lines without a useless piece, so that several can run at once; `checked` trusts them),
// and writes levels.txt (teamwork part), content/team.txt, multi.txt and content/effort.txt (how hard every hero level really is).
const fs=require('fs'),T=require('./team.js'),SENSE=require('./sense.js'),H=require('./hard.js'),A=__dirname+'/../../app/src/main/assets/',C=__dirname+'/../../content/';
const lines=f=>fs.readFileSync(f,'utf8').split('\n').filter(l=>l.trim()),m=new Map(lines(C+'effort.txt').map(l=>{const q=l.trim().split(' ');return[q[0],{e:+q[1],moves:+q[2],turns:+q[3]}]}));
// Tries needed by luck, plus a little for length. 2 = a few minutes of trying helps, 3 = one has to think, 4 and more = one has to plan.
const effort=q=>Math.log10(Math.max(q.luck,1))+(q.moves-15)*.02;
function look(W,H,G,X){const forms=[];for(let z=0;z<8;z++){const at=i=>{let p=i%W,q=i/W|0;if(z&1)p=W-1-p;if(z&2)q=H-1-q;return z&4?p*H+q:q*W+p};
  const dir=d=>{const c=[1*W+1],to=[c[0]-W,c[0]+1,c[0]+W,c[0]-1][d];const a=at(c[0]),b=at(to),w=z&4?H:W;return b==a-w?0:b==a+1?1:b==a+w?2:3};
  const q=[];G.forEach((c,i)=>q[at(i)]=c>=30?30+dir(c-30):c);const map={};let k=0;forms.push((z&4?H:W)+':'+q.map(c=>c<10||c>=30?c:(c<20?'p':'d')+(map[c%10]??=k++)).join()+'/'+at(X[0])+','+at(X[1])+'/'+X.slice(2).map(at).sort((p,q)=>p-q))}return forms.sort()[0]}
// With a crate around, a level that is not for beginners must be able to go wrong: a mistake that closes the way is what makes one think.
const tame=(e,X,L,known)=>{if(e<2.8||X.length<3)return false;const d=known===undefined?H.dead(L,40000):known;return d>=0&&d<.08};
// And nobody wants a board where nearly every step is a mistake.
const cruel=(L,known)=>(known===undefined?H.dead(L,40000):known)>.7;
let gone=0;const nums=s=>s.split(',').map(Number),seen=new Set(),keep=[],multi=[],first=[];
for(const[f,to]of[['levels.txt',keep],['multi.txt',multi]])for(const l of lines(A+f)){const q=l.split('|');if(q[1]!='TEAM'){first.push(l);continue}
  // Levels made before the sense test: whatever a person would call pointless leaves the game.
  const old=T.make(+q[4],+q[5],nums(q[6]),nums(q[7]));if(SENSE.faults(old,q[8].split(',').map(c=>c.split(':').map(Number))).out.length||tame(m.get(q[0])?.e||3,nums(q[7]),old)||cruel(old)||q[8].split(',').length>36){gone++;continue}seen.add(look(+q[4],+q[5],nums(q[6]),nums(q[7])));to.push({id:q[0],d:+q[2],t:q[3],w:q[4],h:q[5],g:q[6],x:q[7],s:q[8],e:0,...m.get(q[0])})}
const has=(g,f)=>g.some(f),blend=(g,x)=>[x.length>2&&'crate',has(g,c=>c==21||c==22)&&'two',has(g,c=>c==7)&&'hole',has(g,c=>c==6)&&'crack',has(g,c=>c==4||c==5)&&'pass',has(g,c=>c>=30)&&'arrow',has(g,c=>c==8)&&'ice',has(g,c=>c==9)&&'portal'].filter(Boolean).join('+')||'door';
let twin=0,bad=0,dull=0;const fresh=[];
for(const r of lines(process.argv[2])){let[v,rec,w,h,g,x,s,lu,trap]=r.trim().split('|');w=+w;h=+h;g=nums(g);x=nums(x);
 const col=c=>g.every((q,i)=>i%w!=c||q==1),line=y=>g.slice(y*w,y*w+w).every(q=>q==1);let a=0,b=w-1,t=0,u=h-1;while(col(a))a++;while(col(b))b--;while(line(t))t++;while(line(u))u--;
 const W=b-a+1,H=u-t+1,G=[];for(let y=t;y<=u;y++)G.push(...g.slice(y*w+a,y*w+b+1));const X=x.map(i=>((i/w|0)-t)*W+i%w-a),k=look(W,H,G,X);if(seen.has(k)){twin++;continue}seen.add(k);
 const L=T.make(W,H,G,X),y=T.solve(L,L.start,90000);if(!y||y.over||y.moves.length>36||y.turns>13){bad++;continue}
 // Every single piece has a job: without it the way home gets shorter.
 const same=(g2,x2)=>{const z=T.solve(...(M=>[M,M.start,200000])(T.make(W,H,g2,x2)));return z&&(z.over||z.turns>=y.turns&&z.moves.length>=y.moves.length)};
 if(process.argv[3]!='checked'&&(X.slice(2).some((_,i)=>same(G,X.filter((_,k)=>k!=i+2)))||G.some((c,i)=>c>=4&&c!=8&&c!=9&&same(G.map((q,k)=>k==i?0:q),X)))){bad++;continue}
 if(process.argv[3]=='check'){console.log(r.trim());continue}
 if(SENSE.faults(L,y.moves).out.length){bad++;continue}
 let at=L.start,used=new Set();for(const[who,d]of y.moves){const n=T.apply(L,at,who,d);for(let i=2;i<L.k;i++)if(n[i]!=at[i])used.add(i);at=n}
 const e={turns:y.turns,moves:y.moves.length,luck:+lu};if(tame(effort(e),X,L,trap===undefined?trap:+trap)||cruel(L,trap===undefined?trap:+trap)){dull++;continue}fresh.push({rec:+rec,w:W,h:H,g:G.join(),x:X.join(),s:y.moves.map(q=>q[0]+':'+q[1]).join(),e:effort(e),used:used.size,b:blend(G,X),...e})}
if(process.argv[3]=='check')process.exit();
console.log('new',fresh.length,'twins',twin,'useless',bad,'without a trap',dull,'old ones without sense',gone);
const names='After You,Two Keys,Left Behind,Trust Me,Meet Me There,My Turn,The Long Way,Stay Put,Swap,Backstage,Heave Ho,Lend a Hand,Bridge Builders,Special Delivery,Dead Weight,Handle with Care,No Way Back,Room for One,Leap of Faith,Chain of Favors,The Big Push,Burning Bridges,Home at Last'.split(',');
let c=0;const next={},name=(k,d)=>{next[k+d]??=Math.max(0,...(k=='team'?keep:multi).filter(q=>q.id.startsWith(k+'-'+d+'-')).map(q=>+q.id.split('-')[2]));return`${k}-${d}-${++next[k+d]}`};
// The slyest first: hard for few steps. So many of every blend in every half step of difficulty.
fresh.sort((p,q)=>(q.e-q.moves*.045)-(p.e-p.moves*.045));const box={},add=[],two=[];
const full={};let turn=0;for(const q of fresh){const rich=q.used>1&&q.moves>=18&&q.turns>5&&q.e>3;if(rich&&(q.rec>9&&q.rec<16||turn++%3==0)){two.push(q);continue}const k=q.b+'/'+Math.floor(q.e*2);box[k]??=0;const most=q.e<3?16:28;if(box[k]<most){box[k]++;add.push(q)}else if(rich&&(full[q.b]=(full[q.b]||0)+1)<=60)two.push(q)}
add.sort((p,q)=>p.e-q.e);
for(const q of add){const d=q.e<2?1:q.e<2.8?2:q.e<3.6?3:q.e<4.5?4:5;keep.push({...q,id:name('team',d),d,t:names[c++%names.length]})}
for(const q of two){const d=q.e<4?3:q.e<4.8?4:5;multi.push({...q,id:name('multi',d),d,t:names[c++%names.length]})}
const row=q=>[q.id,'TEAM',q.d,q.t,q.w,q.h,q.g,q.x,q.s].join('|');keep.sort((p,q)=>p.d-q.d||p.e-q.e);multi.sort((p,q)=>p.d-q.d);
fs.writeFileSync(A+'levels.txt',[...first,...keep.map(row)].join('\n')+'\n');fs.writeFileSync(C+'team.txt',keep.map(row).join('\n')+'\n');fs.writeFileSync(A+'multi.txt',multi.map(row).join('\n')+'\n');
fs.writeFileSync(C+'effort.txt',[...keep.map(q=>[q.id,q.e.toFixed(2),q.moves,q.turns].join(' ')),...[...m].filter(([k])=>!k.startsWith('team')).map(([k,q])=>[k,q.e.toFixed(2),q.moves,q.turns].join(' '))].join('\n')+'\n');
const sum=a=>JSON.stringify(a.reduce((o,q)=>{const b=blend(nums(q.g),nums(q.x));o[b]=(o[b]||0)+1;return o},{}));console.log('adventure pool',keep.length,sum(keep));console.log('for two',multi.length,sum(multi));
