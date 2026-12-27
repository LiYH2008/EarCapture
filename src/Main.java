package local.ear.capture;
import android.app.*;
import android.content.*;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import android.widget.*;
import static android.media.AudioManager.*;

public class Main extends Activity {
 static volatile Relay live;
 static volatile String state="尚未开始";
 static final String RECORD="android.permission.RECORD_AUDIO";
 static boolean muted(AudioManager a){return a.getStreamVolume(STREAM_MUSIC)==0 && !a.isVolumeFixed();}
 AudioManager am;
 LinearLayout box;
 TextView info;
 Button start,enable,stop;
 Handler h=new Handler(Looper.getMainLooper());
 int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 TextView line(String s,int size){
   TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(0xff143448);
   v.setPadding(0,dp(7),0,dp(9));box.addView(v);return v;
 }
 Button button(String s,Runnable r){
   Button b=new Button(this);b.setText(s);b.setTextSize(16);b.setAllCaps(false);
   b.setOnClickListener(v->r.run());box.addView(b,-1,dp(56));return b;
 }
 protected void onCreate(Bundle b){
   super.onCreate(b);am=getSystemService(AudioManager.class);
   ScrollView sc=new ScrollView(this);box=new LinearLayout(this);box.setOrientation(1);
   box.setPadding(dp(22),dp(50),dp(22),dp(48));sc.addView(box);setContentView(sc);
   line("听筒内录",29);
   line("无法保证零外放。先暂停播放，将媒体音量调至 0。请用不敏感的内容测试，勿贴耳试音。",16).setTextColor(0xff963613);
   info=line("",17);info.setMinHeight(dp(110));
   start=button("1   授权并检测（不回放）",this::begin);
   enable=button("2   启用听筒回放",()->{
     Relay r=live;
     if(r!=null)new AlertDialog.Builder(this).setTitle("仍有外放风险").setMessage("切换设备或系统改道时可能短暂外放。原应用、铃声和闹钟不受本应用控制。请勿提高媒体音量。").setPositiveButton("确认试播",(d,w)->{if(live==r && r.ready && r.signal && muted(am))r.play=true;}).setNegativeButton("取消",null).show();
   });
   stop=button("停止内录和回放",()->{Relay r=live;if(r!=null)r.halt("已停止，媒体音量保持原状");});
   line("检测时切到目标应用播放，再回来查看信号。持续无信号可能表示系统静音也使内录静音，或对方禁止捕获。此时请停止。",15);
   line("系统会申请录音和屏幕共享权限。仅处理允许捕获的内部音频，不使用麦克风、不录屏、不存盘、不联网。",14);
 }
 void begin(){
   if(live!=null)return;
   if(!muted(am)){state="请先把媒体音量调到 0";return;}
   if(checkSelfPermission(RECORD)!=0){
     requestPermissions(Build.VERSION.SDK_INT>=33?new String[]{RECORD,"android.permission.POST_NOTIFICATIONS"}:new String[]{RECORD},4);return;
   }
   startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(),8);
 }
 public void onRequestPermissionsResult(int req,String[] names,int[] results){
   if(req==4 && checkSelfPermission(RECORD)==0)begin();else state="未获得录音权限";
 }
 protected void onActivityResult(int req,int code,Intent data){
   if(req!=8 || code!=RESULT_OK || data==null){state="共享授权已取消";return;}
   if(!muted(am)){state="媒体音量已改变，取消启动";return;}
   try{startForegroundService(new Intent(this,Relay.class).putExtra("token",data));}
   catch(Exception e){state="无法启动 "+e.getClass().getSimpleName();}
 }
 Runnable ui=new Runnable(){public void run(){
   Relay r=live;
   info.setText("媒体音量   "+am.getStreamVolume(STREAM_MUSIC)+"\n"+state+
    (r!=null && r.ready?"\n内录信号   "+(r.signal?"已检测到":"暂无")+(r.play?"  ·  正在回放":"  ·  未回放"):""));
   start.setEnabled(r==null);stop.setEnabled(r!=null);
   enable.setEnabled(r!=null && r.ready && r.signal && !r.play && muted(am));
   h.postDelayed(this,250);
 }};
 protected void onResume(){super.onResume();ui.run();}
 protected void onPause(){h.removeCallbacks(ui);super.onPause();}

 public static class Relay extends Service {
   volatile boolean done,ready,signal,play;
   volatile AudioTrack track;
   MediaProjection projection;
   AudioManager audio;
   AudioDeviceInfo ear;
   boolean ownsMode;
   Handler main=new Handler(Looper.getMainLooper());
   public IBinder onBind(Intent i){return null;}
   public int onStartCommand(Intent i,int flags,int id){
     if(i==null || "stop".equals(i.getAction())){halt("已停止");stopSelf();return START_NOT_STICKY;}
     if(live!=null)return START_NOT_STICKY;
     live=this;state="正在检查听筒…";
     try{
       audio=getSystemService(AudioManager.class);
       NotificationManager nm=getSystemService(NotificationManager.class);
       nm.createNotificationChannel(new NotificationChannel("capture","音频捕获",NotificationManager.IMPORTANCE_LOW));
       startForeground(3,new Notification.Builder(this,"capture").setSmallIcon(android.R.drawable.ic_lock_silent_mode)
        .setContentTitle("听筒内录运行中").setContentText("保持媒体音量为 0").setOngoing(true)
        .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE))
        .addAction(0,"停止",PendingIntent.getService(this,0,new Intent(this,Relay.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)).build());
       Intent data=i.getParcelableExtra("token");
       projection=getSystemService(MediaProjectionManager.class).getMediaProjection(RESULT_OK,data);
       projection.registerCallback(new MediaProjection.Callback(){public void onStop(){halt("共享已结束");}},main);
       if(!muted(audio)||audio.getMode()!=MODE_NORMAL)throw new IllegalStateException("请关闭通话和其他路由工具，并将媒体音量调到 0");
       for(AudioDeviceInfo d:audio.getAvailableCommunicationDevices())if(d.getType()==AudioDeviceInfo.TYPE_BUILTIN_EARPIECE){ear=d;break;}
       if(ear==null)throw new IllegalStateException("未找到听筒");
       audio.setMode(MODE_IN_COMMUNICATION);ownsMode=true;
       if(!audio.setCommunicationDevice(ear))throw new IllegalStateException("系统拒绝听筒路由");
       new Thread(this::loop,"AudioRelay").start();
     }catch(Exception e){halt("启动失败 "+e.getMessage());cleanup();}
     return START_NOT_STICKY;
   }
   boolean matches(AudioDeviceInfo d){return d!=null && d.getType()==1 && d.getId()==ear.getId();}
   boolean safe(){return !done && muted(audio) && audio.getMode()==MODE_IN_COMMUNICATION &&
     matches(audio.getCommunicationDevice()) && matches(track.getRoutedDevice());}
   synchronized void halt(String reason){
     if(done)return;
     done=true;ready=false;play=false;state=reason;
     AudioTrack t=track;
     if(t!=null)try{t.setVolume(0);t.pause();t.flush();}catch(Exception ignored){}
   }
   void cleanup(){
     if(ownsMode){
       try{audio.clearCommunicationDevice();}catch(Exception ignored){}
       try{audio.setMode(MODE_NORMAL);}catch(Exception ignored){}
       ownsMode=false;
     }
     if(projection!=null){try{projection.stop();}catch(Exception ignored){}projection=null;}
     if(live==this)live=null;
     stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
   }
   public void onDestroy(){halt("服务结束");super.onDestroy();}
   void loop(){
     AudioRecord rec=null;
     try{
       android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO);
       final int rate=48000,pcm=AudioFormat.ENCODING_PCM_16BIT,in=AudioFormat.CHANNEL_IN_STEREO,out=AudioFormat.CHANNEL_OUT_MONO;
       AudioPlaybackCaptureConfiguration cfg=new AudioPlaybackCaptureConfiguration.Builder(projection)
         .addMatchingUsage(AudioAttributes.USAGE_MEDIA).addMatchingUsage(AudioAttributes.USAGE_GAME)
         .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN).excludeUid(android.os.Process.myUid()).build();
       rec=new AudioRecord.Builder().setAudioPlaybackCaptureConfig(cfg)
         .setAudioFormat(new AudioFormat.Builder().setEncoding(pcm).setSampleRate(rate).setChannelMask(in).build())
         .setBufferSizeInBytes(Math.max(19200,2*AudioRecord.getMinBufferSize(rate,in,pcm))).build();
       track=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder()
         .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
         .setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_NONE).build())
         .setAudioFormat(new AudioFormat.Builder().setEncoding(pcm).setSampleRate(rate).setChannelMask(out).build())
         .setBufferSizeInBytes(Math.max(3840,AudioTrack.getMinBufferSize(rate,out,pcm))).build();
       if(done)return;
       if(!track.setPreferredDevice(ear))throw new IllegalStateException("无法指定听筒");
       track.addOnRoutingChangedListener((AudioRouting.OnRoutingChangedListener)r->{
         if(ready && !done && !matches(r.getRoutedDevice()))halt("回放设备改变，已停止");
       },main);
       short[] stereo=new short[960],mono=new short[480];
       track.setVolume(0.12f);
       track.play();
       int stable=0;
       for(int j=0;j<220 && !done && stable<20;j++){
         track.write(mono,0,480,AudioTrack.WRITE_NON_BLOCKING);
         SystemClock.sleep(10);
         stable=safe()?stable+1:0;
       }
       if(done)return;
       if(!safe() || stable<20)throw new IllegalStateException("无法确认听筒输出，已拒绝回放");
       rec.startRecording();
       if(rec.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IllegalStateException("无法开始内录");
       ready=true;state="听筒路由已确认，请播放测试内容";
       long last=0,readAt=SystemClock.elapsedRealtime();
       while(!done){
         if(!safe()){halt("媒体音量、通话模式或路由改变，已停止");break;}
         int n=rec.read(stereo,0,stereo.length,AudioRecord.READ_NON_BLOCKING);
         long now=SystemClock.elapsedRealtime();
         if(n<0)throw new IllegalStateException("内录错误 "+n);
         if(n==0){
           if(now-readAt>3000)throw new IllegalStateException("内录无数据");
           SystemClock.sleep(3);continue;
         }
         readAt=now;
         boolean send=play;
         for(int j=0;j<n/2;j++){
           int mix=(stereo[2*j]+stereo[2*j+1])/2;
           if(Math.abs(mix)>8)last=now;
           mono[j]=send?(short)mix:0;
         }
         signal=last>0 && now-last<15000;
         if(!safe()){halt("输出条件改变，已停止");break;}
         if(track.write(mono,0,n/2,AudioTrack.WRITE_NON_BLOCKING)<0)throw new IllegalStateException("听筒输出失败");
       }
     }catch(Exception e){halt("已停止  "+e.getClass().getSimpleName()+" "+e.getMessage());}
     finally{
       halt("已停止");
       if(track!=null){track.release();track=null;}
       if(rec!=null)rec.release();
       main.post(this::cleanup);
     }
   }
 }
}
