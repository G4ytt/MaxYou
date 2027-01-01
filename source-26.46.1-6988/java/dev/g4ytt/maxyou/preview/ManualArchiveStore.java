package dev.g4ytt.maxyou.preview;
import android.content.*;import android.security.keystore.*;import java.io.*;import java.security.KeyStore;import javax.crypto.*;
final class ManualArchiveStore {
 private static LocalArchive archive; private static final String KEY="manual_archive_enabled",ALIAS="maxyou.manual.archive.v1";
 private static SharedPreferences prefs(Context c){return c.getSharedPreferences("maxyou.local",Context.MODE_PRIVATE);}
 static synchronized LocalArchive open(Context c)throws Exception{if(archive==null){Context a=c.getApplicationContext();KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);if(!ks.containsAlias(ALIAS)){KeyGenerator kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");kg.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());kg.generateKey();}
  archive=new LocalArchive(new File(a.getNoBackupFilesDir(),"manual-archive"),(SecretKey)ks.getKey(ALIAS,null),prefs(a).getBoolean(KEY,false));}return archive;}
 static synchronized void enable(Context c)throws Exception{LocalArchive a=open(c);a.setEnabled(true);if(!prefs(c).edit().putBoolean(KEY,true).commit()){a.setEnabled(false);throw new IOException("Cannot save consent setting");}}
 static synchronized void disable(Context c)throws Exception{LocalArchive a=open(c);if(!prefs(c).edit().putBoolean(KEY,false).commit())throw new IOException("Cannot save disabled setting");try{a.setEnabled(false);}catch(Exception e){archive=null;throw e;}}
}
