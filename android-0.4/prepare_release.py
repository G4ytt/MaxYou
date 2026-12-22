"""Assemble the private MaxYou Preview overlay for the pinned WhiteMAX resource tree."""
import argparse, shutil, re, json, os
from pathlib import Path
from xml.etree import ElementTree as ET
P=argparse.ArgumentParser()
P.add_argument('base',type=Path)
P.add_argument('work',type=Path)
P.add_argument('icons',type=Path)
a=P.parse_args()
base,work,icons=a.base.resolve(),a.work.resolve(),a.icons.resolve()
if base==work or work in base.parents or base in work.parents: raise SystemExit('Use separate directories')
code='dev.g4ytt.maxyou.preview'
package='dev.g4ytt.maxyou'
title='MaxYou'
orig='ru.oneme.app'
stamp='20146cbcd7b139b954e44cb43ed268f6c02df96e'
if 'versionName: 26.34.1' not in (base/'apktool.yml').read_text() or ET.parse(base/'AndroidManifest.xml').getroot().get('package')!=orig:raise SystemExit('Unexpected base')
if not work.exists():
    print('Staging an isolated source tree...',flush=True)
    shutil.copytree(base,work)
    (work.parent/'maxyou-base-id.txt').write_text(stamp)
elif not (work.parent/'maxyou-base-id.txt').exists() or (work.parent/'maxyou-base-id.txt').read_text()!=stamp:
    raise SystemExit('Unknown work directory. Use a new folder for the build.')
def put(file,text):
    target=work/file
    if not target.is_file() or target.read_text(encoding='utf8')!=text:
        target.write_text(text,encoding='utf8',newline='\n')
def get(file):return (base/file).read_text(encoding='utf8')
def change(s,old,new):
    if s.count(old)!=1:raise RuntimeError('Expected exactly one occurrence of: '+old)
    return s.replace(old,new)
m=get('AndroidManifest.xml')
m=m.replace(orig,package).replace('android:taskAffinity="one.me.application"','android:taskAffinity="'+package+'"')
# Keep all Java class paths and service declarations. A preview should not claim MAX web links.
m=re.sub(r'<intent-filter android:autoVerify="true" android:label="max">','<intent-filter android:label="MaxYou">',m)
m=change(m,'</application>',f'''    <activity android:name="{code}.SettingsActivity" android:label="@string/maxyou_settings" android:theme="@android:style/Theme.Material.Light.NoActionBar" android:exported="true" android:launchMode="singleTop" />
    </application>''')
put('AndroidManifest.xml',m)
meta=change(get('apktool.yml'),'versionName: 26.34.1','versionName: 0.4.0')
put('apktool.yml',change(meta,'versionCode: 6856','versionCode: 6857'))
for filename in (base/'res').glob('values*/strings.xml'):
    path=filename.relative_to(base)
    text=get(path).replace('https://whitemaxmod.com/#terms-of-service','https://legal.max.ru/ps')
    text=re.sub('(?:white)+max',title,text,flags=re.I)
    text=re.sub(r'(<string name="about_app_send_report">)[^<]*(</string>)',r'\1MaxYou\2',text)
    if filename.parent.name=='values':
        assert f'name="oneme_app_name">{title}<' in text
        text=change(text,'</resources>','    <string name="maxyou_settings">Настройки MaxYou</string>\n</resources>')
    put(path,text)
import winter
winter.apply(base,work,icons)
for icon in ('drawable-anydpi/ic_notification.xml','drawable/vkpns_default_notification_icon.xml'):
    put('res/'+icon,(icons/'ic_stat_maxyou.xml').read_text(encoding='utf8'))
shortcuts=get('res/xml/shortcuts.xml').replace(orig+'.sharing.category.', package+'.sharing.category.')
put('res/xml/shortcuts.xml',change(shortcuts,'</shortcuts>',f'''    <shortcut android:shortcutId="maxyou_options" android:enabled="true"
        android:icon="@mipmap/ic_launcher" android:shortcutShortLabel="@string/maxyou_settings">
        <intent android:action="android.intent.action.VIEW" android:targetPackage="{package}"
            android:targetClass="{code}.SettingsActivity"/>
    </shortcut>
</shortcuts>'''))
# Register our row only on the built-in SettingsListScreen's vertical app bar.
cfg='smali_classes3/d4h.smali'
anchor='    invoke-virtual {v0, v2}, Landroid/view/ViewGroup;->addView(Landroid/view/View;)V\n\n    invoke-virtual {p1, v0}, Landroid/view/ViewGroup;->addView(Landroid/view/View;)V'
put(cfg,change(get(cfg),anchor,anchor+'\n\n    invoke-static {v0, p0}, Ldev/g4ytt/maxyou/preview/SettingsActivity;->addEntry(Landroid/widget/LinearLayout;Ldev/g4ytt/maxyou/preview/SettingsActivity$ProfileHost;)V'))
main='smali/one/me/android/MainActivity.smali'
anchor='    invoke-super {p0}, Ll8;->onResume()V'
put(main,change(get(main),anchor,anchor+'\n\n    invoke-static {p0}, Ldev/g4ytt/maxyou/preview/SettingsActivity;->applyOptions(Landroid/app/Activity;)V'))
# Prefix only actual declared authorities and app-scoped permission strings.
root=ET.parse(base/'AndroidManifest.xml').getroot()
attr='{http://schemas.android.com/apk/res/android}'
names={v.get(attr+'authorities') for v in root.findall('application/provider')} | {v.get(attr+'name') for v in root.findall('permission')}
assert len(names)==11 and all(n.startswith(orig+'.') for n in names)
names.add(orig+'.sharing.category.SHORTCUT_SHARE')
refs=work.parent/'maxyou-refs.json'
if not refs.exists():
    selected=[]
    for f in base.glob('smali*/**/*.smali'):
        if f.is_file() and b'ru.oneme.app.' in f.read_bytes():selected.append(f.relative_to(base).as_posix())
    refs.write_text(json.dumps(selected))
for name in json.loads(refs.read_text()):
    if name in (cfg,main):raise RuntimeError('Overlapping UI and namespace edits; review required')
    source=get(name)
    current=source
    for old in names:current=current.replace('"'+old+'"','"'+old.replace(orig,package,1)+'"')
    if current!=source:
        put(name,current)
        print('App-local namespace:',name)
import profiles, deletions
profiles.apply(base,work)
deletions.apply(base,work)
import privacy
privacy.apply(base,work)
import notifications
notifications.apply(base,work)
print('Overlay ready',work)
