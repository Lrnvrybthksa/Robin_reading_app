/* Robin in the headset: a floating reading screen with a control bar under it.
   The page (index.html) owns the library, the pace, the scores and the quiz; this file draws and handles input. */
import * as THREE from './vendor/three.module.min.js';

const W=2048,H=1280,CH=400,MX=170,F='"Atkinson Hyperlegible",Verdana,sans-serif';
const THEMES={dark:{bg:'#0a1d21',ink:'#e6f5f4',soft:'#9dbabc',line:'#24474c',mark:'#17737a',btn:'#52e0dc',btnInk:'#07262b',hot:'#ff8590'},light:{bg:'#f7fbfb',ink:'#07262b',soft:'#4a6468',line:'#c3d8d9',mark:'#8ff0ec',btn:'#07262b',btnInk:'#ffffff',hot:'#c81e3a'}};
const PLACES=[['lake','Night lake'],['hills','Morning hills'],['room','Dark room']];
let api,mode,renderer,scene,camera,rig,main,ctl,stage,marks=[],hover,cue,world,session=null,frames=0,C;
let hands=[],mouse=null,view='library',page=0,L=0;
const S={t:null,secs:[],i:0,ws:[],chunks:[],at:0,run:false,ms:0,t0:0,next:0,seen:new Set(),pages:[],pg:0,mode:'guide',cur:null,q:null,qi:0,right:0,picked:null,order:[],msg:'',busy:''};
const head={q:new THREE.Quaternion(),last:0,still:0,total:0,speed:0};
const P=()=>({vrTheme:'dark',vrSize:72,vrScale:1,vrDist:2,vrPlace:'lake',vrCue:true,...api.prefs()});

/* ---------- drawing surfaces ---------- */
function surface(w,h,mw){const c=document.createElement('canvas');c.width=w;c.height=h;const tex=new THREE.CanvasTexture(c);tex.colorSpace=THREE.SRGBColorSpace;tex.anisotropy=8;tex.generateMipmaps=true;tex.minFilter=THREE.LinearMipmapLinearFilter;
  const mesh=new THREE.Mesh(new THREE.PlaneGeometry(mw,mw*h/w),new THREE.MeshBasicMaterial({map:tex,transparent:true,toneMapped:false}));mesh.renderOrder=3;return{c,g:c.getContext('2d'),tex,mesh,w,h,mw,hits:[],wipe(){this.g.clearRect(0,0,w,h);this.hits=[]},done(){tex.needsUpdate=true}}}
const flat=(w,h,color,order,op=1)=>{const m=new THREE.Mesh(new THREE.PlaneGeometry(w,h),new THREE.MeshBasicMaterial({color,toneMapped:false,transparent:op<1,opacity:op}));m.renderOrder=order;return m};
const fam=()=>P().font==='lit'?'Literata,Georgia,serif':F;
function text(s,t,x,y,size,o={}){const g=s.g;g.font=`${o.b?700:400} ${size}px ${o.f||F}`;g.fillStyle=o.c||C.ink;g.textAlign=o.a||'left';g.textBaseline='alphabetic';if(o.max){t=String(t);if(g.measureText(t).width>o.max){while(t.length>1&&g.measureText(t+'…').width>o.max)t=t.slice(0,-1);t=t.trimEnd()+'…'}}g.fillText(t,x,y);return g.measureText(t).width}
function wrap(s,t,x,y,size,max,lh,o={}){s.g.font=`${o.b?700:400} ${size}px ${F}`;let line='';for(const w of String(t).split(/\s+/)){if(line&&s.g.measureText(line+' '+w).width>max){text(s,line,x,y,size,o);y+=lh;line=w}else line=line?line+' '+w:w}text(s,line,x,y,size,o);return y+lh}
function box(s,x,y,w,h,r,fill,stroke){const g=s.g;g.beginPath();g.roundRect(x,y,w,h,r);if(fill){g.fillStyle=fill;g.fill()}if(stroke){g.strokeStyle=stroke;g.lineWidth=4;g.stroke()}}
function btn(s,x,y,w,h,label,fn,o={}){const on=o.on;box(s,x,y,w,h,18,on?C.btn:o.fill||null,on?C.btn:o.edge||C.soft);if(o.left)text(s,label,x+32,y+h/2+(o.size||44)*.35,o.size||44,{c:on?C.btnInk:o.c||C.ink,b:o.b,max:w-64});else text(s,label,x+w/2,y+h/2+(o.size||44)*.35,o.size||44,{a:'center',c:on?C.btnInk:o.c||C.ink,b:on||o.b,max:w-24});if(fn)s.hits.push({x,y,w,h,fn})}

/* ---------- the place around you ---------- */
function build(place){if(world){scene.remove(world);world.traverse(o=>{o.geometry?.dispose();o.material?.dispose()})}world=new THREE.Group();scene.add(world);if(mode==='immersive-ar')return;
  const K={lake:['#050b1c','#123a4c','#0a2a35','#0b1d2a'],hills:['#5fb4d8','#ffe3c2','#3f7f86','#2b5a5f'],room:['#030607','#0a1214','#070d0f','#0a1214']}[place]||[];
  const sky=new THREE.SphereGeometry(60,32,20),pos=sky.attributes.position,col=[],a=new THREE.Color(K[0]),b=new THREE.Color(K[1]),c=new THREE.Color();for(let i=0;i<pos.count;i++){c.copy(b).lerp(a,Math.min(1,Math.max(0,pos.getY(i)/34)));col.push(c.r,c.g,c.b)}sky.setAttribute('color',new THREE.Float32BufferAttribute(col,3));
  world.add(new THREE.Mesh(sky,new THREE.MeshBasicMaterial({vertexColors:true,side:THREE.BackSide,depthWrite:false})));
  const ground=new THREE.Mesh(new THREE.CircleGeometry(58,48),new THREE.MeshBasicMaterial({color:K[2]}));ground.rotation.x=-Math.PI/2;world.add(ground);
  if(place==='room')return;
  const ridge=(r,base,amp,color,seed)=>{const n=96,v=[],ix=[];for(let i=0;i<=n;i++){const t=i/n*Math.PI*2,h=base+amp*(Math.sin(t*3+seed)+.6*Math.sin(t*7+seed*2)+.35*Math.sin(t*13+seed*3));v.push(Math.cos(t)*r,0,Math.sin(t)*r,Math.cos(t)*r,Math.max(.4,h),Math.sin(t)*r);if(i<n){const k=i*2;ix.push(k,k+1,k+2,k+1,k+3,k+2)}}const g=new THREE.BufferGeometry();g.setAttribute('position',new THREE.Float32BufferAttribute(v,3));g.setIndex(ix);world.add(new THREE.Mesh(g,new THREE.MeshBasicMaterial({color,side:THREE.DoubleSide})))};
  if(place==='lake'){ridge(50,5,1.6,'#0d2b3b',1);ridge(40,2.6,1,'#081c27',4);
    const st=[];for(let i=0;i<500;i++){const u=Math.random()*Math.PI*2,h=.15+Math.random()*.85,q=Math.sqrt(1-h*h);st.push(Math.cos(u)*q*56,h*56,Math.sin(u)*q*56)}const g=new THREE.BufferGeometry();g.setAttribute('position',new THREE.Float32BufferAttribute(st,3));world.add(new THREE.Points(g,new THREE.PointsMaterial({color:'#cfe9f2',size:.22})));
    const m=new THREE.Mesh(new THREE.CircleGeometry(2.6,40),new THREE.MeshBasicMaterial({color:'#e9f3ea'}));m.position.set(-24,24,-42);m.lookAt(0,1.6,0);world.add(m);
    for(let i=0;i<7;i++){const w=flat(3.4-i*.3,.12,'#5f8f99',0,.5-i*.05);w.rotation.x=-Math.PI/2;w.position.set(-10+i*1.2,.02,-32+i*3);world.add(w)}}
  else{ridge(52,9,2.4,'#9cc7cf',2);ridge(44,5.5,1.8,'#6ea6ab',5);ridge(35,2.6,1.2,'#4c8b8c',8);const m=new THREE.Mesh(new THREE.CircleGeometry(3.4,40),new THREE.MeshBasicMaterial({color:'#fff6df'}));m.position.set(26,17,-46);m.lookAt(0,1.6,0);world.add(m)}}

/* ---------- laying out words ---------- */
function layout(){const p=P(),g=main.g,z=p.vrSize,lh=z*1.62,top=190,bot=H-110,s=p.bio,B=`700 ${z}px ${fam()}`,N=`400 ${z}px ${fam()}`,memo=new Map();
  const cut=w=>{if(!s)return[['',w]];return bold(w,s)};
  const size=w=>{let m=memo.get(w);if(!m){let x=0;m={seg:cut(w).map(([b,r])=>{g.font=B;const bw=b?g.measureText(b).width:0;g.font=N;const rw=r?g.measureText(r).width:0,o={b,r,x,bw};x+=bw+rw;return o})};m.w=x;memo.set(w,m)}return m};
  g.font=N;const sp=g.measureText(' ').width;let x=MX,y=top+z,pg=[];S.pages=[pg];S.ws.forEach((o,i)=>{const m=size(o.w),np=i&&S.ws[i-1].p!==o.p;if(np){x=MX;y+=lh*1.45}else if(x>MX&&x+m.w>W-MX){x=MX;y+=lh}if(y>bot){pg=[];S.pages.push(pg);x=MX;y=top+z}pg.push({i,x,y,m});o.pg=S.pages.length-1;o.x=x;o.y=y;o.wd=m.w;x+=m.w+sp});S.z=z}
function bold(w,s){const out=[];let rest=w;while(rest){const m=rest.match(/^([^\p{L}\p{N}]*)([\p{L}\p{M}\p{N}'’]+)([^]*)$/u);if(!m){out.push(['',rest]);break}const ch=[...m[2]],k=ch.length<2?1:api.clamp(Math.ceil(ch.length*s),1,ch.length-(ch.length>3?1:0));if(m[1])out.push(['',m[1]]);out.push([ch.slice(0,k).join(''),ch.slice(k).join('')]);rest=m[3]}return out}

/* ---------- views ---------- */
const titleBar=(t,sub)=>{text(main,t,MX,104,50,{b:1,max:W-MX*2-(sub?560:0)});if(sub)text(main,sub,W-MX,104,38,{c:C.soft,a:'right'})};
function draw(){C=THEMES[P().vrTheme]||THEMES.dark;main.back.material.color.set(C.bg);ctl.back.material.color.set(C.bg);main.wipe();ctl.wipe();marks.forEach(m=>m.visible=false);stage.mesh.visible=false;hover.visible=false;({library,read,after,quiz,verdict,settings,progress}[view])();main.done();ctl.done()}
const go=v=>{pause();view=v;draw()};
function tabs(){const p=(x,l,v)=>btn(ctl,x,60,400,120,l,()=>{page=0;go(v)},{on:view===v});p(120,'Library','library');p(545,'Progress','progress');p(970,'Settings','settings');btn(ctl,1395,60,250,120,'Recenter',recenter);btn(ctl,1670,60,258,120,'Leave VR',leave);
  text(ctl,'Point and pull the trigger. Pinch works if you use your hands.',W/2,290,38,{a:'center',c:C.soft})}
function library(){const own=api.library(),done=api.done(),items=[...own,...api.practice()],n=6,last=Math.ceil(items.length/n)-1;page=api.clamp(page,0,last);titleBar('What do you want to read?',last?`${page+1} of ${last+1}`:'');
  items.slice(page*n,page*n+n).forEach((t,k)=>{const y=170+k*148,pr=t.kind==='practice',f=pr?0:api.clamp((t.read||0)/t.words,0,1);box(main,MX,y,W-MX*2,130,18,null,C.line);text(main,t.title,MX+36,y+58,46,{b:1,max:W-MX*2-80});
    text(main,S.busy===t.id?'Opening…':pr?`Practice, ${t.words} words${done.has(t.id)?', done':''}`:f>=1?'Finished':api.mins(t.words*(1-f)/P().wpm)+' left at your pace',MX+36,y+106,36,{c:C.soft});if(!pr){box(main,W-MX-436,y+88,400,10,5,C.line);if(f)box(main,W-MX-436,y+88,400*f,10,5,C.hot)}main.hits.push({x:MX,y,w:W-MX*2,h:130,fn:()=>openText(t)})});
  if(page>0)btn(main,MX,1090,320,110,'Previous',()=>{page--;draw()});if(page<last)btn(main,W-MX-320,1090,320,110,'More',()=>{page++;draw()});
  if(!own.length)wrap(main,'To add your own books, leave VR and tap Add something to read.',MX+360,1130,36,W-MX*2-720,46,{c:C.soft});tabs()}
async function openText(t){S.busy=t.id;draw();try{S.secs=await api.load(t)}catch{S.busy='';draw();return}S.busy='';S.t=t;S.i=(t.read||0)>=t.words?0:api.clamp(t.sec||0,0,S.secs.length-1);S.mode=P().mode;if(t.kind==='practice'&&S.mode==='skim')S.mode='page';section()}
function section(){S.ws=api.prep(S.secs[S.i]);reset();layout();view='read';draw()}
function reset(){S.run=false;S.end=false;S.at=0;S.pg=0;S.ms=0;S.seen=new Set();head.still=head.total=0;const p=P();S.chunks=api.chunk(S.ws,S.mode==='word'?0:p.chunk)}
const paced=()=>S.mode==='guide'||S.mode==='word',cidx=()=>{const i=S.chunks.findIndex(c=>c[c.length-1]>=S.at);return i<0?0:i};
const hidden=()=>S.t.kind==='practice'&&!S.run&&!S.end&&S.mode!=='word',moving=()=>paced()&&!S.end;
function read(){const pr=S.t.kind==='practice';titleBar(S.t.title,(pr?'':`Section ${S.i+1} of ${S.secs.length}`)+((S.mode!=='word'||S.end)&&S.pages.length>1?`${pr?'':'   '}Page ${S.pg+1} of ${S.pages.length}`:''));const g=main.g;
  if(S.mode==='word'&&!S.end){const x=W*.4;g.fillStyle=C.hot;g.fillRect(x-3,430,6,60);g.fillRect(x-3,790,6,60);stage.mesh.visible=true}
  else if(hidden()){text(main,S.ms?'Paused':'Ready when you are',W/2,600,76,{b:1,a:'center'});text(main,'The text shows when you press Start, so the timing is fair.',W/2,680,42,{a:'center',c:C.soft})}
  else for(const o of S.pages[S.pg]){g.globalAlpha=S.mode==='skim'&&!S.ws[o.i].lead?.32:1;g.fillStyle=C.ink;g.textAlign='left';g.textBaseline='alphabetic';for(const q of o.m.seg){if(q.b){g.font=`700 ${S.z}px ${fam()}`;g.fillText(q.b,o.x+q.x,o.y)}if(q.r){g.font=`400 ${S.z}px ${fam()}`;g.fillText(q.r,o.x+q.x+q.bw,o.y)}}g.globalAlpha=1}
  if(S.mode==='guide'&&!hidden()&&!S.end)for(const o of S.pages[S.pg])main.hits.push({x:o.x,y:o.y-S.z,w:o.wd,h:S.z*1.4,quiet:1,fn:()=>jump(o.i)});
  if(!pr&&!S.run&&S.secs.length>1){const go=d=>()=>{S.i+=d;api.place(S.t,S.secs,S.i);section()};if(S.i)btn(main,MX,H-88,420,70,'Previous section',go(-1),{size:36});if(S.i<S.secs.length-1)btn(main,W-MX-420,H-88,420,70,'Next section',go(1),{size:36})}
  controls();if(moving())mark()}
function controls(){const ms=[['page','Page'],['guide','Guided'],['word','One word'],...(S.t.kind==='practice'?[]:[['skim','Skim']])],w=1220/ms.length;ms.forEach(([m,l],i)=>btn(ctl,60+i*w,34,w-14,110,l,()=>{pause();S.mode=m;api.setPref({mode:m});reset();draw()},{on:S.mode===m}));
  btn(ctl,1320,34,320,110,'Settings',()=>go('settings'));btn(ctl,1660,34,328,110,'Library',()=>go('library'));
  const y=186,h=170,g=S.run?'Pause':S.ms?'Resume':'Start';
  if(S.end){const f=S.pg>0,l=S.pg<S.pages.length-1;btn(ctl,60,y,400,h,'Page back',()=>flip(-1),{c:f?C.ink:C.soft});btn(ctl,490,y,400,h,'Next page',()=>flip(1),{c:l?C.ink:C.soft});btn(ctl,920,y,430,h,'Read again',toggle);btn(ctl,1380,y,608,h,'Done',finish,{on:1,size:64})}
  else if(paced()){btn(ctl,60,y,170,h,'−',()=>pace(-10),{size:80});text(ctl,P().wpm,370,y+90,84,{a:'center',b:1});text(ctl,'words a minute',370,y+146,34,{a:'center',c:C.soft});btn(ctl,510,y,170,h,'+',()=>pace(10),{size:80});btn(ctl,710,y,330,h,'Repeat',repeat);btn(ctl,1070,y,918,h,g,toggle,{on:1,size:64})}
  else{const l=S.pg>=S.pages.length-1;btn(ctl,60,y,430,h,'Page back',()=>flip(-1),{c:S.pg?C.ink:C.soft});btn(ctl,520,y,680,h,g,toggle,{on:!S.run,size:64});btn(ctl,1230,y,758,h,l?'Done':'Next page',()=>flip(1),{on:S.run,size:58})}}
const px=(s,x,y)=>[(x/s.w-.5)*s.mw,(.5-y/s.h)*s.mw*s.h/s.w];
function mark(){marks.forEach(m=>m.visible=false);if(S.end)return;const c=S.chunks[cidx()];if(!c)return;
  if(S.mode==='word'){const w=S.ws[c[0]].w,ch=[...w],lead=(w.match(/^[^\p{L}\p{N}]*/u)||[''])[0].length,n=ch.length-lead,k=Math.min(ch.length-1,lead+(n<2?0:n<6?1:n<10?2:n<14?3:4)),g=stage.g;stage.wipe();let z=150;const a=ch.slice(0,k).join(''),b=ch[k],d=ch.slice(k+1).join('');g.textBaseline='alphabetic';g.textAlign='left';const fit=()=>{g.font=`400 ${z}px ${fam()}`;return[g.measureText(a).width,g.measureText(b).width,g.measureText(d).width]};let m=fit();while(z>60&&(m[0]+m[1]/2>stage.w*.4-10||m[1]/2+m[2]>stage.w*.6-10)){z-=8;m=fit()}const x=stage.w*.4-m[1]/2;g.fillStyle=C.ink;g.fillText(a,x-m[0],180);g.fillText(d,x+m[1],180);g.fillStyle=C.hot;g.fillText(b,x,180);stage.done();return}
  if(hidden())return;const f=S.ws[c[0]];if(f.pg!==S.pg){S.pg=f.pg;draw();return}
  let n=0,i=0;while(i<c.length&&n<marks.length){const a=S.ws[c[i]];let j=i;while(j+1<c.length&&S.ws[c[j+1]].y===a.y&&S.ws[c[j+1]].pg===a.pg)j++;const b=S.ws[c[j]];if(a.pg===S.pg){const x0=a.x-12,x1=b.x+b.wd+12,[x,y]=px(main,(x0+x1)/2,a.y-S.z*.3),m=marks[n++];m.position.set(x,y,.002);m.scale.set((x1-x0)/W*main.mw,S.z*1.36/W*main.mw,1);m.material.color.set(C.mark);m.visible=true}i=j+1}}
function pace(d){api.setPref({wpm:api.clamp(P().wpm+d,100,700)});if(view==='read'){ctl.wipe();controls();ctl.done()}}
function start(now=performance.now()){if(S.run)return;S.run=true;S.t0=now;head.last=0;if(paced())hold(now);draw()}
function hold(now){const c=S.chunks[cidx()];c.forEach(i=>S.seen.add(i));S.next=now+c.reduce((a,i)=>a+S.ws[i].k,0)*60000/P().wpm}
function pause(){if(!S.run)return;S.ms+=performance.now()-S.t0;S.run=false}
function toggle(){if(view!=='read')return;if(S.end){reset();return start()}if(S.run){pause();draw()}else start()}
function jump(i){S.at=i;const g=S.ws[i].pg;if(S.run)hold(performance.now());if(g!==S.pg){S.pg=g;draw()}else mark()}
function repeat(){if(!paced())return;let i=Math.max(0,S.chunks[cidx()][0]-1);if(S.ws[i]?.end&&i)i--;while(i>0&&!S.ws[i-1].end&&S.ws[i-1].p===S.ws[i].p)i--;jump(i)}
function skipOn(){if(!paced())return;let i=S.chunks[cidx()][0];while(i<S.ws.length-1&&!S.ws[i].end&&S.ws[i+1].p===S.ws[i].p)i++;jump(Math.min(i+1,S.ws.length-1))}
function flip(d){if(!S.end&&d>0&&S.pg>=S.pages.length-1){if(hidden()&&!S.ms)return start();return finish()}S.pg=api.clamp(S.pg+d,0,S.pages.length-1);draw()}
function step(now){if(!S.run||!paced()||now<S.next)return;const i=cidx();if(i+1>=S.chunks.length){pause();S.end=true;S.pg=S.pages.length-1;return draw()}S.at=S.chunks[i+1][0];const late=now-S.next;hold(now-Math.min(late,60));if(S.mode==='guide'||S.mode==='word')mark()}
function finish(){pause();const w=S.mode==='page'?S.ws.length:S.mode==='skim'?S.ws.filter(x=>x.lead).length:S.seen.size,s=S.ms/1000,wpm=s>2?Math.round(w/s*60):0;S.still=head.total>3?Math.round(head.still/head.total*100):null;
  S.cur=wpm?{id:api.uid(),at:Date.now(),text:S.t.id,title:S.t.title,kind:S.t.kind,mode:S.mode,bio:S.mode==='word'?0:P().bio,words:w,wpm,score:null,secs:Math.round(s),vr:1,...(S.still!=null?{still:S.still}:{})}:null;if(S.cur)api.saveRun({...S.cur});api.place(S.t,S.secs,S.i+1);S.q=null;go('after')}
const more=()=>S.t.kind!=='practice'&&S.i<S.secs.length-1,nextSec=()=>{S.i++;section()};
function big(x,n,l){text(main,n,x,430,150,{b:1});wrap(main,l,x,500,40,500,50,{c:C.soft})}
function after(){text(main,S.t.kind==='practice'?'Now, what stuck?':more()?`Section ${S.i+1} done`:'You finished it',MX,200,76,{b:1});big(MX,S.cur?api.fmt(S.cur.wpm):'–',S.cur?'words a minute':'not timed, press Start next time');if(S.still!=null)big(MX+620,S.still+'%','of the time your head was still');
  if(S.msg)wrap(main,S.msg,MX,720,44,W-MX*2,58);else wrap(main,'Say the main point to yourself first. Pulling it from memory helps it stick.',MX,720,46,W-MX*2,60);
  const b=[];if(S.mode!=='skim')b.push(['Quiz me',startQuiz]);if(more())b.push(['Next section',()=>{S.msg='';nextSec()}]);b.push(['Library',()=>{S.msg='';go('library')}]);b.forEach(([l,f],i)=>btn(ctl,120+i*620,110,570,170,l,f,{on:!i,size:56}))}
function startQuiz(){S.q=api.quiz(S.t,S.secs[S.i]);if(!S.q.length){S.msg='This section is too short for a quiz.';return draw()}S.msg='';S.qi=S.right=0;S.picked=null;S.order=S.q.map(q=>api.shuffle(q.options.map((_,i)=>i)));go('quiz')}
function quiz(){const q=S.q[S.qi];text(main,`Question ${S.qi+1} of ${S.q.length}`,MX,120,40,{c:C.soft});let y=wrap(main,q.q,MX,210,54,W-MX*2,68,{b:1})+4;y=Math.max(y-40,350);const h=Math.min(142,(H-190-y)/q.options.length-16);
  S.order[S.qi].forEach((o,k)=>{const ok=o===q.answer,mine=o===S.picked,done=S.picked!=null;btn(main,MX,y+k*(h+16),W-MX*2,h,(done?ok?'✓  ':mine?'✕  ':'':'')+q.options[o],done?null:()=>{S.picked=o;S.right+=ok;draw()},{left:1,size:46,fill:done&&ok?C.mark:null,edge:done&&mine&&!ok?C.hot:null,c:done&&mine&&!ok?C.hot:null,b:done&&ok})});
  if(S.picked!=null){wrap(main,(S.picked===q.answer?'Right. ':'Not quite. ')+q.why,MX,H-120,42,W-MX*2,50);const l=S.qi===S.q.length-1;btn(ctl,624,110,800,180,l?'See my result':'Next question',()=>{if(l){S.msg=api.coach(S.cur,S.right/S.q.length);go('verdict')}else{S.qi++;S.picked=null;draw()}},{on:1,size:60})}else text(ctl,'Pick an answer above',W/2,215,44,{a:'center',c:C.soft})}
function verdict(){text(main,`${S.right} of ${S.q.length} right`,MX,300,130,{b:1});let y=wrap(main,S.msg,MX,440,54,W-MX*2,72);if(S.t.gist)y=wrap(main,'The main point: '+S.t.gist,MX,y+50,46,W-MX*2,62,{c:C.soft});if(S.still!=null)wrap(main,`Your head was still ${S.still}% of the time.`,MX,y+40,46,W-MX*2,62,{c:C.soft});
  const pr=S.t.kind==='practice',b=[];const clear=f=>()=>{S.msg='';f()};if(pr)b.push(['Another passage',clear(()=>{const d=api.done(),a=api.practice();openText(a.find(x=>!d.has(x.id))||a[Math.floor(Math.random()*a.length)])})]);else if(more())b.push(['Next section',clear(nextSec)]);b.push(['My progress',clear(()=>go('progress'))],['Library',clear(()=>go('library'))]);b.forEach(([l,f],i)=>btn(ctl,120+i*620,110,570,170,l,f,{on:!i,size:56}))}
function progress(){const s=api.scored(),l=s.slice(-5),v=s.filter(r=>r.still!=null).slice(-5);titleBar('Your progress');if(!l.length)wrap(main,'Read a practice passage and take its quiz to start your chart.',MX,300,54,W-MX*2,72);else{big(MX,api.fmt(api.avg(l.map(r=>r.wpm))),'words a minute, last 5 checks');big(MX+600,Math.round(api.avg(l.map(r=>r.score))*100)+'%','of questions right');if(v.length)big(MX+1200,Math.round(api.avg(v.map(r=>r.still)))+'%','of the time your head was still');
    const c=s.slice(-14),m=Math.max(300,...c.map(r=>r.wpm)),w=Math.min(110,(W-MX*2)/c.length-16);c.forEach((r,i)=>{const x=MX+i*(w+16),h=r.wpm/m*400,y=1130-h;box(main,x,y,w,h,6,C.mark);box(main,x,1130-h*r.score,w,h*r.score,6,C.btn);text(main,api.fmt(r.wpm),x+w/2,y-16,32,{a:'center'})});text(main,'Bar height is speed. The bright part is the share you understood.',MX,1200,36,{c:C.soft})}tabs()}
function settings(){const p=P();titleBar('Settings');const row=(y,l,k,opts)=>{text(main,l,MX,y+66,42);const x0=640,w=(W-MX-x0)/opts.length;opts.forEach(([v,n],i)=>btn(main,x0+i*w,y,w-14,104,n,()=>{api.setPref({[k]:v});if(k==='vrPlace')build(v);if(k==='vrScale'||k==='vrDist')arrange();if(S.t){S.chunks=api.chunk(S.ws,S.mode==='word'?0:P().chunk);layout();S.pg=S.ws[S.at]?.pg||0}draw()},{on:p[k]===v,size:38}))};
  const r=[['Bionic text','bio',[[0,'Off'],[.35,'Light'],[.5,'Medium'],[.65,'Strong']]],['Highlighter','chunk',[[1,'One word'],[18,'Phrase'],[32,'Wide']]],['Text size','vrSize',[[58,'Small'],[72,'Medium'],[88,'Large'],[108,'Huge']]],['Typeface','font',[['atk','Clear sans'],['lit','Book serif']]],['Screen size','vrScale',[[.75,'Small'],[1,'Medium'],[1.35,'Large']]],['Distance','vrDist',[[1.5,'Near'],[2,'Middle'],[2.8,'Far']]],['Screen','vrTheme',[['dark','Dark'],['light','Light']]],mode==='immersive-ar'?null:['Place','vrPlace',PLACES],['Head cue','vrCue',[[true,'Glow when I move'],[false,'Off']]]].filter(Boolean);r.forEach((x,i)=>row(150+i*122,...x));
  if(S.t&&S.ws.length)btn(ctl,624,220,800,140,'Back to reading',()=>go('read'),{on:1,size:52});const t=(x,l,f)=>btn(ctl,x,40,400,130,l,f);t(120,'Library',()=>go('library'));t(545,'Progress',()=>go('progress'));t(970,'Recenter',recenter);t(1395,'Leave VR',leave)}

/* ---------- placing the screen, pointing, head stillness ---------- */
function arrange(){const p=P(),k=p.vrScale;main.root.scale.setScalar(k);main.root.position.set(0,.08*k,-p.vrDist);const near=Math.min(1.5,p.vrDist-.15);ctl.root.position.set(0,-(.44*k*near/p.vrDist)-.27,-near);ctl.root.rotation.x=-.42}
const v1=new THREE.Vector3(),q1=new THREE.Quaternion(),e1=new THREE.Euler();
function recenter(){camera.getWorldPosition(v1);camera.getWorldQuaternion(q1);e1.setFromQuaternion(q1,'YXZ');rig.position.set(v1.x,Math.max(.7,v1.y)-.02,v1.z);rig.rotation.y=e1.y}
const ray=new THREE.Raycaster();
function aim(origin,dir){ray.set(origin,dir);const h=ray.intersectObjects([main.mesh,ctl.mesh],false)[0];if(!h)return null;const s=h.object===main.mesh?main:ctl,x=h.uv.x*s.w,y=(1-h.uv.y)*s.h;return{s,d:h.distance,hit:s.hits.findLast(b=>x>=b.x&&x<=b.x+b.w&&y>=b.y&&y<=b.y+b.h)}}
function glow(a){const b=a?.hit;if(!b||b.quiet){hover.visible=false;return}const [x,y]=px(a.s,b.x+b.w/2,b.y+b.h/2);if(hover.parent!==a.s.root)a.s.root.add(hover);hover.position.set(x,y,.006);hover.scale.set(b.w/a.s.w*a.s.mw,b.h/a.s.w*a.s.mw,1);hover.visible=true}
const press=a=>a?.hit?.fn();
function handRay(h){h.c.getWorldPosition(v1);h.c.getWorldQuaternion(q1);return aim(v1.clone(),new THREE.Vector3(0,0,-1).applyQuaternion(q1))}
function pointers(){let best=null;for(const h of hands){h.line.visible=h.dot.visible=false;if(!h.on)continue;const a=handRay(h);const quiet=S.run&&view==='read'&&a?.s!==ctl;h.line.visible=!quiet;h.line.scale.z=a?a.d:1.2;if(a){h.dot.visible=!quiet;h.dot.position.z=-a.d+.008;if(a.hit&&(!best||h===hands.last))best=a}}if(!session&&mouse)best=aim(mouse.o,mouse.d);glow(best)}
function pads(){for(const h of hands){const g=h.src?.gamepad;if(!g)continue;const ax=g.axes[2]??0,ay=g.axes[3]??0,dir=Math.abs(ax)>.7?(ax>0?'r':'l'):Math.abs(ay)>.7?(ay>0?'d':'u'):'',a=!!g.buttons[4]?.pressed,b=!!g.buttons[5]?.pressed;
    if(dir!==h.dir){h.dir=dir;if(view==='read'){if(dir==='l')moving()?repeat():flip(-1);if(dir==='r')moving()?skipOn():flip(1);if(dir==='u'&&moving())pace(10);if(dir==='d'&&moving())pace(-10)}}
    if(a&&!h.a)toggle();if(b&&!h.b)recenter();h.a=a;h.b=b}}
function steady(now){camera.getWorldQuaternion(q1);if(!head.last){head.q.copy(q1);head.last=now;return}const dt=now-head.last;if(dt<100)return;head.speed=head.speed*.5+.5*(head.q.angleTo(q1)*57.3/(dt/1000));head.q.copy(q1);head.last=now;const moving=head.speed>7;if(S.run&&dt<500){head.total+=dt/1000;if(!moving)head.still+=dt/1000}cue.visible=!!(S.run&&moving&&P().vrCue)}
function loop(){const now=performance.now();if(++frames===4&&session)recenter();step(now);steady(now);if(hands.length)pads();pointers();renderer.render(scene,camera)}

/* ---------- setting up and leaving ---------- */
function make(){renderer=new THREE.WebGLRenderer({antialias:true,alpha:true});renderer.setPixelRatio(Math.min(2,devicePixelRatio));renderer.xr.enabled=true;renderer.xr.setFramebufferScaleFactor(1.2);scene=new THREE.Scene();camera=new THREE.PerspectiveCamera(62,1,.05,200);camera.position.set(0,1.6,0);rig=new THREE.Group();rig.position.set(0,1.58,0);scene.add(rig);
  const panel=(h,mw,pad)=>{const s=surface(W,h,mw);s.root=new THREE.Group();s.back=flat(mw+pad,mw*h/W+pad,'#0a1d21',1);s.back.position.z=-.004;s.root.add(s.back,s.mesh);s.mesh.position.z=.004;rig.add(s.root);return s};
  main=panel(H,1.4,.03);ctl=panel(CH,1.15,.02);for(let i=0;i<3;i++){const m=flat(1,1,'#17737a',2);m.visible=false;main.root.add(m);marks.push(m)}
  stage=surface(W,256,1.4);stage.mesh.position.z=.005;stage.mesh.renderOrder=4;main.root.add(stage.mesh);hover=flat(1,1,'#52e0dc',5,.18);hover.visible=false;main.root.add(hover);
  cue=flat(1.43,.012,'#ff8590',2);cue.position.set(0,-.875/2-.03,.002);cue.visible=false;main.root.add(cue);
  for(let i=0;i<2;i++){const c=renderer.xr.getController(i),line=new THREE.Line(new THREE.BufferGeometry().setFromPoints([new THREE.Vector3(),new THREE.Vector3(0,0,-1)]),new THREE.LineBasicMaterial({color:'#8ff0ec',transparent:true,opacity:.6})),dot=new THREE.Mesh(new THREE.CircleGeometry(.009,20),new THREE.MeshBasicMaterial({color:'#ffffff',depthTest:false}));dot.renderOrder=9;line.visible=dot.visible=false;c.add(line,dot);scene.add(c);const h={c,line,dot,on:false,src:null,dir:'',a:false,b:false};hands.push(h);
    c.addEventListener('connected',e=>{h.on=true;h.src=e.data});c.addEventListener('disconnected',()=>{h.on=false;h.src=null;line.visible=dot.visible=false});c.addEventListener('select',()=>{hands.last=h;press(handRay(h))})}
  /* a flat view on a computer screen, used to check the scene without a headset */
  const el=renderer.domElement,pt=e=>{const r=el.getBoundingClientRect();ray.setFromCamera(new THREE.Vector2((e.clientX-r.left)/r.width*2-1,1-(e.clientY-r.top)/r.height*2),camera);mouse={o:ray.ray.origin.clone(),d:ray.ray.direction.clone()}};el.addEventListener('pointermove',pt);el.addEventListener('click',e=>{pt(e);press(aim(mouse.o,mouse.d))})}
function leave(){if(session)session.end();else close()}
function close(){pause();renderer.setAnimationLoop(null);renderer.domElement.remove();session=null;mode=null;api.left()}
export async function enter(a,m){api=a;const ask=m==='flat'?null:navigator.xr.requestSession(m,{optionalFeatures:['local-floor','hand-tracking']});if(ask)session=await ask;mode=m;
  try{if(!renderer)make();await Promise.race([Promise.all(['400','700'].flatMap(w=>[document.fonts.load(`${w} 60px "Atkinson Hyperlegible"`),document.fonts.load(`${w} 60px Literata`)])).catch(()=>{}),new Promise(r=>setTimeout(r,1500))]);
    frames=0;S.t=null;S.ws=[];S.msg='';S.busy='';page=0;view='library';build(P().vrPlace);arrange();draw();
    if(session){session.addEventListener('end',close,{once:true});session.addEventListener('visibilitychange',()=>{if(session&&session.visibilityState!=='visible'&&S.run){pause();draw()}});renderer.xr.setReferenceSpaceType('local-floor');await renderer.xr.setSession(session).catch(async()=>{renderer.xr.setReferenceSpaceType('local');await renderer.xr.setSession(session)});renderer.xr.setFoveation(0);renderer.xr.getReferenceSpace()?.addEventListener?.('reset',()=>{frames=0})}
    else{const el=renderer.domElement;Object.assign(el.style,{position:'fixed',inset:0,zIndex:9});document.body.append(el);renderer.setSize(innerWidth,innerHeight);camera.aspect=innerWidth/innerHeight;camera.updateProjectionMatrix()}
    renderer.setAnimationLoop(loop)}catch(e){session?.end().catch(()=>{});throw e}}
export const inspect=()=>({S,view,main,ctl,head});
