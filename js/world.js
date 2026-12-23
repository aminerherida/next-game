// The beach: one long strip of sand between two seas. No drawing here, so it can be tested alone.
export const clamp=(v,a,b)=>v<a?a:v>b?b:v, mix=(a,b,t)=>a+(b-a)*t;
export const smooth=(a,b,v)=>{v=clamp((v-a)/(b-a),0,1);return v*v*(3-2*v)};
export function hash(x,z){let h=Math.imul(x|0,374761393)+Math.imul(z|0,668265263)|0;h=Math.imul(h^h>>>13,1274126177);return((h^h>>>16)>>>0)/4294967296}
export function noise(x,z){const i=Math.floor(x),j=Math.floor(z);let u=x-i,v=z-j;u=u*u*(3-2*u);v=v*v*(3-2*v);
  return mix(mix(hash(i,j),hash(i+1,j),u),mix(hash(i,j+1),hash(i+1,j+1),u),v)}
export const shore=x=>22*Math.sin(x*.0061)+10*Math.sin(x*.0173+1.3);
export const width=x=>190+35*Math.sin(x*.0043+2);
// metres inland from the nearest sea (negative: in the water)
export const inland=(x,z)=>{const d=z-shore(x);return Math.min(d,width(x)-d)};
export const slope=e=>e>0?1.9*(1-Math.exp(-e*.0263)):-3.5*(1-Math.exp(e*.0143));
export function height(x,z){const e=inland(x,z);let h=slope(e);
  if(e>8){const d=smooth(28,62,e);
    if(d>0){const n=noise(x/38,z/30)*.7+noise(x/17+9,z/15)*.3;const k=noise(x/12+40,z/11);h+=d*(n*n*8.5+k*k*k*2.4)}
    h+=smooth(8,30,e)*noise(x/8,z/8)*.32}
  return h}
export function normal(x,z,o){const k=.35,a=height(x-k,z)-height(x+k,z),b=height(x,z-k)-height(x,z+k),c=2*k,l=1/Math.hypot(a,b,c);o[0]=a*l;o[1]=c*l;o[2]=b*l;return o}
// Same formulas as the water shader in view.js: keep both in step.
export function water(x,z,t){const d=z-shore(x),side=d<width(x)-d?0:2,s=-inland(x,z);
  let y=.17*Math.sin(t*.55+x*.012+side)+.06*Math.sin(t*.9+x*.05);
  if(s>4){const a=.75*smooth(4,22,s)*(1-.6*smooth(50,110,s)),p=s*.2+t*1.1+1.6*Math.sin(x*.021+side)+.8*Math.sin(x*.047+1);y+=a*(.5+.5*Math.sin(p))**4}
  return y}
// 1 = hard wet sand, 0 = soft dry sand
export const wet=y=>1-smooth(.12,.5,y);
