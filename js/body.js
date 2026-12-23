// A solid object: position, turn, speed, spin. Shared by the car and everything it can hit.
export class Body{
  constructor(m,ix,iy,iz){this.im=1/m;this.m=m;this.ii=[1/ix,1/iy,1/iz];this.p=[0,0,0];this.q=[0,0,0,1];this.v=[0,0,0];this.w=[0,0,0];this.R=new Float64Array(9);this.turn()}
  turn(){const[x,y,z,w]=this.q,R=this.R;R[0]=1-2*(y*y+z*z);R[1]=2*(x*y-w*z);R[2]=2*(x*z+w*y);R[3]=2*(x*y+w*z);R[4]=1-2*(x*x+z*z);R[5]=2*(y*z-w*x);R[6]=2*(x*z-w*y);R[7]=2*(y*z+w*x);R[8]=1-2*(x*x+y*y)}
  // local direction -> world, world direction -> local
  out(x,y,z){const R=this.R;return[R[0]*x+R[1]*y+R[2]*z,R[3]*x+R[4]*y+R[5]*z,R[6]*x+R[7]*y+R[8]*z]}
  into(x,y,z){const R=this.R;return[R[0]*x+R[3]*y+R[6]*z,R[1]*x+R[4]*y+R[7]*z,R[2]*x+R[5]*y+R[8]*z]}
  spin(x,y,z){const a=this.into(x,y,z),i=this.ii;return this.out(a[0]*i[0],a[1]*i[1],a[2]*i[2])}
  at(r){const v=this.v,w=this.w;return[v[0]+w[1]*r[2]-w[2]*r[1],v[1]+w[2]*r[0]-w[0]*r[2],v[2]+w[0]*r[1]-w[1]*r[0]]}
  push(j,r,k=1){const v=this.v,w=this.w,m=this.im*k;v[0]+=j[0]*m;v[1]+=j[1]*m;v[2]+=j[2]*m;
    const s=this.spin((r[1]*j[2]-r[2]*j[1])*k,(r[2]*j[0]-r[0]*j[2])*k,(r[0]*j[1]-r[1]*j[0])*k);w[0]+=s[0];w[1]+=s[1];w[2]+=s[2]}
  // how easily the point r moves along n
  ease(r,n){const s=this.spin(r[1]*n[2]-r[2]*n[1],r[2]*n[0]-r[0]*n[2],r[0]*n[1]-r[1]*n[0]);
    return this.im+n[0]*(s[1]*r[2]-s[2]*r[1])+n[1]*(s[2]*r[0]-s[0]*r[2])+n[2]*(s[0]*r[1]-s[1]*r[0])}
  move(dt){const{p,q,v,w}=this;p[0]+=v[0]*dt;p[1]+=v[1]*dt;p[2]+=v[2]*dt;const[x,y,z,s]=q,h=dt/2;
    q[0]+=h*(w[0]*s+w[1]*z-w[2]*y);q[1]+=h*(w[1]*s+w[2]*x-w[0]*z);q[2]+=h*(w[2]*s+w[0]*y-w[1]*x);q[3]-=h*(w[0]*x+w[1]*y+w[2]*z);
    const l=1/Math.hypot(...q);q[0]*=l;q[1]*=l;q[2]*=l;q[3]*=l;this.turn()}
}
export const dot=(a,b)=>a[0]*b[0]+a[1]*b[1]+a[2]*b[2];
// Hit between a and b (b null: the ground). n points from b to a. Returns the strength of the hit.
export function hit(a,ra,b,rb,n,bounce,grip){
  const va=a.at(ra),vb=b?b.at(rb):[0,0,0],d=[va[0]-vb[0],va[1]-vb[1],va[2]-vb[2]],vn=dot(d,n);if(vn>=0)return 0;
  const j=-(1+(vn<-1?bounce:0))*vn/(a.ease(ra,n)+(b?b.ease(rb,n):0)),J=[n[0]*j,n[1]*j,n[2]*j];
  const t=[d[0]-n[0]*vn,d[1]-n[1]*vn,d[2]-n[2]*vn],l=Math.hypot(...t);
  if(l>1e-4){t[0]/=l;t[1]/=l;t[2]/=l;const f=Math.min(grip*j,l/(a.ease(ra,t)+(b?b.ease(rb,t):0)));for(let i=0;i<3;i++)J[i]-=t[i]*f}
  a.push(J,ra);if(b)b.push(J,rb,-1);return j}
