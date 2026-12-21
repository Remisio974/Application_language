"""Extraction privée pour le manuel A1 français. Dépendances PyMuPDF et pykakasi."""
import json,re,sys,fitz,pykakasi
from pathlib import Path
ranges=[(54,56),(72,75),(92,92),(114,116),(142,144),(173,173),(199,203),(228,230),(251,253),(274,276),(299,301),(324,326),(353,356),(383,385),(411,413),(440,441),(467,468),(491,491)]
def extract(pages):
    trans=pykakasi.kakasi()
    result={}
    for lesson,(a,b) in enumerate(ranges,1):
        for page in range(a,b+1):
            spans=pages[str(page)]
            anchors=sorted((y-10,t.strip()) for x,y,size,t in spans if x<160 and re.fullmatch(fr'{lesson:02}-\d\d',t.strip()))
            for i,(start,track) in enumerate(anchors):
                end=anchors[i+1][0] if i+1<len(anchors) else 795
                lines={}
                for x,y,size,t in sorted(spans):
                    if start<=y<end and x>=164 and (11.8<=size<=13.2 or (lesson<=2 and 8.8<=size<=9.6)):
                        lines[y]=lines.get(y,'')+t
                rows=[]
                for y,t in sorted(lines.items()):
                    if any(x<100 and abs(y-yy)<3 and size>17 for x,yy,size,_ in spans): continue
                    t=t.strip()
                    if not t:continue
                    if lesson<=2 and re.match('[“a-zA-Z]',t) and rows:
                        rows[-1][1]=t
                    else:
                        jp=t.split('：',1)[-1].strip()
                        reading=' '.join(k['hepburn'] for k in trans.convert(jp))
                        if rows and "：" not in t and "：" in rows[-1][0]:
                            rows[-1][0]+=t
                            rows[-1][1]+=" "+reading
                        else: rows.append([t,reading])
                if rows: result[track]=rows
        subset=[v for k,v in result.items() if k.startswith(f'{lesson:02}-')]
        print(lesson,len(subset),sum(map(len,subset)))
    return result

if __name__=='__main__':
    doc=fitz.open(sys.argv[1])
    if len(doc)!=515:raise ValueError("Édition française de 515 pages attendue")
    pages={}
    for a,b in ranges:
        for i in range(a,b+1):
            pages[str(i)]=[(round(s['origin'][0]),round(s['origin'][1]),round(s['size'],1),s['text']) for block in doc[i-1].get_text('dict',flags=0)['blocks'] for line in block.get('lines',[]) for s in line['spans'] if s['text'].strip()]
    data=extract(pages)
    Path(sys.argv[2]).write_text(json.dumps(data,ensure_ascii=False),encoding='utf8')
