/* Everything works from file:// without a server or third-party dependencies. */
'use strict';
const E = TextureEngine, $ = id => document.getElementById(id);
const storageKey = 'cargoverse-texture-lab-v1';
let settings = E.defaults(), storageAvailable = true;
try { const saved = localStorage.getItem(storageKey); if(saved) settings=E.validate(JSON.parse(saved)); } catch { storageAvailable=false; }
let current=0, playing=true, view='tile', lastTime=0, elapsed=0, cache=new Map(), sampler, scheduled=false, exporting=false;
const numeric=['size','frames','frametime','scale','shapeScale','tileRepeat','amplitude','warp','cycles','seed','levels','contrast','octaves','persistence'];
for(const [id,options] of [['algorithm',E.algorithms],['shape',E.shapes]]){
  for(const [value,option] of Object.entries(options))$(id).add(new Option(option.name||option,value));
  $(id).onchange=()=>{settings[id]=$(id).value;settings.type='custom';invalidate();};
}
function status(message,error=false){$('status').textContent=message;$('status').classList.toggle('error',error);}
function saveLocal(){try{localStorage.setItem(storageKey,JSON.stringify(settings));}catch{storageAvailable=false;}if(!storageAvailable)status('浏览器无法保存本地参数，请使用「保存配方 JSON」。');}
for(const [type,preset] of Object.entries(E.presets)){
  const b=document.createElement('button');b.className='preset';b.dataset.type=type;b.style.setProperty('--swatch',preset.colors[2]);
  const name=document.createElement('span');name.textContent=preset.name;const sub=document.createElement('small');sub.textContent=preset.subtitle;b.append(name,sub);
  b.onclick=()=>{settings={...settings,...preset,type,colors:[...preset.colors]};$('filename').value='cargoverse_'+type;sync();invalidate();};$('presets').append(b);
}
for(let i=0;i<4;i++){
  const label=document.createElement('label'),input=document.createElement('input');input.type='color';input.id='color-'+i;input.setAttribute('aria-label',['暗部色','中暗色','中亮色','高光色'][i]);input.oninput=()=>{settings.colors[i]=input.value;settings.type='custom';invalidate();};label.append(input);$('palette').append(label);
}
function sync(){
  numeric.forEach(k=>{
    // Imported recipes may use frame counts absent from the compact preset list.
    if(k==='frames' && ![...$(k).options].some(o=>Number(o.value)===settings[k])) $(k).add(new Option(String(settings[k]),String(settings[k])));
    $(k).value=settings[k];
  });
  $('direction').value=settings.direction;settings.colors.forEach((c,i)=>$('color-'+i).value=c);
  $('algorithm').value=settings.algorithm;$('shape').value=settings.shape;labels();
}
function labels(){
  for(const k of numeric)if($(k+'-value'))$(k+'-value').textContent=k==='frametime'?settings[k]+' tick':settings[k];
  $('tileRepeat-value').textContent=settings.tileRepeat+' × '+settings.tileRepeat;
  $('tile-repeat-description').textContent='把同一图案重复装入一张贴图，不重新生成噪声。每份图案约 '+(settings.size/settings.tileRepeat).toFixed(1)+' 像素；细节不足时提高分辨率。';
  $('duration').textContent=`${(20/settings.frametime).toFixed(1)} FPS · 完整循环 ${(settings.frames*settings.frametime/20).toFixed(2)} 秒`;
  document.querySelectorAll('.preset').forEach(b=>{const active=b.dataset.type===settings.type;b.classList.toggle('active',active);b.setAttribute('aria-pressed',active);});
  $('shapeScale').disabled=exporting||settings.shape==='raw';
  $('shape-scale-description').textContent=settings.shape==='raw'?'原始噪声不使用塑形尺度。':settings.shape==='soft'?'仅调整叠加细节的密度，保留基础噪声斑块；波动幅度为 0 时无影响。':settings.shape==='ridges'?'调整脊线的采样密度，不修改基础噪声参数。数值越大，脊线越细密。':'独立控制波纹或条纹的重复次数。数值越大，图案越小、越细密。';
  $('algorithm-description').textContent=E.algorithms[settings.algorithm].description;
  $('preview-info').textContent=`${settings.type==='custom'?'自定义配方':E.presets[settings.type].name} / ${E.algorithms[settings.algorithm].name} / ${E.shapes[settings.shape]} / 单格 ${settings.tileRepeat}×${settings.tileRepeat} / ${settings.size} × ${settings.size} px / ${settings.frames} 帧`;
  $('scrub').max=settings.frames-1;
}
function invalidate(){
  cache.clear();sampler=E.createSampler(settings);current=Math.min(current,settings.frames-1);elapsed=0;saveLocal();labels();
  if(!scheduled){scheduled=true;requestAnimationFrame(()=>{scheduled=false;makeThumbnails();draw();});}
}
for(const k of numeric) $(k).addEventListener('input',()=>{
  const value=Number($(k).value);try{const next=E.validate({...settings,[k]:value,type:'custom'});settings=next;$(k).setCustomValidity('');invalidate();}catch(e){$(k).setCustomValidity(e.message);status(e.message,true);}
});
$('seed').addEventListener('change',()=>{$('seed').value=settings.seed;$('seed').setCustomValidity('');});
$('direction').onchange=()=>{settings.direction=$('direction').value;settings.type='custom';invalidate();};
$('randomize').onclick=()=>{settings.seed=crypto.getRandomValues(new Uint32Array(1))[0]%1000000;settings.type='custom';sync();invalidate();};
$('reset').onclick=()=>{settings=E.defaults();sync();invalidate();status('已恢复默认水面配方');};
$('custom').onclick=()=>{settings=E.defaults('custom');$('filename').value='cargoverse_custom';sync();invalidate();status('已载入原始噪声，可自由选择算法和塑形');};
function getFrame(index){
  if(!cache.has(index)){
    const c=document.createElement('canvas');c.width=c.height=settings.size;c.getContext('2d').putImageData(new ImageData(E.frame(settings,index,sampler),settings.size,settings.size),0,0);cache.set(index,c);
  }return cache.get(index);
}
function draw(){
  const canvas=$('preview'),ctx=canvas.getContext('2d'),tiles=view==='tile'?3:1,size=canvas.width/tiles;ctx.imageSmoothingEnabled=false;ctx.clearRect(0,0,canvas.width,canvas.height);
  const frame=getFrame(current);for(let y=0;y<tiles;y++)for(let x=0;x<tiles;x++)ctx.drawImage(frame,x*size,y*size,size,size);
  if($('grid').checked && tiles>1){ctx.strokeStyle='#e5ffd8bb';ctx.lineWidth=2;ctx.setLineDash([8,6]);for(let n=1;n<tiles;n++){ctx.beginPath();ctx.moveTo(n*size,0);ctx.lineTo(n*size,canvas.height);ctx.moveTo(0,n*size);ctx.lineTo(canvas.width,n*size);ctx.stroke();}ctx.setLineDash([]);}
  $('scrub').value=current;$('frame-label').textContent=`${String(current+1).padStart(3,'0')} / ${String(settings.frames).padStart(3,'0')} · ${(current*settings.frametime/20).toFixed(2)} s`;
  document.querySelectorAll('.thumb').forEach(b=>b.classList.toggle('active',Number(b.dataset.frame)===current));
}
function makeThumbnails(){
  $('thumbnails').replaceChildren();const count=Math.min(8,settings.frames);
  for(let i=0;i<count;i++){
    const n=Math.round(i*(settings.frames-1)/(count-1)),b=document.createElement('button'),c=document.createElement('canvas'),text=document.createElement('span');
    c.width=c.height=settings.size;c.getContext('2d').drawImage(getFrame(n),0,0);b.className='thumb';b.dataset.frame=n;b.setAttribute('aria-label',`查看第 ${n+1} 帧`);text.textContent=String(n+1).padStart(3,'0');b.append(c,text);b.onclick=()=>seek(n);$('thumbnails').append(b);
  }
}
function setPlaying(value){playing=value;elapsed=0;$('play').textContent=playing?'暂停':'播放';$('play').setAttribute('aria-label',playing?'暂停播放':'开始播放');}
function seek(n){setPlaying(false);current=(n+settings.frames)%settings.frames;draw();}
$('play').onclick=()=>setPlaying(!playing);$('previous').onclick=()=>seek(current-1);$('next').onclick=()=>seek(current+1);$('scrub').oninput=()=>seek(Number($('scrub').value));$('grid').onchange=draw;
document.querySelectorAll('[data-view]').forEach(b=>b.onclick=()=>{view=b.dataset.view;document.querySelectorAll('[data-view]').forEach(v=>{v.classList.toggle('active',v===b);v.setAttribute('aria-pressed',v===b);});$('stage-tag').textContent=view==='tile'?'TILE PREVIEW / 3 × 3':'SINGLE TEXTURE / 1 × 1';draw();});
function tick(time){const delta=lastTime?time-lastTime:0;lastTime=time;if(playing && !document.hidden && !exporting){elapsed+=Math.min(delta,250);const duration=settings.frametime*50;if(elapsed>=duration){current=(current+Math.floor(elapsed/duration))%settings.frames;elapsed%=duration;draw();}}requestAnimationFrame(tick);}
function download(blob,name){const url=URL.createObjectURL(blob),a=document.createElement('a');a.href=url;a.download=name;a.click();setTimeout(()=>URL.revokeObjectURL(url),30000);}
function assetName(){const value=$('filename').value.trim();if(!/^[a-z0-9][a-z0-9_-]{0,63}$/.test(value))throw Error('资产名称请使用小写英文、数字、下划线或短横线（1–64 字符）。');return value;}
function png(canvas){return new Promise((resolve,reject)=>canvas.toBlob(b=>b?resolve(b):reject(Error('PNG 编码失败')),'image/png'));}
function textEntry(name,value){return{name,data:new TextEncoder().encode(typeof value==='string'?value:JSON.stringify(value,null,2))};}
async function pngEntry(name,canvas){return{name,data:new Uint8Array(await (await png(canvas)).arrayBuffer())};}
function sheet(layout){
  const columns=layout==='vertical'?1:layout==='horizontal'?settings.frames:Math.ceil(Math.sqrt(settings.frames));const rows=Math.ceil(settings.frames/columns),c=document.createElement('canvas');c.width=settings.size*columns;c.height=settings.size*rows;const ctx=c.getContext('2d');
  for(let i=0;i<settings.frames;i++)ctx.drawImage(getFrame(i),(i%columns)*settings.size,Math.floor(i/columns)*settings.size);return c;
}
async function exportAsset(kind){
  if(exporting)return;
  try{
    const name=assetName();exporting=true;document.querySelectorAll('button,input,select').forEach(e=>e.disabled=true);status('正在生成文件…');await new Promise(r=>setTimeout(r,30));
    if(kind==='frame')download(await png(getFrame(current)),`${name}_${String(current).padStart(3,'0')}.png`);
    if(kind==='sheet')download(await png(sheet($('layout').value)),`${name}_${$('layout').value}.png`);
    if(kind==='pack'){
      const entries=[await pngEntry(name+'.png',sheet('vertical')),textEntry(name+'.png.mcmeta',E.metadata(settings)),textEntry(name+'.recipe.json',settings),textEntry('使用说明.txt','将同名 PNG 与 PNG.MCMETA 一起放入 assets/<命名空间>/textures/<分类>/，再由方块或物品模型引用该纹理。该 ZIP 是素材包，不是可直接启用的完整资源包。\n配方 JSON 可重新导入 CargoVerse 贴图生成器。')];
      download(TextureZip.zip(entries),name+'_minecraft.zip');
    }
    if(kind==='sequence'){
      const entries=[];for(let i=0;i<settings.frames;i++){entries.push(await pngEntry(`${name}/${name}_${String(i).padStart(3,'0')}.png`,getFrame(i)));if(i%8===0){status(`正在编码 ${i+1} / ${settings.frames} 帧…`);await new Promise(r=>setTimeout(r,0));}}
      entries.push(textEntry(name+'/recipe.json',settings),textEntry(name+'/timing.json',{frames:settings.frames,frametimeTicks:settings.frametime,fps:20/settings.frametime,loop:true}));download(TextureZip.zip(entries),name+'_sequence.zip');
    }
    status('已生成文件并交给浏览器下载。');
  }catch(e){status('导出失败：'+e.message,true);}finally{exporting=false;document.querySelectorAll('button,input,select').forEach(e=>e.disabled=false);labels();lastTime=0;}
}
['pack','sheet','sequence','frame'].forEach(kind=>$('export-'+kind).onclick=()=>exportAsset(kind));
$('save-recipe').onclick=()=>{try{download(new Blob([JSON.stringify(settings,null,2)],{type:'application/json'}),assetName()+'.recipe.json');status('配方已生成');}catch(e){status(e.message,true);}};
$('load-recipe').onclick=()=>$('recipe-file').click();
$('recipe-file').onchange=async()=>{try{const file=$('recipe-file').files[0];if(!file)return;if(file.size>65536)throw Error('配方文件过大（最大 64 KB）');const parsed=E.validate(JSON.parse(await file.text()));settings=parsed;current=0;sync();invalidate();status('已载入配方');}catch(e){status('无法载入配方：'+e.message,true);}finally{$('recipe-file').value='';}};
sync();invalidate();requestAnimationFrame(tick);
