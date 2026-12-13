// Run: node test.cjs (no dependencies).
const assert = require('node:assert/strict');
const E = require('./engine.js');
const {zip,crc32} = require('./zip.js');
async function main(){
  let samples=0;
  for(const type of Object.keys(E.presets))for(const direction of ['up','down','left','right'])for(const cycles of [0,1,4]){
    const s={...E.defaults(type),direction,cycles,warp:1,scale:8}, sample=E.createSampler(s);
    for(const [x,y,t] of [[0,0,0],[0.137,0.687,0.123],[0.9,0.21,0.99999]]){
      const n=sample(x,y,t);
      for(const value of [sample(x+1,y,t),sample(x,y+1,t),sample(x,y,t+1)])assert.ok(Math.abs(n-value)<1e-10,`${type} periodicity`);
      samples++;
    }
    // Check continuous wrap, not just normalized t=0 and t=1 equality.
    assert.ok(Math.abs(sample(.17,.39,1-1e-8)-sample(.17,.39,1e-8))<0.001);
    assert.deepEqual(E.frame(s,0),E.frame(s,s.frames));
  }
  for(const type of Object.keys(E.presets))for(const size of [16,32,64]){
    const s={...E.defaults(type),size},a=E.frame(s,3),b=E.frame(s,3);
    assert.equal(a.length,size*size*4);assert.deepEqual(a,b);assert.notDeepEqual(a,E.frame({...s,seed:s.seed+1},3));
    assert.ok(a.every((v,i)=>i%4!==3 || v===255));
    const palette=new Set();for(let i=0;i<a.length;i+=4)palette.add(`${a[i]},${a[i+1]},${a[i+2]}`);assert.ok(palette.size<=s.levels);
  }
  assert.throws(()=>E.validate({...E.defaults(),frames:0}));assert.throws(()=>E.validate({...E.defaults(),cycles:1.5}));assert.throws(()=>E.validate({...E.defaults(),colors:['oops']}));
  assert.deepEqual(E.metadata(E.defaults()),{animation:{frametime:2,interpolate:false}});
  let combinations=0;
  for(const algorithm of Object.keys(E.algorithms))for(const shape of Object.keys(E.shapes))for(const direction of ['up','down','left','right']){
    const s={...E.defaults('custom'),algorithm,shape,direction,size:16,octaves:4,persistence:.7,warp:1,cycles:4},sample=E.createSampler(s);
    for(const [x,y,t] of [[0,0,0],[.137,.687,.123],[-.4,1.3,.99999]]){
      const a=sample(x,y,t);assert.ok(Number.isFinite(a)&&a>=0&&a<=1);
      for(const b of [sample(x+1,y,t),sample(x,y+1,t),sample(x,y,t+1)])assert.ok(Math.abs(a-b)<1e-9,`${algorithm}/${shape} periodicity`);
    }
    for(const t of [0,.13,.71]){
      assert.ok(Math.abs(sample(1-1e-8,.39,t)-sample(1e-8,.39,t))<.001,`${algorithm} spatial wrap`);
      assert.ok(Math.abs(sample(.17,.39,1-1e-8)-sample(.17,.39,1e-8))<.001,`${algorithm} temporal wrap`);
    }
    assert.deepEqual(E.frame(s,0),E.frame(s,s.frames));
    assert.deepEqual(E.frame(s,3),E.frame({...s,type:'water'},3),'preset identity must not affect generation');
    assert.deepEqual(E.frame(s,3),E.frame(E.validate(JSON.parse(JSON.stringify(s))),3),'recipe roundtrip');
    combinations++;
  }
  const crypto=require('node:crypto'),hash=b=>crypto.createHash('sha256').update(b).digest('hex');
  const oldHashes={water:'8783f7f21376f5d53f62136a4aef6922eca53bcbfa67e05c9a2609e660cd59ed',lava:'aadf76474d2399259cdedcacbc9e90710c03fc3a914eb6ca89ed83c0c6897b3f',energy:'211d962331a6e6f7fae6214d7b607a82c667fff1a4407f81b0e202f1f505dc19',clouds:'a881c0bc50bb06ccf654a86820d53ea7da04e289fe670eb9c36e18455da9317c',pipe:'3ccd0ae441f0a5c923c754df205f46b14f586bf6e916d7ffb8d4343928138f8b',scan:'7932d974f6a110ac610c0983d0a1151fe2381499bc8981f8a9fbc19fe886899f'};
  for(const [type,expected] of Object.entries(oldHashes)){
    const old={...E.defaults(type),version:1};for(const k of ['algorithm','shape','shapeScale','octaves','persistence'])delete old[k];
    const migrated=E.validate(old);assert.equal(migrated.version,2);assert.equal(hash(E.frame(migrated,7)),expected,'legacy appearance: '+type);
  }
  for(const algorithm of Object.keys(E.algorithms))for(const shape of Object.keys(E.shapes)){
    const base={...E.defaults('custom'),algorithm,shape,warp:.7,amplitude:.8};
    const frames=[1,3,16].map(shapeScale=>E.frame({...base,shapeScale},5));
    if(shape==='raw')assert.deepEqual(frames[0],frames[1],'raw ignores shape scale');
    else assert.notDeepEqual(frames[0],frames[1],algorithm+'/'+shape+' independent shape scale');
    for(const shapeScale of [1,3,16]){
      const config={...base,shapeScale},sample=E.createSampler(config);
      for(const [x,y,t] of [[.137,.687,.123],[-.4,1.3,.71]]){
        for(const other of [sample(x+1,y,t),sample(x,y+1,t),sample(x,y,t+1)])assert.ok(Math.abs(sample(x,y,t)-other)<1e-8,'shape scale periodicity');
        assert.ok(Math.abs(sample(1-1e-9,y,t)-sample(1e-9,y,t))<.001,'shape scale spatial continuity');
        assert.ok(Math.abs(sample(x,y,1-1e-9)-sample(x,y,1e-9))<.001,'shape scale time continuity');
      }
      assert.deepEqual(E.frame(config,5),E.frame(E.validate(JSON.parse(JSON.stringify(config))),5));
    }
    const old={...base};delete old.shapeScale;
    assert.equal(E.validate(old).shapeScale,['ripple','filaments','bands','scan'].includes(shape)?old.scale:1);
  }
  const band={...E.defaults(),shape:'bands',amplitude:0,contrast:.5,shapeScale:5,warp:0};
  const raw=E.createSampler({...band,shape:'raw'}),shaped=E.createSampler(band);
  for(const y of [.13,.31,.67]){
    const n=(raw(.17,y,.2)-.5)/(.5*band.contrast);
    assert.ok(Math.abs(shaped(.17,y,.2)-(.5+(.27*Math.sin(2*Math.PI*5*(y-.2))+n*.4)*band.contrast))<1e-10,'shape frequency separate from noise');
  }
  for(const shapeScale of [0,17,1.5,null,NaN])assert.throws(()=>E.validate({...E.defaults(),shapeScale}));
  console.log('PASS: independent shaping scale, all 28 algorithm/shape pairs at 3 densities, continuity, recipe migration and validation.');
  // Repetition must sample the identical material, not regenerate a denser noise field.
  for(const algorithm of Object.keys(E.algorithms))for(const shape of Object.keys(E.shapes))for(const direction of ['up','down','left','right']){
    const base={...E.defaults('custom'),algorithm,shape,direction,warp:.7,shapeScale:3},original=E.createSampler(base);
    for(const tileRepeat of [2,3,8]){
      const settings={...base,tileRepeat},repeated=E.createSampler(settings);
      for(const [x,y,t] of [[.137,.687,.123],[-.4,1.3,.71]]){
        assert.ok(Math.abs(repeated(x,y,t)-original(x*tileRepeat,y*tileRepeat,t))<1e-10,'identical scaled material');
        for(const b of [repeated(x+1,y,t),repeated(x,y+1,t),repeated(x,y,t+1),repeated(x+1/tileRepeat,y,t)])assert.ok(Math.abs(repeated(x,y,t)-b)<1e-8,'repeat seamless');
        assert.ok(Math.abs(repeated(1-1e-10,y,t)-repeated(1e-10,y,t))<.001,'repeat spatial continuity');
        assert.ok(Math.abs(repeated(x,y,1-1e-10)-repeated(x,y,1e-10))<.001,'repeat time continuity');
      }
      assert.deepEqual(E.frame(settings,5),E.frame(E.validate(JSON.parse(JSON.stringify(settings))),5),'repeat recipe roundtrip');
    }
    const legacy={...base};delete legacy.tileRepeat;
    assert.equal(E.validate(legacy).tileRepeat,1);
    assert.deepEqual(E.frame(legacy,5),E.frame(base,5),'legacy repeat appearance');
  }
  for(const tileRepeat of [0,9,1.5,NaN,null])assert.throws(()=>E.validate({...E.defaults(),tileRepeat}));
  console.log('PASS: whole-material repetition at 2/3/8, all algorithm/shape/direction combinations, spatial/time continuity and legacy recipes.');
  const signatures=new Set();
  for(const algorithm of Object.keys(E.algorithms)){
    const s={...E.defaults('custom'),algorithm};signatures.add(hash(E.frame(s,3)));
    assert.notDeepEqual(E.frame(s,3),E.frame({...s,seed:99},3));
    assert.notDeepEqual(E.frame(s,3),E.frame({...s,octaves:1},3));
    assert.notDeepEqual(E.frame(s,3),E.frame({...s,persistence:.9},3));
    assert.deepEqual(E.frame({...s,octaves:1,persistence:.1},3),E.frame({...s,octaves:1,persistence:.9},3));
  }
  assert.equal(signatures.size,4,'algorithms must yield distinct images');
  for(const invalid of [{algorithm:'constructor'},{shape:'unknown'},{octaves:0},{persistence:NaN},{version:3}])assert.throws(()=>E.validate({...E.defaults(),...invalid}));
  const entries=[{name:'texture.png',data:new Uint8Array([1,2,3])},{name:'使用说明.txt',data:new TextEncoder().encode('CargoVerse 无缝贴图')}];
  const result=Buffer.from(await zip(entries).arrayBuffer());let offset=0;
  for(const entry of entries){
    assert.equal(result.readUInt32LE(offset),0x04034b50);assert.equal(result.readUInt32LE(offset+14),crc32(entry.data));
    const length=result.readUInt16LE(offset+26),size=result.readUInt32LE(offset+18);assert.equal(result.subarray(offset+30,offset+30+length).toString(),entry.name);
    assert.deepEqual(result.subarray(offset+30+length,offset+30+length+size),Buffer.from(entry.data));offset+=30+length+size;
  }
  assert.equal(result.readUInt32LE(offset),0x02014b50);assert.equal(result.readUInt32LE(result.length-22),0x06054b50);assert.equal(result.readUInt16LE(result.length-12),entries.length);
  console.log(`PASS: ${samples} periodicity samples, 72 loop checks, 18 pixel/determinism checks, validation, metadata and ZIP integrity.`);
  console.log(`PASS: ${combinations} algorithm/shape/direction combinations, independent preset identity, recipe roundtrip, 6 legacy pixel hashes, noise parameter effects.`);
}
main().catch(e=>{console.error(e);process.exitCode=1;});
