"""Narrow manifest declarations for a user-confirmed Android update; source retains its formatting."""
import xml.etree.ElementTree as ET
NS='{http://schemas.android.com/apk/res/android}'
PKG='dev.g4ytt.maxyou'
AUTH=PKG+'.update-files'
CLASS=PKG+'.preview.UpdateCheck$ApkProvider'
MIME='application/vnd.android.package-archive'
def apply(text):
 root=ET.fromstring(text)
 if root.get('package')!=PKG:raise ValueError('Unexpected package')
 perms={e.get(NS+'name') for e in root.findall('uses-permission')}
 if not {'android.permission.INTERNET','android.permission.REQUEST_INSTALL_PACKAGES'}.issubset(perms):raise ValueError('Expected upstream update permissions missing')
 app=root.find('application');qs=root.find('queries')
 if app is None or qs is None:raise ValueError('Missing app/queries element')
 ps=[p for p in app.findall('provider') if p.get(NS+'authorities')==AUTH or p.get(NS+'name')==CLASS]
 if ps:
  if len(ps)!=1 or any(ps[0].get(NS+k)!=v for k,v in {'name':CLASS,'authorities':AUTH,'exported':'false','grantUriPermissions':'true'}.items()):raise ValueError('Conflicting update provider')
 else:
  if text.count('</application>')!=1:raise ValueError('Unexpected application boundary')
  text=text.replace('</application>',f'    <provider android:name="{CLASS}" android:authorities="{AUTH}" android:exported="false" android:grantUriPermissions="true"/>\n    </application>')
 def supported(q):
  return any(a.get(NS+'name')=='android.intent.action.VIEW' for a in q.findall('action')) and any(d.get(NS+'scheme')=='content' and d.get(NS+'mimeType')==MIME for d in q.findall('data'))
 if not any(supported(q) for q in qs.findall('intent')):
  if text.count('</queries>')!=1:raise ValueError('Unexpected queries boundary')
  text=text.replace('</queries>',f'    <intent><action android:name="android.intent.action.VIEW"/><data android:scheme="content" android:mimeType="{MIME}"/></intent>\n    </queries>')
 return text
