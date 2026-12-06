module.exports=({Building},station)=>{
 const kit=require('../../factory-kit.cjs')(Building);
 const create=(...args)=>{
  const t=kit(...args),finish=t.finish;
  t.finish=()=>{
   // Columns outside a clipped deck still need a continuous foundation at Y=4.
   for(const [x,z] of t.p.columns)if(t.b.get(x,4,z)==='air')t.b.set(x,4,z,t.M.base);
   return finish();
  };
  return t;
 };
 return require('./'+station+'.cjs')(create);
};
