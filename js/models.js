// The gulls. The 4x4 and the objects come from assets/ (made by art/*.py).
import*as THREE from'three';import{mergeGeometries}from'three/addons/utils/BufferGeometryUtils.js';import*as W from'./world.js';
const place=(g,p=[0,0,0],r=[0,0,0])=>{g.applyMatrix4(new THREE.Matrix4().compose(new THREE.Vector3(...p),new THREE.Quaternion().setFromEuler(new THREE.Euler(...r)),new THREE.Vector3(1,1,1)));return g};
const plain=g=>{if(g.index)g=g.toNonIndexed();for(const k of Object.keys(g.attributes))if(!['position','normal','color'].includes(k))g.deleteAttribute(k);return g};
function tint(g,c,vary=0){g=plain(g);const n=g.attributes.position.count,a=new Float32Array(n*3),k=new THREE.Color(c);for(let i=0;i<n;i++){const f=1-vary*W.hash(Math.floor(i/6),7);a[i*3]=k.r*f;a[i*3+1]=k.g*f;a[i*3+2]=k.b*f}g.setAttribute('color',new THREE.BufferAttribute(a,3));return g}
const join=l=>mergeGeometries(l);
export function gull(){const T=(v,w)=>{const g=new THREE.BufferGeometry();g.setAttribute('position',new THREE.Float32BufferAttribute(v.flat(),3));g.computeVertexNormals();return tint(g,w)};
  const L=[tint(new THREE.SphereGeometry(.1,8,6).scale(1,1,2.2),'#ffffff'),tint(place(new THREE.SphereGeometry(.07,8,6),[0,.07,.22]),'#ffffff'),tint(place(new THREE.ConeGeometry(.02,.1,5),[0,.06,.32],[Math.PI/2,0,0]),'#e8a12c')];
  for(const s of[-1,1])L.push(T([[0,.03,.12],[s*.42,.03,.14],[0,.03,-.12],[s*.42,.03,.14],[s*.42,.03,-.06],[0,.03,-.12]],'#dfe3e6'),T([[s*.42,.03,.14],[s*.8,.03,-.08],[s*.42,.03,-.06]],'#4a4f55'));return join(L)}
