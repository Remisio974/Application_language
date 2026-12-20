"""Construit des packs privés pour l'édition française A1 de 515 pages."""
import argparse, hashlib, io, json, zipfile
from pathlib import Path
import fitz
from PIL import Image

def build(source, dest, lesson):
    index = json.loads(Path(__file__).with_name('Lunora_A1.json').read_text('utf8'))
    pdf = source / index['pdf']
    if not pdf.exists():
        pdf, = source.glob('*.pdf')
    doc = fitz.open(pdf)
    if len(doc) != index['pages']:
        raise ValueError('Édition attendue : 515 pages')
    dest.mkdir(exist_ok=True, parents=True)
    for entry in index['lessons']:
        number = entry['lesson']
        if lesson is not None and number != lesson:
            continue
        first = entry['firstPage']
        if number and f'L{number} - 1' not in doc[first-1].get_text():
            raise ValueError(f'Pagination différente à la page {first}')
        name = dest / f'Lunora_L{number:02}.zip'
        tmp = name.with_suffix('.tmp')
        manifest = dict(version=1, lesson=number, pages=[], sha256={})
        with zipfile.ZipFile(tmp, 'w') as archive:
            def add(filename, data):
                manifest['sha256'][filename] = hashlib.sha256(data).hexdigest()
                archive.writestr(filename, data)
            tracks = {k for k in index['tracks'] if k.startswith(f'{number:02}-')}
            used = set()
            for page in range(first, entry['lastPage']+1):
                pix = doc[page-1].get_pixmap(dpi=150, alpha=False, colorspace=fitz.csRGB)
                stream = io.BytesIO()
                Image.frombytes('RGB', (pix.width, pix.height), pix.samples).save(stream, 'WEBP', quality=89, method=3)
                add(f'p{page-first+1}.webp',stream.getvalue())
                zones = [dict(rect=z['rect'], ids=[z['track']]) for z in entry['labels'] if z['page']==page]
                for z in entry['ranges']:
                    if z['page']!=page:
                        continue
                    a,b=z['start'],z['end']
                    ids=[k for k in sorted(tracks) if a['track']<=k<=b['track']]
                    zones.append(dict(rect=a['rect'][:2]+b['rect'][2:],ids=ids))
                zones.sort(key=lambda z:(round(z['rect'][1],2),z['rect'][0]))
                for zone in zones:
                    used.update(zone['ids'])
                manifest['pages'].append(zones)
            if used!=tracks:
                raise ValueError(f'Pistes incohérentes : {used ^ tracks}')
            for key in sorted(tracks):
                add(key+'.mp3',(source/index['tracks'][key]).read_bytes())
            archive.writestr('manifest.json',json.dumps(manifest))
        tmp.replace(name)
        print(name,len(tracks),name.stat().st_size,flush=True)

if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('source',type=Path)
    p.add_argument('dest',type=Path)
    p.add_argument('--lesson',type=int,choices=range(19))
    args=p.parse_args()
    build(args.source,args.dest,args.lesson)
