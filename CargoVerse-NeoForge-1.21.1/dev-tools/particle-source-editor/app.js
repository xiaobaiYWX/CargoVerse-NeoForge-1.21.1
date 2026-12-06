'use strict';
const E=ParticleLab,$=id=>document.getElementById(id),storeKey='cargoverse-particle-lab-v1';
let settings=E.defaults(),sim=E.simulation(settings),playing=true,busy=false,elapsed=0,lastTime=0,frames=[],tints=new Map(),customImage=null,sourceFiles={};
let behaviorDirty=false,behaviorInvalid=false;
const defaultCamera={yaw:.6,pitch:.22,distance:5.5,panX:0,panY:1};
const camera={...defaultCamera},numeric=Object.values(E.fields).flat().map(f=>f[0]).concat(['seed','columns','rows','frames']);
function status(text,error=false){$('status').textContent=text;$('status').classList.toggle('error',error);}
function saveLocal(){try{localStorage.setItem(storeKey,JSON.stringify(settings));}catch{$('storage-note').textContent='浏览器存储不可用或空间不足，请使用「保存工程」。';}}
for(const [key,group] of Object.entries(E.fields))for(const [id,label,min,max,step] of group){
  const wrapper=document.createElement('div'),row=document.createElement('div'),l=document.createElement('label'),o=document.createElement('input'),i=document.createElement('input');
  row.className='range-label';l.htmlFor=id;l.textContent=label;
  o.id=id+'-value';o.type='number';o.className='range-value';o.min=min;o.max=max;o.step=step===1?'1':'any';
  o.setAttribute('aria-label',label+' 数值');o.title='范围 '+min+' 至 '+max+'；回车或离开输入框应用，Esc 取消';
  i.id=id;i.type='range';i.min=min;i.max=max;i.step=step===1?1:'any';
  o.onchange=()=>{
    const value=o.valueAsNumber;
    if(!Number.isFinite(value)||value<min||value>max||(step===1&&!Number.isInteger(value))){
      o.value=settings[id];status(label+'：请输入 '+min+' 至 '+max+' 的'+(step===1?'整数':'数值')+'，已恢复原值',true);return;
    }
    i.value=String(value);
    if(!applyControl(id)){i.value=settings[id];o.value=settings[id];}
  };
  o.onkeydown=e=>{if(e.key==='Enter'){e.preventDefault();o.blur();}else if(e.key==='Escape'){e.preventDefault();o.value=settings[id];o.blur();}};
  row.append(l,o);wrapper.append(row,i);$(key+'-fields').append(wrapper);
}
for(const [key,p] of Object.entries(E.presets)){const b=document.createElement('button'),title=document.createElement('span'),sub=document.createElement('small');title.textContent=p.title;sub.textContent=p.subtitle;b.append(title,sub);b.onclick=()=>{const identity={namespace:settings.namespace,package:settings.package};settings={...E.defaults(key),...identity};customImage=null;sync();rebuild();status('已载入案例：'+p.title);};$('presets').append(b);}
const controls=[...numeric,'mode','shape','color0','color1','texture','fullbright','namespace','id','package','name'];
function readUI(ignoreDraft=false){if(!ignoreDraft&&(behaviorDirty||behaviorInvalid))throw Error('行为存在未应用或无效的修改，请先应用或恢复行为代码');const s={...settings};for(const k of controls)s[k]=k==='fullbright'?$(k).checked:numeric.includes(k)?Number($(k).value):$(k).value;return E.validate(s);}
function sync(){for(const k of controls){if(k==='fullbright')$(k).checked=settings[k];else $(k).value=settings[k];}updateLabels();syncBehaviors();}
function updateLabels(){
  for(const k of numeric)if($(k+'-value'))$(k+'-value').value=settings[k];
  $('duration').disabled=settings.mode==='burst';$('rate').disabled=settings.mode!=='continuous';$('burst').disabled=settings.mode!=='burst';
  for(const k of numeric)if($(k+'-value'))$(k+'-value').disabled=$(k).disabled;
  ['columns','rows','frames'].forEach(k=>$(k).disabled=settings.texture!=='custom');
  $('scrub').max=E.totalTicks(settings);
  $('preview-info').textContent=`${settings.mode==='burst'?'瞬间爆发':'连续发射'} / 寿命 ${(settings.lifetime/20).toFixed(2)} s / ${settings.mode==='burst'?'仅首 tick 爆发':'发射 '+(settings.duration/20).toFixed(2)+' s'}`;
  drawCurve();
}
function restart(){sim=E.simulation(settings);elapsed=0;updateTime();}
function rebuild(){makeTextures();tints.clear();restart();updateLabels();saveLocal();if($('source-details').open)refreshSource();}
function applyControl(k){try{const next=readUI();checkSheet(next,customImage);const textureChanged=['texture','columns','rows','frames'].includes(k);settings=next;if(textureChanged)makeTextures();tints.clear();restart();updateLabels();saveLocal();if($('source-details').open)refreshSource();status('参数已更新');return true;}catch(e){status(e.message,true);return false;}}
for(const k of controls)$(k).addEventListener('input',()=>applyControl(k));
$('reset').onclick=()=>{settings=E.defaults();customImage=null;sync();rebuild();status('已恢复默认蒸汽');};
function checkSheet(s,img){if(s.texture!=='custom')return;if(!img)throw Error('请先导入 PNG');if(img.width%s.columns||img.height%s.rows||img.width/s.columns!==img.height/s.rows)throw Error('帧表必须能按列/行整除，且每帧为正方形');}
function builtin(type){const c=document.createElement('canvas');c.width=c.height=32;const ctx=c.getContext('2d'),image=ctx.createImageData(32,32);for(let y=0;y<32;y++)for(let x=0;x<32;x++){const dx=(x-15.5)/15.5,dy=(y-15.5)/15.5,r=Math.hypot(dx,dy);let alpha=type==='soft'?Math.pow(Math.max(0,1-r),1.8):type==='ring'?Math.max(0,1-Math.abs(r-.65)*9):type==='spark'?(Math.abs(dx)<.12||Math.abs(dy)<.12?Math.max(0,1-r):0):(Math.abs(dx)<.7&&Math.abs(dy)<.7?1:0);const i=(y*32+x)*4;image.data[i]=image.data[i+1]=image.data[i+2]=255;image.data[i+3]=Math.round(alpha*255);}ctx.putImageData(image,0,0);return c;}
function makeTextures(){
  frames=[];if(settings.texture==='custom'){checkSheet(settings,customImage);const size=customImage.width/settings.columns;for(let i=0;i<settings.frames;i++){const c=document.createElement('canvas');c.width=c.height=size;c.getContext('2d').drawImage(customImage,(i%settings.columns)*size,Math.floor(i/settings.columns)*size,size,size,0,0,size,size);frames.push(c);}}else frames=[builtin(settings.texture)];
  const ctx=$('texture-preview').getContext('2d');ctx.clearRect(0,0,96,96);ctx.imageSmoothingEnabled=false;ctx.drawImage(frames[0],0,0,96,96);
}
function readImage(data){return new Promise((resolve,reject)=>{const img=new Image();img.onload=()=>{if(img.width>1024||img.height>1024||!img.width||!img.height)reject(Error('PNG 最大尺寸为 1024 × 1024'));else resolve(img);};img.onerror=()=>reject(Error('无法解码 PNG'));img.src=data;});}
function readDataURL(file){return new Promise((resolve,reject)=>{const reader=new FileReader();reader.onload=()=>resolve(reader.result);reader.onerror=()=>reject(Error('读取文件失败'));reader.readAsDataURL(file);});}
function lock(value){busy=value;document.querySelectorAll('button,input,select,textarea').forEach(e=>e.disabled=value);if(!value)updateLabels();}
$('load-texture').onclick=()=>$('texture-file').click();
$('texture-file').onchange=async()=>{lock(true);try{const file=$('texture-file').files[0];if(!file)return;if(file.size>2*1024*1024)throw Error('PNG 最大 2 MB');const data=await readDataURL(file),img=await readImage(data);const gcd=(a,b)=>b?gcd(b,a%b):a,cell=gcd(img.width,img.height),columns=img.width/cell,rows=img.height/cell;const next=E.validate({...settings,texture:'custom',image:data,columns,rows,frames:Math.min(16,columns*rows)});checkSheet(next,img);settings=next;customImage=img;sync();rebuild();status('PNG 已导入，请按需要设置帧表网格');}catch(e){status(e.message,true);}finally{$('texture-file').value='';lock(false);}};
function drawCurve(){const c=$('curve'),ctx=c.getContext('2d');ctx.clearRect(0,0,c.width,c.height);ctx.strokeStyle='#344b58';ctx.lineWidth=1;for(let i=0;i<=4;i++){ctx.beginPath();ctx.moveTo(16,12+i*38);ctx.lineTo(544,12+i*38);ctx.stroke();}for(const [prefix,color] of [['size','#8de0d1'],['alpha','#ecb57d']]){ctx.strokeStyle=color;ctx.lineWidth=3;ctx.beginPath();[0,1,2].forEach((n,i)=>{const x=16+i*264,y=164-settings[prefix+n]*152;if(i===0)ctx.moveTo(x,y);else ctx.lineTo(x,y);});ctx.stroke();}}
function setPlaying(v){playing=v;elapsed=0;$('play').textContent=v?'暂停':'播放';}
$('play').onclick=()=>setPlaying(!playing);$('restart').onclick=()=>{restart();setPlaying(true);};$('step').onclick=()=>{setPlaying(false);try{if(sim.tick<E.totalTicks(settings))sim.step();updateTime();}catch(e){behaviorMessage(e.message,true);}};
$('scrub').oninput=()=>{setPlaying(false);const target=Number($('scrub').value);restart();try{while(sim.tick<target)sim.step();updateTime();}catch(e){behaviorMessage(e.message,true);}};
function updateTime(){$('time').textContent=`${sim.tick} tick / ${(sim.tick/20).toFixed(2)} s`;$('scrub').value=sim.tick;$('count').textContent=`${sim.particles.length} PARTICLES`;}
$('camera-reset').onclick=()=>Object.assign(camera,defaultCamera);
let drag=null;const canvas=$('preview');
function endCameraDrag(e){if(!drag||e.pointerId!==drag.pointerId)return;const id=drag.pointerId;drag=null;if(canvas.hasPointerCapture(id))canvas.releasePointerCapture(id);}
canvas.onpointerdown=e=>{
  if(drag||!e.isPrimary||![0,1].includes(e.button))return;
  e.preventDefault();drag={x:e.clientX,y:e.clientY,button:e.button,pointerId:e.pointerId};canvas.setPointerCapture(e.pointerId);
};
canvas.onpointerup=e=>{if(drag&&e.button===drag.button)endCameraDrag(e);};
canvas.onpointercancel=endCameraDrag;canvas.onlostpointercapture=endCameraDrag;
canvas.onmousedown=e=>{if(e.button===1)e.preventDefault();};
canvas.onauxclick=e=>{if(e.button===1)e.preventDefault();};
canvas.onpointermove=e=>{
  if(!drag||e.pointerId!==drag.pointerId)return;
  if(!(e.buttons&(drag.button===1?4:1))){endCameraDrag(e);return;}
  e.preventDefault();const dx=e.clientX-drag.x,dy=e.clientY-drag.y;
  if(drag.button===1){
    const rect=canvas.getBoundingClientRect(),scale=Math.max(1,Math.min(rect.width,rect.height))*1.35/camera.distance;
    camera.panX-=dx/scale;camera.panY+=dy/scale;
  }else{camera.yaw+=dx*.008;camera.pitch=Math.max(-1.2,Math.min(1.2,camera.pitch+dy*.006));}
  drag.x=e.clientX;drag.y=e.clientY;
};
canvas.addEventListener('wheel',e=>{e.preventDefault();camera.distance=Math.max(2,Math.min(18,camera.distance*Math.exp(e.deltaY*.001)));},{passive:false});
// Orbit about the reference-plane origin. Pan in camera space without moving that pivot.
function project(x,y,z,w,h){const cy=Math.cos(camera.yaw),sy=Math.sin(camera.yaw),cp=Math.cos(camera.pitch),sp=Math.sin(camera.pitch),rx=x*cy-z*sy,rz=x*sy+z*cy,depth=camera.distance-(y*sp+rz*cp);if(depth<.15)return null;const scale=Math.min(w,h)*1.35/depth;return{x:w/2+(rx-camera.panX)*scale,y:h/2-(y*cp-rz*sp-camera.panY)*scale,scale,depth};}
function tinted(t){const bucket=Math.round(t*settings.lifetime);if(tints.has(bucket))return tints.get(bucket);const life=t,idx=Math.min(frames.length-1,Math.floor(life*frames.length)),frame=frames[idx],c=document.createElement('canvas');c.width=c.height=Math.min(128,frame.width);const ctx=c.getContext('2d');ctx.imageSmoothingEnabled=false;ctx.drawImage(frame,0,0,c.width,c.height);const rgb=[1,3,5].map(i=>Math.round(E.lerp(parseInt(settings.color0.slice(i,i+2),16),parseInt(settings.color1.slice(i,i+2),16),life)));ctx.globalCompositeOperation='multiply';ctx.fillStyle=`rgb(${rgb.join(',')})`;ctx.fillRect(0,0,c.width,c.height);ctx.globalCompositeOperation='destination-in';ctx.drawImage(frame,0,0,c.width,c.height);tints.set(bucket,c);return c;}
function draw(){
  const rect=canvas.getBoundingClientRect(),ratio=Math.min(2,window.devicePixelRatio||1),w=Math.round(rect.width*ratio),h=Math.round(rect.height*ratio);if(!w||!h)return;if(canvas.width!==w||canvas.height!==h){canvas.width=w;canvas.height=h;}const ctx=canvas.getContext('2d'),light=$('background').value==='light';ctx.fillStyle=light?'#c6d4dc':'#0d1821';ctx.fillRect(0,0,w,h);ctx.imageSmoothingEnabled=false;
  function line(a,b,color){const p=project(...a,w,h),q=project(...b,w,h);if(!p||!q)return;ctx.strokeStyle=color;ctx.lineWidth=ratio;ctx.beginPath();ctx.moveTo(p.x,p.y);ctx.lineTo(q.x,q.y);ctx.stroke();}
  for(let n=-5;n<=5;n++){line([n,0,-5],[n,0,5],light?'#a0b4bf':'#233846');line([-5,0,n],[5,0,n],light?'#a0b4bf':'#233846');}
  line([0,0,0],[1,0,0],'#cc7a72');line([0,0,0],[0,1,0],'#8de0d1');line([0,0,0],[0,0,1],'#7d9bd7');
  const projected=sim.particles.map(p=>({p,screen:project(p.x,p.y,p.z,w,h)})).filter(o=>o.screen).sort((a,b)=>b.screen.depth-a.screen.depth);
  for(const {p,screen} of projected){const t=p.age/settings.lifetime,size=p.size*screen.scale,alpha=p.alpha;if(size<.1||alpha<=0)continue;ctx.save();ctx.globalAlpha=alpha;ctx.translate(screen.x,screen.y);ctx.rotate(-p.rotation*Math.PI/180);ctx.drawImage(tinted(t),-size/2,-size/2,size,size);ctx.restore();}
}
function loop(time){try{const delta=lastTime?Math.min(250,time-lastTime):0;lastTime=time;if(playing&&!busy&&!document.hidden){elapsed+=delta*Number($('playback').value);while(elapsed>=50){elapsed-=50;if(sim.tick>=E.totalTicks(settings)){if($('loop').checked)restart();else{setPlaying(false);break;}}sim.step();}updateTime();}if(frames.length)draw();}catch(e){setPlaying(false);behaviorMessage("模拟已暂停："+e.message,true);}requestAnimationFrame(loop);}
function download(blob,name){const url=URL.createObjectURL(blob),a=document.createElement('a');a.href=url;a.download=name;a.click();setTimeout(()=>URL.revokeObjectURL(url),30000);}
function refreshSource(){try{const files=ParticleExporter.sources(readUI()),old=$('source-file').value;sourceFiles=files;$('source-file').replaceChildren();for(const name of Object.keys(files).filter(n=>n.endsWith('.java')))$('source-file').add(new Option(name.split('/').pop(),name));if(files[old])$('source-file').value=old;$('source-code').textContent=files[$('source-file').value];}catch(e){status(e.message,true);}}
$('source-details').ontoggle=()=>{if($('source-details').open)refreshSource();};$('source-file').onchange=()=>$('source-code').textContent=sourceFiles[$('source-file').value];
$('save-project').onclick=()=>{try{const s=readUI();checkSheet(s,customImage);download(new Blob([JSON.stringify(s,null,2)],{type:'application/json'}),s.id+'.particle-project.json');status('工程文件已生成');}catch(e){status(e.message,true);}};
$('load-project').onclick=()=>$('project-file').click();$('project-file').onchange=async()=>{lock(true);try{const file=$('project-file').files[0];if(!file)return;if(file.size>3*1024*1024)throw Error('工程文件最大 3 MB');const next=E.validate(JSON.parse(await file.text())),img=next.image?await readImage(next.image):null;checkSheet(next,img);settings=next;customImage=img;sync();rebuild();status('工程已载入');}catch(e){status('载入失败：'+e.message,true);}finally{$('project-file').value='';lock(false);}};
function png(c){return new Promise((resolve,reject)=>c.toBlob(b=>b?resolve(b):reject(Error('PNG 编码失败')),'image/png'));}
$('export').onclick=async()=>{if(busy)return;try{const s=readUI();checkSheet(s,customImage);lock(true);status('正在打包 Java 源码和贴图…');const entries=Object.entries(ParticleExporter.sources(s)).map(([name,data])=>({name,data:new TextEncoder().encode(data)}));for(let i=0;i<frames.length;i++)entries.push({name:`src/main/resources/assets/${s.namespace}/textures/particle/${s.id}_${i}.png`,data:new Uint8Array(await (await png(frames[i])).arrayBuffer())});download(TextureZip.zip(entries),s.id+'-neoforge-1.21.1-source.zip');status('源码包已生成；请按包内接入说明注册类型并调用客户端发射器。');}catch(e){status('导出失败：'+e.message,true);}finally{lock(false);}};
function behaviorMessage(message,error=false){$('behavior-status').textContent=message;$('behavior-status').classList.toggle('error',error);}
function syncBehaviors(){behaviorDirty=false;behaviorInvalid=false;$('behavior-code').value=ParticleBehavior.source(settings.behaviors||[]);renderBehaviors();behaviorMessage(`${(settings.behaviors||[]).length} 个行为步骤已应用 · 全部计算在浏览器内完成`);}
function commitBehaviors(blocks){
  try{const next=E.validate({...readUI(true),behaviors:blocks});const trial=E.simulation({...next,duration:Math.min(8,next.duration),burst:Math.min(8,next.burst)});for(let i=0;i<next.lifetime+8;i++)trial.step();settings=next;syncBehaviors();rebuild();status('行为已应用，预览与导出源码同步更新');}
  catch(e){behaviorInvalid=true;behaviorMessage(e.message+'。仍保留上次有效效果。',true);}
}
function blockValues(){return [...$('behavior-blocks').children].map(row=>({target:row.querySelector('[data-key="target"]').value,op:row.querySelector('[data-key="op"]').value,expression:row.querySelector('[data-key="expression"]').value,condition:row.querySelector('[data-key="condition"]').value}));}
function renderBehaviors(){
  const list=$('behavior-blocks');list.replaceChildren();
  (settings.behaviors||[]).forEach((block,index)=>{
    const row=document.createElement('div');row.className='behavior-block';
    const head=document.createElement('div');head.className='behavior-head';const title=document.createElement('strong');title.textContent='步骤 '+(index+1);head.append(title);
    for(const [text,action] of [['上移',-1],['下移',1],['删除',0]]){const b=document.createElement('button');b.textContent=text;b.type='button';b.setAttribute('aria-label',text+'步骤 '+(index+1));b.onclick=()=>{if(behaviorDirty){behaviorMessage('请先应用或恢复代码草稿',true);return;}const blocks=blockValues();if(action===0)blocks.splice(index,1);else{const to=index+action;if(to<0||to>=blocks.length)return;[blocks[to],blocks[index]]=[blocks[index],blocks[to]];}commitBehaviors(blocks);};head.append(b);}row.append(head);
    function field(key,label,options){const l=document.createElement('label');l.textContent=label;const input=document.createElement(options?'select':'input');input.dataset.key=key;if(options)for(const [value,text] of Object.entries(options))input.add(new Option(text,value));else{input.type='text';input.maxLength=512;input.spellcheck=false;}input.value=['expression','condition'].includes(key)?ParticleBehavior.readable(ParticleBehavior.expression(block[key],key==='condition'?'bool':'num')):block[key];input.setAttribute('aria-label',`步骤 ${index+1} ${label}`);input.onchange=()=>{if(behaviorDirty){behaviorInvalid=true;behaviorMessage('代码有未应用修改；请先应用或恢复代码',true);return;}commitBehaviors(blockValues());};l.append(input);row.append(l);}
    field('target','修改属性',ParticleBehavior.targets);field('op','操作',{'=':'设置为','+=':'增加','-=':'减少','*=':'乘以'});field('expression','数值 / 表达式');field('condition','执行条件（True 表示始终）');list.append(row);
  });
}
$('add-behavior').onclick=()=>{if(behaviorDirty){behaviorMessage('请先应用或恢复代码草稿',true);return;}commitBehaviors([...blockValues(),{target:'size',op:'*=',expression:'1',condition:'True'}]);};
for(const template of Object.values(ParticleBehavior.templates)){const button=document.createElement('button');button.textContent=template.title;button.onclick=()=>{if(behaviorDirty){behaviorMessage('请先应用或恢复代码草稿',true);return;}commitBehaviors([...blockValues(),...template.blocks]);};$('behavior-templates').append(button);}
$('behavior-code').onkeydown=e=>{
  if(e.key!=='Tab'||e.shiftKey||e.ctrlKey||e.metaKey||e.altKey)return;
  e.preventDefault();const input=e.currentTarget;input.setRangeText('    ',input.selectionStart,input.selectionEnd,'end');input.dispatchEvent(new Event('input',{bubbles:true}));
};
$('behavior-code').oninput=()=>{behaviorDirty=true;behaviorMessage('代码草稿尚未应用；当前预览使用上次有效行为。');};
$('apply-behavior').onclick=()=>{try{commitBehaviors(ParticleBehavior.parse($('behavior-code').value));}catch(e){behaviorInvalid=true;behaviorMessage(e.message+'。仍保留上次有效效果。',true);}};
$('discard-behavior').onclick=()=>syncBehaviors();
(async()=>{try{const stored=localStorage.getItem(storeKey);if(stored){const s=E.validate(JSON.parse(stored)),img=s.image?await readImage(s.image):null;checkSheet(s,img);settings=s;customImage=img;}}catch(e){status('无法恢复缓存，已使用默认案例。',true);}sync();rebuild();requestAnimationFrame(loop);})();
