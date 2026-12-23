"""Verify the assembled DEX class list against the preview manifest before signing."""
import argparse
import re
import struct
import shutil
import zipfile
import xml.etree.ElementTree as ET
from pathlib import Path
from check_manifest import check, ANDROID, COMPONENTS, PACKAGE
from appearance import NAMES

def classes(buf):
    if not buf.startswith(b'dex\n'):
        raise ValueError('Not a DEX file')
    def word(at):
        return struct.unpack_from('<I',buf,at)[0]
    strings, types, count, table = word(60),word(68),word(96),word(100)
    for i in range(count):
        reference=word(table+32*i)
        offset=word(strings+4*word(types+4*reference))
        while buf[offset] & 128:
            offset+=1
        start=offset+1
        yield buf[start:buf.index(b'\x00',start)].decode('utf8',errors='replace')

def badge_host(server):
    if not server:
        return ''
    label = r'[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?'
    match = re.fullmatch(r'https://((?:'+label+r'\.)+[a-z]{2,63})/?', server.lower(), re.ASCII)
    if not match or not server.isascii() or len(match[1]) > 253:
        raise ValueError('BadgeServer must be an HTTPS origin without port, path or credentials')
    return match[1]

def main(work, server='', auth='totp'):
    host = badge_host(server)
    manifest=ET.parse(work/'project'/'AndroidManifest.xml').getroot()
    expected='dev.g4ytt.maxyou'
    errors,warnings=check(manifest,[],expected)
    for w in warnings:print('Warning:',w)
    if errors:raise ValueError(errors)
    extra=(work/'dex'/'classes.dex').read_bytes()
    target='L'+PACKAGE.replace('.','/')+'/SettingsActivity;'
    declared=set(classes(extra))
    for module in ('People','Appearance','BadgeRegistry','BadgeApi','BadgePanel','Badges','ChatSnow'):
        if target.replace('SettingsActivity',module) not in declared:
            raise ValueError('Missing MaxYou module: '+module)
    for item in (target,target[:-1]+'$ProfileHost;',target.replace('SettingsActivity','DeletedMessages'),target.replace('SettingsActivity','DeletedMessages$Adapter'),target.replace('SettingsActivity','Privacy')):
        if item not in declared:raise ValueError('UI class missing: '+item)
    source=work/'resources-and-client.apk'
    with zipfile.ZipFile(source) as apk:
        if 'classes4.dex' in apk.namelist():raise ValueError('Preview DEX slot busy')
        for name in ('classes.dex','classes2.dex','classes3.dex'):
            data=apk.read(name)
            if b'Ldev/g4ytt/maxyou/preview/DeletedMessages;' not in data:
                raise ValueError('Missing local archive integration in '+name)
            if name!='classes2.dex' and target.encode() not in data:
                raise ValueError('Missing preview integration in '+name)
            if name=='classes3.dex':
                if not {'LMaxYouHolder;', 'LMaxYouRow;', 'Lkfb;'}.issubset(set(classes(data))): raise ValueError('Missing inline rows')
            if name in ('classes2.dex','classes3.dex') and target.replace('SettingsActivity','People').encode() not in data:
                raise ValueError('Missing profile ID hook in '+name)
            if name=='classes2.dex' and target.replace('SettingsActivity','ChatSnow').encode() not in data:
                raise ValueError('Missing chat backdrop')
            if name=='classes.dex' and b'Ldev/g4ytt/maxyou/preview/Privacy;' not in data: raise ValueError('Missing privacy module')
            if b'whitemax' in data.lower(): raise ValueError('Unexpected brand: '+name)
            for class_name in classes(data):
                if class_name in declared:raise ValueError('Duplicate class: '+class_name)
                declared.add(class_name)
        libs=[i for i in apk.infolist() if i.filename.startswith('lib/') and i.filename.endswith('.so')]
        if len(libs)!=68 or any(lib.compress_type for lib in libs):
            raise ValueError('Unexpected native library count or compression')
        if any('whitemax' in t.lower() for t in (apk.read('resources.arsc').decode('utf-8','ignore'),apk.read('resources.arsc').decode('utf-16le','ignore'))):raise ValueError('Unexpected resource branding')
        if apk.read('res/drawable-nodpi/maxyou_winter.jpg')!=(Path(__file__).parent/'art'/'maxyou_winter.jpg').read_bytes():raise ValueError('Launcher source JPEG changed')
        # AAPT recompresses PNG data. Verify the signature and IHDR dimensions.
        if apk.read('res/drawable-nodpi/maxyou_original.png')[:24]!=(Path(__file__).parent/'art'/'maxyou_original.png').read_bytes()[:24]:raise ValueError('Original logo changed')
    app=manifest.find('application')
    launchers=[node for node in app if node.find(
        f"intent-filter/category[@{ANDROID}name='android.intent.category.LAUNCHER']") is not None]
    if [node.get(ANDROID+'name') for node in launchers] != [expected+'.launcher.'+n for n in NAMES]:
        raise ValueError('Launcher aliases do not match the picker')
    for idx,alias in enumerate(launchers):
        if (alias.get(ANDROID+'enabled','true')=='true') != (idx==0) or alias.get(ANDROID+'targetActivity')!='one.me.android.MainActivity':
            raise ValueError('Invalid default launcher configuration')
    for item in [app]+list(app):
        if item!=app and item.tag not in COMPONENTS-{'activity-alias'}:continue
        name=item.get(ANDROID+'name')
        if name.startswith('android.'):continue
        if name.startswith('.'):name=PACKAGE+name
        if 'L'+name.replace('.','/')+';' not in declared:raise ValueError('Missing component '+name)
    if b'whitemax' in extra.lower():raise ValueError('Unexpected settings branding')
    out=work/'complete-raw.apk'
    shutil.copyfile(source,out)
    with zipfile.ZipFile(out,'a') as apk:
        location='assets/maxyou-badge-host.txt'
        mode='assets/maxyou-badge-bot.txt'
        if location in apk.namelist() or mode in apk.namelist():
            raise ValueError('Unexpected preconfigured badge host')
        if host:
            apk.writestr(location,host.encode('ascii'))
            if auth == 'max':
                apk.writestr(mode,b'max')
        apk.writestr('classes4.dex',extra,compress_type=zipfile.ZIP_DEFLATED)
    print('Badges:', host or 'offline, permanent developers only')
    print('Manifest and component checks passed,',len(declared),'classes in 4 DEX files.')
if __name__=='__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('work', type=Path)
    parser.add_argument('--server', default='')
    parser.add_argument('--auth', choices=['totp','max'], default='totp')
    args = parser.parse_args()
    main(args.work, args.server, args.auth)
