const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path'),cp=require('node:child_process');
const E=require('./engine'),G=require('./exporter');
const project=path.resolve(__dirname,'../..'),out=path.join(project,'build/particle-editor-check');
fs.mkdirSync(out,{recursive:true});
let count=0;
for(const key of Object.keys(E.presets)){
  const s=E.validate(E.defaults(key)),a=E.simulation(s),b=E.simulation(s);
  for(let i=0;i<s.duration+s.lifetime;i++){a.step();b.step();assert.deepEqual(a.particles,b.particles);assert.ok(a.particles.every(p=>[p.x,p.y,p.z,p.vx,p.vy,p.vz].every(Number.isFinite)));}
  assert.equal(a.particles.length,0);count++;
  const files=G.sources(s);assert.equal(Object.keys(files).filter(n=>n.endsWith('.java')).length,5);
  assert.deepEqual(E.validate(JSON.parse(files['editor-project.json'])),s);
  for(const [name,data] of Object.entries(files)){if(name.endsWith('.java')){const target=path.join(out,key,name);fs.mkdirSync(path.dirname(target),{recursive:true});fs.writeFileSync(target,data);}}
}
for(const shape of ['point','disk','box']){
  const s={...E.defaults(),shape,radius:.5},r=E.random(9);for(let i=0;i<50;i++){const p=E.spawn(s,r);if(shape==='disk')assert.ok(Math.hypot(p.x,p.z)<=.5+1e-12);if(shape==='box')assert.ok([p.x,p.y,p.z].every(x=>Math.abs(x)<=.5));if(shape==='point')assert.deepEqual([p.x,p.y,p.z],[0,0,0]);}
}
assert.equal(E.curve(0,1,0,0),0);assert.equal(E.curve(0,1,0,.5),1);assert.equal(E.curve(0,1,0,1),0);
const continuous=E.simulation({...E.defaults(),rate:30,duration:4});for(let i=0;i<4;i++)continuous.step();assert.equal(continuous.particles.length,6);
const burst=E.simulation({...E.defaults(),mode:'burst',burst:17});burst.step();burst.step();assert.equal(burst.particles.length,17);
for(const invalid of [{namespace:'bad/path'},{package:'foo.class'},{name:'a;evil'},{lifetime:0},{rate:Infinity},{frames:2},{image:'https://example.com/a.png'},{texture:'custom'}])assert.throws(()=>E.validate({...E.defaults(),...invalid}));
console.log(`PASS: ${count} presets, simulation determinism/lifecycle, spawn bounds, curves, emitter counts, validation and source package structure.`);
if(process.argv.includes('--compile')){
  const jdk=process.env.JAVA_HOME||'C:/Program Files/Java/jdk-21.0.10';
  const list=fs.readFileSync(path.join(project,'build/moddev/clientLegacyClasspath.txt'),'utf8').split(/\r?\n/).filter(p=>p&&fs.existsSync(p));
  // Compile against Minecraft/NeoForge dependencies, not CargoVerse classes or Create.
  const classpath=list.filter(p=>!p.includes('CargoVerse')&&!/create|sable|aeronautics/i.test(path.basename(p)));
  for(const name of ['neoforge-21.1.233.jar','neoforge-21.1.233-merged.jar']){const p=path.join(project,'build/moddev/artifacts',name);if(fs.existsSync(p))classpath.push(p);}
  const javaFiles=fs.readdirSync(out,{recursive:true}).filter(p=>p.endsWith('.java')).map(p=>path.join(out,p));
  const checks=[];
  for(const key of Object.keys(E.presets)){
    const s=E.defaults(key),N=s.name,dir=path.join(out,key,'src/main/java',s.package.replaceAll('.','/')),file=path.join(dir,N+'Check.java');
    fs.writeFileSync(file,`package ${s.package}; public class ${N}Check { public static void main(String[] args) { var r=new ${N}Motion.Random(${s.seed}); for(int i=0;i<5;i++){double[] p=${N}Motion.spawn(r);for(int j=0;j<17;j++)${N}Motion.advance(p);for(double v:p)System.out.println(v);} } }`);checks.push({s,N});if(!javaFiles.includes(file))javaFiles.push(file);
  }
  const classes=path.join(out,'classes');fs.mkdirSync(classes,{recursive:true});
  const quote=s=>'"'+s.replaceAll('\\','/')+'"';
  const args=['-encoding','UTF-8','--release','21','-proc:none','-classpath',quote(classpath.join(path.delimiter)),'-d',quote(classes),...javaFiles.map(quote)];
  const argFile=path.join(out,'javac.args');fs.writeFileSync(argFile,args.join('\n'));
  const result=cp.spawnSync(path.join(jdk,'bin/javac.exe'),['@'+argFile],{encoding:'utf8'});if(result.status!==0){console.error(result.stdout,result.stderr);process.exit(1);}
  for(const {s,N} of checks){
    const r=cp.spawnSync(path.join(jdk,'bin/java.exe'),['-cp',classes,s.package+'.'+N+'Check'],{encoding:'utf8'});assert.equal(r.status,0,r.stderr);
    const values=r.stdout.trim().split(/\s+/).map(Number),rng=E.random(s.seed),expected=[];for(let i=0;i<5;i++){const p=E.spawn(s,rng);for(let j=0;j<17;j++)E.advance(s,p);expected.push(p.x,p.y,p.z,p.vx,p.vy,p.vz);}
    expected.forEach((v,i)=>assert.ok(Math.abs(v-values[i])<1e-10,`Java/JS mismatch ${N}: ${i}`));
  }
  console.log('PASS: 25 generated Java source files compile against NeoForge 1.21.1; Java/JS trajectories agree for all 5 presets.');
}
