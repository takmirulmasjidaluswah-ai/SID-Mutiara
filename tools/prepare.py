#!/usr/bin/env python3
"""Menyiapkan proyek Android: link aplikasi, nama aplikasi, dan ikon (mengikuti logo aplikasi desa)."""
import base64, io, json, os, re, shutil, sys, urllib.request
from xml.sax.saxutils import escape
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, 'android', 'app', 'src', 'main', 'res')
UA = {'User-Agent': 'Mozilla/5.0 (AplikasiDesa-Build)'}


def gagal(pesan):
    print('\n❌ ' + pesan + '\n')
    sys.exit(1)


def baca_config():
    try:
        with open(os.path.join(ROOT, 'app-config.json'), encoding='utf-8') as f:
            return json.load(f)
    except Exception:
        return {}


def ambil_info(url):
    """Mengambil nama + logo dari aplikasi desa (Code.gs versi 2026-12-13 atau lebih baru)."""
    if os.environ.get("APP_TANPA_INFO") == "1":
        return {}
    try:
        req = urllib.request.Request(url + ('&' if '?' in url else '?') + 'aksi=app', headers=UA)
        with urllib.request.urlopen(req, timeout=90) as r:
            data = json.loads(r.read().decode('utf-8'))
        if data.get('success'):
            return data
    except Exception as e:
        print('⚠️  Info aplikasi tidak bisa dibaca (' + str(e)[:80] + '). Memakai nilai bawaan.')
    return {}


def buka_gambar(sumber):
    im = Image.open(sumber)
    im.load()
    return im.convert('RGBA')


TEMA = {  # kunci tema aplikasi -> (utama, gelap, terang); sama dengan Styles.html
    'hijau': ('#438E12', '#2F6B0C', '#62B52B'),
    'modern': ('#4F46E5', '#3730A3', '#818CF8'),
    'biru': ('#0B79B8', '#075985', '#38A9E0'),
    'teal': ('#0F9D8F', '#0B6E65', '#3CC4B6'),
    'merahputih': ('#C62828', '#8E1B1B', '#E85A4F'),
    'senja': ('#D9690B', '#9A4A06', '#F2994A'),
}


def kuadrat(img, size, isi, bg=None):
    canvas = Image.new('RGBA', (size, size), bg if bg else (0, 0, 0, 0))
    im = img.copy()
    im.thumbnail((max(1, int(size * isi)), max(1, int(size * isi))), Image.LANCZOS)
    canvas.alpha_composite(im, ((size - im.width) // 2, (size - im.height) // 2))
    return canvas


def topeng(img, bulat):
    size = img.width
    m = Image.new('L', (size, size), 0)
    d = ImageDraw.Draw(m)
    if bulat:
        d.ellipse((0, 0, size - 1, size - 1), fill=255)
    else:
        d.rounded_rectangle((0, 0, size - 1, size - 1), radius=int(size * 0.2), fill=255)
    out = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    out.paste(img, (0, 0), m)
    return out


def tulis_ikon(logo, tema='hijau'):
    kepadatan = {'mdpi': (48, 108), 'hdpi': (72, 162), 'xhdpi': (96, 216), 'xxhdpi': (144, 324), 'xxxhdpi': (192, 432)}
    putih = (255, 255, 255, 255)
    for nama, (lama, adaptif) in kepadatan.items():
        d = os.path.join(RES, 'mipmap-' + nama)
        os.makedirs(d, exist_ok=True)
        # logo dikecilkan agar seluruhnya terlihat walau ikon dipotong bulat / kotak membulat oleh peluncur HP
        topeng(kuadrat(logo, lama, 0.66, putih), False).save(os.path.join(d, 'ic_launcher.png'))
        topeng(kuadrat(logo, lama, 0.56, putih), True).save(os.path.join(d, 'ic_launcher_round.png'))
        kuadrat(logo, adaptif, 0.44).save(os.path.join(d, 'ic_launcher_foreground.png'))
    # logo untuk launcher awal (splash), PNG persegi transparan 512 px
    ds = os.path.join(RES, 'drawable-nodpi')
    os.makedirs(ds, exist_ok=True)
    kuadrat(logo, 512, 1.0).save(os.path.join(ds, 'splash_logo.png'))
    d = os.path.join(RES, 'mipmap-anydpi-v26')
    os.makedirs(d, exist_ok=True)
    xml = ('<?xml version="1.0" encoding="utf-8"?>\n'
           '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
           '    <background android:drawable="@color/ic_launcher_background"/>\n'
           '    <foreground android:drawable="@mipmap/ic_launcher_foreground"/>\n'
           '</adaptive-icon>\n')
    for n in ('ic_launcher.xml', 'ic_launcher_round.xml'):
        with open(os.path.join(d, n), 'w', encoding='utf-8') as f:
            f.write(xml)
    with open(os.path.join(RES, 'values', 'colors.xml'), 'w', encoding='utf-8') as f:
        u, g, t = TEMA.get(tema, TEMA['hijau'])
        f.write('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
                '    <color name="ic_launcher_background">#FFFFFF</color>\n'
                '    <color name="splash_bg">%s</color>\n    <color name="tema_utama">%s</color>\n'
                '    <color name="tema_gelap">%s</color>\n    <color name="tema_terang">%s</color>\n</resources>\n' % (g, u, g, t))


def xml_teks(s):
    s = escape(s).replace("'", "\\'").replace('"', '\\"')
    return '\\@' + s[1:] if s.startswith('@') else s


def tulis_config(nama, url, api):
    os.makedirs(os.path.join(RES, 'values'), exist_ok=True)
    with open(os.path.join(RES, 'values', 'config.xml'), 'w', encoding='utf-8') as f:
        f.write('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
                '    <string name="app_name">%s</string>\n'
                '    <string name="app_url" translatable="false">%s</string>\n'
                '    <string name="app_api" translatable="false">%s</string>\n'
                '</resources>\n' % (xml_teks(nama), escape(url), escape(api)))


def main():
    cfg = baca_config()
    url = (os.environ.get('APP_URL') or cfg.get('url') or '').strip()
    api = (os.environ.get('APP_API') or cfg.get('api') or '').strip()
    nama = (os.environ.get('APP_NAMA') or cfg.get('nama') or '').strip()
    exec_re = r'^https://script\.google\.com/.+/exec/?$'

    if os.environ.get('APP_URL_BEBAS') != '1':
        if not url:
            gagal('Link aplikasi belum diisi.\n   Bawaan sudah diisi di app-config.json; ubah di sana (bagian "url"), atau isi kolom "Link tampilan" saat menekan Run workflow.\n'
                  '   Boleh link Google Sites (https://sites.google.com/view/...) atau link Web App (https://script.google.com/macros/s/XXXX/exec).')
        if not url.startswith('https://'):
            gagal('Link tampilan tidak valid: ' + url + '\n   Harus diawali https://')
        if not api and re.match(exec_re, url):
            api = url
        if api and not re.match(exec_re, api):
            gagal('Link API tidak valid: ' + api + '\n   Harus link Web App berakhiran /exec, mis. https://script.google.com/macros/s/XXXXXXXX/exec')
        if not api:
            print('⚠️  Link API (/exec) belum diisi: NOTIFIKASI melayang dan ikon otomatis dari logo aplikasi tidak aktif.\n'
                  '   Isi kolom "Link API" (link Web App berakhiran /exec) lalu build ulang untuk mengaktifkannya.')
    url = url.rstrip('/')
    api = api.rstrip('/')

    info = ambil_info(api) if api else {}
    if not nama:
        nama = (info.get('nama') or info.get('desa') or 'Aplikasi Desa').strip()[:30] or 'Aplikasi Desa'

    logo, sumber = None, ''
    override = os.path.join(ROOT, 'logo.png')
    if os.path.exists(override):
        try:
            logo, sumber = buka_gambar(override), 'logo.png (diunggah manual)'
        except Exception as e:
            print('⚠️  logo.png tidak bisa dibaca:', e)
    if logo is None and info.get('ikon'):
        try:
            logo, sumber = buka_gambar(io.BytesIO(base64.b64decode(info['ikon']))), 'logo aplikasi desa'
        except Exception as e:
            print('⚠️  Logo dari aplikasi tidak bisa dibaca:', e)
    if logo is None:
        logo, sumber = buka_gambar(os.path.join(ROOT, 'assets', 'ikon-default.png')), 'ikon bawaan (logo belum diatur di aplikasi)'

    tema = str(info.get('tema') or 'hijau').strip()
    tulis_ikon(logo, tema)
    tulis_config(nama, url, api)
    print('✅ Nama aplikasi : ' + nama)
    print('✅ Link tampilan : ' + url)
    print('✅ Link API      : ' + (api or '(kosong - notifikasi nonaktif)'))
    print('✅ Ikon          : ' + sumber)
    print('✅ Warna tema    : ' + (tema if tema in TEMA else 'hijau'))


if __name__ == '__main__':
    main()
