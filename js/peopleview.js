// Draws the crowd: turns what people.js decides into bones.
import*as THREE from'three';import{skin}from'./assets.js';import*as W from'./world.js';
const v3=p=>new THREE.Vector3(...p),Q=()=>new THREE.Quaternion(),X=new THREE.Vector3(1,0,0),Y=new THREE.Vector3(0,1,0),Z=new THREE.Vector3(0,0,1),a=Q(),b=Q(),A=new THREE.Vector3(),B=new THREE.Vector3(),C=new THREE.Vector3(),M=new THREE.Matrix4();
const rx=(q,x)=>q.clone().multiply(a.setFromAxisAngle(X,x)),rz=(q,x)=>q.multiply(a.setFromAxisAngle(Z,x));
// role of each bone, and the joints that give its direction when the body tumbles
const LIMB={UpperArm_L:[4,5,'T'],LowerArm_L:[5,6,'UpperArm_L'],UpperArm_R:[7,8,'T'],LowerArm_R:[8,9,'UpperArm_R'],UpperLeg_L:[10,11,'T'],LowerLeg_L:[11,12,'UpperLeg_L'],UpperLeg_R:[13,14,'T'],LowerLeg_R:[14,15,'UpperLeg_R'],Head:[2,3,'T']},SAME={Hand_L:'LowerArm_L',Hand_R:'LowerArm_R',Foot_L:'LowerLeg_L',Foot_R:'LowerLeg_R',Neck:'Head',Hips:'T',Spine:'T',Chest:'T'};
export class CrowdView{
  constructor(scene,pack,crowd){const m=skin();this.men=crowd.all.map(o=>{const g=pack[o.kind],D=g.userData.bones,bones=D.map(d=>{const b=new THREE.Bone();b.name=d[0];return b});D.forEach((d,i)=>{const p=D[d[1]];bones[i].position.set(d[2]-(p?p[2]:0),d[3]-(p?p[3]:0),d[4]-(p?p[4]:0));if(p)bones[d[1]].add(bones[i])});
      const s=new THREE.SkinnedMesh(g,m);s.add(bones[0]);s.updateMatrixWorld(true);s.bind(new THREE.Skeleton(bones));s.castShadow=true;s.receiveShadow=true;s.frustumCulled=false;s.visible=false;scene.add(s);return{s,bones,D,home:bones.map(b=>b.position.clone()),last:null}})}
  // walking, running or standing: every bone's turn in the world
  walk(o,t){const y=Q().setFromAxisAngle(Y,o.yaw),k=Math.min(1,o.pace/1.1),run=W.clamp((o.pace-1.6)/2.5,0,1),f=o.phase,sw=k*(.42+run*.42),R={},lean=run*.24,br=Math.sin(t*1.7+o.i)*.012;R.T=rx(y,lean+br);R.Head=rx(y,lean*.3-br);
    for(const[S,s]of[['L',1],['R',-1]]){const p=f+(s>0?0:Math.PI),leg=-Math.sin(p)*sw+lean*.3,knee=k*(.12+run*.35)+Math.max(0,Math.cos(p))*(.55+run*.75)*k;R['UpperLeg_'+S]=rx(y,leg);R['LowerLeg_'+S]=rx(y,leg+knee);const arm=Math.sin(p)*sw*.85+lean;R['UpperArm_'+S]=rz(rx(y,arm),-s*(.5-run*.1));R['LowerArm_'+S]=rz(rx(y,arm-.16-run*1.25-k*.12),-s*.52);R['Foot_'+S]=rx(y,leg+knee*.35)}
    return R}
  tumble(o){const P=o.x,q=o.rest,R={};B.set(P[2][0]-P[0][0],P[2][1]-P[0][1],P[2][2]-P[0][2]).normalize();A.set(P[4][0]-P[7][0],P[4][1]-P[7][1],P[4][2]-P[7][2]);A.addScaledVector(B,-A.dot(B)).normalize();C.crossVectors(A,B);R.T=Q().setFromRotationMatrix(M.makeBasis(A,B,C));
    for(const n in LIMB){const[i,j,up]=LIMB[n],d0=v3(q[j]).sub(v3(q[i])).normalize().applyQuaternion(R[up]),d=v3(P[j]).sub(v3(P[i])).normalize();R[n]=Q().setFromUnitVectors(d0,d).multiply(R[up])}return R}
  update(crowd,t,car){crowd.all.forEach((o,i)=>{const m=this.men[i],s=m.s,far=Math.hypot(o.p[0]-car.p[0],o.p[2]-car.p[2]);s.visible=o.state!=='none'&&far<170;s.castShadow=far<48;if(!s.visible)return;
      if(o.dog){s.position.set(...o.p);s.quaternion.setFromAxisAngle(Y,o.yaw);const k=Math.min(1,o.pace/1.5),g=.25+Math.min(.5,o.pace*.06);m.bones.forEach(b=>{const n=b.name;let x=0;if(/_Upper_/.test(n)){const h=n[0]==='H',l=n.endsWith('L');x=Math.sin(o.phase*2+(h?Math.PI:0)*(o.pace<4?1:.8)+(l?0:Math.PI)*(o.pace<4?1:.25))*g*k}else if(/_Pastern_/.test(n))x=Math.max(0,Math.sin(o.phase*2+(n.endsWith('L')?1.4:4.5)))*.5*k;else if(n==='Tail1'){b.rotation.set(-.5,Math.sin(t*9+i)*.5,0);return}else if(n==='Neck1')x=o.pace<.2?Math.sin(t*.6+i)*.22:0;b.rotation.set(x,0,0)});s.position.y+=Math.abs(Math.sin(o.phase*2))*.05*k;return}
      let R,h;const rest=m.home[0];if(o.state==='fly'){R=this.tumble(o);h=v3(o.x[0]);m.last=R;m.from=h}
      else{R=this.walk(o,t);h=v3(rest.toArray()).applyAxisAngle(Y,o.yaw).add(v3(o.p));h.y+=-Math.min(.05,o.pace*.02)+Math.abs(Math.sin(o.phase))*Math.min(.06,o.pace*.015);if(o.state==='up'&&m.last){const e=o.blend*o.blend*(3-2*o.blend);for(const n in R)if(m.last[n])R[n].slerp(m.last[n],e);h.lerp(m.from,e)}}
      const w=[];m.bones.forEach((b,j)=>{const n=b.name,q=R[n]||R[SAME[n]]||R.T,p=m.D[j][1];w[j]=q;if(p<0){b.position.copy(h);b.quaternion.copy(q)}else b.quaternion.copy(a.copy(w[p]).invert()).multiply(q)})})}
}
