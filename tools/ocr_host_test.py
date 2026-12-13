from PIL import Image, ImageDraw, ImageFont
import tempfile, subprocess
from pathlib import Path
root=Path(__file__).resolve().parents[1]
with tempfile.TemporaryDirectory() as d:
    font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',64)
    def fixture(lines,language):
        img=Image.new('RGB',(1600,400),'white');draw=ImageDraw.Draw(img)
        for i,text in enumerate(lines):draw.text((40,50+i*120),text,font=font,fill='black')
        path=Path(d)/'fixture.png';img.save(path)
        return subprocess.run(['tesseract',str(path),'stdout','--tessdata-dir',str(root/'app/src/main/assets/tessdata'),'-l',language,'--psm','6'],check=True,capture_output=True,text=True).stdout.strip()
    for lang,line,words in [('rus','ДОГОВОР № 123/25',['ДОГОВОР','123/25']),('eng','CONTRACT 2025',['CONTRACT','2025'])]:
        result=fixture([line],lang);assert all(w in result for w in words),result
        print(f'PASS single-language {lang}: {result!r}')
    mixed=fixture(['ДОГОВОР № 123/25','CONTRACT 2025'],'rus+eng')
    print('Mixed RU/EN:',repr(mixed))
    if 'CONTRACT' not in mixed or 'ДОГОВОР' not in mixed:
        print('FAIL mixed-script exact words; numeric identifiers recovered:', '123/25' in mixed and '2025' in mixed)
        raise SystemExit(1)
    print('PASS mixed language')
