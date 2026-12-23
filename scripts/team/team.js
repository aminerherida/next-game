// Rules shared by the old mazes and the new team levels.
// 8 ice: a crate pushed onto it slides on until something stops it (heroes walk normally). 9 portal, always two: who steps on one stands on the other; crates cannot enter.
// grid: 0 floor 1 wall 2 Huh home 3 Aha home 4 Huh only 5 Aha only 6 cracked 7 hole 10+c plate 20+c door 30+d one way (d = 0 up 1 right 2 down 3 left: nobody and nothing moves against it). extra: huh, aha, crates...
const DX=[0,1,0,-1],DY=[-1,0,1,0];
function make(w,h,grid,extra){const n=w*h;const near=new Int16Array(n*4);
 for(let i=0;i<n;i++)for(let d=0;d<4;d++){const x=i%w+DX[d],y=(i/w|0)+DY[d];near[i*4+d]=x>=0&&y>=0&&x<w&&y<h?y*w+x:-1}
 const soft=[];const idx=new Int8Array(n).fill(-1);for(let i=0;i<n;i++)if(grid[i]==6||grid[i]==7){idx[i]=soft.length;soft.push(i)}
 const po=[];grid.forEach((v,i)=>{if(v==9)po.push(i)});const twin=new Int16Array(n).fill(-1);if(po.length==2){twin[po[0]]=po[1];twin[po[1]]=po[0]}
 return{twin,w,h,n,g:grid,near,soft,idx,k:extra.length,start:extra.concat(soft.map(i=>grid[i]==6?0:1))}}
// state: huh, aha, crates (-1 = used up), then one number per soft cell: 0 cracked, 1 hole, 2 filled
function open(L,s,c,mover,crate){for(let i=0;i<L.k;i++)if(i!=mover&&i!=crate&&s[i]>=0&&L.g[s[i]]==10+c)return true;return false}
function apply(L,s,who,d){const p=s[who],t=L.near[p*4+d];if(t<0||t==s[1-who])return null;const g=L.g[t],back=30+(d+2)%4;if(g==back||L.g[p]==back)return null;
 if(g==1||(g==4&&who)||(g==5&&!who))return null;
 if(L.idx[t]>=0&&s[L.k+L.idx[t]]==1)return null;
 let c=-1;for(let i=2;i<L.k;i++)if(s[i]==t)c=i;
 if(g>=20&&g<30&&!open(L,s,g-20,who,-1)&&c<0)return null;
 const r=s.slice();
 if(c>=0){let u=L.near[t*4+d];if(u<0||u==s[1-who])return null;const q=L.g[u];if(q>=1&&q<=5||q==9||q==back)return null;for(let i=2;i<L.k;i++)if(s[i]==u)return null;
  if(q>=20&&q<30&&!open(L,s,q-20,who,c))return null;
  if(L.idx[t]>=0&&s[L.k+L.idx[t]]==0)return null; // a crate resting on a cracked tile breaks it when leaving: the pusher cannot follow
  while(L.g[u]==8){const v=L.near[u*4+d];if(v<0||v==s[0]||v==s[1])break;const z=L.g[v];if(z>=1&&z<=5||z==9||z==back||z>=20&&z<30&&!open(L,s,z-20,who,c))break;let hit=false;for(let i=2;i<L.k;i++)if(i!=c&&s[i]==v)hit=true;if(hit)break;u=v}
  if(L.idx[u]>=0&&s[L.k+L.idx[u]]==1){r[c]=-1;r[L.k+L.idx[u]]=2}else r[c]=u}
 if(L.idx[p]>=0&&s[L.k+L.idx[p]]==0)r[L.k+L.idx[p]]=1;
 if(L.twin[t]>=0){const o=L.twin[t];if(o==s[1-who])return null;r[who]=o}else r[who]=t;return r}
const solved=(L,s)=>L.g[s[0]]==2&&L.g[s[1]]==3;
function key(L,s,last){let a=s[2]===undefined?0:s[2],r=s[0]*L.n+s[1];if(L.k==3)r=r*(L.n+1)+s[2]+1;else if(L.k>3){const c=s.slice(2,L.k).sort((x,y)=>x-y);for(const x of c)r=r*(L.n+1)+x+1}
 for(let i=L.k;i<s.length;i++)r=r*3+s[i];return r*2+last}
// Fewest hand-overs, then fewest steps.
function solve(L,from,limit=60000,SW=4){const cost=new Map(),par=new Map();const B=Array.from({length:SW+2},()=>[]);let count=0;
 for(const q of[0,1]){const k=key(L,from,q);cost.set(k,0);B[0].push([from,q,k])}
 let empty=0;for(let c=0;empty<B.length;c++){const now=B[c%B.length];B[c%B.length]=[];if(!now.length){empty++;continue}empty=0;
  for(const[s,last,k]of now){if(cost.get(k)!=c)continue;if(++count>limit)return{over:true};
   if(solved(L,s)){const m=[];let x=k;while(par.has(x)){const[y,who,d,st]=par.get(x);m.push([who,d,st]);x=y}m.reverse();let turns=0;m.forEach((e,i)=>{if(!i||m[i-1][0]!=e[0])turns++});return{moves:m,turns,count}}
   for(let who=0;who<2;who++)for(let d=0;d<4;d++){const t=apply(L,s,who,d);if(!t)continue;const v=c+1+(who!=last?SW:0),j=key(L,t,who),o=cost.get(j);if(o===undefined||v<o){cost.set(j,v);par.set(j,[k,who,d,s]);B[v%B.length].push([t,who,j])}}}}
 return null}
const SH='ABCDE';
function show(L,s){let o='';for(let y=0;y<L.h;y++){for(let x=0;x<L.w;x++){const i=y*L.w+x,g=L.g[i];let t=g==0?'. ':g==1?'##':g==2?'h ':g==3?'a ':g==4?'o ':g==5?'b ':g==8?'= ':g==9?'@ ':g>=30?'^>v<'[g-30]+' ':g>=20?SH[g-20]+(open(L,s,g-20,-1,-1)?'_':'|'):g>=10?SH[g-10].toLowerCase()+'*':['~ ','O ','. '][s[L.k+L.idx[i]]];
  if(s[0]==i)t='H'+(t[0]=='.'?' ':t[0]);else if(s[1]==i)t='!'+(t[0]=='.'?' ':t[0]);else for(let c=2;c<L.k;c++)if(s[c]==i)t='X'+(t[0]=='.'?' ':t[0]);o+=t+' '}o+='\n'}return o}
const LEGEND=`H = Huh (orange), ! = Aha (blue), h / a = their homes, ## wall, . floor
a* b* c* = plate of colour A B C; A| closed door of colour A, A_ open door. A door is open only while SOMETHING (the other one, or a crate) stands on a plate of its colour.
X crate: walk into it to push it (never pull, never two at once, not into homes or reserved passages). O hole: nobody can walk on it, a crate pushed into it fills it for good.
~ cracked floor: it breaks into a hole as soon as somebody steps off it. o passage only for Huh, b passage only for Aha.
A second letter in a cell is what lies under the thing standing there.`;
module.exports={DX,DY,make,apply,solved,key,solve,show,open,LEGEND};
