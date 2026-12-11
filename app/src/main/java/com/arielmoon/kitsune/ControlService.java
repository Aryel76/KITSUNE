package com.arielmoon.kitsune;
import java.io.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
public class ControlService extends IControl.Stub {
 public ControlService(){}
 @Override public String execute(String action,String pkg,int user){
  if(pkg==null||!pkg.matches("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")||pkg.equals("com.arielmoon.kitsune")||pkg.equals("moe.shizuku.privileged.api")||user<0||user>9999)return "ERROR: paquete protegido o inválido";
  if(android.os.Process.myUid()!=2000)return "ERROR: este servicio solo admite el modo ADB de Shizuku";
  String u=Integer.toString(user);String[] cmd;
  switch(action){case "stop":cmd=new String[]{"am","force-stop","--user",u,pkg};break;case "disable":cmd=new String[]{"pm","disable-user","--user",u,pkg};break;case "enable":cmd=new String[]{"pm","enable","--user",u,pkg};break;case "remove":if(!Arrays.asList("com.facebook.appmanager","com.facebook.services","com.facebook.system","com.netflix.partner.activation","com.microsoft.skydrive","com.booking","com.linkedin.android").contains(pkg))return "ERROR: paquete de sistema protegido";cmd=new String[]{"pm","uninstall","--user",u,pkg};break;case "cache":cmd=new String[]{"pm","clear","--user",u,"--cache-only",pkg};break;default:return "ERROR: operación no permitida";}
  try{Process p=new ProcessBuilder(cmd).redirectErrorStream(true).start();ByteArrayOutputStream buffer=new ByteArrayOutputStream();Thread reader=new Thread(()->{try(InputStream in=p.getInputStream()){byte[] b=new byte[1024];int n;while((n=in.read(b))!=-1){if(buffer.size()<16000)buffer.write(b,0,n);}}catch(Exception ignored){}});reader.start();if(!p.waitFor(25,TimeUnit.SECONDS)){p.destroyForcibly();return "ERROR: Android no respondió a tiempo";}reader.join(1000);String out=buffer.toString("UTF-8").trim();boolean ok=p.exitValue()==0&&!out.toLowerCase(Locale.ROOT).contains("error")&&!out.toLowerCase(Locale.ROOT).contains("failure")&&!out.toLowerCase(Locale.ROOT).contains("unknown option");if(action.equals("cache")&&!out.contains("Success"))ok=false;return ok?"OK: "+(out.isEmpty()?"Android confirmó la operación.":out):"ERROR: "+(out.isEmpty()?"Operación no admitida por este Android.":out);}catch(Exception e){return "ERROR: "+e.getClass().getSimpleName();}
 }
}
