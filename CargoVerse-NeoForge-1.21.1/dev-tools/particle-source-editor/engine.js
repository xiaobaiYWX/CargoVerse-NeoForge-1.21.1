(function(root){
  'use strict';
  const B=typeof module!=='undefined'?require('./behavior.js'):root.ParticleBehavior;
  const compiled=new WeakMap();
  const fields={
    emission:[['duration','发射时长 / tick',1,400,1],['rate','连续发射 / 个·秒⁻¹',1,100,1],['burst','爆发数量',1,500,1],['radius','发射范围 / 方块',0,2,.05],['speed','速度 / 方块·tick⁻¹',0,.5,.005],['spread','速度随机比例',0,1,.05],['cone','扩散半角 / °',0,180,1],['yaw','方向方位 / °',-180,180,1],['elevation','方向仰角 / °',-90,90,1]],
    life:[['lifetime','粒子寿命 / tick',2,200,1],['accel','竖直加速度 / 方块·tick⁻²',-.03,.03,.001],['drag','每 tick 速度保留',.8,1,.005],['spin','自转 / °·tick⁻¹',-20,20,.5]],
    curves:[['size0','出生尺寸 / 方块',.01,1,.01],['size1','中期尺寸 / 方块',.01,1,.01],['size2','结束尺寸 / 方块',.01,1,.01],['alpha0','出生透明度',0,1,.05],['alpha1','中期透明度',0,1,.05],['alpha2','结束透明度',0,1,.05]]
  };
  const base={version:1,namespace:'cargoverse',package:'cn.or15.cargoverse.generated.particle',name:'Steam',id:'steam',mode:'continuous',shape:'disk',duration:100,rate:28,burst:60,radius:.12,speed:.055,spread:.3,cone:18,yaw:0,elevation:90,lifetime:48,accel:.001,drag:.97,spin:1,size0:.12,size1:.45,size2:.65,alpha0:0,alpha1:.65,alpha2:0,color0:'#c7eff1',color1:'#768f9c',texture:'soft',fullbright:false,seed:2084,image:null,columns:1,rows:1,frames:1};
  const presets={
    steam:{title:'蒸汽喷口',subtitle:'STEAM',config:{}},
    sparks:{title:'焊接火花',subtitle:'SPARKS',config:{name:'Sparks',id:'sparks',mode:'burst',texture:'spark',burst:90,speed:.17,spread:.7,cone:65,lifetime:24,accel:-.012,drag:.98,size0:.06,size1:.04,size2:.01,alpha0:1,alpha1:1,color0:'#fff3a6',color1:'#ff6524',fullbright:true,spin:8}},
    energy:{title:'能量浮游',subtitle:'ENERGY',config:{name:'Energy',id:'energy',shape:'box',radius:.7,texture:'ring',speed:.018,cone:180,accel:0,drag:1,rate:12,lifetime:80,size0:.08,size1:.14,size2:.04,color0:'#abffb5',color1:'#25c3e8',fullbright:true}},
    smoke:{title:'烟雾升腾',subtitle:'SMOKE',config:{name:'Smoke',id:'smoke',radius:.2,speed:.035,cone:30,lifetime:90,rate:14,size0:.2,size1:.7,size2:1,alpha1:.45,color0:'#889399',color1:'#343b45',spin:-.5}},
    jet:{title:'推进喷流',subtitle:'JET',config:{name:'Jet',id:'jet',texture:'soft',elevation:-90,rate:75,speed:.22,cone:9,lifetime:16,accel:0,drag:1,size0:.16,size1:.12,size2:.02,alpha0:.9,alpha1:.7,color0:'#e6fbff',color1:'#398aff',fullbright:true}}
  };
  const clone=x=>JSON.parse(JSON.stringify(x));
  function defaults(key='steam'){return clone({...base,...presets[key].config,version:2,behaviors:[]});}
  const keywords=new Set('abstract assert boolean break byte case catch char class const continue default do double else enum extends final finally float for goto if implements import instanceof int interface long native new package private protected public return short static strictfp super switch synchronized this throw throws transient try void volatile while true false null record var yield _'.split(' '));
  function validate(input){
    if(!input||![1,2].includes(input.version))throw Error('不支持的工程版本');
    const s=clone(input);
    for(const [k,,lo,hi,step] of Object.values(fields).flat())if(!Number.isFinite(s[k])||s[k]<lo||s[k]>hi||(step===1&&!Number.isInteger(s[k])))throw Error('参数超出范围：'+k);
    for(const [k,choices] of Object.entries({mode:['continuous','burst'],shape:['point','disk','box'],texture:['soft','spark','ring','pixel','custom']}))if(!choices.includes(s[k]))throw Error('无效选项：'+k);
    if(!/^[a-z][a-z0-9_]{1,63}$/.test(s.namespace))throw Error('命名空间需为 2–64 位小写英文、数字或下划线');
    if(typeof s.package!=='string'||s.package.length>180||!s.package.split('.').every(p=>/^[a-z_][a-z0-9_]*$/.test(p)&&!keywords.has(p)))throw Error('Java 包名无效或包含保留字');
    if(!/^[A-Z][A-Za-z0-9]{0,47}$/.test(s.name))throw Error('类名前缀需以大写字母开头，仅含英文和数字');
    if(!/^[a-z][a-z0-9_]{0,63}$/.test(s.id))throw Error('粒子 ID 需以小写字母开头，仅含小写英文、数字和下划线');
    for(const k of ['color0','color1'])if(!/^#[0-9a-f]{6}$/i.test(s[k]))throw Error('颜色格式无效');
    if(!Number.isInteger(s.seed)||s.seed<0||s.seed>2147483647)throw Error('种子范围：0–2147483647');
    if(typeof s.fullbright!=='boolean')throw Error('亮度选项无效');
    for(const k of ['columns','rows','frames'])if(!Number.isInteger(s[k])||s[k]<1||s[k]>16)throw Error('贴图网格和帧数范围：1–16');
    if(s.frames>s.columns*s.rows)throw Error('帧数超过贴图网格容量');
    if(s.image!==null&&(typeof s.image!=='string'||!/^data:image\/png;base64,[A-Za-z0-9+/=]+$/.test(s.image)||s.image.length>2800000))throw Error('仅支持最大 2 MB 的 PNG');
    if(s.texture==='custom'&&!s.image)throw Error('请先导入 PNG');
    return {...Object.fromEntries(Object.keys(base).map(k=>[k,s[k]])),version:2,behaviors:B.validate(s.behaviors||[])};
  }
  function random(seed){let state=seed|0;return ()=>{state=(Math.imul(state,1664525)+1013904223)|0;return (state>>>0)/4294967296;};}
  const lerp=(a,b,t)=>a+(b-a)*t;
  const curve=(a,b,c,t)=>t<.5?lerp(a,b,t*2):lerp(b,c,(t-.5)*2);
  function spawn(s,r){
    let x=0,y=0,z=0;
    if(s.shape==='disk'){const a=r()*Math.PI*2,d=Math.sqrt(r())*s.radius;x=Math.cos(a)*d;z=Math.sin(a)*d;}
    if(s.shape==='box'){x=(r()*2-1)*s.radius;y=(r()*2-1)*s.radius;z=(r()*2-1)*s.radius;}
    const yaw=s.yaw*Math.PI/180,e=s.elevation*Math.PI/180;
    const ct=1-r()*(1-Math.cos(s.cone*Math.PI/180)),st=Math.sqrt(Math.max(0,1-ct*ct)),az=r()*Math.PI*2;
    const a=st*Math.cos(az),b=st*Math.sin(az),speed=s.speed*(1+(r()*2-1)*s.spread);
    const p={x,y,z,ox:x,oy:y,oz:z,vx:(Math.cos(e)*Math.sin(yaw)*ct+Math.cos(yaw)*a-Math.sin(e)*Math.sin(yaw)*b)*speed,vy:(Math.sin(e)*ct+Math.cos(e)*b)*speed,vz:(Math.cos(e)*Math.cos(yaw)*ct-Math.sin(yaw)*a-Math.sin(e)*Math.cos(yaw)*b)*speed,age:0};
    behavior(s,p);return p;
  }
  function behavior(s,p){if(!compiled.has(s))compiled.set(s,B.compile(s.behaviors||[]));const t=p.age/s.lifetime,v=B.run(compiled.get(s),{vx:p.vx,vy:p.vy,vz:p.vz,age:p.age,lifetime:s.lifetime,t,size:curve(s.size0,s.size1,s.size2,t),alpha:curve(s.alpha0,s.alpha1,s.alpha2,t),rotation:p.age*s.spin});for(const k of Object.keys(B.targets))p[k]=v[k];}
  function advance(s,p){p.ox=p.x;p.oy=p.y;p.oz=p.z;p.age++;if(p.age>=s.lifetime)return;behavior(s,p);p.vy+=s.accel;p.x+=p.vx;p.y+=p.vy;p.z+=p.vz;p.vx*=s.drag;p.vy*=s.drag;p.vz*=s.drag;}
  function simulation(s){
    let rng=random(s.seed),tick=0,carry=0,particles=[];
    return {get particles(){return particles;},get tick(){return tick;},step(){
      particles=particles.filter(p=>{advance(s,p);return p.age<s.lifetime;});
      if(tick<s.duration){let n=0;if(s.mode==='burst')n=tick===0?s.burst:0;else{carry+=s.rate/20;n=Math.floor(carry);carry-=n;}for(let i=0;i<n;i++)particles.push(spawn(s,rng));}tick++;
    }};
  }
  const totalTicks=s=>(s.mode==='burst'?1:s.duration)+s.lifetime;
  const api={fields,presets,defaults,validate,random,spawn,advance,curve,lerp,simulation,totalTicks};
  if(typeof module!=='undefined')module.exports=api;else root.ParticleLab=api;
})(globalThis);
