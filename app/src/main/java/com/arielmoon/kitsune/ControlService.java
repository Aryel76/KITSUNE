package com.arielmoon.kitsune;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
public class ControlService extends IControl.Stub {
 private final int appUid;
 public ControlService(){appUid=-1;}
 public ControlService(android.content.Context context){int uid=-1;try{uid=context.getApplicationInfo().uid;}catch(Exception ignored){}appUid=uid;}
 @Override public String execute(String action,String pkg,int user){
  if(appUid<10000||android.os.Binder.getCallingUid()!=appUid||user!=appUid/100000)return "ERROR: cliente no autorizado";
  if(pkg==null||!pkg.matches("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")||pkg.equals("com.arielmoon.kitsune")||pkg.equals("moe.shizuku.privileged.api")||user<0||user>9999)return "ERROR: paquete protegido o inválido";
  if(android.os.Process.myUid()!=2000)return "ERROR: este servicio solo admite el modo ADB de Shizuku";
  String u=Integer.toString(user);String[] cmd;
  switch(action){case "stop":cmd=new String[]{"am","force-stop","--user",u,pkg};break;case "disable":cmd=new String[]{"pm","disable-user","--user",u,pkg};break;case "enable":cmd=new String[]{"pm","enable","--user",u,pkg};break;case "remove":return "ERROR: use desactivar";case "cache":if(android.os.Build.VERSION.SDK_INT<33||!query("pm","help").contains("--cache-only"))return "ERROR: borrado exclusivo de caché no confirmado";cmd=new String[]{"pm","clear","--user",u,"--cache-only",pkg};break;default:return "ERROR: operación no permitida";}
  if(!permittedPackage(pkg,u))return "ERROR: paquete protegido o no verificable";
  try{Process p=new ProcessBuilder(cmd).redirectErrorStream(true).start();ByteArrayOutputStream buffer=new ByteArrayOutputStream();Thread reader=new Thread(()->{try(InputStream in=p.getInputStream()){byte[] b=new byte[1024];int n;while((n=in.read(b))!=-1){if(buffer.size()<16000)buffer.write(b,0,n);}}catch(Exception ignored){}});reader.start();if(!p.waitFor(25,TimeUnit.SECONDS)){p.destroyForcibly();return "ERROR: Android no respondió a tiempo";}reader.join(1000);String out=buffer.toString("UTF-8").trim();boolean ok=p.exitValue()==0&&!out.toLowerCase(Locale.ROOT).contains("error")&&!out.toLowerCase(Locale.ROOT).contains("failure")&&!out.toLowerCase(Locale.ROOT).contains("unknown option");if(action.equals("cache")&&!out.contains("Success"))ok=false;return ok?"OK: "+(out.isEmpty()?"Android confirmó la operación.":out):"ERROR: "+(out.isEmpty()?"Operación no admitida por este Android.":out);}catch(Exception e){return "ERROR: "+e.getClass().getSimpleName();}
 }

 private String query(String... cmd){try{Process p=new ProcessBuilder(cmd).redirectErrorStream(true).start();ByteArrayOutputStream b=new ByteArrayOutputStream();Thread r=new Thread(()->{try(InputStream in=p.getInputStream()){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(b.size()<2000000)b.write(buf,0,n);}}catch(Exception ignored){}});r.start();if(!p.waitFor(8,TimeUnit.SECONDS)){p.destroyForcibly();return "";}r.join(1000);return p.exitValue()==0?b.toString("UTF-8"):"";}catch(Exception e){return "";}}
 private boolean permittedPackage(String pkg,String user){if(Arrays.asList("com.facebook.appmanager","com.facebook.services","com.facebook.system","com.netflix.partner.activation","com.microsoft.skydrive","com.booking","com.linkedin.android").contains(pkg))return true;for(String line:query("pm","list","packages","-3","--user",user).split("\\r?\\n"))if(line.trim().equals("package:"+pkg))return true;return false;}
}
