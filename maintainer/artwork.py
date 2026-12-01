"""Wspolne zrodlo grafiki wektorowej: znak K, ikona, baner Android TV i ikony interfejsu.

Napisy banera sa obrysami fontu Inter Tight z app/assets/fonts (wymaga pakietu fontTools), wiec zasoby
nie potrzebuja osadzonych fontow. Wynik: app/res/drawable/*.xml oraz podglad docs/artwork/*.svg.
"""
from __future__ import annotations

import math
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
LIME = '#53FC18'
INK = '#062108'

# Ikony interfejsu: pole 24x24, sama kreska (kolor nadaje aplikacja przez tint).
ICONS = {
    'arrow_up_right': 'M7 17 17 7M9 7h8v8',
    'arrow_right': 'M5 12h14M13 6l6 6-6 6',
    'folder': 'M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z',
    'package': 'M12 3l8 4.5v9L12 21l-8-4.5v-9zM4 7.5l8 4.5 8-4.5M12 12v9',
    'check': 'M5 12.5l4.5 4.5L19 7.5',
    'refresh': 'M20 12a8 8 0 1 1-2.6-5.9M20 4v5h-5',
    'close': 'M6 6l12 12M18 6L6 18',
    'download': 'M12 4v10M8 10l4 4 4-4M5 19h14',
    'save': 'M5 4h11l3 3v13H5zM8 4v5h7V4M8 20v-6h8v6',
    'clock': 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 7v5l3.2 2',
    'raid': 'M4 7l5 5-5 5M12 7l5 5-5 5',
    'wave': 'M4 10v4M8 7v10M12 4v16M16 8v8M20 10v4',
    'filter': 'M4 5h16l-6 7v6l-4 2v-8z',
    'chat_off': 'M5 5h14a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2h-7l-4 3v-3H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2zM4 3l17 18',
    'hd': 'M3 6a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2zM7 9.5v5M7 12h3.2M10.2 9.5v5M13.6 9.5h1.4a2.5 2.5 0 0 1 0 5h-1.4z',
    'info': 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 11v5M12 7.8v.2',
    'alert': 'M12 4l9 16H3zM12 10v4.5M12 17.3v.2',
    'key': 'M4 11a4 4 0 1 0 8 0 4 4 0 1 0-8 0M12 11h9M17 11v3M21 11v2.5',
    'spark': 'M11 3l1.9 5.1L18 10l-5.1 1.9L11 17l-1.9-5.1L4 10l5.1-1.9zM18.5 15.5l.8 2.2 2.2.8-2.2.8-.8 2.2-.8-2.2-2.2-.8 2.2-.8z',
    'tv': 'M3 6a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2zM8 21h8',
    'chevron_right': 'M9 5l7 7-7 7',
}
STROKES = {'check': 3}   # ptaszek jest wszedzie rysowany grubsza kreska

_fonts: dict[int, object] = {}


def outline(text: str, weight: int, size: float, x: float, y: float, tracking: float = 0.0) -> str:
    """Obrys napisu fontem Inter Tight: lewa krawedz x, linia bazowa y, odstep liter w em."""
    from fontTools.pens.svgPathPen import SVGPathPen
    from fontTools.pens.transformPen import TransformPen
    from fontTools.ttLib import TTFont
    from fontTools.varLib import instancer

    if weight not in _fonts:
        _fonts[weight] = instancer.instantiateVariableFont(TTFont(ROOT / 'app/assets/fonts/InterTight.ttf'), {'wght': weight})
    font = _fonts[weight]
    glyphs, cmap, scale = font.getGlyphSet(), font.getBestCmap(), size / font['head'].unitsPerEm
    pen = SVGPathPen(glyphs, ntos=lambda value: ('%.2f' % value).rstrip('0').rstrip('.'))
    for char in text:
        name = cmap[ord(char)]
        glyphs[name].draw(TransformPen(pen, (scale, 0, 0, -scale, x, y)))
        x += glyphs[name].width * scale + tracking * size
    return pen.getCommands()


def tile(x: float, y: float, size: float) -> str:
    """Zaokraglony kafel znaku (promien 19/64 boku)."""
    r = size * 19 / 64
    return (f'M{x + r:g},{y:g}H{x + size - r:g}Q{x + size:g},{y:g} {x + size:g},{y + r:g}V{y + size - r:g}'
            f'Q{x + size:g},{y + size:g} {x + size - r:g},{y + size:g}H{x + r:g}Q{x:g},{y + size:g} {x:g},{y + size - r:g}'
            f'V{y + r:g}Q{x:g},{y:g} {x + r:g},{y:g}Z')


def letter_k(x: float, y: float, size: float) -> str:
    """Litera K znaku: pien i dwa ramiona, rysowana kreska o zaokraglonych koncach."""
    s = size / 64
    return (f'M{x + 23.5 * s:g},{y + 18 * s:g}V{y + 46 * s:g}M{x + 43.5 * s:g},{y + 18 * s:g}'
            f'L{x + 27 * s:g},{y + 32 * s:g}L{x + 43.5 * s:g},{y + 46 * s:g}')


def mark(x: float, y: float, size: float) -> list[dict]:
    return [
        {'d': tile(x, y, size), 'linear': (x, y, x, y + size, [(0, '#A6FF7E'), (0.55, LIME), (1, '#33CC08')])},
        {'d': letter_k(x, y, size), 'stroke': INK, 'width': 7 * size / 64},
    ]


def _color(value: str) -> str:
    """#RRGGBB albo #AARRGGBB (zapis Androida) bez zmian; SVG dostaje osobno krycie."""
    return value


def _svg_paint(value: str) -> tuple[str, str]:
    if len(value) == 9:
        return '#' + value[3:], '%.3f' % (int(value[1:3], 16) / 255)
    return value, '1'


def write(name: str, width: int, height: int, shapes: list[dict], viewport: tuple[int, int] | None = None, preview: bool = True) -> None:
    view_w, view_h = viewport or (width, height)
    xml = [f'<vector xmlns:android="http://schemas.android.com/apk/res/android" xmlns:aapt="http://schemas.android.com/aapt" '
           f'android:width="{width}dp" android:height="{height}dp" android:viewportWidth="{view_w}" android:viewportHeight="{view_h}">']
    svg = [f'<svg xmlns="http://www.w3.org/2000/svg" width="{width * 4}" height="{height * 4}" viewBox="0 0 {view_w} {view_h}">']
    defs = []
    for index, shape in enumerate(shapes):
        d = shape['d']
        if 'stroke' in shape:
            xml.append(f'    <path android:pathData="{d}" android:strokeColor="{_color(shape["stroke"])}" android:strokeWidth="{shape["width"]:g}" '
                       'android:strokeLineCap="round" android:strokeLineJoin="round"/>')
            color, opacity = _svg_paint(shape['stroke'])
            svg.append(f'<path d="{d}" fill="none" stroke="{color}" stroke-opacity="{opacity}" stroke-width="{shape["width"]:g}" '
                       'stroke-linecap="round" stroke-linejoin="round"/>')
        elif 'linear' in shape or 'radial' in shape:
            if 'linear' in shape:
                x1, y1, x2, y2, stops = shape['linear']
                geometry = f'android:type="linear" android:startX="{x1:g}" android:startY="{y1:g}" android:endX="{x2:g}" android:endY="{y2:g}"'
                defs.append(f'<linearGradient id="g{index}" gradientUnits="userSpaceOnUse" x1="{x1:g}" y1="{y1:g}" x2="{x2:g}" y2="{y2:g}">')
                closing = '</linearGradient>'
            else:
                cx, cy, radius, stops = shape['radial']
                geometry = f'android:type="radial" android:centerX="{cx:g}" android:centerY="{cy:g}" android:gradientRadius="{radius:g}"'
                defs.append(f'<radialGradient id="g{index}" gradientUnits="userSpaceOnUse" cx="{cx:g}" cy="{cy:g}" r="{radius:g}">')
                closing = '</radialGradient>'
            xml.append(f'    <path android:pathData="{d}">\n        <aapt:attr name="android:fillColor">\n            <gradient {geometry}>')
            for offset, value in stops:
                xml.append(f'                <item android:offset="{offset:g}" android:color="{_color(value)}"/>')
                color, opacity = _svg_paint(value)
                defs.append(f'<stop offset="{offset:g}" stop-color="{color}" stop-opacity="{opacity}"/>')
            xml.append('            </gradient>\n        </aapt:attr>\n    </path>')
            defs.append(closing)
            svg.append(f'<path d="{d}" fill="url(#g{index})"/>')
        else:
            xml.append(f'    <path android:pathData="{d}" android:fillColor="{_color(shape["fill"])}"/>')
            color, opacity = _svg_paint(shape['fill'])
            svg.append(f'<path d="{d}" fill="{color}" fill-opacity="{opacity}"/>')
    (ROOT / 'app/res/drawable' / (name + '.xml')).write_text('\n'.join(xml) + '\n</vector>\n', encoding='utf-8')
    if not preview:
        return
    target = ROOT / 'docs/artwork'
    target.mkdir(parents=True, exist_ok=True)
    (target / (name + '.svg')).write_text(svg[0] + ('<defs>' + ''.join(defs) + '</defs>' if defs else '') + ''.join(svg[1:]) + '</svg>', encoding='utf-8')


def main() -> None:
    for name, path in ICONS.items():
        write('ic_' + name, 24, 24, [{'d': path, 'stroke': '#FFFFFF', 'width': STROKES.get(name, 2)}], preview=False)
    for stale in ('wordmark',):
        for old in (ROOT / 'app/res/drawable' / (stale + '.xml'), ROOT / 'docs/artwork' / (stale + '.svg')):
            if old.exists():
                old.unlink()
    write('mark', 64, 64, mark(0, 0, 64))
    write('icon', 96, 96, mark(0, 0, 64), viewport=(64, 64))

    full = 'M0,0H320V180H0Z'
    ring_x, ring_y, ring_r = 254, 90, 44
    end = math.radians(-90 + 250)
    arc = (f'M{ring_x:g},{ring_y - ring_r:g}A{ring_r:g},{ring_r:g} 0 1 1 '
           f'{ring_x + ring_r * math.cos(end):.2f},{ring_y + ring_r * math.sin(end):.2f}')
    circle = (f'M{ring_x:g},{ring_y - ring_r:g}A{ring_r:g},{ring_r:g} 0 1 1 {ring_x:g},{ring_y + ring_r:g}'
              f'A{ring_r:g},{ring_r:g} 0 1 1 {ring_x:g},{ring_y - ring_r:g}')
    banner = [
        {'d': full, 'fill': '#04080A'},
        {'d': full, 'radial': (306, -16, 210, [(0, '#6653FC18'), (1, '#0053FC18')])},
        {'d': full, 'radial': (4, 196, 190, [(0, '#80009E8C'), (1, '#00009E8C')])},
        *mark(24, 24, 52),
        {'d': outline('PATCHER', 800, 38, 23, 122, -0.005), 'fill': '#FFFFFF'},
        {'d': outline('KICK ANDROID TV MOD', 800, 11.6, 24.5, 146, 0.1), 'fill': '#C9D2CC'},
        {'d': circle, 'stroke': '#24FFFFFF', 'width': 9},
        {'d': arc, 'stroke': LIME, 'width': 9},
        {'d': f'M{ring_x - 15:g},{ring_y + 1:g}l10,10 20,-22', 'stroke': LIME, 'width': 6.5},
    ]
    write('banner', 320, 180, banner)


if __name__ == '__main__':
    main()
