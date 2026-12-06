/* Bounded expression parser/interpreter. No eval, Function, Java runtime or CDN. */
(function(root){
  'use strict';
  const targets={vx:'X 速度',vy:'Y 速度',vz:'Z 速度',size:'尺寸（全宽）',alpha:'透明度',rotation:'旋转角度'};
  const variables=new Set([...Object.keys(targets),'age','lifetime','t']);
  const functions={sin:1,cos:1,abs:1,sqrt:1,floor:1,ceil:1,min:2,max:2,pow:2};
  const precedence={'||':1,'&&':2,'==':3,'!=':3,'<':4,'>':4,'<=':4,'>=':4,'+':5,'-':5,'*':6,'/':6,'%':6};
  function tokens(source){
    if(typeof source!=='string'||source.length>16384)throw Error('代码最多 16 KB');
    const out=[];let p=0;
    while(p<source.length){const tail=source.slice(p),space=/^(?:\s+|\/\/[^\n]*)/.exec(tail);if(space){p+=space[0].length;continue;}
      const m=/^(?:(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?[fFdD]?|[A-Za-z_][A-Za-z_0-9]*(?:\.[A-Za-z_][A-Za-z_0-9]*)*|\+=|-=|\*=|<=|>=|==|!=|&&|\|\||[+*/%(){};,=<>!-])/.exec(tail);
      if(!m)throw Error(`第 ${source.slice(0,p).split('\n').length} 行：无法识别 ${tail.slice(0,12)}`);
      out.push({v:({and:'&&',or:'||',True:'true',False:'false',pi:'Math.PI'})[m[0]]||m[0],line:source.slice(0,p).split('\n').length});p+=m[0].length;
    }out.push({v:'<end>',line:source.split('\n').length});return out;
  }
  function parser(source){const ts=tokens(source);let at=0;
    const peek=()=>ts[Math.min(at,ts.length-1)].v,fail=msg=>{throw Error(`第 ${ts[Math.min(at,ts.length-1)].line} 行：${msg}`);};
    const take=expected=>{if(expected&&peek()!==expected)fail('需要 '+expected+'，实际为 '+peek());return ts[at++].v;};
    function expr(min=0,depth=0){if(depth>32)fail('表达式嵌套最多 32 层');let a;const t=take();
      if(t==='('){a=expr(0,depth+1);take(')');}
      else if(['+','-','!','not'].includes(t)){const value=expr(t==='not'?3:7,depth+1);if(value.type!==(['!','not'].includes(t)?'bool':'num'))fail('一元操作类型不匹配');a={kind:'unary',op:t==='not'?'!':t,value,type:value.type};}
      else if(/^(?:\d|\.)/.test(t)){const value=Number(t.replace(/[fFdD]$/,''));if(!Number.isFinite(value)||Math.abs(value)>1e6)fail('常量范围为 ±1000000');a={kind:'number',value,type:'num'};}
      else if(t==='true'||t==='false')a={kind:'bool',value:t==='true',type:'bool'};
      else if(t==='Math.PI')a={kind:'number',value:Math.PI,type:'num'};
      else if(variables.has(t))a={kind:'variable',name:t,type:'num'};
      else if(Object.hasOwn(functions,t.replace(/^Math\./,''))){const name=t.replace(/^Math\./,''),args=[];take('(');for(let i=0;i<functions[name];i++){if(i)take(',');args.push(expr(0,depth+1));}take(')');if(args.some(v=>v.type!=='num'))fail('数学函数仅接受数值');a={kind:'call',name,args,type:'num'};}
      else fail('不支持的变量或函数：'+t);
      while(Object.hasOwn(precedence,peek())&&precedence[peek()]>=min){const op=take(),b=expr(precedence[op]+1,depth+1),logic=['&&','||'].includes(op),compare=['<','>','<=','>=','==','!='].includes(op);
        if(a.type!==(logic?'bool':'num')||b.type!==a.type)fail('运算类型不匹配：'+op);a={kind:'binary',op,a,b,type:logic||compare?'bool':'num'};
      }return a;
    }
    return {peek,take,fail,expr};
  }
  function expression(text,type='num'){if(typeof text==='string'&&text.includes('//'))throw Error('不支持 // 整除，请使用 floor(a / b)');const p=parser(text),a=p.expr();if(p.peek()!=='<end>')p.fail('表达式后有多余内容');if(a.type!==type)p.fail(type==='bool'?'条件必须是比较或逻辑表达式':'需要数值表达式');return a;}
  function print(a){switch(a.kind){case 'number':return Number.isInteger(a.value)?a.value+'.0':String(a.value);case 'bool':return String(a.value);case 'variable':return a.name;case 'unary':return '('+a.op+print(a.value)+')';case 'binary':return '('+print(a.a)+' '+a.op+' '+print(a.b)+')';case 'call':return 'Math.'+a.name+'('+a.args.map(print).join(', ')+')';}}
  function evaluate(a,vars){switch(a.kind){case 'number':case 'bool':return a.value;case 'variable':return vars[a.name];case 'unary':{const v=evaluate(a.value,vars);return a.op==='!'?!v:a.op==='-'?-v:v;}case 'call':return Math[a.name](...a.args.map(v=>evaluate(v,vars)));case 'binary':{const x=evaluate(a.a,vars);if(a.op==='&&')return x&&evaluate(a.b,vars);if(a.op==='||')return x||evaluate(a.b,vars);const y=evaluate(a.b,vars);switch(a.op){case '+':return x+y;case '-':return x-y;case '*':return x*y;case '/':return x/y;case '%':return x%y;case '<':return x<y;case '>':return x>y;case '<=':return x<=y;case '>=':return x>=y;case '==':return x===y;case '!=':return x!==y;}}}}
  function validate(blocks){if(!Array.isArray(blocks)||blocks.length>32)throw Error('最多 32 个行为步骤');return blocks.map((b,i)=>{try{if(!b||!Object.hasOwn(targets,b.target)||!['=','+=','-=','*='].includes(b.op))throw Error('属性或操作无效');if(typeof b.expression!=='string'||typeof b.condition!=='string'||b.expression.length>512||b.condition.length>512)throw Error('单个表达式最多 512 字符');expression(b.expression);expression(b.condition,'bool');return {target:b.target,op:b.op,expression:b.expression,condition:b.condition};}catch(e){throw Error(`步骤 ${i+1}：${e.message}`);}});}
  function compile(blocks){return validate(blocks).map(b=>({...b,value:expression(b.expression),when:expression(b.condition,'bool')}));}
  function run(program,state){const v={...state};for(let i=0;i<program.length;i++){const b=program[i];if(!evaluate(b.when,v))continue;const value=evaluate(b.value,v);if(!Number.isFinite(value))throw Error(`步骤 ${i+1} 得到非有限数值（检查除零或 sqrt/pow）`);v[b.target]=b.op==='='?value:b.op==='+='?v[b.target]+value:b.op==='-='?v[b.target]-value:v[b.target]*value;if(!Number.isFinite(v[b.target]))throw Error(`步骤 ${i+1} 数值溢出`);}for(const k of ['vx','vy','vz'])v[k]=Math.max(-4,Math.min(4,v[k]));v.size=Math.max(0,Math.min(8,v.size));v.alpha=Math.max(0,Math.min(1,v.alpha));v.rotation=Math.max(-360000,Math.min(360000,v.rotation));return v;}
  function readable(a,parent=0){
    let text,rank=10;
    switch(a.kind){
      case 'number':return a.value===Math.PI?'pi':String(a.value);
      case 'bool':return a.value?'True':'False';
      case 'variable':return a.name;
      case 'call':return a.name+'('+a.args.map(v=>readable(v)).join(', ')+')';
      case 'unary':rank=a.op==='!'?2.5:7;text=(a.op==='!'?'not ':a.op)+readable(a.value,rank);break;
      case 'binary':rank=precedence[a.op];text=readable(a.a,rank)+' '+({ '&&':'and','||':'or' }[a.op]||a.op)+' '+readable(a.b,rank+0.1);break;
    }
    return rank<parent?'('+text+')':text;
  }
  function source(blocks){return compile(blocks).map(b=>{const line=b.target+' '+b.op+' '+readable(b.value);return b.when.kind==='bool'&&b.when.value?line:'if '+readable(b.when)+':\n    '+line;}).join('\n');}
  function parse(source){
    if(typeof source!=='string'||source.length>16384)throw Error('代码最多 16 KB');
    const clean=source.replace(/#[^\n]*/g,'');
    // Existing Java-style snippets remain importable; display always uses the new syntax.
    if(/[;{}]/.test(clean))return parseLegacy(clean);
    const blocks=[];let pending=null;
    for(const [index,raw] of clean.split(/\r?\n/).entries()){
      if(!raw.trim())continue;
      const fail=msg=>{throw Error('第 '+(index+1)+' 行：'+msg);};
      if(/\t/.test(raw))fail('请使用空格缩进，不使用 Tab');
      const indent=raw.length-raw.trimStart().length,line=raw.trim();
      if(indent===0&&line.startsWith('if ')){
        if(pending)fail('上一个 if 缺少缩进的赋值语句');
        if(!line.endsWith(':'))fail('if 条件末尾需要冒号');
        try{pending=readable(expression(line.slice(3,-1),'bool'));}catch(e){fail(e.message);}
        continue;
      }
      if(indent!==0&&(!pending||indent!==4))fail('if 下仅支持一条赋值，使用 4 个空格缩进');
      if(indent===0&&pending)fail('if 下的赋值需要 4 个空格缩进');
      const m=/^(vx|vy|vz|size|alpha|rotation)\s*(\+=|-=|\*=|=)\s*(.+)$/.exec(line);
      if(!m)fail('需要属性赋值，例如 size *= 1 + sin(t * pi)');
      try{blocks.push({target:m[1],op:m[2],expression:readable(expression(m[3])),condition:pending||'True'});}catch(e){fail(e.message);}
      pending=null;if(blocks.length>32)fail('最多 32 个行为步骤');
    }
    if(pending)throw Error('最后一个 if 缺少缩进的赋值语句');
    return validate(blocks);
  }
  function parseLegacy(source){const p=parser(source),blocks=[];while(p.peek()!=='<end>'){let condition='true',hasIf=false;if(p.peek()==='if'){p.take();p.take('(');const a=p.expr();if(a.type!=='bool')p.fail('if 条件需要布尔值');condition=print(a);p.take(')');p.take('{');hasIf=true;}const target=p.take(),op=p.take();if(!Object.hasOwn(targets,target)||!['=','+=','-=','*='].includes(op))p.fail('只支持粒子属性的 =、+=、-=、*= 赋值');const a=p.expr();if(a.type!=='num')p.fail('赋值需要数值');p.take(';');if(hasIf)p.take('}');blocks.push({target,op,expression:print(a),condition});if(blocks.length>32)p.fail('最多 32 步');}return validate(blocks);}
  const templates={wave:{title:'横向摆动',blocks:[{target:'vx',op:'+=',expression:'sin(age * 0.2) * 0.003',condition:'True'}]},pulse:{title:'尺寸脉冲',blocks:[{target:'size',op:'*=',expression:'1 + 0.35 * sin(t * pi * 6)',condition:'True'}]},brake:{title:'后半程减速',blocks:[{target:'vx',op:'*=',expression:'0.9',condition:'t >= 0.5'},{target:'vy',op:'*=',expression:'0.9',condition:'t >= 0.5'},{target:'vz',op:'*=',expression:'0.9',condition:'t >= 0.5'}]}};
  const api={targets,expression,print,readable,compile,validate,run,source,parse,templates};if(typeof module!=='undefined')module.exports=api;else root.ParticleBehavior=api;
})(globalThis);
