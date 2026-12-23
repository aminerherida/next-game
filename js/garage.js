// What one can drive, what it costs, what it can take. Money and choices are kept on the phone.
export const CARS=[
 {id:'citadine',name:'Citadine',say:'Légère et fragile. Vise petit.',price:0,m:980,hp:.62,solid:45,color:3},
 {id:'buggy',name:'Buggy',say:'Nerveux, il saute les dunes. Peu protégé.',price:1200,m:920,hp:1.25,solid:60,color:2},
 {id:'pickup',name:'Pick-up',say:'Il pousse déjà les barques et les bennes.',price:2500,m:1950,hp:.95,solid:95,color:0},
 {id:'car',name:'4x4 chargé',say:'Solide partout, même dans l\'eau.',price:7000,m:2300,hp:1.12,solid:150,color:0},
 {id:'camion',name:'Camion',say:'Les cabanes ne l\'arrêtent plus.',price:22000,m:7800,hp:1.0,solid:380,color:5},
 {id:'pompiers',name:'Camion de pompiers',say:'Quatorze tonnes. Les restaurants tremblent.',price:70000,m:14000,hp:.95,solid:800,color:2},
 {id:'char',name:'Char',say:'Rien ne lui résiste sur la plage.',price:250000,m:42000,hp:.72,solid:4000,color:1}];
export const PARTS=[{id:'moteur',name:'Moteur',say:'Accélère plus fort'},{id:'buffle',name:'Pare-buffle',say:'Protège l\'avant et casse plus gros'},{id:'coque',name:'Carrosserie',say:'Encaisse plus de chocs'}];
export const COLORS=[['Blanc','#c9c5b8'],['Sable','#b99a68'],['Rouge','#a3211a'],['Bleu','#1f5a96'],['Vert','#4c6644'],['Jaune','#d79a14'],['Noir','#1c1d20']];
export const MAX=3;
const KEY='plage-garage-1',fresh=()=>({money:0,car:'citadine',own:{citadine:{moteur:0,buffle:0,coque:0,color:3}},best:0,runs:0});
export class Garage{
  constructor(store){this.store=store;this.s=fresh();try{const o=JSON.parse(store.getItem(KEY));if(o&&o.own&&o.own[o.car]&&Number.isFinite(o.money)&&CARS.some(c=>c.id===o.car))this.s={...fresh(),...o}}catch{}}
  save(){try{this.store.setItem(KEY,JSON.stringify(this.s))}catch{}}
  get money(){return this.s.money}
  get car(){return CARS.find(c=>c.id===this.s.car)}
  get mine(){return this.s.own[this.s.car]}
  has(id){return!!this.s.own[id]}
  earn(n){this.s.money+=Math.round(n);this.save()}
  cost(part){const l=this.mine[part];return l>=MAX?0:Math.round((this.car.price*.12+150)*[1,1.8,3][l]/10)*10}
  fit(part){const c=this.cost(part);if(!c||c>this.s.money)return false;this.s.money-=c;this.mine[part]++;this.save();return true}
  buy(id){const c=CARS.find(c=>c.id===id);if(!c||this.has(id)||c.price>this.s.money)return false;this.s.money-=c.price;this.s.own[id]={moteur:0,buffle:0,coque:0,color:c.color};this.s.car=id;this.save();return true}
  pick(id){if(!this.has(id))return false;this.s.car=id;this.save();return true}
  paint(i){this.mine.color=i;this.save()}
  // the numbers the drive uses
  spec(){const c=this.car,u=this.mine;return{m:c.m*(1+u.buffle*.015+u.coque*.02),hp:c.hp*(1+u.moteur*.17),solid:c.solid*(1+u.coque*.35),ram:1+u.buffle*.3,front:1-u.buffle*.17}}
}
// One drive: money comes from what breaks, chains pay more, every shock wears the car.
export class Drive{
  constructor(spec){this.spec=spec;this.money=0;this.wear=0;this.chain=0;this.since=9;this.count={};this.over=false}
  get life(){return Math.max(0,1-this.wear/this.spec.solid)}
  step(dt){this.since+=dt;if(this.since>2.6)this.chain=0}
  get times(){return 1+Math.min(4,Math.floor(this.chain/4))*.5}
  pay(kind,worth){this.chain=this.since<2.6?this.chain+1:1;this.since=0;const n=Math.round(worth*this.times);this.money+=n;this.count[kind]=(this.count[kind]||0)+1;return n}
  // hurt: how hard the thing is, speed in m/s, front: hit with the nose
  shock(hurt,speed,front){const n=hurt*(speed/14)**2*(front?this.spec.front:1);this.wear+=n;if(this.life<=0)this.over=true;return n}
}
