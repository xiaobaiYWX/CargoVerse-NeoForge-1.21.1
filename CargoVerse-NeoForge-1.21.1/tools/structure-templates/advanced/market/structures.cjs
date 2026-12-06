module.exports=({Building},station)=>{
 const kit=require('../../factory-kit.cjs')(Building);
 const create=(...args)=>{
  const t=kit(...args),finish=t.finish;
  t.finish=()=>{
   for(const [x,z] of t.p.columns)if(t.b.get(x,4,z)==='air')t.b.set(x,4,z,t.M.base);
   if(t.p.upper){t.p.upper.reserves=t.p.reserves.filter(r=>r[3]!==4);t.p.reserves=t.p.reserves.filter(r=>r[3]===4);}
   return finish();
  };
  return t;
 };
 return require('./'+station+'.cjs')(create);
};
