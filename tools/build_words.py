"""Builds vendor/words.json: short meanings for English words, with how common each word is.
Meanings: WordNet 3.1 (npm wordnet-db). Frequencies: wordfreq (pip). Usage: python3 tools/build_words.py path/to/wordnet/dict"""
import json,re,sys,collections
from wordfreq import zipf_frequency
D=sys.argv[1];POS={'1':'noun','2':'verb','3':'adj','4':'adv','5':'adj'}
gloss={}
for f,p in(('noun','noun'),('verb','verb'),('adj','adj'),('adv','adv')):
    for l in open(f'{D}/data.{f}',encoding='utf-8'):
        if l[0]!=' ':gloss[p,l[:8]]=l.split('|',1)[1].strip()
senses=collections.defaultdict(list)
for l in open(f'{D}/index.sense',encoding='utf-8'):
    k,off,num,tag=l.split();w,r=k.split('%')
    if re.fullmatch(r"[a-z]{3,}(-[a-z]+)?",w):senses[w].append((-int(tag),int(num),POS[r[0]],off))
BAD=re.compile(r'slur|offensive|obscene|vulgar|disparag|derogat|pejorative|slang',re.I);out={}
for w,s in senses.items():
    z=zipf_frequency(w,'en')
    if not 2.3<=z<=5.3:continue
    m=[]
    for _,_,p,off in sorted(s):
        g=gloss[p,off]
        if BAD.search(g):continue
        g=re.split(r';\s*"|;\s*`',g)[0].split('; ')[0].strip(' ;')
        if len(g)>130:g=g[:128].rsplit(' ',1)[0]+'…'
        t=f'{p}. {g}'
        if t not in m:m.append(t)
        if len(m)==2:break
    if m:out[w]=[round(z,1),*m]
with open('vendor/words.json','w',encoding='utf-8') as f:f.write('{\n'+',\n'.join(json.dumps(w)+':'+json.dumps(v,ensure_ascii=False,separators=(',',':')) for w,v in sorted(out.items()))+'\n}\n')
print(len(out),'words')
