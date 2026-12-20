package com.ferhugar.migym.premium;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.Manifest;
import android.app.NotificationManager;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Base64;
import android.webkit.*;
import android.widget.Toast;
import java.io.*;
import java.util.*;
import java.util.zip.*;

public final class MainActivity extends Activity {
    private static final String HOST="fotografia.android.local";
    private static final String HOME="https://"+HOST+"/premium.html";
    private static final int PICK=1001,SAVE=1002;
    private WebView web;
    private ValueCallback<Uri[]> picker;
    private final Object saveLock=new Object();
    private String saveState="idle";
    private OutputStream out;
    private ZipOutputStream zip;
    private boolean zipMode,entryOpen;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setStatusBarColor(0xff141619);getWindow().setNavigationBarColor(0xff141619);
        web=new WebView(this);web.setBackgroundColor(0xff111214);setContentView(web);
        WebSettings settings=web.getSettings();
        settings.setJavaScriptEnabled(true);settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(false);settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);settings.setSupportMultipleWindows(false);
        settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        web.addJavascriptInterface(new Bridge(),"AndroidPremium");
        web.setWebViewClient(new WebViewClient(){
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){
                Uri uri=req.getUrl();
                if("https".equals(uri.getScheme())&&HOST.equals(uri.getHost())&&"GET".equals(req.getMethod())){
                    String path=uri.getPath();
                    if(path!=null&&Arrays.asList("/premium.html","/backup-reader.js","/native-adapter.js","/premium-192.png").contains(path)){
                        try{
                            String mime=path.endsWith(".html")?"text/html":path.endsWith(".js")?"application/javascript":"image/png";
                            WebResourceResponse res=new WebResourceResponse(mime,path.endsWith(".png")?null:"UTF-8",getAssets().open(path.substring(1)));
                            Map<String,String> headers=new HashMap<>();
                            headers.put("Content-Security-Policy","default-src 'self' data: blob:; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; font-src 'self' data:; connect-src 'self' data: blob:; frame-src 'none'; object-src 'none'; base-uri 'none'; form-action 'none'");
                            headers.put("X-Content-Type-Options","nosniff");headers.put("Cache-Control","no-store");res.setResponseHeaders(headers);
                            return res;
                        }catch(IOException ignored){}
                    }
                }
                // Do not load scripts or other resources from the web into the native bridge.
                return new WebResourceResponse("text/plain","UTF-8",403,"Blocked",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){
                if(req.isForMainFrame()&&req.hasGesture())external(req.getUrl().toString());
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onShowFileChooser(WebView v,ValueCallback<Uri[]> cb,FileChooserParams params){
                if(picker!=null)picker.onReceiveValue(null);
                picker=cb;
                Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                String[] accept=params.getAcceptTypes();
                boolean onlyImages=accept!=null&&accept.length>0;
                for(String a:accept==null?new String[0]:accept)if(a==null||!a.startsWith("image/"))onlyImages=false;
                i.setType(onlyImages?"image/*":"*/*");
                i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,params.getMode()==FileChooserParams.MODE_OPEN_MULTIPLE);
                try{startActivityForResult(i,PICK);}catch(Exception e){picker.onReceiveValue(null);picker=null;toast("No se pudo abrir el selector de archivos.");}
                return true;
            }
        });
        web.loadUrl(HOME);
        web.post(()->{try{UpdateChecker.schedule(this);}catch(RuntimeException e){android.util.Log.w("MiGymUpdates","Background check not scheduled",e);}});
    }
    private void toast(String message){Toast.makeText(this,message,Toast.LENGTH_LONG).show();}
    private boolean launch(Intent i){try{startActivity(i);return true;}catch(Exception e){return false;}}
    private void external(String url){
        if(url==null)return;
        String[] allowed={"https://www.acefitness.org/resources/everyone/exercise-library/10/hammer-curl/","https://www.acefitness.org/resources/everyone/exercise-library/109/dirty-dog/","https://www.acefitness.org/resources/everyone/exercise-library/13/bent-knee-push-up/","https://www.acefitness.org/resources/everyone/exercise-library/158/seated-lat-pulldown/","https://www.acefitness.org/resources/everyone/exercise-library/165/seated-cable-press/","https://www.acefitness.org/resources/everyone/exercise-library/166/seated-decline-cable-press/","https://www.acefitness.org/resources/everyone/exercise-library/167/seated-incline-cable-press/","https://www.acefitness.org/resources/everyone/exercise-library/169/seated-high-back-rows/","https://www.acefitness.org/resources/everyone/exercise-library/189/seated-close-grip-chest-press/","https://www.acefitness.org/resources/everyone/exercise-library/21/lying-chest-fly/","https://www.acefitness.org/resources/everyone/exercise-library/25/incline-chest-press/","https://www.acefitness.org/resources/everyone/exercise-library/291/seated-crunch/","https://www.acefitness.org/resources/everyone/exercise-library/295/lateral-shoulder-raise/","https://www.acefitness.org/resources/everyone/exercise-library/34/incline-reverse-fly/","https://www.acefitness.org/resources/everyone/exercise-library/45/seated-overhead-press/","https://www.acefitness.org/resources/everyone/exercise-library/48/seated-row/","https://www.acefitness.org/resources/everyone/exercise-library/49/glute-bridge/","https://www.acefitness.org/resources/everyone/exercise-library/54/front-raise/","https://www.acefitness.org/resources/everyone/exercise-library/body-part/abs/","https://www.acefitness.org/resources/everyone/exercise-library/body-part/arms/","https://www.acefitness.org/resources/everyone/exercise-library/body-part/arms/biceps/","https://www.acefitness.org/resources/everyone/exercise-library/body-part/arms/triceps/","https://www.acefitness.org/resources/everyone/exercise-library/body-part/back/","https://www.acefitness.org/resources/everyone/exercise-library/body-part/back/erector-spinae/","https://www.acefitness.org/resources/everyone/exercise-library/body-part/back/trapezius(traps)/","https://www.acefitness.org/resources/everyone/exercise-library/body-part/butt-hips/gluteus-maximus(glutes)/","https://www.acefitness.org/resources/everyone/exercise-library/body-part/butt-hips/gluteus-medius-minimus(abductors)/","https://www.acefitness.org/resources/everyone/exercise-library/body-part/chest/","https://www.acefitness.org/resources/everyone/exercise-library/body-part/legs-calves-and-shins/","https://www.acefitness.org/resources/everyone/exercise-library/body-part/legs-thighs/adductors/","https://www.acefitness.org/resources/everyone/exercise-library/body-part/legs-thighs/hamstrings/","https://www.acefitness.org/resources/everyone/exercise-library/body-part/legs-thighs/quadriceps(quads)/","https://www.acefitness.org/resources/everyone/exercise-library/body-part/shoulders/","https://www.mayoclinic.org/es/healthy-lifestyle/fitness/in-depth/strength-training/art-20046031","https://www.mayoclinic.org/es/healthy-lifestyle/fitness/multimedia/biceps-curl/vid-20084666","https://www.mayoclinic.org/es/healthy-lifestyle/fitness/multimedia/biceps-curl/vid-20084675","https://www.mayoclinic.org/es/healthy-lifestyle/fitness/multimedia/biceps-curl/vid-20084690","https://www.mayoclinic.org/es/healthy-lifestyle/fitness/multimedia/calf-raise/vid-20084681","https://www.mayoclinic.org/es/healthy-lifestyle/fitness/multimedia/chest-press/vid-20084677","https://www.mayoclinic.org/es/healthy-lifestyle/fitness/multimedia/knee-extension/vid-20084686","https://www.mayoclinic.org/es/healthy-lifestyle/fitness/multimedia/leg-press/vid-20084684","https://www.mayoclinic.org/es/healthy-lifestyle/fitness/multimedia/seated-row/vid-20084669","https://www.mayoclinic.org/es/healthy-lifestyle/fitness/multimedia/seated-row/vid-20084688","https://www.mayoclinic.org/es/healthy-lifestyle/fitness/multimedia/triceps-extension/vid-20084691","https://www.nhs.uk/better-health/get-active/home-workout-videos/","https://www.nhs.uk/live-well/exercise/balance-exercises/","https://www.nhs.uk/live-well/exercise/flexibility-exercises/","https://www.nhs.uk/live-well/exercise/strength-and-flex-exercise-plan-how-to-videos/","https://www.nhs.uk/live-well/exercise/strength-exercises/","https://www.qmsu.org/qmotion/guides/video/21286/Face-Pulls/","https://www.youtube.com/watch?v=xlyQS2ZhttQ"};
        String decoded=Uri.decode(url);
        for(String link:allowed)if(link.equals(decoded)){
            try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(link)).addCategory(Intent.CATEGORY_BROWSABLE));}catch(android.content.ActivityNotFoundException ex){android.widget.Toast.makeText(this,"No se encontró un navegador",android.widget.Toast.LENGTH_SHORT).show();}
            return;
        }
    }
    private boolean updateRunning=false;
    private boolean installRunning=false,resumed=false,pendingPermission=false;
    private File readyUpdate;
    private java.util.concurrent.atomic.AtomicBoolean installCancel;
    private ProgressDialog installProgress;
    private void offerInstall(UpdateChecker.Release r){
        if(!resumed||isFinishing()||isDestroyed())return;
        new AlertDialog.Builder(this).setTitle("Mi Gym "+r.version+" disponible")
            .setMessage(r.notes+"\n\nMi Gym preparará la actualización. Android pedirá tu confirmación para instalarla.")
            .setNegativeButton("Más tarde",null)
            .setPositiveButton("Instalar actualización",(d,w)->downloadAndInstall(r)).show();
    }
    private void downloadAndInstall(UpdateChecker.Release r){
        if(installRunning){toast("Hay una actualización en preparación.");return;}
        if(!isVersionNew(r))return;
        installRunning=true;installCancel=new java.util.concurrent.atomic.AtomicBoolean(false);
        final java.util.concurrent.atomic.AtomicBoolean cancelled=installCancel;
        installProgress=new ProgressDialog(this);installProgress.setTitle("Preparando actualización");installProgress.setMessage("Descargando y verificando Mi Gym…");installProgress.setIndeterminate(true);
        installProgress.setButton(android.content.DialogInterface.BUTTON_NEGATIVE,"Cancelar",(dialog,which)->cancelled.set(true));installProgress.setOnCancelListener(d->cancelled.set(true));installProgress.show();
        final Context app=getApplicationContext();
        new Thread(()->{
            try{
                File apk=UpdateInstaller.downloadVerified(app,r,cancelled);
                runOnUiThread(()->{
                    installRunning=false;dismissInstallProgress();
                    if(cancelled.get()||isFinishing()||isDestroyed())return;
                    readyUpdate=apk;
                    if(resumed)try{openInstaller();}catch(RuntimeException e){readyUpdate=null;toast("No se pudo abrir el instalador de Android.");}
                });
            }catch(Exception e){
                android.util.Log.w("MiGymUpdates","Update download or verification failed",e);
                runOnUiThread(()->{installRunning=false;dismissInstallProgress();if(!cancelled.get()&&!isFinishing()&&!isDestroyed())toast("No se pudo preparar una actualización verificada. Inténtalo más tarde.");});
            }
        },"gym-install-preparation").start();
    }
    private void dismissInstallProgress(){if(installProgress!=null){try{installProgress.dismiss();}catch(RuntimeException ignored){}installProgress=null;}}
    private void openInstaller(){
        if(!resumed||readyUpdate==null||!readyUpdate.isFile()){readyUpdate=null;return;}
        if(!getPackageManager().canRequestPackageInstalls()){
            if(pendingPermission){pendingPermission=false;readyUpdate=null;toast("Android no ha autorizado la instalación.");return;}
            new AlertDialog.Builder(this).setTitle("Confirmación de Android").setMessage("Android necesita que autorices a Mi Gym como origen de esta actualización. Si no está permitido, no se instalará nada.")
                .setNegativeButton("Cancelar",(d,w)->readyUpdate=null)
                .setPositiveButton("Abrir ajustes",(d,w)->{
                    pendingPermission=true;
                    if(!launch(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName())))){pendingPermission=false;readyUpdate=null;toast("No se pudo abrir la autorización de Android.");}
                }).setOnCancelListener(d->readyUpdate=null).show();
            return;
        }
        pendingPermission=false;
        Uri uri=Uri.parse("content://"+getPackageName()+".update/update.apk");
        Intent intent=new Intent(Intent.ACTION_INSTALL_PACKAGE).setData(uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.setClipData(ClipData.newRawUri("Actualización Mi Gym",uri));
        readyUpdate=null;
        if(!launch(intent)){
            Intent fallback=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            fallback.setClipData(ClipData.newRawUri("Actualización Mi Gym",uri));
            if(!launch(fallback))toast("El instalador de Android no está disponible.");
        }
    }

    private long checkedAt=0L;
    private void checkUpdates(boolean manual){
        long now=android.os.SystemClock.elapsedRealtime();
        if(updateRunning||installRunning){if(manual)toast("Ya se está comprobando la versión.");return;}
        if(!manual&&checkedAt!=0L&&now-checkedAt<900000L)return;
        checkedAt=now;updateRunning=true;
        if(manual)toast("Comprobando actualizaciones…");
        new Thread(()->{
            try {
                UpdateChecker.Release r=UpdateChecker.fetch(this);
                runOnUiThread(()->{
                    updateRunning=false;if(isFinishing()||isDestroyed())return;
                    if(r!=null&&isVersionNew(r)){
                        offerInstall(r);
                    }else if(manual)toast(r!=null&&r.code<UpdateChecker.installedVersion(this)?"Versión instalada: "+UpdateChecker.installedVersionName(this)+". El servidor informa de "+r.version+".":"Ya tienes la última versión ("+UpdateChecker.installedVersionName(this)+").");
                });
            }catch(Exception e){runOnUiThread(()->{updateRunning=false;if(manual&&!isFinishing())toast("No se pudo comprobar. Revisa la conexión e inténtalo de nuevo.");});}
        },"gym-update").start();
    }
    private boolean isVersionNew(UpdateChecker.Release r){return r.code>UpdateChecker.installedVersion(this);}
    private void enableNotifications(){
        if(!UpdateChecker.schedule(this)){toast("Avisos en segundo plano no disponibles. Puedes buscar actualizaciones al abrir Mi Gym.");return;}
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},1003);
        }else if(!getSystemService(NotificationManager.class).areNotificationsEnabled()){
            Intent i=new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName());
            launch(i);
        }else toast("Avisos de actualización activados.");
    }
    @Override protected void onResume(){
        super.onResume();resumed=true;
        try{
            if(readyUpdate!=null){openInstaller();return;}
            boolean fromNotice=getIntent()!=null&&getIntent().getBooleanExtra("showUpdate",false);
            if(fromNotice)getIntent().removeExtra("showUpdate");
            checkUpdates(fromNotice);
        }catch(RuntimeException e){android.util.Log.w("MiGymUpdates","Foreground check unavailable",e);}
    }
    @Override protected void onPause(){resumed=false;super.onPause();}
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);if(resumed&&intent.getBooleanExtra("showUpdate",false)){intent.removeExtra("showUpdate");checkUpdates(true);}}

    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==PICK){
            ValueCallback<Uri[]> cb=picker;picker=null;if(cb==null)return;
            ArrayList<Uri> uris=new ArrayList<>();
            if(result==RESULT_OK&&data!=null){
                ClipData clips=data.getClipData();
                if(clips!=null)for(int n=0;n<clips.getItemCount();n++){Uri u=clips.getItemAt(n).getUri();if(u!=null&&"content".equals(u.getScheme()))uris.add(u);}
                else if(data.getData()!=null&&"content".equals(data.getData().getScheme()))uris.add(data.getData());
            }
            cb.onReceiveValue(uris.isEmpty()?null:uris.toArray(new Uri[0]));
        }else if(request==SAVE){
            synchronized(saveLock){
                if(!"waiting".equals(saveState))return;
                if(result!=RESULT_OK||data==null||data.getData()==null){saveState="cancelled";return;}
                try{
                    Uri uri=data.getData();if(!"content".equals(uri.getScheme()))throw new IOException();
                    OutputStream raw=getContentResolver().openOutputStream(uri,"w");if(raw==null)throw new IOException();
                    out=new BufferedOutputStream(raw,65536);
                    if(zipMode){zip=new ZipOutputStream(out);zip.setLevel(0);out=zip;}
                    saveState="ready";
                }catch(Exception e){closeOutput();saveState="error";}
            }
        }
    }
    private void closeOutput(){
        try{if(out!=null)out.close();}catch(IOException ignored){}
        out=null;zip=null;entryOpen=false;
    }
    public final class Bridge {
        @JavascriptInterface public String installedVersionName(){return UpdateChecker.installedVersionName(MainActivity.this);}
        @JavascriptInterface public void checkUpdates(){runOnUiThread(()->MainActivity.this.checkUpdates(true));}
        @JavascriptInterface public void enableUpdateNotifications(){runOnUiThread(()->enableNotifications());}
        @JavascriptInterface public boolean beginSave(String name,String mime,boolean asZip){
            synchronized(saveLock){
                if("waiting".equals(saveState)||"ready".equals(saveState))return false;
                closeOutput();saveState="waiting";zipMode=asZip;
            }
            final String filename=(name==null?"archivo":name.replaceAll("[/\\\\\u0000-\u001f]","_"));
            runOnUiThread(()->{
                Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType(mime==null?"application/octet-stream":mime);i.putExtra(Intent.EXTRA_TITLE,filename);
                try{startActivityForResult(i,SAVE);}catch(Exception e){synchronized(saveLock){saveState="error";}}
            });
            return true;
        }
        @JavascriptInterface public String saveStatus(){synchronized(saveLock){return saveState;}}
        @JavascriptInterface public boolean writeChunk(String encoded){
            synchronized(saveLock){
                if(!"ready".equals(saveState)||out==null||(zipMode&&!entryOpen)||encoded==null||encoded.length()>300000)return false;
                try{out.write(Base64.decode(encoded,Base64.DEFAULT));return true;}catch(Exception e){closeOutput();saveState="error";return false;}
            }
        }
        @JavascriptInterface public boolean startZipEntry(String name){
            synchronized(saveLock){
                if(!"ready".equals(saveState)||zip==null||entryOpen||name==null||name.length()>1000||name.startsWith("/")||name.contains("../")||name.contains("\\"))return false;
                try{zip.putNextEntry(new ZipEntry(name));entryOpen=true;return true;}catch(IOException e){return false;}
            }
        }
        @JavascriptInterface public boolean endZipEntry(){
            synchronized(saveLock){if(!entryOpen||zip==null)return false;try{zip.closeEntry();entryOpen=false;return true;}catch(IOException e){return false;}}
        }
        @JavascriptInterface public boolean finishSave(){
            synchronized(saveLock){
                if(!"ready".equals(saveState)||out==null||entryOpen)return false;
                try{out.close();out=null;zip=null;saveState="done";return true;}catch(IOException e){closeOutput();saveState="error";return false;}
            }
        }
        @JavascriptInterface public void cancelSave(){synchronized(saveLock){closeOutput();saveState="cancelled";}}
    }
    @Override public void onBackPressed(){
        web.evaluateJavascript("(function(){const d=[...document.querySelectorAll('dialog[open]')].pop();if(d){if(d.dispatchEvent(new Event('cancel',{cancelable:true})))d.close();return true;}return false;})()",s->{if(!"true".equals(s))new AlertDialog.Builder(this).setMessage("¿Cerrar Mi Gym?").setNegativeButton("Continuar",null).setPositiveButton("Cerrar",(d,w)->finish()).show();});
    }
    @Override protected void onDestroy(){if(installCancel!=null)installCancel.set(true);dismissInstallProgress();synchronized(saveLock){closeOutput();}if(picker!=null){picker.onReceiveValue(null);picker=null;}if(web!=null){web.removeJavascriptInterface("AndroidPremium");web.destroy();}super.onDestroy();}
}
