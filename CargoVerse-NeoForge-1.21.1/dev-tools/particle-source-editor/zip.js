/* Small dependency-free ZIP writer (STORE, UTF-8, CRC32). */
(function(root) {
  const table = Uint32Array.from({length:256},(_,n)=>{for(let k=0;k<8;k++) n=n&1?0xedb88320^(n>>>1):n>>>1; return n>>>0;});
  function crc32(bytes) { let n=0xffffffff; for(const b of bytes) n=table[(n^b)&255]^(n>>>8); return (n^0xffffffff)>>>0; }
  function zip(entries) {
    const local=[],central=[]; let offset=0, centralSize=0;
    for(const entry of entries) {
      const name=new TextEncoder().encode(entry.name), data=entry.data, crc=crc32(data);
      const header=new Uint8Array(30+name.length), h=new DataView(header.buffer);
      h.setUint32(0,0x04034b50,true); h.setUint16(4,20,true); h.setUint16(6,0x800,true); h.setUint16(12,33,true);
      h.setUint32(14,crc,true); h.setUint32(18,data.length,true); h.setUint32(22,data.length,true); h.setUint16(26,name.length,true); header.set(name,30);
      const record=new Uint8Array(46+name.length), r=new DataView(record.buffer);
      r.setUint32(0,0x02014b50,true); r.setUint16(4,20,true); r.setUint16(6,20,true); r.setUint16(8,0x800,true); r.setUint16(14,33,true);
      r.setUint32(16,crc,true); r.setUint32(20,data.length,true); r.setUint32(24,data.length,true); r.setUint16(28,name.length,true); r.setUint32(42,offset,true); record.set(name,46);
      local.push(header,data); central.push(record); offset+=header.length+data.length; centralSize+=record.length;
    }
    const end=new Uint8Array(22), e=new DataView(end.buffer);
    e.setUint32(0,0x06054b50,true); e.setUint16(8,entries.length,true); e.setUint16(10,entries.length,true); e.setUint32(12,centralSize,true); e.setUint32(16,offset,true);
    return new Blob([...local,...central,end],{type:'application/zip'});
  }
  if(typeof module!=='undefined') module.exports={zip,crc32}; else root.TextureZip={zip,crc32};
})(globalThis);
