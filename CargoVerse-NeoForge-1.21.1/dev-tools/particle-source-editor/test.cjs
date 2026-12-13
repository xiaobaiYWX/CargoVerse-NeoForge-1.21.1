const assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path'),cp=require('node:child_process');
const E=require('./engine'),G=require('./exporter'),B=require('./behavior');
const program=[...B.templates.wave.blocks,...B.templates.pulse.blocks,...B.templates.brake.blocks,{target:'alpha',op:'*=',expression:'1 - t * 0.2',condition:'t > 0.1 and not age == 0'},{target:'rotation',op:'+=',expression:'Math.sin(t * Math.PI) * 45',condition:'true'}];
const sourceSettings=key=>E.validate({...E.defaults(key),behaviors:program});
const project=path.resolve(__dirname,'../..'),out=path.join(project,'build/particle-editor-check');
fs.mkdirSync(out,{recursive:true});
let count=0;
for(const key of Object.keys(E.presets)){
  const s=E.validate(E.defaults(key)),a=E.simulation(s),b=E.simulation(s);
  for(let i=0;i<s.duration+s.lifetime;i++){a.step();b.step();assert.deepEqual(a.particles,b.particles);assert.ok(a.particles.every(p=>[p.x,p.y,p.z,p.vx,p.vy,p.vz].every(Number.isFinite)));}
  assert.equal(a.particles.length,0);count++;
  const files=G.sources(sourceSettings(key));assert.equal(Object.keys(files).filter(n=>n.endsWith('.java')).length,5);
  assert.deepEqual(E.validate(JSON.parse(files['editor-project.json'])),sourceSettings(key));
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
assert.equal(E.validate({...E.defaults(),version:1,behaviors:undefined}).behaviors.length,0);
assert.equal(B.source(B.parse(B.source(program))),B.source(program));
const state={vx:.1,vy:0,vz:0,size:1,alpha:1,rotation:0,age:5,lifetime:20,t:.25};
assert.equal(B.run(B.compile(B.parse('size = 1 / 2;')),state).size,.5);
assert.equal(B.run(B.compile(B.parse('size += 1; size *= 2;')),state).size,4);
assert.equal(B.run(B.compile(B.parse('size *= 2; size += 1;')),state).size,3);
assert.equal(B.run(B.compile(B.parse('if (t >= 0.5) { size = 8; }')),state).size,1);
for(const code of ['while (true) {}','size = window.alert(1);','age = 4;','if (true) { size = 1; alpha = 0; }','size = Math.sin();','size = true;','size = new X();','size = (','if (size) { alpha = 1; }'])assert.throws(()=>B.parse(code));
assert.throws(()=>B.run(B.compile(B.parse('size = 1 / 0;')),state));
assert.throws(()=>B.validate(Array(33).fill(program[0])));
assert.equal(B.run(B.compile(B.parse('size = 99; alpha = -1; vx = 100;')),state).size,8);
console.log('PASS: behavior/source roundtrip, ordered execution, conditions, float semantics, parser rejection, runtime error and bounds.');

const pythonScript = '# Pulse and fade\nsize *= 1 + 0.35 * sin(t * pi * 6)\nif t >= 0.2 and not age == 0:\n    alpha *= 0.5\nrotation += pow(2, 3)';
const pythonBlocks = B.parse(pythonScript);
assert.equal(B.source(B.parse(B.source(pythonBlocks))), B.source(pythonBlocks));
assert.equal(B.run(B.compile(pythonBlocks), state).alpha, .5);
assert.equal(B.run(B.compile(pythonBlocks), state).rotation, 8);
assert.equal(B.run(B.compile(B.parse('if not t >= 0.5:\n    alpha = 0.2')),state).alpha,.2);
assert.equal(B.run(B.compile(B.parse('if False or True and not False:\n    alpha = 0.3')),state).alpha,.3);
assert.equal(B.source(B.parse('size *= 1 + Math.sin(t * Math.PI);')), 'size *= 1 + sin(t * pi)');
assert.equal(B.source(B.parse('size = 1 - (2 - 3)')), 'size = 1 - (2 - 3)');
for(const code of ['if t > 0.5\n    size = 1','if True:\nsize = 1','if True:\n  size = 1','if True:\n    size = 1\n    alpha = 0','if True:','size = 1 // 2','if 0 < t < 1:\n    size = 1','size = 2 ** 3','import os','if True:\n\tsize = 1','if True:\n    if True:\n        size = 1'])assert.throws(()=>B.parse(code),code);
console.log('PASS: Python-like syntax, indentation errors, logical precedence, readable roundtrip and legacy conversion.');
if(process.argv.includes('--compile')){
  const jdk=process.env.JAVA_HOME||'C:/Program Files/Java/jdk-21.0.10';
  const list=fs.readFileSync(path.join(project,'build/moddev/clientLegacyClasspath.txt'),'utf8').split(/\r?\n/).filter(p=>p&&fs.existsSync(p));
  // Compile against Minecraft/NeoForge dependencies, not CargoVerse classes or Create.
  const classpath=list.filter(p=>!p.includes('CargoVerse')&&!/create|sable|aeronautics/i.test(path.basename(p)));
  const properties = fs.readFileSync(path.join(project, 'gradle.properties'), 'utf8');
  const neoVersion = properties.match(/^neo_version\s*=\s*([^\s#]+)/m)?.[1];
  assert.ok(neoVersion, 'Missing neo_version in gradle.properties');
  for (const suffix of ['.jar', '-merged.jar']) {
    const artifact = path.join(project, 'build/moddev/artifacts', `neoforge-${neoVersion}${suffix}`);
    if (fs.existsSync(artifact)) classpath.push(artifact);
  }
  const javaFiles=fs.readdirSync(out,{recursive:true}).filter(p=>p.endsWith('.java')).map(p=>path.join(out,p));
  const checks=[];
  for(const key of Object.keys(E.presets)){
    const s=sourceSettings(key),N=s.name,dir=path.join(out,key,'src/main/java',s.package.replaceAll('.','/')),file=path.join(dir,N+'Check.java');
    fs.writeFileSync(file,`package ${s.package}; public class ${N}Check { public static void main(String[] args) { var r=new ${N}Motion.Random(${s.seed}); for(int i=0;i<5;i++){double[] p=${N}Motion.spawn(r);double[] style=${N}Motion.behavior(p,0);for(int j=1;j<=${Math.min(17,s.lifetime-1)};j++){style=${N}Motion.behavior(p,j);${N}Motion.advance(p);}for(double v:p)System.out.println(v);for(double v:style)System.out.println(v);} } }`);checks.push({s,N});if(!javaFiles.includes(file))javaFiles.push(file);
  }
  const classes=path.join(out,'classes');fs.mkdirSync(classes,{recursive:true});
  const quote=s=>'"'+s.replaceAll('\\','/')+'"';
  const args=['-encoding','UTF-8','--release','21','-proc:none','-classpath',quote(classpath.join(path.delimiter)),'-d',quote(classes),...javaFiles.map(quote)];
  const argFile=path.join(out,'javac.args');fs.writeFileSync(argFile,args.join('\n'));
  const result=cp.spawnSync(path.join(jdk,'bin/javac.exe'),['@'+argFile],{encoding:'utf8'});if(result.status!==0){console.error(result.stdout,result.stderr);process.exit(1);}
  for(const {s,N} of checks){
    const r=cp.spawnSync(path.join(jdk,'bin/java.exe'),['-cp',classes,s.package+'.'+N+'Check'],{encoding:'utf8'});assert.equal(r.status,0,r.stderr);
    const values=r.stdout.trim().split(/\s+/).map(Number),rng=E.random(s.seed),expected=[];for(let i=0;i<5;i++){const p=E.spawn(s,rng);for(let j=0;j<Math.min(17,s.lifetime-1);j++)E.advance(s,p);expected.push(p.x,p.y,p.z,p.vx,p.vy,p.vz,p.size,p.alpha,p.rotation);}
    expected.forEach((v,i)=>assert.ok(Math.abs(v-values[i])<1e-10,`Java/JS mismatch ${N}: ${i}`));
  }
  console.log('PASS: 25 generated Java source files compile against NeoForge 1.21.1; Java/JS trajectories and appearance agree for all 5 presets.');
}
