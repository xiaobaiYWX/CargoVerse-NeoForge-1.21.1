// Supply one station-local cargo platform without overwriting an edited copy.
const fs=require('node:fs');
const path=require('node:path');
module.exports=function preparePlatform(output,stationPath,sourceOverride){
 if(stationPath==='common')return null;
 const file='cargo_platform.nbt',destination=path.join(output,file);
 const source=sourceOverride?path.resolve(sourceOverride):path.resolve(output,...stationPath.split('/').map(()=>'..'),'common','shared_cargo_platform.nbt');
 let bytes=null;
 if(!fs.existsSync(destination)){
  if(!fs.existsSync(source))throw Error('Missing cargo platform source; provide --platform-template <existing NBT>.');
  bytes=fs.readFileSync(source);
 }
 return {deliver(){
  let status='kept-existing';
  if(!fs.existsSync(destination)){
   fs.mkdirSync(output,{recursive:true});
   try{fs.writeFileSync(destination,bytes,{flag:'wx'});status='copied';}
   catch(error){if(error.code!=='EEXIST')throw error;}
  }
  return {file,structureId:'cargoverse:trade_points/'+stationPath+'/cargo_platform',status};
 }};
};
