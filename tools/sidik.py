#!/usr/bin/env python3
"""Mencetak 'sidik' (hash) pengaturan aplikasi: nama, link, dan logo dari aplikasi desa.
Dipakai workflow terjadwal untuk mengetahui apakah pengaturan berubah sejak build terakhir.
Keluaran: 'sidik=<hash>' atau 'sidik=GAGAL' bila info aplikasi tidak bisa dibaca."""
import hashlib, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import prepare as P

cfg = P.baca_config()
url = (os.environ.get('APP_URL') or cfg.get('url') or '').strip().rstrip('/')
api = (os.environ.get('APP_API') or cfg.get('api') or '').strip().rstrip('/') or (url if 'script.google.com' in url else '')
nama = (os.environ.get('APP_NAMA') or cfg.get('nama') or '').strip()
info = P.ambil_info(api) if api else {}
if api and not info:
    print('sidik=GAGAL')
    sys.exit(0)
if not nama:
    nama = (info.get('nama') or info.get('desa') or '').strip()
logo_manual = ''
lp = os.path.join(P.ROOT, 'logo.png')
if os.path.exists(lp):
    logo_manual = hashlib.sha256(open(lp, 'rb').read()).hexdigest()
h = hashlib.sha256('|'.join([nama, url, api, str(info.get('ikon') or ''), logo_manual]).encode('utf-8')).hexdigest()[:16]
print('sidik=' + h)
