package tv.gugelgpt.home;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.database.*;
import android.provider.OpenableColumns;
import android.widget.Toast;
import java.io.*;
import java.util.*;

public final class Share extends ContentProvider {
 static String ext(File f){String s=f.getName();int i=s.lastIndexOf('.');return i<0?"":s.substring(i+1).toLowerCase(Locale.ROOT);}
 static String type(File f){
  String e=ext(f);if("apk".equals(e))return "application/vnd.android.package-archive";
  String t=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(e);return t==null?"application/octet-stream":t;
 }
 static Uri uri(File f){return new Uri.Builder().scheme("content").authority("tv.gugelgpt.home.local").appendPath("item").appendPath(f.getAbsolutePath()).build();}
 static void open(Context a,File f){
  try{a.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri(f),type(f)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}
  catch(Exception e){Toast.makeText(a,"Не найдено приложение для открытия файла",Toast.LENGTH_LONG).show();}
 }
 File file(Uri u){
  if(u.getPathSegments().size()!=2||!"item".equals(u.getPathSegments().get(0)))throw new SecurityException();
  try{
   File f=new File(u.getLastPathSegment()).getCanonicalFile();
   if(f.equals(new File(getContext().getCacheDir(),"update.apk").getCanonicalFile()))return f;
   if(f.getParentFile().equals(getContext().getCacheDir().getCanonicalFile())&&f.getName().matches("wifi-[a-f0-9]{64}[.]apk"))return f;
   if(f.getPath().startsWith("/storage/")&&f.isFile())return f;
  }catch(IOException ignored){}
  throw new SecurityException();
 }
 public boolean onCreate(){return true;}
 public String getType(Uri u){return type(new File(u.getLastPathSegment()));}
 public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
  if(!"r".equals(mode))throw new SecurityException();return ParcelFileDescriptor.open(file(u),ParcelFileDescriptor.MODE_READ_ONLY);
 }
 public Cursor query(Uri u,String[] cols,String sel,String[] args,String order){
  File f=file(u);if(cols==null)cols=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
  MatrixCursor c=new MatrixCursor(cols);MatrixCursor.RowBuilder row=c.newRow();
  for(String col:cols)row.add(OpenableColumns.SIZE.equals(col)?Long.valueOf(f.length()):OpenableColumns.DISPLAY_NAME.equals(col)?f.getName():null);return c;
 }
 public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
 public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
 public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}
