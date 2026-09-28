// Architectural geometry shared by this image-first group, independent of old shells.
const AIR='air';
const oct=(x,z,r,cut=Math.max(2,Math.floor(r*.55)))=>Math.abs(x)<=r&&Math.abs(z)<=r&&Math.abs(x)+Math.abs(z)<=2*r-cut;
const edge=(fn,x,z)=>fn(x,z)&&[[1,0],[-1,0],[0,1],[0,-1]].some(([dx,dz])=>!fn(x+dx,z+dz));
function line(b,a,c,m){
 const n=Math.max(...a.map((v,i)=>Math.abs(v-c[i])));let last=a;
 b.set(...a,m);
 for(let i=1;i<=n;i++){
  const p=a.map((v,j)=>Math.round(v+(c[j]-v)*i/n));
  // Stair-stepped beams connect face to face rather than only at voxel corners.
  for(let k=0;k<3;k++)if(last[k]!==p[k]){last=[...last];last[k]=p[k];b.set(...last,m);}
 }
}
function deck(t,fn){
 for(const [key] of t.b.blocks){const [x,y,z]=key.split(',').map(Number);if(y<=4&&!fn(x,z))t.b.blocks.delete(key);}
 t.p.floor=[];
 for(let z=0;z<t.b.d;z++){let start=null;for(let x=0;x<=t.b.w;x++){
  const yes=x<t.b.w&&fn(x,z);if(yes&&start===null)start=x;
  if(!yes&&start!==null){t.p.floor.push([start,z,x-1,z]);start=null;}
 }}
}
function octFloor(t,cx,cz,r,y,m=t.M.floor){for(let x=-r;x<=r;x++)for(let z=-r;z<=r;z++)if(oct(x,z,r))t.b.set(cx+x,y,cz+z,m);}
function octShell(t,cx,cz,r,top,opts={}){
 const base=opts.base??5,fn=(x,z)=>oct(x,z,r),m=opts.wall??t.M.wall;
 for(let x=-r;x<=r;x++)for(let z=-r;z<=r;z++)if(edge(fn,x,z)){
  t.b.box(cx+x,base,cz+z,cx+x,top-1,cz+z,m);t.b.set(cx+x,base,cz+z,t.M.base);
  t.b.set(cx+x,top-1,cz+z,t.M.frame);
 }
 const c=Math.max(2,Math.floor(r*.55)),a=r-c;
 for(const [x,z] of [[r,a],[r,-a],[-r,a],[-r,-a],[a,r],[-a,r],[a,-r],[-a,-r]])t.column(cx+x,cz+z,top-1,base);
}
function octRoof(t,cx,cz,r,eave,rise=3){
 const metric=(x,z)=>Math.max(Math.abs(x),Math.abs(z),(Math.abs(x)+Math.abs(z))/(2-Math.max(2,Math.floor(r*.55))/r));
 for(let x=-r;x<=r;x++)for(let z=-r;z<=r;z++)if(oct(x,z,r)){
  const y=eave+Math.floor(rise*(1-metric(x,z)/r));
  t.b.set(cx+x,y-1,cz+z,t.M.roof);t.b.set(cx+x,y,cz+z,edge((a,b)=>oct(a,b,r),x,z)?t.M.frame:t.M.roof);
 }
}
function rail(t,r,y,gap=()=>false){t.ring(r,y,t.M.frame,gap);t.ring(r,y+1,'iron_bars',gap);}
function closedTank(t,cx,cz,r,top,bottom=4){
 const fn=(x,z)=>oct(x,z,r),a=r-Math.max(2,Math.floor(r*.55));
 for(let x=-r;x<=r;x++)for(let z=-r;z<=r;z++)if(fn(x,z)){
  const wall=edge(fn,x,z),post=(Math.abs(x)===r&&Math.abs(z)===a)||(Math.abs(z)===r&&Math.abs(x)===a);
  t.b.set(cx+x,bottom,cz+z,t.M.base);
  if(wall){
   t.b.box(cx+x,bottom+1,cz+z,cx+x,top-1,cz+z,post?t.M.frame:t.M.wall);
   if(!post)t.b.box(cx+x,top-4,cz+z,cx+x,top-3,cz+z,t.M.color);
   if(post&&bottom===4)t.column(cx+x,cz+z,top-1);
  }
  t.b.set(cx+x,top,cz+z,wall?t.M.frame:t.M.roof);
 }
 octFloor(t,cx,cz,r-2,top+1,t.M.roof);
 t.rect([cx-1,cz-1,cx+1,cz+1],top+2,t.slab);
}
function arch(t,x1,x2,z,y,top,m=t.M.base,depth=1){
 for(let x=x1;x<=x2;x++){
  const offset=Math.min(x-x1,x2-x),h=Math.min(top,y+offset);
  t.b.box(x,h,z,x,top+1,z+depth-1,m);
 }
}
module.exports={oct,edge,line,deck,octFloor,octShell,octRoof,closedTank,rail,arch,AIR};
