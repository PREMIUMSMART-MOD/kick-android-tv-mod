"""Odznaki README: przycisk pobierania i pigulki wersji jako pliki SVG w docs/images/badges.

Napisy sa obrysami fontow Inter i Inter Tight z app/assets/fonts (wymaga pakietu fontTools), wiec odznaki
wygladaja tak samo w kazdej przegladarce i na GitHubie, ktory nie laduje fontow do obrazkow SVG. Wersje
pochodza z repozytorium (maintainer/build.py, app/AndroidManifest.xml, app/assets/support.json), a licznik
z API GitHuba: suma pobran plikow .apk ze wszystkich wydan. Skrypt poprawia tez opisy alt w README.md.

Uruchom przy kazdym wydaniu, po zmianie wersji:  python maintainer/badges.py   (bez sieci: --downloads N)
"""
from __future__ import annotations

import argparse
import json
import math
import re
import sys
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
REPO_GITHUB = 'PREMIUMSMART-MOD/kick-android-tv-mod'
LIME, INK, DARK = '#53FC18', '#062108', '#0B0F0C'
ANDROID = {26: '8.0', 27: '8.1', 28: '9', 29: '10', 30: '11', 31: '12', 32: '12L', 33: '13', 34: '14', 35: '15', 36: '16'}
IKONA_POBIERZ = 'M12 4v10M8 10l4 4 4-4M5 19h14'   # ikona "download" z artwork.py

_fonts: dict = {}


def _font(rodzina: str, waga: int, rozmiar: float):
    try:
        from fontTools.ttLib import TTFont
        from fontTools.varLib import instancer
    except ImportError:
        sys.exit('Brak pakietu fontTools (pip install fonttools).')
    opsz = float(min(32, max(14, round(rozmiar)))) if rodzina == 'Inter' else None
    klucz = (rodzina, waga, opsz)
    if klucz not in _fonts:
        osie = {'wght': waga, **({'opsz': opsz} if opsz else {})}
        font = instancer.instantiateVariableFont(TTFont(ROOT / f'app/assets/fonts/{rodzina}.ttf'), osie)
        _fonts[klucz] = (font.getGlyphSet(), font.getBestCmap(), font['head'].unitsPerEm, font['OS/2'].sCapHeight)
    return _fonts[klucz]


def szer(tekst: str, rodzina: str, waga: int, rozmiar: float, odstep: float = 0.0) -> float:
    glify, cmap, upm, _ = _font(rodzina, waga, rozmiar)
    return sum(glify[cmap[ord(c)]].width for c in tekst) * rozmiar / upm + odstep * rozmiar * (len(tekst) - 1)


def wersaliki(rodzina: str, waga: int, rozmiar: float) -> float:
    _, _, upm, cap = _font(rodzina, waga, rozmiar)
    return cap * rozmiar / upm


def napis(tekst: str, rodzina: str, waga: int, rozmiar: float, x: float, y: float, odstep: float = 0.0) -> str:
    """Obrys napisu: lewa krawedz x, linia bazowa y, odstep liter w em."""
    from fontTools.pens.svgPathPen import SVGPathPen
    from fontTools.pens.transformPen import TransformPen

    glify, cmap, upm, _ = _font(rodzina, waga, rozmiar)
    skala = rozmiar / upm
    pen = SVGPathPen(glify, ntos=f)
    for znak in tekst:
        glif = glify[cmap[ord(znak)]]
        glif.draw(TransformPen(pen, (skala, 0, 0, -skala, x, y)))
        x += glif.width * skala + odstep * rozmiar
    return pen.getCommands()


def f(v: float) -> str:
    return ('%.2f' % v).rstrip('0').rstrip('.')


def prostokat(x: float, y: float, w: float, h: float, r: float) -> str:
    r = min(r, h / 2, w / 2)
    return (f'M{f(x + r)},{f(y)}H{f(x + w - r)}A{f(r)},{f(r)} 0 0 1 {f(x + w)},{f(y + r)}V{f(y + h - r)}'
            f'A{f(r)},{f(r)} 0 0 1 {f(x + w - r)},{f(y + h)}H{f(x + r)}A{f(r)},{f(r)} 0 0 1 {f(x)},{f(y + h - r)}'
            f'V{f(y + r)}A{f(r)},{f(r)} 0 0 1 {f(x + r)},{f(y)}Z')


def kafel_k(x: float, y: float, rozmiar: float) -> str:
    """Znak patchera jak w artwork.py: zaokraglony limonkowy kafel i litera K rysowana kreska."""
    r, s = rozmiar * 19 / 64, rozmiar / 64
    kafel = (f'M{f(x + r)},{f(y)}H{f(x + rozmiar - r)}Q{f(x + rozmiar)},{f(y)} {f(x + rozmiar)},{f(y + r)}'
             f'V{f(y + rozmiar - r)}Q{f(x + rozmiar)},{f(y + rozmiar)} {f(x + rozmiar - r)},{f(y + rozmiar)}H{f(x + r)}'
             f'Q{f(x)},{f(y + rozmiar)} {f(x)},{f(y + rozmiar - r)}V{f(y + r)}Q{f(x)},{f(y)} {f(x + r)},{f(y)}Z')
    litera = (f'M{f(x + 23.5 * s)},{f(y + 18 * s)}V{f(y + 46 * s)}M{f(x + 43.5 * s)},{f(y + 18 * s)}'
              f'L{f(x + 27 * s)},{f(y + 32 * s)}L{f(x + 43.5 * s)},{f(y + 46 * s)}')
    return (f'<linearGradient id="k" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#A6FF7E"/>'
            f'<stop offset=".55" stop-color="{LIME}"/><stop offset="1" stop-color="#33CC08"/></linearGradient>'
            f'<path d="{kafel}" fill="url(#k)"/>'
            f'<path d="{litera}" fill="none" stroke="{INK}" stroke-width="{f(7 * s)}" stroke-linecap="round" '
            f'stroke-linejoin="round"/>')


def svg(w: float, h: float, tresc: str, opis: str) -> str:
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{f(w)}" height="{f(h)}" viewBox="0 0 {f(w)} {f(h)}" '
            f'role="img" aria-label="{opis}"><title>{opis}</title>{tresc}</svg>')


def pobierz() -> str:
    """Duzy przycisk w stylu kafla ze sklepu: znak K, dwie linie napisu, limonkowe kolko ze strzalka."""
    h, kafel, kolo = 60, 40, 32
    gora, dol = 'DOWNLOAD FOR', 'Android TV'
    tx = 10 + kafel + 12
    w = math.ceil(tx + max(szer(gora, 'Inter', 600, 10, .1), szer(dol, 'InterTight', 700, 21, -.01)) + 20 + kolo + 14)
    kx = w - 14 - kolo / 2
    s = 16 / 24
    return svg(w, h, f'<path d="{prostokat(0, 0, w, h, 15)}" fill="{DARK}"/>'
                     f'<path d="{prostokat(.5, .5, w - 1, h - 1, 14.5)}" fill="none" stroke="#FFFFFF" stroke-opacity=".22"/>'
                     + kafel_k(10, 10, kafel) +
                     f'<path d="{napis(gora, "Inter", 600, 10, tx, 23.5, .1)}" fill="#A7B0AA"/>'
                     f'<path d="{napis(dol, "InterTight", 700, 21, tx, 45.5, -.01)}" fill="#FFFFFF"/>'
                     f'<circle cx="{f(kx)}" cy="{f(h / 2)}" r="{f(kolo / 2)}" fill="{LIME}"/>'
                     f'<path d="{IKONA_POBIERZ}" transform="translate({f(kx - 8)} {f(h / 2 - 8)}) scale({f(s)})" fill="none" '
                     f'stroke="{INK}" stroke-width="{f(2.4 / s)}" stroke-linecap="round" stroke-linejoin="round"/>',
               'Download the patcher APK for Android TV')


def pigulka(etykieta: str, wartosc: str) -> str:
    """Ciemna pigulka: szara etykieta i limonkowa wartosc, czytelna w jasnym i ciemnym motywie GitHuba."""
    h, roz = 26, 12.5
    y = h / 2 + wersaliki('Inter', 500, roz) / 2
    we = szer(etykieta, 'Inter', 500, roz)
    w = math.ceil(11 + we + 5 + szer(wartosc, 'Inter', 700, roz) + 11)
    return svg(w, h, f'<path d="{prostokat(0, 0, w, h, h / 2)}" fill="{DARK}"/>'
                     f'<path d="{prostokat(.5, .5, w - 1, h - 1, h / 2 - .5)}" fill="none" stroke="#FFFFFF" stroke-opacity=".14"/>'
                     f'<path d="{napis(etykieta, "Inter", 500, roz, 11, y)}" fill="#AEB8B1"/>'
                     f'<path d="{napis(wartosc, "Inter", 700, roz, 11 + we + 5, y)}" fill="{LIME}"/>',
               f'{etykieta} {wartosc}')


def wersje() -> dict[str, str]:
    build = (ROOT / 'maintainer/build.py').read_text(encoding='utf-8')
    manifest = (ROOT / 'app/AndroidManifest.xml').read_text(encoding='utf-8')
    kick = json.loads((ROOT / 'app/assets/support.json').read_text(encoding='utf-8'))
    patcher = re.search(r'"--version-name",\s*default="([^"]+)"', build)
    sdk = re.search(r'minSdkVersion="(\d+)"', manifest)
    if not patcher or not sdk or not kick.get('version'):
        sys.exit('Nie znalazlem wersji patchera (build.py), minSdkVersion (manifest) albo wersji Kicka (support.json).')
    api = int(sdk.group(1))
    if api not in ANDROID:
        sys.exit(f'Nieznany poziom API {api}: dopisz go do slownika ANDROID.')
    kod = f" ({kick['versionCode']})" if kick.get('versionCode') else ''
    return {'patcher': patcher.group(1), 'kick': f"{kick['version']}{kod}", 'android': f'{ANDROID[api]}+'}


def pobrania() -> int:
    zapytanie = urllib.request.Request(f'https://api.github.com/repos/{REPO_GITHUB}/releases?per_page=100',
                                       headers={'Accept': 'application/vnd.github+json', 'User-Agent': 'kick-android-tv-mod-badges'})
    try:
        with urllib.request.urlopen(zapytanie, timeout=20) as odpowiedz:
            wydania = json.load(odpowiedz)
    except Exception as blad:
        sys.exit(f'Nie pobralem licznika z API GitHuba ({blad}). Podaj go recznie: --downloads N')
    return sum(plik.get('download_count', 0) for wydanie in wydania for plik in wydanie.get('assets', [])
               if plik.get('name', '').endswith('.apk'))


def popraw_alt(readme: Path, opisy: dict[str, str]) -> int:
    """Opis alt kazdej odznaki w README idzie za trescia obrazka, zeby czytnik ekranu podawal aktualne wersje."""
    tekst = readme.read_text(encoding='utf-8')
    razem = 0
    for plik, opis in opisy.items():
        wzor = re.compile(r'(<img src="docs/images/badges/' + re.escape(plik) + r'" alt=")[^"]*(")')
        tekst, ile = wzor.subn(lambda m: m.group(1) + opis + m.group(2), tekst)
        razem += ile
    with open(readme, 'w', encoding='utf-8', newline='\n') as wyjscie:
        wyjscie.write(tekst)
    return razem


def main() -> None:
    parser = argparse.ArgumentParser(description='Odznaki README jako pliki SVG w docs/images/badges.')
    parser.add_argument('--downloads', type=int, help='licznik pobran APK bez pytania API GitHuba')
    parser.add_argument('--out', type=Path, default=ROOT / 'docs/images/badges')
    args = parser.parse_args()

    v = wersje()
    licznik = args.downloads if args.downloads is not None else pobrania()
    odznaki = {
        'download.svg': pobierz(),
        'patcher.svg': pigulka('Patcher', v['patcher']),
        'kick.svg': pigulka('Kick', v['kick']),
        'android-tv.svg': pigulka('Android TV', v['android']),
        'downloads.svg': pigulka('Downloads', str(licznik)),
    }
    args.out.mkdir(parents=True, exist_ok=True)
    opisy = {}
    for plik, kod in odznaki.items():
        opisy[plik] = ET.fromstring(kod).get('aria-label')   # przy okazji sprawdza, ze SVG jest poprawnym XML
        with open(args.out / plik, 'w', encoding='utf-8', newline='\n') as wyjscie:
            wyjscie.write(kod + '\n')
    zmiany = popraw_alt(ROOT / 'README.md', opisy)
    print('Odznaki: ' + ', '.join(f'{plik} ({opis})' for plik, opis in opisy.items()))
    print(f'Zapisano w {args.out}; opisy alt w README.md: {zmiany} z {len(opisy)}.')


if __name__ == '__main__':
    main()
