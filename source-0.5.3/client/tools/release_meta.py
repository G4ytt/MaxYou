"""Single dev artifact identity and fail-closed checks on the actual compiled Android archive."""
import argparse,json,re,subprocess,sys,zipfile
from pathlib import Path
from xml.etree import ElementTree as ET
HERE=Path(__file__).resolve().parent
def metadata(src=None):
 if src is None:src=json.loads((HERE/'release-version.json').read_text(encoding="utf-8"))
 if not isinstance(src,dict) or set(src)!={"versionName","versionCode"}:raise ValueError("Invalid metadata keys")
 v=src["versionName"];c=src["versionCode"]
 if not isinstance(v,str) or not re.fullmatch(r'[0-9]{1,6}\.[0-9]{1,6}\.[0-9]{1,6}',v) or type(c)!=int or not 6862<=c<=2100000000:raise ValueError("Invalid release metadata")
 return {"version":v,"code":c,"asset":f"MaxYou-{v}-{c}.apk","tag":f"v{v}-{c}","unsigned":f"MaxYou-{v}-{c}-unsigned.apk"}
def binary_tree(dump):
 stack=[];root=None
 for line in dump.splitlines():
  el=re.match(r"^(\s*)E: ([\w.:-]+)\b",line)
  if el:
   level=len(el[1]);node=ET.Element(el[2])
   while stack and stack[-1][0]>=level:stack.pop()
   if stack:stack[-1][1].append(node)
   elif root is None:root=node
   else:raise ValueError("Multiple roots in compiled XML")
   stack.append((level,node));continue
  at=re.match(r"^\s*A: (?:http://schemas.android.com/apk/res/android:)?([\w:.-]+)(?:\(0x[0-9a-fA-F]+\))?=(.+)$",line)
  if at and stack:
   val=at[2];val=val.split('"',2)[1] if val.startswith('"') else val.split(None,1)[0];stack[-1][1].set(at[1],val)
 if root is None:raise ValueError("Cannot parse compiled XML")
 return root
def check_release_archive(z,types):
 for name in z.namelist():
  n=name.casefold()
  if any(k in n.split('/') for k in ('fixtures','testdata','qa-fixtures','.git','.env')) or n.endswith(('.jks','.keystore','.pfx','.p12','.apk','.log','.key')) or n.rsplit('/',1)[-1]=='local.properties':
   raise ValueError('Non-shipping file in APK: '+name)
  if n.endswith(('.pem','.crt','.cer')) and re.search(br'-----BEGIN [^-]*PRIVATE KEY-----',z.read(name)):
   raise ValueError('Private credential in certificate resource')
 for typ in types:
  if typ.startswith(('Ldev/dotqa/','Lqa/maxyou/','Ldev/g4ytt/maxyou/ui/tests/','Ldev/g4ytt/maxyou/styletest/')) or (typ.startswith('Ldev/g4ytt/maxyou/') and re.search(r'(?:Test|Tests|InstrumentedTest)(?:[$;])',typ)):
   raise ValueError('Test class in release')
def check_binary_tree(root):
 app=root.find('application')
 if app is None or any(app.get(k) not in (None,'false') for k in ('debuggable','testOnly')) or root.find('instrumentation') is not None or app.get('allowBackup')!='false':
  raise ValueError('Developer/test configuration or backup enabled in release manifest')
 auth="dev.g4ytt.maxyou.update-files";clazz="dev.g4ytt.maxyou.preview.UpdateCheck$ApkProvider"
 ps=[p for p in root.findall('application/provider') if p.get('name')==clazz or p.get('authorities')==auth]
 if len(ps)!=1 or any(ps[0].get(k)!=v for k,v in {'name':clazz,'authorities':auth,'grantUriPermissions':'true','exported':'false'}.items()):raise ValueError("Missing or unsafe compiled update provider")
 def intent_ok(i):
  return any(a.get('name')=='android.intent.action.VIEW' for a in i.findall('action')) and any(d.get('mimeType')=='application/vnd.android.package-archive' and d.get('scheme')=='content' for d in i.findall('data'))
 if not any(intent_ok(i) for i in root.findall('queries/intent')):raise ValueError('Missing compiled installer query')
 perms={e.get('name') for e in root.findall('uses-permission')}
 if not {'android.permission.INTERNET','android.permission.REQUEST_INSTALL_PACKAGES'}<=perms:raise ValueError('Missing required permission')
def verify(aapt,apk,resources_only=False):
 v=metadata()
 def cmd(*a):return subprocess.check_output([str(aapt),*map(str,a)],encoding='utf-8',errors='replace',timeout=90)
 first=cmd('dump','badging',apk).splitlines()[0]
 if not first.startswith(f"package: name='dev.g4ytt.maxyou' versionCode='{v['code']}' versionName='{v['version']}'"):raise ValueError("Compiled version mismatch; rebuild full resources")
 check_binary_tree(binary_tree(cmd('dump','xmltree',apk,'--file','AndroidManifest.xml')))
 if not resources_only:
  from package_release import classes
  with zipfile.ZipFile(apk) as z:
   actual=set(classes(z.read('classes4.dex')));check_release_archive(z,actual)
  for typ in ("UpdateCheck","UpdatePolicy","UpdateCheck$ApkProvider"):
   if "Ldev/g4ytt/maxyou/preview/"+typ+";" not in actual:raise ValueError("Missing DEX class "+typ)
 return v
if __name__=="__main__":
 parser=argparse.ArgumentParser();parser.add_argument('--verify',type=Path);parser.add_argument('--aapt',type=Path);parser.add_argument('--resources-only',action="store_true");a=parser.parse_args()
 if a.verify:
  if not a.aapt:parser.error("--aapt required")
  print(json.dumps(verify(a.aapt,a.verify,a.resources_only)))
 else:print(json.dumps(metadata()))
