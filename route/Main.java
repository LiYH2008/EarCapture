package local.ear.check;
import android.app.*;
import android.content.*;
import android.media.*;
import android.os.*;
import android.widget.*;

public class Main extends Activity {
 static String status="未启用";
 AudioManager am;
 TextView info, result;
 LinearLayout box;
 Handler h=new Handler(Looper.getMainLooper());
 static String label(AudioDeviceInfo d){
   if(d==null)return "未知";
   switch(d.getType()){
     case 1:return "听筒";
     case 2:case 24:return "扬声器";
     default:return "其他设备（类型 "+d.getType()+"）";
   }
 }
 Runnable refresh=new Runnable(){public void run(){
   info.setText(status+"\n当前通信输出  ·  "+label(am.getCommunicationDevice())+
     "\n通信模式  ·  "+(am.getMode()==3?"开启":"未开启"));
   h.postDelayed(this,700);
 }};
 protected void onResume(){super.onResume(); refresh.run();}
 protected void onPause(){h.removeCallbacks(refresh); super.onPause();}
 TextView line(String s,int size){
   TextView v=new TextView(this);v.setText(s);v.setTextSize(size);
   v.setTextColor(0xff183346);v.setPadding(0,20,0,24);box.addView(v);return v;
 }
 void button(String s,Runnable r){
   Button b=new Button(this);b.setText(s);b.setTextSize(17);
   b.setOnClickListener(v->r.run());box.addView(b,-1,-2);
 }
 protected void onCreate(Bundle state){
   super.onCreate(state);am=getSystemService(AudioManager.class);
   ScrollView scroll=new ScrollView(this);
   box=new LinearLayout(this);box.setOrientation(1);
   int p=(int)(24*getResources().getDisplayMetrics().density);
   box.setPadding(p,p*3,p,p*3);scroll.addView(box);setContentView(scroll);
   line("听筒测试",30);
   line("先调低媒体和通话音量，手机远离耳朵。测试音和其他应用仍可能外放。请勿在通话时启用。",16).setTextColor(0xff963c22);
   info=line("",17);
   Intent i=new Intent(this,Route.class);
   prefs=getSharedPreferences("route",0);
   button("Shizuku · 仅切换媒体",()->applyPolicy(1));
   button("Shizuku · 尝试切换多类声音",()->new AlertDialog.Builder(this).setTitle("可能漏听电话和闹钟").setMessage("将尝试切换媒体、铃声、通知、系统音和闹钟。退出后仍可能生效，请在卸载前恢复。").setPositiveButton("继续",(d,w)->applyPolicy(2)).setNegativeButton("取消",null).show());
   detail=line(prefs.getStringSet("ids",new java.util.HashSet<>()).isEmpty()?"授权后再点一次。使用完请恢复。":"有待恢复的音频策略",15);
   button("普通模式 · 请求通信听筒",()->{
     if(Build.VERSION.SDK_INT>=33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)
       requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},1);
     startForegroundService(i);
   });
   button("播放短音并检查媒体输出",this::probe);
   button("停止并恢复默认路由",()->{pending=0;stopService(i);if(!prefs.getStringSet("ids",new java.util.HashSet<>()).isEmpty())applyPolicy(3);else detail.setText("没有待恢复的策略");result.setText("");});
   result=line("",18);
   line("通信输出和媒体输出可能不同。短音只检测本次播放。切到目标应用后请单独确认，系统可能随时恢复外放。",15);
 }
 TextView detail;
 IBinder remote;
 int pending;
 SharedPreferences prefs;
 final ServiceConnection conn=new ServiceConnection(){
   public void onServiceConnected(ComponentName c,IBinder b){remote=b;if(pending!=0)applyPolicy(pending);}
   public void onServiceDisconnected(ComponentName c){remote=null;}
 };
 void applyPolicy(int action){
   pending=0;
   try{
     if(!rikka.shizuku.Shizuku.pingBinder()){detail.setText("请先启动 Shizuku，再重开本应用");return;}
     if(rikka.shizuku.Shizuku.checkSelfPermission()!=0){
       rikka.shizuku.Shizuku.requestPermission(123);detail.setText("授权后请再点一次");return;
     }
     if(remote==null||!remote.isBinderAlive()){
       pending=action;detail.setText("正在连接 Shizuku…");
       rikka.shizuku.Shizuku.bindUserService(new rikka.shizuku.Shizuku.UserServiceArgs(new ComponentName(this,Policy.class)).daemon(false).processNameSuffix("ear").version(1),conn);
       h.postDelayed(()->{if(pending!=0){pending=0;detail.setText("连接超时，请检查 Shizuku");}},8000);return;
     }
     Parcel p=Parcel.obtain(),q=Parcel.obtain();
     try{
       java.util.Set<String> saved=prefs.getStringSet("ids",new java.util.HashSet<>());
       int[] ids=new int[saved.size()];int j=0;for(String s:saved)ids[j++]=Integer.parseInt(s);
       p.writeIntArray(ids);
       if(!remote.transact(action,p,q,0))throw new IllegalStateException("服务不可用");
       q.readException();String msg=q.readString();
       java.util.Set<String> next=new java.util.HashSet<>();
       for(int id:q.createIntArray())next.add(String.valueOf(id));
       prefs.edit().putStringSet("ids",next).commit();
       detail.setText(msg+(next.isEmpty()?"":"\n使用完请点恢复，退出应用不会自动清除。"));
     }finally{p.recycle();q.recycle();}
   }catch(Throwable e){pending=0;detail.setText(e.toString());}
 }
 protected void onDestroy(){pending=0;super.onDestroy();}
 boolean busy;
 void probe(){
   if(busy)return;busy=true;result.setText("正在测试…");
   new Thread(()->{
     AudioTrack t=null;String msg;
     try{
       short[] a=new short[48000];
       for(int n=0;n<a.length;n++)a[n]=(short)(700*Math.sin(n*2*Math.PI*440/48000)*Math.min(1,Math.min(n,47999-n)/1200.0));
       t=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
         .setAudioFormat(new AudioFormat.Builder().setSampleRate(48000).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
         .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(a.length*2).build();
       if(t.write(a,0,a.length)!=a.length)throw new IllegalStateException();
       t.play();SystemClock.sleep(450);msg="本次媒体短音  ·  "+label(t.getRoutedDevice());SystemClock.sleep(570);
     }catch(Exception e){msg="检测失败 "+e.getClass().getSimpleName();}
     finally{if(t!=null)t.release();}
     String text=msg;runOnUiThread(()->{result.setText(text);busy=false;});
   }).start();
 }
 public static class Route extends Service{
   AudioManager am; boolean owned;
   public IBinder onBind(Intent i){return null;}
   public int onStartCommand(Intent i,int flags,int id){
     if("stop".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
     NotificationManager nm=getSystemService(NotificationManager.class);
     nm.createNotificationChannel(new NotificationChannel("test","听筒测试",2));
     startForeground(1,new Notification.Builder(this,"test").setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
       .setContentTitle("听筒测试中").setContentText("媒体仍可能外放")
       .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE))
       .addAction(0,"停止并恢复",PendingIntent.getService(this,1,new Intent(this,Route.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)).build());
     am=getSystemService(AudioManager.class);
     try{
       if(owned)release();
       if(am.getMode()!=0)status="通信设备正被占用";
       else{
         status="未发现可用听筒";
         for(AudioDeviceInfo d:am.getAvailableCommunicationDevices())if(d.getType()==1){
           am.setMode(AudioManager.MODE_IN_COMMUNICATION);owned=true;
           if(am.setCommunicationDevice(d)){status="已提交听筒请求";return START_NOT_STICKY;}
           status="系统拒绝了请求";break;
         }
       }
     }catch(Exception e){status="请求失败 "+e.getClass().getSimpleName();}
     release();stopSelf();return START_NOT_STICKY;
   }
   void release(){
     if(!owned)return;
     try{am.clearCommunicationDevice();}catch(Exception ignored){}
     try{am.setMode(AudioManager.MODE_NORMAL);}catch(Exception ignored){}
     owned=false;
   }
   public void onDestroy(){if(owned){release();status="已停止";}super.onDestroy();}
 }
}

