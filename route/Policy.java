package local.ear.check;
import android.os.*;
import java.util.*;
import java.lang.reflect.*;

public class Policy extends Binder {
 public Policy(){}
 protected synchronized boolean onTransact(int code,Parcel data,Parcel reply,int flags)throws RemoteException{
   if(code==16777115){System.exit(0);return true;}
   if(code<1||code>4)return super.onTransact(code,data,reply,flags);
   long token=Binder.clearCallingIdentity();
   StringBuilder log=new StringBuilder();
   Set<Integer> changed=new LinkedHashSet<>();
   for(int i:data.createIntArray())changed.add(i);
   try{
     Class<?> api=Class.forName("android.media.IAudioService");
     IBinder b=(IBinder)Class.forName("android.os.ServiceManager").getMethod("getService",String.class).invoke(null,"audio");
     Object svc=Class.forName(api.getName()+"$Stub").getMethod("asInterface",IBinder.class).invoke(null,b);
     Class<?> dev=Class.forName("android.media.AudioDeviceAttributes");
     Object ear=dev.getConstructor(int.class,int.class,String.class).newInstance(2,1,"");
     Method get=api.getMethod("getPreferredDevicesForStrategy",int.class);
     Map<Integer,String> ids=new LinkedHashMap<>();
     if(code>=3){for(int id:changed)ids.put(id,"策略 "+id);}
     else{
       Class<?> st=Class.forName("android.media.audiopolicy.AudioProductStrategy");
       List<?> all=(List<?>)st.getMethod("getAudioProductStrategies").invoke(null);
       int[] streams={3,5,2,1,4};String[] names={"媒体","通知","铃声","系统音","闹钟"};
       for(int j=0;j<(code==1?1:5);j++){
         for(Object s:all){
           if(st.getMethod("getAudioAttributesForLegacyStreamType",int.class).invoke(s,streams[j])==null)continue;
           int id=(int)st.getMethod("getId").invoke(s);
           ids.put(id,ids.containsKey(id)?ids.get(id)+"/"+names[j]:names[j]);break;
         }
       }
     }
     if(ids.isEmpty())log.append(code==3?"没有待恢复的策略":"找不到音频策略");
     for(int id:ids.keySet()){
       log.append(ids.get(id)).append("  ");
       List<?> old=(List<?>)get.invoke(svc,id);
       boolean isEar=old.size()==1 && (int)dev.getMethod("getType").invoke(old.get(0))==1;
       if(code==3){
         if(!isEar){changed.remove(id);log.append("当前未指定听筒，跳过\n");continue;}
         int rc=(int)api.getMethod("removePreferredDevicesForStrategy",int.class).invoke(svc,id);
         if(rc==0)changed.remove(id);
         log.append(rc==0?"已恢复":"恢复失败 "+rc);
       }else if(code==4 && old.isEmpty()){int rc=(int)api.getMethod("setPreferredDevicesForStrategy",int.class,List.class).invoke(svc,id,Collections.singletonList(ear));log.append(rc==0?"已补发":"失败");}else if(!old.isEmpty())log.append(isEar?"已有听筒偏好":"已有设备偏好，跳过");
       else{
         int rc=(int)api.getMethod("setPreferredDevicesForStrategy",int.class,List.class).invoke(svc,id,Collections.singletonList(ear));
         if(rc==0)changed.add(id);
         log.append(rc==0?"已提交":"被拒绝 "+rc);
       }
       log.append("\n");
     }
   }catch(Throwable e){if(e.getCause()!=null)e=e.getCause();log.append(e.toString());}
   finally{Binder.restoreCallingIdentity(token);}
   int[] out=new int[changed.size()];int n=0;for(int id:changed)out[n++]=id;
   reply.writeNoException();reply.writeString(log.toString());reply.writeIntArray(out);return true;
 }
}
