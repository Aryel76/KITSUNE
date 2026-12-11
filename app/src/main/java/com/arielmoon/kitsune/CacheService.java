package com.arielmoon.kitsune;
import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import java.text.Normalizer;
import java.util.*;
import java.util.concurrent.*;

public class CacheService extends AccessibilityService {
 private static CacheService instance;private static boolean resultPending=false;
 private final Handler handler=new Handler(Looper.getMainLooper());private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private ArrayList<CleanerEngine.App> queue; private CleanerEngine.App target; private int index,verified,skipped; private long saved,deadline; private int stage;private int foreignTicks;private boolean active;private String settingsPackage="com.android.settings";
 static boolean ready(){return instance!=null;}
 static boolean running(){return instance!=null&&instance.active;}
 static boolean consumeResult(){boolean r=resultPending;resultPending=false;return r;}
 static boolean start(ArrayList<CleanerEngine.App> list){if(instance==null||instance.active||list.isEmpty())return false;instance.begin(list);return true;}
 static void cancel(){if(running())instance.finish(false,"Limpieza detenida");}
 @Override protected void onServiceConnected(){super.onServiceConnected();instance=this;}
 @Override public void onAccessibilityEvent(AccessibilityEvent event){}
 @Override public void onInterrupt(){if(active)finish(false,"Limpieza interrumpida");}
 @Override public void onDestroy(){if(active)finish(false,"Permiso de accesibilidad desactivado");instance=null;handler.removeCallbacksAndMessages(null);worker.shutdownNow();super.onDestroy();}
 void begin(ArrayList<CleanerEngine.App> list){queue=new ArrayList<>(list);index=verified=skipped=0;saved=0;active=true;resultPending=false;handler.postDelayed(this::next,400);}
 void next(){if(!active)return;if(index>=queue.size()){finish(true,"Limpieza terminada");return;}target=queue.get(index++);stage=0;foreignTicks=0;deadline=SystemClock.uptimeMillis()+14000;
 try{ApplicationInfo a=getPackageManager().getApplicationInfo(target.pkg,0);if(!CleanerEngine.eligible(this,a)){skip();return;}String name=a.loadLabel(getPackageManager()).toString().trim();if(!name.equals(target.label)){skip();return;}int matches=0;for(ApplicationInfo x:getPackageManager().getInstalledApplications(0))if(norm(x.loadLabel(getPackageManager()).toString()).equals(norm(name)))matches++;if(matches!=1){skip();return;}
 Intent i=new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+target.pkg));ResolveInfo ri=getPackageManager().resolveActivity(i,0);if(ri==null||!settingsPackage.equals(ri.activityInfo.packageName)||(ri.activityInfo.applicationInfo.flags&ApplicationInfo.FLAG_SYSTEM)==0){skip();return;}i.setPackage(settingsPackage);i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);startActivity(i);handler.postDelayed(this::step,1100);}catch(Exception e){skip();}}
 static String norm(CharSequence s){if(s==null)return "";return Normalizer.normalize(s.toString(),Normalizer.Form.NFD).replaceAll("\\p{M}","").trim().toLowerCase(Locale.ROOT);}
 private List<AccessibilityNodeInfo> nodes(AccessibilityNodeInfo root){ArrayList<AccessibilityNodeInfo> list=new ArrayList<>();if(root==null)return list;ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(root);while(!q.isEmpty()&&list.size()<800){AccessibilityNodeInfo n=q.remove();list.add(n);for(int i=0;i<n.getChildCount();i++){AccessibilityNodeInfo child=n.getChild(i);if(child!=null)q.add(child);}}return list;}
 boolean textIs(AccessibilityNodeInfo n,String... labels){String t=norm(n.getText());for(String l:labels)if(t.equals(norm(l)))return true;return false;}
 boolean hasLabel(List<AccessibilityNodeInfo> nodes){for(AccessibilityNodeInfo n:nodes)if(n.isVisibleToUser()&&textIs(n,target.label))return true;return false;}
 AccessibilityNodeInfo uniqueCache(List<AccessibilityNodeInfo> nodes){AccessibilityNodeInfo match=null;for(AccessibilityNodeInfo n:nodes){if(!n.isVisibleToUser()||!n.isEnabled()||!n.isClickable()||!textIs(n,"Clear cache","Borrar caché","Eliminar caché","Limpiar caché"))continue;String clazz=String.valueOf(n.getClassName());String id=n.getViewIdResourceName();if(!clazz.endsWith("Button")&&(id==null||!(id.endsWith(":id/button2")||id.endsWith(":id/clear_cache_button"))))continue;if(match!=null)return null;match=n;}return match;}
 AccessibilityNodeInfo storage(List<AccessibilityNodeInfo> nodes){AccessibilityNodeInfo match=null;for(AccessibilityNodeInfo n:nodes){if(!n.isVisibleToUser()||!textIs(n,"Storage & cache","Storage and cache","Storage","Almacenamiento y caché","Almacenamiento"))continue;AccessibilityNodeInfo a=n;for(int j=0;j<4&&a!=null;j++,a=a.getParent()){if(a.isClickable()&&a.isEnabled()&&a.isVisibleToUser()){if(match!=null&&!match.equals(a))return null;match=a;break;}}}return match;}
 void step(){if(!active||target==null)return;if(SystemClock.uptimeMillis()>deadline){skip();return;}AccessibilityNodeInfo r=getRootInActiveWindow();if(r==null||!settingsPackage.contentEquals(r.getPackageName()==null?"":r.getPackageName())){if(++foreignTicks>=4){finish(false,"Limpieza interrumpida al salir de Ajustes");return;}handler.postDelayed(this::step,350);return;}foreignTicks=0;List<AccessibilityNodeInfo> nodes=nodes(r);if(!hasLabel(nodes)){handler.postDelayed(this::step,350);return;}
 AccessibilityNodeInfo cache=uniqueCache(nodes);if(cache!=null){if(cache.performAction(AccessibilityNodeInfo.ACTION_CLICK)){final CleanerEngine.App a=target;handler.postDelayed(()->verify(a,0),1000);return;}skip();return;}
 if(stage==0){AccessibilityNodeInfo st=storage(nodes);if(st!=null&&st.performAction(AccessibilityNodeInfo.ACTION_CLICK)){stage=1;handler.postDelayed(this::step,600);return;}}
 handler.postDelayed(this::step,350);}
 void verify(CleanerEngine.App a,int retries){if(!active||target!=a)return;AccessibilityNodeInfo root=getRootInActiveWindow();if(root==null||!settingsPackage.contentEquals(root.getPackageName()==null?"":root.getPackageName())){finish(false,"Limpieza interrumpida al salir de Ajustes");return;}worker.execute(()->{long after=CleanerEngine.cache(this,a.pkg);handler.post(()->{if(!active||target!=a)return;if(after>=0&&after<a.cache){saved+=a.cache-after;verified++;handler.postDelayed(this::next,250);}else if(retries<4){handler.postDelayed(()->verify(a,retries+1),700);}else skip();});});}
 void skip(){if(!active)return;skipped++;handler.postDelayed(this::next,250);}
 void finish(boolean returnToApp,String title){if(!active)return;active=false;handler.removeCallbacksAndMessages(null);int remaining=queue==null?0:Math.max(0,queue.size()-verified-skipped);String report=title+" · "+CleanerEngine.format(saved)+" de caché reducida · "+verified+" verificadas · "+(skipped+remaining)+" sin verificar";getSharedPreferences("results",0).edit().putString("last",report).apply();resultPending=true;target=null;queue=null;if(returnToApp){try{Intent i=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);startActivity(i);}catch(Exception ignored){}}}
}
