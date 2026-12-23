"""Adaptive MaxYou launcher icons. Keep the real activity available for sharing and links."""
import math
import re
import shutil
from pathlib import Path
from xml.etree import ElementTree as ET

ANDROID = '{http://schemas.android.com/apk/res/android}'
MAIN = 'one.me.android.MainActivity'
LAUNCHER = 'android.intent.category.LAUNCHER'
NAMES = ('Winter', 'Original', 'Classic', 'Orbit', 'Surf', 'Sunset', 'Blossom',
         'Forest', 'Aurora', 'Honey', 'Neon', 'Ink', 'Pop', 'Pixel', 'Heart')
NS = 'xmlns:android="http://schemas.android.com/apk/res/android"'


def _launchers(xml):
    root = ET.fromstring(xml)
    app = root.find('application')
    prefix = root.get('package') + '.launcher.'
    main = app.find(f"activity[@{ANDROID}name='{MAIN}']")
    entries = [item for item in app if item.find(
        f"intent-filter/category[@{ANDROID}name='{LAUNCHER}']") is not None]
    if main is None or entries != [main] or main.get(ANDROID+'enabled') == 'false':
        raise ValueError('Unexpected base launcher declaration')
    if app.findall('activity-alias'):
        raise ValueError('Review existing launcher aliases before patching')
    # Keep the rest of the serialized manifest, including all SEND filters, untouched.
    launcher = (r'(?m)^ *<intent-filter>\s*<action android:name="android\.intent\.action\.MAIN"\s*/>'
                r'\s*<category android:name="android\.intent\.category\.LAUNCHER"\s*/>\s*</intent-filter>\n')
    xml, count = re.subn(launcher, '', xml)
    if count != 1:
        raise ValueError('Unexpected MAIN intent filter')
    after = xml.index('</activity>', xml.index(f'android:name="{MAIN}"')) + len('</activity>')
    aliases = []
    for name in NAMES:
        icon = 'ic_launcher' if name == 'Winter' else 'maxyou_' + name.lower()
        enabled = 'true' if name == 'Winter' else 'false'
        aliases.append(f'''
        <activity-alias android:name="{prefix}{name}" android:targetActivity="{MAIN}"
            android:enabled="{enabled}" android:exported="true"
            android:label="@string/oneme_app_name" android:icon="@mipmap/{icon}">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="{LAUNCHER}"/>
            </intent-filter>
            <meta-data android:name="android.app.shortcuts" android:resource="@xml/shortcuts"/>
        </activity-alias>''')
    return xml[:after] + ''.join(aliases) + xml[after:]


def _path(fill, data, stroke=None, width=0):
    line = (f' android:strokeColor="#{stroke}" android:strokeWidth="{width}"'
            ' android:strokeLineJoin="round"') if stroke else ''
    return f'    <path android:fillColor="#{fill}" android:pathData="{data}"{line}/>'


def _dot(x, y, r):
    return f'M{x-r},{y} a{r},{r} 0,1 0 {2*r},0 a{r},{r} 0,1 0 {-2*r},0Z'


def _star(x, y, r):
    return (f'M{x},{y-r} q0,{r} {r},{r} q-{r},0 -{r},{r}'
            f' q0,-{r} -{r},-{r} q{r},0 {r},-{r}Z')


def _vector(paths):
    return (f'<vector {NS} android:width="108dp" android:height="108dp" '
            'android:viewportWidth="108" android:viewportHeight="108">\n'
            + '\n'.join(paths) + '\n</vector>\n')


def _art(mark):
    """Top and bottom sky colours, middle illustration, raised foreground letter."""
    def logo(ink, dx=0, dy=0, outline=None, thickness=0):
        symbol = _path(ink, mark, outline, thickness)
        if not (dx or dy):
            return symbol
        return (f'    <group android:translateX="{dx}" android:translateY="{dy}">\n'
                f'    {symbol}\n    </group>')

    def raised(ink, shadow):
        return [logo(shadow, 0, 2), logo(ink)]

    # Original violet launcher foreground and background used in MaxYou 0.3.
    yield 'Classic', '6933DA', '6933DA', [], [logo('F7F1FF')]
    stars = ''.join(_star(*s) for s in [(40,28,2.4), (64,31,3.8), (82,50,2.1),
                                       (27,56,1.8), (45,78,2.3), (53,68,1.4)])
    yield 'Orbit', '110D51', '8744EB', [
        _path('564AB5', _dot(46,45,19)),
        _path('B3D7FF', _dot(64,31,5.9)),
        _path('4B34AF', _dot(61.6,29.3,5.2)),
        _path('AFF5FF', _star(39,29,3.8) + _star(53,38,1.8) + _star(78,36,2.3)
              + _dot(28,48,1) + _dot(50,74,1.5) + _dot(60,79,1)),
        _path('00000000', 'M19,71 C-6,64 94,24 95,40 Q97,46 81,54', 'EAADFF', 2.4),
    ], raised('FAF7FF', '45208E') + [
        _path('00000000', 'M18,70 Q37,72 82,53', 'FFA6F3', 2.4),
        _path('FFFFFF', _star(63,61,3.8))]
    yield 'Surf', '0063EC', '60F1DB', [
        _path('38DAFF', 'M0,53 Q29,64 58,41 T108,39 V108 H0Z'),
        _path('038CCB', 'M0,53 Q27,40 57,56 T108,55 V108 H0Z'),
        _path('0055A2', 'M0,59 Q32,77 60,61 T108,60 V108 H0Z'),
        _path('00AFBE', 'M0,76 Q26,58 55,75 T108,76 V108 H0Z'),
        _path('BCFFFD', _dot(42,29,2.3) + _dot(48,33,1.1) + _dot(83,51,2.6)),
    ], raised('F4FFFF', '004881')
    yield 'Sunset', 'FF9735', 'C8307C', [
        _path('FFE182', _dot(54,48,22)),
        _path('F94751', 'M0,48 H108 V52 H0Z M0,55 H108 V108 H0Z'),
        _path('952063', 'M0,59 H108 V108 H0Z'),
        _path('FF9478', 'M22,62 H85 V63 H22Z M42,68 H70 V70 H42Z M46,75 H62 V76 H46Z'),
        _path('5C145F', 'M0,63 L28,72 L58,87 L92,71 L108,76 V108 H0Z')
    ], raised('FFF9E5', '9D1542')
    petals = 'M0,0 Q-8,-4 -4,-11 L0,-9 L3,-12 Q9,-5 0,0Z'
    flowers = [
        f'    <group android:rotation="{a}" android:translateX="{x}" android:translateY="{y}">'
        + _path('FFF4F4', petals) + '</group>'
        for x, y in [(34,34), (81,61), (44,85)] for a in range(0,360,72)]
    yield 'Blossom', 'FFE5EF', 'F49CB7', flowers + [
        _path('F67E9C', _dot(34,34,2) + _dot(81,61,2) + _dot(44,85,2)),
        _path('FFF8F7', 'M55,35 Q52,25 63,26 Q64,35 55,35Z M25,65 Q15,63 21,55 Q29,58 25,65Z'),
    ], raised('912354', 'F489A7')
    hills = 'M0,53 L18,42 L31,54 L53,28 L62,42 L68,37 L82,54 L89,43 L108,53 V108 H0Z'
    yield 'Forest', '60C9B0', '003D3B', [
        _path('FFE592', _dot(60,34,8)), _path('288177', hills),
        _path('085247', 'M0,52 L38,70 L71,55 L108,48 V108 H0Z'),
        _path('003932', ''.join(f'M{x},{y} l-7,16 h4 l-6,13 h18 l-6,-13 h4Z'
                                for x,y in [(25,49),(37,68),(47,64),(60,72),(82,47)])),
    ], raised('FFFBD8', '003832')
    yield 'Aurora', '09102E', '332083', [
        _path('005778', 'M0,82 C28,68 34,8 56,36 C75,54 78,21 108,8 V108 H0Z'),
        _path('1ABDAD', 'M0,83 C28,70 40,13 56,40 C75,67 79,22 108,13 V108 H0Z'),
        _path('0A3E64', 'M0,86 C31,69 41,20 56,44 C76,73 80,28 108,15 V108 H0Z'),
        _path('081637', 'M0,72 Q44,49 57,65 T108,44 V108 H0Z'), _path('BAFFF8', stars)
    ], raised('84FFE1', '04122F')
    rays = []
    for i in range(16):
        a = i * math.pi / 8
        rays.append('M54,54 ' + ' '.join(
            f'L{54+90*math.cos(t):.2f},{54+90*math.sin(t):.2f}' for t in (a, a+.18)) + 'Z')
    yield 'Honey', 'FFE878', 'FF9A1F', [
        _path('48FFFFDD', ' '.join(rays)), _path('FFFBD1', stars)
    ], raised('542302', 'FFB638')
    yield 'Neon', '230F46', '070816', [
        _path('00000000', _dot(54,54,30), '642659', .6),
        _path('00000000', _dot(54,54,26), '215E75', .6)
    ], [logo('100D27', 1.4, 1, 'FF358D', 3.6), logo('191336', -1, -.4, '52FCFF', 2.7)]
    yield 'Ink', '35363B', '080809', [], [logo('FFFFFF')]
    halftone = ''.join(_dot(x+(y//4%2)*2, y, 1) for x in range(16,93,4) for y in range(16,93,4))
    yield 'Pop', 'FF3E94', 'EF2070', [
        _path('6E7F0643', halftone),
        _path('FFF14E', 'M11,47 L42,45 L54,18 L63,44 L95,31 L71,56 L97,79 L58,68 L49,91 L44,61 L15,72 L32,55Z')
    ], [logo('151033', 2, 2.6, '151033', 2), logo('79EFFF', 0, 0, '151033', 1.7)]
    pixel = 'M31,72 V36 H41 V41 H46 V46 H51 V51 H57 V46 H62 V41 H67 V36 H77 V76 H72 V72 H67 V51 H62 V56 H57 V61 H51 V56 H46 V51 H41 V72Z'
    yield 'Pixel', '24133D', '4E2FA9', [
        _path('4559FCF0','M20,63 H32 V75 H20Z M71,27 H78 V34 H71Z M51,77 H56 V82 H51Z'),
        _path('FFFFFFFF','M42,27 H45 V30 H42Z M82,51 H85 V54 H82Z M22,41 H25 V44 H22Z')
    ], [_path('E857BB',pixel,'D345A4',3), _path('71FFFF',pixel)]
    yield 'Heart', 'FF6B8C', 'BD1648', [
        _path('F03861', 'M54,87 L23,57 C3,32 37,15 54,36 C71,15 105,32 85,57 Z'),
        _path('FFB6CE', 'M53,37 C41,29 51,24 53,29 C57,24 65,30 53,37Z')
    ], raised('FFF6F8','AD1239')


def apply(base, work, icons):
    if base.resolve() == work.resolve() or base.resolve() in work.resolve().parents:
        raise ValueError('Never patch the source tree')

    def put(rel, text):
        path = work / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        if not path.is_file() or path.read_text(encoding='utf-8') != text:
            path.write_text(text, encoding='utf-8', newline='\n')

    def adaptive(key, bg, fg):
        put(f'res/mipmap-anydpi/maxyou_{key}.xml', f'''<adaptive-icon {NS}>
    <background android:drawable="{bg}"/>
    <foreground android:drawable="{fg}"/>
    <monochrome android:drawable="@drawable/maxyou_mono"/>
</adaptive-icon>
''')

    manifest = _launchers((work / 'AndroidManifest.xml').read_text(encoding='utf-8'))
    original = Path(__file__).parent / 'art/maxyou_original.png'
    copied = work / 'res/drawable-nodpi/maxyou_original.png'
    copied.parent.mkdir(parents=True, exist_ok=True)
    if not copied.is_file() or copied.read_bytes() != original.read_bytes():
        shutil.copyfile(original, copied)
    put('res/drawable/maxyou_original_art.xml',
        f'<bitmap {NS} android:src="@drawable/maxyou_original" android:gravity="fill" android:filter="true"/>\n')
    adaptive('original', '@android:color/black', '@drawable/maxyou_original_art')
    mark = ' '.join(ET.parse(icons / 'maxyou_mark.xml').find('path').get(ANDROID+'pathData').split())
    generated = []
    for name, top, bottom, scene, letter in _art(mark):
        key = name.lower()
        stem = 'maxyou_' + key
        generated.append(name)
        put(f'res/drawable/{stem}_sky.xml', f'''<shape {NS} android:shape="rectangle">
    <gradient android:angle="270" android:startColor="#{top}" android:endColor="#{bottom}"/>
</shape>
''')
        put(f'res/drawable/{stem}_mark.xml', _vector(letter))
        bg = f'@drawable/{stem}_sky'
        if scene:
            put(f'res/drawable/{stem}_scene.xml', _vector(scene))
            put(f'res/drawable/{stem}_bg.xml', f'''<layer-list {NS}>
    <item android:drawable="{bg}"/>
    <item android:drawable="@drawable/{stem}_scene"/>
</layer-list>
''')
            bg = f'@drawable/{stem}_bg'
        adaptive(key, bg, f'@drawable/{stem}_mark')
    if tuple(generated) != NAMES[2:]:
        raise ValueError('Launcher and art names differ')
    put('AndroidManifest.xml', manifest)
