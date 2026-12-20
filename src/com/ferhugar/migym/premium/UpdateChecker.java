package com.ferhugar.migym.premium;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.Build;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

final class UpdateChecker {
    // Configured during deployment. All requests are restricted to the dedicated update feed.
    static final String BASE="https://raw.githubusercontent.com/ferhugar/mi-gym-premium/main/updates/";
    static final String CHANNEL="gym_updates";
    static final int JOB_ID=211;
    static final class Release {
        final int code; final String version,notes,url,sha256;
        Release(int c,String v,String n,String u,String h){code=c;version=v;notes=n;url=u;sha256=h;}
    }
    static int installedVersion(Context c){
        try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionCode;}catch(Exception e){return 3;}
    }
    static String installedVersionName(Context c){
        try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName;}catch(Exception e){return "No disponible";}
    }
    static Release fetch(Context context) throws Exception {
        HttpURLConnection conn=(HttpURLConnection)new URL(BASE+"version.json?check="+System.currentTimeMillis()).openConnection();
        conn.setConnectTimeout(6000);conn.setReadTimeout(6000);conn.setUseCaches(false);
        conn.setRequestProperty("Cache-Control","no-cache");conn.setRequestProperty("Pragma","no-cache");
        conn.setInstanceFollowRedirects(false);conn.setRequestProperty("Accept","application/json");
        try{
            if(conn.getResponseCode()!=200)throw new IOException("Feed unavailable");
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            try(InputStream in=conn.getInputStream()){
                byte[] buf=new byte[2048];int n;
                while((n=in.read(buf))!=-1){if(data.size()+n>32768)throw new IOException("Feed too large");data.write(buf,0,n);}
            }
            JSONObject j=new JSONObject(data.toString(StandardCharsets.UTF_8.name()));
            int code=j.getInt("versionCode");String v=j.getString("versionName");
            if(code<=0||!v.matches("[0-9]+(\\.[0-9]+){1,2}"))throw new IOException("Invalid version");
            String notes=j.optString("notes","Nueva versión disponible.");
            if(notes.length()>4000)notes=notes.substring(0,4000);
            String hash=j.optString("sha256","").trim().toLowerCase(java.util.Locale.ROOT);
            if(!hash.isEmpty()&&!hash.matches("[0-9a-f]{64}"))throw new IOException("Invalid update checksum");
            return new Release(code,v,notes,BASE+"Mi-Gym-Premium-Android-"+v+".apk",hash);
        }finally{conn.disconnect();}
    }
    static boolean schedule(Context c){
        try {
            NotificationManager manager=c.getSystemService(NotificationManager.class);
            if(manager!=null)manager.createNotificationChannel(new NotificationChannel(CHANNEL,"Actualizaciones de Mi Gym",NotificationManager.IMPORTANCE_DEFAULT));
            JobScheduler scheduler=c.getSystemService(JobScheduler.class);
            if(scheduler==null)return false;
            if(scheduler.getPendingJob(JOB_ID)!=null)return true;
            JobInfo job=new JobInfo.Builder(JOB_ID,new ComponentName(c,UpdateJobService.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setPeriodic(6*60*60*1000L).build();
            return scheduler.schedule(job)==JobScheduler.RESULT_SUCCESS;
        }catch(RuntimeException e){
            android.util.Log.w("MiGymUpdates","Background scheduling unavailable",e);
            return false; // Foreground and manual checks remain available.
        }
    }
    static void notifyUpdate(Context c,Release r){
        if(r.code<=installedVersion(c))return;
        NotificationManager manager=c.getSystemService(NotificationManager.class);
        if(manager==null||!manager.areNotificationsEnabled())return;
        android.content.SharedPreferences prefs=c.getSharedPreferences("gym_updates",Context.MODE_PRIVATE);
        if(prefs.getInt("notified_code",0)>=r.code)return;
        Intent launch=new Intent(c,MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("showUpdate",true);
        PendingIntent pi=PendingIntent.getActivity(c,0,launch,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle("Mi Gym "+r.version+" disponible").setContentText("Abre Mi Gym para revisar e instalar la actualización.")
                .setContentIntent(pi).setAutoCancel(true).build();
        manager.notify(221,n);prefs.edit().putInt("notified_code",r.code).apply();
    }
}
