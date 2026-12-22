"""Launcher resources and removal of the previous duplicate About row."""
from pathlib import Path
import re, shutil

def apply(base,work,icons):
    def put(rel,text):
        dest=work/rel
        dest.parent.mkdir(parents=True,exist_ok=True)
        if not dest.is_file() or dest.read_text(encoding="utf-8")!=text:
            dest.write_text(text,encoding="utf-8",newline="\n")
    def source(rel):return (base/rel).read_text(encoding="utf-8")
    img=work/'res/drawable-nodpi/maxyou_winter.jpg'
    img.parent.mkdir(parents=True,exist_ok=True)
    master=Path(__file__).parent/'art/maxyou_winter.jpg'
    if not img.exists() or master.read_bytes()!=img.read_bytes(): shutil.copyfile(master,img)
    # Use the supplied JPEG unchanged. Android supplies the adaptive icon mask.
    put('res/drawable/ic_launcher_background.xml','''<bitmap xmlns:android="http://schemas.android.com/apk/res/android"
        android:src="@drawable/maxyou_winter" android:filter="true" android:gravity="fill"/>''')
    put('res/drawable/maxyou_mono.xml',(icons/'maxyou_mark.xml').read_text(encoding='utf8'))
    put('res/mipmap-anydpi/ic_launcher.xml',source('res/mipmap-anydpi/ic_launcher.xml').replace(
        '<monochrome android:drawable="@drawable/ic_launcher_foreground"', '<monochrome android:drawable="@drawable/maxyou_mono"'))
    put('res/drawable/ic_launcher_foreground.xml','''<layer-list xmlns:android="http://schemas.android.com/apk/res/android">
        <item><inset android:inset="14%"><bitmap android:src="@drawable/maxyou_winter"
            android:filter="true" android:gravity="fill"/></inset></item></layer-list>''')
    # Both variants of the About list used to insert the same extra entry.
    path='smali_classes2/z.smali'
    text=source(path)
    for result,group in [('v1','v3'),('v3','v1')]:
        block=f'''    invoke-static {{}}, Lpfm;->c()Lar5;

    move-result-object {result}

    invoke-virtual {{{group}, {result}}}, Lfu9;->add(Ljava/lang/Object;)Z'''
        if text.count(block)!=1:raise ValueError('Unexpected About list structure')
        text=text.replace(block,'    nop')
    put(path,text)
    path='smali_classes2/pfm.smali'
    text=source(path)
    assert text.count('.method public static c()Lar5;')==1
    put(path,re.sub(r'\.method public static c\(\)Lar5;.*?\.end method','',text,flags=re.S))
    path='smali_classes2/i0.smali'
    text=source(path)
    text,count=re.subn(r'    invoke-static \{p[01]\}, Lone/me/mods/Mods;->showDialog\(Landroid/content/Context;\)V','    nop',text)
    if count!=2:raise ValueError('Unexpected About actions')
    put(path,text)
