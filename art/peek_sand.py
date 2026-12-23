import sys,os;sys.path.insert(0,'art');import fetch
from PIL import Image
os.makedirs('out',exist_ok=True);L=['aerial_beach_01','aerial_beach_02','aerial_beach_03','coast_sand_01','coast_sand_05','damp_beach_sand','damp_beach_sand_02','damp_sand','sand_03','aerial_sand']
S=Image.new('RGB',(5*380,4*380))
for i,a in enumerate(L):
    f=fetch.texture(a);im=Image.open(f['Diffuse']).convert('RGB');x,y=i%5*380,i//5*760;S.paste(im.resize((376,376)),(x,y));S.paste(Image.open(f['nor_gl']).convert('RGB').resize((376,376)),(x,y+380));print('INFO',a,im.size,im.resize((1,1)).getpixel((0,0)))
S.save('out/sables.jpg',quality=88)
