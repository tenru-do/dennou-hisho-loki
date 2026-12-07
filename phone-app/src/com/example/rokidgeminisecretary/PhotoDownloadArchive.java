package com.example.rokidgeminisecretary;
import org.json.*;import java.io.*;import java.net.Socket;import java.nio.charset.StandardCharsets;import java.util.*;import java.util.zip.*;
/** Original JPEGs in one streamed download; never writes a plaintext archive on the phone. */
final class PhotoDownloadArchive {
 static final int LIMIT=500;static final long MAX_BYTES=512L*1024*1024;
 static final class Prepared {final List<File> files;final String snapshot;final long estimatedBytes;Prepared(List<File> files)throws Exception{this.files=Collections.unmodifiableList(files);StringBuilder identity=new StringBuilder("format3:"+TimeZone.getDefault().getID());long bytes=0;for(File f:files){identity.append(":").append(f.getName()).append(":").append(f.length()).append(":").append(f.lastModified());bytes+=f.length()+4096;}snapshot=sha(identity.toString().getBytes(StandardCharsets.UTF_8));estimatedBytes=bytes;}}
 static String sha(byte[] bytes)throws Exception{byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest(bytes);StringBuilder out=new StringBuilder();for(byte b:hash)out.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return out.toString();}
 static JSONObject plan(Prepared p)throws Exception{return new JSONObject().put("snapshot",p.snapshot).put("photos",p.files.size()).put("entries",p.files.size()+3).put("estimatedBytes",p.estimatedBytes);}
 static final String VERIFY="import hashlib,json,pathlib,sys\nroot=pathlib.Path(__file__).resolve().parent\nm=json.loads((root/'manifest.json').read_text(encoding='utf-8'))\nbad=[]\nfor f in m['files']:\n p=root/f['name']\n if p.parent!=root or not p.is_file() or p.stat().st_size!=f['bytes'] or hashlib.sha256(p.read_bytes()).hexdigest()!=f['sha256']:bad.append(f['name'])\nprint(('FAILED: '+', '.join(bad)) if bad else str(len(m['files']))+' photos verified')\nsys.exit(1 if bad else 0)\n";
 static void extra(ZipOutputStream zip,String name,byte[] data,long time)throws Exception{ZipEntry e=new ZipEntry(name);e.setTime(time);zip.putNextEntry(e);zip.write(data);zip.closeEntry();}
 static void validateSize(long bytes,int count)throws IOException{if(count<1||count>LIMIT)throw new IOException("写真は1〜500枚で選択してください");if(bytes>MAX_BYTES||bytes<0)throw new IOException("選択した写真の合計が512MBを超えます。枚数を減らして保存してください");}
 static Prepared prepare(File root,JSONArray ids)throws Exception{
  validateSize(0,ids.length());ArrayList<File> files=new ArrayList<>();HashSet<String> seen=new HashSet<>();long bytes=0;
  for(int i=0;i<ids.length();i++){String id=ids.getString(i);if(!id.matches("[0-9]{13}-[a-f0-9-]{36}")||!seen.add(id))throw new IOException("写真の選択を確認してください");File file=new File(root,id+".gcm");if(!file.isFile())throw new FileNotFoundException("写真が見つかりません。一覧を更新して選び直してください");if(file.length()<32||file.length()>8000128)throw new IOException("保存写真を確認できません。一覧を更新してください");bytes+=file.length()+4096;validateSize(bytes,ids.length());files.add(file);}
  return new Prepared(files);
 }
 static void writeZip(Prepared prepared,OutputStream out)throws Exception{
  ZipOutputStream zip=new ZipOutputStream(out);zip.setLevel(Deflater.NO_COMPRESSION);
  try{JSONArray manifest=new JSONArray();long archiveTime=Long.parseLong(prepared.files.get(0).getName().substring(0,13));for(File file:prepared.files){if(!file.isFile())throw new FileNotFoundException("選択した写真が削除されました");byte[] original=RecorderPhotoStore.read(file);if(original.length<4||original.length>8000000)throw new IOException("保存写真を確認できません");String id=file.getName().substring(0,file.getName().length()-4);ZipEntry entry=new ZipEntry("Loki-"+id+".jpg");long capturedAt=Long.parseLong(id.substring(0,13));entry.setTime(capturedAt);zip.putNextEntry(entry);zip.write(original);zip.closeEntry();manifest.put(new JSONObject().put("name",entry.getName()).put("bytes",original.length).put("sha256",sha(original)).put("capturedAt",capturedAt));}extra(zip,"manifest.json",new JSONObject().put("photos",prepared.files.size()).put("files",manifest).toString().getBytes(StandardCharsets.UTF_8),archiveTime);extra(zip,"verify_photos.py",VERIFY.getBytes(StandardCharsets.UTF_8),archiveTime);extra(zip,"README.txt","JPEG originals and capture timestamps are preserved. Run: python verify_photos.py\r\nThe verifier reads files only; it does not delete or upload anything.\r\n".getBytes(StandardCharsets.UTF_8),archiveTime);zip.finish();zip.flush();}finally{zip.close();}
 }
 static void respond(Socket socket,Prepared prepared)throws Exception{respond(socket,prepared,0);}
 static void respond(Socket socket,Prepared prepared,long offset)throws Exception{if(offset<0||offset>MAX_BYTES)throw new IOException("再開位置を確認してください");
  BufferedOutputStream out=new BufferedOutputStream(socket.getOutputStream(),65536);
  String headers="HTTP/1.1 200 OK\r\nContent-Type: application/zip\r\nTransfer-Encoding: chunked\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nX-Loki-Photo-Count: "+prepared.files.size()+"\r\nX-Loki-Export-Snapshot: "+prepared.snapshot+"\r\nX-Loki-Resume-Offset: "+offset+"\r\nContent-Disposition: attachment; filename=\"Loki-KEEP-"+prepared.files.size()+"photos.zip\"\r\nConnection: close\r\n\r\n";
  out.write(headers.getBytes(StandardCharsets.US_ASCII));Chunked chunked=new Chunked(out);final long[] position={0};OutputStream resumed=new OutputStream(){public void write(int value)throws IOException{if(position[0]++>=offset)chunked.write(value);}public void write(byte[] b,int at,int length)throws IOException{long skip=Math.min(length,Math.max(0,offset-position[0]));position[0]+=length;if(skip<length)chunked.write(b,at+(int)skip,length-(int)skip);}public void flush()throws IOException{chunked.flush();}public void close()throws IOException{flush();}};writeZip(prepared,resumed);if(position[0]<offset)throw new IOException("再開位置が末尾を超えています");chunked.finish();out.flush();
 }
 static final class Chunked extends OutputStream {
  private final OutputStream out;private final byte[] buffer=new byte[32768];private int count;private boolean finished;
  Chunked(OutputStream out){this.out=out;}
  public void write(int value)throws IOException{if(count==buffer.length)emit();buffer[count++]=(byte)value;}
  public void write(byte[] data,int offset,int length)throws IOException{while(length>0){int n=Math.min(length,buffer.length-count);System.arraycopy(data,offset,buffer,count,n);count+=n;offset+=n;length-=n;if(count==buffer.length)emit();}}
  private void emit()throws IOException{if(count==0)return;out.write((Integer.toHexString(count)+"\r\n").getBytes(StandardCharsets.US_ASCII));out.write(buffer,0,count);out.write('\r');out.write('\n');count=0;}
  public void flush()throws IOException{emit();out.flush();}
  public void close()throws IOException{flush();} // Deliberately no successful HTTP terminator on a failed ZIP.
  void finish()throws IOException{if(finished)return;flush();out.write("0\r\n\r\n".getBytes(StandardCharsets.US_ASCII));finished=true;}
 }
 private PhotoDownloadArchive(){}
}
