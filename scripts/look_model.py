"""look_model.py : the detector itself, Marqo/nsfw-image-detection-384 (Apache 2.0). Needs torch, timm, safetensors."""
import hashlib, os, urllib.request
import timm, torch
from PIL import ImageOps
from safetensors.torch import load_file

WHERE = 'https://huggingface.co/Marqo/nsfw-image-detection-384/resolve/0c26ec22111b83f106d72a55f611ec35962bcb65/model.safetensors'
PRINT = '6bf2e0f64a1d20169736c2836e3a787b12379fdc08ba87f7d94a7a3d58eeefce'

class Detector:
    def __init__(self, path='build/detector.safetensors'):
        if not os.path.exists(path): os.makedirs(os.path.dirname(path) or '.', exist_ok=True); urllib.request.urlretrieve(WHERE, path)
        with open(path, 'rb') as f: found = hashlib.sha256(f.read()).hexdigest()
        if found != PRINT: raise RuntimeError('not the detector that we chose')
        self.net = timm.create_model('vit_tiny_patch16_384', pretrained=False, num_classes=2); self.net.load_state_dict(load_file(path)); self.net.eval()
        self.eye = timm.data.create_transform(input_size=(3, 384, 384), interpolation='bicubic', crop_pct=1.0, crop_mode='center', mean=(.5, .5, .5), std=(.5, .5, .5), is_training=False)
    def many(self, pictures):
        with torch.no_grad(): return self.net(torch.stack([self.eye(p) for p in pictures])).softmax(-1)[:, 0].tolist()
    def sure(self, pictures):
        """The mean of each picture and of its mirror: steadier than one look."""
        p = self.many([x for i in pictures for x in (i, ImageOps.mirror(i))]); return [(p[2 * n] + p[2 * n + 1]) / 2 for n in range(len(pictures))]
    def __call__(self, picture): return self.sure([picture])[0]
