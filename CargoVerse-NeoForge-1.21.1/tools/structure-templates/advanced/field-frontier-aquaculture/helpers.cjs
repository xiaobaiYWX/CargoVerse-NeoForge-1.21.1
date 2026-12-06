const shared=require('../environment-salvage-phase/helpers.cjs');
function pitched(t,r,eave,rise,{material=t.M.roof,glass=false,closed=true,step=6}={}){
 const mid=(r[0]+r[2])/2,half=(r[2]-r[0])/2;
 for(let x=r[0];x<=r[2];x++){
  const y=eave+Math.round(rise*(1-Math.abs(x-mid)/half));
  for(let z=r[1];z<=r[3];z++){
   const rib=z===r[1]||z===r[3]||(z-r[1]-1)%step===0;
   const m=rib?t.M.frame:glass?t.M.glass:material;
   t.b.set(x,y-1,z,m);t.b.set(x,y,z,m);
  }
  if(closed)for(const z of [r[1]+1,r[3]-1])t.b.box(x,eave-1,z,x,y-2,z,glass?t.M.glass:t.M.wall);
 }
}
function lean(t,r,low,high,riseEast=true,material=t.M.roof){
 for(let x=r[0];x<=r[2];x++){
  const y=low+Math.round((high-low)*(riseEast?x-r[0]:r[2]-x)/(r[2]-r[0]));
  for(let z=r[1];z<=r[3];z++){
   t.b.set(x,y-1,z,material);t.b.set(x,y,z,z===r[1]||z===r[3]||(z-r[1]-1)%6===0?t.M.frame:material);
  }
 }
}
function cabin(t,r,eave=12,rise=3){
 const [a,c,d,f]=r,fn=(x,z)=>x>=a&&x<=d&&z>=c&&z<=f&&x-a+z-c>=2&&d-x+z-c>=2&&x-a+f-z>=2&&d-x+f-z>=2;
 const mid=(a+d)/2,half=(d-a)/2;
 for(let x=a;x<=d;x++)for(let z=c;z<=f;z++)if(fn(x,z)){
  const y=eave+Math.floor(rise*(1-Math.abs(x-mid)/half));
  if(shared.edge(fn,x,z)){
   t.b.box(x,5,z,x,y-2,z,t.M.wall);t.b.set(x,5,z,t.M.base);t.b.set(x,6,z,t.M.color);
   if((x===a||x===d)&&z>c+3&&z<f-3)t.b.box(x,8,z,x,9,z,t.M.glass);
  }
  t.b.set(x,y-1,z,t.M.roof);t.b.set(x,y,z,(z-c)%7===0?t.M.frame:t.M.roof);
  if(Math.abs(x-mid)<1.5&&z>c+3&&z<f-3)t.b.set(x,y,z,'blue_terracotta');
 }
 for(const [x,z] of [[a+2,c],[d-2,c],[a,c+2],[d,c+2],[a,f-2],[d,f-2],[a+2,f],[d-2,f]])t.column(x,z,eave+Math.floor(rise*(1-Math.abs(x-mid)/half))-1);
 for(const x of [a,d])for(let z=c+8;z<f-3;z+=8)t.column(x,z,eave-1);
}
function corridor(t,r,top=11){
 t.room(r,top,6);
 for(const z of [r[1],r[3]])t.box([r[0]+1,z,r[2]-1,z],7,top-2,t.M.glass);
 for(const x of [r[0],r[2]])t.box([x,r[1]+1,x,r[3]-1],7,top-2,t.M.glass);
 t.rect(r,top,t.M.glass);t.ring(r,top,t.M.frame);
}
module.exports={...shared,pitched,lean,cabin,corridor};
