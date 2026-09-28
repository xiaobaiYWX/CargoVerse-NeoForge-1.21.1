const H=require('../field-frontier-aquaculture/helpers.cjs');
function hip(t,r,y,rise=3){
 for(let x=r[0];x<=r[2];x++)for(let z=r[1];z<=r[3];z++){
  const h=y+Math.min(rise,Math.floor(Math.min(x-r[0],r[2]-x,z-r[1],r[3]-z)/2));
  t.b.set(x,h-1,z,t.M.roof);t.b.set(x,h,z,t.M.roof);
 }
}
function canopy(t,r,y=11){
 for(const x of [r[0]+1,r[2]-1])for(const z of [r[1]+1,r[3]-1])t.column(x,z,y-1);
 t.flat(r,y);t.ring([r[0]+1,r[1]+1,r[2]-1,r[3]-1],y-1,t.M.frame);
}
function highWindow(t,r,bottom,top){
 for(const x of [r[0],r[2]])t.box([x,r[1],x,r[3]],bottom,top-1,t.M.glass);
 for(const z of [r[1],r[3]])t.box([r[0],z,r[2],z],bottom,top-1,t.M.frame);
 t.ring(r,top-1,t.M.frame);H.pitched(t,[r[0]-1,r[1]-1,r[2]+1,r[3]+1],top,1);
}
function closedLean(t,r,low,high,riseEast=true){
 H.lean(t,r,low,high,riseEast);
 for(let x=r[0]+1;x<r[2];x++){
  const y=low+Math.round((high-low)*(riseEast?x-r[0]:r[2]-x)/(r[2]-r[0]));
  for(const z of [r[1]+1,r[3]-1])for(let h=low-1;h<y-1;h++)if(t.b.get(x,h,z)==='air')t.b.set(x,h,z,t.M.wall);
 }
}
function dogleg(t,x,z,lo,mid,hi,linkX){
 if(mid-lo!==hi-mid)throw Error('Dogleg flights must have equal rises');
 const n=mid-lo+1,lower=[x-1,z+n-1,x+9,z+n+3],upper=[linkX,z-5,x+9,z-1];
 t.floor(lower,mid);H.rail(t,lower,mid+1,(xx,zz)=>zz===lower[1]&&((xx>=x&&xx<=x+2)||(xx>=x+6&&xx<=x+8)));
 for(const xx of [x-1,x+9])t.column(xx,z+n+3,mid-1);
 t.floor(upper,hi);H.rail(t,upper,hi+1,(xx,zz)=>xx===linkX||(zz===z-1&&xx>=x+6&&xx<=x+8));
 t.column(x+9,z-5,hi-1);
 t.stairs([x,z,x+2,z+n-1],lo,mid);t.stairs([x+6,z,x+8,z+n-1],mid,hi,'north');
 t.path([x,z+n,x+8,z+n+2],mid);
 return {lower,upper,doorZ:[z-4,z-2],approach:[x,z-1,x+2,z-1],topPath:[linkX+1,z-4,x+8,z-2]};
}
module.exports={...H,hip,canopy,highWindow,dogleg,closedLean};
