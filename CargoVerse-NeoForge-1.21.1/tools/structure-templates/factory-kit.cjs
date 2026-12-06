// Small structural primitives; each station supplies its own plan, circulation and silhouette.
module.exports=function(Building){
 const slab='polished_andesite_slab[type=bottom,waterlogged=false]';
 return function create(id,title,w,d,notes,style={}){
  const M={base:'stone_bricks',floor:'smooth_stone',frame:'polished_deepslate',wall:'white_terracotta',color:'cyan_terracotta',roof:'polished_andesite',glass:'light_gray_stained_glass',...style};
  const b=new Building(id,title,w,d,notes);b.floorY=4;b.floorDescription='主甲板 Y=4；主体单层';
  const p=b.plan={id,title,w,d,floorY:4,floor:[[1,1,w-2,d-2]],columns:[],gridX:[],gridZ:[],zones:[],routes:[],reserves:[],stairs:[],levels:b.floorDescription,notes};
  const paths=[],stairRuns=[];
  const rect=(r,y,m)=>b.box(r[0],y,r[1],r[2],y,r[3],m);
  const ring=(r,y,m,gap=()=>false)=>{for(let x=r[0];x<=r[2];x++)for(let z=r[1];z<=r[3];z++)if((x===r[0]||x===r[2]||z===r[1]||z===r[3])&&!gap(x,z))b.set(x,y,z,m);};
  const box=(r,y1,y2,m)=>b.box(r[0],y1,r[1],r[2],y2,r[3],m);
  const grid=(a,c,step=6)=>{const xs=[];for(let x=a;x<c;x+=step)xs.push(x);xs.push(c);return xs;};
  const column=(x,z,h=10,bottom=5)=>{b.box(x,0,z,x,3,z,M.base);b.box(x,bottom,z,x,h,z,M.frame);if(!p.columns.some(v=>v[0]===x&&v[1]===z))p.columns.push([x,z]);};
  const wall=(r,top=10,bottom=5,material=M.wall)=>{box(r,bottom,top-1,material);rect(r,bottom,M.base);if(top-bottom>3)rect(r,bottom+1,M.color);};
  const frame=(r,h=10,step=6)=>{const xs=grid(r[0],r[2],step),zs=grid(r[1],r[3],step);for(const x of xs)for(const z of zs)if(x===r[0]||x===r[2]||z===r[1]||z===r[3])column(x,z,h);ring(r,h,M.frame);};
  const room=(r,top=11,step=6)=>{wall([r[0],r[1],r[2],r[1]],top);wall([r[0],r[3],r[2],r[3]],top);wall([r[0],r[1],r[0],r[3]],top);wall([r[2],r[1],r[2],r[3]],top);frame(r,top-1,step);};
  const door=(r,y=5,h=3)=>{box(r,y,y+h-1,'air');rect(r,y+h,M.frame);};
  const win=(r,y=7,h=2,m=M.glass)=>box(r,y,y+h-1,m);
  const flat=(r,y=11)=>{rect(r,y,M.roof);ring(r,y+1,slab);};
  const gable=(r,eave=11,rise=3,glass=false,closed=true)=>{
   const mid=(r[0]+r[2])/2,half=(r[2]-r[0])/2;
   for(let x=r[0];x<=r[2];x++){
    const y=eave+Math.floor(rise*(1-Math.abs(x-mid)/half));
    for(let z=r[1];z<=r[3];z++){
     const edge=z===r[1]||z===r[3]||x===r[0]||x===r[2],rib=(z-r[1]-1)%5===0;
     const m=edge||rib?M.frame:glass?M.glass:M.roof;
     b.set(x,y-1,z,m);b.set(x,y,z,edge||rib?M.frame:glass?M.glass:slab);
    }
    if(closed&&x>r[0]&&x<r[2])for(const z of [r[1]+1,r[3]-1])b.box(x,eave-1,z,x,y-2,z,M.wall);
   }
  };
  const shed=(r,front=11,back=15,closed=true)=>{
   for(let z=r[1];z<=r[3];z++){
    const y=front+Math.floor((back-front)*(z-r[1])/(r[3]-r[1]));
    for(let x=r[0];x<=r[2];x++){b.set(x,y-1,z,M.roof);b.set(x,y,z,x===r[0]||x===r[2]||z===r[1]||z===r[3]?M.frame:slab);}
    if(closed&&z>r[1]&&z<r[3])for(const x of [r[0]+1,r[2]-1])b.box(x,front-1,z,x,y-2,z,M.wall);
   }
   if(closed)box([r[0]+1,r[3]-1,r[2]-1,r[3]-1],front-1,back-2,M.wall);
  };
  const floor=(r,y)=>rect(r,y,M.floor);
  const stairs=(r,lo,hi,dir='south')=>{
   p.stairs.push([...r,lo,hi,dir]);stairRuns.push([...r,lo,hi,dir]);
   for(let n=0;n<=hi-lo;n++){
    const y=lo+n,x=dir==='east'?r[0]+n:dir==='west'?r[2]-n:null,z=dir==='south'?r[1]+n:dir==='north'?r[3]-n:null;
    const row=x===null?[r[0],z,r[2],z]:[x,r[1],x,r[3]];
    box(row,Math.min(0,lo),y,M.base);rect(row,y,`stone_brick_stairs[facing=${dir},half=bottom,shape=straight,waterlogged=false]`);
    if(x===null)for(const xx of [r[0]-1,r[2]+1]){b.set(xx,y,z,M.frame);b.set(xx,y+1,z,'iron_bars');}
    else for(const zz of [r[1]-1,r[3]+1]){b.set(x,y,zz,M.frame);b.set(x,y+1,zz,'iron_bars');}
   }
  };
  const tank=(cx,cz,r,top,bottom=4)=>{
   const inside=(x,z)=>Math.abs(x)<=r&&Math.abs(z)<=r&&Math.abs(x)+Math.abs(z)<=2*r-2;
   for(let x=-r;x<=r;x++)for(let z=-r;z<=r;z++)if(inside(x,z)){
    const edge=[[1,0],[-1,0],[0,1],[0,-1]].some(([dx,dz])=>!inside(x+dx,z+dz));
    b.set(cx+x,bottom,cz+z,M.base);if(edge){b.box(cx+x,bottom+1,cz+z,cx+x,top-1,cz+z,x===0||z===0?M.frame:M.wall);b.set(cx+x,bottom+3,cz+z,M.color);}
    b.set(cx+x,top,cz+z,M.roof);
   }
   rect([cx-r+2,cz-r+2,cx+r-2,cz+r-2],top+1,slab);
  };
  const funnel=(cx,cz,r,low,high,supports=true)=>{for(let y=low;y<=high;y++){const a=1+Math.floor((r-1)*(y-low)/(high-low));ring([cx-a,cz-a,cx+a,cz+a],y,M.roof);}if(supports)for(const x of [cx-r,cx+r])for(const z of [cz-r,cz+r])column(x,z,high-1);};
  const zone=(label,r)=>p.zones.push([label,r]);
  const path=(r,y=4)=>{paths.push([r,y]);if(y===4)p.routes.push(r);else if(p.upper)p.upper.routes.push(r);};
  const reserve=(label,r,h=3,y=4)=>{p.reserves.push([label,r,h,y]);b.reserved.push({label,min:[r[0],y+1,r[1]],max:[r[2],y+h,r[3]]});};
  const levels=text=>{p.levels=text;b.floorDescription=text;};
  const upper=(y,rects)=>{p.upper={floor:rects,columns:[],zones:[],routes:[],reserves:[],stairs:[],levels:`检修层地面 Y=${y}`};};
  const entrance=(x1,x2)=>{rect([x1,0,x2,0],4,M.floor);p.floor.push([x1,0,x2,0]);b.entrance=`north (-Z), X=${x1}..${x2}, deck Y=4`;};
  for(let x=1;x<w-1;x++)for(let z=1;z<d-1;z++){
   const edge=x===1||z===1||x===w-2||z===d-2;b.set(x,4,z,edge?M.roof:M.floor);
   if(edge||x%6===3||z%6===3)b.box(x,2,z,x,3,z,M.base);
   if(x%6===3&&z%6===3)b.box(x,0,z,x,1,z,M.frame);
  }
  const finish=()=>{
   // Only authored routes, stairs and equipment reserves are checked; no world simulation.
   for(const [key,v] of [...b.blocks])if(v==='iron_bars'){
    const [x,y,z]=key.split(',').map(Number);b.set(x,y,z,`iron_bars[${Object.entries({north:[0,-1],east:[1,0],south:[0,1],west:[-1,0]}).map(([side,[dx,dz]])=>`${side}=${b.get(x+dx,y,z+dz)!=='air'}`).join(',')},waterlogged=false]`);
   }
   const walk=(r,y)=>{for(let x=r[0];x<=r[2];x++)for(let z=r[1];z<=r[3];z++){
    if(b.get(x,y,z)==='air')throw Error(`${id} ${title}: missing floor ${x},${y},${z}`);
    for(let h=1;h<=2;h++)if(b.get(x,y+h,z)!=='air')throw Error(`${id} ${title}: blocked route ${x},${y+h},${z}`);
   }};
   paths.forEach(([r,y])=>walk(r,y));
   for(const [x1,z1,x2,z2,lo,hi,dir] of stairRuns)for(let n=0;n<=hi-lo;n++)walk(dir==='east'?[x1+n,z1,x1+n,z2]:dir==='west'?[x2-n,z1,x2-n,z2]:dir==='north'?[x1,z2-n,x2,z2-n]:[x1,z1+n,x2,z1+n],lo+n);
   for(const a of b.reserved)for(let x=a.min[0];x<=a.max[0];x++)for(let y=a.min[1];y<=a.max[1];y++)for(let z=a.min[2];z<=a.max[2];z++)if(b.get(x,y,z)!=='air')throw Error(`${id} ${title}: occupied reserve ${a.label} ${x},${y},${z}`);
   p.gridX=[...new Set(p.columns.map(c=>c[0]))].sort((a,c)=>a-c);p.gridZ=[...new Set(p.columns.map(c=>c[1]))].sort((a,c)=>a-c);return b;
  };
  return {b,p,M,slab,rect,ring,box,grid,column,wall,frame,room,door,win,flat,gable,shed,floor,stairs,tank,funnel,zone,path,reserve,levels,upper,entrance,finish};
 };
};
