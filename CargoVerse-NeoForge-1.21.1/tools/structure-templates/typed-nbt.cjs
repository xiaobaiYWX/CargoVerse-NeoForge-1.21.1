// Lossless typed NBT edits: retain numeric tag widths, lists, arrays and unknown fields.
const zlib = require('node:zlib');
const assert = require('node:assert/strict');
function read(compressed) {
 const b=zlib.gunzipSync(compressed);let o=0;
 const number=(method,n)=>{const v=b[method](o);o+=n;return v;};
 const str=()=>{const n=number('readUInt16BE',2),v=b.toString('utf8',o,o+n);o+=n;return v;};
 function value(type){
  if(type===10){const v={};for(let t=number('readUInt8',1);t;t=number('readUInt8',1)){const k=str();v[k]={type:t,value:value(t)};}return v;}
  if(type===9){const child=number('readUInt8',1),n=number('readInt32BE',4);assert(n>=0&&n<=b.length);return {type:child,values:Array.from({length:n},()=>value(child))};}
  if(type===8)return str();
  if([7,11,12].includes(type)){const n=number('readInt32BE',4);assert(n>=0&&n<=b.length);return Array.from({length:n},()=>value({7:1,11:3,12:4}[type]));}
  const spec={1:['readInt8',1],2:['readInt16BE',2],3:['readInt32BE',4],4:['readBigInt64BE',8],5:['readFloatBE',4],6:['readDoubleBE',8]}[type];
  assert(spec,'Unknown tag '+type);return number(...spec);
 }
 const type=number('readUInt8',1),name=str(),root={type,name,value:value(type)};assert.equal(o,b.length);return root;
}
function write(root){
 const number=(method,n,v)=>{const b=Buffer.alloc(n);b[method](v);return b;};
 const str=s=>{const b=Buffer.from(s,'utf8');return Buffer.concat([number('writeUInt16BE',2,b.length),b]);};
 function value(type,v){
  if(type===10)return Buffer.concat([...Object.entries(v).map(([k,t])=>Buffer.concat([Buffer.from([t.type]),str(k),value(t.type,t.value)])),Buffer.from([0])]);
  if(type===9)return Buffer.concat([Buffer.from([v.type]),number('writeInt32BE',4,v.values.length),...v.values.map(x=>value(v.type,x))]);
  if(type===8)return str(v);
  if([7,11,12].includes(type))return Buffer.concat([number('writeInt32BE',4,v.length),...v.map(x=>value({7:1,11:3,12:4}[type],x))]);
  const spec={1:['writeInt8',1],2:['writeInt16BE',2],3:['writeInt32BE',4],4:['writeBigInt64BE',8],5:['writeFloatBE',4],6:['writeDoubleBE',8]}[type];
  assert(spec,'Unknown tag '+type);return number(...spec,v);
 }
 return zlib.gzipSync(Buffer.concat([Buffer.from([root.type]),str(root.name),value(root.type,root.value)]),{level:9});
}
module.exports={read,write};
