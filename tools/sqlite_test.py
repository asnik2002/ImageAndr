import sqlite3,time,re
from pathlib import Path
source=(Path(__file__).resolve().parents[1]/'app/src/main/java/com/asnik/photoexplorer/data/IndexDb.kt').read_text()
db=sqlite3.connect(':memory:')
for sql in re.findall(r'db\.execSQL\("(CREATE (?:TABLE|VIRTUAL TABLE|INDEX)[^"\n]+)"\)',source):db.execute(sql)
t0=time.perf_counter()
with db:
    db.executemany('INSERT INTO photos(uri,name,folder,mime,bytes,modified,taken,width,height,source,category) VALUES(?,?,?,?,?,?,?,?,?,?,?)',((f'content://synthetic/{i}',f'photo{i}.jpg','fixture','image/jpeg',100,1,i,100,100,'media','contract' if i%1000==0 else 'photo') for i in range(100000)))
    db.executemany('INSERT INTO search_index(docid,name,folder,text,category,barcode,tags,color) VALUES(?,?,?,?,?,?,?,?)',((i+1,f'photo{i}.jpg','fixture','договоров номер 123/25' if i%1000==0 else 'обычное изображение','contract' if i%1000==0 else 'photo','','','') for i in range(100000)))
print(f'Inserted 100000 synthetic rows in {time.perf_counter()-t0:.3f} s')
for query,expected in [('"договор*"',100),('"договор*" AND "123*"',100),('"обычное*"',99900),('"missing*"',0)]:
    t=time.perf_counter();actual=db.execute('SELECT count(*) FROM search_index WHERE search_index MATCH ?',(query,)).fetchone()[0];assert actual==expected,(query,actual);print(f'PASS {query}: {actual}, {(time.perf_counter()-t)*1000:.2f} ms')
# Check actual bounded-candidate query syntax
q='SELECT * FROM photos WHERE 1=1 AND id IN (SELECT docid FROM search_index WHERE search_index MATCH ? UNION SELECT id FROM (SELECT id FROM photos WHERE 1=1 ORDER BY taken DESC,id DESC LIMIT 1000)) ORDER BY taken DESC,id DESC LIMIT ? OFFSET ?'
assert len(db.execute(q,('"договор*"',3000,0)).fetchall())==1099
print('PASS hybrid candidate SQL')
