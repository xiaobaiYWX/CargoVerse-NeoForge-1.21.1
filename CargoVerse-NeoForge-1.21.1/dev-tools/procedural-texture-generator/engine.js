/* Independent periodic noise sources, shaping functions and example recipes. */
(function (root) {
  'use strict';
  const TAU = Math.PI * 2;
  const algorithms = {
    fourier: { name: 'Fourier · 周期波叠加', description: '多组正弦波叠加；适合连续起伏。层数增加频段，细节权重控制高频强度。' },
    value: { name: 'Value · 值噪声', description: '随机格点值经平滑插值；适合柔和斑块，多层叠加可生成云雾。' },
    perlin: { name: 'Perlin · 梯度噪声', description: '周期格点梯度插值；适合有方向变化的自然纹理。' },
    worley: { name: 'Worley · 细胞噪声', description: '计算最近特征点距离；适合细胞、颗粒和气泡。可组合脊状或条带塑形。' }
  };
  const shapes = {
    raw: '原始噪声', ripple: '斜向波纹', ridges: '脊状', filaments: '丝状',
    soft: '柔和叠加', bands: '流动条带', scan: '扫描条纹'
  };
  const presetShapes = {water:'ripple',lava:'ridges',energy:'filaments',clouds:'soft',pipe:'bands',scan:'scan'};
  const legacyShapeScale = (shape,scale) => ['ripple','filaments','bands','scan'].includes(shape)?scale:1;
  const presets = {
    water: { name: '动态水面', subtitle: 'WATER', colors: ['#103459','#18788e','#63ced0','#d1faf0'], scale: 3, amplitude: 0.65, warp: 0.35, contrast: 1.25 },
    lava: { name: '熔融岩浆', subtitle: 'LAVA', colors: ['#260e20','#922329','#f77422','#ffe49b'], scale: 3, amplitude: 0.8, warp: 0.6, contrast: 1.6 },
    energy: { name: '能量场', subtitle: 'ENERGY', colors: ['#111530','#343181','#a063ed','#e4edff'], scale: 4, amplitude: 0.7, warp: 0.45, contrast: 1.5 },
    clouds: { name: '流动云层', subtitle: 'CLOUDS', colors: ['#354a74','#6e8cae','#b8ced9','#f1f5ed'], scale: 2, amplitude: 0.45, warp: 0.3, contrast: 1.2 },
    pipe: { name: '管道液体', subtitle: 'LIQUID', colors: ['#073e37','#117957','#5cce85','#d1fba1'], scale: 3, amplitude: 0.6, warp: 0.25, contrast: 1.3 },
    scan: { name: '扫描光栅', subtitle: 'SCAN', colors: ['#091c28','#123e50','#22a5a3','#b4fff0'], scale: 4, amplitude: 0.5, warp: 0.15, contrast: 1.6 }
  };
  for (const [type,preset] of Object.entries(presets)) Object.assign(preset,{algorithm:'fourier',shape:presetShapes[type],shapeScale:legacyShapeScale(presetShapes[type],preset.scale),octaves:3,persistence:0.25});
  function defaults(type = 'water') {
    const preset = presets[type] || presets.water;
    return { version: 2, type, size: 32, tileRepeat: 1, frames: 32, frametime: 2, cycles: 1, direction: 'down', seed: 2084, levels: 12, ...preset, ...(type==='custom'?{shape:'raw',shapeScale:1}:{}), colors: [...preset.colors] };
  }
  function validate(s) {
    if (!s || ![1,2].includes(s.version)) throw Error('不支持的配方版本');
    if (s.version === 1) {
      if (!Object.hasOwn(presets,s.type)) throw Error('旧配方材质类型无效');
      s = {...s,version:2,algorithm:'fourier',shape:presetShapes[s.type],octaves:3,persistence:0.25};
    }
    if (s.type !== 'custom' && !Object.hasOwn(presets,s.type)) throw Error('预设来源无效');
    if (!Object.hasOwn(algorithms,s.algorithm) || !Object.hasOwn(shapes,s.shape)) throw Error('噪声算法或塑形方式无效');
    // Missing in older v1/v2 recipes: preserve their original shaping frequencies.
    if(s.shapeScale===undefined)s={...s,shapeScale:legacyShapeScale(s.shape,s.scale)};
    if(s.tileRepeat===undefined)s={...s,tileRepeat:1};
    const bounds = { frames: [8, 128], frametime: [1, 20], cycles: [0, 4], seed: [0, 999999], levels: [2, 32], scale: [1, 8], shapeScale: [1, 16], tileRepeat: [1, 8], amplitude: [0, 1], warp: [0, 1], contrast: [0.5, 2.5], octaves: [1,4], persistence: [0.1,0.9] };
    if (![16,32,64].includes(s.size)) throw Error('分辨率必须为 16、32 或 64');
    for (const [k,[lo,hi]] of Object.entries(bounds)) {
      if (!Number.isFinite(s[k]) || s[k] < lo || s[k] > hi) throw Error('参数超出范围：' + k);
      if (!['amplitude','warp','contrast','persistence'].includes(k) && !Number.isInteger(s[k])) throw Error('参数必须为整数：' + k);
    }
    if (!['down','up','left','right'].includes(s.direction)) throw Error('流向无效');
    if (!Array.isArray(s.colors) || s.colors.length !== 4 || !s.colors.every(c => /^#[0-9a-f]{6}$/i.test(c))) throw Error('需要四个有效的 HEX 颜色');
    return Object.fromEntries(['version','type','algorithm','shape','size',...Object.keys(bounds),'direction','colors'].map(k=>[k, k==='colors'?[...s.colors]:s[k]]));
  }
  function rng(seed) { return () => { seed |= 0; seed = seed + 0x6D2B79F5 | 0; let t = Math.imul(seed ^ seed >>> 15, 1 | seed); t ^= t + Math.imul(t ^ t >>> 7, 61 | t); return ((t ^ t >>> 14) >>> 0) / 4294967296; }; }
  const wrap = (x,n) => ((x%n)+n)%n;
  const fade = x => x*x*x*(x*(x*6-15)+10);
  const mix = (a,b,t) => a+(b-a)*t;
  function latticeNoise(s) {
    // Wrapped grid data, with an orbit in UV space to make time periodic.
    const random=rng(s.seed);
    const layers=Array.from({length:s.octaves},(_,i)=>{
      const size=s.scale*2**i;
      return {size,weight:s.persistence**i,grid:Float64Array.from({length:size*size*2},()=>random())};
    });
    const total=layers.reduce((v,l)=>v+l.weight,0);
    return (x,y,t)=>{
      x+=0.18*Math.cos(TAU*t);y+=0.18*Math.sin(TAU*t);
      let sum=0;
      for(const {size,weight,grid} of layers){
        const px=wrap(x,1)*size,py=wrap(y,1)*size,ix=Math.floor(px),iy=Math.floor(py),fx=px-ix,fy=py-iy;
        const at=(gx,gy,c=0)=>grid[(wrap(gy,size)*size+wrap(gx,size))*2+c];
        let value;
        if(s.algorithm==='worley'){
          let distance=Infinity;
          for(let dy=-2;dy<=2;dy++)for(let dx=-2;dx<=2;dx++){
            const vx=dx+at(ix+dx,iy+dy)-fx,vy=dy+at(ix+dx,iy+dy,1)-fy;
            distance=Math.min(distance,vx*vx+vy*vy);
          }
          value=1-2*Math.min(1,Math.sqrt(distance)/Math.SQRT2);
        }else{
          const corner=(dx,dy)=>{
            if(s.algorithm==='value')return at(ix+dx,iy+dy)*2-1;
            const angle=at(ix+dx,iy+dy)*TAU;
            return (Math.cos(angle)*(fx-dx)+Math.sin(angle)*(fy-dy))*Math.SQRT2;
          };
          value=mix(mix(corner(0,0),corner(1,0),fade(fx)),mix(corner(0,1),corner(1,1),fade(fx)),fade(fy));
        }
        sum+=value*weight;
      }
      return sum/total;
    };
  }
  function createNoise(s) {
    if(s.algorithm!=='fourier')return latticeNoise(s);
    const random = rng(s.seed);
    const waves = Array.from({length: s.octaves*4}, (_, i) => {
      const band = 1 + Math.floor(i / 4);
      return { x: Math.round((random()*2-1)*s.scale*band) || 1, y: Math.round((random()*2-1)*s.scale*band), phase: random()*TAU, time: (i % 3)-1, weight: Math.pow(band,Math.log2(s.persistence)) };
    });
    const weight = waves.reduce((a,w)=>a+w.weight,0);
    return (x,y,t) => waves.reduce((v,w)=>v + Math.sin(TAU*(w.x*x+w.y*y+w.time*t)+w.phase)*w.weight,0)/weight;
  }
  function createSampler(settings) {
    const s = validate(settings), noise=createNoise(s);
    return (x,y,t) => {
      // Scale the complete material domain, including warp and shaping, without
      // changing its seeded noise or time: g(x,y,t) = f(repeat*x,repeat*y,t).
      x *= s.tileRepeat; y *= s.tileRepeat;
      t = ((t % 1) + 1) % 1;
      const shift = t*s.cycles;
      if (s.direction === 'down') y -= shift;
      if (s.direction === 'up') y += shift;
      if (s.direction === 'left') x += shift;
      if (s.direction === 'right') x -= shift;
      const u = x + s.warp*0.18*Math.sin(TAU*(y + t));
      const v = y + s.warp*0.18*Math.sin(TAU*(x - t));
      const n = noise(u,v,t), detail = noise(u*2,v*2,-t);
      // Shape sampling is independent of the base noise grid and its seed.
      const shaped = s.shape==='ridges' && s.shapeScale!==1 ? noise(u*s.shapeScale,v*s.shapeScale,t) : n;
      const shapeDetail = ['ridges','soft'].includes(s.shape) && s.shapeScale!==1 ? noise(u*2*s.shapeScale,v*2*s.shapeScale,-t) : detail;
      let f;
      switch (s.shape) {
        case 'raw': f = 0.5+n*(0.5+s.amplitude*0.5); break;
        case 'ridges': f = 1-Math.abs(shaped*2 + shapeDetail*s.amplitude*0.5); break;
        case 'filaments': f = Math.pow(1-Math.abs(Math.sin(TAU*(s.shapeScale*x + s.amplitude*n + t))),3)*0.85 + detail*0.15; break;
        case 'soft': f = 0.5+n*0.9+shapeDetail*s.amplitude*0.2; break;
        case 'bands': f = 0.5+0.27*Math.sin(TAU*(s.shapeScale*y+s.amplitude*n))+n*0.4; break;
        case 'scan': f = Math.pow(0.5+0.5*Math.cos(TAU*(s.shapeScale*y+t+s.warp*n)),6) + detail*s.amplitude*0.25; break;
        default: f = 0.5+n*0.65+Math.sin(TAU*(s.shapeScale*u+s.shapeScale*v+t)+n*4)*s.amplitude*0.18;
      }
      return Math.max(0,Math.min(1,(f-0.5)*s.contrast+0.5));
    };
  }
  function frame(s, index, sampler = createSampler(s)) {
    const colors = s.colors.map(c=>[1,3,5].map(i=>parseInt(c.slice(i,i+2),16)));
    const data = new Uint8ClampedArray(s.size*s.size*4);
    for (let y=0; y<s.size; y++) for (let x=0; x<s.size; x++) {
      const value = Math.round(sampler(x/s.size,y/s.size,index/s.frames)*(s.levels-1))/(s.levels-1)*3;
      const lo = Math.min(2,Math.floor(value)), mix = value-lo, offset = (y*s.size+x)*4;
      for (let c=0;c<3;c++) data[offset+c] = Math.round(colors[lo][c]*(1-mix)+colors[lo+1][c]*mix);
      data[offset+3] = 255;
    }
    return data;
  }
  function metadata(s) { return {animation:{frametime:s.frametime,interpolate:false}}; }
  const api = {presets,algorithms,shapes,defaults,validate,createSampler,frame,metadata};
  if (typeof module !== 'undefined') module.exports = api;
  else root.TextureEngine = api;
})(globalThis);
