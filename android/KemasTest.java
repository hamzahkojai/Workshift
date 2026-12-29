package my.workshift.app;
import com.sun.net.httpserver.HttpServer;
import java.io.*; import java.net.*; import java.nio.file.*; import java.security.*; import java.util.*;
public class KemasTest{
 static Map<String,byte[]> w=new HashMap<>();
 static void ok(boolean b,String m){if(!b)throw new AssertionError(m);System.out.println("ok "+m);}
 static byte[] tanda(PrivateKey k,String isi)throws Exception{Signature s=Signature.getInstance("SHA256withRSA");s.initSign(k);s.update(isi.getBytes("UTF-8"));return(Base64.getEncoder().encodeToString(s.sign())+"\n"+isi).getBytes("UTF-8");}
 static void keluar(PrivateKey k,int n,String html)throws Exception{w.put("/app-"+n+".html",html.getBytes("UTF-8"));w.put("/versi.txt",tanda(k,n+" "+Kemas.sha256(html.getBytes("UTF-8"))+"\n{\"n\":"+n+"}\n"));}
 static boolean gagal(Kemas k,boolean p){try{if(p)k.pasang();else k.semak();return false;}catch(IOException e){return true;}}
 static String isi(Kemas k)throws Exception{File f=k.halaman();return f==null?null:new String(Files.readAllBytes(f.toPath()),"UTF-8");}
 public static void main(String[] a)throws Exception{
  KeyPairGenerator g=KeyPairGenerator.getInstance("RSA");g.initialize(3072);KeyPair kp=g.generateKeyPair(),jahat=g.generateKeyPair();
  HttpServer s=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);s.createContext("/",x->{byte[] b=w.get(x.getRequestURI().getPath());x.sendResponseHeaders(b==null?404:200,b==null?-1:b.length);if(b!=null)x.getResponseBody().write(b);x.close();});s.start();
  String u="http://127.0.0.1:"+s.getAddress().getPort()+"/";File d=Files.createTempDirectory("k").toFile();Kemas k=new Kemas(d,u,kp.getPublic(),17);
  ok(gagal(k,false),"tiada fail");ok(isi(k)==null,"halaman APK");
  keluar(kp.getPrivate(),18,"v18");ok(k.semak().contains("\"n\":18"),"semak");k.pasang();ok("v18".equals(isi(k)),"pasang 18");k.siap();
  keluar(jahat.getPrivate(),19,"jahat");ok(gagal(k,false),"kunci lain ditolak");ok(gagal(k,true),"pasang kunci lain ditolak");ok("v18".equals(isi(k)),"18 kekal");k.siap();
  keluar(kp.getPrivate(),19,"v19");k.semak();w.put("/app-19.html","diubah".getBytes());ok(gagal(k,true),"halaman diubah ditolak");ok("v18".equals(isi(k)),"18 kekal lagi");k.siap();
  w.put("/app-19.html","v19".getBytes());k.pasang();k=new Kemas(d,u,kp.getPublic(),17);ok("v19".equals(isi(k)),"19 selepas buka semula");ok(!new File(d,"halaman-18.html").exists(),"18 dibuang");
  ok("v19".equals(isi(k)),"cuba kedua");ok(isi(k)==null,"dua kali gagal, balik ke APK");
  k.semak();k.pasang();ok("v19".equals(isi(k)),"boleh pasang semula");k.siap();ok(isi(new Kemas(d,u,kp.getPublic(),20))==null,"APK lebih baru menang");
  ok(new String(Kemas.baca(k.pasukan(new ByteArrayInputStream("n".getBytes())))).equals("n")&&new String(Kemas.baca(k.pasukan(null))).equals("n"),"nama disimpan");
  byte[] ap="apk".getBytes();w.put("/app-19.apk",ap);w.put("/versi.txt",tanda(kp.getPrivate(),"19 "+Kemas.sha256("v19".getBytes())+" "+Kemas.sha256(ap)+"\n{}\n"));Kemas z=new Kemas(d,u,kp.getPublic(),17);z.semak();ok(Arrays.equals(z.apk(),ap),"apk");ok(Arrays.equals(z.apk(),ap),"apk semak semula");
  w.put("/app-19.apk","diubah".getBytes());boolean t=false;try{z.apk();}catch(IOException e){t=true;}ok(t,"apk diubah ditolak");keluar(kp.getPrivate(),20,"v20");w.put("/app-20.apk",ap);t=false;try{z.apk();}catch(IOException e){t=true;}ok(t,"apk tanpa cap ditolak");
  s.stop(0);System.out.println("OK");}}
